package com.natatometry;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.net.NetworkInfo;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Handler;
import android.os.PowerManager;
import androidx.appcompat.app.AppCompatActivity;
import android.view.MenuItem;
import android.view.View;
import android.widget.PopupMenu;
import android.widget.TextView;
import com.agik.swipe_button.View.Swipe_Button_View;
import com.kaopiz.kprogresshud.KProgressHUD;
import com.natatometry.sensorcapture.NataDataCollectService;
import org.apache.log4j.Logger;
import java.io.FileOutputStream;
import java.util.ArrayList;

/** MainActivity, part 1 of 14 (code moved from MainActivity.java on 2026-12-15, not changed): the fields,
 * WifiBroadcastReceiver.
 */
public abstract class MainActivityPart01 extends AppCompatActivity implements PeerDevComm.PeerConnStateListener, PeerDevComm.PeerMsgListener, PeerDevComm.PeerDevStateListener, NataDataCollectService.NataDataCollectListener, PopupMenu.OnMenuItemClickListener {

    final Logger mLog = Logger.getLogger(MainActivity.class);

    static final int[] DURATION_LENGTH = {20000, 60000, 360000, 0};

    static MainActivity mActivity;
    boolean mIsVideoDevice;
    View mPeerDevStatusIcon;
    /** Video device: name and version of the sensor device in place 1 (the table of 2026-12-14). */
    TextView mPeerDevNameView;
    View mSensorCaptureStatusIcon;
    /** Video device: the second place for a sensor watch (two watches in one recording, 2026-12-09). */
    View mPeerDevStatusIcon2;
    TextView mPeerDevNameView2;
    /** Video device: the swimmer square of the second place; mSensorCaptureStatusIcon is that of the first. */
    View mSensorCaptureStatusIcon2;
    /** Video device: the two places for a sensor watch, and the retrieval of a recording's files. */
    final SensorLinks mLinks = SensorLinks.get();
    final SensorFileQueue mFileQueue = new SensorFileQueue(SensorLinks.get());
    /** Video device: the sensor file shown with the video; null for <root>.csv. */
    String mPlaybackCsv;
    /** Video device: "H: ", "W: " before an answer of a watch; empty for the single link. */
    String mAnswerFrom = "";
    MenuItem mStopSensorButton;
    MenuItem mBtActionButton;
    MenuItem mSensorSettingsButton;
    KProgressHUD mHud;
    KProgressHUD mBtCommHud;
    ArrayList<String> mFileRootNames;
    ArrayList<String> mFileDispNames;
    String mFileNameRoot;
    String mActiveSensorFileRetrieve;
    int mSensorFileRetrieveLen;
    int mSensorFileRetrieveBytes;
    FileOutputStream mRcvSensorFileStream;
    static boolean mLaunchPlaybackAcvitity;
    RecordingListAdapter mFileListAdapter;
    Swipe_Button_View mSensorStopButton;
    String mSensorDataFileName;
    NataDataCollectService mDataCollSvc;
    int mDuration;
    PowerManager.WakeLock mWakeLock;
    boolean mDataCollectionActive;
    WifiBroadcastReceiver mWifiBroadcastRcvr;
    final int FILE_XFER_LINES_PER_CHUNK = 10;
    final int REQUEST_ENABLE_BT = 1;
    static final int PERMISSION_REQUEST_COARSE_LOCATION = 1;
    public static final String APP_PREF_BT_DEV_ADDR = Constants.APP_PREFS + "." + "bt_dev_addr";

