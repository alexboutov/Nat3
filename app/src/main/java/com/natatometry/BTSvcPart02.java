package com.natatometry;

import android.content.Intent;
import java.util.Set;

/** BTSvc, part 2 of 9 (code moved from BTSvc.java on 2026-12-15, not changed): isLinkConnected, sendMsg,
 * closeAllLinks, onLinkStatus, onLinkData, receiveBTConnection, isLinkUpOrListening, isBluetoothOn,
 * disconnectBT, disconnectBTAndRemoveDevice, startScanMode, stopScanMode, enableLiveSwimData,
 * disableLiveSwimData, setState, getBtDeviceList, getNumBtDevices, clearBtDeviceList, stopService, onDestroy,
 * getConnDevAddr, connectionFailed, connectionLost, notifyBTConnected, notifyBTConnecting.
 */
public abstract class BTSvcPart02 extends BTSvcPart01 {
    protected abstract void broadcastBTConnStatus(int status, String devAddr);  // implemented in a later part
    protected abstract void broadcastRcvMsg(byte[] msg, int numBytes, String devAddr);  // implemented in a later part
    protected abstract void broadcastBTConnStatus(int status);  // implemented in a later part

    /** Video phone: true while the link to this watch is up. */
    public boolean isLinkConnected(String deviceAddr) {
        synchronized (mLinks) {
            BTLink link = mLinks.get(deviceAddr);
            return link != null && link.isConnected();
        }
    }

    /** Video phone: sends on the link to one watch. */
    public void sendMsg(String deviceAddr, byte[] msg) {
        BTLink link;
        synchronized (mLinks) {
            link = mLinks.get(deviceAddr);
        }
        if (link != null)
            link.write(msg);
        else
            mLog.error("No link to " + deviceAddr + ": message not sent");
    }

    void closeAllLinks() {
        synchronized (mLinks) {
            for (BTLink link : mLinks.values())
                link.close();
            mLinks.clear();
        }
    }

    @Override
    public void onLinkStatus(String address, int status) {
        broadcastBTConnStatus(status, address);
    }

    @Override
    public void onLinkData(String address, byte[] data, int len) {
        broadcastRcvMsg(data, len, address);
    }

    public void receiveBTConnection() {
        mBTClassicStrategy.receiveConnection();
    }

    /**
     * true while a connection is up or this device is waiting for one. A device that waits for
     * connections (watch, sensor phone) and gets false here has to start waiting again:
     * PeerDevComm checks this every few seconds.
     */
    public boolean isLinkUpOrListening() {
        return mBTClassicStrategy.isLinkUpOrListening();
    }

    public boolean isBluetoothOn() {
        try {
            return mBluetoothAdapter != null && mBluetoothAdapter.isEnabled();
        } catch (Exception e) {
            return true;    // state not readable: let the caller try
        }
    }

    public synchronized void disconnectBT()
    {
        mBTClassicStrategy.closeConnection();
    }

    public synchronized void disconnectBTAndRemoveDevice()
    {
        mBTClassicStrategy.closeConnection();
        mBtDeviceList.remove(mBTDevAddr);
    }

    public void startScanMode()
    {
        if (mBTleStrategy != null)
            mBTleStrategy.startScanMode();
        else
            mLog.error("mBTleStrategy is null");
    }

    public void stopScanMode()
    {
        mBTleStrategy.stopScanMode();
    }

    public void enableLiveSwimData()
    {
        mBTleStrategy.enableLiveSwimData();
    }

    public void disableLiveSwimData()
    {
        mBTleStrategy.disableLiveSwimData();
    }

    protected void setState(BTState state)
    {
        mBTState = state;
    }

    public Set<String> getBtDeviceList()
    {
        return mBtDeviceList.keySet();
    }

    public int getNumBtDevices()
    {
        return mBtDeviceList.size();
    }

    public void clearBtDeviceList()
    {
        mBtDeviceList.clear();
    }

    @Override
    public boolean stopService(Intent name)
    {
        closeAllLinks();
        mBTClassicStrategy.closeConnection();
        mBTleStrategy.stopScanMode();
        mLog.debug("BT service stopped");
        return super.stopService(name);
    }

    @Override
    public void onDestroy()
    {
        closeAllLinks();
        mBTClassicStrategy.closeConnection();
        mBTleStrategy.stopScanMode();
        mLog.debug("BT service destroyed");
        super.onDestroy();
    }

    public void sendMsg(byte[] msg)
    {
        mBTClassicStrategy.sendMsg(msg);
    }

    public String getConnDevAddr()
    {
        if (mBTState == BTState.BT_STATE_CONNECTED)
            return mBTDevAddr;
        else
            return null;
    }

    protected void connectionFailed()
    {
        mBTClassicStrategy.closeConnection();
        broadcastBTConnStatus(BTBroadcastEvents.BT_STATUS_CONNECTION_ERROR);
    }

    protected void connectionLost()
    {
        mBTClassicStrategy.closeConnection();
        broadcastBTConnStatus(BTBroadcastEvents.BT_STATUS_DISCONNECTED);
    }

    protected void notifyBTConnected()
    {
        mLog.info("BT connected");
        setState(BTState.BT_STATE_CONNECTED);
        broadcastBTConnStatus(BTBroadcastEvents.BT_STATUS_CONNECTED);
    }

    protected void notifyBTConnecting()
    {
        mLog.info("BT connecting");
        setState(BTState.BT_STATE_CONNECTING);
        broadcastBTConnStatus(BTBroadcastEvents.BT_STATUS_CONNECTING);
    }
}
