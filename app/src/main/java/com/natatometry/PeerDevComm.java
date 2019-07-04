package com.natatometry;

import android.os.Handler;
import android.util.ArrayMap;

import com.natatometry.sensorcapture.SensorCaptureActivity;
import com.pubnub.api.PNConfiguration;
import com.pubnub.api.PubNub;
import com.pubnub.api.callbacks.PNCallback;
import com.pubnub.api.callbacks.SubscribeCallback;
import com.pubnub.api.enums.PNReconnectionPolicy;
import com.pubnub.api.enums.PNStatusCategory;
import com.pubnub.api.models.consumer.PNPublishResult;
import com.pubnub.api.models.consumer.PNStatus;
import com.pubnub.api.models.consumer.pubsub.PNMessageResult;
import com.pubnub.api.models.consumer.pubsub.PNPresenceEventResult;

import org.apache.log4j.Logger;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * Created by Keller Office on 3/21/2017.
 */

public class PeerDevComm {

    private final Logger mLog = Logger.getLogger(PeerDevComm.class);

    public enum PdcCommStatus { COMM_CONNECTED, COMM_DISCONNECTED };
    public enum PdcDevStatus { DEV_AVAIL_SENSOR_NOT_ACTIVE, DEV_AVAIL_SENSOR_ACTIVE, DEV_NOT_AVAIL };

    private static PeerDevComm mInstance;
    private PeerConnStateListener mConnStateListener;
    private PeerMsgListener mPeerMsgListener;
    private PeerDevStateListener mPeerDevListener;
    private PubNub mPubnub;
    private Map<String, Object> mPubNubMeta;
    private PdcCommStatus mCommStatus;
    private PdcDevStatus mPeerDevStatus;
    private TaskScheduler mP2PHeartbeatTask;
    private Runnable mP2PHeartbeatRunnable;
    private int mHeartbeatCounter;
    private final int HEARTBEAT_PERIOD = 2000;
    private final int MAX_MISSED_HEARTBEATS = 5;

    private PeerDevComm() {
        mInstance = null;
    }

    public static PeerDevComm instance()
    {
        if (mInstance == null)
            mInstance = new PeerDevComm();

        return mInstance;
    }

