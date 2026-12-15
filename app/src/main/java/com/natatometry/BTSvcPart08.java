package com.natatometry;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothServerSocket;
import android.content.BroadcastReceiver;
import android.content.IntentFilter;
import java.util.Set;

/** BTSvc, part 8 of 9 (code moved from BTSvc.java on 2026-12-15, not changed): BTClassicSvcPart5. */
public abstract class BTSvcPart08 extends BTSvcPart07 {
    /** BTClassicSvc, part 5 of 6 (code moved, not changed). */
    abstract class BTClassicSvcPart5 extends BTClassicSvcPart4 {
        abstract void doConnect();  // implemented in a later part

        @Override
        public synchronized void connectToDevice(boolean sameDevice)
        {
            try
            {
                if (mBTUseDiscovery)
                {
                    /* clear any previously found devices from the list */
                    mBtDeviceList.clear();

                    /* Register the BroadcastReceiver */
                    IntentFilter filter = new IntentFilter(BluetoothDevice.ACTION_FOUND);
                    filter.addAction(BluetoothDevice.ACTION_UUID);
                    filter.addAction(BluetoothAdapter.ACTION_DISCOVERY_STARTED);
                    filter.addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED);
                    filter.addAction(BluetoothDevice.ACTION_PAIRING_REQUEST);
                    registerReceiver(BTActionReceiver, filter); // Don't forget to unregister when done

                    mBluetoothAdapter.startDiscovery();
                }
                else
                {
                    /* Register the BroadcastReceiver */
                    IntentFilter filter = new IntentFilter(BluetoothDevice.ACTION_FOUND);
                    filter.addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED);
                    //			    filter.addAction(BluetoothDevice.ACTION_PAIRING_REQUEST);
                    registerReceiver(BTActionReceiver, filter); // Don't forget to unregister when done

                    if (!sameDevice)
                    {
                        //				    for (BtDeviceInfo device : mBtDeviceList.values())
                        //					{
                        //						mBTDevAddr = device.mDevAddr;
                        //					}
                        Set<String> keySet = mBtDeviceList.keySet();
                        if (keySet.size() > 0)
                        {
                            Object firstKey = keySet.toArray()[0];
                            BtDeviceInfo valueForFirstKey = mBtDeviceList.get(firstKey);

                            mBTDevAddr = valueForFirstKey.mDevAddr;
                            mLog.debug("Using Bluetooth address: " + mBTDevAddr);
                        }
                        else
                        {
                            mBTDevAddr = DEFAULT_DEV_ADDR;
                            mLog.info("No Bluetooth devices found during discovery, using default address: " + DEFAULT_DEV_ADDR);
                        }
                    }

                    doConnect();
                }
            }
            catch (Exception ex)
            {
                mLog.error(ex);
            }
        }

        @Override
        public synchronized void connectToDevice(String deviceAddr)
        {
            try
            {
                /* Register the BroadcastReceiver */
                IntentFilter filter = new IntentFilter(BluetoothDevice.ACTION_FOUND);
                filter.addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED);
//			    filter.addAction(BluetoothDevice.ACTION_PAIRING_REQUEST);
                registerReceiver(BTActionReceiver, filter); // Don't forget to unregister when done

                mBTDevAddr = deviceAddr;
                mLog.debug("Using Bluetooth address: " + mBTDevAddr);

                doConnect();
            }
            catch (Exception ex)
            {
                mLog.error(ex);
                ex.printStackTrace();
            }
        }

        @Override
        public void receiveConnection() {
            mLog.info("Starting receive connection");
            if(mAcceptThread != null) {
                mAcceptThread.cancel();     // close the old listening socket: one listener at a time
                mAcceptThread.disconnect();
                mAcceptThread = null;
            }

            if (mConnectedThread != null) {
                mConnectedThread.cancel();
                mConnectedThread = null;
            }

            // Start the thread to listen on a BluetoothServerSocket
            mAcceptThread = new AcceptThread();
            mAcceptThread.start();
        }

        @Override
        public boolean isLinkUpOrListening() {
            ConnectedThread connected = mConnectedThread;
            AcceptThread accept = mAcceptThread;
            return (connected != null && connected.isAlive()) || (accept != null && accept.isAlive());
        }

        @Override
        public synchronized void sendMsg(byte bytes[])
        {
            byte[] dummyBytes = {(byte) 0xA5, (byte) 0xA5, (byte) 0xA5, (byte) 0xA5};

            try
            {
                if (mBTState == BTState.BT_STATE_CONNECTED)
                {
//					mConnectedThread.write(dummyBytes);
                    mConnectedThread.write(bytes);
                }
                else
                {
                    mLog.error("Tried to send msg when BT not connected");
                }
            }
            catch (Exception ex)
            {
                mLog.error("Write exception: " + ex.getMessage());
            }
        }
    }
}
