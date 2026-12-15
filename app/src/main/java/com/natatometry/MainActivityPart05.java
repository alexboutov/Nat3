package com.natatometry;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.os.Build;
import android.view.View;
import android.widget.AdapterView;
import android.widget.EditText;
import android.widget.Toast;
import com.baoyz.swipemenulistview.SwipeMenu;
import com.baoyz.swipemenulistview.SwipeMenuListView;
import com.kaopiz.kprogresshud.KProgressHUD;
import java.io.File;

/** MainActivity, part 5 of 14 (code moved from MainActivity.java on 2026-12-15, not changed):
 * onCreateListMenuClick, onCreateListItemClick.
 * Added after the split, on 2026-12-15: Delete also deletes the (H+W)/2 file (PairAverage.delete).
 */
public abstract class MainActivityPart05 extends MainActivityPart04 {
    abstract boolean getFileNames();  // implemented in a later part

    /** onCreate, continued (video device): Rename and Delete in the swipe menu of a recording. Moved here on 2026-12-15. */
    void onCreateListMenuClick(SwipeMenuListView listView) {
        listView.setOnMenuItemClickListener(new SwipeMenuListView.OnMenuItemClickListener() {
            @Override
            public boolean onMenuItemClick(int position, SwipeMenu menu, int index) {
                AlertDialog.Builder builder;
                switch (index) {
                    case 0:
                        // rename
//                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
//                                    builder = new AlertDialog.Builder(MainActivityPart05.this, android.R.style.Theme_Material_Dialog_Alert);
//                                } else {
                            builder = new AlertDialog.Builder(MainActivityPart05.this);
//                                }
                        final EditText edittext = new EditText(MainActivityPart05.this);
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
//                                FragmentManager fm = MainActivityPart05.this.getSupportFragmentManager();
//                                pbInput.show(fm, "tag");
//                                break;

                    case 1:
                        // delete
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                            builder = new AlertDialog.Builder(MainActivityPart05.this, android.R.style.Theme_Material_Dialog_Alert);
                        } else {
                            builder = new AlertDialog.Builder(MainActivityPart05.this);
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
                                        PairAverage.delete(fileNameRoot);   // <root>_HW.csv, its export and settings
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
    }

    /** onCreate, continued (video device): a tap on a recording. Moved here on 2026-12-15. */
    void onCreateListItemClick(SwipeMenuListView listView) {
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
                    Toast.makeText(MainActivityPart05.this, "Reading a sensor data file", Toast.LENGTH_SHORT).show();
                } else if (mFileQueue.start(fileNameRoot, mFileQueueCallback)) {
                    mHud = KProgressHUD.create(MainActivityPart05.this)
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
}
