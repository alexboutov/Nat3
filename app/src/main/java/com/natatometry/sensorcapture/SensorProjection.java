package com.natatometry.sensorcapture;

import android.hardware.SensorManager;

/**
 * P and heading, pitch, roll of a row, computed from the gravity, magnetic-field, accelerometer
 * and linear-acceleration readings.
 *
 * Moved out of NataDataCollectService (refactor stage R1, 2026-12-13); the computation is not
 * changed. All methods are called from the sensor listener's one thread; no locking.
 */
class SensorProjection {
    float[] RotationMatrix = new float[9]; // RR not R since R is already used in setContentView(R.layout.activity_main);
    float[] InclinationMatrix = new float[9];  // Inclination matrix
    float[] latestGravity = new float[3];
    float[] latestMagneticField = new float[3];
    float[] A_W1 = new float[4]; // acceleration in World coordinates East, North, Sky, Flat
    float[] latestLinearAcceleration = new float[4];
    float[] latestAccelerometer = new float[3];
    float[] latestOrientation = new float[3];
    private boolean mLastAccelerometerSet = false;
    private boolean mLastMagnetometerSet = false;

    float POC;  // direction pool.

    /** Call at the start of every recording. poc: the heading setting. */
    void reset(float poc) {
        mLastAccelerometerSet = false;
        mLastMagnetometerSet = false;
        POC = poc;
    }

    /** values: SensorEvent.values of TYPE_GRAVITY. */
    void onGravity(float[] values) {
        latestGravity = values.clone();
    }

    /** values: SensorEvent.values of TYPE_MAGNETIC_FIELD. */
    void onMagneticField(float[] values) {
        latestMagneticField = values.clone();
        mLastMagnetometerSet = true;
    }

    /** values: SensorEvent.values of TYPE_ACCELEROMETER. */
    void onAccelerometer(float[] values) {
        latestAccelerometer = values.clone();
        mLastAccelerometerSet = true;
    }

    /**
     * P of a linear-acceleration reading: the linear acceleration along the heading setting,
     * by the latest gravity and magnetic-field readings.
     * A_D: the reading in device coordinates; values: SensorEvent.values of the same reading.
     */
    float projectP(float[] A_D, float[] values) {
        float P = 0.0f;

        SensorManager.getRotationMatrix(RotationMatrix, InclinationMatrix, latestGravity, latestMagneticField);
        /**
         * First method
         * http://stackoverflow.com/questions/14963190/calculate-acceleration-in-reference-to-true-north/14988559#14988559
         */
        A_W1[0] = RotationMatrix[0] * A_D[0] + RotationMatrix[1] * A_D[1] + RotationMatrix[2] * A_D[2];
        A_W1[1] = RotationMatrix[3] * A_D[0] + RotationMatrix[4] * A_D[1] + RotationMatrix[5] * A_D[2];
        A_W1[2] = RotationMatrix[6] * A_D[0] + RotationMatrix[7] * A_D[1] + RotationMatrix[8] * A_D[2];
        A_W1[3] = (float) Math.sqrt(A_W1[0] * A_W1[0] + A_W1[1] * A_W1[1]); // Acceleration on flat surface

        float E, N, C, NOC;
        E = A_W1[0];  // East
        N = A_W1[1];  // North
        C = A_W1[3];  // Flat acceleration

//                    P =
//                    NOC = (float) Math.asin( E/C); // Azimuth of flat acceleration

        // deviation of the direction of flat acceleration
        // from pool azimuth
        // projection of flat acceleration onto pool direction
        P = (float) (E * Math.sin(Math.toRadians(POC)) + (float) (N * Math.cos(Math.toRadians(POC))));
        /**
         Second method
         http://stackoverflow.com/questions/11578636/acceleration-from-devices-coordinate-system-into-absolute-coordinate-system
         */


        //For Second method
        // can't use A_D for second method, because
        // A_D has 3 values, as required by first method
        // Where as the second method requires
        // acceleration vector of 4 values
        latestLinearAcceleration[0] = values[0];
        latestLinearAcceleration[1] = values[1];
        latestLinearAcceleration[2] = values[2];
        latestLinearAcceleration[3] = 0f;

        return P;
    }

    /**
     * heading, pitch, roll (latestOrientation): computed anew when an accelerometer reading and a
     * magnetic-field reading have both arrived since the last time.
     */
    void updateOrientation() {
        if (mLastAccelerometerSet && mLastMagnetometerSet) {
            float[] rotMatrix = new float[9];

            SensorManager.getRotationMatrix(rotMatrix, null, latestAccelerometer, latestMagneticField);
            SensorManager.getOrientation(rotMatrix, latestOrientation);

            mLastAccelerometerSet = mLastMagnetometerSet = false;
        }
    }
}
