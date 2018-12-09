package com.natatometry.sensorcapture;

import android.app.Notification;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Binder;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.support.v7.app.NotificationCompat;
import android.util.Log;

import com.natatometry.Constants;

import org.apache.log4j.Logger;

import java.io.BufferedOutputStream;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Locale;

/**
 * Created by alex.boutov@gmail.com on 2/20/2017.
 * making change to test merging branches in Source Tree.
 */

public class NataDataCollectService extends Service {
    private final Logger mLog = Logger.getLogger(NataDataCollectService.class);

    private AllSensorEventListener mSensorEventListener;
    private NataDataCollectListener mDataCollectListener;
    private HandlerThread mSensorThread;
    private Handler mHandler;

    @Override
    public synchronized IBinder onBind(Intent intent)
    {
        return mBinder;
    }

    @Override
    public synchronized boolean onUnbind(Intent intent)
    {
        return true;
    }

    @Override
    public synchronized void onRebind(Intent intent)
    {
    }

    public class LocalBinder extends Binder
    {
        public NataDataCollectService getService()
        {
            return NataDataCollectService.this;
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId)
    {
        // To avoid accidental user interface interaction with the service starting it in foreground
        // kind of counterintuitive, but it works.  Taken from very bottom of
        // http://stackoverflow.com/questions/3856767/android-keeping-a-background-service-alive-preventing-process-death
        Notification notification = new NotificationCompat.Builder(this)
                .setOngoing(false)
                .setSmallIcon(android.R.color.transparent)
                .build();
        startForeground(101,  notification);

        return START_STICKY;
    }

    private final IBinder mBinder = new LocalBinder();

    public void startCollection() {
        mSensorEventListener = new AllSensorEventListener();
        mSensorEventListener.init();
    }

    public void stopCollection() {
        mSensorEventListener.stop();
    }

    public void setListener(NataDataCollectListener listener) {
        mDataCollectListener = listener;
    }

    private class AllSensorEventListener implements SensorEventListener {
        long elapsedMagneticFieldNanoSeconds, lastNanoTimestampMagneticField;
        long elapsedGravityNanoSeconds, lastNanoTimestampGravity;
        long elapsedLinearAccelerationNanoSeconds, lastNanoTimestampLinearAcceleration;
        long totalSensorNanoSeconds = 0l;
        long timestampNanoSeconds;
        float durationSeconds;
        String dateTime;

        SimpleDateFormat fileTimeFormatUS = new SimpleDateFormat("yyyy:MM:dd,HH:mm:ss.SSS", Locale.US);

        float[] RotationMatrix = new float[9]; // RR not R since R is already used in setContentView(R.layout.activity_main);
        float[] InclinationMatrix = new float[9];  // Inclination matrix
        float[] latestGravity = new float[3];
        float[] latestMagneticField = new float[3];
        float[] A_D = new float[3]; // acceleration in device coordinates
        float[] A_W1 = new float[4]; // acceleration in World coordinates East, North, Sky, Flat
        float[] latestLinearAcceleration = new float[4];
        float[] latestAccelerometer = new float[3];
        float[] latestOrientation = new float[3];
        private boolean mLastAccelerometerSet = false;
        private boolean mLastMagnetometerSet = false;

        long start;
        long currentTimeMillis = 0;
        FileOutputStream logXYZcsvFile;
        BufferedOutputStream buffOut;

        float V_MA = 0f;
        int MA_Window = 20; // (2 * MA_Window + 1)
        float V_arr[];
        float P_arr[];
        float durationSeconds_arr[];
        int mWriteLoc;
        int mBufSize;