    boolean mAuthorized;
    String[] mValidAndroidIds = {
            "4b15b9053e3d3667",     // AK - Sensor/Video S9 built from LAPTOP-CQ5K89T7
            "87e99dd8f981e078",     // AK - Sensor/Video S9 built from LAPTOP-CQ5K89T7
            "6c6768689823672a",     // AB - Sensor/Video S9 built from LAPTOP-CQ5K89T7
            "0eab54a290a90ad3",     // AB - Sensor/Video S9 built from LAPTOP-CQ5K89T7
            "c5532f2ac27868a0",     // AK - Sensor/Video Number 2 S9 built from LAPTOP-CQ5K89T7
            "da6d384c378021ce",     // AK - Sensor/Video S9 built from LAPTOP-CQ5K89T7
            "92764932e768666e",     // AK - Sensor/Video S9 built from LAPTOP-CQ5K89T7
            "fca4fe83f63a5339",     // AK - Sensor S9 built from LAPTOP-CQ5K89T7
            "23a6b9a583731328",     // AB - Sensor S9 built from LAPTOP-CQ5K89T7
            "f3964a046018c1bc",     // AB - Tab A Nat-Video Android 8.1.0 built from LAPTOP-CQ5K89T7
            "503730d5657805e7",     // AB - Tab A Nat-Sensor Android 8.1.0 built from LAPTOP-CQ5K89T7
            "e8592ff02a4806ea",     // S9  Cemal
            "41551105ca6c7b62",     // S9  Cemal
            "006d2423284cf6eb",     // S8
            "ad92bdef46df1c2e",     // S10
            "2a9f98389f742136",     // Matt Samsung Phone - Sensor Device
            "8f925fd88702ea1a",     // Matt Samsung Tablet - Video Device
            "9b683c820625d6b1",     // AB - Galaxy S6 Edge+  My Fourth App Android 7.0
            "cb93b71c7b680fdb",     // AB - S6 My Fourth App Android 7.0
            "61303daa0b6495c4",     // AB-  S7  Nat-Sensor and Nat-Video Android 8.0.0 (old)
            "00a342e92340b830",     // AB - Tab A Nat-Video Android 8.1.0
            "b70e460c0f7d9dd7",     // AB - S8 Nat-Video and Nat-Sensor Android 9
            "ff20e860a9e60b64",     // AB - S7  Nat-Sensor and Nat-Video Android 8.0.0
            "ec6dcb7aee2bc36",      // AB - ??
            "371b9f885b422d91",     // AB - Sensor Galaxy 7
            "2819618876e311ff",     // AB - S10 Nat-Video
            "13bc117000a113b7",     // OB - S8 Nat-Video - from LAPTOP-2UD8PS7S
            "958db1aeedd3c889",     // AB - S10 Nat-Video - from LAPTOP-2UD8PS7S
            "99a36f7a7cf04117",     // AB - S10 Nat-Sensor - from DESKTOP-IATAS7L
            "bf13bc14c7600407",     // AB - S7 Nat-Sensor - from DESKTOP-IATAS7L
            "bf13bc14c7600407",     // AB - S6+ Nat-Video - from DESKTOP-IATAS7L
    };

    public static class WifiBroadcastReceiver extends BroadcastReceiver {

        static Handler mHandler = null;

        @Override
        public void onReceive(Context context, Intent intent) {
            NetworkInfo networkInfo = intent.getParcelableExtra(WifiManager.EXTRA_NETWORK_INFO);

//            if ((networkInfo != null) && (networkInfo.getType() == ConnectivityManager.TYPE_WIFI) &&
//                (networkInfo.getState() == NetworkInfo.State.DISCONNECTED) && (mHandler == null)) {
//                mHandler=new Handler();
//                mHandler.postDelayed(new Runnable() {
//                    @Override
//                    public void run() {
//                        WifiManager wifiManager = (WifiManager) context.getSystemService(Context.WIFI_SERVICE);
//
//                        if (!checkWifiOnAndConnected()) {
//                            BeepHelper.beep(250);
//                            wifiManager.reconnect();
//                            mHandler.postDelayed(this, 2000);
//                        } else {
//                            mHandler = null;
//                            new Handler().postDelayed (() -> {
//                                PeerDevComm.instance().reconnect();
//                            }, 1000);
//                        }
//                    }
//                },2000);
//            }
        }

        boolean checkWifiOnAndConnected() {
            WifiManager wifiMgr = (WifiManager) mActivity.getApplicationContext().getSystemService(Context.WIFI_SERVICE);

            if (wifiMgr.isWifiEnabled()) { // Wi-Fi adapter is ON

                WifiInfo wifiInfo = wifiMgr.getConnectionInfo();

                if( wifiInfo.getNetworkId() == -1 ){
                    return false; // Not connected to an access point
                }
                return true; // Connected to an access point
            }
            else {
                return false; // Wi-Fi adapter is OFF
            }
        }
    }
}
