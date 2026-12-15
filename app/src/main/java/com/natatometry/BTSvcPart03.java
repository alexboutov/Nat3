package com.natatometry;

import android.content.Intent;

/** BTSvc, part 3 of 9 (code moved from BTSvc.java on 2026-12-15, not changed): notifyBTDisconnected,
 * notifyBTConnectError, broadcastBTConnStatus, broadcastBTDevEvent, broadcastRcvMsg, broadcastRcvEvent,
 * BTNopSvc.
 */
public abstract class BTSvcPart03 extends BTSvcPart02 {

    protected void notifyBTDisconnected()
    {
        mLog.info("BT disconnected");
        setState(BTState.BT_STATE_DISCONNECTED);
        broadcastBTConnStatus(BTBroadcastEvents.BT_STATUS_DISCONNECTED);
    }

    protected void notifyBTConnectError()
    {
        mLog.info("BT connection error");
        setState(BTState.BT_STATE_DISCONNECTED);
        broadcastBTConnStatus(BTBroadcastEvents.BT_STATUS_CONNECTION_ERROR);
    }

//	public void toast(String msg)
//	{
//	    Toast.makeText(getApplicationContext(), msg, Toast.LENGTH_SHORT).show();
//	}

    protected void broadcastBTConnStatus(int status)
    {
        broadcastBTConnStatus(status, null);
    }

    /** devAddr: the watch of a link of the video phone; null for the single link. */
    protected void broadcastBTConnStatus(int status, String devAddr)
    {
        Intent intent = new Intent();
        intent.addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES);
        intent.setAction(BTBroadcastEvents.BT_CONN_STATUS_BROADCAST);
        intent.putExtra(BTBroadcastEvents.BT_CONN_STATUS, status);
        if (devAddr != null)
            intent.putExtra(BTBroadcastEvents.BT_DEV_ADDR, devAddr);
        sendBroadcast(intent);
    }

    protected void broadcastBTDevEvent(int event, String devAddr)
    {
        Intent intent = new Intent();
        intent.addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES);
        intent.setAction(BTBroadcastEvents.BT_CONN_STATUS_BROADCAST);
        intent.putExtra(BTBroadcastEvents.BT_DEV_EVENT, event);
        intent.putExtra(BTBroadcastEvents.BT_DEV_EVENT_DEV_ADDR, devAddr);
        sendBroadcast(intent);
    }

    protected void broadcastRcvMsg(byte[] msg, int numBytes)
    {
        broadcastRcvMsg(msg, numBytes, null);
    }

    /** devAddr: the watch of a link of the video phone; null for the single link. */
    protected void broadcastRcvMsg(byte[] msg, int numBytes, String devAddr)
    {
        Intent intent = new Intent();
        intent.addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES);
        intent.setAction(BTBroadcastEvents.BT_RCV_MSG_BROADCAST);
        intent.putExtra(BTBroadcastEvents.BT_RCV_MSG, msg);
        intent.putExtra(BTBroadcastEvents.BT_RCV_MSG_LEN, numBytes);
        if (devAddr != null)
            intent.putExtra(BTBroadcastEvents.BT_DEV_ADDR, devAddr);
        sendBroadcast(intent);
    }

    protected void broadcastRcvEvent(int eventType, byte[] eventData, String devAddr)
    {
        Intent intent = new Intent();
        intent.addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES);
        intent.setAction(BTBroadcastEvents.BT_RCV_EVENT_BROADCAST);
        intent.putExtra(BTBroadcastEvents.BT_ADV_EVENT, eventType);
        intent.putExtra(BTBroadcastEvents.BT_ADV_EVENT_DATA, eventData);
        intent.putExtra(BTBroadcastEvents.BT_ADV_EVENT_DEV_ADDR, devAddr);
        sendBroadcast(intent);
    }

    public class BTNopSvc implements BTSvcStrategy
    {
        @Override
        public void connectToDevice(boolean sameDevice) {}
        @Override
        public void closeConnection() {}
        @Override
        public void receiveConnection() {}
        @Override
        public boolean isLinkUpOrListening() { return false; }
        @Override
        public void startScanMode() {}
        @Override
        public void stopScanMode() {}
        @Override
        public void sendMsg(byte[] bytes) {}
        @Override
        public void enableLiveSwimData() {}
        @Override
        public void disableLiveSwimData() {}
        @Override
        public void connectToDevice(String deviceAddr) {}
    }
}
