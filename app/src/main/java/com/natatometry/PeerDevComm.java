package com.natatometry;

import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.ServiceConnection;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.ArrayMap;

import org.apache.log4j.Logger;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.HashMap;

/**
 * Created by Keller Office on 3/21/2017.
 */

public class PeerDevComm implements SensorStatusListener {

    private final Logger mLog = Logger.getLogger(PeerDevComm.class);

    public enum PdcCommStatus { COMM_CONNECTED, COMM_DISCONNECTED, COMM_ERROR };
    public enum PdcDevStatus { DEV_AVAIL_SENSOR_NOT_ACTIVE, DEV_AVAIL_SENSOR_ACTIVE, DEV_NOT_AVAIL };
    public enum PdcMode { MSG_MODE, DATA_MODE };

    private static PeerDevComm mInstance;

    /**
     * Video phone: one instance per sensor watch, by Bluetooth address (two watches in one
     * recording, plan of 2026-12-09). Such an instance uses BTSvc's link to that watch and takes
     * only the broadcasts that carry its address; the single instance() takes only those without.
     */
    private static final HashMap<String, PeerDevComm> sLinkInstances = new HashMap<String, PeerDevComm>();
    private final String mLinkAddr;
    private Context mContext;
    /** Video phone: connect as soon as the Bluetooth service is bound. */
    private boolean mConnectWhenBound;
    private PeerConnStateListener mConnStateListener;
    private PeerMsgListener mPeerMsgListener;
    private PeerDevStateListener mPeerDevListener;
    private PdcMode mPdcMode;

    private BTSvc mBTSvc = null;
    private BTConnStatusReceiver mBTConnStatusRcvr = null;
    private BTMsgReceiver mBTMsgRcvr = null;
    private BTEventReceiver mBTEventRcvr = null;
    private boolean mIsClientDevice;
    private boolean mReconnecting;
    private String mServerBtDevAddr;
    private boolean mSensorActive;

    private PdcCommStatus mCommStatus;
    private PdcDevStatus mPeerDevStatus;
    /** Version name the peer sent with its last heartbeat answer ("3.0.40-watch"); null if it sent none. */
    private String mPeerVersion;
    private TaskScheduler mP2PHeartbeatTask;
    private Runnable mP2PHeartbeatRunnable;
    private int mHeartbeatCounter;
    private final int HEARTBEAT_PERIOD = 2000;
    private final int MAX_MISSED_HEARTBEATS = 5;

    /**
     * A device that waits for connections (watch, sensor phone) checks every LISTEN_CHECK_PERIOD
     * that it is connected or waiting, and starts waiting again if it is neither. Without this
     * check a wait that ended with an error left the device unreachable until the app was restarted.
     */
    private final int LISTEN_CHECK_PERIOD = 5000;
    private final Handler mListenCheckHandler = new Handler(Looper.getMainLooper());
    private final Runnable mListenCheck = new Runnable() {
        @Override
        public void run() {
            ensureListening();
            mListenCheckHandler.postDelayed(this, LISTEN_CHECK_PERIOD);
        }
    };

    private PeerDevComm() {
        this(null);
    }

    private PeerDevComm(String linkAddr) {
        mLinkAddr = linkAddr;
    }

    /** Video phone: the instance for the watch with this Bluetooth address. */
    public static synchronized PeerDevComm instance(String deviceAddr) {
        PeerDevComm pdc = sLinkInstances.get(deviceAddr);
        if (pdc == null) {
            pdc = new PeerDevComm(deviceAddr);
            sLinkInstances.put(deviceAddr, pdc);
        }
        return pdc;
    }

    /** Video phone: the address of this instance's watch; null for the single instance(). */
    public String getLinkAddress() {
        return mLinkAddr;
    }