        public void init() {
            try {
                File file = new File(Constants.APP_DIR_ABSOLUTE_PATH + "/" + Constants.SENSOR_DATA_FILENAME);
                logXYZcsvFile = new FileOutputStream(file);
                buffOut = new BufferedOutputStream(logXYZcsvFile);
            } catch (Exception ex) {
                ex.printStackTrace();
            }

            mBufSize = MA_Window * 2 + 1;
            V_arr = new float[mBufSize];
            P_arr = new float[mBufSize];
            durationSeconds_arr = new float[mBufSize];
            mWriteLoc = 0;

            start = System.currentTimeMillis();
            elapsedGravityNanoSeconds = 0;
            elapsedGravityNanoSeconds = elapsedMagneticFieldNanoSeconds = elapsedLinearAccelerationNanoSeconds = 0;

            mSensorThread = new HandlerThread("sensor_thread"); //$NON-NLS-1$
            mSensorThread.start();
            mHandler = new Handler(mSensorThread.getLooper());

            SensorManager sensorManager = (SensorManager) NataDataCollectService.this.getSystemService(Context.SENSOR_SERVICE);

            sensorManager.registerListener(this, sensorManager.getDefaultSensor(Sensor.TYPE_GRAVITY), SensorManager.SENSOR_DELAY_FASTEST, mHandler);
            sensorManager.registerListener(this, sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD), SensorManager.SENSOR_DELAY_FASTEST, mHandler);
            sensorManager.registerListener(this, sensorManager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION), SensorManager.SENSOR_DELAY_FASTEST, mHandler);
            sensorManager.registerListener(this, sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER), SensorManager.SENSOR_DELAY_FASTEST, mHandler);
        }

        public void stop() {
            SensorManager sensorManager = (SensorManager) NataDataCollectService.this.getSystemService(Context.SENSOR_SERVICE);
            sensorManager.unregisterListener(this);

            try {
                buffOut.flush();
                buffOut.close();
                logXYZcsvFile.flush();
                logXYZcsvFile.close();
//                Log.d("VELOCITY", "from stop() goes a call to generateVelocityData()\n");
                generateVelocityData();
            } catch (Exception ex) {
                ex.printStackTrace();
            }

//  read file with V_MA column and write V_MA_HP column
//  V_MA_MP is the velocity after High Pass filter added to Moving Average filter.
//            try {
//                buffOut.flush();
//                buffOut.close();
//                logXYZcsvFile.flush();
//                logXYZcsvFile.close();
////                Log.d("VELOCITY", "from stop() goes a call to generateVelocityData()\n");
//                generateVelocityData();
//            } catch (Exception ex) {
//                ex.printStackTrace();
//            }
        }

        public void onSensorChanged(SensorEvent se) {
            Sensor sensor = se.sensor;
            float P = 0.0f;

            timestampNanoSeconds = se.timestamp;
            totalSensorNanoSeconds = totalSensorNanoSeconds + timestampNanoSeconds;
            currentTimeMillis = System.currentTimeMillis() - start;

            if (sensor.getType() == Sensor.TYPE_GRAVITY) {
                if (lastNanoTimestampGravity != 0)
                    elapsedGravityNanoSeconds = timestampNanoSeconds - lastNanoTimestampGravity;
                lastNanoTimestampGravity = timestampNanoSeconds;
                latestGravity = se.values.clone();
            } else if (sensor.getType() == Sensor.TYPE_MAGNETIC_FIELD) {
                elapsedMagneticFieldNanoSeconds = timestampNanoSeconds - lastNanoTimestampMagneticField;
                lastNanoTimestampMagneticField = timestampNanoSeconds;
                latestMagneticField = se.values.clone();
                mLastMagnetometerSet = true;
            } else if (sensor.getType() == Sensor.TYPE_ACCELEROMETER) {
                latestAccelerometer = se.values.clone();
                mLastAccelerometerSet = true;
            } else if (sensor.getType() == Sensor.TYPE_LINEAR_ACCELERATION) {
                elapsedLinearAccelerationNanoSeconds = timestampNanoSeconds - lastNanoTimestampLinearAcceleration;
                lastNanoTimestampLinearAcceleration = timestampNanoSeconds;
                A_D = se.values.clone();

                SensorManager.getRotationMatrix(RotationMatrix, InclinationMatrix, latestGravity, latestMagneticField);
                /**
                 * First method
                 * http://stackoverflow.com/questions/14963190/calculate-acceleration-in-reference-to-true-north/14988559#14988559
                 */
                A_W1[0] = RotationMatrix[0] * A_D[0] + RotationMatrix[1] * A_D[1] + RotationMatrix[2] * A_D[2];
                A_W1[1] = RotationMatrix[3] * A_D[0] + RotationMatrix[4] * A_D[1] + RotationMatrix[5] * A_D[2];
                A_W1[2] = RotationMatrix[6] * A_D[0] + RotationMatrix[7] * A_D[1] + RotationMatrix[8] * A_D[2];
                A_W1[3] = (float) Math.sqrt(A_W1[0] * A_W1[0] + A_W1[1] * A_W1[1]); // Acceleration on flat surface

                float E, N, C, NOC, POC, AZIMUTH;
                AZIMUTH = 5f; // difference between due North and direction of the pool lane.
                E = A_W1[0];  // East
                N = A_W1[1];  // North
                C = A_W1[3];  // Flat acceleration

//                    P =
//                    NOC = (float) Math.asin( E/C); // Azimuth of flat acceleration
                POC = 10;  // 10 degrees is a direction of UIC pool.

                // deviation of the direction of flat acceleration
                // from pool azimuth
//                    P = (float) (C * Math.cos(POC));  // proojection of flat acceleration onto pool direction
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

            durationSeconds = (float) elapsedGravityNanoSeconds / 1000000000; // TODO: change this back

            if (mLastAccelerometerSet && mLastMagnetometerSet) {
                float[] rotMatrix = new float[9];

                SensorManager.getRotationMatrix(rotMatrix, null, latestAccelerometer, latestMagneticField);
                SensorManager.getOrientation(rotMatrix, latestOrientation);
                Log.i("OrientationTestActivity", String.format("Orientation: %f, %f, %f",
                        latestOrientation[0], latestOrientation[1], latestOrientation[2]));
                mLastAccelerometerSet = mLastMagnetometerSet = false;
            }

            if (sensor.getType() == Sensor.TYPE_LINEAR_ACCELERATION) {

                String logStr = Float.toString((float) currentTimeMillis / 1000) + "," + Float.toString(durationSeconds) + "," +
                        String.format("%3.1f", latestLinearAcceleration[0]) + "," + String.format("%3.1f", latestLinearAcceleration[1]) + "," +
                        String.format("%3.1f", latestLinearAcceleration[2]) + "," + String.format("%3.1f", latestOrientation[1]*57.2958f) + "," +
                        String.format("%3.1f", latestOrientation[2]*57.2958f) + "," + String.format("%.5f", P) + "\n";

                try {
                    buffOut.write(logStr.getBytes());
                } catch (Exception ex) {
                    ex.printStackTrace();
                }

                mDataCollectListener.notifyData(latestGravity[0], latestGravity[1], latestGravity[2],
                        latestMagneticField[0], latestMagneticField[1], latestMagneticField[2],
                        latestLinearAcceleration[0], latestLinearAcceleration[1], latestLinearAcceleration[2], P);
            }
        }

        public void onAccuracyChanged(Sensor sensor, int accuracy) {
        }

        private void generateVelocityData() {
            try {
                File dataFile = new File(Constants.APP_DIR_ABSOLUTE_PATH + "/" + Constants.SENSOR_DATA_FILENAME);
                BufferedReader br;

                if (dataFile.canRead()) {
                    br = new BufferedReader(new FileReader(dataFile));

                    String line = null;
                    float V_MA;
                    StringBuilder sb = new StringBuilder();

                    do {
                        try {
                            line = br.readLine();
                        } catch (Exception e) {
                            line = null;
                        }

                        if ((line != null) && (!line.equals(""))) {
                            String[] sensorData = line.split(",");

                            P_arr[mWriteLoc] = Float.parseFloat(sensorData[7]);
                            durationSeconds_arr[mWriteLoc] = Float.parseFloat(sensorData[1]);
                            V_arr[mWriteLoc] = V_arr[getBufReadLoc(1)] + P_arr[mWriteLoc] * durationSeconds_arr[mWriteLoc];
                            V_MA = 0;

                            /* calculate velocity moving average */
                            for (int i = 1; i < 2 * MA_Window; i++) {
                                V_MA = V_MA + V_arr[getBufReadLoc(i)];
                            }
                            V_MA = V_MA / (2 * MA_Window + 1);

                            sb.append(line);
                            sb.append(",");
                            sb.append(Float.toString(V_MA));
                            sb.append("\n");
                            mWriteLoc = (mWriteLoc + 1) % mBufSize;
                        }
                    }
                    while (line != null);

                    try {
                        File outDataFile = new File(Constants.APP_DIR_ABSOLUTE_PATH + "/" + Constants.VELOCITY_SENSOR_DATA_FILENAME);
                        FileOutputStream os = new FileOutputStream(outDataFile);
                        os.write(sb.toString().getBytes());
                        os.close();
                    } catch (IOException e) {
                        e.printStackTrace();
                    }
                }
            } catch (Exception ex) {
            }
        }

        private int getBufReadLoc(int loc) {
            return ((mWriteLoc - (loc) >= 0) ? (mWriteLoc - loc) : (mBufSize + (mWriteLoc - (loc))));
        }
    }

    public interface NataDataCollectListener {
        public void notifyData(float gx, float gy, float gz, float mx, float my, float mz, float lax, float lay, float laz, float P);
    }
}


