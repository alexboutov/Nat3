package com.natatometry;

import android.Manifest;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.support.wearable.activity.WearableActivity;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.TextView;
import android.widget.Toast;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import com.natatometry.sensorcapture.NataDataCollectService;
import org.apache.log4j.Logger;

/** WearableMainActivity, part 1 of 4 (code moved from WearableMainActivity.java on 2026-12-15, not changed): the
 * fields, onCreate.
 */
public abstract class WearableMainActivityPart01 extends WearableActivity implements PeerDevComm.PeerConnStateListener, PeerDevComm.PeerMsgListener, PeerDevComm.PeerDevStateListener {
    abstract void doStopSensorCollection();  // implemented in a later part
    abstract void setDataCollectState(boolean state);  // implemented in a later part
    abstract void doCheckBtPermission();  // implemented in a later part
    abstract void dispCommState();  // implemented in a later part

    final Logger mLog = Logger.getLogger(WearableMainActivity.class);
    String mSensorDataFileName;
    NataDataCollectService mDataCollSvc;
    //private NataDataCollect mDataCollSvc;
    int mDuration;
    boolean mDataCollectionActive;
    CheckBox mSensorStartedCheckbox;
    CheckBox mCommCheckbox;
    Button mSensorStartButton;
    Button mSensorStopButton;
    PowerManager.WakeLock mWakeLock;
    final int MY_PERMISSIONS_REQUEST_WRITE_EXTERNAL_STORAGE = 1;
    static final int PERMISSION_REQUEST_COARSE_LOCATION = 1;

    /** Longest recording: a Manual recording (duration 0) and any longer duration end after this. */
    static final int TMAX_MS = 30 * 60 * 1000;
    /** The answer to the video device is sent this long after the connection is established. */
    static final long CONNECT_ANSWER_DELAY_MS = 1000L;
    static final int KIND_NONE = 0;   // no recording in progress
    static final int KIND_TIMED = 1;  // started by the video device with a duration
    static final int KIND_MANUAL = 2; // started by the video device as Manual
    static final int KIND_LOCAL = 3;  // started with the START button on the watch

    /** Keeps a recording uninterrupted (lock window, wake-up, return to the front). */
    static SwimGuard sGuard;
    int mRecordingKind = KIND_NONE;
    /** SystemClock.elapsedRealtime() at which the recording in progress ends by itself. */
    long mEndAtMs;
    boolean mWasConnected = false;
    final Handler mMainHandler = new Handler(Looper.getMainLooper());
    final Runnable mEndRunnable = new Runnable() {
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
                Constants.init(WearableMainActivityPart01.this);
            } catch (Exception e) {
                Log.e("WearableMainActivity", "Data folder could not be set", e);
            }
        }
        if (sGuard == null) {
            sGuard = new SwimGuard(WearableMainActivityPart01.this, WearableMainActivity.class);
        }
        if (!sGuard.canLockFully()) {
            Toast.makeText(WearableMainActivityPart01.this, "NO FULL LOCK", Toast.LENGTH_LONG).show();
        }

        setDataCollectState(false);
        mCommCheckbox = findViewById(R.id.watch_connected_checkbox);
        mSensorStartedCheckbox = findViewById(R.id.sensor_started_checkbox);

        //mDataCollSvc = new NataDataCollect(WearableMainActivityPart01.this);

        // Enables Always-on
        setAmbientEnabled();

        if (ContextCompat.checkSelfPermission(WearableMainActivityPart01.this, Manifest.permission.WRITE_EXTERNAL_STORAGE)
                != PackageManager.PERMISSION_GRANTED) {
            // Permission is not granted
            Log.d("tag","permission not granted");
            // Permission is not granted
            // Should we show an explanation?
            if (ActivityCompat.shouldShowRequestPermissionRationale(WearableMainActivityPart01.this,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE)) {
                // Show an explanation to the user *asynchronously* -- don't block
                // this thread waiting for the user's response! After the user
                // sees the explanation, try again to request the permission.
            } else {
                // No explanation needed; request the permission
                ActivityCompat.requestPermissions(WearableMainActivityPart01.this,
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
            startService(new Intent(WearableMainActivityPart01.this, BTSvc.class));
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

        // Title with the number of this build, as KARP-Video's (plan of 2026-12-15)
        TextView titleView = findViewById(R.id.text1);
        titleView.setText("KARP-Watch (" + AppVersion.own() + ")");

        PeerDevComm.instance().init(WearableMainActivityPart01.this, WearableMainActivityPart01.this, null);
        dispCommState();
        PeerDevComm.instance().setMsgListener(WearableMainActivityPart01.this);

        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        mWakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK | PowerManager.ACQUIRE_CAUSES_WAKEUP, "NatApp:wakelogtag");
    }
    /** Defines callbacks for service binding, passed to bindService() */
    ServiceConnection myNatCollConnection = new ServiceConnection()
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
}
