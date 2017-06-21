package com.natatometry.utils;

import android.content.Context;
import android.os.AsyncTask;
import android.os.Environment;
import android.widget.Toast;

import com.natatometry.MainActivity;
import com.natatometry.sensorcapture.SensorCaptureActivity;

import org.apache.log4j.Logger;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.ServerSocket;
import java.net.Socket;

/**
 * A simple server socket that accepts connection,
 * reads a file from the stream to a local file,
 * and closes the socket when finished
 */

public class FileServer extends AsyncTask<Void, Void, String> {

    private final Logger mLog = Logger.getLogger(MainActivity.class);

    private Context context;
    private FileServerListener mFileServerListener;

    /**
     * @param context
     */
    public FileServer(Context context, FileServerListener listener) {
        this.context = context;
        mFileServerListener = listener;
    }

    @Override
    protected String doInBackground(Void... params) {
        try {
            ServerSocket serverSocket = new ServerSocket(8988);
            mLog.debug("Server: Socket opened");
            Socket client = serverSocket.accept();
            mLog.debug("Server: connection done");
            final File f = new File(Environment.getExternalStorageDirectory().getAbsolutePath() + "/Android/data/com.natatometry/" + SensorCaptureActivity.SENSOR_DATA_FILENAME);

            File dirs = new File(f.getParent());
            if (!dirs.exists())
                dirs.mkdirs();
            f.createNewFile();

            mLog.debug("Server: copying files " + f.toString());
            InputStream inputstream = client.getInputStream();
            FileTransferService.copyFile(inputstream, new FileOutputStream(f));  //read a file from the input stream to a local file
            serverSocket.close();
            return f.getAbsolutePath();
        } catch (IOException e) {
            mLog.error(e.getMessage(), e);
            return null;
        }
    }

    /*
     * (non-Javadoc)
     * @see android.os.AsyncTask#onPostExecute(java.lang.Object)
     */
    @Override
    protected void onPostExecute(String result) {
        if (result != null) {
//            Toast.makeText(context, "File Transfer Complete", Toast.LENGTH_LONG).show();
            mFileServerListener.fileTransferComplete();
        }

    }

    /*
     * (non-Javadoc)
     * @see android.os.AsyncTask#onPreExecute()
     */
    @Override
    protected void onPreExecute() {
        Toast.makeText(context, "Transferring Sensor Data File...", Toast.LENGTH_SHORT).show();
    }

    public interface FileServerListener
    {
        public void fileTransferComplete();
    }
}
