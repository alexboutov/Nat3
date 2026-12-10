package com.natatometry;

import android.Manifest;
import android.annotation.TargetApi;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.support.wearable.activity.WearableActivity;
import android.text.InputType;
import android.util.Log;
import android.view.KeyEvent;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.wear.widget.drawer.WearableActionDrawerView;

import com.natatometry.sensorcapture.NataDataCollectService;
import com.natatometry.sensorcapture.SensorCaptureSettings;
import com.natatometry.utils.DirectoryDelete;

import org.apache.log4j.Logger;

import java.io.File;
import java.io.FileInputStream;

public class WearableMainActivity extends WearableActivity implements
        PeerDevComm.PeerConnStateListener, PeerDevComm.PeerMsgListener, PeerDevComm.PeerDevStateListener {

    private final Logger mLog = Logger.getLogger(WearableMainActivity.class);
    private String mSensorDataFileName;
    private NataDataCollectService mDataCollSvc;
    //private NataDataCollect mDataCollSvc;
    private int mDuration;
    private boolean mDataCollectionActive;
    private CheckBox mSensorStartedCheckbox;
    private CheckBox mCommCheckbox;
    private Button mSensorStartButton;
    private Button mSensorStopButton;
    private PowerManager.WakeLock mWakeLock;
    private final int MY_PERMISSIONS_REQUEST_WRITE_EXTERNAL_STORAGE = 1;
    private static final int PERMISSION_REQUEST_COARSE_LOCATION = 1;

    /** Longest recording: a Manual recording (duration 0) and any longer duration end after this. */
    private static final int TMAX_MS = 30 * 60 * 1000;
    /** The answer to the video device is sent this long after the connection is established. */
    private static final long CONNECT_ANSWER_DELAY_MS = 1000L;
    private static final int KIND_NONE = 0;   // no recording in progress
    private static final int KIND_TIMED = 1;  // started by the video device with a duration
    private static final int KIND_MANUAL = 2; // started by the video device as Manual
    private static final int KIND_LOCAL = 3;  // started with the START button on the watch

    /** Keeps a recording uninterrupted (lock window, wake-up, return to the front). */
    private static SwimGuard sGuard;
    private int mRecordingKind = KIND_NONE;
    /** SystemClock.elapsedRealtime() at which the recording in progress ends by itself. */
    private long mEndAtMs;
    private boolean mWasConnected = false;
    private final Handler mMainHandler = new Handler(Looper.getMainLooper());
    private final Runnable mEndRunnable = new Runnable() {
        @Override
        public void run() {
            doStopSensorCollection();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.wearable_sensor_main);

        // The data folder is set by NatatometryApp. If this screen was opened without it, set it here.
        if (Constants.DATA_DIR == null) {
            try {
                Constants.init(WearableMainActivity.this);
            } catch (Exception e) {
                Log.e("WearableMainActivity", "Data folder could not be set", e);
            }
        }
        if (sGuard == null) {
            sGuard = new SwimGuard(WearableMainActivity.this, WearableMainActivity.class);
        }
        if (!sGuard.canLockFully()) {
            Toast.makeText(WearableMainActivity.this, "NO FULL LOCK", Toast.LENGTH_LONG).show();
        }

        setDataCollectState(false);
        mCommCheckbox = findViewById(R.id.watch_connected_checkbox);
        mSensorStartedCheckbox = findViewById(R.id.sensor_started_checkbox);

        //mDataCollSvc = new NataDataCollect(WearableMainActivity.this);

        // Enables Always-on
        setAmbientEnabled();

        if (ContextCompat.checkSelfPermission(WearableMainActivity.this, Manifest.permission.WRITE_EXTERNAL_STORAGE)
                != PackageManager.PERMISSION_GRANTED) {
            // Permission is not granted
            Log.d("tag","permission not granted");
            // Permission is not granted
            // Should we show an explanation?
            if (ActivityCompat.shouldShowRequestPermissionRationale(WearableMainActivity.this,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE)) {
                // Show an explanation to the user *asynchronously* -- don't block
                // this thread waiting for the user's response! After the user
                // sees the explanation, try again to request the permission.
            } else {
                // No explanation needed; request the permission
                ActivityCompat.requestPermissions(WearableMainActivity.this,
                        new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE},
                        MY_PERMISSIONS_REQUEST_WRITE_EXTERNAL_STORAGE);

                // MY_PERMISSIONS_REQUEST_READ_CONTACTS is an
                // app-defined int constant. The callback method gets the
                // result of the request.
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            // Android M Permission check
            doCheckBtPermission();
        } else {
            /* start the BT service */
            mLog.info("No permissions check, starting Bluetooth service");
            startService(new Intent(WearableMainActivity.this, BTSvc.class));
        }

        mSensorStartButton = findViewById(R.id.start_sensor);
        mSensorStartButton.setOnClickListener(new View.OnClickListener() {

            @Override
            public void onClick(View view) {
                mRecordingKind = KIND_LOCAL;
                mDataCollSvc.startCollection(Constants.DATA_DIR + "/sensor_test.csv", false);
                mSensorStartedCheckbox.setChecked(true);
                mSensorStartButton.setEnabled(false);
                mSensorStopButton.setEnabled(true);
//            mDataCollSvc.setListener(SensorCaptureActivity.this);
            }
        });

        mSensorStopButton = findViewById(R.id.stop_sensor);
        mSensorStopButton.setOnClickListener(new View.OnClickListener() {

            @Override
            public void onClick(View view) {
                doStopSensorCollection();
            }
        });
        mSensorStopButton.setEnabled(false);

        /*** Missing functionality from SD: set pool heading, delete all sensor data files ***/

        String version = BuildConfig.VERSION_NAME;
        String[] split = version.split("\\.");
        TextView swVersion = findViewById(R.id.watch_sw_version);
        swVersion.setText(split[0] + "." + split[1]);

        PeerDevComm.instance().init(WearableMainActivity.this, WearableMainActivity.this, null);
        dispCommState();
        PeerDevComm.instance().setMsgListener(WearableMainActivity.this);

        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        mWakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK | PowerManager.ACQUIRE_CAUSES_WAKEUP, "NatApp:wakelogtag");
    }

    @Override
    public void onResume() {
        super.onResume();
        SwimGuard.screenInFront = true;
        Intent serviceIntent = new Intent(WearableMainActivity.this, NataDataCollectService.class);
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
    private void doCheckBtPermission() {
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
            startService(new Intent(WearableMainActivity.this, BTSvc.class));
        }
    }

    private void setHeading()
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

    private void deleteAllSensorFiles()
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
    /** Defines callbacks for service binding, passed to bindService() */
    private ServiceConnection myNatCollConnection = new ServiceConnection()
    {
        public void onServiceConnected(ComponentName className, IBinder binder)
        {
            mDataCollSvc = ((NataDataCollectService.LocalBinder) binder).getService();
//            mLog.debug("Connected to Natatometery Data Collection Service");
        }

        public void onServiceDisconnected(ComponentName className)
        {
//            mLog.debug("Disconnected from Natatometery Data Collection Service");
//            mDataCollSvc = null;
        }
    };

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
    private void onConnectionEstablished() {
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

    private void dispCommState() {
        PeerDevComm.PdcCommStatus commStatus = PeerDevComm.instance().getCommStatus();

        if (commStatus == PeerDevComm.PdcCommStatus.COMM_CONNECTED) {
            mCommCheckbox.setChecked(true);
        } else {
            mCommCheckbox.setChecked(false);
        }

//        PeerDevComm.PdcDevStatus peerDevState = PeerDevComm.instance().getPeerDevStatus();
//
//        if ((peerDevState == null) || (peerDevState == PeerDevComm.PdcDevStatus.DEV_NOT_AVAIL)) {
//            mCommCheckbox.setChecked(false);
//        } else {
//            mCommCheckbox.setChecked(true);
//        }
    }

    @Override
    public void notifyPeerDevStateChange(PeerDevComm.PdcDevStatus peerDevState) {

    }

    @Override
    public void receivePeerMsg(String message) {
        if (message == null)
            return;

        final String[] parts = message.split(":");
        String cmd = parts[0];

//        mLog.info("Peer msg: " + message);
        mLog.info("Peer msg cmd: " + cmd);

        if (cmd.equals(Constants.RETRIEVE_SENSOR_FILE_CMD)) {
            //msg received by sensor device to send a sensor file to video device
            File srcFile = new File(Constants.DATA_DIR + "/" + parts[1]);
            if (srcFile.exists()) {
                WearableMainActivity.this.runOnUiThread(new Runnable() {
                    public void run() {
//                        mHud = KProgressHUD.create(WearableMainActivity.this)
//                                .setStyle(KProgressHUD.Style.SPIN_INDETERMINATE)
//                                .setLabel("Sending Sensor Data File...")
//                                .setCancellable(true)
//                                .setAnimationSpeed(2)
//                                .setDimAmount(0.5f)
//                                .show();

                        long fileLen = srcFile.length();
                        // Keep the watch awake while the file is sent: with the screen off the
                        // send stopped at 51 % on 2026-12-09 (plan of the transfer fix).
                        long sendStartMs = SystemClock.elapsedRealtime();
                        mWakeLock.acquire(10 * 60 * 1000L);
                        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                        mLog.info("Sending file " + srcFile.getName() + ": " + fileLen + " bytes");
                        PeerDevComm.instance().sendMsg(Constants.READ_FILE_ACK + ":" + fileLen);

                        try {
                            //pause to give the other side time to process the ack
                            Thread.sleep(100);

                            byte fileContent[] = new byte[(int)fileLen];
                            int numBytesSent = 0;
                            int sendBytesSize = 4096;

                            FileInputStream inputFileStream = new FileInputStream(srcFile);
                            inputFileStream.read(fileContent);
                            inputFileStream.close();

                            while (numBytesSent < fileLen) {
                                int numBytesToSend = (int)(((fileLen-numBytesSent) > sendBytesSize) ? sendBytesSize : (fileLen-numBytesSent));
                                byte[] msgCopy = new byte[numBytesToSend];
                                System.arraycopy(fileContent, numBytesSent, msgCopy, 0, numBytesToSend);
                                numBytesSent += numBytesToSend;

                                PeerDevComm.instance().sendData(msgCopy);
                            }

//                            mHud.dismiss();
                            mLog.info("Sent file " + srcFile.getName() + ": " + numBytesSent + " bytes in "
                                    + (SystemClock.elapsedRealtime() - sendStartMs) + " ms");
                        } catch (Exception ex) {
                            ex.printStackTrace();
                            mLog.error("Exception: ", ex);
                        } finally {
                            if (mWakeLock.isHeld())
                                mWakeLock.release();
                            if (!(sGuard != null && SwimGuard.locked))
                                getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                        }
                    }
                });

            } else {
                PeerDevComm.instance().sendMsg(Constants.READ_FILE_ERROR_NOT_EXIST);
            }
        } else if (cmd.equals(Constants.RECORD_SENSORS_CMD)) {
            int duration = 0;
            if (parts.length > 1) {
                duration = Integer.parseInt(parts[2]);
            }
            PeerDevComm.instance().stopHeartbeat();

            mSensorDataFileName = parts[1];
            mDuration = duration;
        } else if (cmd.equals(Constants.SENSOR_DEV_CHECK)){
            PeerDevComm.instance().sendMsg(Constants.SENSOR_DEV_CHECK_RESP);
        } else if (cmd.equals(Constants.START_SENSORS_CMD)) {
            setDataCollectState(true);
            PeerDevComm.instance().sendMsg(Constants.START_SENSORS_ACK);
            runOnUiThread(new Runnable() {
                public void run() {
                    // Every recording started by the video device is locked and has an end: its
                    // own duration, or TMAX_MS for Manual (duration 0) and for anything longer.
                    mRecordingKind = (mDuration == 0) ? KIND_MANUAL : KIND_TIMED;
                    int lockedMs = (mDuration == 0 || mDuration > TMAX_MS) ? TMAX_MS : mDuration;
                    mEndAtMs = SystemClock.elapsedRealtime() + lockedMs;
                    getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                    sGuard.start(lockedMs);
                    mSensorStopButton.setEnabled(false);
                    mMainHandler.removeCallbacks(mEndRunnable);
                    mMainHandler.postDelayed(mEndRunnable, lockedMs);
                    mSensorStartButton.setEnabled(false);
                    mDataCollSvc.startCollection(Constants.DATA_DIR + "/" + mSensorDataFileName, true);
                    mSensorStartedCheckbox.setChecked(true);
                }
            });
        } else if (cmd.equals(Constants.SENSOR_DEV_CHECK)){
            PeerDevComm.instance().sendMsg(Constants.SENSOR_DEV_CHECK_RESP);
        } else if (cmd.equals(Constants.SENSOR_CAPTURE_STOP_CMD)){
            doStopSensorCollection();
            PeerDevComm.instance().sendMsg(Constants.SENSOR_CAPTURE_STOP_RESP);
        } else if  (cmd.contains(Constants.RETRIEVE_SENSOR_FILE_CMD)) {
            PeerDevComm.instance().sendMsg(Constants.READ_FILE_ERROR_BUSY);
        } else if (cmd.equals(Constants.DEL_SENSOR_DATA)) {
            mLog.debug("Deleting sensor data");
            DirectoryDelete.deleteDirectoryFiles(Constants.DATA_DIR);
        } else if (cmd.equals(Constants.SET_SENSOR_DEV_HEADING)) {
            if (parts.length > 1) {
                int heading = Integer.parseInt(parts[1]);
                SensorCaptureSettings scs = new SensorCaptureSettings();
                scs.setHeadingSetting(heading);
                mLog.debug("Setting heading: " + heading);
            }
        }    }

    @Override
    public void receivePeerData(byte[] data, int len) {

    }

    private void setDataCollectState(boolean state) {
        mDataCollectionActive = state;
        PeerDevComm.instance().notifySensorStateChange(mDataCollectionActive);
    }

    private void doStopSensorCollection() {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                mSensorStartButton.setEnabled(true);
                mSensorStopButton.setEnabled(false);
                mSensorStartedCheckbox.setChecked(false);
                mMainHandler.removeCallbacks(mEndRunnable);
                mRecordingKind = KIND_NONE;
                setDataCollectState(false);
                mDataCollSvc.stopCollection();
                if (sGuard != null && SwimGuard.locked) {
                    sGuard.stop();
                    getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                    Toast.makeText(WearableMainActivity.this, sGuard.summary(), Toast.LENGTH_LONG).show();
                }
                PeerDevComm.instance().startHeartbeatListener(WearableMainActivity.this);
            }
        });
    }
}
