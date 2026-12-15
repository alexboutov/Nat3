package com.natatometry;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.text.InputType;
import android.widget.EditText;
import android.widget.Toast;
import com.baoyz.swipemenulistview.SwipeMenu;
import com.baoyz.swipemenulistview.SwipeMenuCreator;
import com.baoyz.swipemenulistview.SwipeMenuItem;
import com.baoyz.swipemenulistview.SwipeMenuListView;
import com.natatometry.sensorcapture.SensorCaptureSettings;
import com.natatometry.videoplayback.NatatometryVideoPlaybackActivity;
import com.sporttech.videosensorplayback.VideoPlaybackActivity;
import java.util.List;

/** MainActivity, part 4 of 14 (code moved from MainActivity.java on 2026-12-15, not changed): onCreateVideoList,
 * doLaunchPlaybackActivity, playbackWithChoice, playFile, setSensorDevHeading.
 * Added after the split, on 2026-12-15: the (H+W)/2 item of playbackWithChoice and playPairAverage (PairAverage).
 */
public abstract class MainActivityPart04 extends MainActivityPart03 {
    abstract boolean getFileNames();  // implemented in a later part
    abstract void onCreateListMenuClick(SwipeMenuListView listView);  // implemented in a later part
    abstract void onCreateListItemClick(SwipeMenuListView listView);  // implemented in a later part

    /** onCreate, continued (video device): the list of recordings. Moved here on 2026-12-15. */
    void onCreateVideoList() {
        if (getFileNames()) {
            // The recordings, each name in its color (RecordingListAdapter, plan of 2026-12-14)
            mFileListAdapter = new RecordingListAdapter(MainActivityPart04.this,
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
            onCreateListMenuClick(listView);

            // ListView Item Click Listener
            onCreateListItemClick(listView);
        }
    }

    static void doLaunchPlaybackActivity() {
        // Playback
        Intent myIntent = new Intent(mActivity, NatatometryVideoPlaybackActivity.class);
        myIntent.putExtra(VideoPlaybackActivity.VIDEO_PLAYBACK_PATH_EXTRA, Constants.DATA_DIR + "/" + mActivity.mFileNameRoot + ".mp4");
        String csv = (mActivity.mPlaybackCsv != null) ? mActivity.mPlaybackCsv : mActivity.mFileNameRoot + ".csv";
        myIntent.putExtra(VideoPlaybackActivity.DATA_PLAYBACK_PATH_EXTRA, Constants.DATA_DIR + "/" + csv);
        mActivity.startActivity(myIntent);
    }

    /** Plays a recording with its sensor file; with two files, the letter is chosen first. */
    void playbackWithChoice(final String root) {
        final List<String> files = SensorFileQueue.filesOnPhone(root);
        if (files.isEmpty()) {
            String why = mLinks.anyRecording() ? "Sensor Device Active."
                    : (mLinks.availableCount() == 0 ? "Sensor Device Not Connected." : "No sensor data file for " + root);
            Toast.makeText(MainActivityPart04.this, why, Toast.LENGTH_LONG).show();
            return;
        }
        if (files.size() == 1) {
            playFile(root, files.get(0));
            return;
        }
        // with both watches' files, (H+W)/2 is offered after the files (PairAverage, 2026-12-15)
        final boolean pair = PairAverage.possible(root);
        final String[] items = new String[files.size() + (pair ? 1 : 0)];
        for (int i = 0; i < files.size(); i++) {
            String f = files.get(i);
            items[i] = f.startsWith(root + "_") ? f.substring(root.length() + 1, f.length() - 4) : f;
        }
        if (pair)
            items[files.size()] = PairAverage.LABEL;
        new AlertDialog.Builder(MainActivityPart04.this)
                .setTitle("Sensor data file")
                .setItems(items, new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface dialog, int which) {
                        if (which < files.size())
                            playFile(root, files.get(which));
                        else
                            playPairAverage(root);
                    }
                })
                .show();
    }

    /** Plays (H+W)/2 of a recording; its file is made first when it is not up to date (PairAverage). */
    void playPairAverage(final String root) {
        if (!PairAverage.upToDate(root))
            Toast.makeText(MainActivityPart04.this, "Making " + PairAverage.LABEL + " of " + root, Toast.LENGTH_SHORT).show();
        PairAverage.make(root, new PairAverage.Done() {
            @Override
            public void made(String csv, String error) {
                if (csv != null)
                    playFile(root, csv);
                else
                    Toast.makeText(MainActivityPart04.this, PairAverage.LABEL + " not made: " + error, Toast.LENGTH_LONG).show();
            }
        });
    }

    void playFile(String root, String csv) {
        mFileNameRoot = root;
        mPlaybackCsv = csv;
        doLaunchPlaybackActivity();
    }


    void setSensorDevHeading()
    {
        final SensorCaptureSettings scs = new SensorCaptureSettings();

        AlertDialog.Builder builder = new AlertDialog.Builder(MainActivityPart04.this);
        final EditText input = new EditText(MainActivityPart04.this);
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
