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
import android.os.PowerManager;

import androidx.core.app.NotificationCompat;

import org.apache.log4j.Logger;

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
    private String mSensorDataFilePath;
    /** Added fields of each row: linear acceleration, gravity, gyroscope, pressure, dt (plan of 2026-12-09). */
    private final SensorCsvRow mRow = new SensorCsvRow();
    /** The .csv of the recording in progress, written while it runs. */
    private SensorCsvFile mCsvFile;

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
        String channelId = "nata_data_collect";
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            android.app.NotificationChannel channel = new android.app.NotificationChannel(
                    channelId, "Sensor capture", android.app.NotificationManager.IMPORTANCE_LOW);
            ((android.app.NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE))
                    .createNotificationChannel(channel);
        }
        Notification notification = new NotificationCompat.Builder(this, channelId)
                .setOngoing(true)
                .setContentTitle("Nat-Sensor")
                .setContentText("Sensor capture service running")
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .build();
        startForeground(101,  notification);

        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        PowerManager.WakeLock wakelock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, getClass().getCanonicalName());
        wakelock.acquire();

        return START_STICKY;
    }

    private final IBinder mBinder = new LocalBinder();

    public void startCollection(String filePath, boolean useBatched) {
        // A start while a collection is in progress first ends that collection and its file.
        if (mSensorEventListener != null)
            mSensorEventListener.stop();
        mSensorDataFilePath = filePath;
        mSensorEventListener = new AllSensorEventListener();
        mSensorEventListener.init(useBatched);
    }

    public void stopCollection() {
        if (mSensorEventListener != null)
            mSensorEventListener.stop();
    }

    public void setListener(NataDataCollectListener listener) {
        mDataCollectListener = listener;
    }

    private class AllSensorEventListener implements SensorEventListener {
        //        long elapsedMagneticFieldNanoSeconds, lastNanoTimestampMagneticField;
//        long elapsedGravityNanoSeconds, lastNanoTimestampGravity;
        long elapsedLinearAccelerationNanoSeconds, lastNanoTimestampLinearAcceleration = 0;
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

        float V_MA = 0f;
        int MA_Window = 20; // (2 * MA_Window + 1)
        float POC;  // direction pool.
        float V_arr[];
        float P_arr[];
        float durationSeconds_arr[];
        int mWriteLoc;
        int mBufSize;

        public void init(boolean useBatched) {
            mLastAccelerometerSet = false;
            mLastMagnetometerSet = false;
            mRow.reset();

            mBufSize = MA_Window * 2 + 1;
            V_arr = new float[mBufSize];
            P_arr = new float[mBufSize];
            durationSeconds_arr = new float[mBufSize];
            mWriteLoc = 0;

            SensorCaptureSettings scs = new SensorCaptureSettings();
            POC = scs.getHeadingSetting();

            start = System.currentTimeMillis();
            mCsvFile = new SensorCsvFile(mSensorDataFilePath);
            mCsvFile.open(start, (int) POC);
//            elapsedGravityNanoSeconds = elapsedMagneticFieldNanoSeconds = elapsedLinearAccelerationNanoSeconds = 0;
            elapsedLinearAccelerationNanoSeconds = 0;

            SensorManager sensorManager = (SensorManager) NataDataCollectService.this.getSystemService(Context.SENSOR_SERVICE);

            if (useBatched) {
                int maxReportLatencyUs = 500000; //0.5 sec
                int sampleRate = 200; //200 Hz

                int periodUs = Math.round(1000f / sampleRate) * 1000;
                register(sensorManager, Sensor.TYPE_GRAVITY, periodUs, maxReportLatencyUs, null);
                register(sensorManager, Sensor.TYPE_MAGNETIC_FIELD, periodUs, maxReportLatencyUs, null);
                register(sensorManager, Sensor.TYPE_LINEAR_ACCELERATION, periodUs, maxReportLatencyUs, null);
                register(sensorManager, Sensor.TYPE_ACCELEROMETER, periodUs, maxReportLatencyUs, null);
                registerNoLatency(sensorManager, Sensor.TYPE_GYROSCOPE, null);
                registerNoLatency(sensorManager, Sensor.TYPE_PRESSURE, null);
            } else {
                /* https://stackoverflow.com/questions/3286815/sensoreventlistener-in-separate-thread */
                mSensorThread = new HandlerThread("sensor_thread", Thread.MAX_PRIORITY); //$NON-NLS-1$
                mSensorThread.start();
                mHandler = new Handler(mSensorThread.getLooper());

                register(sensorManager, Sensor.TYPE_GRAVITY, SensorManager.SENSOR_DELAY_FASTEST, 0, mHandler);
                register(sensorManager, Sensor.TYPE_MAGNETIC_FIELD, SensorManager.SENSOR_DELAY_NORMAL, 0, mHandler);
                register(sensorManager, Sensor.TYPE_LINEAR_ACCELERATION, SensorManager.SENSOR_DELAY_FASTEST, 0, mHandler);
                register(sensorManager, Sensor.TYPE_ACCELEROMETER, SensorManager.SENSOR_DELAY_FASTEST, 0, mHandler);
                registerNoLatency(sensorManager, Sensor.TYPE_GYROSCOPE, mHandler);
                registerNoLatency(sensorManager, Sensor.TYPE_PRESSURE, mHandler);
            }
        }

        /**
         * Gyroscope and pressure: no report latency (a reading written into a row must not wait
         * in the sensor's buffer); asked for 5,000 us, or the sensor's own shortest period where
         * that is longer (asked for less than it can deliver, a sensor stamps its readings wrongly).
         */
        private void registerNoLatency(SensorManager sm, int type, Handler handler) {
            Sensor sensor = sm.getDefaultSensor(type);
            int periodUs = (sensor != null) ? Math.max(5000, sensor.getMinDelay()) : 5000;
            register(sm, type, periodUs, 0, handler);
        }

        /** Registers one sensor and writes one log line: name, vendor, period asked, shortest period, accepted. */
        private void register(SensorManager sm, int type, int periodUs, int latencyUs, Handler handler) {
            Sensor sensor = sm.getDefaultSensor(type);
            if (sensor == null) {
                mLog.warn("Sensor type " + type + " not available");
                return;
            }
            boolean accepted = (handler != null)
                    ? sm.registerListener(this, sensor, periodUs, latencyUs, handler)
                    : sm.registerListener(this, sensor, periodUs, latencyUs);
            mLog.info("Sensor " + sensor.getName() + " (" + sensor.getVendor() + "): asked " + periodUs
                    + " us, latency " + latencyUs + " us, minDelay " + sensor.getMinDelay() + " us, accepted " + accepted);
        }

        public void stop() {
            SensorManager sensorManager = (SensorManager) NataDataCollectService.this.getSystemService(Context.SENSOR_SERVICE);
            sensorManager.unregisterListener(this);

            // The rows are in the file already; close it and rename it from .csv.part to .csv.
            if (mCsvFile != null) {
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
                latestGravity = se.values.clone();
                mRow.onGravity(se.values, timestampNanoSeconds);
            } else if (sensor.getType() == Sensor.TYPE_GYROSCOPE) {
                mRow.onGyro(se.values, timestampNanoSeconds);
            } else if (sensor.getType() == Sensor.TYPE_PRESSURE) {
                mRow.onPressure(se.values[0], timestampNanoSeconds);
            } else if (sensor.getType() == Sensor.TYPE_MAGNETIC_FIELD) {
//                elapsedMagneticFieldNanoSeconds = timestampNanoSeconds - lastNanoTimestampMagneticField;
//                lastNanoTimestampMagneticField = timestampNanoSeconds;
                latestMagneticField = se.values.clone();
                mLastMagnetometerSet = true;
            } else if (sensor.getType() == Sensor.TYPE_ACCELEROMETER) {
                latestAccelerometer = se.values.clone();
                mLastAccelerometerSet = true;
            } else if (sensor.getType() == Sensor.TYPE_LINEAR_ACCELERATION) {
                if (lastNanoTimestampLinearAcceleration == 0)
                    elapsedLinearAccelerationNanoSeconds = 0;
                else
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
            }

            if (sensor.getType() == Sensor.TYPE_LINEAR_ACCELERATION) {

                // The six present fields as before, then the added fields of SensorCsvRow.
                String logStr = String.format("%f,%f,%3.1f,%3.1f,%3.1f,%.5f", (float) currentTimeMillis / 1000, durationSeconds,
                        (float)(Math.toDegrees(latestOrientation[0])+360)%360, latestOrientation[1]*57.2958f, latestOrientation[2]*57.2958f, P);

                StringBuilder row = new StringBuilder(160).append(logStr);
                mRow.appendTo(row, A_D, timestampNanoSeconds);
                if (mCsvFile != null)
                    mCsvFile.writeLine(row);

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

    public interface NataDataCollectListener {
        public void notifyData(float gx, float gy, float gz, float mx, float my, float mz, float lax, float lay, float laz, float P);
    }
}
