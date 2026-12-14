package com.natatometry.sensorcapture;

import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Handler;
import android.os.HandlerThread;

import org.apache.log4j.Logger;

/**
 * Registration of the sensors of one recording, in the two forms of the start.
 *
 * Moved out of NataDataCollectService (refactor stage R1, 2026-12-13); the registration is not
 * changed. The log lines keep the service's name.
 */
class SensorRegistration {
    private final Logger mLog = Logger.getLogger(NataDataCollectService.class);

    private final Context mContext;
    private final SensorEventListener mListener;
    private HandlerThread mSensorThread;
    private Handler mHandler;

    SensorRegistration(Context context, SensorEventListener listener) {
        mContext = context;
        mListener = listener;
    }

    /**
     * useBatched true: a recording started from Nat3-Video (readings handled on the app's main
     * thread). useBatched false: a recording started with the START button (fastest rate, on a
     * thread of its own).
     */
    void start(boolean useBatched) {
        SensorManager sensorManager = (SensorManager) mContext.getSystemService(Context.SENSOR_SERVICE);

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
                ? sm.registerListener(mListener, sensor, periodUs, latencyUs, handler)
                : sm.registerListener(mListener, sensor, periodUs, latencyUs);
        mLog.info("Sensor " + sensor.getName() + " (" + sensor.getVendor() + "): asked " + periodUs
                + " us, latency " + latencyUs + " us, minDelay " + sensor.getMinDelay() + " us, accepted " + accepted);
    }

    /** Ends the delivery of readings to the listener. */
    void stop() {
        SensorManager sensorManager = (SensorManager) mContext.getSystemService(Context.SENSOR_SERVICE);
        sensorManager.unregisterListener(mListener);
    }
}