//    private void processData() {
//        File nataDataDir = getDocumentsStorageDir(context, "nataDataDir");
//        File nataDataFile = new File(nataDataDir, fileTime + ".csv");
//        if (nataDataFile.exists()){ nataDataFile.delete();}
//        // put together a header line
//        V_arr[0] = 0; // V0 = 0 Initial velocity = 0
//
//        logXYZcsv[0] = "DartFishT,   Num,      date,        time,  time delta sec, gravX, gravY, gravZ,  magX,  magY,  magZ, linaX, linaY, linaZ, aEast,aNorth,  aZen,     P,  V_MA,";
//
//        for (int i = 1; i < num_LINEAR_ACCELERATION_Events; i++) {
//            V_arr[i] = V_arr[i-1] + P_arr [i] * durationSeconds_arr[i];
//        }
//        // write data into file
//        for (int i = 0; i < num_LINEAR_ACCELERATION_Events; i++) {
//            // calculate moving average for P[i]
//            V_MA = 0;
//            for (int j = i - MA_Window; ((j>0) && (j <= (i+MA_Window)) && (j < num_LINEAR_ACCELERATION_Events)); j++){
//                V_MA = V_MA + V_arr[j];
//            }
//            V_MA = V_MA / (2 * MA_Window + 1);
//
//            if (i>0) {
//                oneLine = logXYZcsv[i] + String.format(Locale.US, "%6.2f,", V_MA) + "\n";
//            }else{
//                oneLine = logXYZcsv[i] + "\n";
//            }
//            try {
//                BufferedOutputStream nataDataBufferedOutputStream =
//                        new BufferedOutputStream(new FileOutputStream(nataDataFile, true));
//                nataDataBufferedOutputStream.write(oneLine.getBytes(), 0,
//                        (oneLine.getBytes().length));
//                nataDataBufferedOutputStream.flush();
//                nataDataBufferedOutputStream.close();
//            } catch (FileNotFoundException e) {
//                e.printStackTrace();
//            } catch (IOException e) {
//                Log.d("WRITABLE", "nataDataBufferedOutputStream.write(byteData) FAILED to write: " +
//                        e.toString() + "\n");
//                e.printStackTrace();
//            }
//            oneLine = "";
//        }
//        Log.d("WRITABLE", "Done Writing to File\n");
//    }

