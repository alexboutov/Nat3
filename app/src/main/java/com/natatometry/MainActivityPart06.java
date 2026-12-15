package com.natatometry;

import android.app.AlertDialog;
import android.app.Dialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.PowerManager;
import android.provider.Settings;
import androidx.annotation.NonNull;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import android.view.KeyEvent;
import android.view.MenuItem;
import android.view.View;
import android.widget.Button;
import com.agik.swipe_button.Controller.OnSwipeCompleteListener;
import com.agik.swipe_button.View.Swipe_Button_View;
import com.natatometry.sensorcapture.NataDataCollectService;
import com.natatometry.utils.DirectoryDelete;

/** MainActivity, part 6 of 14 (code moved from MainActivity.java on 2026-12-15, not changed):
 * onCreateSensorScreen, onResume.
 */
public abstract class MainActivityPart06 extends MainActivityPart05 {
    abstract void doStopSensorCollection();  // implemented in a later part
    abstract void dispCommState();  // implemented in a later part
    abstract boolean getFileNames();  // implemented in a later part

    /** onCreate, continued (sensor device): title, bottom navigation, STOP slider, wake lock. Moved here on 2026-12-15. */
    void onCreateSensorScreen() {
        getSupportActionBar().setTitle("KARP-Sensor (" + AppVersion.own() + ")");

        BottomNavigationView navigation = (BottomNavigationView) findViewById(R.id.navigation);
        navigation.setOnNavigationItemSelectedListener(new BottomNavigationView.OnNavigationItemSelectedListener() {
            @Override
            public boolean onNavigationItemSelected(@NonNull MenuItem item) {
                switch (item.getItemId()) {
                    case R.id.action_set_heading:
                        setSensorDevHeading();
                        return true;

                    case R.id.action_delete_all:
                        AlertDialog.Builder builder = new AlertDialog.Builder(MainActivityPart06.this);
                        builder = new AlertDialog.Builder(MainActivityPart06.this);
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                            builder = new AlertDialog.Builder(MainActivityPart06.this, android.R.style.Theme_Material_Dialog_Alert);
                        } else {
                            builder = new AlertDialog.Builder(MainActivityPart06.this);
                        }
                        builder.setTitle("Delete All Sensor Data Files?")
                                .setPositiveButton(android.R.string.yes, new DialogInterface.OnClickListener() {
                                    public void onClick(DialogInterface dialog, int which) {
                                        DirectoryDelete.deleteDirectoryFiles(Constants.DATA_DIR);
                                    }
                                })
                                .setNegativeButton(android.R.string.no, new DialogInterface.OnClickListener() {
                                    public void onClick(DialogInterface dialog, int which) {
                                    }
                                })
                                .setIcon(android.R.drawable.ic_dialog_alert)
                                .show();

                        return true;
                }
                return false;
            }
        });

        mSensorStopButton = (Swipe_Button_View) findViewById(R.id.processing_on_off);
        mSensorStopButton.setVisibility(View.INVISIBLE);

        /* swipe button: https://github.com/gratusik/AGIKSwipeButton?utm_source=android-arsenal.com&utm_medium=referral&utm_campaign=7213 */
        mSensorStopButton.setOnSwipeCompleteListener_forward_reverse(new OnSwipeCompleteListener() {
            @Override
            public void onSwipe_Forward(Swipe_Button_View swipeView) {
                doStopSensorCollection();
            }
            @Override
            public void onSwipe_Reverse(Swipe_Button_View swipeView) {
                //inactive function
            }
        });

        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        mWakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "natapp:sensors");
    }

    /**
     * register the BroadcastReceiver with the intent values to be matched
     */
    @Override
    public void onResume() {
        super.onResume();

        if (!mAuthorized) {
            String msgStr = String.format("Contact\nSales@natatometry.com\nto authorize use of the app (%s)",
                    Settings.Secure.getString(getContentResolver(), Settings.Secure.ANDROID_ID));

            final AlertDialog dialog = new AlertDialog.Builder(MainActivityPart06.this)
                    // .setView(v)
                    .setTitle("NOT AUTHORIZED")
                    .setMessage(msgStr)
                    .setPositiveButton(android.R.string.ok, null) //Set to null. We override the onclick
                    .setNegativeButton(android.R.string.cancel, null)
                    .setCancelable(false)
                    .create();

            dialog.setOnShowListener(new DialogInterface.OnShowListener() {

                @Override
                public void onShow(DialogInterface dialog) {

                    Button posButton = ((AlertDialog) dialog).getButton(AlertDialog.BUTTON_POSITIVE);
                    posButton.setOnClickListener(new View.OnClickListener() {

                        @Override
                        public void onClick(View view) {
                            // TODO Do something

                        }
                    });

                    Button negButton = ((AlertDialog) dialog).getButton(AlertDialog.BUTTON_NEGATIVE);
                    negButton.setOnClickListener(new View.OnClickListener() {

                        @Override
                        public void onClick(View view) {
                            // TODO Do something

                        }
                    });
                }
            });

            dialog.setOnKeyListener(new Dialog.OnKeyListener() {

                @Override
                public boolean onKey(DialogInterface arg0, int keyCode,
                                     KeyEvent event) {
                    if (keyCode == KeyEvent.KEYCODE_BACK) {
                    }
                    return true;
                }
            });

            dialog.show();
        }

        dispCommState();
        if (mIsVideoDevice) {
            mLinks.setListener(mLinksListener);
            mLinks.startHeartbeats();
        } else {
            Intent serviceIntent = new Intent(MainActivityPart06.this, NataDataCollectService.class);
            startService(new Intent(MainActivityPart06.this, NataDataCollectService.class));
            bindService(serviceIntent, myNatCollConnection, Context.BIND_AUTO_CREATE);

            PeerDevComm.instance().startHeartbeatListener(MainActivityPart06.this);
            mWakeLock.acquire();
        }
        if (!mIsVideoDevice)
            PeerDevComm.instance().setMsgListener(MainActivityPart06.this);
        if ((mFileListAdapter != null) && getFileNames())
            mFileListAdapter.notifyDataSetChanged();
        if (mFileListAdapter != null)
            mFileListAdapter.resume();

        IntentFilter intentFilter = new IntentFilter();
        mWifiBroadcastRcvr = new WifiBroadcastReceiver();
        intentFilter.addAction(WifiManager.NETWORK_STATE_CHANGED_ACTION);
        registerReceiver(mWifiBroadcastRcvr, intentFilter);
    }
}
