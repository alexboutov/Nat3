package com.natatometry;

import android.annotation.SuppressLint;
import android.app.Service;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothServerSocket;
import android.bluetooth.BluetoothSocket;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.os.Binder;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Parcelable;

import org.apache.log4j.Logger;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import java.util.UUID;

public class BTSvc extends Service implements BTLink.Owner {
    private final Logger mLog = Logger.getLogger(BTSvc.class);

    protected static String DEFAULT_DEV_ADDR = "55:55:55:55:33:55";
    protected BluetoothAdapter mBluetoothAdapter;
    protected static String mBTDevAddr = DEFAULT_DEV_ADDR; /* default device address for SwimSensor device */

    private BTSvcStrategy mBTleStrategy;
    private BTSvcStrategy mBTClassicStrategy;
    protected HashMap<String, BtDeviceInfo> mBtDeviceList = new HashMap<String, BtDeviceInfo>();

    protected static boolean mBTUseDiscovery = false;

    public static HashMap<String, HashSet<String>> mAdvWktDataDevList = new HashMap<String, HashSet<String>>();

    /* BT state */
    protected static BTState mBTState = BTState.BT_STATE_NONE;

    /**
     * Video phone: one link per sensor watch, by Bluetooth address (two watches in one
     * recording, plan of 2026-12-09). Their broadcasts carry BTBroadcastEvents.BT_DEV_ADDR.
     * The single link above (mBTState, BTClassicSvc) stays for the watch and the sensor phone.
     */
    private final HashMap<String, BTLink> mLinks = new HashMap<String, BTLink>();

    protected boolean mCancel = false;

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

    @Override
    public synchronized boolean onUnbind(Intent intent) {
        return true;
    }

    @Override
    public synchronized void onRebind(Intent intent) {
    }

    public class LocalBinder extends Binder {
        public BTSvc getService() {
            return BTSvc.this;
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        mLog.debug("BT service starting...");

        return START_STICKY;
    }

    private final IBinder mBinder = new LocalBinder();

    public synchronized boolean isConnected() {
        return (mBTState == BTState.BT_STATE_CONNECTED);
    }

    public synchronized static BTState getBTState() {
        return mBTState;
    }

    public synchronized void notifyBind() {
        switch (mBTState) {
            case BT_STATE_CONNECTED:
                broadcastBTConnStatus(BTBroadcastEvents.BT_STATUS_CONNECTED);
                break;

            case BT_STATE_CONNECTING:
                broadcastBTConnStatus(BTBroadcastEvents.BT_STATUS_CONNECTING);
                break;

            case BT_STATE_DISCONNECTED:
                broadcastBTConnStatus(BTBroadcastEvents.BT_STATUS_DISCONNECTED);
                break;
        }
    }

    @SuppressLint("InlinedApi")
    public boolean isBleSupported() {
        int currentapiVersion = android.os.Build.VERSION.SDK_INT;

        if (currentapiVersion >= android.os.Build.VERSION_CODES.JELLY_BEAN_MR2) {
            return getPackageManager().hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE);
        } else
            return false;
    }

    public synchronized void connectBT(boolean sameDevice) {
        if (mBTState == BTState.BT_STATE_SCAN_ADV)
            mBTleStrategy.stopScanMode();

        /* force connection restart */
        mBTClassicStrategy.closeConnection();
        mBTClassicStrategy.connectToDevice(sameDevice);
    }

    public synchronized void connectBT(String deviceAddr) {
        if (mBTState == BTState.BT_STATE_SCAN_ADV)
            mBTleStrategy.stopScanMode();

        /* force connection restart */
        mBTClassicStrategy.closeConnection();
        mBTClassicStrategy.connectToDevice(deviceAddr);
    }

    /** Video phone: connects (or connects again) the link to one watch; the other link is left alone. */
    public void connectLink(String deviceAddr) {
        BTLink link;
        synchronized (mLinks) {
            link = mLinks.get(deviceAddr);
            if (link == null) {
                link = new BTLink(deviceAddr, mBluetoothAdapter, this);
                mLinks.put(deviceAddr, link);
            }
        }
        link.connect();
    }

    /** Video phone: ends the link to one watch. */
    public void closeLink(String deviceAddr) {
        BTLink link;
        synchronized (mLinks) {
            link = mLinks.remove(deviceAddr);
        }
        if (link != null)
            link.close();
    }

    /** Video phone: true while the link to this watch is up. */
    public boolean isLinkConnected(String deviceAddr) {
        synchronized (mLinks) {
            BTLink link = mLinks.get(deviceAddr);
            return link != null && link.isConnected();
        }
    }

    /** Video phone: sends on the link to one watch. */
    public void sendMsg(String deviceAddr, byte[] msg) {
        BTLink link;
        synchronized (mLinks) {
            link = mLinks.get(deviceAddr);
        }
        if (link != null)
            link.write(msg);
        else
            mLog.error("No link to " + deviceAddr + ": message not sent");
    }

    private void closeAllLinks() {
        synchronized (mLinks) {
            for (BTLink link : mLinks.values())
                link.close();
            mLinks.clear();
        }
    }

