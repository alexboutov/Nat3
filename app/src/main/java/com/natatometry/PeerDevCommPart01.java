package com.natatometry;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import org.apache.log4j.Logger;
import java.util.HashMap;

/** PeerDevComm, part 1 of 5 (code moved from PeerDevComm.java on 2026-12-15, not changed): the fields,
 * PdcCommStatus, PdcDevStatus, PdcMode, instance, getLinkAddress, isMine, isBtConnected, PeerConnStateListener,
 * PeerDevStateListener, PeerMsgListener.
 */
public abstract class PeerDevCommPart01 implements SensorStatusListener {
    abstract void ensureListening();  // implemented in a later part
    public abstract boolean reconnect();  // implemented in a later part

    final Logger mLog = Logger.getLogger(PeerDevComm.class);

    public enum PdcCommStatus { COMM_CONNECTED, COMM_DISCONNECTED, COMM_ERROR };
    public enum PdcDevStatus { DEV_AVAIL_SENSOR_NOT_ACTIVE, DEV_AVAIL_SENSOR_ACTIVE, DEV_NOT_AVAIL };
    public enum PdcMode { MSG_MODE, DATA_MODE };

    static PeerDevComm mInstance;

    /**
     * Video phone: one instance per sensor watch, by Bluetooth address (two watches in one
     * recording, plan of 2026-12-09). Such an instance uses BTSvc's link to that watch and takes
     * only the broadcasts that carry its address; the single instance() takes only those without.
     */
    static final HashMap<String, PeerDevComm> sLinkInstances = new HashMap<String, PeerDevComm>();
    String mLinkAddr;
    Context mContext;
    /** Video phone: connect as soon as the Bluetooth service is bound. */
    boolean mConnectWhenBound;
    PeerConnStateListener mConnStateListener;
    PeerMsgListener mPeerMsgListener;
    PeerDevStateListener mPeerDevListener;
    PdcMode mPdcMode;

    BTSvc mBTSvc = null;
    boolean mIsClientDevice;
    boolean mReconnecting;
    String mServerBtDevAddr;
    boolean mSensorActive;

    PdcCommStatus mCommStatus;
    PdcDevStatus mPeerDevStatus;
    /** Version name the peer sent with its last heartbeat answer ("3.0.40-watch"); null if it sent none. */
    String mPeerVersion;
    Runnable mP2PHeartbeatRunnable;
    int mHeartbeatCounter;
    final int HEARTBEAT_PERIOD = 2000;
    final int MAX_MISSED_HEARTBEATS = 5;

    /**
     * A device that waits for connections (watch, sensor phone) checks every LISTEN_CHECK_PERIOD
     * that it is connected or waiting, and starts waiting again if it is neither. Without this
     * check a wait that ended with an error left the device unreachable until the app was restarted.
     */
    final int LISTEN_CHECK_PERIOD = 5000;
    final Handler mListenCheckHandler = new Handler(Looper.getMainLooper());
    final Runnable mListenCheck = new Runnable() {
        @Override
        public void run() {
            ensureListening();
            mListenCheckHandler.postDelayed(this, LISTEN_CHECK_PERIOD);
        }
    };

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

    /** true if the broadcast belongs to this instance: same link address, or none for instance(). */
    boolean isMine(Intent intent) {
        String addr = intent.getStringExtra(BTBroadcastEvents.BT_DEV_ADDR);
        return (mLinkAddr == null) ? (addr == null) : mLinkAddr.equals(addr);
    }

    boolean isBtConnected() {
        if (mBTSvc == null) return false;
        return (mLinkAddr != null) ? mBTSvc.isLinkConnected(mLinkAddr) : mBTSvc.isConnected();
    }

    public static PeerDevComm instance()
    {
        if (mInstance == null)
            mInstance = new PeerDevComm();

        return mInstance;
    }

    /** Defines callbacks for service binding, passed to bindService() */
    ServiceConnection myBTConnection = new ServiceConnection()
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
