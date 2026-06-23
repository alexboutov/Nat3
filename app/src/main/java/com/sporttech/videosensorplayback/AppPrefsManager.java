package com.sporttech.videosensorplayback;

/**
 * Created by Keller on 11/29/2018.
 */

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Created by Keller on 11/29/2018.
 */

public class AppPrefsManager {
    private static AppPrefsManager mInstance = null;
    private static Context mContext;
    private static boolean mDisplayPitch;
    private static boolean mDisplayRoll;
    private static boolean mDisplayAccel;
    private static boolean mDisplayDecel;
    private static boolean mDisplayPlpf;
    private static boolean mDisplayThreshPlus;
    private static boolean mDisplayThreshMinus;
    private static boolean mDisplayVelocity;
    private static int mVertScale;
    private static int mHorizScale;

    public static final String APP_PREFS = "com.sporttech.videosensorplayback.app_prefs";
    public static final String APP_PREF_DISP_PITCH = APP_PREFS + "." + "disp_pitch";
    public static final String APP_PREF_DISP_ROLL = APP_PREFS + "." + "disp_roll";
    public static final String APP_PREF_DISP_ACCEL = APP_PREFS + "." + "disp_accel";
    public static final String APP_PREF_DISP_DECEL = APP_PREFS + "." + "disp_decel";
    public static final String APP_PREF_DISP_PLPF = APP_PREFS + "." + "disp_plpf";
    public static final String APP_PREF_DISP_THRESH_PLUS = APP_PREFS + "." + "disp_thresh_plus";
    public static final String APP_PREF_DISP_THRESH_MINUS = APP_PREFS + "." + "disp_thresh_minus";
    public static final String APP_PREF_DISP_VEL = APP_PREFS + "." + "disp_vel";
    public static final String APP_PREF_VERT_SCALE = APP_PREFS + "." + "vert_scale";
    public static final String APP_PREF_HORIZ_SCALE = APP_PREFS + "." + "horiz_scale";


    private AppPrefsManager() {
        SharedPreferences settings = mContext.getSharedPreferences(APP_PREFS, 0);

        mDisplayPitch = settings.getBoolean(APP_PREF_DISP_PITCH, false);
        mDisplayRoll = settings.getBoolean(APP_PREF_DISP_ROLL, false);
        mDisplayAccel = settings.getBoolean(APP_PREF_DISP_ACCEL, true);
        mDisplayDecel = settings.getBoolean(APP_PREF_DISP_DECEL, true);
        mDisplayPlpf = settings.getBoolean(APP_PREF_DISP_PLPF, true);
        mDisplayThreshPlus = settings.getBoolean(APP_PREF_DISP_THRESH_PLUS, true);
        mDisplayThreshMinus = settings.getBoolean(APP_PREF_DISP_THRESH_MINUS, true);
        mDisplayVelocity = settings.getBoolean(APP_PREF_DISP_VEL, true);
        mVertScale = settings.getInt(APP_PREF_VERT_SCALE, 0);
        // mVertScale = settings.getInt(APP_PREF_VERT_SCALE, 1); // Zebra - Alex trying to change the vertical scale
        mHorizScale = settings.getInt(APP_PREF_HORIZ_SCALE, 20);
    }

    public static AppPrefsManager instance(Context context) {
        mContext = context;
        if (mInstance == null)
            mInstance = new AppPrefsManager();

        return mInstance;
    }

    public boolean displayPitch() {
        return mDisplayPitch;
    }

    public void setDisplayPitch(boolean dispPitch) {
        SharedPreferences settings = mContext.getSharedPreferences(APP_PREFS, 0);
        SharedPreferences.Editor editor = settings.edit();

        editor.putBoolean(APP_PREF_DISP_PITCH, dispPitch);
        editor.commit();  // Commit the edits!
        mDisplayPitch = dispPitch;
    }

    public boolean displayRoll() {
        return mDisplayRoll;
    }

