package com.natatometry;

import android.Manifest;
import android.annotation.TargetApi;
import android.app.AlertDialog;
import android.app.Dialog;
import android.bluetooth.BluetoothAdapter;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.ServiceConnection;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.net.NetworkInfo;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.PowerManager;
import android.provider.Settings;
import androidx.annotation.NonNull;
import com.google.android.material.bottomnavigation.BottomNavigationView;

import androidx.annotation.RequiresApi;
import androidx.coordinatorlayout.widget.CoordinatorLayout;
import androidx.fragment.app.DialogFragment;
import androidx.appcompat.app.AppCompatActivity;
import android.text.InputType;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.widget.AdapterView;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.PopupMenu;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import com.agik.swipe_button.Controller.OnSwipeCompleteListener;
import com.agik.swipe_button.View.Swipe_Button_View;
import com.baoyz.swipemenulistview.SwipeMenu;
import com.baoyz.swipemenulistview.SwipeMenuCreator;
import com.baoyz.swipemenulistview.SwipeMenuItem;
import com.baoyz.swipemenulistview.SwipeMenuListView;
import com.kaopiz.kprogresshud.KProgressHUD;
import com.natatometry.sensorcapture.NataDataCollectService;
import com.natatometry.sensorcapture.SensorCaptureSettings;
import com.natatometry.utils.DirectoryDelete;
import com.natatometry.videocapture.VideoRecorderActivity;
import com.natatometry.videoplayback.NatatometryVideoPlaybackActivity;
import com.sporttech.videosensorplayback.VideoPlaybackActivity;

import org.apache.commons.io.FilenameUtils;
import org.apache.log4j.Logger;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

