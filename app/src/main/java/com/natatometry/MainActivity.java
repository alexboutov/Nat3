package com.natatometry;

import android.Manifest;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.NetworkInfo;
import android.net.wifi.WpsInfo;
import android.net.wifi.p2p.WifiP2pConfig;
import android.net.wifi.p2p.WifiP2pDevice;
import android.net.wifi.p2p.WifiP2pDeviceList;
import android.net.wifi.p2p.WifiP2pGroup;
import android.net.wifi.p2p.WifiP2pInfo;
import android.net.wifi.p2p.WifiP2pManager;
import android.net.wifi.p2p.WifiP2pManager.PeerListListener;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.support.v4.app.ActivityCompat;
import android.support.v4.content.ContextCompat;
import android.support.v7.app.AppCompatActivity;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import com.natatometry.sensorcapture.SensorCaptureActivity;
import com.natatometry.utils.FileServer;
import com.natatometry.utils.FileTransferService;
import com.natatometry.videocapture.VideoRecorderActivity;
import com.natatometry.videoplayback.VideoPlaybackActivity;

import org.apache.log4j.Level;
import org.apache.log4j.Logger;
import org.opencv.android.OpenCVLoader;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import de.mindpipe.android.logging.log4j.LogConfigurator;

import static android.os.Environment.getExternalStorageDirectory;

public class MainActivity extends AppCompatActivity
        implements WifiP2pManager.ChannelListener,
        WifiP2pManager.ConnectionInfoListener, WifiP2pManager.GroupInfoListener,
        PeerListListener, PeerDevComm.PeerConnStateListener, PeerDevComm.PeerMsgListener,
        FileServer.FileServerListener {

    private final Logger mLog = Logger.getLogger(MainActivity.class);

    private TextView mPeerConnStatusText;
    private WifiP2pManager mWifiP2PMgr;
    private boolean isWifiP2pEnabled = false;
    private boolean mWifiP2pConnected = false;
    private boolean retryChannel = false;
    private final IntentFilter mWifiP2PEventsIntentFilter = new IntentFilter();
    private WifiP2pManager.Channel mWifiP2PChannel;
    private BroadcastReceiver mWifiP2PEventRcvr = null;
    private List<WifiP2pDevice> mPeerWifiDeviceList = new ArrayList<WifiP2pDevice>();
    private WifiP2pInfo mWifiP2PConnectionInfo;
    private WifiP2pDevice mWifiP2PDevice, mMyDeviceInfo;
    private WifiP2pGroup mWifiP2PGroup;
    private Runnable mRunnable;
    private Handler mHandler;
    private final int MY_PERMISSIONS_REQUEST_WRITE_EXTERNAL_STORAGE = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.main_activity);

        configureLogger();

        mPeerConnStatusText = (TextView)findViewById(R.id.peer_conn_status);
        mHandler = new Handler(Looper.getMainLooper());

        File dir = new File(Environment.getExternalStorageDirectory().getAbsolutePath() + "/Android/data/com.natatometry/");
        if (!dir.exists()) {
            if (ContextCompat.checkSelfPermission(this, // request permission when it is not granted.
                    Manifest.permission.WRITE_EXTERNAL_STORAGE)
                    != PackageManager.PERMISSION_GRANTED) {
                Log.d("myAppName", "permission:WRITE_EXTERNAL_STORAGE: NOT granted!");
                // Should we show an explanation?
                if (ActivityCompat.shouldShowRequestPermissionRationale(this,
                        Manifest.permission.WRITE_EXTERNAL_STORAGE)) {

                    // Show an expanation to the user *asynchronously* -- don't block
                    // this thread waiting for the user's response! After the user
                    // sees the explanation, try again to request the permission.

                } else {

                    // No explanation needed, we can request the permission.

                    ActivityCompat.requestPermissions(this,
                            new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE},
                            MY_PERMISSIONS_REQUEST_WRITE_EXTERNAL_STORAGE);

                    // MY_PERMISSIONS_REQUEST_READ_CONTACTS is an
                    // app-defined int constant. The callback method gets the
                    // result of the request.
                }
            }
        }