    /** Video phone: ends the link to this instance's watch and forgets the instance. */
    public void release() {
        stopHeartbeat();
        mListenCheckHandler.removeCallbacks(mListenCheck);
        if (mBTSvc != null && mLinkAddr != null)
            mBTSvc.closeLink(mLinkAddr);
        if (mContext != null) {
            try {
                mContext.unregisterReceiver(mBTConnStatusRcvr);
                mContext.unregisterReceiver(mBTMsgRcvr);
                mContext.unregisterReceiver(mBTEventRcvr);
                mContext.unbindService(myBTConnection);
            } catch (Exception e) {
                mLog.error("Release: ", e);
            }
        }
        synchronized (PeerDevComm.class) {
            if (mLinkAddr != null && sLinkInstances.get(mLinkAddr) == this)
                sLinkInstances.remove(mLinkAddr);
        }
    }

    /** true if the broadcast belongs to this instance: same link address, or none for instance(). */
    private boolean isMine(Intent intent) {
        String addr = intent.getStringExtra(BTBroadcastEvents.BT_DEV_ADDR);
        return (mLinkAddr == null) ? (addr == null) : mLinkAddr.equals(addr);
    }

    private boolean isBtConnected() {
        if (mBTSvc == null) return false;
        return (mLinkAddr != null) ? mBTSvc.isLinkConnected(mLinkAddr) : mBTSvc.isConnected();
    }

    public static PeerDevComm instance()
    {
        if (mInstance == null)
            mInstance = new PeerDevComm();

        return mInstance;
    }

    public void init(Context context, PeerConnStateListener connStateListener, String serverBtDevAddr) {
        mContext = context;
        if (mLinkAddr != null)
            serverBtDevAddr = mLinkAddr;
        mConnStateListener = connStateListener;
        mCommStatus = PdcCommStatus.COMM_DISCONNECTED;
        mIsClientDevice = (serverBtDevAddr != null);
        mServerBtDevAddr = serverBtDevAddr;
        mReconnecting = false;
        mPdcMode = PdcMode.MSG_MODE;

        /* register to listen for events from the BT service */
        IntentFilter btConnStatusFilter = new IntentFilter(BTBroadcastEvents.BT_CONN_STATUS_BROADCAST);
        mBTConnStatusRcvr = new BTConnStatusReceiver();
        context.registerReceiver(mBTConnStatusRcvr, btConnStatusFilter);

        IntentFilter btRcvMsgFilter = new IntentFilter(BTBroadcastEvents.BT_RCV_MSG_BROADCAST);
        mBTMsgRcvr = new BTMsgReceiver();
        context.registerReceiver(mBTMsgRcvr, btRcvMsgFilter);

        IntentFilter btRcvEventFilter = new IntentFilter(BTBroadcastEvents.BT_RCV_EVENT_BROADCAST);
        mBTEventRcvr = new BTEventReceiver();
        context.registerReceiver(mBTEventRcvr, btRcvEventFilter);

        /* bind to the BT service for control options */
        context.bindService(new Intent(context, BTSvc.class), myBTConnection, Context.BIND_AUTO_CREATE);
    }

    public void setMsgListener(PeerMsgListener listener) {
        mPeerMsgListener = listener;
    }

    public void setPeerCommMode(PdcMode mode) {
        mPdcMode = mode;
    }

    public void sendMsg(String msg) {
        if (mBTSvc != null) {
            mLog.info("Sending peer message" + ((mLinkAddr != null) ? " to " + mLinkAddr : "") + ": " + msg);
            if (mLinkAddr != null)
                mBTSvc.sendMsg(mLinkAddr, msg.getBytes());
            else
                mBTSvc.sendMsg(msg.getBytes());
        }
    }

    public void sendData(byte[] data) {
        if (mBTSvc != null) {
            if (mLinkAddr != null)
                mBTSvc.sendMsg(mLinkAddr, data);
            else
                mBTSvc.sendMsg(data);
        }
    }

    public PdcCommStatus getCommStatus() {
        return mCommStatus;
    }

    public PdcDevStatus getPeerDevStatus() {
        return mPeerDevStatus;
    }