public class MainActivity extends AppCompatActivity
        implements PeerDevComm.PeerConnStateListener, PeerDevComm.PeerMsgListener, PeerDevComm.PeerDevStateListener,
        NataDataCollectService.NataDataCollectListener, PopupMenu.OnMenuItemClickListener {

    private final Logger mLog = Logger.getLogger(MainActivity.class);

    private static final int[] DURATION_LENGTH = {20000, 60000, 360000, 0};

    private static MainActivity mActivity;
    private boolean mIsVideoDevice;
    private View mPeerDevStatusIcon;
    /** Video device: name and version of the sensor device in place 1 (the table of 2026-12-14). */
    private TextView mPeerDevNameView;
    private View mSensorCaptureStatusIcon;
    /** Video device: the second place for a sensor watch (two watches in one recording, 2026-12-09). */
    private View mPeerDevStatusIcon2;
    private TextView mPeerDevNameView2;
    /** Video device: the swimmer square of the second place; mSensorCaptureStatusIcon is that of the first. */
    private View mSensorCaptureStatusIcon2;
    /** Video device: the two places for a sensor watch, and the retrieval of a recording's files. */
    private final SensorLinks mLinks = SensorLinks.get();
    private final SensorFileQueue mFileQueue = new SensorFileQueue(SensorLinks.get());
    /** Video device: the sensor file shown with the video; null for <root>.csv. */
    private String mPlaybackCsv;
    /** Video device: "H: ", "W: " before an answer of a watch; empty for the single link. */
    private String mAnswerFrom = "";
    private MenuItem mStopSensorButton;
    private MenuItem mBtActionButton;
    private MenuItem mSensorSettingsButton;
    private KProgressHUD mHud;
    private KProgressHUD mBtCommHud;
    private ArrayList<String> mFileRootNames;
    private ArrayList<String> mFileDispNames;
    private String mFileNameRoot;
    private String mActiveSensorFileRetrieve;
    private int mSensorFileRetrieveLen;
    private int mSensorFileRetrieveBytes;
    private FileOutputStream mRcvSensorFileStream;
    private static boolean mLaunchPlaybackAcvitity;
    private RecordingListAdapter mFileListAdapter;
    private Swipe_Button_View mSensorStopButton;
    private String mSensorDataFileName;
    private NataDataCollectService mDataCollSvc;
    private int mDuration;
    private PowerManager.WakeLock mWakeLock;
    private boolean mDataCollectionActive;
    private WifiBroadcastReceiver mWifiBroadcastRcvr;
    private final int FILE_XFER_LINES_PER_CHUNK = 10;
    private final int REQUEST_ENABLE_BT = 1;
    private static final int PERMISSION_REQUEST_COARSE_LOCATION = 1;
    public static final String APP_PREF_BT_DEV_ADDR = Constants.APP_PREFS + "." + "bt_dev_addr";

    private boolean mAuthorized;
    private String[] mValidAndroidIds = {
            "4b15b9053e3d3667",     // AK - Sensor/Video S9 built from LAPTOP-CQ5K89T7
            "87e99dd8f981e078",     // AK - Sensor/Video S9 built from LAPTOP-CQ5K89T7
            "6c6768689823672a",     // AB - Sensor/Video S9 built from LAPTOP-CQ5K89T7
            "0eab54a290a90ad3",     // AB - Sensor/Video S9 built from LAPTOP-CQ5K89T7
            "c5532f2ac27868a0",     // AK - Sensor/Video Number 2 S9 built from LAPTOP-CQ5K89T7
            "da6d384c378021ce",     // AK - Sensor/Video S9 built from LAPTOP-CQ5K89T7
            "92764932e768666e",     // AK - Sensor/Video S9 built from LAPTOP-CQ5K89T7
            "fca4fe83f63a5339",     // AK - Sensor S9 built from LAPTOP-CQ5K89T7
            "23a6b9a583731328",     // AB - Sensor S9 built from LAPTOP-CQ5K89T7
            "f3964a046018c1bc",     // AB - Tab A Nat-Video Android 8.1.0 built from LAPTOP-CQ5K89T7
            "503730d5657805e7",     // AB - Tab A Nat-Sensor Android 8.1.0 built from LAPTOP-CQ5K89T7
            "e8592ff02a4806ea",     // S9  Cemal
            "41551105ca6c7b62",     // S9  Cemal
            "006d2423284cf6eb",     // S8
            "ad92bdef46df1c2e",     // S10
            "2a9f98389f742136",     // Matt Samsung Phone - Sensor Device
            "8f925fd88702ea1a",     // Matt Samsung Tablet - Video Device
            "9b683c820625d6b1",     // AB - Galaxy S6 Edge+  My Fourth App Android 7.0
            "cb93b71c7b680fdb",     // AB - S6 My Fourth App Android 7.0
            "61303daa0b6495c4",     // AB-  S7  Nat-Sensor and Nat-Video Android 8.0.0 (old)
            "00a342e92340b830",     // AB - Tab A Nat-Video Android 8.1.0
            "b70e460c0f7d9dd7",     // AB - S8 Nat-Video and Nat-Sensor Android 9
            "ff20e860a9e60b64",     // AB - S7  Nat-Sensor and Nat-Video Android 8.0.0
            "ec6dcb7aee2bc36",      // AB - ??
            "371b9f885b422d91",     // AB - Sensor Galaxy 7
            "2819618876e311ff",     // AB - S10 Nat-Video
            "13bc117000a113b7",     // OB - S8 Nat-Video - from LAPTOP-2UD8PS7S
            "958db1aeedd3c889",     // AB - S10 Nat-Video - from LAPTOP-2UD8PS7S
            "99a36f7a7cf04117",     // AB - S10 Nat-Sensor - from DESKTOP-IATAS7L
            "bf13bc14c7600407",     // AB - S7 Nat-Sensor - from DESKTOP-IATAS7L
            "bf13bc14c7600407",     // AB - S6+ Nat-Video - from DESKTOP-IATAS7L
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.main_activity);

        mPeerDevStatusIcon = (View)findViewById(R.id.peer_dev_status_icon);
        // Only the video layout has this view; the other variants get null here.
        int peerDevNameId = getResources().getIdentifier("peer_dev_name", "id", getPackageName());
        mPeerDevNameView = (peerDevNameId != 0) ? (TextView) findViewById(peerDevNameId) : null;
        mSensorCaptureStatusIcon = (View)findViewById(R.id.sensor_capture_status_icon) ;
        // Only the video layout has the second place; the other variants get null here.
        int peer2IconId = getResources().getIdentifier("peer2_dev_status_icon", "id", getPackageName());
        mPeerDevStatusIcon2 = (peer2IconId != 0) ? findViewById(peer2IconId) : null;
        int peer2NameId = getResources().getIdentifier("peer2_dev_name", "id", getPackageName());
        mPeerDevNameView2 = (peer2NameId != 0) ? (TextView) findViewById(peer2NameId) : null;
        int capture2Id = getResources().getIdentifier("sensor2_capture_status_icon", "id", getPackageName());
        mSensorCaptureStatusIcon2 = (capture2Id != 0) ? findViewById(capture2Id) : null;
        BottomNavigationView navigationView = (BottomNavigationView) findViewById(R.id.navigation);
        Menu nav_Menu = navigationView.getMenu();
        mStopSensorButton = nav_Menu.findItem(R.id.action_stop_sensor_capture);
        if (mStopSensorButton != null)
            mStopSensorButton.setVisible(false);
        mBtActionButton = nav_Menu.findItem(R.id.bt_action);
        if (mBtActionButton != null)
            mBtActionButton.setVisible(false);
        mSensorSettingsButton= nav_Menu.findItem(R.id.sensor_settings_action);
        if (mSensorSettingsButton != null)
            mSensorSettingsButton.setVisible(false);

        mFileRootNames = new ArrayList<>();
        mFileDispNames = new ArrayList<>();
        mActivity = MainActivity.this;
        mIsVideoDevice = BuildConfig.FLAVOR.equals("video");
        setDataCollectState(false);

        String androidId = Settings.Secure.getString(getContentResolver(), Settings.Secure.ANDROID_ID);
        mAuthorized = false;
        mAuthorized = true;

//        for (String validId : mValidAndroidIds) {
//            if (androidId.equals(validId)) {
//                mAuthorized = true;
//                break;
//            }
//        }

        if (!mAuthorized) {
            CoordinatorLayout activity = findViewById(R.id.main_activity);
            activity.setVisibility(View.GONE);
        }

        /* have the user turn on the Bluetooth adapter if it isn't already on */
        BluetoothAdapter btAdapter = BluetoothAdapter.getDefaultAdapter();

        if (btAdapter == null)
        {
            new AlertDialog.Builder(this)
                    .setTitle("No Bluetooth!")
                    .setMessage("Phone does not have Bluetooth. You will not be able to communicate with the device.")
                    .setPositiveButton("OK", new DialogInterface.OnClickListener() {
                        public void onClick(DialogInterface dialog, int which)
                        {

                        }
                    })
                    .show();
        }
        else if (!btAdapter.isEnabled())
        {
            Intent enableBtIntent = new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE);
            startActivityForResult(enableBtIntent, REQUEST_ENABLE_BT);
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            // Android M Permission check
            doCheckBtPermission();
        } else {
            /* start the BT service */
            mLog.info("No permissions check, starting Bluetooth service");
            startService(new Intent(MainActivity.this, BTSvc.class));
        }

        if (mIsVideoDevice) {
            getSupportActionBar().setTitle("KARP-Video (" + AppVersion.own() + ")");
            setUpPlaceViews();

            BottomNavigationView navigation = (BottomNavigationView) findViewById(R.id.navigation);
            navigation.setOnNavigationItemSelectedListener(new BottomNavigationView.OnNavigationItemSelectedListener() {
                @Override
                public boolean onNavigationItemSelected(@NonNull MenuItem item) {
                    switch (item.getItemId()) {
                        case R.id.action_record:
                            if (mLinks.readyToRecord()) {
                                String[] durationOptions = {"20 SEC", "1 MIN", "6 MIN", "MANUAL"};

                                AlertDialog.Builder builder = new AlertDialog.Builder(MainActivity.this);
                                builder.setTitle("Select Record Duration");
                                builder.setItems(durationOptions, new DialogInterface.OnClickListener() {
                                    @Override
                                    public void onClick(DialogInterface dialog, int which) {
                                        String fileNameRoot = new SimpleDateFormat("yyMMdd_HHmmss").format(new Date());
                                        // To every available watch, each with its own file <root>_<letter>.csv
                                        mLinks.sendRecord(fileNameRoot, DURATION_LENGTH[which]);

                                        Intent myIntent = new Intent(MainActivity.this, VideoRecorderActivity.class);
                                        myIntent.putExtra(VideoRecorderActivity.VIDEO_FILENAME_EXTRA, fileNameRoot + ".mp4");
                                        // A timed recording's video stops by itself at the end of its duration
                                        myIntent.putExtra(VideoRecorderActivity.DURATION_MS_EXTRA, DURATION_LENGTH[which]);
                                        MainActivity.this.startActivity(myIntent);
                                    }
                                });
                                builder.show();

                            } else if (mLinks.availableCount() == 0) {
                                Toast.makeText(MainActivity.this, "Not Connected to Sensor Device", Toast.LENGTH_LONG).show();
                            } else if (mLinks.anyRecording()) {
                                Toast.makeText(MainActivity.this, "Sensor Device Capture Active", Toast.LENGTH_LONG).show();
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
                                            RecordingManifest.deleteAll();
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
                        case R.id.action_stop_sensor_capture:
                            mLinks.sendToAvailable(Constants.SENSOR_CAPTURE_STOP_CMD);
                            return true;
                        case R.id.bt_action:
                            // List of the sensor devices (SensorDeviceDialog). A tap on a line, or OK in
                            // "New address...", arrives in onConnect with the Bluetooth address.
                            final SharedPreferences settings = BaseApp.getContext().getSharedPreferences(Constants.APP_PREFS, 0);
                            SensorDeviceDialog.show(MainActivity.this, new SensorDeviceList(settings),
                                    new SensorDeviceDialog.Listener() {
                                @Override
                                public void onConnect(String btDevAddr) {
                                    SharedPreferences.Editor editor = settings.edit();
                                    editor.putString(APP_PREF_BT_DEV_ADDR, btDevAddr);
                                    editor.commit();

                                    // Into the watch's own place, else the first free place (SensorLinks)
                                    int place = mLinks.connect(MainActivity.this, btDevAddr, deviceName(btDevAddr));
                                    if (place >= 0) {
                                        mBtCommHud = KProgressHUD.create(MainActivity.this)
                                                .setStyle(KProgressHUD.Style.SPIN_INDETERMINATE)
                                                .setLabel("Connecting Bluetooth...")
                                                .setCancellable(false)
                                                .setAnimationSpeed(2)
                                                .setDimAmount(0.5f)
                                                .show();
                                    } else {
                                        Toast.makeText(MainActivity.this, "Both places hold a watch: long press a PEER square to end one link", Toast.LENGTH_LONG).show();
                                    }
                                }
                            });

                            return true;
                        case R.id.sensor_settings_action:
                                PopupMenu popup = new PopupMenu(MainActivity.this, findViewById(R.id.sensor_settings_action));
                                popup.setOnMenuItemClickListener(MainActivity.this);
                                MenuInflater inflater = popup.getMenuInflater();
                                inflater.inflate(R.menu.sensor_dev_settings_menu, popup.getMenu());
                                popup.show();
                            return true;
                    }
                    return false;
                }
            });


            if (getFileNames()) {
                // The recordings, each name in its color (RecordingListAdapter, plan of 2026-12-14)
                mFileListAdapter = new RecordingListAdapter(MainActivity.this,
                        mFileDispNames, mFileRootNames, mLinks);

                // Assign adapter to ListView
                //https://github.com/baoyongzhang/SwipeMenuListView
                //https://github.com/daimajia/AndroidSwipeLayout
                SwipeMenuListView listView = (SwipeMenuListView) findViewById(R.id.listView);
                listView.setAdapter(mFileListAdapter);

                SwipeMenuCreator creator = new SwipeMenuCreator() {

                    @Override
                    public void create(SwipeMenu menu) {
                        // create "rename" item
                        SwipeMenuItem renameItem = new SwipeMenuItem(getApplicationContext());
                        // set item background
                        renameItem.setBackground(new ColorDrawable(Color.rgb(0x0, 0x0, 0xCE)));
                        // set item width
                        renameItem.setWidth(120);
                        // set item title
                        renameItem.setTitle("Rename");
                        // set item title fontsize
                        renameItem.setTitleSize(18);
                        // set item title font color
                        renameItem.setTitleColor(Color.WHITE);
                        // add to menu
                        menu.addMenuItem(renameItem);

//                        // create "params" item
//                        SwipeMenuItem paramItem = new SwipeMenuItem(getApplicationContext());
//                        // set item background
//                        paramItem.setBackground(new ColorDrawable(Color.rgb(0x0, 0x0, 0xCE)));
//                        // set item width
//                        paramItem.setWidth(120);
//                        // set item title
//                        paramItem.setTitle("Options");
//                        // set item title fontsize
//                        paramItem.setTitleSize(18);
//                        // set item title font color
//                        paramItem.setTitleColor(Color.WHITE);
//                        // add to menu
//                        menu.addMenuItem(paramItem);

                        // create "delete" item
                        SwipeMenuItem deleteItem = new SwipeMenuItem(getApplicationContext());
                        // set item background
                        deleteItem.setBackground(new ColorDrawable(Color.rgb(0xF9,0x3F, 0x25)));
                        // set item width
                        deleteItem.setWidth(90);
                        // set a icon
                        deleteItem.setIcon(R.drawable.ic_delete_icon);
                        // add to menu
                        menu.addMenuItem(deleteItem);
                    }
                };

                // set creator
                listView.setMenuCreator(creator);
                listView.setOnMenuItemClickListener(new SwipeMenuListView.OnMenuItemClickListener() {
                    @Override
                    public boolean onMenuItemClick(int position, SwipeMenu menu, int index) {
                        AlertDialog.Builder builder;
                        switch (index) {
                            case 0:
                                // rename
//                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
//                                    builder = new AlertDialog.Builder(MainActivity.this, android.R.style.Theme_Material_Dialog_Alert);
//                                } else {
                                    builder = new AlertDialog.Builder(MainActivity.this);
//                                }
                                final EditText edittext = new EditText(MainActivity.this);
                                edittext.setText(mFileDispNames.get(position));
                                builder.setMessage("Rename Swim Session");
                                builder.setView(edittext);

                                builder.setPositiveButton("OK", new DialogInterface.OnClickListener() {
                                    public void onClick(DialogInterface dialog, int whichButton) {
                                        String newSessionName = edittext.getText().toString();
                                        String fileNameRoot = mFileRootNames.get(position);
                                        SwimSession swimSession = new SwimSession(fileNameRoot + ".csv");

                                        swimSession.setSessionName(newSessionName);
                                        mFileDispNames.set(position, newSessionName);
                                        if ((mFileListAdapter != null) && getFileNames())
                                            mFileListAdapter.notifyDataSetChanged();
                                    }
                                });

                                builder.setNegativeButton("CANCEL", new DialogInterface.OnClickListener() {
                                    public void onClick(DialogInterface dialog, int whichButton) {
                                    }
                                });

                                builder.show();
                                break;

//                            case 1:
//                                // parameter options
//                                mLaunchPlaybackAcvitity = false;
//                                PlaybackInputDialog pbInput = new PlaybackInputDialog();
//                                FragmentManager fm = MainActivity.this.getSupportFragmentManager();
//                                pbInput.show(fm, "tag");
//                                break;

                            case 1:
                                // delete
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                                    builder = new AlertDialog.Builder(MainActivity.this, android.R.style.Theme_Material_Dialog_Alert);
                                } else {
                                    builder = new AlertDialog.Builder(MainActivity.this);
                                }
                                builder.setTitle("Delete Swim Session?")
                                        .setPositiveButton(android.R.string.yes, new DialogInterface.OnClickListener() {
                                            public void onClick(DialogInterface dialog, int which) {
                                                // the line's file root; its display name differs after a Rename (fix of 2026-12-14)
                                                String fileNameRoot = mFileRootNames.get(position);

                                                File sensorDataFile = new File(Constants.DATA_DIR + "/" + fileNameRoot + ".csv");
                                                if(sensorDataFile.exists()) {
                                                    sensorDataFile.delete();
                                                }
                                                File videoFile = new File(Constants.DATA_DIR + "/" + fileNameRoot + ".mp4");
                                                if(videoFile.exists()) {
                                                    videoFile.delete();
                                                }
                                                File sensorDataFileExport = new File(Constants.DATA_DIR + "/" + fileNameRoot + "_exp.csv");
                                                if(sensorDataFileExport.exists()) {
                                                    sensorDataFileExport.delete();
                                                }
                                                // The files of the watches, <root>_<letter>.csv, and what playback made of them
                                                for (String l : SensorFileQueue.LETTERS) {
                                                    String base = fileNameRoot + "_" + l;
                                                    new File(Constants.DATA_DIR + "/" + base + ".csv").delete();
                                                    new File(Constants.DATA_DIR + "/" + base + "_exp.csv").delete();
                                                    new SwimSession(Constants.DATA_DIR + "/" + base + ".csv").delete();
                                                }
                                                RecordingManifest.delete(fileNameRoot);
                                                SwimSession swimSession = new SwimSession(sensorDataFile.getPath());
                                                swimSession.delete();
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
                                break;
                        }
                        // false : close the menu; true : not close the menu
                        return false;
                    }
                });

                // ListView Item Click Listener
                listView.setOnItemClickListener(new AdapterView.OnItemClickListener() {

                    @Override
                    public void onItemClick(AdapterView<?> parent, View view,
                                            int position, long id) {

                        // A PINK line: a watch is possibly collecting for this recording (RecordingColor)
                        if (!mFileListAdapter.isEnabled(position))
                            return;

                        // ListView Clicked item value
                        String fileNameRoot = mFileRootNames.get(position);//(String) listView.getItemAtPosition(position);

                        // The files of the available watches that are not yet on the phone are
                        // retrieved one after another; then the recording is played (choice H / W).
                        if (mFileQueue.isBusy()) {
                            Toast.makeText(MainActivity.this, "Reading a sensor data file", Toast.LENGTH_SHORT).show();
                        } else if (mFileQueue.start(fileNameRoot, mFileQueueCallback)) {
                            mHud = KProgressHUD.create(MainActivity.this)
                                    .setStyle(KProgressHUD.Style.SPIN_INDETERMINATE)
                                    .setLabel("Reading Sensor Data File...")
                                    .setCancellable(true)
                                    .setAnimationSpeed(2)
                                    .setDimAmount(0.5f)
                                    .show();
                        } else {
                            playbackWithChoice(fileNameRoot);
                        }
                    }

                });
            }
        } else {  //sensor device
            String version = BuildConfig.VERSION_NAME;
            String[] split = version.split("\\.");
            getSupportActionBar().setTitle("Nat-Sensor (" + split[0] + "." + split[1] + ")");

            BottomNavigationView navigation = (BottomNavigationView) findViewById(R.id.navigation);
            navigation.setOnNavigationItemSelectedListener(new BottomNavigationView.OnNavigationItemSelectedListener() {
                @Override
                public boolean onNavigationItemSelected(@NonNull MenuItem item) {
                    switch (item.getItemId()) {
                        case R.id.action_set_heading:
                            setSensorDevHeading();
                            return true;

                        case R.id.action_delete_all:
                            AlertDialog.Builder builder = new AlertDialog.Builder(MainActivity.this);
                            builder = new AlertDialog.Builder(MainActivity.this);
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                                builder = new AlertDialog.Builder(MainActivity.this, android.R.style.Theme_Material_Dialog_Alert);
                            } else {
                                builder = new AlertDialog.Builder(MainActivity.this);
                            }
                            builder.setTitle("Delete All Sensor Data Files?")
                                    .setPositiveButton(android.R.string.yes, new DialogInterface.OnClickListener() {
                                        public void onClick(DialogInterface dialog, int which) {
                                            DirectoryDelete.deleteDirectoryFiles(Constants.DATA_DIR);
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

            mSensorStopButton = (Swipe_Button_View) findViewById(R.id.processing_on_off);
            mSensorStopButton.setVisibility(View.INVISIBLE);

            /* swipe button: https://github.com/gratusik/AGIKSwipeButton?utm_source=android-arsenal.com&utm_medium=referral&utm_campaign=7213 */
            mSensorStopButton.setOnSwipeCompleteListener_forward_reverse(new OnSwipeCompleteListener() {
                @Override
                public void onSwipe_Forward(Swipe_Button_View swipeView) {
                    doStopSensorCollection();
                }
                @Override
                public void onSwipe_Reverse(Swipe_Button_View swipeView) {
                    //inactive function
                }
            });

            PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
            mWakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "natapp:sensors");
        }

        String btDevAddr = null;
        if (mIsVideoDevice) {
            SharedPreferences settings = BaseApp.getContext().getSharedPreferences(Constants.APP_PREFS, 0);
            btDevAddr = settings.getString(APP_PREF_BT_DEV_ADDR, "");
        }

        if (mIsVideoDevice) {
            // Video device: one link per watch (SensorLinks); the single link is not used.
            mLinks.setListener(mLinksListener);
        } else {
            PeerDevComm.instance().init(MainActivity.this, MainActivity.this, btDevAddr);
            PeerDevComm.instance().setMsgListener(MainActivity.this);
        }
        dispCommState();
    }

    /**
     * register the BroadcastReceiver with the intent values to be matched
     */
    @Override
    public void onResume() {
        super.onResume();

        if (!mAuthorized) {
            String msgStr = String.format("Contact\nSales@natatometry.com\nto authorize use of the app (%s)",
                    Settings.Secure.getString(getContentResolver(), Settings.Secure.ANDROID_ID));

            final AlertDialog dialog = new AlertDialog.Builder(MainActivity.this)
                    // .setView(v)
                    .setTitle("NOT AUTHORIZED")
                    .setMessage(msgStr)
                    .setPositiveButton(android.R.string.ok, null) //Set to null. We override the onclick
                    .setNegativeButton(android.R.string.cancel, null)
                    .setCancelable(false)
                    .create();

            dialog.setOnShowListener(new DialogInterface.OnShowListener() {

                @Override
                public void onShow(DialogInterface dialog) {

                    Button posButton = ((AlertDialog) dialog).getButton(AlertDialog.BUTTON_POSITIVE);
                    posButton.setOnClickListener(new View.OnClickListener() {

                        @Override
                        public void onClick(View view) {
                            // TODO Do something

                        }
                    });

                    Button negButton = ((AlertDialog) dialog).getButton(AlertDialog.BUTTON_NEGATIVE);
                    negButton.setOnClickListener(new View.OnClickListener() {

                        @Override
                        public void onClick(View view) {
                            // TODO Do something

                        }
                    });
                }
            });

            dialog.setOnKeyListener(new Dialog.OnKeyListener() {

                @Override
                public boolean onKey(DialogInterface arg0, int keyCode,
                                     KeyEvent event) {
                    if (keyCode == KeyEvent.KEYCODE_BACK) {
                    }
                    return true;
                }
            });

            dialog.show();
        }

        dispCommState();
        if (mIsVideoDevice) {
            mLinks.setListener(mLinksListener);
            mLinks.startHeartbeats();
        } else {
            Intent serviceIntent = new Intent(MainActivity.this, NataDataCollectService.class);
            startService(new Intent(MainActivity.this, NataDataCollectService.class));
            bindService(serviceIntent, myNatCollConnection, Context.BIND_AUTO_CREATE);

            PeerDevComm.instance().startHeartbeatListener(MainActivity.this);
            mWakeLock.acquire();
        }
        if (!mIsVideoDevice)
            PeerDevComm.instance().setMsgListener(MainActivity.this);
        if ((mFileListAdapter != null) && getFileNames())
            mFileListAdapter.notifyDataSetChanged();
        if (mFileListAdapter != null)
            mFileListAdapter.resume();

        IntentFilter intentFilter = new IntentFilter();
        mWifiBroadcastRcvr = new WifiBroadcastReceiver();
        intentFilter.addAction(WifiManager.NETWORK_STATE_CHANGED_ACTION);
        registerReceiver(mWifiBroadcastRcvr, intentFilter);
    }

    @Override
    public void onPause() {
        super.onPause();
        if (mFileListAdapter != null)
            mFileListAdapter.pause();
//        unregisterReceiver(mWifiBroadcastRcvr);
        if (mIsVideoDevice) {
            mLinks.stopHeartbeats();
            showPlace(0, false);
            showPlace(1, false);
        } else {
            PeerDevComm.instance().stopHeartbeat();
        }
//        mP2PConnStatusIcon.setBackgroundColor(Color.RED);
        mPeerDevStatusIcon.setBackgroundColor(Color.RED);
        if (!mIsVideoDevice)
            showPeerDevName(false);
        if (mIsVideoDevice)
            mSensorCaptureStatusIcon.setBackgroundColor(Color.YELLOW);
        else
            mSensorCaptureStatusIcon.setBackgroundColor(Color.RED);
    }

    @Override
    public void onDestroy() {
        if (!mIsVideoDevice) {
            try {
                mWakeLock.release();
            } catch (Exception ex) { }

            if (myNatCollConnection != null) {
                unbindService(myNatCollConnection);
                stopService(new Intent(MainActivity.this, NataDataCollectService.class));
            }
        }
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if (!mDataCollectionActive)
            super.onBackPressed();
    }

    @TargetApi(25)
    private void doCheckBtPermission() {
        if (this.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            final AlertDialog.Builder builder = new AlertDialog.Builder(this);
            builder.setTitle("This app needs location access");
            builder.setMessage("Please grant location access so this app can detect beacons.");
            builder.setPositiveButton(android.R.string.ok, null);
            builder.setOnDismissListener(new DialogInterface.OnDismissListener() {
                @Override
                public void onDismiss(DialogInterface dialog) {
                    requestPermissions(new String[]{Manifest.permission.ACCESS_COARSE_LOCATION}, PERMISSION_REQUEST_COARSE_LOCATION);
                }
            });
            builder.show();
            mLog.info("Bluetooth permissions not granted, requesting from user");
        } else {
            mLog.info("Bluetooth permissions already granted, starting Bluetooth service");
            startService(new Intent(MainActivity.this, BTSvc.class));
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode,
                                           String permissions[],
                                           int[] grantResults) {
        switch (requestCode) {
            case PERMISSION_REQUEST_COARSE_LOCATION: {
                if (grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                    mLog.debug("coarse location permission granted");
                    /* start the BT service */
                    mLog.info("Bluetooth permissions granted by user, starting Bluetooth service");
                    startService(new Intent(MainActivity.this, BTSvc.class));
                } else {
                    final AlertDialog.Builder builder = new AlertDialog.Builder(this);
                    builder.setTitle("Functionality limited");
                    builder.setMessage("Since location access has not been granted, this app will not be able to discover beacons when in the background.");
                    builder.setPositiveButton(android.R.string.ok, null);
                    builder.setOnDismissListener(new DialogInterface.OnDismissListener() {
                        @Override
                        public void onDismiss(DialogInterface dialog) {
                        }
                    });
                    builder.show();
                }
                return;
            }
        }
    }

    @Override
    public boolean onMenuItemClick(MenuItem item) {
        // Handle presses on the action bar items
        switch (item.getItemId()) {
            case R.id.delete_all_sensor_data:
                deleteAllSensorData();
                return true;
            case R.id.set_sd_heading:
                setSensorDevHeading();
                return true;
            default:
                return super.onOptionsItemSelected(item);
        }
    }

    private void dispCommState()
    {
        if (mIsVideoDevice) {
            runOnUiThread(new Runnable() {
                public void run() {
                    showPlaces();
                }
            });
            return;
        }
//        new Thread() {
//            public void run() {
                MainActivity.this.runOnUiThread(new Runnable() {
                    public void run() {
                        PeerDevComm.PdcCommStatus commStatus = PeerDevComm.instance().getCommStatus();

//                        if (commStatus == PeerDevComm.PdcCommStatus.COMM_CONNECTED) {
//                            mP2PConnStatusIcon.setBackgroundColor(Color.GREEN);
//                        } else {
//                            mP2PConnStatusIcon.setBackgroundColor(Color.RED);
//                        }

                        PeerDevComm.PdcDevStatus peerDevState = PeerDevComm.instance().getPeerDevStatus();

                        if ((peerDevState == null) || (peerDevState == PeerDevComm.PdcDevStatus.DEV_NOT_AVAIL)) {
                            mPeerDevStatusIcon.setBackgroundColor(Color.RED);
                            showPeerDevName(false);
                        } else {
                            mPeerDevStatusIcon.setBackgroundColor(Color.GREEN);
                            showPeerDevName(true);
                        }

                        if (mIsVideoDevice) {
                            if (peerDevState == PeerDevComm.PdcDevStatus.DEV_AVAIL_SENSOR_ACTIVE) {
                                mSensorCaptureStatusIcon.setBackgroundColor(Color.GREEN);
                                if (mStopSensorButton != null)
                                    mStopSensorButton.setVisible(true);
                                if (mSensorSettingsButton != null)
                                    mSensorSettingsButton.setVisible(false);
                            }
                            else {
                                if (peerDevState == PeerDevComm.PdcDevStatus.DEV_AVAIL_SENSOR_NOT_ACTIVE)
                                    mSensorCaptureStatusIcon.setBackgroundColor(Color.RED);
                                else
                                    mSensorCaptureStatusIcon.setBackgroundColor(Color.YELLOW);

                                if (mStopSensorButton != null)
                                    mStopSensorButton.setVisible(false);
                                if (mSensorSettingsButton != null)
                                    mSensorSettingsButton.setVisible(true);
                            }
                        }
                    }
                });
                try {
                    Thread.sleep(500);
                } catch (InterruptedException e) {
                    mLog.error("Exception: ", e);
                    e.printStackTrace();
                }
//            }
//        }.start();
    }

    @Override
    public void receivePeerMsg(String message) {
        if (message == null)
            return;

        final String[] parts = message.split(":");
        String cmd = parts[0];

//        mLog.info("Peer msg: " + message);
        mLog.info("Peer msg cmd: " + cmd);

        if (cmd.equals(Constants.RETRIEVE_SENSOR_FILE_CMD)) {
            //msg received by sensor device to send a sensor file to video device
            File srcFile = new File(Constants.DATA_DIR + "/" + parts[1]);
            if (srcFile.exists()) {
                MainActivity.this.runOnUiThread(new Runnable() {
                    public void run() {
                        mHud = KProgressHUD.create(MainActivity.this)
                                .setStyle(KProgressHUD.Style.SPIN_INDETERMINATE)
                                .setLabel("Sending Sensor Data File...")
                                .setCancellable(true)
                                .setAnimationSpeed(2)
                                .setDimAmount(0.5f)
                                .show();

                        long fileLen = srcFile.length();
                        PeerDevComm.instance().sendMsg(Constants.READ_FILE_ACK + ":" + fileLen);

                        try {
                            //pause to give the other side time to process the ack
                            Thread.sleep(100);

                            byte fileContent[] = new byte[(int)fileLen];
                            int numBytesSent = 0;
                            int sendBytesSize = 4096;

                            FileInputStream inputFileStream = new FileInputStream(srcFile);
                            inputFileStream.read(fileContent);
                            inputFileStream.close();

                            while (numBytesSent < fileLen) {
                                int numBytesToSend = (int)(((fileLen-numBytesSent) > sendBytesSize) ? sendBytesSize : (fileLen-numBytesSent));
                                byte[] msgCopy = new byte[numBytesToSend];
                                System.arraycopy(fileContent, numBytesSent, msgCopy, 0, numBytesToSend);
                                numBytesSent += numBytesToSend;

                                PeerDevComm.instance().sendData(msgCopy);
                            }

                            mHud.dismiss();
                        } catch (Exception ex) {
                            ex.printStackTrace();
                            mLog.error("Exception: ", ex);
                        }
                    }
                });

            } else {
                PeerDevComm.instance().sendMsg(Constants.READ_FILE_ERROR_NOT_EXIST);
            }
        } else if (cmd.equals(Constants.READ_FILE_ERROR_NOT_EXIST)) {
            if (mHud != null)
                mHud.dismiss();

            MainActivity.this.runOnUiThread(new Runnable() {
                public void run() {
                    ImageView imageView = new ImageView(MainActivity.this);
                    imageView.setBackgroundResource(R.drawable.ic_error_icon);
                    mHud = KProgressHUD.create(MainActivity.this)
                            .setCustomView(imageView)
                            .setLabel("Couldn't read sensor file")
                            .setDetailsLabel("File doesn't exist")
                            .setCancellable(true)
                            .show();
                }
            });
        }  else if (cmd.equals(Constants.READ_FILE_ERROR_BUSY)) {
            if (mHud != null)
                mHud.dismiss();

            MainActivity.this.runOnUiThread(new Runnable() {
                public void run() {
                    ImageView imageView = new ImageView(MainActivity.this);
                    imageView.setBackgroundResource(R.drawable.ic_error_icon);
                    mHud = KProgressHUD.create(MainActivity.this)
                            .setCustomView(imageView)
                            .setLabel("Couldn't read sensor file")
                            .setDetailsLabel("Sensor data capture active")
                            .setCancellable(true)
                            .show();
                }
            });
        }  else if (cmd.equals(Constants.READ_FILE_ACK)) {
            mSensorFileRetrieveLen = Integer.parseInt(parts[1]);
            mSensorFileRetrieveBytes = 0;

            //sensor device will send file, need to prepare to receive it
            PeerDevComm.instance().stopHeartbeat();
            PeerDevComm.instance().setPeerCommMode(PeerDevComm.PdcMode.DATA_MODE);

            if (mHud != null)
                mHud.dismiss();
            MainActivity.this.runOnUiThread(new Runnable() {
                public void run() {
                    mHud = KProgressHUD.create(MainActivity.this)
                            .setStyle(KProgressHUD.Style.ANNULAR_DETERMINATE)
                            .setLabel("Reading Sensor Data File...")
                            .setCancellable(true)
                            .setMaxProgress(mSensorFileRetrieveLen)
                            .setDimAmount(0.5f)
                            .show();
                }
            });

            try {
                mRcvSensorFileStream = new FileOutputStream(new File(Constants.DATA_DIR + "/" + mActiveSensorFileRetrieve + ".csv"));
            } catch (IOException e) {
                mLog.error("Exception opening sensor data file", e);
                e.printStackTrace();
            }

        } else if (cmd.equals(Constants.RECORD_SENSORS_CMD)) {
            int duration = 0;
            if (parts.length > 1) {
                duration = Integer.parseInt(parts[2]);
            }
            PeerDevComm.instance().stopHeartbeat();

            mSensorDataFileName = parts[1];
            mDuration = duration;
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
        }  else if (cmd.equals(Constants.SENSOR_CAPTURE_STOP_RESP)){
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    Toast myToast = Toast.makeText(MainActivity.this, "Sensor Capture Stopped", Toast.LENGTH_LONG);
                    myToast.setGravity(Gravity.CENTER, 0, 0);
                    myToast.show();
                    mSensorCaptureStatusIcon.setBackgroundColor(Color.RED);
                }
            });
        } else if (cmd.equals(Constants.SENSOR_FILE_READY)) {
            // from the watch, after the connection was established: a Manual recording was ended
            String name = (parts.length > 1) ? parts[1] : "";
            if (name.endsWith(".csv"))
                name = name.substring(0, name.length() - 4);
            showSensorAnswer("New data file " + name + " is ready");
        } else if (cmd.equals(Constants.NO_SENSOR_CAPTURE)) {
            showSensorAnswer("No data collection was in progress");
        } else if (cmd.equals(Constants.SENSOR_CAPTURE_TIMED)) {
            showSensorAnswer("Timed recording in progress, " + ((parts.length > 1) ? parts[1] : "?") + " s left");
        } else if (cmd.equals(Constants.START_SENSORS_CMD)) {
            setDataCollectState(true);
            PeerDevComm.instance().sendMsg(Constants.START_SENSORS_ACK);
            runOnUiThread(new Runnable() {
                public void run() {
                    if (mDuration != 0) {
                        mSensorStopButton.setVisibility(View.INVISIBLE);
                        Handler handler = new Handler();
                        Runnable runnable = new Runnable(){
                            public void run() {
                                doStopSensorCollection();
                            }
                        };
                        handler.postDelayed(runnable, mDuration);
                    } else {
                        mSensorStopButton.setVisibility(View.VISIBLE);
                    }
                    mDataCollSvc.startCollection(Constants.DATA_DIR + "/" + mSensorDataFileName, false);
                    mSensorCaptureStatusIcon.setBackgroundColor(Color.GREEN);
                }
            });
        } else if (cmd.equals(Constants.SENSOR_DEV_CHECK)){
            PeerDevComm.instance().sendMsg(Constants.SENSOR_DEV_CHECK_RESP);
        } else if (cmd.equals(Constants.SENSOR_CAPTURE_STOP_CMD)){
            doStopSensorCollection();
            PeerDevComm.instance().sendMsg(Constants.SENSOR_CAPTURE_STOP_RESP);
        } else if (cmd.contains(Constants.RETRIEVE_SENSOR_FILE_CMD)) {
            PeerDevComm.instance().sendMsg(Constants.READ_FILE_ERROR_BUSY);
        }
    }

    /** Shows for a few seconds what the sensor device answered when the connection was established. */
    private void showSensorAnswer(String answer) {
        final String text = mAnswerFrom + answer;
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                Toast myToast = Toast.makeText(MainActivity.this, text, Toast.LENGTH_LONG);
                myToast.setGravity(Gravity.CENTER, 0, 0);
                myToast.show();
            }
        });
    }

    @Override
    public void receivePeerData(byte[] data, int len) {
        try {
            // Only the bytes that belong to the file are written. Bytes that arrive behind the
            // announced length (a heartbeat reply sent right after the file) are left out.
            int remaining = mSensorFileRetrieveLen - mSensorFileRetrieveBytes;
            int toWrite = Math.min(len, Math.max(remaining, 0));
            mRcvSensorFileStream.write(data, 0, toWrite);

            mSensorFileRetrieveBytes += toWrite;

            MainActivity.this.runOnUiThread(new Runnable() {
                public void run() {
                    if (mHud != null) {
                        mHud.setProgress(mSensorFileRetrieveBytes);
                    }
                }
            });

            if (mSensorFileRetrieveBytes >= mSensorFileRetrieveLen) {
                if (mHud != null)
                    mHud.dismiss();

                PeerDevComm.instance().setPeerCommMode(PeerDevComm.PdcMode.MSG_MODE);
                PeerDevComm.instance().startHeartbeatListener(MainActivity.this);

                mRcvSensorFileStream.close();
                doPlayback(mActiveSensorFileRetrieve);
            }
        } catch (Exception ex) {
            mLog.error(ex);
        }

    }

    public void notifyData(final float gx, final float gy, final float gz, final float mx, final float my, final float mz, final float lax, final float lay, final float laz, final float P) {
    }

    private void doStopSensorCollection() {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                setDataCollectState(false);
                mDataCollSvc.stopCollection();
                mSensorStopButton.setVisibility(View.INVISIBLE);
                mSensorCaptureStatusIcon.setBackgroundColor(Color.RED);
                PeerDevComm.instance().startHeartbeatListener(MainActivity.this);
           }
        });
    }

    /** Defines callbacks for service binding, passed to bindService() */
    private ServiceConnection myNatCollConnection = new ServiceConnection()
    {
        public void onServiceConnected(ComponentName className, IBinder binder)
        {
            mDataCollSvc = ((NataDataCollectService.LocalBinder) binder).getService();
            mDataCollSvc.setListener(MainActivity.this);
            mLog.debug("Connected to Natatometery Data Collection Service");

            //for testing sensor
//            mSensorStopButton.setVisibility(View.VISIBLE);
//            mDataCollSvc.startCollection(Constants.DATA_DIR + "/test.csv", false);
        }

        public void onServiceDisconnected(ComponentName className)
        {
            mLog.debug("Disconnected from Natatometery Data Collection Service");
            mDataCollSvc = null;
        }
    };

    @Override
    public void notifyCommStateChange(PeerDevComm.PdcCommStatus newStatus) {
        if (mBtCommHud != null)
            mBtCommHud.dismiss();
        if (newStatus == PeerDevComm.PdcCommStatus.COMM_CONNECTED)
            rememberConnectedSensorDevice();
        dispCommState();
    }

    /**
     * Video device: shows the name of the connected sensor device between "PEER" and the
     * square while the square is green; empty while it is red. Call on the UI thread.
     */
    private void showPeerDevName(boolean connected) {
        if (mPeerDevNameView == null) return;
        String name = "";
        if (connected) {
            try {
                SharedPreferences settings = BaseApp.getContext().getSharedPreferences(Constants.APP_PREFS, 0);
                String addr = SensorDeviceList.normalize(settings.getString(APP_PREF_BT_DEV_ADDR, ""));
                name = addr;
                for (SensorDeviceList.Device d : new SensorDeviceList(settings).devices()) {
                    if (d.address.equals(addr)) {
                        name = d.name;
                        break;
                    }
                }
            } catch (Exception e) {
                mLog.error("Sensor device name: ", e);
            }
        }
        mPeerDevNameView.setText(name);
    }

    /**
     * Video device, after a successful connection: the sensor device is marked as the last
     * connected one and, if it is new, added to the list of sensor devices (SensorDeviceList).
     */
    private void rememberConnectedSensorDevice() {
        SharedPreferences settings = BaseApp.getContext().getSharedPreferences(Constants.APP_PREFS, 0);
        rememberConnectedSensorDevice(settings.getString(APP_PREF_BT_DEV_ADDR, ""));
    }

    private void rememberConnectedSensorDevice(String address) {
        if (!mIsVideoDevice) return;
        try {
            SharedPreferences settings = BaseApp.getContext().getSharedPreferences(Constants.APP_PREFS, 0);
            String addr = SensorDeviceList.normalize(address);
            SensorDeviceList list = new SensorDeviceList(settings);
            if (!SensorDeviceList.isValid(addr) || addr.equals(list.lastConnected())) return;
            String name = null;
            try {
                name = BluetoothAdapter.getDefaultAdapter().getRemoteDevice(addr).getName();
            } catch (Exception e) {
                // no name from the phone: SensorDeviceList makes one up ("SENSOR n")
            }
            list.connected(addr, name);
        } catch (Exception e) {
            mLog.error("Sensor device list: ", e);
        }
    }

    @Override
    public void notifyPeerDevStateChange(PeerDevComm.PdcDevStatus peerDevState) {
        if (peerDevState != null && peerDevState != PeerDevComm.PdcDevStatus.DEV_NOT_AVAIL)
            rememberConnectedSensorDevice();
        MainActivity.this.runOnUiThread(new Runnable() {
            public void run() {
                if (peerDevState == PeerDevComm.PdcDevStatus.DEV_NOT_AVAIL) {
                    mPeerDevStatusIcon.setBackgroundColor(Color.RED);
                    showPeerDevName(false);
                    if (mIsVideoDevice) {
                        mSensorCaptureStatusIcon.setBackgroundColor(Color.YELLOW);
                        if (mStopSensorButton != null)
                            mStopSensorButton.setVisible(false);
                        if (mBtActionButton != null)
                            mBtActionButton.setVisible(true);
                        if (mSensorSettingsButton != null)
                            mSensorSettingsButton.setVisible(false);
                    }
                } else {
                    mPeerDevStatusIcon.setBackgroundColor(Color.GREEN);
                    showPeerDevName(true);
                    if (mIsVideoDevice) {
                        if (peerDevState == PeerDevComm.PdcDevStatus.DEV_AVAIL_SENSOR_ACTIVE) {
                            mSensorCaptureStatusIcon.setBackgroundColor(Color.GREEN);
                            if (mStopSensorButton != null)
                                mStopSensorButton.setVisible(true);
                            if (mSensorSettingsButton != null)
                                mSensorSettingsButton.setVisible(false);
                        } else {
                            mSensorCaptureStatusIcon.setBackgroundColor(Color.RED);
                            if (mStopSensorButton != null)
                                    mStopSensorButton.setVisible(false);
                            if (mBtActionButton != null)
                                mBtActionButton.setVisible(false);
                            if (mSensorSettingsButton != null)
                                mSensorSettingsButton.setVisible(true);
                        }
                    }
                }
            }
        });
    }

    private void doPlayback(String fileNameRoot) {
        mPlaybackCsv = null;
        mFileNameRoot = fileNameRoot;
//        String sensorDataFile = String.format("%s.csv", mFileNameRoot);
//        SwimSession swimSession = new SwimSession(sensorDataFile);
//        if (!swimSession.isValidParams()) {
//            mLaunchPlaybackAcvitity = true;
//            PlaybackInputDialog pbInput = new PlaybackInputDialog();
//            FragmentManager fm = MainActivity.this.getSupportFragmentManager();
//            pbInput.show(fm, "tag");
//        } else {
            doLaunchPlaybackActivity();
//        }
    }

    private static void doLaunchPlaybackActivity() {
        // Playback
        Intent myIntent = new Intent(mActivity, NatatometryVideoPlaybackActivity.class);
        myIntent.putExtra(VideoPlaybackActivity.VIDEO_PLAYBACK_PATH_EXTRA, Constants.DATA_DIR + "/" + mActivity.mFileNameRoot + ".mp4");
        String csv = (mActivity.mPlaybackCsv != null) ? mActivity.mPlaybackCsv : mActivity.mFileNameRoot + ".csv";
        myIntent.putExtra(VideoPlaybackActivity.DATA_PLAYBACK_PATH_EXTRA, Constants.DATA_DIR + "/" + csv);
        mActivity.startActivity(myIntent);
    }

    @RequiresApi(api = Build.VERSION_CODES.N)
    private boolean getFileNames() {
        /* get the list of files in the data directory; use display name if it exists */
        File dir = new File(Constants.DATA_DIR);
        if (dir.exists()) {
            File[] fileList = dir.listFiles();
            mFileDispNames.clear();
            mFileRootNames.clear();

            for (File file : fileList) {
                if (FilenameUtils.getExtension(file.getName()).equals("mp4"))
                    mFileRootNames.add(FilenameUtils.getBaseName(file.getName()));
            }

            mFileRootNames.sort(String::compareToIgnoreCase);

            for (String fileRootName : mFileRootNames) {
                String sensorDataFile = String.format("%s.csv", fileRootName);
                SwimSession swimSession = new SwimSession(sensorDataFile);
                mFileDispNames.add(swimSession.getSessionName());
            }

            return true;
        } else {
            mFileDispNames.clear();
            mFileRootNames.clear();
            return false;
        }
    }

    private void setDataCollectState(boolean state) {
        mDataCollectionActive = state;
        PeerDevComm.instance().notifySensorStateChange(mDataCollectionActive);
    }

    public static class PlaybackInputDialog extends DialogFragment {
        private EditText mVelAvgPerCycleEditText;
        private RadioGroup mForwardBackRg;

        public PlaybackInputDialog() {

        }

        @Override
        public void onActivityCreated(Bundle savedInstanceState) {
            super.onActivityCreated(savedInstanceState);
        }

        @Override
        public Dialog onCreateDialog(Bundle savedInstanceState) {
            AlertDialog.Builder myDialog = new AlertDialog.Builder(getActivity());
            final LayoutInflater inflater = getActivity().getLayoutInflater();
            final View dialogView = inflater.inflate(R.layout.playback_input_dialog, null);
            SwimSession swimSession = new SwimSession(Constants.DATA_DIR + "/" + mActivity.mFileNameRoot + ".csv");

            mVelAvgPerCycleEditText = dialogView.findViewById(R.id.pb_vel_avg_per_cycle);
            mForwardBackRg = dialogView.findViewById(R.id.pb_forward_back_rb);

            if (swimSession.isForward()) {
                RadioButton b = dialogView.findViewById(R.id.pb_forward_rb);
                b.setChecked(true);
            } else {
                RadioButton b = dialogView.findViewById(R.id.pb_back_rb);
                b.setChecked(true);
            }

            mVelAvgPerCycleEditText.setText(String.format("%.2f", swimSession.getVelAvgPerCycle()));

            myDialog.setTitle("Swim Parameters");
            myDialog.setView(dialogView);

            // configure button actions
            myDialog.setPositiveButton("OK",
                    new DialogInterface.OnClickListener()
                    {
                        public void onClick(DialogInterface dialog, int whichButton) {
                            int checkedRadioButtonId = mForwardBackRg.getCheckedRadioButtonId();
                            if ((checkedRadioButtonId == -1) || (checkedRadioButtonId == R.id.pb_forward_rb)) {
                                swimSession.setIsForward(true);
                            } else {
                                swimSession.setIsForward(false);
                            }
                            float avgVel;
                            if (mVelAvgPerCycleEditText.getText().toString().equals(""))
                                avgVel = 0.0f;
                            else
                                avgVel = Float.parseFloat(mVelAvgPerCycleEditText.getText().toString());
                            swimSession.setVelAvgPerCycle(avgVel);

                            if (mLaunchPlaybackAcvitity)
                                doLaunchPlaybackActivity();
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

    public static class WifiBroadcastReceiver extends BroadcastReceiver {

        private static Handler mHandler = null;

        @Override
        public void onReceive(Context context, Intent intent) {
            NetworkInfo networkInfo = intent.getParcelableExtra(WifiManager.EXTRA_NETWORK_INFO);

//            if ((networkInfo != null) && (networkInfo.getType() == ConnectivityManager.TYPE_WIFI) &&
//                (networkInfo.getState() == NetworkInfo.State.DISCONNECTED) && (mHandler == null)) {
//                mHandler=new Handler();
//                mHandler.postDelayed(new Runnable() {
//                    @Override
//                    public void run() {
//                        WifiManager wifiManager = (WifiManager) context.getSystemService(Context.WIFI_SERVICE);
//
//                        if (!checkWifiOnAndConnected()) {
//                            BeepHelper.beep(250);
//                            wifiManager.reconnect();
//                            mHandler.postDelayed(this, 2000);
//                        } else {
//                            mHandler = null;
//                            new Handler().postDelayed (() -> {
//                                PeerDevComm.instance().reconnect();
//                            }, 1000);
//                        }
//                    }
//                },2000);
//            }
        }

        private boolean checkWifiOnAndConnected() {
            WifiManager wifiMgr = (WifiManager) mActivity.getApplicationContext().getSystemService(Context.WIFI_SERVICE);

            if (wifiMgr.isWifiEnabled()) { // Wi-Fi adapter is ON

                WifiInfo wifiInfo = wifiMgr.getConnectionInfo();

                if( wifiInfo.getNetworkId() == -1 ){
                    return false; // Not connected to an access point
                }
                return true; // Connected to an access point
            }
            else {
                return false; // Wi-Fi adapter is OFF
            }
        }
    }

    public static class BeepHelper
    {
        public static void beep(int duration)
        {
            final ToneGenerator toneGen1 = new ToneGenerator(AudioManager.STREAM_ALARM, 100);
            toneGen1.startTone(ToneGenerator.TONE_CDMA_PIP, duration);
            new Handler().postDelayed (() -> {
                toneGen1.release();
            }, duration + 50);
        }
    }

    private void deleteAllSensorData()
    {
        AlertDialog.Builder builder;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            builder = new AlertDialog.Builder(MainActivity.this, android.R.style.Theme_Material_Dialog_Alert);
        } else {
            builder = new AlertDialog.Builder(MainActivity.this);
        }
        builder.setTitle("Delete All Data Files on Sensor Device?")
                .setPositiveButton(android.R.string.yes, new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface dialog, int which)
                    {
                        if (mIsVideoDevice) {
                            mLinks.sendToAvailable(Constants.DEL_SENSOR_DATA);
                        } else {
                            DirectoryDelete.deleteDirectoryFiles(Constants.DATA_DIR);
                            if ((mFileListAdapter != null) && getFileNames())
                                mFileListAdapter.notifyDataSetChanged();
                        }
                    }
                })
                .setNegativeButton(android.R.string.no, new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface dialog, int which) {
                    }
                })
                .setIcon(android.R.drawable.ic_dialog_alert)
                .show();
    }

    /* ---------- Video device: two places for a sensor watch (plan of 2026-12-09) ---------- */

    /** Events of the watches, by place (SensorLinks). */
    private final SensorLinks.Listener mLinksListener = new SensorLinks.Listener() {
        @Override
        public void onCommState(int place, PeerDevComm.PdcCommStatus status) {
            if (mBtCommHud != null)
                mBtCommHud.dismiss();
            if (status == PeerDevComm.PdcCommStatus.COMM_CONNECTED)
                rememberConnectedSensorDevice(mLinks.address(place));
            else
                mFileQueue.linkEnded(place);   // a transfer from this watch stops here
            dispCommState();
            refreshRecordingColors();
        }

        @Override
        public void onDevState(int place, PeerDevComm.PdcDevStatus status) {
            dispCommState();
            refreshRecordingColors();
        }

        @Override
        public void onMsg(int place, String msg) {
            if (msg == null || mFileQueue.handleMsg(place, msg))
                return;
            if (RecordingManifest.onWatchAnswer(mLinks.letter(place), msg))
                refreshRecordingColors();
            mAnswerFrom = mLinks.letter(place) + ": ";
            try {
                receivePeerMsg(msg);
            } finally {
                mAnswerFrom = "";
            }
        }

        @Override
        public void onData(int place, byte[] data, int len) {
            mFileQueue.handleData(place, data, len);
        }
    };

    private final SensorFileQueue.Callback mFileQueueCallback = new SensorFileQueue.Callback() {
        @Override
        public void onProgress(final String fileName, final int bytes, final int length) {
            runOnUiThread(new Runnable() {
                public void run() {
                    if (mHud != null)
                        mHud.setLabel("Reading " + fileName + " " + (length > 0 ? (100L * bytes / length) : 100) + " %");
                }
            });
        }

        @Override
        public void onSkipped(String fileName, String reason) {
            showSensorAnswer(fileName + ": " + reason);
        }

        @Override
        public void onFinished(final String root) {
            runOnUiThread(new Runnable() {
                public void run() {
                    if (mHud != null)
                        mHud.dismiss();
                    refreshRecordingColors();
                    playbackWithChoice(root);
                }
            });
        }
    };

    /** The colors of the recordings' names checked again; the list is redrawn if one changed. */
    private void refreshRecordingColors() {
        if (mFileListAdapter != null)
            mFileListAdapter.refreshColors();
    }

    /** A long press on a Bluetooth square or its name ends the link of that place after a Yes/No question. */
    private void setUpPlaceViews() {
        View[][] views = {{mPeerDevStatusIcon, mPeerDevNameView}, {mPeerDevStatusIcon2, mPeerDevNameView2}};
        for (int i = 0; i < views.length; i++) {
            final int place = i;
            for (View v : views[i]) {
                if (v == null) continue;
                v.setOnLongClickListener(new View.OnLongClickListener() {
                    @Override
                    public boolean onLongClick(View view) {
                        confirmEndLink(place);
                        return true;
                    }
                });
            }
        }
    }

    private void confirmEndLink(final int place) {
        if (mLinks.isEmpty(place))
            return;
        String name = mLinks.name(place);
        new AlertDialog.Builder(MainActivity.this)
                .setTitle("End the link to " + ((name != null) ? name : mLinks.address(place)) + "?")
                .setPositiveButton(android.R.string.yes, new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface dialog, int which) {
                        mFileQueue.linkEnded(place);
                        mLinks.end(place);
                        dispCommState();
                    }
                })
                .setNegativeButton(android.R.string.no, null)
                .show();
    }

    /** The name of a watch in the list of sensor devices, else the name the phone reports, else null. */
    private String deviceName(String address) {
        try {
            SharedPreferences settings = BaseApp.getContext().getSharedPreferences(Constants.APP_PREFS, 0);
            String addr = SensorDeviceList.normalize(address);
            for (SensorDeviceList.Device d : new SensorDeviceList(settings).devices())
                if (d.address.equals(addr))
                    return d.name;
            return BluetoothAdapter.getDefaultAdapter().getRemoteDevice(addr).getName();
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * The row of one place: name with version; Bluetooth square (green: the watch answers);
     * swimmer square (green: it collects data; red: it answers and does not; yellow: no answer).
     * Call on the UI thread.
     */
    private void showPlace(int place, boolean available) {
        View icon = (place == 0) ? mPeerDevStatusIcon : mPeerDevStatusIcon2;
        TextView name = (place == 0) ? mPeerDevNameView : mPeerDevNameView2;
        View capture = (place == 0) ? mSensorCaptureStatusIcon : mSensorCaptureStatusIcon2;
        if (icon != null)
            icon.setBackgroundColor(available ? Color.GREEN : Color.RED);
        if (name != null)
            name.setText(mLinks.label(place));
        if (capture != null)
            capture.setBackgroundColor(!available ? Color.YELLOW : (mLinks.isRecording(place) ? Color.GREEN : Color.RED));
    }

    /** The rows of both places and the buttons. Call on the UI thread. */
    private void showPlaces() {
        for (int p = 0; p < SensorLinks.PLACES; p++)
            showPlace(p, mLinks.isAvailable(p));
        boolean recording = mLinks.anyRecording();
        int available = mLinks.availableCount();
        if (mStopSensorButton != null)
            mStopSensorButton.setVisible(recording);
        if (mBtActionButton != null)
            mBtActionButton.setVisible(available < SensorLinks.PLACES);
        if (mSensorSettingsButton != null)
            mSensorSettingsButton.setVisible(available > 0 && !recording);
    }

    /** Plays a recording with its sensor file; with two files, the letter is chosen first. */
    private void playbackWithChoice(final String root) {
        final List<String> files = SensorFileQueue.filesOnPhone(root);
        if (files.isEmpty()) {
            String why = mLinks.anyRecording() ? "Sensor Device Active."
                    : (mLinks.availableCount() == 0 ? "Sensor Device Not Connected." : "No sensor data file for " + root);
            Toast.makeText(MainActivity.this, why, Toast.LENGTH_LONG).show();
            return;
        }
        if (files.size() == 1) {
            playFile(root, files.get(0));
            return;
        }
        final String[] items = new String[files.size()];
        for (int i = 0; i < items.length; i++) {
            String f = files.get(i);
            items[i] = f.startsWith(root + "_") ? f.substring(root.length() + 1, f.length() - 4) : f;
        }
        new AlertDialog.Builder(MainActivity.this)
                .setTitle("Sensor data file")
                .setItems(items, new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface dialog, int which) {
                        playFile(root, files.get(which));
                    }
                })
                .show();
    }

    private void playFile(String root, String csv) {
        mFileNameRoot = root;
        mPlaybackCsv = csv;
        doLaunchPlaybackActivity();
    }


    private void setSensorDevHeading()
    {
        final SensorCaptureSettings scs = new SensorCaptureSettings();

        AlertDialog.Builder builder = new AlertDialog.Builder(MainActivity.this);
        final EditText input = new EditText(MainActivity.this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setRawInputType(Configuration.KEYBOARD_12KEY);
        input.setText(String.format("%d", scs.getHeadingSetting()));
        builder.setView(input);
        builder.setTitle("Set Pool Heading");
        builder.setMessage("0 to 359")
                .setPositiveButton("OK", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface dialog, int which) {
                        scs.setHeadingSetting(Integer.parseInt(input.getText().toString()));
                        if (mIsVideoDevice)
                            mLinks.sendToAvailable(Constants.SET_SENSOR_DEV_HEADING + ":" + scs.getHeadingSetting());
                    }
                })
                .setNegativeButton("CANCEL", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface dialog, int which) {
                    }
                })
                .setIcon(android.R.drawable.ic_dialog_alert)
                .show();
    }
}