    public void setDisplayRoll(boolean dispRoll) {
        SharedPreferences settings = mContext.getSharedPreferences(APP_PREFS, 0);
        SharedPreferences.Editor editor = settings.edit();

        editor.putBoolean(APP_PREF_DISP_ROLL, dispRoll);
        editor.commit();  // Commit the edits!
        mDisplayRoll = dispRoll;
    }

    public boolean displayAccel() {
        return mDisplayAccel;
    }

    public void setDisplayAccel(boolean dispAccel) {
        SharedPreferences settings = mContext.getSharedPreferences(APP_PREFS, 0);
        SharedPreferences.Editor editor = settings.edit();

        editor.putBoolean(APP_PREF_DISP_ACCEL, dispAccel);
        editor.commit();  // Commit the edits!
        mDisplayAccel = dispAccel;
    }

    public boolean displayDecel() {
        return mDisplayDecel;
    }

    public void setDisplayDecel(boolean dispDecel) {
        SharedPreferences settings = mContext.getSharedPreferences(APP_PREFS, 0);
        SharedPreferences.Editor editor = settings.edit();

        editor.putBoolean(APP_PREF_DISP_DECEL, dispDecel);
        editor.commit();  // Commit the edits!
        mDisplayDecel = dispDecel;
    }

    public boolean displayPlpf() {
        return mDisplayPlpf;
    }

    public boolean displayThreshPlus() {
        return mDisplayThreshPlus;
    }

    public boolean displayThreshMinus() {
        return mDisplayThreshMinus;
    }

    public void setDisplayPlpf(boolean dispPlpf) {
        SharedPreferences settings = mContext.getSharedPreferences(APP_PREFS, 0);
        SharedPreferences.Editor editor = settings.edit();

        editor.putBoolean(APP_PREF_DISP_PLPF, dispPlpf);
        editor.commit();  // Commit the edits!
        mDisplayPlpf = dispPlpf;
    }

    public void setDisplayThreshPlus(boolean dispThreshPlus) {
        SharedPreferences settings = mContext.getSharedPreferences(APP_PREFS, 0);
        SharedPreferences.Editor editor = settings.edit();

        editor.putBoolean(APP_PREF_DISP_THRESH_PLUS, dispThreshPlus);
        editor.commit();  // Commit the edits!
        mDisplayThreshPlus = dispThreshPlus;
    }

    public void setDisplayThreshMinus(boolean dispThreshMinus) {
        SharedPreferences settings = mContext.getSharedPreferences(APP_PREFS, 0);
        SharedPreferences.Editor editor = settings.edit();

        editor.putBoolean(APP_PREF_DISP_THRESH_MINUS, dispThreshMinus);
        editor.commit();  // Commit the edits!
        mDisplayThreshMinus = dispThreshMinus;
    }


    public boolean displayVelocity() {
        return mDisplayVelocity;
    }

    public void setDisplayVelocity(boolean dispVel) {
        SharedPreferences settings = mContext.getSharedPreferences(APP_PREFS, 0);
        SharedPreferences.Editor editor = settings.edit();

        editor.putBoolean(APP_PREF_DISP_VEL, dispVel);
        editor.commit();  // Commit the edits!
        mDisplayVelocity = dispVel;
    }

    public int getVertScale() {
        return mVertScale;
    }

    public void setVertScale(int scale) {
        SharedPreferences settings = mContext.getSharedPreferences(APP_PREFS, 0);
        SharedPreferences.Editor editor = settings.edit();

        editor.putInt(APP_PREF_VERT_SCALE, scale);
        editor.commit();  // Commit the edits!
        mVertScale = scale;
    }

    public int getHorizScale() {
        return mHorizScale;
    }

    public void setHorizScale(int scale) {
        SharedPreferences settings = mContext.getSharedPreferences(APP_PREFS, 0);
        SharedPreferences.Editor editor = settings.edit();

        editor.putInt(APP_PREF_HORIZ_SCALE, scale);
        editor.commit();  // Commit the edits!
        mHorizScale = scale;
    }
}