    /** Version name of the peer's build, as its heartbeat answers carry it; null if they carry none. */
    public String getPeerVersion() {
        return mPeerVersion;
    }

    public void setPeerDevAddr(String serverBtDevAddr) {
        mServerBtDevAddr = serverBtDevAddr;
    }

    public void startHeartbeat(PeerDevStateListener peerDevStateListener) {
        mPeerDevListener = peerDevStateListener;
        mP2PHeartbeatTask = new TaskScheduler();
        mP2PHeartbeatRunnable = new Runnable() {
            public void run() {
                if (isBtConnected()) {
                    sendMsg(Constants.HEARTBEAT_RQST);
                    mHeartbeatCounter++;
                }
                if ((mHeartbeatCounter > MAX_MISSED_HEARTBEATS) || (mBTSvc != null && !isBtConnected())) {
                    if (mPeerDevListener != null) {
                        mPeerDevStatus = PdcDevStatus.DEV_NOT_AVAIL;
                        mPeerDevListener.notifyPeerDevStateChange(mPeerDevStatus);
                    }
                }
            }
        };
        mP2PHeartbeatTask.scheduleAtFixedRate(mP2PHeartbeatRunnable, HEARTBEAT_PERIOD);
    }

    public void startHeartbeatListener(PeerDevStateListener peerDevStateListener) {
        mPeerDevListener = peerDevStateListener;
        mP2PHeartbeatTask = new TaskScheduler();
        mP2PHeartbeatRunnable = new Runnable() {
            public void run() {
                mHeartbeatCounter++;

                if (mHeartbeatCounter > MAX_MISSED_HEARTBEATS) {
                    if (mPeerDevListener != null) {
                        mPeerDevStatus = PdcDevStatus.DEV_NOT_AVAIL;
                        mPeerDevListener.notifyPeerDevStateChange(mPeerDevStatus);
                    }
                }
            }
        };
        mP2PHeartbeatTask.scheduleAtFixedRate(mP2PHeartbeatRunnable, HEARTBEAT_PERIOD);
    }

    public void stopHeartbeat() {
        if (mP2PHeartbeatTask != null)
            mP2PHeartbeatTask.stop(mP2PHeartbeatRunnable);
        mPeerDevListener = null;
        mPeerDevStatus = PdcDevStatus.DEV_NOT_AVAIL;
    }

    public boolean reconnect() {
        mLog.info("Request BT reconnect..." + ((mLinkAddr != null) ? " " + mLinkAddr : ""));

        if (mLinkAddr != null) {
            // Video phone, link to one watch: connect now, or as soon as the service is bound.
            if (mBTSvc == null) {
                mConnectWhenBound = true;
                return true;
            }
            mReconnecting = true;
            mBTSvc.connectLink(mLinkAddr);
            return true;
        }

        if ((mBTSvc != null) && !mReconnecting) {
            if (mIsClientDevice) {
                if (mServerBtDevAddr != null && !mServerBtDevAddr.equals("")) {
                    mReconnecting = true;
                    mBTSvc.connectBT(mServerBtDevAddr);
                }
                else {
                    mLog.error("Cannot connect to BT server device, bad dev addr");
                }
            } else {
                mReconnecting = true;
                mBTSvc.receiveBTConnection();
            }
        }

        return mReconnecting;
    }

    /** Device that waits for connections: if it is neither connected nor waiting, wait again. */
    private void ensureListening() {
        try {
            if (mIsClientDevice || mBTSvc == null) return;
            if (!mBTSvc.isBluetoothOn()) return;
            if (mBTSvc.isLinkUpOrListening()) return;
            mLog.error("Not connected and not listening: start listening again");
            mReconnecting = true;
            mBTSvc.receiveBTConnection();
        } catch (Exception e) {
            mLog.error("Listen check: ", e);
        }
    }

    @Override
    public void notifySensorStateChange(boolean sensorState) {
        mSensorActive = sensorState;
    }