    @Override
    public void onLinkStatus(String address, int status) {
        broadcastBTConnStatus(status, address);
    }

    @Override
    public void onLinkData(String address, byte[] data, int len) {
        broadcastRcvMsg(data, len, address);
    }

    public void receiveBTConnection() {
        mBTClassicStrategy.receiveConnection();
    }

    /**
     * true while a connection is up or this device is waiting for one. A device that waits for
     * connections (watch, sensor phone) and gets false here has to start waiting again:
     * PeerDevComm checks this every few seconds.
     */
    public boolean isLinkUpOrListening() {
        return mBTClassicStrategy.isLinkUpOrListening();
    }

    public boolean isBluetoothOn() {
        try {
            return mBluetoothAdapter != null && mBluetoothAdapter.isEnabled();
        } catch (Exception e) {
            return true;    // state not readable: let the caller try
        }
    }

    public synchronized void disconnectBT()
    {
        mBTClassicStrategy.closeConnection();
    }

    public synchronized void disconnectBTAndRemoveDevice()
    {
        mBTClassicStrategy.closeConnection();
        mBtDeviceList.remove(mBTDevAddr);
    }

    public void startScanMode()
    {
        if (mBTleStrategy != null)
            mBTleStrategy.startScanMode();
        else
            mLog.error("mBTleStrategy is null");
    }

    public void stopScanMode()
    {
        mBTleStrategy.stopScanMode();
    }

    public void enableLiveSwimData()
    {
        mBTleStrategy.enableLiveSwimData();
    }

    public void disableLiveSwimData()
    {
        mBTleStrategy.disableLiveSwimData();
    }

    protected void setState(BTState state)
    {
        mBTState = state;
    }

    public Set<String> getBtDeviceList()
    {
        return mBtDeviceList.keySet();
    }

    public int getNumBtDevices()
    {
        return mBtDeviceList.size();
    }

    public void clearBtDeviceList()
    {
        mBtDeviceList.clear();
    }

    @Override
    public boolean stopService(Intent name)
    {
        closeAllLinks();
        mBTClassicStrategy.closeConnection();
        mBTleStrategy.stopScanMode();
        mLog.debug("BT service stopped");
        return super.stopService(name);
    }

    @Override
    public void onDestroy()
    {
        closeAllLinks();
        mBTClassicStrategy.closeConnection();
        mBTleStrategy.stopScanMode();
        mLog.debug("BT service destroyed");
        super.onDestroy();
    }

    public void sendMsg(byte[] msg)
    {
        mBTClassicStrategy.sendMsg(msg);
    }

    public String getConnDevAddr()
    {
        if (mBTState == BTState.BT_STATE_CONNECTED)
            return mBTDevAddr;
        else
            return null;
    }

    protected void connectionFailed()
    {
        mBTClassicStrategy.closeConnection();
        broadcastBTConnStatus(BTBroadcastEvents.BT_STATUS_CONNECTION_ERROR);
    }

    protected void connectionLost()
    {
        mBTClassicStrategy.closeConnection();
        broadcastBTConnStatus(BTBroadcastEvents.BT_STATUS_DISCONNECTED);
    }

    protected void notifyBTConnected()
    {
        mLog.info("BT connected");
        setState(BTState.BT_STATE_CONNECTED);
        broadcastBTConnStatus(BTBroadcastEvents.BT_STATUS_CONNECTED);
    }

    protected void notifyBTConnecting()
    {
        mLog.info("BT connecting");
        setState(BTState.BT_STATE_CONNECTING);
        broadcastBTConnStatus(BTBroadcastEvents.BT_STATUS_CONNECTING);
    }

    protected void notifyBTDisconnected()
    {
        mLog.info("BT disconnected");
        setState(BTState.BT_STATE_DISCONNECTED);
        broadcastBTConnStatus(BTBroadcastEvents.BT_STATUS_DISCONNECTED);
    }

    protected void notifyBTConnectError()
    {
        mLog.info("BT connection error");
        setState(BTState.BT_STATE_DISCONNECTED);
        broadcastBTConnStatus(BTBroadcastEvents.BT_STATUS_CONNECTION_ERROR);
    }

//	public void toast(String msg)
//	{
//	    Toast.makeText(getApplicationContext(), msg, Toast.LENGTH_SHORT).show();
//	}

    protected void broadcastBTConnStatus(int status)
    {
        broadcastBTConnStatus(status, null);
    }

