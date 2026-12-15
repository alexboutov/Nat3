package com.natatometry;

import android.Manifest;
import android.annotation.TargetApi;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.view.MenuItem;
import com.natatometry.sensorcapture.NataDataCollectService;

/** MainActivity, part 7 of 14 (code moved from MainActivity.java on 2026-12-15, not changed): onPause, onDestroy,
 * onBackPressed, doCheckBtPermission, onRequestPermissionsResult, onMenuItemClick.
 */
public abstract class MainActivityPart07 extends MainActivityPart06 {
    abstract void showPeerDevName(boolean connected);  // implemented in a later part
    abstract void deleteAllSensorData();  // implemented in a later part

    @Override
    public void onPause() {
        super.onPause();
        if (mFileListAdapter != null)
            mFileListAdapter.pause();
//        unregisterReceiver(mWifiBroadcastRcvr);
        if (mIsVideoDevice) {
            mLinks.stopHeartbeats();
            showPlace(0, false);
            showPlace(1, false);
        } else {
            PeerDevComm.instance().stopHeartbeat();
        }
//        mP2PConnStatusIcon.setBackgroundColor(Color.RED);
        mPeerDevStatusIcon.setBackgroundColor(Color.RED);
        if (!mIsVideoDevice)
            showPeerDevName(false);
        if (mIsVideoDevice)
            mSensorCaptureStatusIcon.setBackgroundColor(Color.YELLOW);
        else
            mSensorCaptureStatusIcon.setBackgroundColor(Color.RED);
    }

    @Override
    public void onDestroy() {
        if (!mIsVideoDevice) {
            try {
                mWakeLock.release();
            } catch (Exception ex) { }

            if (myNatCollConnection != null) {
                unbindService(myNatCollConnection);
                stopService(new Intent(MainActivityPart07.this, NataDataCollectService.class));
            }
        }
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if (!mDataCollectionActive)
            super.onBackPressed();
    }

    @TargetApi(25)
    void doCheckBtPermission() {
        if (this.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            final AlertDialog.Builder builder = new AlertDialog.Builder(this);
            builder.setTitle("This app needs location access");
            builder.setMessage("Please grant location access so this app can detect beacons.");
            builder.setPositiveButton(android.R.string.ok, null);
            builder.setOnDismissListener(new DialogInterface.OnDismissListener() {
                @Override
                public void onDismiss(DialogInterface dialog) {
                    requestPermissions(new String[]{Manifest.permission.ACCESS_COARSE_LOCATION}, PERMISSION_REQUEST_COARSE_LOCATION);
                }
            });
            builder.show();
            mLog.info("Bluetooth permissions not granted, requesting from user");
        } else {
            mLog.info("Bluetooth permissions already granted, starting Bluetooth service");
            startService(new Intent(MainActivityPart07.this, BTSvc.class));
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode,
                                           String permissions[],
                                           int[] grantResults) {
        switch (requestCode) {
            case PERMISSION_REQUEST_COARSE_LOCATION: {
                if (grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                    mLog.debug("coarse location permission granted");
                    /* start the BT service */
                    mLog.info("Bluetooth permissions granted by user, starting Bluetooth service");
                    startService(new Intent(MainActivityPart07.this, BTSvc.class));
                } else {
                    final AlertDialog.Builder builder = new AlertDialog.Builder(this);
                    builder.setTitle("Functionality limited");
                    builder.setMessage("Since location access has not been granted, this app will not be able to discover beacons when in the background.");
                    builder.setPositiveButton(android.R.string.ok, null);
                    builder.setOnDismissListener(new DialogInterface.OnDismissListener() {
                        @Override
                        public void onDismiss(DialogInterface dialog) {
                        }
                    });
                    builder.show();
                }
                return;
            }
        }
    }

    @Override
    public boolean onMenuItemClick(MenuItem item) {
        // Handle presses on the action bar items
        switch (item.getItemId()) {
            case R.id.delete_all_sensor_data:
                deleteAllSensorData();
                return true;
            case R.id.set_sd_heading:
                setSensorDevHeading();
                return true;
            default:
                return super.onOptionsItemSelected(item);
        }
    }
}
