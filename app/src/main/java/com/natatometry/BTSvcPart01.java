package com.natatometry;

import android.annotation.SuppressLint;
import android.app.Service;
import android.bluetooth.BluetoothAdapter;
import android.content.Intent;
import android.content.pm.PackageManager;
import org.apache.log4j.Logger;
import java.util.HashMap;
import java.util.HashSet;

/** BTSvc, part 1 of 9 (code moved from BTSvc.java on 2026-12-15, not changed): the fields, onUnbind, onRebind,
 * onStartCommand, isConnected, getBTState, notifyBind, isBleSupported, connectBT, connectLink, closeLink,
 * BTSvcStrategy, reverseMacAddr, BtDeviceInfo.
 */
public abstract class BTSvcPart01 extends Service implements BTLink.Owner {
    protected abstract void broadcastBTConnStatus(int status);  // implemented in a later part
    final Logger mLog = Logger.getLogger(BTSvc.class);

    protected static String DEFAULT_DEV_ADDR = "55:55:55:55:33:55";
    protected BluetoothAdapter mBluetoothAdapter;
    protected static String mBTDevAddr = DEFAULT_DEV_ADDR; /* default device address for SwimSensor device */

    BTSvcStrategy mBTleStrategy;
    BTSvcStrategy mBTClassicStrategy;
    protected HashMap<String, BtDeviceInfo> mBtDeviceList = new HashMap<String, BtDeviceInfo>();

    protected static boolean mBTUseDiscovery = false;

    public static HashMap<String, HashSet<String>> mAdvWktDataDevList = new HashMap<String, HashSet<String>>();

    /* BT state */
    protected static BTState mBTState = BTState.BT_STATE_NONE;

    /**
     * Video phone: one link per sensor watch, by Bluetooth address (two watches in one
     * recording, plan of 2026-12-09). Their broadcasts carry BTBroadcastEvents.BT_DEV_ADDR.
     * The single link above (mBTState, BTClassicSvc) stays for the watch and the sensor phone.
     */
    final HashMap<String, BTLink> mLinks = new HashMap<String, BTLink>();

    protected boolean mCancel = false;

    @Override
    public synchronized boolean onUnbind(Intent intent) {
        return true;
    }

    @Override
    public synchronized void onRebind(Intent intent) {
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        mLog.debug("BT service starting...");

        return START_STICKY;
    }

    public synchronized boolean isConnected() {
        return (mBTState == BTState.BT_STATE_CONNECTED);
    }

    public synchronized static BTState getBTState() {
        return mBTState;
    }

    public synchronized void notifyBind() {
        switch (mBTState) {
            case BT_STATE_CONNECTED:
                broadcastBTConnStatus(BTBroadcastEvents.BT_STATUS_CONNECTED);
                break;

            case BT_STATE_CONNECTING:
                broadcastBTConnStatus(BTBroadcastEvents.BT_STATUS_CONNECTING);
                break;

            case BT_STATE_DISCONNECTED:
                broadcastBTConnStatus(BTBroadcastEvents.BT_STATUS_DISCONNECTED);
                break;
        }
    }

    @SuppressLint("InlinedApi")
    public boolean isBleSupported() {
        int currentapiVersion = android.os.Build.VERSION.SDK_INT;

        if (currentapiVersion >= android.os.Build.VERSION_CODES.JELLY_BEAN_MR2) {
            return getPackageManager().hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE);
        } else
            return false;
    }

    public synchronized void connectBT(boolean sameDevice) {
        if (mBTState == BTState.BT_STATE_SCAN_ADV)
            mBTleStrategy.stopScanMode();

        /* force connection restart */
        mBTClassicStrategy.closeConnection();
        mBTClassicStrategy.connectToDevice(sameDevice);
    }

    public synchronized void connectBT(String deviceAddr) {
        if (mBTState == BTState.BT_STATE_SCAN_ADV)
            mBTleStrategy.stopScanMode();

        /* force connection restart */
        mBTClassicStrategy.closeConnection();
        mBTClassicStrategy.connectToDevice(deviceAddr);
    }

    /** Video phone: connects (or connects again) the link to one watch; the other link is left alone. */
    public void connectLink(String deviceAddr) {
        BTLink link;
        synchronized (mLinks) {
            link = mLinks.get(deviceAddr);
            if (link == null) {
                link = new BTLink(deviceAddr, mBluetoothAdapter, this);
                mLinks.put(deviceAddr, link);
            }
        }
        link.connect();
    }

    /** Video phone: ends the link to one watch. */
    public void closeLink(String deviceAddr) {
        BTLink link;
        synchronized (mLinks) {
            link = mLinks.remove(deviceAddr);
        }
        if (link != null)
            link.close();
    }

    interface BTSvcStrategy
    {
        public void connectToDevice(boolean sameDevice); //should be synchronized
        public void connectToDevice(String deviceAddr); //should be synchronized
        public void receiveConnection();
        public boolean isLinkUpOrListening();
        public void closeConnection();		//should be synchronized
        public void startScanMode();
        public void stopScanMode();
        public void enableLiveSwimData();
        public void disableLiveSwimData();
        public void sendMsg(byte bytes[]);	//should be synchronized
    }

    /*
     * ****************************************** BT CLASSIC SERVICE *********************************************
     */
    static Object obj = new Object();

    static String reverseMacAddr(String forwardAddr)
    {
        String reverseAddr = new String();
        String []addrParts = forwardAddr.split(":");

        if (addrParts.length > 1) {
            for (int i = 0; i < addrParts.length / 2; i++) {
                String temp = addrParts[i];
                addrParts[i] = addrParts[addrParts.length - i - 1];
                addrParts[addrParts.length - i - 1] = temp;
            }

            reverseAddr = addrParts[0] + ":" + addrParts[1] + ":" + addrParts[2] + ":" + addrParts[3] +
                    ":" + addrParts[4] + ":" + addrParts[5];

            return reverseAddr;
        } else {
            return forwardAddr;
        }
    }

    protected class BtDeviceInfo
    {
        public String mDevAddr;
        public int mScanMissCount;
    }
}
