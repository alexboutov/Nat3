package com.natatometry.sensorcapture;

import org.apache.log4j.Logger;

/**
 * Gives every row of the sensor .csv the gravity and gyroscope readings of its own instant, by
 * their time stamps and not by their order of arrival (plan of 2026-12-13, stage G). One object
 * per recording.
 *
 * A row waits here until its readings are settled. The rows are written in their own order.
 *   Gravity: the reading with the row's own time stamp (dtgv 0.0). If none has that time stamp:
 *     the latest one before it, with its age; the row is counted.
 *   Gyroscope: the readings are given to the rows in their own order, one reading per row.
 *     The first row takes the latest reading stamped not later than 2.0 ms after it; the readings
 *     before that one are counted, not written. Every later row takes the oldest reading not yet
 *     written, if it is stamped from 15.0 ms before to 5.0 ms after the row. A reading stamped
 *     more than 15.0 ms before the row is written before it as a line "g,<age ms>,<gx>,<gy>,<gz>".
 *     If the oldest is stamped more than 5.0 ms after the row, the row holds the reading of the
 *     row before once more, with its age; the row is counted.
 * At most 16 rows wait. A 17th makes the oldest be written with what is there; it is counted.
 * At the stop every waiting row is written, then the line "end,<counts>"; the counts go into the
 * log as well.
 *
 * The methods are synchronized: finish() can be called from another thread than the readings.
 */
class SensorRowPairing {
    private static final Logger sLog = Logger.getLogger(SensorRowPairing.class);

    static final int MAX_WAITING_ROWS = 16;
    /** The first row takes the latest gyroscope reading stamped not more than this after it. */
    static final long FIRST_ROW_LATEST_NS = 2_000_000L;
    /** A later row takes a gyroscope reading stamped from BEFORE_ROW_NS before it to AFTER_ROW_NS after it. */
    static final long BEFORE_ROW_NS = 15_000_000L, AFTER_ROW_NS = 5_000_000L;

    /** The waiting readings; the reading given last is that of the oldest waiting row once settled. */
    private final SensorReadings mGravity = new SensorReadings();
    private final SensorReadings mGyro = new SensorReadings();
    private boolean mGravitySettled, mGyroSettled;

    /** The waiting rows in fixed places, the oldest at mOldestRow: text up to az, time stamp, pressure, its age. */
    private final StringBuilder[] mRowText = new StringBuilder[MAX_WAITING_ROWS];
    private final long[] mRowNs = new long[MAX_WAITING_ROWS];
    private final float[] mRowPress = new float[MAX_WAITING_ROWS];
    private final double[] mRowDtPress = new double[MAX_WAITING_ROWS];
    private int mOldestRow;
    private int mWaiting;

    /** The file of the recording; null after finish(). With null nothing is taken and nothing is written. */
    private SensorCsvFile mFile;
    private final StringBuilder mLine = new StringBuilder(64);
    private long mRows, mGyroReceived, mGyroInRows, mGyroGLines, mGyroBeforeFirstRow, mGyroAfterLastRow,
            mRowsWithoutNewGyro, mRowsGravityOtherStamp, mRowsForced, mGyroDropped, mGravityDropped;

    /** file: the opened file of the recording. Make the object before the sensors are registered. */
    SensorRowPairing(SensorCsvFile file) {
        mFile = file;
    }

    /** values: SensorEvent.values of TYPE_GRAVITY; sensorNs: SensorEvent.timestamp. */
    synchronized void onGravity(float[] values, long sensorNs) {
        if (mFile == null) return;
        if (!mGravity.add(sensorNs, values)) mGravityDropped++;
        writeRows(0);
    }

    /** values: SensorEvent.values of TYPE_GYROSCOPE; sensorNs: SensorEvent.timestamp. */
    synchronized void onGyro(float[] values, long sensorNs) {
        if (mFile == null) return;
        mGyroReceived++;
        if (!mGyro.add(sensorNs, values)) {
            if (mRows == 0L) mGyroBeforeFirstRow++; else mGyroDropped++;
        }
        writeRows(0);
    }

    /**
     * A row, at the arrival of its linear-acceleration reading. row: its text up to az; it is
     * completed and written here. accNs: SensorEvent.timestamp of the reading. press, dtPressMs:
     * the latest pressure reading and its age at this moment.
     */
    synchronized void onRow(StringBuilder row, long accNs, float press, double dtPressMs) {
        if (mFile == null) return;
        if (mWaiting == MAX_WAITING_ROWS) {
            mRowsForced++;
            writeRows(1);
        }
        int p = (mOldestRow + mWaiting) % MAX_WAITING_ROWS;
        mRowText[p] = row;
        mRowNs[p] = accNs;
        mRowPress[p] = press;
        mRowDtPress[p] = dtPressMs;
        mWaiting++;
        writeRows(0);
    }

