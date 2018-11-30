package com.natatometry;

import android.os.Environment;

import java.io.File;

/**
 * Created by Keller Office on 9/22/2017.
 */

public class Constants {

    public static String APP_DIR_ABSOLUTE_PATH;
    public static String DATA_DIR;
    public static final String RECORD_VIDEO_FILE_NAME = "nat_video.mp4";
    public static final String SENSOR_DATA_FILENAME = "sensorData.csv";
    public static final String VELOCITY_SENSOR_DATA_FILENAME = "vel_sensorData.csv";
    public static final String APP_LOG_FILE = "natatometry.log";

    public static final String APP_PREFS = "com.natatometry.app_prefs";
    public static final String APP_PREF_DISP_PITCH = APP_PREFS + "." + "disp_pitch";
    public static final String APP_PREF_DISP_ROLL = APP_PREFS + "." + "disp_roll";
    public static final String APP_PREF_DISP_ACCEL = APP_PREFS + "." + "disp_accel";
    public static final String APP_PREF_DISP_DECEL = APP_PREFS + "." + "disp_decel";

    public static void init() {
        File sdCard = Environment.getExternalStorageDirectory();
        if (sdCard != null)
            Constants.APP_DIR_ABSOLUTE_PATH = sdCard.getAbsolutePath() + File.separator + "Android/data/com.natatometry";
        else
            Constants.APP_DIR_ABSOLUTE_PATH = "Android/data/com.natatometry";
        File dir = new File (Constants.APP_DIR_ABSOLUTE_PATH);
        if (!dir.exists()) /* create directory if it doesn't already exist */
            dir.mkdirs();

        Constants.DATA_DIR = Constants.APP_DIR_ABSOLUTE_PATH + File.separator + "data";
        dir = new File (Constants.DATA_DIR);
        if (!dir.exists())
            dir.mkdirs();
    }
}
