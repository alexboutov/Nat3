package com.natatometry;

import android.bluetooth.BluetoothSocket;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.UUID;

/** BTSvc, part 4 of 9 (code moved from BTSvc.java on 2026-12-15, not changed): BTClassicSvcPart1. */
public abstract class BTSvcPart04 extends BTSvcPart03 {
    /** BTClassicSvc, part 1 of 6 (code moved, not changed). */
    abstract class BTClassicSvcPart1 implements BTSvcStrategy {
        final UUID SPP_UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");  /* Well known SPP UUID */
        ConnectedThread mConnectedThread;

        class ConnectedThread extends Thread
        {
            BluetoothSocket mmSocket;
            InputStream mmInStream;
            OutputStream mmOutStream;

            public ConnectedThread(BluetoothSocket socket)
            {
                mmSocket = socket;
                InputStream tmpIn = null;
                OutputStream tmpOut = null;

                // Get the input and output streams, using temp objects because
                // member streams are final
                try
                {
                    tmpIn = socket.getInputStream();
                    tmpOut = socket.getOutputStream();
                }
                catch (IOException e)
                {
                    mLog.error("temp sockets not created: " + e.getMessage());
                }
                mmInStream = tmpIn;
                mmOutStream = tmpOut;
            }

            /* create read thread for receiving messages from BT receiver */
            @Override
            public void run()
            {
                byte[] buffer = new byte[8192];  // buffer store for the stream
                int bytes; // bytes returned from read()
                boolean cancel = false;
                int count = 0;
//		        int bytesRcvd = 0;

                /* Keep listening to the InputStream until an exception occurs */
                while (!cancel && (count < 10))
                {
                    try
                    {
                        // Read from the InputStream
                        bytes = mmInStream.read(buffer);
//		                bytesRcvd += bytes;
//		                String info = String.format("BYTES: %d", bytesRcvd);
//		                mLog.error(info);
                        count = 0;

                        broadcastRcvMsg(buffer, bytes);
                    }
                    catch (IOException e)
                    {
                        if ((e.getMessage().equals("socket closed") || e.getMessage().equals("bt socket closed")))
                        {
                            mLog.error("BT read thread disconnected: " + e.getMessage());
                            notifyBTDisconnected();
                            cancel = true;
                        }
                        else
                        {
                            mLog.error("IOException on read thread: " + e.getMessage());
                            count++;  //make sure we don't loop through too many times on the same error
                        }
                    }
                    catch (Exception e)
                    {
                        mLog.error("BT read thread exception: " + e.getMessage());
                        notifyBTDisconnected();
                        cancel = true;
                    }
                }

//		        if (!cancel)
                notifyBTDisconnected();
            }

            /* Call this from the main activity to send data to the remote device */
            public void write(byte[] bytes)
            {
                try
                {
                    mmOutStream.write(bytes);
                    mmOutStream.flush();
                }
                catch (Exception e)
                {
                    mLog.error("BT write exception: " + e.getMessage());
                    broadcastBTConnStatus(BTBroadcastEvents.BT_STATUS_CONNECTION_ERROR);
                }
            }

            /* Call this from the main activity to shutdown the connection */
            public void cancel()
            {
                try
                {
                    mmSocket.close();
                    mmInStream = null;
                    mmOutStream = null;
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