    /* https://stackoverflow.com/questions/6700802/android-timer-updating-a-textview-ui */
    public class TaskScheduler extends Handler {
        private ArrayMap<Runnable,Runnable> tasks = new ArrayMap<>();
        public void scheduleAtFixedRate(final Runnable task, long delay, final long period) {
            Runnable runnable = new Runnable() {
                @Override
                public void run() {
                    task.run();
                    postDelayed(this, period);
                }
            };
            tasks.put(task, runnable);
            postDelayed(runnable, delay);
        }
        public void scheduleAtFixedRate(final Runnable task,final long period) {
            Runnable runnable = new Runnable() {
                @Override
                public void run() {
                    task.run();
                    postDelayed(this, period);
                }
            };
            tasks.put(task, runnable);
            runnable.run();
        }
        public void stop(Runnable task) {
            Runnable removed = tasks.remove(task);
            if (removed!=null) removeCallbacks(removed);
        }
    }

    /** Defines callbacks for service binding, passed to bindService() */
    private ServiceConnection myBTConnection = new ServiceConnection()
    {
        public void onServiceConnected(ComponentName className, IBinder binder)
        {
            mBTSvc = ((BTSvc.LocalBinder) binder).getService();
            mLog.debug("Connected to BT Service");

            if (mLinkAddr != null) {
                if (mConnectWhenBound) {
                    mConnectWhenBound = false;
                    reconnect();
                }
                return;
            }

            if (!mBTSvc.isConnected() && mBTSvc.isBleSupported())
                mBTSvc.startScanMode();

            mBTSvc.notifyBind();

            if (!mIsClientDevice)
                reconnect();

            mListenCheckHandler.removeCallbacks(mListenCheck);
            if (!mIsClientDevice)
                mListenCheckHandler.postDelayed(mListenCheck, LISTEN_CHECK_PERIOD);
        }

        public void onServiceDisconnected(ComponentName className)
        {
            mLog.debug("Disconnected from BT Service");
            mBTSvc = null;
        }
    };

    private class BTConnStatusReceiver extends BroadcastReceiver
    {
        @Override
        public void onReceive(Context context, Intent intent)
        {
            Bundle extras = intent.getExtras();
            if (!isMine(intent))
                return;

            if (extras != null)
            {
                if (intent.hasExtra(BTBroadcastEvents.BT_CONN_STATUS))
                {
                    int btStatus = extras.getInt(BTBroadcastEvents.BT_CONN_STATUS);

                    switch (btStatus)
                    {
                        case BTBroadcastEvents.BT_STATUS_CONNECTED:
                            mReconnecting = false;
                            mCommStatus = PdcCommStatus.COMM_CONNECTED;
                            mConnStateListener.notifyCommStateChange(mCommStatus);
                            break;

                        case BTBroadcastEvents.BT_STATUS_CONNECTING:
                            break;

                        case BTBroadcastEvents.BT_STATUS_DISCONNECTED:
                            mCommStatus = PdcCommStatus.COMM_DISCONNECTED;
                            mConnStateListener.notifyCommStateChange(mCommStatus);

                            mPeerDevStatus = PdcDevStatus.DEV_NOT_AVAIL;
                            if (mPeerDevListener != null)
                                mPeerDevListener.notifyPeerDevStateChange(mPeerDevStatus);

                            // try to reconnect if server device so ready for time client tries to connect
                            if (!mIsClientDevice)
                                reconnect();
                            break;

                        case BTBroadcastEvents.BT_STATUS_CONNECTION_ERROR:
                            mReconnecting = false;
                            if (mBTSvc != null && mLinkAddr == null)
                                mBTSvc.disconnectBT();

                            mCommStatus = PdcCommStatus.COMM_DISCONNECTED;
                            mConnStateListener.notifyCommStateChange(mCommStatus);

                            mPeerDevStatus = PdcDevStatus.DEV_NOT_AVAIL;
                            if (mPeerDevListener != null)
                                mPeerDevListener.notifyPeerDevStateChange(mPeerDevStatus);

                            // device that waits for connections: wait again after the error
                            if (!mIsClientDevice)
                                reconnect();
                            break;
                    }
                }
                else if (intent.hasExtra(BTBroadcastEvents.BT_DEV_EVENT))
                {
                    int devEvent = extras.getInt(BTBroadcastEvents.BT_DEV_EVENT);
                    String devAddr = extras.getString(BTBroadcastEvents.BT_DEV_EVENT_DEV_ADDR);

                    if (devEvent == BTBroadcastEvents.BT_DEV_EVENT_DEV_DISCOVERED)
                    {
                    }
                    else if (devEvent == BTBroadcastEvents.BT_DEV_EVENT_DEV_LOST)
                    {
                    }
                }
            }
        }
    }