    public void init(PeerConnStateListener connStateListener, boolean videoDevice) {
        mConnStateListener = connStateListener;
        mCommStatus = PdcCommStatus.COMM_DISCONNECTED;

        /* configure PubNub used for communication between devices */
        PNConfiguration pnConfiguration = new PNConfiguration();
//        pnConfiguration.setSubscribeKey("sub-c-37759c48-5df5-11e7-b6db-02ee2ddab7fe");
//        pnConfiguration.setPublishKey("pub-c-043559af-bfe8-4b22-8ab7-3b8293729c9c");
        pnConfiguration.setSubscribeKey("sub-c-88caf3d6-5df5-11e7-8948-02ee2ddab7fe");
        pnConfiguration.setPublishKey("pub-c-717315ba-a079-4fa0-9ad7-246c6d35589d");
        if (videoDevice)
            pnConfiguration.setUuid("com.natatometry.video_device");
        else
            pnConfiguration.setUuid("com.natatometry.sensor_device");
        String expression = "uuid != '" + pnConfiguration.getUuid() + "'";
        pnConfiguration.setFilterExpression("uuid != '" + pnConfiguration.getUuid() + "'");
        pnConfiguration.setReconnectionPolicy(PNReconnectionPolicy.LINEAR);

                mPubnub = new PubNub(pnConfiguration);
        mPubNubMeta = new HashMap<>();
        mPubNubMeta.put("uuid", mPubnub.getConfiguration().getUuid());
        mHeartbeatCounter = 0;

        mPubnub.addListener(new SubscribeCallback() {
            @Override
            public void status(PubNub pubnub, PNStatus status) {

                if (status.getCategory() == PNStatusCategory.PNUnexpectedDisconnectCategory) {
                    // This event happens when radio / connectivity is lost
                    mCommStatus = PdcCommStatus.COMM_DISCONNECTED;
                    mConnStateListener.notifyCommStateChange(mCommStatus);

                    mPeerDevStatus = PdcDevStatus.DEV_NOT_AVAIL;
                    if (mPeerDevListener != null)
                        mPeerDevListener.notifyPeerDevStateChange(mPeerDevStatus);
                }

                else if (status.getCategory() == PNStatusCategory.PNConnectedCategory) {

                    // Connect event. You can do stuff like publish, and know you'll get it.
                    // Or just use the connected event to confirm you are subscribed for
                    // UI / internal notifications, etc

                    mCommStatus = PdcCommStatus.COMM_CONNECTED;
                    mConnStateListener.notifyCommStateChange(mCommStatus);
                }
                else if (status.getCategory() == PNStatusCategory.PNReconnectedCategory) {
                    mCommStatus = PdcCommStatus.COMM_CONNECTED;
                    mConnStateListener.notifyCommStateChange(mCommStatus);

                    // Happens as part of our regular operation. This event happens when
                    // radio / connectivity is lost, then regained.
                }
                else if (status.getCategory() == PNStatusCategory.PNDecryptionErrorCategory) {

                    // Handle messsage decryption error. Probably client configured to
                    // encrypt messages and on live data feed it received plain text.
                }
            }

            @Override
            public void message(PubNub pubnub, final PNMessageResult message) {
                // Handle new message stored in message.message
                mLog.info("Received peer msg: " + message.getMessage().getAsString());

                if (message.getChannel() != null) {
                    // Message has been received on channel group stored in
                    // message.getChannel()
                    if (message.getMessage().getAsString().equals(Constants.HEARTBEAT_RQST)) {
                        mHeartbeatCounter = 0;
                        if (mPeerDevListener != null) {
                            mPeerDevStatus = PdcDevStatus.DEV_AVAIL_SENSOR_NOT_ACTIVE;
                            mPeerDevListener.notifyPeerDevStateChange(mPeerDevStatus);
                        }
                        sendMsg(Constants.HEARTBEAT_RESP + ":" + (MainActivity.mDataCollectionActive ? Constants.SENSOR_ACTIVE : Constants.SENSOR_NOT_ACTIVE));
                    }
                    else if (message.getMessage().getAsString().contains(Constants.HEARTBEAT_RESP)) {
                        mHeartbeatCounter = 0;

                        /* check to see if sensor is active */
                        final String[] parts = message.getMessage().getAsString().split(":");
                        if (mPeerDevListener != null) {
                            mPeerDevStatus = parts[1].equals(Constants.SENSOR_ACTIVE) ? PdcDevStatus.DEV_AVAIL_SENSOR_ACTIVE : PdcDevStatus.DEV_AVAIL_SENSOR_NOT_ACTIVE;
                            mPeerDevListener.notifyPeerDevStateChange(mPeerDevStatus);
                        }
                    }
                    else if (mPeerMsgListener != null) {
                        mPeerMsgListener.receivePeerMsg(message);
                    }
                }
                else {
//                    runOnUiThread(new Runnable() {
//                        public void run() {
//                            Toast.makeText(MainActivity.this, "Got a Subs Message! " + message.getMessage(), Toast.LENGTH_SHORT).show();
//                        }
//                    });
                    // Message has been received on channel stored in
                    // message.getSubscription()
                }

            /*
                log the following items with your favorite logger
                    - message.getMessage()
                    - message.getSubscription()
                    - message.getTimetoken()
            */
            }

            @Override
            public void presence(PubNub pubnub, PNPresenceEventResult presence) {

            }
        });

        mLog.info("Subscribing to PubNub channel: " + Constants.NAT_PUB_SUB_CHNL);
        mPubnub.subscribe().channels(Arrays.asList(Constants.NAT_PUB_SUB_CHNL)).execute();
    }

    public void setMsgListener(PeerMsgListener listener) {
        mPeerMsgListener = listener;
    }

    public void sendMsg(String msg) {
        mLog.info("Sending peer message: " + msg);
        mPubnub.publish().channel(Constants.NAT_PUB_SUB_CHNL).shouldStore(false).meta(mPubNubMeta).message(msg).async(new PNCallback<PNPublishResult>() {
            @Override
            public void onResponse(PNPublishResult result, PNStatus status) {
                // Check whether request successfully completed or not.
                if (!status.isError()) {
                    // Message successfully published to specified channel.
                }
                // Request processing failed.
                else {
                    // Handle message publish error. Check 'category' property to find out possible issue
                    // because of which request did fail.
                    //
                    // Request can be resent using: [status retry];
                    mLog.error("Error Sending Message: " + status.getCategory());
                }
            }
        });
    }

    public PdcCommStatus getCommStatus() {
        return mCommStatus;
    }

    public PdcDevStatus getPeerDevStatus() {
        return mPeerDevStatus;
    }

    public void startHeartbeat(PeerDevStateListener peerDevStateListener) {
        mPeerDevListener = peerDevStateListener;
        mP2PHeartbeatTask = new TaskScheduler();
        mP2PHeartbeatRunnable = new Runnable() {
            public void run() {
                sendMsg(Constants.HEARTBEAT_RQST);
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

    public void reconnect() {
        mPubnub.reconnect();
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

    public interface PeerConnStateListener {
        public void notifyCommStateChange(PdcCommStatus newStatus);
    }

    public interface PeerDevStateListener {
        public void notifyPeerDevStateChange(PdcDevStatus peerDevState);
    }

    public interface PeerMsgListener {
        public void receivePeerMsg(PNMessageResult msg);
    }
}
