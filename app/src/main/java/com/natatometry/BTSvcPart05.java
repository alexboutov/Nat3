package com.natatometry;

import android.bluetooth.BluetoothServerSocket;
import android.bluetooth.BluetoothSocket;

/** BTSvc, part 5 of 9 (code moved from BTSvc.java on 2026-12-15, not changed): BTClassicSvcPart2. */
public abstract class BTSvcPart05 extends BTSvcPart04 {
    /** BTClassicSvc, part 2 of 6 (code moved, not changed). */
    abstract class BTClassicSvcPart2 extends BTClassicSvcPart1 {
        AcceptThread mAcceptThread;

        /**
         * This thread runs while listening for incoming connections. It behaves
         * like a server-side client. It runs until a connection is accepted
         * (or until cancelled).
         */
        class AcceptThread extends Thread {
            // The local server socket; null if listening could not be started (e.g. Bluetooth off)
            final BluetoothServerSocket mmServerSocket;
            volatile boolean mmCancelled = false;

            public AcceptThread() {
                BluetoothServerSocket tmp = null;
                // Create a new listening server socket
                try {
                    tmp = mBluetoothAdapter.listenUsingRfcommWithServiceRecord("BT_SERVER", SPP_UUID);
                } catch (Exception e) {
                    mLog.error("listen() failed", e);
                }
                mmServerSocket = tmp;
            }

            @Override
            public void run() {
                if (mmServerSocket == null) {
                    // This thread ends; PeerDevComm finds no listener and starts a new one.
                    mLog.error("No server socket, not listening");
                    return;
                }

                BluetoothSocket mBluetoothSocket = null;

                // Wait until a connection is accepted or the wait ends with an error
                try {
                    mLog.info("Accepting on socket");
                    mBluetoothSocket = mmServerSocket.accept();
                } catch (Exception e) {
                    mLog.error("accept() ended" + (mmCancelled ? " (listener closed): " : " with an error: ") + e.getMessage());
                }

                if (mBluetoothSocket != null) {
                    mLog.info( "Accept BT Socket is created");

                    try {
                        mmServerSocket.close();
                    } catch (Exception ex) {
                        mLog.error(ex);
                    }

                    // Do work to manage the connection (in a separate thread)
                    mConnectedThread = new ConnectedThread(mBluetoothSocket);
                    mConnectedThread.start();

                    notifyBTConnected();
                } else {
                    // This thread ends; PeerDevComm finds no listener and starts a new one.
                    mLog.info( "Error on Accept BT Socket");
                    try {
                        mmServerSocket.close();
                    } catch (Exception ex) {
                        mLog.error(ex);
                    }
                }
            }

            /** Stops listening: the wait in run() ends and the thread ends. */
            public void cancel() {
                mmCancelled = true;
                try {
                    if (mmServerSocket != null)
                        mmServerSocket.close();
                } catch (Exception ex) {
                    mLog.error(ex);
                }
            }

            public void disconnect() {
                if (mConnectedThread != null) {
                    mConnectedThread.cancel();
                    mConnectedThread = null;
                }
            }
        }
    }
}
