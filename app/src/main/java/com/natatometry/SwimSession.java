package com.natatometry;

import android.content.SharedPreferences;

import org.apache.commons.io.FilenameUtils;

/**
 * Created by Keller on 1/8/2019.
 */

public class SwimSession {

    private String mSensorDataFilePath;
    private String mBaseName;

    public static final String APP_PREFS = "com.natatometry.app_prefs";
    public static final String APP_PREF_START_TIME = APP_PREFS + "." + "start_time";
    public static final String APP_PREF_STOP_TIME = APP_PREFS + "." + "stop_time";
    public static final String APP_PREF_IS_FORWARD = APP_PREFS + "." + "is_north";
    public static final String APP_PREF_AVG_VEL = APP_PREFS + "." + "avg_vel";
    public static final String APP_PREF_VEL_MOVE_AVG_WINDOW = APP_PREFS + "." + "vel_move_avg_window";
    public static final String APP_PREF_LA_MOVE_AVG_WINDOW = APP_PREFS + "." + "la_move_avg_window";
    public static final String APP_PREF_SYNC_OFFSET = APP_PREFS + "." + "sync_offset";
    public static final String APP_PREF_SESSION_NAME = APP_PREFS + "." + "session_name";

    private SwimSession() { }

    public SwimSession(String sensorDataFilePath) {
        mSensorDataFilePath = sensorDataFilePath;
        mBaseName = FilenameUtils.getBaseName(sensorDataFilePath);
    }

    public void delete() {
        SharedPreferences settings = BaseApp.getContext().getSharedPreferences(APP_PREFS, 0);
        SharedPreferences.Editor editor = settings.edit();

        editor.remove(getSessionPref(APP_PREF_START_TIME));
        editor.remove(getSessionPref(APP_PREF_STOP_TIME));
        editor.remove(getSessionPref(APP_PREF_IS_FORWARD));
        editor.remove(getSessionPref(APP_PREF_AVG_VEL));
        editor.remove(getSessionPref(APP_PREF_VEL_MOVE_AVG_WINDOW));
        editor.remove(getSessionPref(APP_PREF_SYNC_OFFSET));
        editor.remove(getSessionPref(APP_PREF_SESSION_NAME));
        editor.commit();
    }

    public boolean isValidParams() {
        SharedPreferences settings = BaseApp.getContext().getSharedPreferences(APP_PREFS, 0);
        return settings.contains(getSessionPref(APP_PREF_IS_FORWARD));
    }

    public String getSensorDataFilePath() {
        return mSensorDataFilePath;
    }

    public String getBaseName() { return mBaseName; }

    public float getStartDataNormTime() {
        SharedPreferences settings = BaseApp.getContext().getSharedPreferences(APP_PREFS, 0);
        float startTime = settings.getFloat(getSessionPref(APP_PREF_START_TIME), 0.0f);

        return startTime;
    }

    public float getStopDataNormTime() {
        SharedPreferences settings = BaseApp.getContext().getSharedPreferences(APP_PREFS, 0);
        float stopTime = settings.getFloat(getSessionPref(APP_PREF_STOP_TIME), 0.0f);

        return stopTime;
    }

    public void setStartDataNormTime(float time) {
        SharedPreferences settings = BaseApp.getContext().getSharedPreferences(APP_PREFS, 0);
        SharedPreferences.Editor editor = settings.edit();

        editor.putFloat(getSessionPref(APP_PREF_START_TIME), time);
        editor.commit();
    }

    public void setStopDataNormTime(float time) {
        SharedPreferences settings = BaseApp.getContext().getSharedPreferences(APP_PREFS, 0);
        SharedPreferences.Editor editor = settings.edit();

        editor.putFloat(getSessionPref(APP_PREF_STOP_TIME), time);
        editor.commit();
    }

