package com.natatometry.sensorcapture;

import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorManager;
import android.util.Log;


/**
 * Created by alex.boutov@gmail.com on 2/20/2017.
 * making change to test merging branches in Source Tree.
 */
/** NataDataCollect, the last of 2 classes, each extending the one before: NataDataCollectPart01 >
 * NataDataCollect. Split on 2026-12-15 (code moved, not changed). This part: the fields, constructor,
 * startCollection, stopCollection, AllSensorEventListener.
 */
public class NataDataCollect extends NataDataCollectPart01 {
    AllSensorEventListener mSensorEventListener;

    public NataDataCollect(Context mainActivity) {
        mMainActivity = mainActivity;
    }

    public void startCollection(String filePath) {
        mSensorDataFilePath = filePath;
        mSensorEventListener = new AllSensorEventListener();
        mSensorEventListener.init();
    }

    public void stopCollection() {
        if (mSensorEventListener != null)
            mSensorEventListener.stop();
    }

    class AllSensorEventListener extends AllSensorEventListenerPart1 {

        public void onSensorChanged(SensorEvent se) {
            Sensor sensor = se.sensor;
            float P = 0.0f;
            String logStr;

            timestampNanoSeconds = se.timestamp;
            totalSensorNanoSeconds = totalSensorNanoSeconds + timestampNanoSeconds;
            currentTimeMillis = System.currentTimeMillis() - start;

            if (sensor.getType() == Sensor.TYPE_GRAVITY) {
//                if (lastNanoTimestampGravity != 0)
//                    elapsedGravityNanoSeconds = timestampNanoSeconds - lastNanoTimestampGravity;
//                lastNanoTimestampGravity = timestampNanoSeconds;
                latestGravity = se.values.clone();
            } else if (sensor.getType() == Sensor.TYPE_MAGNETIC_FIELD) {
//                elapsedMagneticFieldNanoSeconds = timestampNanoSeconds - lastNanoTimestampMagneticField;
//                lastNanoTimestampMagneticField = timestampNanoSeconds;
                latestMagneticField = se.values.clone();
                mLastMagnetometerSet = true;
                logStr = String.format(",,,%f,%f,%f,,,\n", latestMagneticField[0], latestMagneticField[1], latestMagneticField[2]);
                mSensorDataSb.append(logStr);
            } else if (sensor.getType() == Sensor.TYPE_ACCELEROMETER) {
                latestAccelerometer = se.values.clone();
                mLastAccelerometerSet = true;
                logStr = String.format("%f,%f,%f,,,,,,\n", latestAccelerometer[0], latestAccelerometer[1], latestAccelerometer[2]);
                mSensorDataSb.append(logStr);
            } else if (sensor.getType() == Sensor.TYPE_LINEAR_ACCELERATION) {
                if (lastNanoTimestampLinearAcceleration == 0)
                    elapsedLinearAccelerationNanoSeconds = 0;
                else
                    elapsedLinearAccelerationNanoSeconds = timestampNanoSeconds - lastNanoTimestampLinearAcceleration;
                lastNanoTimestampLinearAcceleration = timestampNanoSeconds;
                A_D = se.values.clone();

                logStr = String.format(",,,,,,%f,%f,%f\n", A_D[0], A_D[1], A_D[2]);
                mSensorDataSb.append(logStr);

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
                latestLinearAcceleration[0] = se.values[0];
                latestLinearAcceleration[1] = se.values[1];
                latestLinearAcceleration[2] = se.values[2];
                latestLinearAcceleration[3] = 0f;
            }

//            durationSeconds = (float) elapsedGravityNanoSeconds / 1000000000; // TODO: change this back
            durationSeconds = (float) elapsedLinearAccelerationNanoSeconds / 1000000000;

            if (mLastAccelerometerSet && mLastMagnetometerSet) {
                float[] rotMatrix = new float[9];

                SensorManager.getRotationMatrix(rotMatrix, null, latestAccelerometer, latestMagneticField);
                SensorManager.getOrientation(rotMatrix, latestOrientation);

                mLastAccelerometerSet = mLastMagnetometerSet = false;

//                String accelStr = String.format("%f %f %f", latestOrientation[0], latestOrientation[1], latestOrientation[2]);
//                Log.e("SNSR", accelStr);
            }

//            String accelStr = String.format("%f %f %f %f %f %f", latestAccelerometer[0], latestAccelerometer[1], latestAccelerometer[2],
//                    latestMagneticField[0], latestMagneticField[1], latestMagneticField[2]);
//            Log.e("SNSR", accelStr);

            if (sensor.getType() == Sensor.TYPE_LINEAR_ACCELERATION) {
//                String logStr = String.format("%f,%f,%3.1f,%3.1f,%3.1f,%.5f\n", (float) currentTimeMillis / 1000, durationSeconds,
//                        (float)(Math.toDegrees(latestOrientation[0])+360)%360, latestOrientation[1]*57.2958f, latestOrientation[2]*57.2958f, P);
//
//                mSensorDataSb.append(logStr);

//                mDataCollectListener.notifyData(latestGravity[0], latestGravity[1], latestGravity[2],
//                        latestMagneticField[0], latestMagneticField[1], latestMagneticField[2],
//                        latestLinearAcceleration[0], latestLinearAcceleration[1], latestLinearAcceleration[2], P);
            }
        }

        public void onAccuracyChanged(Sensor sensor, int accuracy) {
        }

        int getBufReadLoc(int loc) {
            return ((mWriteLoc - (loc) >= 0) ? (mWriteLoc - loc) : (mBufSize + (mWriteLoc - (loc))));
        }
    }
}
