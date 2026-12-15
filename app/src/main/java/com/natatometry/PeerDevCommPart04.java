package com.natatometry;

/** PeerDevComm, part 4 of 5 (code moved from PeerDevComm.java on 2026-12-15, not changed): sendMsg, sendData,
 * getCommStatus, getPeerDevStatus, getPeerVersion, setPeerDevAddr, startHeartbeat, startHeartbeatListener,
 * stopHeartbeat, reconnect, ensureListening, notifySensorStateChange.
 */
public abstract class PeerDevCommPart04 extends PeerDevCommPart03 {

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
    void ensureListening() {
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
}
