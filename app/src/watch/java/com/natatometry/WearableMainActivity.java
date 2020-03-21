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
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import android.support.wearable.activity.WearableActivity;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import com.kaopiz.kprogresshud.KProgressHUD;
import com.natatometry.sensorcapture.NataDataCollectService;

import org.apache.log4j.Logger;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;

public class WearableMainActivity extends WearableActivity implements PeerDevComm.PeerConnStateListener, PeerDevComm.PeerMsgListener, PeerDevComm.PeerDevStateListener {

    private final Logger mLog = Logger.getLogger(WearableMainActivity.class);
    private String mSensorDataFileName;
    private NataDataCollectService mDataCollSvc;
    private int mDuration;
    private boolean mDataCollectionActive;
    private CheckBox mSensorStartedCheckbox;
    private CheckBox mCommCheckbox;
    private Button mSensorStartButton;
    private Button mSensorStopButton;
    private final int MY_PERMISSIONS_REQUEST_WRITE_EXTERNAL_STORAGE = 1;
    private static final int PERMISSION_REQUEST_COARSE_LOCATION = 1;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.wearable_sensor_main);

        setDataCollectState(false);
        mCommCheckbox = findViewById(R.id.watch_connected_checkbox);
        mSensorStartedCheckbox = findViewById(R.id.sensor_started_checkbox);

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
                mDataCollSvc.startCollection(Constants.DATA_DIR + "/sensor_test.csv");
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
    }

    @Override
    public void onResume() {
        super.onResume();
        Intent serviceIntent = new Intent(WearableMainActivity.this, NataDataCollectService.class);
        bindService(serviceIntent, myNatCollConnection, Context.BIND_AUTO_CREATE);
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
                        } catch (Exception ex) {
                            ex.printStackTrace();
                            mLog.error("Exception: ", ex);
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
                    if (mDuration != 0) {
                        mSensorStopButton.setEnabled(false);
                        Handler handler = new Handler();
                        Runnable runnable = new Runnable(){
                            public void run() {
                                doStopSensorCollection();
                            }
                        };
                        handler.postDelayed(runnable, mDuration);
                    } else {
                        mSensorStopButton.setEnabled(true);
                    }
                    mSensorStartButton.setEnabled(false);
                    mDataCollSvc.startCollection(Constants.DATA_DIR + "/" + mSensorDataFileName);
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
        }
    }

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
                setDataCollectState(false);
                mDataCollSvc.stopCollection();
                mSensorStartButton.setEnabled(true);
                mSensorStopButton.setEnabled(false);
                mSensorStartedCheckbox.setChecked(false);
                PeerDevComm.instance().startHeartbeatListener(WearableMainActivity.this);
            }
        });
    }
}