    public boolean isForward()
    {
        SharedPreferences settings = BaseApp.getContext().getSharedPreferences(APP_PREFS, 0);
        boolean isForward = settings.getBoolean(getSessionPref(APP_PREF_IS_FORWARD), false);

        return isForward;
    }

    public void setIsForward(boolean isForward) {
        SharedPreferences settings = BaseApp.getContext().getSharedPreferences(APP_PREFS, 0);
        SharedPreferences.Editor editor = settings.edit();

        editor.putBoolean(getSessionPref(APP_PREF_IS_FORWARD), isForward);
        editor.commit();
    }

    public float getVelAvgPerCycle() {
        SharedPreferences settings = BaseApp.getContext().getSharedPreferences(APP_PREFS, 0);
        float avgVel = settings.getFloat(getSessionPref(APP_PREF_AVG_VEL), 0.0f);

        return avgVel;
    }

    public void setVelAvgPerCycle(float avgVel) {
        SharedPreferences settings = BaseApp.getContext().getSharedPreferences(APP_PREFS, 0);
        SharedPreferences.Editor editor = settings.edit();

        editor.putFloat(getSessionPref(APP_PREF_AVG_VEL), avgVel);
        editor.commit();
    }

    public int getVelMoveAvgWindow() {
        SharedPreferences settings = BaseApp.getContext().getSharedPreferences(APP_PREFS, 0);
        int moveAvgWindow = settings.getInt(getSessionPref(APP_PREF_VEL_MOVE_AVG_WINDOW), 20);

        return moveAvgWindow;
    }

    public void setVelMoveAvgWindow(int moveAvgWindow) {
        SharedPreferences settings = BaseApp.getContext().getSharedPreferences(APP_PREFS, 0);
        SharedPreferences.Editor editor = settings.edit();

        editor.putInt(getSessionPref(APP_PREF_VEL_MOVE_AVG_WINDOW), moveAvgWindow);
        editor.commit();
    }

    public int getLaMoveAvgWindow() {
        SharedPreferences settings = BaseApp.getContext().getSharedPreferences(APP_PREFS, 0);
        int moveAvgWindow = settings.getInt(getSessionPref(APP_PREF_LA_MOVE_AVG_WINDOW), 20);

        return moveAvgWindow;
    }

    public void setLaMoveAvgWindow(int moveAvgWindow) {
        SharedPreferences settings = BaseApp.getContext().getSharedPreferences(APP_PREFS, 0);
        SharedPreferences.Editor editor = settings.edit();

        editor.putInt(getSessionPref(APP_PREF_LA_MOVE_AVG_WINDOW), moveAvgWindow);
        editor.commit();
    }

    public float getSyncOffset() {
        SharedPreferences settings = BaseApp.getContext().getSharedPreferences(APP_PREFS, 0);
        float syncOffset = settings.getFloat(getSessionPref(APP_PREF_SYNC_OFFSET), 0.0f);

        return syncOffset;
    }

    public void setSyncOffset(float syncOffset) {
        SharedPreferences settings = BaseApp.getContext().getSharedPreferences(APP_PREFS, 0);
        SharedPreferences.Editor editor = settings.edit();

        editor.putFloat(getSessionPref(APP_PREF_SYNC_OFFSET), syncOffset);
        editor.commit();
    }

    public String getSessionName() {
        SharedPreferences settings = BaseApp.getContext().getSharedPreferences(APP_PREFS, 0);
        String sessionName = settings.getString(getSessionPref(APP_PREF_SESSION_NAME), mBaseName);

        return sessionName;
    }

    public void setSessionName(String sessionName) {
        SharedPreferences settings = BaseApp.getContext().getSharedPreferences(APP_PREFS, 0);
        SharedPreferences.Editor editor = settings.edit();

        editor.putString(getSessionPref(APP_PREF_SESSION_NAME), sessionName);
        editor.commit();
    }

    private String getSessionPref(String prefBase) {
        return prefBase + "." + mBaseName;
    }
}
