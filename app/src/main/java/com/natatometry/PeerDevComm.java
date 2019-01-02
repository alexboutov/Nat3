package com.natatometry;

import com.pubnub.api.PNConfiguration;
import com.pubnub.api.PubNub;
import com.pubnub.api.callbacks.PNCallback;
import com.pubnub.api.callbacks.SubscribeCallback;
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

    private static PeerDevComm mInstance;
    private PeerConnStateListener mConnStateListener;
    private PeerMsgListener mPeerMsgListener;
    private PubNub mPubnub;
    private Map<String, Object> mPubNubMeta;
    private PdcCommStatus mCommStatus;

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

        mPubnub = new PubNub(pnConfiguration);
        mPubNubMeta = new HashMap<>();
        mPubNubMeta.put("uuid", mPubnub.getConfiguration().getUuid());

        mPubnub.addListener(new SubscribeCallback() {
            @Override
            public void status(PubNub pubnub, PNStatus status) {

                if (status.getCategory() == PNStatusCategory.PNUnexpectedDisconnectCategory) {
                    // This event happens when radio / connectivity is lost
                    mCommStatus = PdcCommStatus.COMM_DISCONNECTED;
                    mConnStateListener.notifyCommStateChange(mCommStatus);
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
                    if (mPeerMsgListener != null)
                        mPeerMsgListener.receivePeerMsg(message);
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
        mPubnub.publish().channel(Constants.NAT_PUB_SUB_CHNL).meta(mPubNubMeta).message(msg).async(new PNCallback<PNPublishResult>() {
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

    public void reconnect() {
        mPubnub.reconnect();
    }

    public interface PeerConnStateListener {
        public void notifyCommStateChange(PdcCommStatus newStatus);
    }

    public interface PeerMsgListener {
        public void receivePeerMsg(PNMessageResult msg);
    }
}
