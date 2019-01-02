package com.natatometry;

import android.app.Application;
import android.content.Context;

/**
 * Created by Keller on 3/21/2017.
 */

public class BaseApp extends Application {
    private static BaseApp mInstance;
    private int mSensorDuration;
    private float mVelAvgPerCycle;
    private boolean mNorth;

    public static BaseApp instance()
    {
        return mInstance;
    }

    public static Context getContext()
    {
        return mInstance.getApplicationContext();
    }

    @Override
    public void onCreate() {
        mInstance = this;
        super.onCreate();
    }

    public int getSensorDuration() {
        return mSensorDuration;
    }

    public void setSensorDuration(int sensorDuration) {
        this.mSensorDuration = sensorDuration;
    }

    public float getVelAvgPerCycle() {
        return mVelAvgPerCycle;
    }

    public void setVelAvgPerCycle(float mVelAvgPerCycle) {
        this.mVelAvgPerCycle = mVelAvgPerCycle;
    }

    public boolean isNorth() {
        return mNorth;
    }

    public void setNorth(boolean mNorth) {
        this.mNorth = mNorth;
    }
}
