package com.natatometry;

import android.Manifest;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.Environment;
import android.os.IBinder;
import android.support.v4.app.ActivityCompat;
import android.support.v4.content.ContextCompat;
import android.support.wearable.activity.WearableActivity;
import android.util.Log;
import android.widget.TextView;

import com.natatometry.sensorcapture.NataDataCollectService;

import java.io.File;

public class WearableMainActivity extends WearableActivity implements PeerDevComm.PeerConnStateListener, PeerDevComm.PeerMsgListener, PeerDevComm.PeerDevStateListener {

    private TextView mTextView;
    private final int MY_PERMISSIONS_REQUEST_WRITE_EXTERNAL_STORAGE = 1;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.wearable_sensor_main);

        mTextView = (TextView) findViewById(R.id.text);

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
        PeerDevComm.instance().init(WearableMainActivity.this, WearableMainActivity.this, null);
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
    /** Defines callbacks for service binding, passed to bindService() */
    private ServiceConnection myNatCollConnection = new ServiceConnection()
    {
        public void onServiceConnected(ComponentName className, IBinder binder)
        {
            NataDataCollectService mDataCollSvc = ((NataDataCollectService.LocalBinder) binder).getService();
            File sdCard = Environment.getExternalStorageDirectory();
            String APP_DIR_ABSOLUTE_PATH;
            String DATA_DIR;
            if (sdCard != null)
                APP_DIR_ABSOLUTE_PATH = sdCard.getAbsolutePath() + File.separator + "Android/data/com.example.testwearable";
            else
                APP_DIR_ABSOLUTE_PATH = "Android/data/com.example.testwearable";
            File dir = new File (APP_DIR_ABSOLUTE_PATH);
            if (!dir.exists()) /* create directory if it doesn't already exist */
                dir.mkdirs();

            DATA_DIR = APP_DIR_ABSOLUTE_PATH + File.separator + "data";
            dir = new File (DATA_DIR);
            boolean test = true;
            if (!dir.exists())
                test = dir.mkdirs();

            mDataCollSvc.startCollection(DATA_DIR + "/temp.txt");
//            mDataCollSvc.setListener(SensorCaptureActivity.this);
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

    }

    @Override
    public void notifyPeerDevStateChange(PeerDevComm.PdcDevStatus peerDevState) {

    }

    @Override
    public void receivePeerMsg(String msg) {

    }

    @Override
    public void receivePeerData(byte[] data, int len) {

    }
}
