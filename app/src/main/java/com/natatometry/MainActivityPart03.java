package com.natatometry;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import androidx.annotation.NonNull;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.widget.PopupMenu;
import android.widget.Toast;
import com.kaopiz.kprogresshud.KProgressHUD;
import com.natatometry.utils.DirectoryDelete;
import com.natatometry.videocapture.VideoRecorderActivity;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;

/** MainActivity, part 3 of 14 (code moved from MainActivity.java on 2026-12-15, not changed):
 * onCreateVideoScreen.
 */
public abstract class MainActivityPart03 extends MainActivityPart02 {
    abstract void setUpPlaceViews();  // implemented in a later part
    abstract boolean getFileNames();  // implemented in a later part
    abstract String deviceName(String address);  // implemented in a later part

    /** onCreate, continued (video device): title, sensor table, bottom navigation. Moved here on 2026-12-15. */
    void onCreateVideoScreen() {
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

                            AlertDialog.Builder builder = new AlertDialog.Builder(MainActivityPart03.this);
                            builder.setTitle("Select Record Duration");
                            builder.setItems(durationOptions, new DialogInterface.OnClickListener() {
                                @Override
                                public void onClick(DialogInterface dialog, int which) {
                                    String fileNameRoot = new SimpleDateFormat("yyMMdd_HHmmss").format(new Date());
                                    // To every available watch, each with its own file <root>_<letter>.csv
                                    mLinks.sendRecord(fileNameRoot, DURATION_LENGTH[which]);

                                    Intent myIntent = new Intent(MainActivityPart03.this, VideoRecorderActivity.class);
                                    myIntent.putExtra(VideoRecorderActivity.VIDEO_FILENAME_EXTRA, fileNameRoot + ".mp4");
                                    // A timed recording's video stops by itself at the end of its duration
                                    myIntent.putExtra(VideoRecorderActivity.DURATION_MS_EXTRA, DURATION_LENGTH[which]);
                                    MainActivityPart03.this.startActivity(myIntent);
                                }
                            });
                            builder.show();

                        } else if (mLinks.availableCount() == 0) {
                            Toast.makeText(MainActivityPart03.this, "Not Connected to Sensor Device", Toast.LENGTH_LONG).show();
                        } else if (mLinks.anyRecording()) {
                            Toast.makeText(MainActivityPart03.this, "Sensor Device Capture Active", Toast.LENGTH_LONG).show();
                        }
                        return true;
                    case R.id.action_delete_all:
                        AlertDialog.Builder builder;
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                            builder = new AlertDialog.Builder(MainActivityPart03.this, android.R.style.Theme_Material_Dialog_Alert);
                        } else {
                            builder = new AlertDialog.Builder(MainActivityPart03.this);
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
                        SensorDeviceDialog.show(MainActivityPart03.this, new SensorDeviceList(settings),
                                new SensorDeviceDialog.Listener() {
                            @Override
                            public void onConnect(String btDevAddr) {
                                SharedPreferences.Editor editor = settings.edit();
                                editor.putString(APP_PREF_BT_DEV_ADDR, btDevAddr);
                                editor.commit();

                                // Into the watch's own place, else the first free place (SensorLinks)
                                int place = mLinks.connect(MainActivityPart03.this, btDevAddr, deviceName(btDevAddr));
                                if (place >= 0) {
                                    mBtCommHud = KProgressHUD.create(MainActivityPart03.this)
                                            .setStyle(KProgressHUD.Style.SPIN_INDETERMINATE)
                                            .setLabel("Connecting Bluetooth...")
                                            .setCancellable(false)
                                            .setAnimationSpeed(2)
                                            .setDimAmount(0.5f)
                                            .show();
                                } else {
                                    Toast.makeText(MainActivityPart03.this, "Both places hold a watch: long press a PEER square to end one link", Toast.LENGTH_LONG).show();
                                }
                            }
                        });

                        return true;
                    case R.id.sensor_settings_action:
                            PopupMenu popup = new PopupMenu(MainActivityPart03.this, findViewById(R.id.sensor_settings_action));
                            popup.setOnMenuItemClickListener(MainActivityPart03.this);
                            MenuInflater inflater = popup.getMenuInflater();
                            inflater.inflate(R.menu.sensor_dev_settings_menu, popup.getMenu());
                            popup.show();
                        return true;
                }
                return false;
            }
        });
    }
}
