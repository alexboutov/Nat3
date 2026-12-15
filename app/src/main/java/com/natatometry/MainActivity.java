package com.natatometry;

import android.app.AlertDialog;
import android.bluetooth.BluetoothAdapter;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import androidx.coordinatorlayout.widget.CoordinatorLayout;
import android.view.Menu;
import android.view.View;
import android.widget.TextView;
import java.util.ArrayList;

/** MainActivity, the last of 14 classes, each extending the one before: MainActivityPart01 > MainActivityPart02 >
 * MainActivityPart03 > MainActivityPart04 > MainActivityPart05 > MainActivityPart06 > MainActivityPart07 >
 * MainActivityPart08 > MainActivityPart09 > MainActivityPart10 > MainActivityPart11 > MainActivityPart12 >
 * MainActivityPart13 > MainActivity. Split on 2026-12-15 (code moved, not changed). This part: onCreate.
 */
public class MainActivity extends MainActivityPart13 {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.main_activity);

        mPeerDevStatusIcon = (View)findViewById(R.id.peer_dev_status_icon);
        // Only the video layout has this view; the other variants get null here.
        int peerDevNameId = getResources().getIdentifier("peer_dev_name", "id", getPackageName());
        mPeerDevNameView = (peerDevNameId != 0) ? (TextView) findViewById(peerDevNameId) : null;
        mSensorCaptureStatusIcon = (View)findViewById(R.id.sensor_capture_status_icon) ;
        // Only the video layout has the second place; the other variants get null here.
        int peer2IconId = getResources().getIdentifier("peer2_dev_status_icon", "id", getPackageName());
        mPeerDevStatusIcon2 = (peer2IconId != 0) ? findViewById(peer2IconId) : null;
        int peer2NameId = getResources().getIdentifier("peer2_dev_name", "id", getPackageName());
        mPeerDevNameView2 = (peer2NameId != 0) ? (TextView) findViewById(peer2NameId) : null;
        int capture2Id = getResources().getIdentifier("sensor2_capture_status_icon", "id", getPackageName());
        mSensorCaptureStatusIcon2 = (capture2Id != 0) ? findViewById(capture2Id) : null;
        BottomNavigationView navigationView = (BottomNavigationView) findViewById(R.id.navigation);
        Menu nav_Menu = navigationView.getMenu();
        mStopSensorButton = nav_Menu.findItem(R.id.action_stop_sensor_capture);
        if (mStopSensorButton != null)
            mStopSensorButton.setVisible(false);
        mBtActionButton = nav_Menu.findItem(R.id.bt_action);
        if (mBtActionButton != null)
            mBtActionButton.setVisible(false);
        mSensorSettingsButton= nav_Menu.findItem(R.id.sensor_settings_action);
        if (mSensorSettingsButton != null)
            mSensorSettingsButton.setVisible(false);

        mFileRootNames = new ArrayList<>();
        mFileDispNames = new ArrayList<>();
        mActivity = MainActivity.this;
        mIsVideoDevice = BuildConfig.FLAVOR.equals("video");
        setDataCollectState(false);

        String androidId = Settings.Secure.getString(getContentResolver(), Settings.Secure.ANDROID_ID);
        mAuthorized = false;
        mAuthorized = true;

//        for (String validId : mValidAndroidIds) {
//            if (androidId.equals(validId)) {
//                mAuthorized = true;
//                break;
//            }
//        }

        if (!mAuthorized) {
            CoordinatorLayout activity = findViewById(R.id.main_activity);
            activity.setVisibility(View.GONE);
        }

        /* have the user turn on the Bluetooth adapter if it isn't already on */
        BluetoothAdapter btAdapter = BluetoothAdapter.getDefaultAdapter();

        if (btAdapter == null)
        {
            new AlertDialog.Builder(this)
                    .setTitle("No Bluetooth!")
                    .setMessage("Phone does not have Bluetooth. You will not be able to communicate with the device.")
                    .setPositiveButton("OK", new DialogInterface.OnClickListener() {
                        public void onClick(DialogInterface dialog, int which)
                        {

                        }
                    })
                    .show();
        }
        else if (!btAdapter.isEnabled())
        {
            Intent enableBtIntent = new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE);
            startActivityForResult(enableBtIntent, REQUEST_ENABLE_BT);
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            // Android M Permission check
            doCheckBtPermission();
        } else {
            /* start the BT service */
            mLog.info("No permissions check, starting Bluetooth service");
            startService(new Intent(MainActivity.this, BTSvc.class));
        }

        if (mIsVideoDevice) {
            onCreateVideoScreen();
            onCreateVideoList();
        } else {  //sensor device
            onCreateSensorScreen();
        }

        String btDevAddr = null;
        if (mIsVideoDevice) {
            SharedPreferences settings = BaseApp.getContext().getSharedPreferences(Constants.APP_PREFS, 0);
            btDevAddr = settings.getString(APP_PREF_BT_DEV_ADDR, "");
        }

        if (mIsVideoDevice) {
            // Video device: one link per watch (SensorLinks); the single link is not used.
            mLinks.setListener(mLinksListener);
        } else {
            PeerDevComm.instance().init(MainActivity.this, MainActivity.this, btDevAddr);
            PeerDevComm.instance().setMsgListener(MainActivity.this);
        }
        dispCommState();
    }
}
