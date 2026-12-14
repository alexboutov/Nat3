package com.natatometry.sensorcapture;

/**
 * The readings of one sensor that wait for their row of the sensor .csv, and the reading given
 * to a row last (plan of 2026-12-13, stage G).
 *
 * The waiting readings, time stamp and three values each, are kept in fixed places, oldest
 * first. No memory is taken per reading. There are places for 256 readings (about 2.5 s at 100
 * readings a second); when all are taken, add() drops the oldest.
 *
 * Not synchronized: called by SensorRowPairing only, under its lock.
 */
class SensorReadings {
    static final int PLACES = 256;

    private final long[] mNs = new long[PLACES];
    private final float[] mValues = new float[3 * PLACES];
    /** Place of the oldest waiting reading. */
    private int mOldest;
    /** Number of readings that wait. */
    private int mCount;

    /** The reading given to a row last; zeros until one has been given. */
    private final float[] mGiven = new float[3];
    private long mGivenNs;
    private boolean mHasGiven;

    boolean isEmpty() {
        return mCount == 0;
    }

    int size() {
        return mCount;
    }

    /**
     * Adds a reading as the newest. sensorNs: SensorEvent.timestamp; values: SensorEvent.values.
     * Returns false if the oldest waiting reading was dropped to make room.
     */
    boolean add(long sensorNs, float[] values) {
        boolean room = mCount < PLACES;
        if (!room) remove(1);
        int p = place(mCount);
        mNs[p] = sensorNs;
        System.arraycopy(values, 0, mValues, 3 * p, 3);
        mCount++;
        return room;
    }

    /** Time stamp of waiting reading k, counted from the oldest (k = 0). */
    long ns(int k) {
        return mNs[place(k)];
    }

    /** Value i (0, 1, 2) of waiting reading k, counted from the oldest (k = 0). */
    float value(int k, int i) {
        return mValues[3 * place(k) + i];
    }

    /** Number of waiting readings stamped not later than ns; they are the oldest ones. */
    int countNotAfter(long ns) {
        int n = 0;
        while (n < mCount && mNs[place(n)] <= ns) n++;
        return n;
    }

    /** Takes the n oldest waiting readings out. */
    void remove(int n) {
        mOldest = place(n);
        mCount -= n;
    }

    /** Gives waiting reading k, counted from the oldest (k = 0), to a row: takes it and the ones before it out. */
    void give(int k) {
        int p = place(k);
        mGivenNs = mNs[p];
        System.arraycopy(mValues, 3 * p, mGiven, 0, 3);
        mHasGiven = true;
        remove(k + 1);
    }

    /** True once a reading has been given to a row. */
    boolean hasGiven() {
        return mHasGiven;
    }

    /** True if the reading given last has the time stamp ns. */
    boolean givenIsStamped(long ns) {
        return mHasGiven && mGivenNs == ns;
    }

    /** The three values of the reading given last; zeros until one has been given. */
    float[] given() {
        return mGiven;
    }

    /** rowNs minus the time stamp of the reading given last, ms; -1.0 until one has been given. */
    double givenAgeMs(long rowNs) {
        return mHasGiven ? (rowNs - mGivenNs) / 1_000_000.0 : SensorCsvRow.NO_READING_DT_MS;
    }

    private int place(int k) {
        return (mOldest + k) % PLACES;
    }
}