    /** At the stop: writes every waiting row with what is there, then the "end" line and the log line. */
    synchronized void finish() {
        if (mFile == null) return;
        writeRows(mWaiting);
        if (mRows == 0L) mGyroBeforeFirstRow += mGyro.size(); else mGyroAfterLastRow += mGyro.size();
        String end = "end,rows=" + mRows + ",gyro_received=" + mGyroReceived + ",gyro_in_rows=" + mGyroInRows
                + ",gyro_g_lines=" + mGyroGLines + ",gyro_before_first_row=" + mGyroBeforeFirstRow
                + ",gyro_after_last_row=" + mGyroAfterLastRow + ",rows_without_new_gyro=" + mRowsWithoutNewGyro
                + ",rows_gravity_other_stamp=" + mRowsGravityOtherStamp + ",rows_forced=" + mRowsForced;
        mFile.writeLine(end);
        sLog.info("Sensor file counts: " + end + "; dropped from the waiting places: gyroscope "
                + mGyroDropped + ", gravity " + mGravityDropped);
        mFile = null;
    }

    /**
     * Completes and writes waiting rows, oldest first: the first `forced` of them in any case,
     * with what is there; the following ones as long as their readings are settled (a row whose
     * reading can still arrive stays, and so do the rows after it).
     */
    private void writeRows(int forced) {
        for (; mWaiting > 0; forced--) {
            long rowNs = mRowNs[mOldestRow];
            if (!mGravitySettled) settleGravity(rowNs, forced > 0);
            if (!mGyroSettled) settleGyro(rowNs, forced > 0);
            if (!mGravitySettled || !mGyroSettled) return;
            StringBuilder row = mRowText[mOldestRow];
            SensorCsvRow.appendRest(row, mGravity.given(), mGyro.given(), mRowPress[mOldestRow],
                    mGravity.givenAgeMs(rowNs), mGyro.givenAgeMs(rowNs), mRowDtPress[mOldestRow]);
            mFile.writeLine(row);
            mRowText[mOldestRow] = null;
            mOldestRow = (mOldestRow + 1) % MAX_WAITING_ROWS;
            mWaiting--;
            mRows++;
            mGravitySettled = mGyroSettled = false;
        }
    }

    private void settleGravity(long rowNs, boolean withWhatIsThere) {
        int n = mGravity.countNotAfter(rowNs);
        if (n > 0) mGravity.give(n - 1); // the latest reading not stamped after the row
        boolean own = mGravity.givenIsStamped(rowNs);
        if (!own && mGravity.isEmpty() && !withWhatIsThere) return; // the row's own reading can still arrive
        if (!own) mRowsGravityOtherStamp++;
        mGravitySettled = true;
    }

    private void settleGyro(long rowNs, boolean withWhatIsThere) {
        int k; // the waiting reading the row takes, counted from the oldest; -1: none
        if (!mGyro.hasGiven()) {
            // No row has a reading yet: the latest reading stamped not later than 2.0 ms after this row.
            int n = mGyro.countNotAfter(rowNs + FIRST_ROW_LATEST_NS);
            if (n == mGyro.size() && !withWhatIsThere) return; // a later such reading can still arrive
            k = n - 1;
            if (k > 0) mGyroBeforeFirstRow += k; // the readings before it: counted, not written
        } else {
            while (!mGyro.isEmpty() && rowNs - mGyro.ns(0) > BEFORE_ROW_NS) writeGLine(rowNs);
            if (mGyro.isEmpty() && !withWhatIsThere) return; // the row's reading can still arrive
            k = (!mGyro.isEmpty() && mGyro.ns(0) - rowNs <= AFTER_ROW_NS) ? 0 : -1;
        }
        if (k >= 0) {
            mGyro.give(k);
            mGyroInRows++;
        } else {
            mRowsWithoutNewGyro++; // the row holds the reading of the row before once more
        }
        mGyroSettled = true;
    }

    /** Writes the oldest waiting gyroscope reading as a line of its own, with its age against the row that is next. */
    private void writeGLine(long rowNs) {
        mLine.setLength(0);
        SensorCsvRow.fixed(mLine.append("g,"), (rowNs - mGyro.ns(0)) / 1_000_000.0, 1);
        for (int i = 0; i < 3; i++) SensorCsvRow.fixed(mLine.append(','), mGyro.value(0, i), 4);
        mFile.writeLine(mLine);
        mGyro.remove(1);
        mGyroGLines++;
    }
}
