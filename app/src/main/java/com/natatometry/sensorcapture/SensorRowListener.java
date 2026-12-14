package com.natatometry.sensorcapture;

import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;

import java.text.SimpleDateFormat;
import java.util.Locale;

/**
 * The sensor listener of one recording: opens the .csv, makes one row per linear-acceleration
 * reading, closes the .csv.
 *
 * Moved out of NataDataCollectService, where it was the inner class AllSensorEventListener
 * (refactor stage R1, 2026-12-13). The registration of the sensors is in SensorRegistration, the
 * computation of P and of heading, pitch, roll in SensorProjection.
 *
 * Stage G (plan of 2026-12-13): a row is no longer written at the arrival of its
 * linear-acceleration reading. It is handed to SensorRowPairing, which gives it the gravity and
 * gyroscope readings of its own instant and writes it. Fields 1 to 6, ax, ay, az, press and
 * dtpress are taken at the arrival of the linear-acceleration reading, as before.
 */
class SensorRowListener implements SensorEventListener {
    private final String mSensorDataFilePath;
    private final SensorRegistration mRegistration;
    private final SensorProjection mProjection = new SensorProjection();
    /** The latest pressure reading; the writing of the added fields (plan of 2026-12-09). */
    private final SensorCsvRow mRow = new SensorCsvRow();
    /**
     * The rows that wait for the gravity and gyroscope readings of their instant; it writes them.
     * Until init() it has no file and takes nothing.
     */
    private volatile SensorRowPairing mPairing = new SensorRowPairing(null);
    /** The .csv of the recording in progress, written while it runs. */
    private SensorCsvFile mCsvFile;

    //        long elapsedMagneticFieldNanoSeconds, lastNanoTimestampMagneticField;
//        long elapsedGravityNanoSeconds, lastNanoTimestampGravity;
    long elapsedLinearAccelerationNanoSeconds, lastNanoTimestampLinearAcceleration = 0;
    long totalSensorNanoSeconds = 0l;
    long timestampNanoSeconds;
    float durationSeconds;
    String dateTime;

    SimpleDateFormat fileTimeFormatUS = new SimpleDateFormat("yyyy:MM:dd,HH:mm:ss.SSS", Locale.US);

    float[] A_D = new float[3]; // acceleration in device coordinates

    long start;
    long currentTimeMillis = 0;

    float V_MA = 0f;
    int MA_Window = 20; // (2 * MA_Window + 1)
    float V_arr[];
    float P_arr[];
    float durationSeconds_arr[];
    int mWriteLoc;
    int mBufSize;

    /** filePath: the full path of the .csv of this recording. */
    SensorRowListener(Context context, String filePath) {
        mSensorDataFilePath = filePath;
        mRegistration = new SensorRegistration(context, this);
    }

    public void init(boolean useBatched) {
        mRow.reset();

        mBufSize = MA_Window * 2 + 1;
        V_arr = new float[mBufSize];
        P_arr = new float[mBufSize];
        durationSeconds_arr = new float[mBufSize];
        mWriteLoc = 0;

        SensorCaptureSettings scs = new SensorCaptureSettings();
        mProjection.reset(scs.getHeadingSetting());

        start = System.currentTimeMillis();
        mCsvFile = new SensorCsvFile(mSensorDataFilePath);
        mCsvFile.open(start, (int) mProjection.POC);
        mPairing = new SensorRowPairing(mCsvFile);
//            elapsedGravityNanoSeconds = elapsedMagneticFieldNanoSeconds = elapsedLinearAccelerationNanoSeconds = 0;
        elapsedLinearAccelerationNanoSeconds = 0;

        mRegistration.start(useBatched);
    }

    public void stop() {
        mRegistration.stop();

        // The waiting rows and the "end" line are written; then the file is closed and renamed
        // from .csv.part to .csv.
        if (mCsvFile != null) {
            mPairing.finish();
            mCsvFile.close();
            mCsvFile = null;
        }
    }

    @Override
    public void onSensorChanged(SensorEvent se) {
        Sensor sensor = se.sensor;
        float P = 0.0f;

        timestampNanoSeconds = se.timestamp;
        totalSensorNanoSeconds = totalSensorNanoSeconds + timestampNanoSeconds;
        currentTimeMillis = System.currentTimeMillis() - start;

        if (sensor.getType() == Sensor.TYPE_GRAVITY) {
//                if (lastNanoTimestampGravity != 0)
//                    elapsedGravityNanoSeconds = timestampNanoSeconds - lastNanoTimestampGravity;
//                lastNanoTimestampGravity = timestampNanoSeconds;
            mProjection.onGravity(se.values);
            mPairing.onGravity(se.values, timestampNanoSeconds);
        } else if (sensor.getType() == Sensor.TYPE_GYROSCOPE) {
            mPairing.onGyro(se.values, timestampNanoSeconds);
        } else if (sensor.getType() == Sensor.TYPE_PRESSURE) {
            mRow.onPressure(se.values[0], timestampNanoSeconds);
        } else if (sensor.getType() == Sensor.TYPE_MAGNETIC_FIELD) {
//                elapsedMagneticFieldNanoSeconds = timestampNanoSeconds - lastNanoTimestampMagneticField;
//                lastNanoTimestampMagneticField = timestampNanoSeconds;
            mProjection.onMagneticField(se.values);
        } else if (sensor.getType() == Sensor.TYPE_ACCELEROMETER) {
            mProjection.onAccelerometer(se.values);
        } else if (sensor.getType() == Sensor.TYPE_LINEAR_ACCELERATION) {
            if (lastNanoTimestampLinearAcceleration == 0)
                elapsedLinearAccelerationNanoSeconds = 0;
            else
                elapsedLinearAccelerationNanoSeconds = timestampNanoSeconds - lastNanoTimestampLinearAcceleration;
            lastNanoTimestampLinearAcceleration = timestampNanoSeconds;
            A_D = se.values.clone();

            P = mProjection.projectP(A_D, se.values);
        }

//            durationSeconds = (float) elapsedGravityNanoSeconds / 1000000000; // TODO: change this back
        durationSeconds = (float) elapsedLinearAccelerationNanoSeconds / 1000000000;

        mProjection.updateOrientation();
        float[] latestOrientation = mProjection.latestOrientation;

        if (sensor.getType() == Sensor.TYPE_LINEAR_ACCELERATION) {

            // The six present fields as before, then ax, ay, az. SensorRowPairing adds the other
            // fields and writes the row.
            String logStr = String.format("%f,%f,%3.1f,%3.1f,%3.1f,%.5f", (float) currentTimeMillis / 1000, durationSeconds,
                    (float)(Math.toDegrees(latestOrientation[0])+360)%360, latestOrientation[1]*57.2958f, latestOrientation[2]*57.2958f, P);

            StringBuilder row = new StringBuilder(160).append(logStr);
            SensorCsvRow.appendAcc(row, A_D);
            mPairing.onRow(row, timestampNanoSeconds, mRow.pressure(), mRow.pressureAgeMs(timestampNanoSeconds));

//                mDataCollectListener.notifyData(latestGravity[0], latestGravity[1], latestGravity[2],
//                        latestMagneticField[0], latestMagneticField[1], latestMagneticField[2],
//                        latestLinearAcceleration[0], latestLinearAcceleration[1], latestLinearAcceleration[2], P);
        }
    }

    public void onAccuracyChanged(Sensor sensor, int accuracy) {
    }

    private int getBufReadLoc(int loc) {
        return ((mWriteLoc - (loc) >= 0) ? (mWriteLoc - loc) : (mBufSize + (mWriteLoc - (loc))));
    }
}
