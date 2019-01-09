package com.natatometry;

import android.content.SharedPreferences;

import org.apache.commons.io.FilenameUtils;

/**
 * Created by Keller on 1/8/2019.
 */

public class SwimSession {

    private String mSensorDataFilePath;
    private String mBaseName;

    private SwimSession() { }

    public SwimSession(String sensorDataFilePath) {
        mSensorDataFilePath = sensorDataFilePath;
        mBaseName = FilenameUtils.getBaseName(sensorDataFilePath);
    }

    public String getSensorDataFilePath() {
        return mSensorDataFilePath;
    }

    public float getStartDataNormTime() {
        SharedPreferences settings = BaseApp.getContext().getSharedPreferences(Constants.APP_PREFS, 0);
        float startTime = settings.getFloat(getSessionPref(Constants.APP_PREF_START_TIME), 0.0f);

        return startTime;
    }

    public float getStopDataNormTime() {
        SharedPreferences settings = BaseApp.getContext().getSharedPreferences(Constants.APP_PREFS, 0);
        float stopTime = settings.getFloat(getSessionPref(Constants.APP_PREF_STOP_TIME), 0.0f);

        return stopTime;
    }

    public void setStartDataNormTime(float time) {
        SharedPreferences settings = BaseApp.getContext().getSharedPreferences(Constants.APP_PREFS, 0);
        SharedPreferences.Editor editor = settings.edit();

        editor.putFloat(getSessionPref(Constants.APP_PREF_START_TIME), time);
        editor.commit();
    }

    public void setStopDataNormTime(float time) {
        SharedPreferences settings = BaseApp.getContext().getSharedPreferences(Constants.APP_PREFS, 0);
        SharedPreferences.Editor editor = settings.edit();

        editor.putFloat(getSessionPref(Constants.APP_PREF_STOP_TIME), time);
        editor.commit();
    }

    public boolean isNorth()
    {
        SharedPreferences settings = BaseApp.getContext().getSharedPreferences(Constants.APP_PREFS, 0);
        boolean isNorth = settings.getBoolean(getSessionPref(Constants.APP_PREF_IS_NORTH), false);

        return isNorth;
    }

    public void setIsNorth(boolean isNorth) {
        SharedPreferences settings = BaseApp.getContext().getSharedPreferences(Constants.APP_PREFS, 0);
        SharedPreferences.Editor editor = settings.edit();

        editor.putBoolean(getSessionPref(Constants.APP_PREF_IS_NORTH), isNorth);
        editor.commit();
    }

    public float getVelAvgPerCycle() {
        SharedPreferences settings = BaseApp.getContext().getSharedPreferences(Constants.APP_PREFS, 0);
        float avgVel = settings.getFloat(getSessionPref(Constants.APP_PREF_AVG_VEL), 0.0f);

        return avgVel;
    }

    public void setVelAvgPerCycle(float avgVel) {
        SharedPreferences settings = BaseApp.getContext().getSharedPreferences(Constants.APP_PREFS, 0);
        SharedPreferences.Editor editor = settings.edit();

        editor.putFloat(getSessionPref(Constants.APP_PREF_AVG_VEL), avgVel);
        editor.commit();
    }

    public float getSyncOffset() {
        SharedPreferences settings = BaseApp.getContext().getSharedPreferences(Constants.APP_PREFS, 0);
        float syncOffset = settings.getFloat(getSessionPref(Constants.APP_PREF_SYNC_OFFSET), 0.0f);

        return syncOffset;
    }

    public void setSyncOffset(float syncOffset) {
        SharedPreferences settings = BaseApp.getContext().getSharedPreferences(Constants.APP_PREFS, 0);
        SharedPreferences.Editor editor = settings.edit();

        editor.putFloat(getSessionPref(Constants.APP_PREF_SYNC_OFFSET), syncOffset);
        editor.commit();
    }

    private String getSessionPref(String prefBase) {
        return prefBase + "." + mBaseName;
    }
}
