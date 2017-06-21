package com.natatometry;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;

import org.apache.log4j.Logger;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;

/**
 * Created by Keller Office on 3/21/2017.
 */

public class PeerDevComm {

    private final Logger mLog = Logger.getLogger(PeerDevComm.class);

    private static PeerDevComm mInstance;
    private static ServerSocket serverSocket;
    private boolean mInitialized;
    private String mGroupOwnerAddr;
    private boolean mGroupOwner;
    private Activity mActivity;
    private DirectComm mPeerComm;
    private PeerConnStateListener mPeerConnStateListener;
    private PeerMsgListener mPeerMsgListener;
    private String mPeerIpAddress;
    private final int PORT = 6770;
    private boolean mIsConnected;
    private final String SEND_MSG_INTENT = "com.natatometry.sendMsg";

    private PeerDevComm() {
        mInstance = null;
        mInitialized = false;
    }

    public static PeerDevComm instance()
    {
        if (mInstance == null)
            mInstance = new PeerDevComm();

        return mInstance;
    }

    public void init(Activity activity, boolean groupOwner, String goAddr, PeerConnStateListener listener) {
        mLog.info("Initializing Peer Comm: " + goAddr);
        mActivity = activity;
        mGroupOwner = groupOwner;
        mGroupOwnerAddr = goAddr;
        mPeerConnStateListener = listener;
        mIsConnected = false;
        mInitialized = true;
    }

    public void setMsgListener(PeerMsgListener listener) {
        mPeerMsgListener = listener;
    }

    public String getGroupOwnerAddr() {
        return mGroupOwnerAddr;
    }

    public void doConnectPeer() {

        if (mInitialized) {
            mLog.info("Connecting to Wifi Direct peer...");
            if (mGroupOwner) {
                /* this device is the group owner
                 * 1. setup a server socket
                 * 2. wait for client to connect
                 */
                mPeerComm = new Server();
            } else {
                /* the other device is the group owner
                 * 1. setup a client socket
                 * 2. connect to server socket at the group owner device address
                 */
                mPeerIpAddress = mGroupOwnerAddr;
                mPeerComm = new Client();
            }
        } else {
            mLog.error("Tried to connect to peer when not initialized");
        }
    }

    public void sendMsg(String msg) {
        if (mIsConnected) {
            mLog.debug("Sending Message: " + msg);
            Intent intent = new Intent(SEND_MSG_INTENT);
            intent.putExtra("msg", msg);
            BaseApp.getContext().sendBroadcast(intent);
        }
    }

    public String getPeerIpAddress() {
        return mPeerIpAddress;
    }

