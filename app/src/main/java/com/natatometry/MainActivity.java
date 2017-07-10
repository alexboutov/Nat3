package com.natatometry;

import android.Manifest;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Environment;
import android.support.v4.app.ActivityCompat;
import android.support.v4.content.ContextCompat;
import android.support.v7.app.AlertDialog;
import android.support.v7.app.AppCompatActivity;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.kaopiz.kprogresshud.KProgressHUD;
import com.natatometry.sensorcapture.SensorCaptureActivity;
import com.natatometry.videocapture.VideoRecorderActivity;
import com.natatometry.videoplayback.VideoPlaybackActivity;
import com.pubnub.api.models.consumer.pubsub.PNMessageResult;

import org.apache.log4j.Level;
import org.apache.log4j.Logger;
import org.opencv.android.OpenCVLoader;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;

import de.mindpipe.android.logging.log4j.LogConfigurator;

import static android.os.Environment.getExternalStorageDirectory;

public class MainActivity extends AppCompatActivity
        implements PeerDevComm.PeerConnStateListener, PeerDevComm.PeerMsgListener {

    private final Logger mLog = Logger.getLogger(MainActivity.class);

    private TextView mPeerConnStatusText;
    private String[] mSensorFileChunks;
    private KProgressHUD mHud;
    private int mFileXferNumLinesRcvd;
    private static boolean mVideoDevice;
    private final int MY_PERMISSIONS_REQUEST_WRITE_EXTERNAL_STORAGE = 0;
    private final int FILE_XFER_LINES_PER_CHUNK = 50;
    private static boolean mHasItRun = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.main_activity);

        configureLogger();

        mPeerConnStatusText = (TextView)findViewById(R.id.peer_conn_status);

        File dir = new File(Environment.getExternalStorageDirectory().getAbsolutePath() + "/Android/data/com.natatometry/");
        if (!dir.exists()) {
            if (ContextCompat.checkSelfPermission(this, // request permission when it is not granted.
                    Manifest.permission.WRITE_EXTERNAL_STORAGE)
                    != PackageManager.PERMISSION_GRANTED) {
                Log.d("myAppName", "permission:WRITE_EXTERNAL_STORAGE: NOT granted!");
                // Should we show an explanation?
                if (ActivityCompat.shouldShowRequestPermissionRationale(this,
                        Manifest.permission.WRITE_EXTERNAL_STORAGE)) {

                    // Show an expanation to the user *asynchronously* -- don't block
                    // this thread waiting for the user's response! After the user
                    // sees the explanation, try again to request the permission.

                } else {

                    // No explanation needed, we can request the permission.

                    ActivityCompat.requestPermissions(this,
                            new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE},
                            MY_PERMISSIONS_REQUEST_WRITE_EXTERNAL_STORAGE);

                    // MY_PERMISSIONS_REQUEST_READ_CONTACTS is an
                    // app-defined int constant. The callback method gets the
                    // result of the request.
                }
            }
        }

        Button recordButton = (Button) findViewById(R.id.record_video_btn);
        recordButton.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {

                PeerDevComm pdc = PeerDevComm.instance();
//                if (pdc.getCommStatus() == PeerDevComm.PdcCommStatus.PEER_AVAIL) {
                if (pdc.getCommStatus() == PeerDevComm.PdcCommStatus.COMM_CONNECTED) {
                    pdc.sendMsg("RECORD_SENSORS");

                    Intent myIntent = new Intent(MainActivity.this, VideoRecorderActivity.class);
                    MainActivity.this.startActivity(myIntent);
                } else {
                    Toast.makeText(MainActivity.this, "Not connected to Sensor Device.", Toast.LENGTH_SHORT).show();
                }

                Intent myIntent = new Intent(MainActivity.this, VideoRecorderActivity.class);
                MainActivity.this.startActivity(myIntent);
            }
        });

        Button playbackButton = (Button) findViewById(R.id.playback_btn);
        playbackButton.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                PeerDevComm pdc = PeerDevComm.instance();

                if (pdc.getCommStatus() == PeerDevComm.PdcCommStatus.COMM_CONNECTED) {
                    mHud = KProgressHUD.create(MainActivity.this)
                            .setStyle(KProgressHUD.Style.SPIN_INDETERMINATE)
                            .setLabel("Reading Sensor Data File...")
                            .setCancellable(true)
                            .setAnimationSpeed(2)
                            .setDimAmount(0.5f)
                            .show();

                    pdc.setMsgListener(MainActivity.this);
                    pdc.sendMsg("SEND_SENSOR_FILE");
                } else {
                    Toast.makeText(MainActivity.this, "Not connected to Sensor Device.", Toast.LENGTH_SHORT).show();
                }
            }
        });

        CharSequence deviceType[] = new CharSequence[] {"Video Device", "Sensor Device"};

        if (!mHasItRun) {
            AlertDialog.Builder builder = new AlertDialog.Builder(this);
            builder.setTitle("Select Device Type");
            builder.setItems(deviceType, new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface dialog, int which) {
                    if (which == 0) {
                        mVideoDevice = true;
                        LinearLayout buttonLayout = (LinearLayout) findViewById(R.id.buttons);
                        buttonLayout.setVisibility(View.VISIBLE);
                    } else {
                        mVideoDevice = false;
                        ImageView swimmerImg = (ImageView) findViewById(R.id.swimmerImg);
                        swimmerImg.setVisibility(View.VISIBLE);
                    }

                    PeerDevComm pdc = PeerDevComm.instance();
                    pdc.init(MainActivity.this, mVideoDevice);
                }
            });
            builder.show();
            mHasItRun = true;
        } else {
            if (mVideoDevice) {
                LinearLayout buttonLayout = (LinearLayout) findViewById(R.id.buttons);
                buttonLayout.setVisibility(View.VISIBLE);
            } else {
                ImageView swimmerImg = (ImageView) findViewById(R.id.swimmerImg);
                swimmerImg.setVisibility(View.VISIBLE);
            }
        }

        /* configure OpenCV, used for flash detection */
        if (!OpenCVLoader.initDebug()) {
            Log.e(this.getClass().getSimpleName(), "  OpenCVLoader.initDebug(), not working.");
        } else {
            Log.d(this.getClass().getSimpleName(), "  OpenCVLoader.initDebug(), working.");
        }
    }

    /**
     * register the BroadcastReceiver with the intent values to be matched
     */
    @Override
    public void onResume() {
        super.onResume();
        setCommState();
        PeerDevComm pdc = PeerDevComm.instance();
        pdc.setMsgListener(MainActivity.this);
    }

    @Override
    public void onPause() {
        super.onPause();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String permissions[], int[] grantResults) {
        switch (requestCode) {
            case MY_PERMISSIONS_REQUEST_WRITE_EXTERNAL_STORAGE: {
                // If request is cancelled, the result arrays are empty.
                if (grantResults.length > 0
                        && grantResults[0] == PackageManager.PERMISSION_GRANTED) {

                    // permission was granted, yay! Do the
                    // contacts-related task you need to do.
                    File dir = new File(Environment.getExternalStorageDirectory().getAbsolutePath() + "/Android/data/com.natatometry/");
                    dir.mkdir();

                } else {

                    // permission denied, boo! Disable the
                    // functionality that depends on this permission.
                }
                return;
            }

            // other 'case' lines to check for other
            // permissions this app might request
        }
    }

    private void setCommState()
    {
        new Thread() {
            public void run() {
                MainActivity.this.runOnUiThread(new Runnable() {
                    public void run() {
                        PeerDevComm pdc = PeerDevComm.instance();
                        PeerDevComm.PdcCommStatus commStatus = pdc.getCommStatus();

                        if (commStatus == PeerDevComm.PdcCommStatus.COMM_CONNECTED) {
                            mPeerConnStatusText.setText("Natatometry App Connected");
                            mPeerConnStatusText.setBackgroundColor(Color.GREEN);
//                            mPeerConnStatusText.setText("Peer Not Available");
//                            mPeerConnStatusText.setBackgroundColor(Color.YELLOW);
                        } else if (commStatus == PeerDevComm.PdcCommStatus.PEER_AVAIL) {
                            mPeerConnStatusText.setText("Natatometry App Connected");
                            mPeerConnStatusText.setBackgroundColor(Color.GREEN);
                        } else {
                            mPeerConnStatusText.setText("No Connection");
                            mPeerConnStatusText.setBackgroundColor(Color.RED);
                        }
                    }
                });
                try {
                    Thread.sleep(500);
                } catch (InterruptedException e) {
                    e.printStackTrace();
                }
            }
        }.start();
    }

    @Override
    public void receivePeerMsg(PNMessageResult message) {
        if (message != null) {
            if (message.getMessage().getAsString().equals("SEND_SENSOR_FILE")) {
                transferSensorFile();
            } else if (message.getMessage().getAsString().equals("RECORD_SENSORS")) {
                Intent myIntent = new Intent(MainActivity.this, SensorCaptureActivity.class);
                MainActivity.this.startActivity(myIntent);
            } else if (message.getMessage().getAsString().equals("SENSOR_DATA_FILE_XFER_DONE")) {
                if (mHud != null)
                    mHud.dismiss();
                try {
                    StringBuilder sb = new StringBuilder();
                    for (int i=0; i<mSensorFileChunks.length; i++) {
                        if (mSensorFileChunks[i] != null)
                            sb.append(mSensorFileChunks[i]);
                    }
                    FileOutputStream os = new FileOutputStream(new File(Environment.getExternalStorageDirectory().getAbsolutePath()
                            + "/Android/data/com.natatometry/"
                            + SensorCaptureActivity.SENSOR_DATA_FILENAME));
                    os.write(sb.toString().getBytes());
                } catch (IOException e) {
                    mLog.error("Exception writing sensor data file", e);
                    e.printStackTrace();
                }
                Intent myIntent = new Intent(MainActivity.this, VideoPlaybackActivity.class);
                MainActivity.this.startActivity(myIntent);
            } else {
                final String[] parts = message.getMessage().getAsString().split(":");

                if (parts[0].equals("SENSOR_DATA_FILE_XFER_START")) {
                    int size = Integer.parseInt(parts[1]);
                    mSensorFileChunks = new String[size];
//                    mSensorFileChunks = new ArrayList<String>(size);
//                    while(mSensorFileChunks.size() < size) mSensorFileChunks.add("");

                    if (mHud != null)
                        mHud.dismiss();
                    MainActivity.this.runOnUiThread(new Runnable() {
                        public void run() {
                            mHud = KProgressHUD.create(MainActivity.this)
                                    .setStyle(KProgressHUD.Style.ANNULAR_DETERMINATE)
                                    .setLabel("Reading Sensor Data File...")
                                    .setCancellable(true)
                                    .setMaxProgress(Integer.parseInt(parts[1]))
                                    .setDimAmount(0.5f)
                                    .show();
                        }
                    });

                    mFileXferNumLinesRcvd = 0;
                } else if (parts[0].equals("SENSOR_DATA")) {
                    mFileXferNumLinesRcvd++;
                    MainActivity.this.runOnUiThread(new Runnable() {
                        public void run() {
                            if (mHud != null)
                                mHud.setProgress(mFileXferNumLinesRcvd);
                        }
                    });

                    int chunkNum = Integer.parseInt(parts[1]);
                    if (chunkNum < mSensorFileChunks.length)
                        mSensorFileChunks[chunkNum] = parts[2];
                }
            }
        }
    }

    private void transferSensorFile() {
        MainActivity.this.runOnUiThread(new Runnable() {
            public void run() {
                mHud = KProgressHUD.create(MainActivity.this)
                        .setStyle(KProgressHUD.Style.SPIN_INDETERMINATE)
                        .setLabel("Sending Sensor Data File...")
                        .setCancellable(true)
                        .setAnimationSpeed(2)
                        .setDimAmount(0.5f)
                        .show();
            }
        });

        try {
            // Open the file
            FileInputStream fstream =
                    new FileInputStream(Environment.getExternalStorageDirectory().getAbsolutePath()
                            + "/Android/data/com.natatometry/"
                            + SensorCaptureActivity.SENSOR_DATA_FILENAME);
            BufferedReader br = new BufferedReader(new InputStreamReader(fstream));

            String strLine;
            PeerDevComm pdc = PeerDevComm.instance();
            int lineCount = 0;

            //Count the number of lines in the file
            while ((strLine = br.readLine()) != null) {
                lineCount++;
            }

            lineCount = lineCount/FILE_XFER_LINES_PER_CHUNK + 1;
            pdc.sendMsg("SENSOR_DATA_FILE_XFER_START:" + lineCount);
            fstream.getChannel().position(0);

            //Read File Line By Line and send it
            boolean eofReached = false;
            int curSendLine = 0;

            while (!eofReached) {
                StringBuilder sb = new StringBuilder();
                int linesInChunk = 0;

                do {
                    strLine = br.readLine();
                    if (strLine != null) {
                        sb.append(strLine);
                        sb.append("\n");
                        linesInChunk++;
                    } else {
                        eofReached = true;
                    }
                } while (!eofReached && (linesInChunk != FILE_XFER_LINES_PER_CHUNK));
                if (sb.length() != 0)
                    pdc.sendMsg("SENSOR_DATA:" + curSendLine + ":" + sb.toString());
                curSendLine++;
            }

            br.close();
            pdc.sendMsg("SENSOR_DATA_FILE_XFER_DONE");
            mHud.dismiss();
        } catch (Exception ex) {
            ex.printStackTrace();
        }
    }

    private void configureLogger() {
        final LogConfigurator logConfigurator = new LogConfigurator();

        /* open the new log file and set the logging levels */
        logConfigurator.setFileName(getExternalStorageDirectory().getAbsolutePath() + "/Android/data/com.natatometry/logFile.txt");

        logConfigurator.setRootLevel(Level.INFO);  //change to ALL for debugging

        // Set log level of a specific logger
        logConfigurator.setLevel("org.apache",Level.INFO);
        logConfigurator.configure();
        logConfigurator.setUseFileAppender(true);
        logConfigurator.setFilePattern("%d %-5p [%c{2}] %m\r\n");
        logConfigurator.setMaxFileSize(1024 * 1024);
        logConfigurator.setMaxBackupSize(2);
        logConfigurator.setImmediateFlush(true);
        logConfigurator.configure();
    }

    @Override
    public void notifyCommStateChange(PeerDevComm.PdcCommStatus newStatus) {
        setCommState();
    }
}