//        mWifiDirectButton = (Button) findViewById(R.id.wifi_direct_btn);
//        mWifiDirectButton.setText("DISCOVER");
//        mWifiDirectButton.setOnClickListener(new View.OnClickListener() {
//            public void onClick(View v) {
//                String goAddr = (mWifiP2PConnectionInfo.isGroupOwner) ? null : mWifiP2PConnectionInfo.groupOwnerAddress.getHostAddress();
//                PeerDevComm pdc = new PeerDevComm(MainActivity.this, mWifiP2PConnectionInfo.isGroupOwner, goAddr);
//                ((BaseApp)getApplicationContext()).setPeerDevComm(pdc);
//                pdc.doConnectPeer();
//                pdc.setListener(MainActivity.this);
//
////                mWifiP2PMgr.requestGroupInfo(mWifiP2PChannel, MainActivity.this);
//
////                if (!isWifiP2pEnabled) {
////                    Toast.makeText(MainActivity.this, R.string.p2p_off_warning, Toast.LENGTH_SHORT).show();
////                    mWifiDirectButton.setText("DIRECT DISABLED");
////                    return;
////                }
////
////                mWifiP2PMgr.discoverPeers(mWifiP2PChannel, new WifiP2pManager.ActionListener() {
////                    @Override
////                    public void onSuccess() {
//////                        Toast.makeText(MainActivity.this, "Discovery Initiated", Toast.LENGTH_SHORT).show();
////                        mWifiDirectButton.setText("DISCOVERING...");
////                    }
////
////                    @Override
////                    public void onFailure(int reasonCode) {
////                        Toast.makeText(MainActivity.this, "Discovery Failed : " + reasonCode, Toast.LENGTH_SHORT).show();
////                        mWifiDirectButton.setText("FAILED: " + reasonCode);
////                    }
////                });
//            }
//        });

        Button recordButton = (Button) findViewById(R.id.record_video_btn);
        recordButton.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                PeerDevComm pdc = PeerDevComm.instance();
                if (pdc.isConnected()) {
                    pdc.sendMsg("RECORD_SENSORS\n");

                    Intent myIntent = new Intent(MainActivity.this, VideoRecorderActivity.class);
                    MainActivity.this.startActivity(myIntent);
                } else {
                    Toast.makeText(MainActivity.this, "Not connected to Sensor Device.", Toast.LENGTH_SHORT).show();
                }
            }
        });

        Button playbackButton = (Button) findViewById(R.id.playback_btn);
        playbackButton.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                //Setup a file server to receive the file from the peer
                new FileServer(MainActivity.this, MainActivity.this).execute();

                PeerDevComm pdc = PeerDevComm.instance();
                pdc.setMsgListener(MainActivity.this);
                pdc.sendMsg("SEND_SENSOR_FILE\n");
            }
        });

