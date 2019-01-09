package com.natatometry;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Environment;
import android.text.TextUtils;

import java.io.File;

/**
 * Created by Keller Office on 9/22/2017.
 */

public class Constants {

    public static String APP_DIR_ABSOLUTE_PATH;
    public static String DATA_DIR;
    public static final String SENSOR_DATA_FILENAME = "sensorData.csv";
    public static final String APP_LOG_FILE = "natatometry.log";
    public static String NAT_PUB_SUB_CHNL;

    public static final String APP_PREFS = "com.natatometry.app_prefs";
    public static final String APP_PREF_START_TIME = APP_PREFS + "." + "start_time";
    public static final String APP_PREF_STOP_TIME = APP_PREFS + "." + "stop_time";
    public static final String APP_PREF_IS_NORTH = APP_PREFS + "." + "is_north";
    public static final String APP_PREF_AVG_VEL = APP_PREFS + "." + "avg_vel";
    public static final String APP_PREF_SYNC_OFFSET = APP_PREFS + "." + "sync_offset";

    public static final String RETRIEVE_SENSOR_FILE_CMD = "SEND_SENSOR_FILE";
    public static final String RECORD_SENSORS_CMD = "RECORD_SENSORS_CMD";
    public static final String SENSOR_FILE_XFER_START_CMD = "SENSOR_DATA_FILE_XFER_START";
    public static final String SENSOR_FILE_XFER_COMPLETE_EVENT = "SENSOR_DATA_FILE_XFER_DONE";
    public static final String SENSOR_FILE_XFER_DATA_CHUNK = "SENSOR_DATA";
    public static final String START_SENSORS_CMD = "START_SENSORS_CMD";
    public static final String START_SENSORS_ACK = "START_SENSORS_ACK";
    public static final String SENSOR_DEV_CHECK = "SENSOR_DEV_CHECK";
    public static final String SENSOR_DEV_CHECK_RESP = "SENSOR_DEV_CHECK_RESP";

    public static void init(Context context) {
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

        String ssid = getCurrentSsid(context);
        if (ssid == null)
            NAT_PUB_SUB_CHNL = "com.natatometry";
        else
            NAT_PUB_SUB_CHNL = "com.natatometry." + ssid;
    }

    private static String getCurrentSsid(Context context) {
        String ssid = null;
        ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
        NetworkInfo networkInfo = cm.getActiveNetworkInfo();
        if (networkInfo == null) {
            return null;
        }

        if (networkInfo.isConnected()) {
            final WifiManager wifiManager = (WifiManager) context.getSystemService(Context.WIFI_SERVICE);
            final WifiInfo connectionInfo = wifiManager.getConnectionInfo();
            if (connectionInfo != null && !TextUtils.isEmpty(connectionInfo.getSSID())) {
                ssid = connectionInfo.getSSID();
                ssid = ssid.replaceAll("\"", "");
            }
        }

        return ssid;
    }
}
