package com.natatometry;

import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothSocket;
import java.io.IOException;

/** BTSvc, part 6 of 9 (code moved from BTSvc.java on 2026-12-15, not changed): BTClassicSvcPart3. */
public abstract class BTSvcPart06 extends BTSvcPart05 {
    /** BTClassicSvc, part 3 of 6 (code moved, not changed). */
    abstract class BTClassicSvcPart3 extends BTClassicSvcPart2 {
        abstract void connected(BluetoothSocket mmSocket, BluetoothDevice mmDevice);  // implemented in a later part
        ConnectThread mConnectThread;

        class ConnectThread extends Thread
        {
            BluetoothSocket mmSocket;
            final BluetoothDevice mmDevice;

            public ConnectThread(BluetoothDevice device)
            {
                this.mmDevice = device;
                BluetoothSocket tmp = null;

                mLog.info("Attempting to connect to Bluetooth device: " + device.getAddress());

                try
                {
                    tmp = device.createInsecureRfcommSocketToServiceRecord(SPP_UUID);
                }
                catch (IOException e)
                {
                    mLog.error("Error creating RF socket for Bluetooth: " + e.getMessage());
                }
                mmSocket = tmp;
            }

            @Override
            public void run()
            {
                boolean connected = false;
                int retries = 5;

                while ((retries > 0) && (!connected) && (!mCancel))
                {
                    // Cancel discovery because it will slow down the connection
                    mBluetoothAdapter.cancelDiscovery();
                    try
                    {
                        // Connect the device through the socket. This will block
                        // until it succeeds or throws an exception
                        if (mmSocket != null) {
                            mmSocket.connect();
                            connected = true;
                        }
                    }
                    catch (IOException ex)
                    {
                        if (ex.getMessage().equals("File descriptor in bad state"))
                        {
                            mLog.error("BT IOException: " + ex.getMessage());
                            mLog.error("");
                            connected = true;
                        }
                        else
                        {
                            mLog.error("BT Connect Exception: " + ex.getMessage());
//			                try
//			                {
//			                	mLog.error("trying fallback BT socket connection...");
//
//			                	mmSocket =(BluetoothSocket)mmDevice.getClass().getMethod("createRfcommSocket", new Class[] {int.class}).invoke(mmDevice,2);
//			                	mmSocket.connect();
//					        	connected = true;
//			                }
//			                catch (Exception e2)
//			                {
//					        	mLog.error("BT Connect Exception (2): " + e2.getMessage());
//			                }
                        }
                    }
                    if (!connected)
                    {
                        mLog.error("Retrying connection, retry #: " + (6-retries));
                        try {
                            Thread.sleep(1000);
                        } catch (InterruptedException e) {
                            // TODO Auto-generated catch block
                            e.printStackTrace();
                        }
                    }
                    retries--;
                }

                if (!connected)
                {
                    // Unable to connect; close the socket and get out
                    try
                    {
                        if (mmSocket != null)
                            mmSocket.close();
                    }
                    catch (IOException e)
                    {
                        mLog.error("Close BT Socket Exception" + e.getMessage());
                    }

                    connectionFailed();
                    return;
                }

                synchronized (BTClassicSvcPart3.this)
                {
                    mConnectThread = null;
                }
                connected(mmSocket, mmDevice);
            }

            /** Will cancel an in-progress connection, and close the socket */
            public void cancel()
            {
                mCancel = true;
                try
                {
                    if (mmSocket != null)
                        mmSocket.close();
                }
                catch (IOException e)
                {
                    mLog.error("Close Exception during cancel(): " + e.getMessage());
                }
                notifyBTDisconnected();
            }
        }
    }
}
