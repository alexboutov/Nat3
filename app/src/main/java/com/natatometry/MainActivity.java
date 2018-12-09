package com.natatometry;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.support.v7.app.AppCompatActivity;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.kaopiz.kprogresshud.KProgressHUD;
import com.natatometry.sensorcapture.SensorCaptureActivity;
import com.natatometry.videocapture.VideoRecorderActivity;
import com.natatometry.videoplayback.NatatometryVideoPlaybackActivity;
import com.pubnub.api.models.consumer.pubsub.PNMessageResult;
import com.sporttech.videosensorplayback.VideoPlaybackActivity;

import org.apache.log4j.Logger;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;

public class MainActivity extends AppCompatActivity
        implements PeerDevComm.PeerConnStateListener, PeerDevComm.PeerMsgListener {

    private final Logger mLog = Logger.getLogger(MainActivity.class);

    private TextView mPeerConnStatusText;
    private String[] mSensorFileChunks;
    private KProgressHUD mHud;
    private int mFileXferNumLinesRcvd;
    private final int FILE_XFER_LINES_PER_CHUNK = 50;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.main_activity);

        mPeerConnStatusText = (TextView)findViewById(R.id.peer_conn_status);

        if (BuildConfig.FLAVOR.equals("video")) {
            LinearLayout buttonLayout = (LinearLayout) findViewById(R.id.buttons);
            buttonLayout.setVisibility(View.VISIBLE);
            PeerDevComm.instance().init(MainActivity.this, true);
        } else {
            ImageView swimmerImg = (ImageView) findViewById(R.id.swimmerImg);
            swimmerImg.setVisibility(View.VISIBLE);
            PeerDevComm.instance().init(MainActivity.this, false);
        }

        Button recordButton = (Button) findViewById(R.id.record_video_btn);
        recordButton.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {

                if (PeerDevComm.instance().getCommStatus() == PeerDevComm.PdcCommStatus.COMM_CONNECTED) {
                    PeerDevComm.instance().sendMsg("RECORD_SENSORS");

                    Intent myIntent = new Intent(MainActivity.this, VideoRecorderActivity.class);
                    MainActivity.this.startActivity(myIntent);
                } else {
                    Toast.makeText(MainActivity.this, "Not connected to Sensor Device.", Toast.LENGTH_SHORT).show();
                }
            }
        });

        Button playbackButton = (Button) findViewById(R.id.playback_btn);
        playbackButton.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (PeerDevComm.instance().getCommStatus() == PeerDevComm.PdcCommStatus.COMM_CONNECTED) {
                    mHud = KProgressHUD.create(MainActivity.this)
                            .setStyle(KProgressHUD.Style.SPIN_INDETERMINATE)
                            .setLabel("Reading Sensor Data File...")
                            .setCancellable(true)
                            .setAnimationSpeed(2)
                            .setDimAmount(0.5f)
                            .show();

                    PeerDevComm.instance().setMsgListener(MainActivity.this);
                    PeerDevComm.instance().sendMsg("SEND_SENSOR_FILE");
                } else {
                    Toast.makeText(MainActivity.this, "Not connected to Sensor Device.", Toast.LENGTH_SHORT).show();
                }
            }
        });

        setCommState();
        PeerDevComm.instance().setMsgListener(MainActivity.this);
    }

    /**
     * register the BroadcastReceiver with the intent values to be matched
     */
    @Override
    public void onResume() {
        super.onResume();
        setCommState();
        PeerDevComm.instance().setMsgListener(MainActivity.this);
    }

    @Override
    public void onPause() {
        super.onPause();
    }

    private void setCommState()
    {
        new Thread() {
            public void run() {
                MainActivity.this.runOnUiThread(new Runnable() {
                    public void run() {
                        PeerDevComm.PdcCommStatus commStatus = PeerDevComm.instance().getCommStatus();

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
                    FileOutputStream os = new FileOutputStream(new File(Constants.DATA_DIR + "/" + Constants.VELOCITY_SENSOR_DATA_FILENAME));
                    os.write(sb.toString().getBytes());
                    os.close();
                } catch (IOException e) {
                    mLog.error("Exception writing sensor data file", e);
                    e.printStackTrace();
                }
                Intent myIntent = new Intent(MainActivity.this, NatatometryVideoPlaybackActivity.class);
                myIntent.putExtra(VideoPlaybackActivity.VIDEO_PLAYBACK_PATH_EXTRA, Constants.DATA_DIR + "/" + Constants.RECORD_VIDEO_FILE_NAME);
                myIntent.putExtra(VideoPlaybackActivity.DATA_PLAYBACK_PATH_EXTRA, Constants.DATA_DIR + "/" + Constants.VELOCITY_SENSOR_DATA_FILENAME);
                myIntent.putExtra(VideoPlaybackActivity.OFFSET_EXTRA, 0.0f);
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
                    new FileInputStream(Constants.APP_DIR_ABSOLUTE_PATH + "/" + Constants.VELOCITY_SENSOR_DATA_FILENAME);
            BufferedReader br = new BufferedReader(new InputStreamReader(fstream));

            String strLine;
            int lineCount = 0;

            //Count the number of lines in the file
            while ((strLine = br.readLine()) != null) {
                lineCount++;
            }

            lineCount = lineCount/FILE_XFER_LINES_PER_CHUNK + 1;
            PeerDevComm.instance().sendMsg("SENSOR_DATA_FILE_XFER_START:" + lineCount);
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
                    PeerDevComm.instance().sendMsg("SENSOR_DATA:" + curSendLine + ":" + sb.toString());
                curSendLine++;
            }

            br.close();
            PeerDevComm.instance().sendMsg("SENSOR_DATA_FILE_XFER_DONE");
            mHud.dismiss();
        } catch (Exception ex) {
            ex.printStackTrace();
        }
    }

    @Override
    public void notifyCommStateChange(PeerDevComm.PdcCommStatus newStatus) {
        setCommState();
    }
}
