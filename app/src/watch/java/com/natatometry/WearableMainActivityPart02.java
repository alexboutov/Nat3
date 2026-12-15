package com.natatometry;

import android.Manifest;
import android.annotation.TargetApi;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.os.Build;
import android.os.SystemClock;
import android.text.InputType;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.widget.EditText;
import com.natatometry.sensorcapture.NataDataCollectService;
import com.natatometry.sensorcapture.SensorCaptureSettings;
import com.natatometry.utils.DirectoryDelete;

/** WearableMainActivity, part 2 of 4 (code moved from WearableMainActivity.java on 2026-12-15, not changed):
 * onResume, onPause, dispatchTouchEvent, dispatchKeyEvent, onRequestPermissionsResult, doCheckBtPermission,
 * setHeading, deleteAllSensorFiles, notifyCommStateChange, onConnectionEstablished.
 */
public abstract class WearableMainActivityPart02 extends WearableMainActivityPart01 {
    abstract void dispCommState();  // implemented in a later part
    abstract void doStopSensorCollection();  // implemented in a later part

    @Override
    public void onResume() {
        super.onResume();
        SwimGuard.screenInFront = true;
        Intent serviceIntent = new Intent(WearableMainActivityPart02.this, NataDataCollectService.class);
        startService(serviceIntent);
        bindService(serviceIntent, myNatCollConnection, Context.BIND_AUTO_CREATE);
    }

    @Override
    public void onPause() {
        SwimGuard.screenInFront = false;
        super.onPause();
    }

    /** While a recording is locked, every touch that reaches this screen is swallowed. */
    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (SwimGuard.locked) return true;
        return super.dispatchTouchEvent(ev);
    }

    /** While a recording is locked, every key that reaches this screen (MAP, TOOL) is swallowed. */
    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (SwimGuard.locked) return true;
        return super.dispatchKeyEvent(event);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode,
                                           String[] permissions, int[] grantResults) {
        switch (requestCode) {
            case MY_PERMISSIONS_REQUEST_WRITE_EXTERNAL_STORAGE: {
                // If request is cancelled, the result arrays are empty.
                if (grantResults.length > 0
                        && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                    // permission was granted, yay! Do the
                    // contacts-related task you need to do.
                } else {
                    // permission denied, boo! Disable the
                    // functionality that depends on this permission.
                }
                return;
            }

            // other 'case' lines to check for other
            // permissions this app might request.
        }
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
            startService(new Intent(WearableMainActivityPart02.this, BTSvc.class));
        }
    }

    void setHeading()
    {
//        final SensorCaptureSettings scs = new SensorCaptureSettings();
//
//        AlertDialog.Builder builder = new AlertDialog.Builder(MainActivity.this);
//        final EditText input = new EditText(MainActivity.this);
//        input.setInputType(InputType.TYPE_CLASS_NUMBER);
//        input.setRawInputType(Configuration.KEYBOARD_12KEY);
//        input.setText(String.format("%d", scs.getHeadingSetting()));
//        builder.setView(input);
//        builder.setTitle("Set Pool Heading");
//        builder.setMessage("0 to 359")
//                .setPositiveButton("OK", new DialogInterface.OnClickListener() {
//                    public void onClick(DialogInterface dialog, int which) {
//                        scs.setHeadingSetting(Integer.parseInt(input.getText().toString()));
//                    }
//                })
//                .setNegativeButton("CANCEL", new DialogInterface.OnClickListener() {
//                    public void onClick(DialogInterface dialog, int which) {
//                    }
//                })
//                .setIcon(android.R.drawable.ic_dialog_alert)
//                .show();
    }

    void deleteAllSensorFiles()
    {
//        AlertDialog.Builder builder;
//        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
//            builder = new AlertDialog.Builder(MainActivity.this, android.R.style.Theme_Material_Dialog_Alert);
//        } else {
//            builder = new AlertDialog.Builder(MainActivity.this);
//        }
//        builder.setTitle("Delete All Data Files?")
//                .setPositiveButton(android.R.string.yes, new DialogInterface.OnClickListener() {
//                    public void onClick(DialogInterface dialog, int which) {
//                        DirectoryDelete.deleteDirectoryFiles(Constants.DATA_DIR);
//                        if ((mFileListAdapter != null) && getFileNames())
//                            mFileListAdapter.notifyDataSetChanged();
//                    }
//                })
//                .setNegativeButton(android.R.string.no, new DialogInterface.OnClickListener() {
//                    public void onClick(DialogInterface dialog, int which) {
//                    }
//                })
//                .setIcon(android.R.drawable.ic_dialog_alert)
//                .show();
    }

    @Override
    public void notifyCommStateChange(PeerDevComm.PdcCommStatus newStatus) {
        dispCommState();
        boolean connected = (newStatus == PeerDevComm.PdcCommStatus.COMM_CONNECTED);
        if (connected && !mWasConnected) {
            // The connection has just been established. Answer after a short pause, so the
            // video device is ready to read.
            mMainHandler.postDelayed(new Runnable() {
                @Override
                public void run() {
                    onConnectionEstablished();
                }
            }, CONNECT_ANSWER_DELAY_MS);
        }
        mWasConnected = connected;
    }

    /**
     * The video device has connected. A Manual recording in progress is ended and its file is
     * written; a timed recording goes on to the end of its duration. The video device is told
     * which of the three cases applied.
     */
    void onConnectionEstablished() {
        if (PeerDevComm.instance().getCommStatus() != PeerDevComm.PdcCommStatus.COMM_CONNECTED) return;
        if (mRecordingKind == KIND_MANUAL) {
            final String fileName = mSensorDataFileName;
            doStopSensorCollection(); // on the main thread: the file is written before the next line
            PeerDevComm.instance().sendMsg(Constants.SENSOR_FILE_READY + ":" + fileName);
        } else if (mRecordingKind == KIND_TIMED) {
            long leftSec = Math.max(0L, (mEndAtMs - SystemClock.elapsedRealtime() + 999L) / 1000L);
            PeerDevComm.instance().sendMsg(Constants.SENSOR_CAPTURE_TIMED + ":" + leftSec);
        } else if (mRecordingKind == KIND_NONE) {
            PeerDevComm.instance().sendMsg(Constants.NO_SENSOR_CAPTURE);
        }
    }
}