    /** devAddr: the watch of a link of the video phone; null for the single link. */
    protected void broadcastBTConnStatus(int status, String devAddr)
    {
        Intent intent = new Intent();
        intent.addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES);
        intent.setAction(BTBroadcastEvents.BT_CONN_STATUS_BROADCAST);
        intent.putExtra(BTBroadcastEvents.BT_CONN_STATUS, status);
        if (devAddr != null)
            intent.putExtra(BTBroadcastEvents.BT_DEV_ADDR, devAddr);
        sendBroadcast(intent);
    }

    protected void broadcastBTDevEvent(int event, String devAddr)
    {
        Intent intent = new Intent();
        intent.addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES);
        intent.setAction(BTBroadcastEvents.BT_CONN_STATUS_BROADCAST);
        intent.putExtra(BTBroadcastEvents.BT_DEV_EVENT, event);
        intent.putExtra(BTBroadcastEvents.BT_DEV_EVENT_DEV_ADDR, devAddr);
        sendBroadcast(intent);
    }

    protected void broadcastRcvMsg(byte[] msg, int numBytes)
    {
        broadcastRcvMsg(msg, numBytes, null);
    }

    /** devAddr: the watch of a link of the video phone; null for the single link. */
    protected void broadcastRcvMsg(byte[] msg, int numBytes, String devAddr)
    {
        Intent intent = new Intent();
        intent.addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES);
        intent.setAction(BTBroadcastEvents.BT_RCV_MSG_BROADCAST);
        intent.putExtra(BTBroadcastEvents.BT_RCV_MSG, msg);
        intent.putExtra(BTBroadcastEvents.BT_RCV_MSG_LEN, numBytes);
        if (devAddr != null)
            intent.putExtra(BTBroadcastEvents.BT_DEV_ADDR, devAddr);
        sendBroadcast(intent);
    }

    protected void broadcastRcvEvent(int eventType, byte[] eventData, String devAddr)
    {
        Intent intent = new Intent();
        intent.addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES);
        intent.setAction(BTBroadcastEvents.BT_RCV_EVENT_BROADCAST);
        intent.putExtra(BTBroadcastEvents.BT_ADV_EVENT, eventType);
        intent.putExtra(BTBroadcastEvents.BT_ADV_EVENT_DATA, eventData);
        intent.putExtra(BTBroadcastEvents.BT_ADV_EVENT_DEV_ADDR, devAddr);
        sendBroadcast(intent);
    }

    private interface BTSvcStrategy
    {
        public void connectToDevice(boolean sameDevice); //should be synchronized
        public void connectToDevice(String deviceAddr); //should be synchronized
        public void receiveConnection();
        public boolean isLinkUpOrListening();
        public void closeConnection();		//should be synchronized
        public void startScanMode();
        public void stopScanMode();
        public void enableLiveSwimData();
        public void disableLiveSwimData();
        public void sendMsg(byte bytes[]);	//should be synchronized
    }

    /*
     * ****************************************** BT CLASSIC SERVICE *********************************************
     */
    private static Object obj = new Object();

    private class BTClassicSvc implements BTSvcStrategy
    {
        private final UUID SPP_UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");  /* Well known SPP UUID */
        private ConnectThread mConnectThread;
        private ConnectedThread mConnectedThread;
        private AcceptThread mAcceptThread;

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

        private void doConnect()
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

        private synchronized void connected(BluetoothSocket mmSocket, BluetoothDevice mmDevice)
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

        private class ConnectThread extends Thread
        {
            private BluetoothSocket mmSocket;
            private final BluetoothDevice mmDevice;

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

                synchronized (BTClassicSvc.this)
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

        private class ConnectedThread extends Thread
        {
            private BluetoothSocket mmSocket;
            private InputStream mmInStream;
            private OutputStream mmOutStream;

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

        /**
         * This thread runs while listening for incoming connections. It behaves
         * like a server-side client. It runs until a connection is accepted
         * (or until cancelled).
         */
        private class AcceptThread extends Thread {
            // The local server socket; null if listening could not be started (e.g. Bluetooth off)
            private final BluetoothServerSocket mmServerSocket;
            private volatile boolean mmCancelled = false;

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

        private final BroadcastReceiver BTActionReceiver = new BroadcastReceiver()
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

    private static String reverseMacAddr(String forwardAddr)
    {
        String reverseAddr = new String();
        String []addrParts = forwardAddr.split(":");

        if (addrParts.length > 1) {
            for (int i = 0; i < addrParts.length / 2; i++) {
                String temp = addrParts[i];
                addrParts[i] = addrParts[addrParts.length - i - 1];
                addrParts[addrParts.length - i - 1] = temp;
            }

            reverseAddr = addrParts[0] + ":" + addrParts[1] + ":" + addrParts[2] + ":" + addrParts[3] +
                    ":" + addrParts[4] + ":" + addrParts[5];

            return reverseAddr;
        } else {
            return forwardAddr;
        }
    }

    public class BTNopSvc implements BTSvcStrategy
    {
        @Override
        public void connectToDevice(boolean sameDevice) {}
        @Override
        public void closeConnection() {}
        @Override
        public void receiveConnection() {}
        @Override
        public boolean isLinkUpOrListening() { return false; }
        @Override
        public void startScanMode() {}
        @Override
        public void stopScanMode() {}
        @Override
        public void sendMsg(byte[] bytes) {}
        @Override
        public void enableLiveSwimData() {}
        @Override
        public void disableLiveSwimData() {}
        @Override
        public void connectToDevice(String deviceAddr) {}
    }

    protected class BtDeviceInfo
    {
        public String mDevAddr;
        public int mScanMissCount;
    }
}
