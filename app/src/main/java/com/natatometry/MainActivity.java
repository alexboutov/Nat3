package com.natatometry;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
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

import org.opencv.android.OpenCVLoader;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import static android.os.Environment.getExternalStorageDirectory;

public class MainActivity extends AppCompatActivity implements WifiP2pManager.ChannelListener, WifiP2pManager.ConnectionInfoListener,
        WifiP2pManager.GroupInfoListener, PeerListListener, PeerDevComm.PeerListener, FileServer.FileServerListener {

    public static final String TAG = "natatometry_app";

    private enum ConnectionState { IDLE, WIFI_DIRECT_CONNECTED, NAT_APP_CONNECTED; }

    private TextView mPeerConnStatus;
    private WifiP2pManager mWifiP2PMgr;
    private boolean isWifiP2pEnabled = false;
    private boolean retryChannel = false;
    private final IntentFilter mWifiP2PEventsIntentFilter = new IntentFilter();
    private WifiP2pManager.Channel mWifiP2PChannel;
    private BroadcastReceiver mWifiP2PEventRcvr = null;
    private List<WifiP2pDevice> mPeerWifiDeviceList = new ArrayList<WifiP2pDevice>();
    private WifiP2pInfo mWifiP2PConnectionInfo;
    private WifiP2pDevice mWifiP2PDevice, mMyDeviceInfo;
    private WifiP2pGroup mWifiP2PGroup;
    private ConnectionState mConnState;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.main_activity);

        mConnState = ConnectionState.IDLE;

        mPeerConnStatus = (TextView)findViewById(R.id.peer_conn_status);

        File dir = new File(Environment.getExternalStorageDirectory().getAbsolutePath() + "/Android/data/com.natatometry/");
        if (!dir.exists())
            dir.mkdir();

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
                PeerDevComm pdc = ((BaseApp)getApplicationContext()).getPeerDevComm();
                if (pdc != null) {
                    pdc.setListener(MainActivity.this);
                    pdc.sendMsg("RECORD_SENSORS\n");
                }

                Intent myIntent = new Intent(MainActivity.this, VideoRecorderActivity.class);
                MainActivity.this.startActivity(myIntent);
            }
        });

        Button playbackButton = (Button) findViewById(R.id.playback_btn);
        playbackButton.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                //Setup a file server to receive the file from the peer
                new FileServer(MainActivity.this, MainActivity.this).execute();

                PeerDevComm pdc = ((BaseApp)getApplicationContext()).getPeerDevComm();
                if (pdc != null) {
                    pdc.setListener(MainActivity.this);
                    pdc.sendMsg("SEND_SENSOR_FILE\n");
                }
            }
        });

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
            Log.e(TAG, "mWifiP2PChannel or mWifiP2PMgr is null");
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

        PeerDevComm pdc = ((BaseApp)getApplicationContext()).getPeerDevComm();
        if (pdc != null) {
            pdc.setListener(MainActivity.this);
        }
    }

    @Override
    public void onPause() {
        super.onPause();
        unregisterReceiver(mWifiP2PEventRcvr);
    }

    @Override
    public void onStart() {
        super.onStart();
    }

    @Override
    public void onStop() {
        super.onStop();
    }


    /**
     * @param isWifiP2pEnabled the isWifiP2pEnabled to set
     */
    public void setIsWifiP2pEnabled(boolean isWifiP2pEnabled) {
        this.isWifiP2pEnabled = isWifiP2pEnabled;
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
                Log.d(TAG, "Disconnect failed. Reason :" + reasonCode);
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
            Log.d(MainActivity.TAG, "No devices found");
            return;
        } else {
            for (WifiP2pDevice device : mPeerWifiDeviceList) {
                Log.i(TAG, "Wifi Device: " + device.deviceName);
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
//        mWifiDirectButton.setText("CONNECTED");

        if (mConnState == ConnectionState.IDLE) {
            mPeerConnStatus.setText("Natatometry App Not Connected");
            mPeerConnStatus.setBackgroundColor(Color.YELLOW);
            mConnState = ConnectionState.WIFI_DIRECT_CONNECTED;

            String goAddr = (mWifiP2PConnectionInfo.isGroupOwner) ? null : mWifiP2PConnectionInfo.groupOwnerAddress.getHostAddress();
            PeerDevComm pdc = new PeerDevComm(MainActivity.this, mWifiP2PConnectionInfo.isGroupOwner, goAddr);
            ((BaseApp)getApplicationContext()).setPeerDevComm(pdc);
            pdc.doConnectPeer();
            pdc.setListener(MainActivity.this);
        }
    }

    @Override
    public void onGroupInfoAvailable(final WifiP2pGroup group) {
        mWifiP2PGroup = group;
//        mWifiDirectButton.setText("CONNECTED");
    }

    @Override
    public void notifyPeerConnected() {
        if (mConnState == ConnectionState.WIFI_DIRECT_CONNECTED) {
            runOnUiThread(new Runnable() {
                public void run() {
                    mPeerConnStatus.setText("Natatometry App Connected");
                    mPeerConnStatus.setBackgroundColor(Color.GREEN);
                }
            });
            mConnState = ConnectionState.NAT_APP_CONNECTED;
        }
    }

    @Override
    public void receivePeerMsg(String msg) {
        if (msg.equals("SEND_SENSOR_FILE")) {
		/* setup a service to send the file if/when requested */
            PeerDevComm pdc = ((BaseApp)getApplicationContext()).getPeerDevComm();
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
            if (WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION.equals(action)) {

                // UI update to indicate wifi p2p status.
                int state = intent.getIntExtra(WifiP2pManager.EXTRA_WIFI_STATE, -1);
                if (state == WifiP2pManager.WIFI_P2P_STATE_ENABLED) {
                    // Wifi Direct mode is enabled
                    setIsWifiP2pEnabled(true);
                } else {
                    setIsWifiP2pEnabled(false);
                }
                Log.d(MainActivity.TAG, "P2P state changed - " + state);
            } else if (WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION.equals(action)) {
                Log.d(MainActivity.TAG, "P2P mPeerWifiDeviceList changed");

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
}
