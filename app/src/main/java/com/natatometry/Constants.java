package com.natatometry;

import android.os.Environment;

import java.io.File;

/**
 * Created by Keller Office on 9/22/2017.
 */

public class Constants {

    public static String APP_DIR_ABSOLUTE_PATH;
    public static String SCREEN_CAPTURE_ABSOLUTE_PATH;
    public static final String RECORD_VIDEO_FILE_NAME = "nat_video.mp4";
    public static final String SYNC_VIDEO_FILE_W_OFFSET = "nat_with_offset.mp4";
    public static String SENSOR_DATA_FILENAME = "sensorData.csv";
    public static String VELOCITY_SENSOR_DATA_FILENAME = "vel_sensorData.csv";
    public static final String APP_LOG_FILE = "natatometry.log";

    public static final String APP_PREFS = "com.natatometry.app_prefs";

    public static void init() {
        File sdCard = Environment.getExternalStorageDirectory();
        if (sdCard != null)
            Constants.APP_DIR_ABSOLUTE_PATH = sdCard.getAbsolutePath() + File.separator + "Android/data/com.natatometry";
        else
            Constants.APP_DIR_ABSOLUTE_PATH = "Android/data/com.natatometry";
        File dir = new File (Constants.APP_DIR_ABSOLUTE_PATH);
        if (!dir.exists()) /* create directory if it doesn't already exist */
            dir.mkdirs();

        Constants.SCREEN_CAPTURE_ABSOLUTE_PATH = sdCard.getAbsolutePath() + File.separator + "Movies/Natatometry";
        dir = new File (Constants.SCREEN_CAPTURE_ABSOLUTE_PATH);
        if (!dir.exists())
            dir.mkdirs();

    }
}
