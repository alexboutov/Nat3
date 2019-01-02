package com.natatometry;

import android.app.AlertDialog;
import android.app.Dialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Color;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Bundle;
import android.support.annotation.NonNull;
import android.support.design.widget.BottomNavigationView;
import android.support.v4.app.DialogFragment;
import android.support.v4.app.FragmentManager;
import android.support.v7.app.AppCompatActivity;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import com.kaopiz.kprogresshud.KProgressHUD;
import com.natatometry.sensorcapture.SensorCaptureActivity;
import com.natatometry.utils.DirectoryDelete;
import com.natatometry.videocapture.VideoRecorderActivity;
import com.natatometry.videoplayback.NatatometryVideoPlaybackActivity;
import com.pubnub.api.models.consumer.pubsub.PNMessageResult;
import com.sporttech.videosensorplayback.VideoPlaybackActivity;

import org.apache.log4j.Logger;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;

public class MainActivity extends AppCompatActivity
        implements PeerDevComm.PeerConnStateListener, PeerDevComm.PeerMsgListener {

    private final Logger mLog = Logger.getLogger(MainActivity.class);

    private static final int[] DURATION_LENGTH = {20000, 60000, 120000, 0};

    private static MainActivity mActivity;
    private LinearLayout mPeerConnStatusBar;
    private TextView mPeerConnStatusText;
    private boolean mPeerConnected;
    private String[] mSensorFileChunks;
    private KProgressHUD mHud;
    private int mFileXferNumLinesRcvd;
    private ArrayList<String> mFileNames;
    private String mFileNameRoot;
    private String mActiveSensorFileRetrieve;
    private ArrayAdapter<String> mFileListAdapter;
    private final int FILE_XFER_LINES_PER_CHUNK = 50;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.main_activity);

        boolean isVideoDevice;
        mPeerConnStatusText = (TextView)findViewById(R.id.peer_conn_status);
        mPeerConnStatusBar = findViewById(R.id.peer_conn_status_bar);
        mFileNames = new ArrayList<>();
        mPeerConnected = true;
        mActivity = MainActivity.this;

        if (BuildConfig.FLAVOR.equals("video")) {
            BottomNavigationView navigation = (BottomNavigationView) findViewById(R.id.navigation);
            navigation.setOnNavigationItemSelectedListener(new BottomNavigationView.OnNavigationItemSelectedListener() {
                @Override
                public boolean onNavigationItemSelected(@NonNull MenuItem item) {
                    switch (item.getItemId()) {
                        case R.id.action_record:
                            if (PeerDevComm.instance().getCommStatus() == PeerDevComm.PdcCommStatus.COMM_CONNECTED) {
                                String[] durationOptions = {"20 SEC", "1 MIN", "2 MIN", "MANUAL"};

                                AlertDialog.Builder builder = new AlertDialog.Builder(MainActivity.this);
                                builder.setTitle("Select Record Duration");
                                builder.setItems(durationOptions, new DialogInterface.OnClickListener() {
                                    @Override
                                    public void onClick(DialogInterface dialog, int which) {
                                        String fileNameRoot = new SimpleDateFormat("yyMMdd_HHmmss").format(new Date());
                                        PeerDevComm.instance().sendMsg(Constants.RECORD_SENSORS_CMD + ":" + fileNameRoot + ".csv" + ":" + DURATION_LENGTH[which]);

                                        Intent myIntent = new Intent(MainActivity.this, VideoRecorderActivity.class);
                                        myIntent.putExtra(VideoRecorderActivity.VIDEO_FILENAME_EXTRA, fileNameRoot + ".mp4");
                                        MainActivity.this.startActivity(myIntent);
                                    }
                                });
                                builder.show();

                            } else {
                                Toast.makeText(MainActivity.this, "Not connected to Sensor Device.", Toast.LENGTH_SHORT).show();
                            }
                            return true;
                        case R.id.action_delete_all:
                            AlertDialog.Builder builder;
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                                builder = new AlertDialog.Builder(MainActivity.this, android.R.style.Theme_Material_Dialog_Alert);
                            } else {
                                builder = new AlertDialog.Builder(MainActivity.this);
                            }
                            builder.setTitle("Delete All Data Files?")
                                    .setPositiveButton(android.R.string.yes, new DialogInterface.OnClickListener() {
                                        public void onClick(DialogInterface dialog, int which) {
                                            DirectoryDelete.deleteDirectoryFiles(Constants.DATA_DIR);
                                            if ((mFileListAdapter != null) && getFileNames())
                                                mFileListAdapter.notifyDataSetChanged();
                                        }
                                    })
                                    .setNegativeButton(android.R.string.no, new DialogInterface.OnClickListener() {
                                        public void onClick(DialogInterface dialog, int which) {
                                        }
                                    })
                                    .setIcon(android.R.drawable.ic_dialog_alert)
                                    .show();

                            return true;


                    }
                    return false;
                }
            });


            if (getFileNames()) {
                // Define a new Adapter
                // First parameter - Context
                // Second parameter - Layout for the row
                // Third parameter - ID of the TextView to which the data is written
                // Fourth - the Array of data
                mFileListAdapter = new ArrayAdapter<String>(MainActivity.this,
                        android.R.layout.simple_list_item_1, android.R.id.text1, mFileNames);

                // Assign adapter to ListView
                ListView listView = (ListView) findViewById(R.id.list);
                listView.setAdapter(mFileListAdapter);

                // ListView Item Click Listener
                listView.setOnItemClickListener(new AdapterView.OnItemClickListener() {

                    @Override
                    public void onItemClick(AdapterView<?> parent, View view,
                                            int position, long id) {

                        // ListView Clicked item value
                        String fileNameRoot = (String) listView.getItemAtPosition(position);

                        File f = new File(Constants.DATA_DIR + "/" + fileNameRoot + ".csv");
                        if(f.exists() && !f.isDirectory()) {
                            doPlayback(fileNameRoot);
                        } else {
                            if (PeerDevComm.instance().getCommStatus() == PeerDevComm.PdcCommStatus.COMM_CONNECTED) {
                                mHud = KProgressHUD.create(MainActivity.this)
                                        .setStyle(KProgressHUD.Style.SPIN_INDETERMINATE)
                                        .setLabel("Reading Sensor Data File...")
                                        .setCancellable(true)
                                        .setAnimationSpeed(2)
                                        .setDimAmount(0.5f)
                                        .show();

                                mActiveSensorFileRetrieve = fileNameRoot;
                                PeerDevComm.instance().setMsgListener(MainActivity.this);
                                PeerDevComm.instance().sendMsg(Constants.RETRIEVE_SENSOR_FILE_CMD + ":" + fileNameRoot + ".csv");
                            } else {
                                Toast.makeText(MainActivity.this, "Not connected to Sensor Device.", Toast.LENGTH_SHORT).show();
                            }
                        }
                    }

                });
            }

            Button checkSensorButton = findViewById(R.id.check_sensor_dev_button);
            checkSensorButton.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    PeerDevComm.instance().sendMsg(Constants.SENSOR_DEV_CHECK);
                }
            });
            isVideoDevice = true;
        } else {
            isVideoDevice = false;
        }

        PeerDevComm.instance().init(MainActivity.this, isVideoDevice);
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
        if ((mFileListAdapter != null) && getFileNames())
            mFileListAdapter.notifyDataSetChanged();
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
                            if (mPeerConnected == true) {
                                mPeerConnStatusText.setText(getString(R.string.connected));
                                mPeerConnStatusBar.setBackgroundColor(Color.GREEN);
                            } else {
                                mPeerConnStatusText.setText(getString(R.string.no_peer_connection));
                                mPeerConnStatusBar.setBackgroundColor(Color.YELLOW);
                            }
                        } else {
                            mPeerConnStatusText.setText("No Server Connection");
                            mPeerConnStatusBar.setBackgroundColor(Color.RED);
                        }
                    }
                });
                try {
                    Thread.sleep(500);
                } catch (InterruptedException e) {
                    mLog.error("Exception: ", e);
                    e.printStackTrace();
                }
            }
        }.start();
    }

    @Override
    public void receivePeerMsg(PNMessageResult message) {
        if (message == null)
            return;

        final String[] parts = message.getMessage().getAsString().split(":");
        String cmd = parts[0];

        mLog.info("Peer msg cmd: " + cmd);

        if (cmd.equals(Constants.RETRIEVE_SENSOR_FILE_CMD)) {
            sendSensorFile(parts[1]);
        } else if (cmd.equals(Constants.RECORD_SENSORS_CMD)) {
            int duration = 0;
            if (parts.length > 1) {
                duration = Integer.parseInt(parts[2]);
            }
            Intent myIntent = new Intent(MainActivity.this, SensorCaptureActivity.class);
            myIntent.putExtra(SensorCaptureActivity.RECORD_FILE_NAME_EXTRA, parts[1]);
            myIntent.putExtra(SensorCaptureActivity.DURATION_EXTRA, duration);
            MainActivity.this.startActivity(myIntent);
        } else if (cmd.equals(Constants.SENSOR_DEV_CHECK)){
            PeerDevComm.instance().sendMsg(Constants.SENSOR_DEV_CHECK_RESP);
        } else if (cmd.equals(Constants.SENSOR_DEV_CHECK_RESP)){
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    Toast myToast = Toast.makeText(MainActivity.this, "Sensor Device Available!", Toast.LENGTH_LONG);
                    myToast.setGravity(Gravity.CENTER, 0, 0);
                    myToast.show();
                }
            });
        } else if (cmd.equals(Constants.SENSOR_FILE_XFER_COMPLETE_EVENT)) {
            if (mHud != null)
                mHud.dismiss();
            try {
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < mSensorFileChunks.length; i++) {
                    if (mSensorFileChunks[i] != null)
                        sb.append(mSensorFileChunks[i]);
                }
                FileOutputStream os = new FileOutputStream(new File(Constants.DATA_DIR + "/" + mActiveSensorFileRetrieve + ".csv"));
                os.write(sb.toString().getBytes());
                os.close();
                doPlayback(mActiveSensorFileRetrieve);
            } catch (IOException e) {
                mLog.error("Exception writing sensor data file", e);
                e.printStackTrace();
            }
        } else if (cmd.equals(Constants.SENSOR_FILE_XFER_START_CMD)) {
            int size = Integer.parseInt(parts[1]);
            mSensorFileChunks = new String[size];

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
        } else if (cmd.equals(Constants.SENSOR_FILE_XFER_DATA_CHUNK)) {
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

    private void sendSensorFile(String fileName) {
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
                    new FileInputStream(Constants.DATA_DIR + "/" + fileName);
            BufferedReader br = new BufferedReader(new InputStreamReader(fstream));

            String strLine;
            int lineCount = 0;

            //Count the number of lines in the file
            while ((strLine = br.readLine()) != null) {
                lineCount++;
            }

            lineCount = lineCount/FILE_XFER_LINES_PER_CHUNK + 1;
            PeerDevComm.instance().sendMsg(Constants.SENSOR_FILE_XFER_START_CMD + ":" + lineCount);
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
                    PeerDevComm.instance().sendMsg(Constants.SENSOR_FILE_XFER_DATA_CHUNK + ":" + curSendLine + ":" + sb.toString());
                curSendLine++;
            }

            br.close();
            PeerDevComm.instance().sendMsg(Constants.SENSOR_FILE_XFER_COMPLETE_EVENT);
            mHud.dismiss();
        } catch (Exception ex) {
            ex.printStackTrace();
            mLog.error("Exception: ", ex);
        }
    }

    @Override
    public void notifyCommStateChange(PeerDevComm.PdcCommStatus newStatus) {
        setCommState();
    }

    private void doPlayback(String fileNameRoot) {
        mFileNameRoot = fileNameRoot;
        PlaybackInputDialog pbInput = new PlaybackInputDialog();
        FragmentManager fm = MainActivity.this.getSupportFragmentManager();
        pbInput.show(fm, "tag");
    }

    private boolean getFileNames() {
                    /* get the list of files in the data directory */
        File dir = new File(Constants.DATA_DIR);
        if (dir.exists()) {
            /* delete any files in the log directory */
            File[] fileList = dir.listFiles();
            mFileNames.clear();

            for (File file : fileList) {
                String fileName = file.getName();
                String parts[] = fileName.split("\\.");
                if (parts[1].equals("mp4")) {
                    mFileNames.add(parts[0]);
                }
            }

            return true;
        } else {
            mFileNames.clear();
            return false;
        }
    }

    public static class PlaybackInputDialog extends DialogFragment {
        private EditText mVelAvgPerCycleEditText;
        private RadioGroup mNorthSouthRg;
        private MainActivity mParentActivity; // outer Activity

        public PlaybackInputDialog() {

        }

        @Override
        public void onActivityCreated(Bundle savedInstanceState) {
            super.onActivityCreated(savedInstanceState);
            mParentActivity = (MainActivity) getActivity();
        }

        @Override
        public Dialog onCreateDialog(Bundle savedInstanceState) {
            AlertDialog.Builder myDialog = new AlertDialog.Builder(getActivity());
            final LayoutInflater inflater = getActivity().getLayoutInflater();
            final View dialogView = inflater.inflate(R.layout.playback_input_dialog, null);

            mVelAvgPerCycleEditText = dialogView.findViewById(R.id.pb_vel_avg_per_cycle);
            mNorthSouthRg = dialogView.findViewById(R.id.pb_north_south_rb);

            myDialog.setTitle("Swim Parameters");
            myDialog.setView(dialogView);

            // configure button actions
            myDialog.setPositiveButton("OK",
                    new DialogInterface.OnClickListener()
                    {
                        public void onClick(DialogInterface dialog, int whichButton) {
                            int checkedRadioButtonId = mNorthSouthRg.getCheckedRadioButtonId();
                            if ((checkedRadioButtonId == -1) || (checkedRadioButtonId == R.id.pb_north_rb)) {
                                ((BaseApp)mParentActivity.getApplicationContext()).setNorth(true);
                            } else {
                                ((BaseApp)mParentActivity.getApplicationContext()).setNorth(false);
                            }
                            float avgVel;
                            if (mVelAvgPerCycleEditText.getText().toString().equals(""))
                                avgVel = 0.0f;
                            else
                                avgVel = Float.parseFloat(mVelAvgPerCycleEditText.getText().toString());
                            ((BaseApp)mParentActivity.getApplicationContext()).setVelAvgPerCycle(avgVel);

                            // Playback
                            Intent myIntent = new Intent(mParentActivity, NatatometryVideoPlaybackActivity.class);
                            myIntent.putExtra(VideoPlaybackActivity.VIDEO_PLAYBACK_PATH_EXTRA, Constants.DATA_DIR + "/" + mParentActivity.mFileNameRoot + ".mp4");
                            myIntent.putExtra(VideoPlaybackActivity.DATA_PLAYBACK_PATH_EXTRA, Constants.DATA_DIR + "/" + mParentActivity.mFileNameRoot + ".csv");

                            String offsetFile = Constants.DATA_DIR + "/" + mParentActivity.mFileNameRoot + ".txt";
                            float offset = 0;
                            try (BufferedReader br = new BufferedReader(new FileReader(offsetFile))) {
                                String line;
                                while ((line = br.readLine()) != null) {
                                    offset = Float.parseFloat(line);
                                }
                            } catch (Exception ex) {
                                ex.printStackTrace();
                                mParentActivity.mLog.error("Exception: ", ex);
                            }
                            myIntent.putExtra(VideoPlaybackActivity.OFFSET_EXTRA, offset);
                            mParentActivity.startActivity(myIntent);
                        }
                    });

            myDialog.setNegativeButton("CANCEL",
                    new DialogInterface.OnClickListener()
                    {
                        public void onClick(DialogInterface dialog, int whichButton)
                        {
                        }
                    });

            // return the created Dialog
            Dialog newDialog = myDialog.create();
            newDialog.setCanceledOnTouchOutside(false);

            return newDialog;
        }
    }

    public static class wifiBroadcastReceiver extends BroadcastReceiver {

        @Override
        public void onReceive(Context context, Intent intent) {
//            WifiManager wifiManager = (WifiManager) context.getSystemService(Context.WIFI_SERVICE);
            NetworkInfo networkInfo = intent.getParcelableExtra(WifiManager.EXTRA_NETWORK_INFO);

            if ((networkInfo != null) && (networkInfo.getType() == ConnectivityManager.TYPE_WIFI) &&
                (networkInfo.getState() == NetworkInfo.State.CONNECTED)) {
                    PeerDevComm.instance().reconnect();
            }
        }
    }
}
