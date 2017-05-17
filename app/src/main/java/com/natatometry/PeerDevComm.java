package com.natatometry;

import android.app.Activity;
import android.util.Log;

import java.io.BufferedReader;
import java.io.BufferedWriter;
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

    private String mGroupOwnerAddr;
    private boolean mGroupOwner;
    private Activity mActivity;
    private DirectComm mPeerComm;
    private PeerListener mPeerListener;
    private String mPeerIpAddress;
    private final int PORT = 6770;

    public PeerDevComm(Activity activity, boolean groupOwner, String goAddr) {
        mActivity = activity;
        mGroupOwner = groupOwner;
        mGroupOwnerAddr = goAddr;
    }

    public void setListener(PeerListener listener) {
        mPeerListener = listener;
    }

    public String getGroupOwnerAddr() {
        return mGroupOwnerAddr;
    }

    public void doConnectPeer() {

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
    }

    public void sendMsg(String msg) {
        try {
            mPeerComm.sendMsg(msg);
        } catch (Exception ex) {
            ex.printStackTrace();
        }
    }

    public String getPeerIpAddress() {
        return mPeerIpAddress;
    }

    public interface PeerListener {
        public void receivePeerMsg(String msg);
        public void notifyPeerConnected();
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

        public void sendMsg(final String msg) {
            try {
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
                            mPeerListener.notifyPeerConnected();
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
                                    Log.i("PeerDevComm", "Received Msg: " + msg);
//                                    mActivity.runOnUiThread(new Runnable() {
//                                        public void run() {
//                                            Toast.makeText(mActivity, "Received msg: " + msg, Toast.LENGTH_LONG).show();
//                                        }
//                                    });

                                    mPeerListener.receivePeerMsg(msg);
                                }
                            }
                        }
                    } catch (Exception exception) {
                        exception.printStackTrace();
                    } finally {
                        //Closing the socket
                        try {
                            socket.close();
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
                        ServerSocket serverSocket = new ServerSocket(PORT);
//                        mActivity.runOnUiThread(new Runnable() {
//                            public void run() {
//                                Toast.makeText(mActivity, "Setting up server socket", Toast.LENGTH_LONG).show();
//                            }
//                        });

                        // setup the socket and the read & write mechanisms
                        socket = serverSocket.accept();
                        mPeerIpAddress = getDottedDecimalIP(socket.getInetAddress().getAddress());

                        mCancel = false;
//                        mActivity.runOnUiThread(new Runnable() {
//                            public void run() {
//                                Toast.makeText(mActivity, "Connected to Client!", Toast.LENGTH_LONG).show();
//                            }
//                        });
                        mPeerListener.notifyPeerConnected();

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
                            Log.i("PeerDevComm", "Received Msg: " + msg);
//                            mActivity.runOnUiThread(new Runnable() {
//                                public void run() {
//                                    Toast.makeText(mActivity, "Received msg: " + msg, Toast.LENGTH_LONG).show();
//                                }
//                            });

                            mPeerListener.receivePeerMsg(msg);
                        }
                    } catch (Exception e) {
                        e.printStackTrace();
                    } finally {
                        try {
                            socket.close();
                        } catch (Exception e) {
                        }
                    }
                }
            });
            thread.start();
        }
    }
}