//            File nataDataDir = getDocumentsStorageDir(context, "nataDataDir");
//            File nataDataFile = new File(nataDataDir, fileTime + ".csv");
//            if (nataDataFile.exists()){ nataDataFile.delete();}
//            // put together a header line
//            V_arr[0] = 0; // V0 = 0 Initial velocity = 0
//
//            for (int i = 1; i < num_LINEAR_ACCELERATION_Events; i++) {
//                V_arr[i] = V_arr[i-1] + P_arr [i] * durationSeconds_arr[i];
//            }
//            // write data into file
//            for (int i = 0; i < num_LINEAR_ACCELERATION_Events; i++) {
//                // calculate moving average for P[i]
//                V_MA = 0;
//                for (int j = i - MA_Window; ((j>0) && (j <= (i+MA_Window)) && (j < num_LINEAR_ACCELERATION_Events)); j++){
//                    V_MA = V_MA + V_arr[j];
//                }
//                V_MA = V_MA / (2 * MA_Window + 1);
//
//                if (i>0) {
//                    oneLine = logXYZcsv[i] + String.format(Locale.US, "%6.2f,", V_MA) + "\n";
//                }else{
//                    oneLine = logXYZcsv[i] + "\n";
//                }
//                try {
//                    BufferedOutputStream nataDataBufferedOutputStream =
//                            new BufferedOutputStream(new FileOutputStream(nataDataFile, true));
//                    nataDataBufferedOutputStream.write(oneLine.getBytes(), 0,
//                            (oneLine.getBytes().length));
//                    nataDataBufferedOutputStream.flush();
//                    nataDataBufferedOutputStream.close();
//                } catch (FileNotFoundException e) {
//                    e.printStackTrace();
//                } catch (IOException e) {
//                    Log.d("WRITABLE", "nataDataBufferedOutputStream.write(byteData) FAILED to write: " +
//                            e.toString() + "\n");
//                    e.printStackTrace();
//                }
//                oneLine = "";
//            }
//            Log.d("WRITABLE", "Done Writing to File\n");