    private class BTEventReceiver extends BroadcastReceiver
    {
        @Override
        public void onReceive(Context context, Intent intent)
        {
            Bundle extras = intent.getExtras();

            if (extras != null)
            {
                int eventType = extras.getInt(BTBroadcastEvents.BT_ADV_EVENT);
                String devAddr = extras.getString(BTBroadcastEvents.BT_ADV_EVENT_DEV_ADDR);

                byte[] msg = extras.getByteArray(BTBroadcastEvents.BT_ADV_EVENT_DATA);

            }
        }
    }

    private class BTMsgReceiver extends BroadcastReceiver
    {
        @Override
        public void onReceive(Context context, Intent intent)
        {
            Bundle extras = intent.getExtras();
            if (!isMine(intent))
                return;

            if (extras != null)
            {
                byte[] msg = extras.getByteArray(BTBroadcastEvents.BT_RCV_MSG);
                int len = extras.getInt(BTBroadcastEvents.BT_RCV_MSG_LEN);

                if (mPdcMode == PdcMode.MSG_MODE) {
                    String message = new String(msg);
                    message = message.substring(0, len);

                    if (message.equals(Constants.HEARTBEAT_RQST)) {
                        mHeartbeatCounter = 0;
                        if (mPeerDevListener != null) {
                            mPeerDevStatus = PdcDevStatus.DEV_AVAIL_SENSOR_NOT_ACTIVE;
                            mPeerDevListener.notifyPeerDevStateChange(mPeerDevStatus);
                        }
                        // Third field since 2026-12-14: this build's version name. A peer with an older build reads two fields.
                        sendMsg(Constants.HEARTBEAT_RESP + ":" + (mSensorActive ? Constants.SENSOR_ACTIVE : Constants.SENSOR_NOT_ACTIVE)
                                + ":" + BuildConfig.VERSION_NAME);
                    } else if (message.contains(Constants.HEARTBEAT_RESP)) {
                        mHeartbeatCounter = 0;

                        /* check to see if sensor is active */
                        final String[] parts = message.split(":");
                        mPeerVersion = (parts.length > 2) ? parts[2] : null;
                        if (mPeerDevListener != null) {
                            mPeerDevStatus = parts[1].equals(Constants.SENSOR_ACTIVE) ? PdcDevStatus.DEV_AVAIL_SENSOR_ACTIVE : PdcDevStatus.DEV_AVAIL_SENSOR_NOT_ACTIVE;
                            mPeerDevListener.notifyPeerDevStateChange(mPeerDevStatus);
                        }
                    } else if (mPeerMsgListener != null) {
                        mPeerMsgListener.receivePeerMsg(message);
                    }
                } else {
                    mPeerMsgListener.receivePeerData(msg, len);
                }
            }
        }
    }

    public interface PeerConnStateListener {
        public void notifyCommStateChange(PdcCommStatus newStatus);
    }

    public interface PeerDevStateListener {
        public void notifyPeerDevStateChange(PdcDevStatus peerDevState);
    }

    public interface PeerMsgListener {
        public void receivePeerMsg(String msg);
        public void receivePeerData(byte[] data, int len);
    }
}
