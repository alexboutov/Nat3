package com.natatometry.utils;
// Copyright 2011 Google Inc. All Rights Reserved.

import android.app.IntentService;
import android.content.Context;
import android.content.Intent;
import android.widget.Toast;

import org.apache.log4j.Logger;

import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;

/**
 * A service that process each file transfer request i.e Intent by opening a
 * socket connection with the WiFi Peer and writing the file
 */
public class FileTransferService extends IntentService {

    private final static Logger mLog = Logger.getLogger(FileTransferService.class);

    private static final int SOCKET_TIMEOUT = 5000;
    public static final String ACTION_SEND_FILE = "com.example.android.wifidirect.SEND_FILE";
    public static final String EXTRAS_FILE_PATH = "file_url";
    public static final String EXTRAS_PEER_IP_ADDRESS = "go_host";
    public static final String EXTRAS_PORT = "go_port";

    public FileTransferService(String name) {
        super(name);
    }

    public FileTransferService() {
        super("FileTransferService");
    }

    /*
     * (non-Javadoc)
     * @see android.app.IntentService#onHandleIntent(android.content.Intent)
     */
    @Override
    protected void onHandleIntent(Intent intent) {

        Context context = getApplicationContext();
        Toast.makeText(context, "Starting File Transfer", Toast.LENGTH_SHORT).show();

        if (intent.getAction().equals(ACTION_SEND_FILE)) {
            String filePath = intent.getExtras().getString(EXTRAS_FILE_PATH);
            String host = intent.getExtras().getString(EXTRAS_PEER_IP_ADDRESS);
            Socket socket = new Socket();
            int port = intent.getExtras().getInt(EXTRAS_PORT);

            try {
                mLog.debug("Opening client socket - ");
                int retry = 10;

                socket.bind(null);

                // If the client is not listening when the server create the connection, the connection is not established => Try again
                do {
                    socket.connect((new InetSocketAddress(host, port)), SOCKET_TIMEOUT);
                    retry--;
                }
                while (!socket.isConnected() && retry > 0);

                if (socket.isConnected()) {
                    mLog.debug("Client socket - " + socket.isConnected());
                    OutputStream stream = socket.getOutputStream();
//                    ContentResolver cr = context.getContentResolver();
                    InputStream is = null;
                    try {
                        is = new FileInputStream(filePath);
                        copyFile(is, stream);  //send the file to the peer
                        mLog.debug("Client: Data written");
                        Toast.makeText(context, "File Transfer Complete", Toast.LENGTH_LONG).show();
                    } catch (FileNotFoundException e) {
                        mLog.error(e.toString(), e);
                    }
                }
            } catch (IOException e) {
                mLog.error(e.getMessage(), e);
            } finally {
                if (socket != null) {
                    if (socket.isConnected()) {
                        try {
                            socket.close();
                        } catch (IOException e) {
                            // Give up
                            e.printStackTrace();
                        }
                    }
                }
            }

        }
    }

    public static boolean copyFile(InputStream inputStream, OutputStream out) {
        byte buf[] = new byte[1024];
        int len;
        try {
            while ((len = inputStream.read(buf)) != -1) {
                out.write(buf, 0, len);

            }
            out.close();
            inputStream.close();
        } catch (IOException e) {
            mLog.error(e.toString(), e);
            return false;
        }
        return true;
    }
}
