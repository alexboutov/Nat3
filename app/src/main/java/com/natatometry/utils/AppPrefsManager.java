package com.natatometry.utils;

import android.content.SharedPreferences;

import com.natatometry.BaseApp;
import com.natatometry.Constants;

/**
 * Created by Keller on 11/29/2018.
 */

public class AppPrefsManager {
    private static AppPrefsManager mInstance = null;
    private static boolean mDisplayPitch;
    private static boolean mDisplayRoll;
    private static boolean mDisplayAccel;
    private static boolean mDisplayDecel;

    private AppPrefsManager() {
        SharedPreferences settings = BaseApp.getContext().getSharedPreferences(Constants.APP_PREFS, 0);

        mDisplayPitch = settings.getBoolean(Constants.APP_PREF_DISP_PITCH, false);
        mDisplayRoll = settings.getBoolean(Constants.APP_PREF_DISP_ROLL, false);
        mDisplayAccel = settings.getBoolean(Constants.APP_PREF_DISP_ACCEL, true);
        mDisplayDecel = settings.getBoolean(Constants.APP_PREF_DISP_DECEL, true);
    }

    public static AppPrefsManager instance() {
        if (mInstance == null)
            mInstance = new AppPrefsManager();

        return mInstance;
    }

    public boolean displayPitch() {
        return mDisplayPitch;
    }

    public void setDisplayPitch(boolean dispPitch) {
        SharedPreferences settings = BaseApp.getContext().getSharedPreferences(Constants.APP_PREFS, 0);
        SharedPreferences.Editor editor = settings.edit();

        editor.putBoolean(Constants.APP_PREF_DISP_PITCH, dispPitch);
        editor.commit();  // Commit the edits!
        mDisplayPitch = dispPitch;
    }

    public boolean displayRoll() {
        return mDisplayRoll;
    }

    public void setDisplayRoll(boolean dispRoll) {
        SharedPreferences settings = BaseApp.getContext().getSharedPreferences(Constants.APP_PREFS, 0);
        SharedPreferences.Editor editor = settings.edit();

        editor.putBoolean(Constants.APP_PREF_DISP_ROLL, dispRoll);
        editor.commit();  // Commit the edits!
        mDisplayRoll = dispRoll;
    }

    public boolean displayAccel() {
        return mDisplayAccel;
    }

    public void setDisplayAccel(boolean dispAccel) {
        SharedPreferences settings = BaseApp.getContext().getSharedPreferences(Constants.APP_PREFS, 0);
        SharedPreferences.Editor editor = settings.edit();

        editor.putBoolean(Constants.APP_PREF_DISP_ACCEL, dispAccel);
        editor.commit();  // Commit the edits!
        mDisplayAccel = dispAccel;
    }

    public boolean displayDecel() {
        return mDisplayDecel;
    }

    public void setDisplayDecel(boolean dispDecel) {
        SharedPreferences settings = BaseApp.getContext().getSharedPreferences(Constants.APP_PREFS, 0);
        SharedPreferences.Editor editor = settings.edit();

        editor.putBoolean(Constants.APP_PREF_DISP_DECEL, dispDecel);
        editor.commit();  // Commit the edits!
        mDisplayDecel = dispDecel;
    }
}
