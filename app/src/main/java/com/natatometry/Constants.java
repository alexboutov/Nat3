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
    public static final String APP_PREFS = "com.natatometry.sensorapp_prefs";

    public static final String RETRIEVE_SENSOR_FILE_CMD = "SEND_SENSOR_FILE";
    public static final String READ_FILE_ERROR_NOT_EXIST = "READ_FILE_ERROR_NOT_EXIST";
    public static final String READ_FILE_ERROR_BUSY = "READ_FILE_ERROR_BUSY";
    public static final String READ_FILE_ACK = "READ_FILE_ACK";
    public static final String RECORD_SENSORS_CMD = "RECORD_SENSORS_CMD";
    public static final String START_SENSORS_CMD = "START_SENSORS_CMD";
    public static final String START_SENSORS_ACK = "START_SENSORS_ACK";
    public static final String SENSOR_DEV_CHECK = "SENSOR_DEV_CHECK";
    public static final String SENSOR_DEV_CHECK_RESP = "SENSOR_DEV_CHECK_RESP";
    public static final String SENSOR_CAPTURE_STOP_CMD = "SENSOR_CAPTURE_STOP_CMD";
    public static final String SENSOR_CAPTURE_STOP_RESP = "SENSOR_CAPTURE_STOP_RESP";
    public static final String HEARTBEAT_RQST = "HB_RQST";
    public static final String HEARTBEAT_RESP = "HB_RESP";
    public static final String SENSOR_ACTIVE = "ACTIVE";
    public static final String SENSOR_NOT_ACTIVE = "NOT_ACTIVE";
    public static final String BT_DEV_NAME = "NAT_SENSOR_DEV";
    public static final String DEL_SENSOR_DATA = "DEL_SENSOR_DATA";
    public static final String SET_SENSOR_DEV_HEADING = "SET_SENSOR_DEV_HEADING";
    public static final String SET_SENSOR_FILTER_ALPHA = "SET_SENSOR_FILTER_ALPHA";
    public static final String SET_ACCELERATION_THRESHOLD = "SET_ACCELERATION_THRESHOLD";

    // Sent by the watch to the video device when the Bluetooth connection is established again.
    /** A Manual recording was in progress; it was ended and its file written. Followed by ":" + file name. */
    public static final String SENSOR_FILE_READY = "SENSOR_FILE_READY";
    /** No data collection was in progress. */
    public static final String NO_SENSOR_CAPTURE = "NO_SENSOR_CAPTURE";
    /** A timed recording is in progress and goes on. Followed by ":" + seconds left. */
    public static final String SENSOR_CAPTURE_TIMED = "SENSOR_CAPTURE_TIMED";

    public static void init(Context context) {
/*        File sdCard = Environment.getExternalStorageDirectory();
        if (sdCard != null)
            Constants.APP_DIR_ABSOLUTE_PATH = sdCard.getAbsolutePath() + File.separator + "Android/data/com.natatometry";
        else
            // Constants.APP_DIR_ABSOLUTE_PATH = "Android/data/com.natatometry";*/
        Constants.APP_DIR_ABSOLUTE_PATH = String.valueOf(Environment.getExternalStorageDirectory());
        File dir = new File (Constants.APP_DIR_ABSOLUTE_PATH);
        if (!dir.exists()) /* create directory if it doesn't already exist */ {
            dir.mkdirs();
        }

        Constants.DATA_DIR = Constants.APP_DIR_ABSOLUTE_PATH + File.separator + "data";
        dir = new File (Constants.DATA_DIR);
        if (!dir.exists()) {
            dir.mkdirs();
        }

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