    public void closeConnection() {
        mIsConnected = false;
        try {
            mPeerComm.mCancel = true;

//            if (mPeerComm.bw != null)
//                mPeerComm.bw.close();

            if ((mPeerComm != null) && (mPeerComm.socket != null))
                mPeerComm.socket.close();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public boolean isConnected() {
        return mIsConnected;
    }

    public interface PeerConnStateListener {
        public void notifyPeerConnected();
        public void notifyPeerDisconnected();
    }

    public interface PeerMsgListener {
        public void receivePeerMsg(String msg);
    }

    private String getDottedDecimalIP(byte[] ipAddr) {
        //convert to dotted decimal notation:
        String ipAddrStr = "";
        for (int i = 0; i < ipAddr.length; i++) {
            if (i > 0) {
                ipAddrStr += ".";
            }
            ipAddrStr += ipAddr[i] & 0xFF;
        }
        return ipAddrStr;
    }

    private class DirectComm {
        protected Socket socket;
        protected BufferedWriter bw;
        protected boolean mCancel;

        protected DirectComm() {

            IntentFilter filter = new IntentFilter(SEND_MSG_INTENT);
            BroadcastReceiver receiver = new BroadcastReceiver() {
                @Override
                public void onReceive(Context context, Intent intent) {
                    String msg =  intent.getExtras().getString("msg");
                    sendMsg(msg);
                }
            };

            HandlerThread handlerThread = new HandlerThread("ht");
            handlerThread.start();
            Looper looper = handlerThread.getLooper();
            Handler handler = new Handler(looper);
            BaseApp.getContext().registerReceiver(receiver, filter, null, handler); // Will not run on main thread
        }

        private void sendMsg(final String msg) {
            try {
                mLog.debug("Sending message to peer: " + msg);
                //Sending msg to the client
                bw.write(msg);
//                mActivity.runOnUiThread(new Runnable() {
//                    public void run() {
//                        Toast.makeText(mActivity, "Message sent to the client: " + msg, Toast.LENGTH_LONG).show();
//                    }
//                });
                System.out.println("Message sent to the client is " + msg);
                bw.flush();
            } catch (Exception e) {
                e.printStackTrace();
                if (mIsConnected) {
                    mIsConnected = false;
                    closeConnection();
                    mPeerConnStateListener.notifyPeerDisconnected();
                }
            }
        }
    }

    private class Client extends DirectComm
    {
        public Client() {

            Thread thread = new Thread(new Runnable() {

                @Override
                public void run() {
                    try {
//                        mActivity.runOnUiThread(new Runnable() {
//                            public void run() {
//                                Toast.makeText(mActivity, "Setting up client socket", Toast.LENGTH_LONG).show();
//                            }
//                        });
                        mCancel = false;

                        socket = new Socket();
                        socket.bind(null);
                        InetSocketAddress peerAddr = new InetSocketAddress(mGroupOwnerAddr, PORT);

                        // If the client is not listening when the server create the connection, the connection is not established => Try again
                        do {
                            try {
                                socket.connect(peerAddr, 500);
                                if (!socket.isConnected())
                                    Thread.sleep(3000);
                            } catch (Exception ex) {
                                ex.printStackTrace();
                                socket = new Socket();
                                socket.bind(null);
                                Thread.sleep(3000);
                            }
                        }
                        while (!socket.isConnected());

                        if (socket.isConnected()) {
                            mIsConnected = true;
                            mPeerConnStateListener.notifyPeerConnected();
//                            mActivity.runOnUiThread(new Runnable() {
//                                public void run() {
//                                    Toast.makeText(mActivity, "Connected to Server!", Toast.LENGTH_LONG).show();
//                                }
//                            });
                            OutputStream os = socket.getOutputStream();
                            OutputStreamWriter osw = new OutputStreamWriter(os);
                            bw = new BufferedWriter(osw);

                            //Get the return message from the server
                            InputStream is = socket.getInputStream();
                            InputStreamReader isr = new InputStreamReader(is);
                            BufferedReader br = new BufferedReader(isr);

                            while (!mCancel) {
                                //Read the message from the client
                                final String msg = br.readLine();
                                if (msg != null) {
                                    if (msg != null)
                                        mLog.debug("Received Msg: " + msg);
//                                    mActivity.runOnUiThread(new Runnable() {
//                                        public void run() {
//                                            Toast.makeText(mActivity, "Received msg: " + msg, Toast.LENGTH_LONG).show();
//                                        }
//                                    });

                                    if (mPeerMsgListener != null)
                                        mPeerMsgListener.receivePeerMsg(msg);
                                }
                            }
                        }
                    } catch (Exception exception) {
                        exception.printStackTrace();
                    } finally {
                        //Closing the socket
                        try {
                            socket.close();
                            if (mIsConnected) {
                                mIsConnected = false;
                                mPeerConnStateListener.notifyPeerDisconnected();
                            }
                        } catch (Exception e) {
                            e.printStackTrace();
                        }
                    }
                }
            });
            thread.start();
        }
    }

    private class Server extends DirectComm
    {
        public Server() {

            Thread thread = new Thread(new Runnable() {

                @Override
                public void run() {
                    try {
//                        mActivity.runOnUiThread(new Runnable() {
//                            public void run() {
//                                Toast.makeText(mActivity, "Setting up server socket", Toast.LENGTH_LONG).show();
//                            }
//                        });

                        // setup the socket and the read & write mechanisms
                        if (serverSocket == null) {
                            serverSocket = new ServerSocket();
                            serverSocket.setReuseAddress(true);
                            serverSocket.bind(new InetSocketAddress(PORT));
                        }

                        socket = serverSocket.accept();
                        mPeerIpAddress = getDottedDecimalIP(socket.getInetAddress().getAddress());

                        mCancel = false;
//                        mActivity.runOnUiThread(new Runnable() {
//                            public void run() {
//                                Toast.makeText(mActivity, "Connected to Client!", Toast.LENGTH_LONG).show();
//                            }
//                        });
                        mIsConnected = true;
                        mPeerConnStateListener.notifyPeerConnected();

                        InputStream is = socket.getInputStream();
                        InputStreamReader isr = new InputStreamReader(is);
                        BufferedReader br = new BufferedReader(isr);

                        OutputStream os = socket.getOutputStream();
                        OutputStreamWriter osw = new OutputStreamWriter(os);
                        bw = new BufferedWriter(osw);

                        //Server is running always. This is done using this while(true) loop
                        while (!mCancel) {
                            //Read the message from the client
                            final String msg = br.readLine();
                            if (msg != null)
                                mLog.debug("Received Msg: " + msg);
//                            mActivity.runOnUiThread(new Runnable() {
//                                public void run() {
//                                    Toast.makeText(mActivity, "Received msg: " + msg, Toast.LENGTH_LONG).show();
//                                }
//                            });

                            if (mPeerMsgListener != null)
                                mPeerMsgListener.receivePeerMsg(msg);
                        }
                    } catch (Exception e) {
                        e.printStackTrace();
                        mLog.error("Server socket exception", e);
                    } finally {
                        try {
                            socket.close();
                            if (mIsConnected) {
                                mIsConnected = false;
                                mPeerConnStateListener.notifyPeerDisconnected();
                            }
                        } catch (Exception e) {
                        }
                    }
                }
            });
            thread.start();
        }
    }
}