//        Button killAppButton = (Button) findViewById(R.id.kill_app);
//        killAppButton.setOnClickListener(new View.OnClickListener() {
//            public void onClick(View v) {
//                moveTaskToBack(true);
//                MainActivity.this.finishAffinity();
//                MainActivity.this.finish();
//                android.os.Process.killProcess(android.os.Process.myPid());
//                System.exit(0);
//            }
//        });


        /* initialize the wifi p2p listeners and channel */
        mWifiP2PEventsIntentFilter.addAction(WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION);
        mWifiP2PEventsIntentFilter.addAction(WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION);
        mWifiP2PEventsIntentFilter.addAction(WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION);
        mWifiP2PEventsIntentFilter.addAction(WifiP2pManager.WIFI_P2P_THIS_DEVICE_CHANGED_ACTION);

        mWifiP2PMgr = (WifiP2pManager) getSystemService(Context.WIFI_P2P_SERVICE);
        mWifiP2PChannel = mWifiP2PMgr.initialize(this, getMainLooper(), null);

        if (mWifiP2PMgr != null && mWifiP2PChannel != null) {

            // Since this is the system wireless settings activity, it's
            // not going to send us a result. We will be notified by
            // WiFiDeviceBroadcastReceiver instead.

//            startActivity(new Intent(Settings.ACTION_WIRELESS_SETTINGS));
        } else {
            mLog.error("mWifiP2PChannel or mWifiP2PMgr is null");
        }

        if (!OpenCVLoader.initDebug()) {
            Log.e(this.getClass().getSimpleName(), "  OpenCVLoader.initDebug(), not working.");
        } else {
            Log.d(this.getClass().getSimpleName(), "  OpenCVLoader.initDebug(), working.");
        }
    }

    /**
     * register the BroadcastReceiver with the intent values to be matched
     */
    @Override
    public void onResume() {
        super.onResume();
        mWifiP2PEventRcvr = new WiFiDirectBroadcastReceiver();
        registerReceiver(mWifiP2PEventRcvr, mWifiP2PEventsIntentFilter);

        setCommState();

        PeerDevComm pdc = PeerDevComm.instance();
        if (pdc.isConnected())
            handlePeerConnected();
        else if (mWifiP2pConnected)
            pdc.doConnectPeer();
    }

    @Override
    public void onPause() {
        super.onPause();
        unregisterReceiver(mWifiP2PEventRcvr);
        if (mHandler != null)
            mHandler.removeCallbacks(mRunnable);
    }

    @Override
    public void onStart() {
        super.onStart();
    }

    @Override
    public void onStop() {
        super.onStop();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String permissions[], int[] grantResults) {
        switch (requestCode) {
            case MY_PERMISSIONS_REQUEST_WRITE_EXTERNAL_STORAGE: {
                // If request is cancelled, the result arrays are empty.
                if (grantResults.length > 0
                        && grantResults[0] == PackageManager.PERMISSION_GRANTED) {

                    // permission was granted, yay! Do the
                    // contacts-related task you need to do.
                    File dir = new File(Environment.getExternalStorageDirectory().getAbsolutePath() + "/Android/data/com.natatometry/");
                    dir.mkdir();

                } else {

                    // permission denied, boo! Disable the
                    // functionality that depends on this permission.
                }
                return;
            }

            // other 'case' lines to check for other
            // permissions this app might request
        }
    }

    private void setCommState()
    {
        new Thread() {
            public void run() {
                MainActivity.this.runOnUiThread(new Runnable() {
                    public void run() {
                        if (!mWifiP2pConnected) {
                            mPeerConnStatusText.setBackgroundColor(Color.RED);
                            mPeerConnStatusText.setText("Wifi Direct Not Connected");
                        } else {
                            PeerDevComm pdc = PeerDevComm.instance();

                            if (pdc.isConnected()) {
                                mPeerConnStatusText.setText("Natatometry App Connected");
                                mPeerConnStatusText.setBackgroundColor(Color.GREEN);
                            } else {
                                mPeerConnStatusText.setText("Natatometry App Not Connected");
                                mPeerConnStatusText.setBackgroundColor(Color.YELLOW);
                            }
                        }
                    }
                });
                try {
                    Thread.sleep(500);
                } catch (InterruptedException e) {
                    e.printStackTrace();
                }
            }
        }.start();
    }

    private void handlePeerConnected() {
        MainActivity.this.runOnUiThread(new Runnable() {
            public void run() {
                mRunnable = new Runnable() {
                    @Override
                    public void run() {
                        PeerDevComm pdc = PeerDevComm.instance();
                        pdc.sendMsg("KEEP ALIVE\n");
                        mHandler.postDelayed(mRunnable, 2000);
                    }
                };
                mHandler.postDelayed(mRunnable, 10000);
            }
        });
        PeerDevComm pdc = PeerDevComm.instance();
        pdc.setMsgListener(MainActivity.this);
    }

    public void connect(WifiP2pConfig config) {
//        mWifiDirectButton.setText("CONNECTING...");
        mWifiP2PMgr.connect(mWifiP2PChannel, config, new WifiP2pManager.ActionListener() {

            @Override
            public void onSuccess() {
                // WiFiDirectBroadcastReceiver will notify us. Ignore for now.
            }

            @Override
            public void onFailure(int reason) {
                Toast.makeText(MainActivity.this, "Connect failed. Retry.", Toast.LENGTH_SHORT).show();
            }
        });
    }

    public void disconnect() {
        mWifiP2PMgr.removeGroup(mWifiP2PChannel, new WifiP2pManager.ActionListener() {

            @Override
            public void onFailure(int reasonCode) {
                mLog.debug("Disconnect failed. Reason :" + reasonCode);
            }

            @Override
            public void onSuccess() {
            }

        });
    }

    public void updateThisDevice(WifiP2pDevice device) {
        mMyDeviceInfo = device;
    }

    @Override
    public void onChannelDisconnected() {
        // we will try once more
        if (mWifiP2PMgr != null && !retryChannel) {
            Toast.makeText(this, "Channel lost. Trying again", Toast.LENGTH_LONG).show();
            retryChannel = true;
            mWifiP2PMgr.initialize(this, getMainLooper(), this);
        } else {
            Toast.makeText(this,
                    "Severe! Channel is probably lost premanently. Try Disable/Re-Enable P2P.",
                    Toast.LENGTH_LONG).show();
        }
    }

