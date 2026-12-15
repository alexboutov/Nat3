package com.natatometry;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.util.ArrayMap;

/** PeerDevComm, part 2 of 5 (code moved from PeerDevComm.java on 2026-12-15, not changed): the fields,
 * TaskScheduler, BTConnStatusReceiver.
 */
public abstract class PeerDevCommPart02 extends PeerDevCommPart01 {
    public abstract boolean reconnect();  // implemented in a later part
    BTConnStatusReceiver mBTConnStatusRcvr = null;
    TaskScheduler mP2PHeartbeatTask;

    /* https://stackoverflow.com/questions/6700802/android-timer-updating-a-textview-ui */
    public class TaskScheduler extends Handler {
        ArrayMap<Runnable,Runnable> tasks = new ArrayMap<>();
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

    class BTConnStatusReceiver extends BroadcastReceiver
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
}
