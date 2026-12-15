package com.natatometry;

import android.annotation.SuppressLint;
import android.app.Service;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Parcelable;
import java.util.Set;
import java.util.UUID;

/** BTSvc, part 7 of 9 (code moved from BTSvc.java on 2026-12-15, not changed): BTClassicSvcPart4. */
public abstract class BTSvcPart07 extends BTSvcPart06 {
    /** BTClassicSvc, part 4 of 6 (code moved, not changed). */
    abstract class BTClassicSvcPart4 extends BTClassicSvcPart3 {
        abstract void doConnect();  // implemented in a later part

        final BroadcastReceiver BTActionReceiver = new BroadcastReceiver()
        {
            @SuppressLint("NewApi")
            @Override
            public void onReceive(Context context, Intent intent)
            {
                String action = intent.getAction();

                if (BluetoothDevice.ACTION_FOUND.equals(action))
                {
                    BluetoothDevice device = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);

                    if (device.getName() != null)
                    {
                        mLog.debug("Device found: " + device.getName() + ", " + device);
                        if (device.getName().equals(Constants.BT_DEV_NAME))
                        {
                            BtDeviceInfo deviceInfo = new BtDeviceInfo();
                            deviceInfo.mDevAddr = reverseMacAddr(device.getAddress());
                            mBtDeviceList.put(deviceInfo.mDevAddr, deviceInfo);
                            broadcastBTDevEvent(BTBroadcastEvents.BT_DEV_EVENT_DEV_DISCOVERED, deviceInfo.mDevAddr);
                        }
                    }
                }
                else if (BluetoothDevice.ACTION_BOND_STATE_CHANGED.equals(action))
                {
                    try
                    {
                        BluetoothDevice device = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);

//						if (device.getBondState() == BluetoothDevice.BOND_BONDING)
//							device.setPairingConfirmation(true);
                    }
                    catch(Exception e)
                    {
                        mLog.error(e);
                    }
                }
//				else if (BluetoothDevice.ACTION_PAIRING_REQUEST.equals(action))
//				{
//					try
//					{
//						BluetoothDevice device = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
//						byte[] pin = (byte[]) BluetoothDevice.class.getMethod("convertPinToBytes", String.class).invoke(BluetoothDevice.class, "1234");
//						Method m = device.getClass().getMethod("setPin", byte[].class);
//						m.invoke(device, pin);
//						device.setPairingConfirmation(true);
////						device.getClass().getMethod("setPairingConfirmation", boolean.class).invoke(device, true);
//					}
//				    catch(Exception e)
//				    {
//				    	mLog.error(e);
//				    }
//				}
                else
                {
                    if (BluetoothDevice.ACTION_UUID.equals(action))
                    {
                        BluetoothDevice device = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
                        Parcelable[] uuidExtra = intent.getParcelableArrayExtra(BluetoothDevice.EXTRA_UUID);

                        mLog.debug("Discovery: UUID Action");

                        if (uuidExtra != null)
                        {
                            for (int i=0; i<uuidExtra.length; i++)
                            {
                                mLog.debug("Device: " + device.getName() + ", " + device + ", Service: " + uuidExtra[i].toString());
                            }
                        }
                    }
                    else
                    {
                        if (BluetoothAdapter.ACTION_DISCOVERY_STARTED.equals(action))
                        {
                            mLog.debug("Discovery Started...");
                        }
                        else if (BluetoothAdapter.ACTION_DISCOVERY_FINISHED.equals(action))
                        {
                            mLog.debug("Discovery Finished");

//							for (BtDeviceInfo deviceInfo : mBtDeviceList.values())
//							{
//								mBTDevAddr = deviceInfo.mDevAddr;
//							}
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

                            doConnect();
                        }
//						if (BluetoothAdapter.ACTION_DISCOVERY_STARTED.equals(action))
//						{
//							mLog.debug("Discovery Started...");
//						}
//						else
//						{
//							if (BluetoothAdapter.ACTION_DISCOVERY_FINISHED.equals(action))
//							{
//								mLog.debug("Discovery Finished");
//
//								for (BluetoothDevice device : mBtDeviceList.values())
//								{
//									// Get Services for paired devices
//									mLog.debug("Getting Services for " + device.getName() + ", " + device);
//
//									if (!device.fetchUuidsWithSdp())
//									{
//										mLog.debug("SDP Failed for " + device.getName());
//									}
//								}
//							}
//						}
                    }
                }
            }
        };

        @Override
        public void startScanMode() { }

        @Override
        public void stopScanMode() { }

        @Override
        public void enableLiveSwimData() {}

        @Override
        public void disableLiveSwimData() {}
    }
}
