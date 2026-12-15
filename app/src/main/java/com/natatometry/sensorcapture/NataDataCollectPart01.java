package com.natatometry.sensorcapture;

import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Handler;
import android.os.HandlerThread;
import org.apache.log4j.Logger;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Locale;

/** NataDataCollect, part 1 of 2 (code moved from NataDataCollect.java on 2026-12-15, not changed): the fields,
 * setListener, NataDataCollectListener, AllSensorEventListenerPart1.
 */
public abstract class NataDataCollectPart01 {
    final Logger mLog = Logger.getLogger(NataDataCollectService.class);

    Context mMainActivity;
    NataDataCollectListener mDataCollectListener;
    HandlerThread mSensorThread;
    Handler mHandler;
    String mSensorDataFilePath;
    StringBuilder mSensorDataSb;

    public void setListener(NataDataCollectListener listener) {
        mDataCollectListener = listener;
    }
    /** AllSensorEventListener, part 1 of 2 (code moved, not changed). */
    abstract class AllSensorEventListenerPart1 implements SensorEventListener {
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
        boolean mLastAccelerometerSet = false;
        boolean mLastMagnetometerSet = false;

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

        public void init() {
            mSensorDataSb = new StringBuilder();
            mLastAccelerometerSet = false;
            mLastMagnetometerSet = false;

            mSensorDataSb.append("timestamp,duration,heading,pitch,roll,P");
            mSensorDataSb.append(System.getProperty("line.separator"));

            mBufSize = MA_Window * 2 + 1;
            V_arr = new float[mBufSize];
            P_arr = new float[mBufSize];
            durationSeconds_arr = new float[mBufSize];
            mWriteLoc = 0;

            SensorCaptureSettings scs = new SensorCaptureSettings();
            POC = scs.getHeadingSetting();

            start = System.currentTimeMillis();
//            elapsedGravityNanoSeconds = elapsedMagneticFieldNanoSeconds = elapsedLinearAccelerationNanoSeconds = 0;
            elapsedLinearAccelerationNanoSeconds = 0;

            /* https://stackoverflow.com/questions/3286815/sensoreventlistener-in-separate-thread */
            mSensorThread = new HandlerThread("sensor_thread", Thread.MAX_PRIORITY); //$NON-NLS-1$
            mSensorThread.start();
            mHandler = new Handler(mSensorThread.getLooper());

            SensorManager sensorManager = (SensorManager) mMainActivity.getSystemService(Context.SENSOR_SERVICE);

            sensorManager.registerListener(this, sensorManager.getDefaultSensor(Sensor.TYPE_GRAVITY), SensorManager.SENSOR_DELAY_FASTEST, mHandler);
            sensorManager.registerListener(this, sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD), SensorManager.SENSOR_DELAY_FASTEST, mHandler);
            sensorManager.registerListener(this, sensorManager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION), SensorManager.SENSOR_DELAY_FASTEST, mHandler);
            sensorManager.registerListener(this, sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER), SensorManager.SENSOR_DELAY_FASTEST, mHandler);
        }

        public void stop() {
            SensorManager sensorManager = (SensorManager) mMainActivity.getSystemService(Context.SENSOR_SERVICE);
            sensorManager.unregisterListener(this);

            File file = new File(mSensorDataFilePath);
            BufferedWriter writer = null;
            try {
                writer = new BufferedWriter(new FileWriter(file));
                writer.write(mSensorDataSb.toString());
            } catch (IOException e) {
                e.printStackTrace();
            } finally {
                if (writer != null) {
                    try {
                        writer.close();
                    } catch (IOException e) {
                        e.printStackTrace();
                    }
                }
            }
        }
    }

    public interface NataDataCollectListener {
        public void notifyData(float gx, float gy, float gz, float mx, float my, float mz, float lax, float lay, float laz, float P);
    }
}
