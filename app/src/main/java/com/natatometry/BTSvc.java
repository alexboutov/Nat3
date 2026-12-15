package com.natatometry;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothSocket;
import android.content.Intent;
import android.os.Binder;
import android.os.IBinder;

/** BTSvc, the last of 9 classes, each extending the one before: BTSvcPart01 > BTSvcPart02 > BTSvcPart03 >
 * BTSvcPart04 > BTSvcPart05 > BTSvcPart06 > BTSvcPart07 > BTSvcPart08 > BTSvc. Split on 2026-12-15 (code moved,
 * not changed). This part: the fields, onCreate, onBind, LocalBinder, BTClassicSvc.
 */
public class BTSvc extends BTSvcPart08 {

    @Override
    public void onCreate() {
        super.onCreate();

        mBTClassicStrategy = new BTClassicSvc(); //comment out to use BTLE only

        if (!isBleSupported())
            mBTUseDiscovery = true;

//        if (isBleSupported())
////	    	mBTClassicStrategy = mBTleStrategy = new BTBleSvc();  //uncomment to use BTLE only
//            mBTleStrategy = new BTBleSvc();  //comment out to use BTLE only
//        else
        mBTleStrategy = new BTNopSvc();

        /* Get the Bluetooth adapter (this class assumes it is already activated) */
        mBluetoothAdapter = BluetoothAdapter.getDefaultAdapter();

        if (mBluetoothAdapter == null) {
            mLog.error("BT adapter is NULL - BT not active");
        }
    }

    @Override
    public synchronized IBinder onBind(Intent intent) {
        return mBinder;
    }

    public class LocalBinder extends Binder {
        public BTSvc getService() {
            return BTSvc.this;
        }
    }

    final IBinder mBinder = new LocalBinder();

    class BTClassicSvc extends BTClassicSvcPart5 {

        @Override
        public synchronized void closeConnection() {
            if (mConnectThread != null) {
                mConnectThread.cancel();
                mConnectThread = null;
            }

            if (mConnectedThread != null) {
                mConnectedThread.cancel();
                mConnectedThread = null;
            }

            if (mAcceptThread != null)
            {
                mAcceptThread.cancel();     // stop listening; PeerDevComm starts it again where needed
                mAcceptThread = null;
            }

            if (mBluetoothAdapter != null)
            {
                mBluetoothAdapter.cancelDiscovery();
            }

            try
            {
                unregisterReceiver(BTActionReceiver);
            } catch (Exception e) {
                mLog.debug("Exception unregistering bt service receivers", e);
            }
        }

        public void write(byte[] out)
        {
            // Create temporary object
            ConnectedThread r;
            // Synchronize a copy of the ConnectedThread
            synchronized (obj)
            {
                if (mBTState != BTState.BT_STATE_CONNECTED)
                    return;
                r = mConnectedThread;
            }
            // Perform the write unsynchronized
            r.write(out);
        }

        void doConnect()
        {
            try {
                BluetoothDevice device = mBluetoothAdapter.getRemoteDevice(mBTDevAddr);

                //            if (mBTState == BTState.BT_STATE_CONNECTING)
                {
                    if (mConnectThread != null) {
                        mConnectThread.cancel();
                        mConnectThread = null;
                    }
                }

                // Cancel any thread currently running a connection
                if (mConnectedThread != null) {
                    mConnectedThread.cancel();
                    mConnectedThread = null;
                }

                notifyBTConnecting();

                mCancel = false;
                mConnectThread = new ConnectThread(device);
                mConnectThread.start();
            } catch (Exception ex) {
                mLog.error(ex);
                notifyBTConnectError();
            }
        }

        synchronized void connected(BluetoothSocket mmSocket, BluetoothDevice mmDevice)
        {
            // Cancel the thread that completed the connection
            if (mConnectThread != null)
            {
                mConnectThread.cancel();
                mConnectThread = null;
            }

            // Cancel any thread currently running a connection
            if (mConnectedThread != null)
            {
                mConnectedThread.cancel();
                mConnectedThread = null;
            }

            // Do work to manage the connection (in a separate thread)
            mConnectedThread = new ConnectedThread(mmSocket);
            mConnectedThread.start();

            notifyBTConnected();
        }
    }
}
