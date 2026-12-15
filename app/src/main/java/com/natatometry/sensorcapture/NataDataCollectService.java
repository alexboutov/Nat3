package com.natatometry.sensorcapture;

import android.app.Notification;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Binder;
import android.os.IBinder;
import android.os.PowerManager;

import androidx.core.app.NotificationCompat;

/**
 * Created by alex.boutov@gmail.com on 2/20/2017.
 * making change to test merging branches in Source Tree.
 *
 * Refactor stage R1 (2026-12-13): the sensor listener is now SensorRowListener, with
 * SensorRegistration and SensorProjection. This file keeps the service itself.
 */

public class NataDataCollectService extends Service {
    private SensorRowListener mSensorEventListener;
    private NataDataCollectListener mDataCollectListener;
    private String mSensorDataFilePath;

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
                .setContentTitle(getApplicationInfo().loadLabel(getPackageManager()))   // the app's name: KARP-Watch, KARP-Sensor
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
        mSensorEventListener = new SensorRowListener(this, mSensorDataFilePath);
        mSensorEventListener.init(useBatched);
    }

    public void stopCollection() {
        if (mSensorEventListener != null)
            mSensorEventListener.stop();
    }

    public void setListener(NataDataCollectListener listener) {
        mDataCollectListener = listener;
    }

    public interface NataDataCollectListener {
        public void notifyData(float gx, float gy, float gz, float mx, float my, float mz, float lax, float lay, float laz, float P);
    }
}
