package com.natatometry.sensorcapture;

import android.content.SharedPreferences;

import com.natatometry.BaseApp;
import com.natatometry.Constants;

public class SensorCaptureSettings {
    public static final String APP_PREF_HEADING = Constants.APP_PREFS + "." + "heading";

    public int getHeadingSetting() {
        SharedPreferences settings = BaseApp.getContext().getSharedPreferences(Constants.APP_PREFS, 0);
        int heading = settings.getInt(APP_PREF_HEADING, 0);

        return heading;
    }

    public void setHeadingSetting(int heading) {
        SharedPreferences settings = BaseApp.getContext().getSharedPreferences(Constants.APP_PREFS, 0);
        SharedPreferences.Editor editor = settings.edit();

        editor.putInt(APP_PREF_HEADING, heading);
        editor.commit();
    }
}