//    public void cancelDisconnect() {
//
//        /*
//         * A cancel abort request by user. Disconnect i.e. removeGroup if
//         * already connected. Else, request WifiP2pManager to abort the ongoing
//         * request
//         */
//        if (mWifiP2PMgr != null) {
//            final DeviceListFragment fragment = (DeviceListFragment) getFragmentManager()
//                    .findFragmentById(R.id.frag_list);
//            if (fragment.getDevice() == null
//                    || fragment.getDevice().status == WifiP2pDevice.CONNECTED) {
//                disconnect();
//            } else if (fragment.getDevice().status == WifiP2pDevice.AVAILABLE
//                    || fragment.getDevice().status == WifiP2pDevice.INVITED) {
//
//                mWifiP2PMgr.cancelConnect(mWifiP2PChannel, new WifiP2pManager.ActionListener() {
//
//                    @Override
//                    public void onSuccess() {
//                        Toast.makeText(MainActivity.this, "Aborting connection", Toast.LENGTH_SHORT).show();
//                    }
//
//                    @Override
//                    public void onFailure(int reasonCode) {
//                        Toast.makeText(MainActivity.this,
//                                "Connect abort request failed. Reason Code: " + reasonCode,
//                                Toast.LENGTH_SHORT).show();
//                    }
//                });
//            }
//        }
//
//    }

    @Override
    public void onPeersAvailable(WifiP2pDeviceList peerList) {
        mPeerWifiDeviceList.clear();
        mPeerWifiDeviceList.addAll(peerList.getDeviceList());
        if (mPeerWifiDeviceList.size() == 0) {
            mLog.debug("No devices found");
            return;
        } else {
            for (WifiP2pDevice device : mPeerWifiDeviceList) {
                mLog.info("Wifi Device: " + device.deviceName);
            }
            mWifiP2PDevice = mPeerWifiDeviceList.get(0);

            WifiP2pConfig config = new WifiP2pConfig();
            config.deviceAddress = mWifiP2PDevice.deviceAddress;
            config.wps.setup = WpsInfo.PBC;

            connect(config);
        }
    }

    @Override
    public void onConnectionInfoAvailable(final WifiP2pInfo info) {
        mWifiP2PConnectionInfo = info;

        mWifiP2pConnected = true;
        setCommState();

        PeerDevComm pdc = PeerDevComm.instance();
        if (!pdc.isConnected()) {
            String goAddr = (mWifiP2PConnectionInfo.isGroupOwner) ? null : mWifiP2PConnectionInfo.groupOwnerAddress.getHostAddress();
            pdc.init(MainActivity.this, mWifiP2PConnectionInfo.isGroupOwner, goAddr, MainActivity.this);
            pdc.doConnectPeer();
        }
    }

    @Override
    public void onGroupInfoAvailable(final WifiP2pGroup group) {
        mWifiP2PGroup = group;
    }

    @Override
    public void notifyPeerConnected() {
        setCommState();
        handlePeerConnected();
    }

    @Override
    public void notifyPeerDisconnected() {
        setCommState();
        new Thread() {
            public void run() {
                MainActivity.this.runOnUiThread(new Runnable() {
                    public void run() {
                        if (mHandler != null) {
                            mHandler.removeCallbacks(mRunnable);
                            mLog.info("Stopping keep alive messages");
                        }
                        final Handler handler = new Handler();
                        handler.postDelayed(new Runnable() {
                            @Override
                            public void run() {
                                PeerDevComm pdc = PeerDevComm.instance();
                                pdc.doConnectPeer();
                            }
                        }, 3000);
                    }
                });
            }
        }.start();
    }

    @Override
    public void receivePeerMsg(String msg) {
        if (msg != null) {
            if (msg.equals("SEND_SENSOR_FILE")) {
                /* setup a service to send the file if/when requested */
                PeerDevComm pdc = PeerDevComm.instance();
                Intent serviceIntent = new Intent(MainActivity.this, FileTransferService.class);
                serviceIntent.setAction(FileTransferService.ACTION_SEND_FILE);
                serviceIntent.putExtra(FileTransferService.EXTRAS_FILE_PATH, getExternalStorageDirectory().getAbsolutePath() + "/Android/data/com.natatometry/" + SensorCaptureActivity.SENSOR_DATA_FILENAME);
                serviceIntent.putExtra(FileTransferService.EXTRAS_PEER_IP_ADDRESS, pdc.getPeerIpAddress());
                serviceIntent.putExtra(FileTransferService.EXTRAS_PORT, 8988);
                MainActivity.this.startService(serviceIntent);
            } else if (msg.equals("RECORD_SENSORS")) {
                Intent myIntent = new Intent(MainActivity.this, SensorCaptureActivity.class);
                MainActivity.this.startActivity(myIntent);
            }
        }
    }

    @Override
    public void fileTransferComplete() {
        Intent myIntent = new Intent(MainActivity.this, VideoPlaybackActivity.class);
        MainActivity.this.startActivity(myIntent);

        Log.i("", "Completed file transfer");
    }

    /**
     * A BroadcastReceiver that notifies of important wifi p2p events.
     */
    public class WiFiDirectBroadcastReceiver extends BroadcastReceiver {

        /*
         * (non-Javadoc)
         * @see android.content.BroadcastReceiver#onReceive(android.content.Context,
         * android.content.Intent)
         */
        @Override
        public void onReceive(Context context, Intent intent) {
            String action = intent.getAction();
            mLog.debug("WIFI direct action: " + action);
            if (WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION.equals(action)) {

                // UI update to indicate wifi p2p status.
                int state = intent.getIntExtra(WifiP2pManager.EXTRA_WIFI_STATE, -1);
                if (state == WifiP2pManager.WIFI_P2P_STATE_ENABLED) {
                    // Wifi Direct mode is enabled
                    isWifiP2pEnabled = true;
                    mWifiP2pConnected = false;
                } else {
                    isWifiP2pEnabled = false;
                }
                mLog.debug("P2P state changed - " + state);
            } else if (WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION.equals(action)) {
                mLog.debug("P2P mPeerWifiDeviceList changed");

                // request available mPeerWifiDeviceList from the wifi p2p manager. This is an
                // asynchronous call and the calling activity is notified with a
                // callback on PeerListListener.onPeersAvailable()
                if (mWifiP2PMgr != null && (mPeerWifiDeviceList.size() == 0)) {
                    mWifiP2PMgr.requestPeers(mWifiP2PChannel, MainActivity.this);
                }
            } else if (WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION.equals(action)) {

                if (mWifiP2PMgr == null) {
                    return;
                }

                NetworkInfo networkInfo = (NetworkInfo) intent.getParcelableExtra(WifiP2pManager.EXTRA_NETWORK_INFO);

                if (networkInfo.isConnected()) {
                    // we are connected with the other device, request connection
                    // info to find group owner IP

                    mWifiP2PMgr.requestConnectionInfo(mWifiP2PChannel, MainActivity.this);
                } else {
                    // It's a disconnect
                }
            } else if (WifiP2pManager.WIFI_P2P_THIS_DEVICE_CHANGED_ACTION.equals(action)) {
                updateThisDevice((WifiP2pDevice) intent.getParcelableExtra(WifiP2pManager.EXTRA_WIFI_P2P_DEVICE));
            }
        }
    }

    private void configureLogger() {
        final LogConfigurator logConfigurator = new LogConfigurator();

        /* open the new log file and set the logging levels */
        logConfigurator.setFileName(getExternalStorageDirectory().getAbsolutePath() + "/Android/data/com.natatometry/logFile.txt");

        logConfigurator.setRootLevel(Level.INFO);  //change to ALL for debugging

        // Set log level of a specific logger
        logConfigurator.setLevel("org.apache",Level.INFO);
        logConfigurator.configure();
        logConfigurator.setUseFileAppender(true);
        logConfigurator.setFilePattern("%d %-5p [%c{2}] %m\r\n");
        logConfigurator.setMaxFileSize(1024 * 1024);
        logConfigurator.setMaxBackupSize(2);
        logConfigurator.setImmediateFlush(true);
        logConfigurator.configure();
    }
}
