package com.natatometry;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Bundle;

/** PeerDevComm, part 3 of 5 (code moved from PeerDevComm.java on 2026-12-15, not changed): the fields, release,
 * init, setMsgListener, setPeerCommMode, BTEventReceiver, BTMsgReceiver.
 */
public abstract class PeerDevCommPart03 extends PeerDevCommPart02 {
    public abstract void stopHeartbeat();  // implemented in a later part
    public abstract void sendMsg(String msg);  // implemented in a later part
    BTMsgReceiver mBTMsgRcvr = null;
    BTEventReceiver mBTEventRcvr = null;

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

    class BTEventReceiver extends BroadcastReceiver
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

    class BTMsgReceiver extends BroadcastReceiver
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
}
