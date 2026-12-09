package com.natatometry;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothSocket;

import org.apache.log4j.Logger;

import java.io.InputStream;
import java.io.OutputStream;
import java.util.UUID;

/**
 * The video phone's Bluetooth link to one sensor watch (two watches in one recording, plan of
 * 2026-12-09). The watch waits for the connection (SPP over RFCOMM); this side connects.
 * Every status and every received block is handed to the owner with this link's address.
 * The behaviour follows BTSvc's own link: 5 tries 1 s apart, a read loop that ends after a
 * closed socket or after 10 read errors in a row.
 */
public class BTLink {
    /** Receives the link's events; BTSvc turns them into broadcasts carrying the address. */
    public interface Owner {
        /** status: one of BTBroadcastEvents.BT_STATUS_... */
        void onLinkStatus(String address, int status);
        void onLinkData(String address, byte[] data, int len);
    }

    private static final UUID SPP_UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");
    private static final int CONNECT_TRIES = 5;
    private static final long RETRY_PAUSE_MS = 1000L;
    private static final int MAX_READ_ERRORS = 10;

    private final Logger mLog = Logger.getLogger(BTLink.class);
    private final String mAddress;
    private final BluetoothAdapter mAdapter;
    private final Owner mOwner;

    private BTState mState = BTState.BT_STATE_DISCONNECTED;
    private ConnectThread mConnectThread;
    private ConnectedThread mConnectedThread;

    public BTLink(String address, BluetoothAdapter adapter, Owner owner) {
        mAddress = address;
        mAdapter = adapter;
        mOwner = owner;
    }

    public String getAddress() { return mAddress; }

    public synchronized boolean isConnected() { return mState == BTState.BT_STATE_CONNECTED; }

    /** Closes this link if it is up or being made, then connects again. */
    public synchronized void connect() {
        closeThreads();
        mState = BTState.BT_STATE_CONNECTING;
        mLog.info("Link " + mAddress + ": connecting");
        mOwner.onLinkStatus(mAddress, BTBroadcastEvents.BT_STATUS_CONNECTING);
        mConnectThread = new ConnectThread();
        mConnectThread.start();
    }

    /** Ends this link. The owner gets DISCONNECTED once if the link was up or being made. */
    public synchronized void close() {
        closeThreads();
        ended(BTBroadcastEvents.BT_STATUS_DISCONNECTED);
    }

    /** Sends bytes on this link; logged and dropped if it is not up. */
    public void write(byte[] bytes) {
        ConnectedThread t;
        synchronized (this) {
            t = (mState == BTState.BT_STATE_CONNECTED) ? mConnectedThread : null;
        }
        if (t != null) t.write(bytes);
        else mLog.error("Link " + mAddress + ": tried to send while not connected");
    }

    private void closeThreads() {
        if (mConnectThread != null) { mConnectThread.cancel(); mConnectThread = null; }
        if (mConnectedThread != null) { mConnectedThread.cancel(); mConnectedThread = null; }
    }

    /** The link has ended: report it once. Call while holding the lock. */
    private void ended(int status) {
        if (mState == BTState.BT_STATE_DISCONNECTED) return;
        mState = BTState.BT_STATE_DISCONNECTED;
        mLog.info("Link " + mAddress + ": ended, status " + status);
        mOwner.onLinkStatus(mAddress, status);
    }

    private synchronized void connected(ConnectThread from, BluetoothSocket socket) {
        if (from != mConnectThread) { closeQuietly(socket); return; }  // replaced meanwhile
        mConnectThread = null;
        mConnectedThread = new ConnectedThread(socket);
        mConnectedThread.start();
        mState = BTState.BT_STATE_CONNECTED;
        mLog.info("Link " + mAddress + ": connected");
        mOwner.onLinkStatus(mAddress, BTBroadcastEvents.BT_STATUS_CONNECTED);
    }

    private synchronized void connectFailed(ConnectThread from) {
        if (from != mConnectThread) return;
        mConnectThread = null;
        ended(BTBroadcastEvents.BT_STATUS_CONNECTION_ERROR);
    }

    private synchronized void readEnded(ConnectedThread from) {
        if (from != mConnectedThread) return;
        mConnectedThread = null;
        ended(BTBroadcastEvents.BT_STATUS_DISCONNECTED);
    }

    private synchronized void writeFailed(ConnectedThread from) {
        if (from != mConnectedThread) return;
        mOwner.onLinkStatus(mAddress, BTBroadcastEvents.BT_STATUS_CONNECTION_ERROR);
    }

    private static void closeQuietly(BluetoothSocket s) {
        try { if (s != null) s.close(); } catch (Exception ignored) { /* already closed */ }
    }

    private class ConnectThread extends Thread {
        private volatile boolean mmCancelled = false;
        private volatile BluetoothSocket mmSocket;

        @Override
        public void run() {
            for (int i = 1; i <= CONNECT_TRIES && !mmCancelled; i++) {
                try {
                    mAdapter.cancelDiscovery();   // discovery slows the connection down
                    BluetoothDevice device = mAdapter.getRemoteDevice(mAddress);
                    mmSocket = device.createInsecureRfcommSocketToServiceRecord(SPP_UUID);
                    mmSocket.connect();
                    connected(this, mmSocket);
                    return;
                } catch (Exception e) {
                    mLog.error("Link " + mAddress + ": try " + i + " failed: " + e.getMessage());
                    closeQuietly(mmSocket);
                    mmSocket = null;
                }
                try { Thread.sleep(RETRY_PAUSE_MS); } catch (InterruptedException ignored) { }
            }
            connectFailed(this);
        }

        void cancel() { mmCancelled = true; closeQuietly(mmSocket); }
    }

    private class ConnectedThread extends Thread {
        private final BluetoothSocket mmSocket;
        private InputStream mmIn;
        private OutputStream mmOut;

        ConnectedThread(BluetoothSocket socket) {
            mmSocket = socket;
            try {
                mmIn = socket.getInputStream();
                mmOut = socket.getOutputStream();
            } catch (Exception e) {
                mLog.error("Link " + mAddress + ": streams not created: " + e.getMessage());
            }
        }

        @Override
        public void run() {
            byte[] buffer = new byte[8192];
            int errors = 0;
            while (mmIn != null && errors < MAX_READ_ERRORS) {
                try {
                    int n = mmIn.read(buffer);
                    if (n < 0) break;              // end of stream: the watch closed the link
                    errors = 0;
                    mOwner.onLinkData(mAddress, buffer, n);
                } catch (Exception e) {
                    String m = String.valueOf(e.getMessage());
                    if (m.contains("socket closed")) break;
                    mLog.error("Link " + mAddress + ": read error: " + m);
                    errors++;
                }
            }
            readEnded(this);
        }

        void write(byte[] bytes) {
            try {
                mmOut.write(bytes);
                mmOut.flush();
            } catch (Exception e) {
                mLog.error("Link " + mAddress + ": write error: " + e.getMessage());
                writeFailed(this);
            }
        }

        void cancel() { closeQuietly(mmSocket); }
    }
}
