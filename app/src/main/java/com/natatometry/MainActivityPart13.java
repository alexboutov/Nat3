package com.natatometry;

import android.app.AlertDialog;
import android.bluetooth.BluetoothAdapter;
import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.os.Build;
import android.view.View;
import com.natatometry.utils.DirectoryDelete;

/** MainActivity, part 13 of 14 (code moved from MainActivity.java on 2026-12-15, not changed):
 * deleteAllSensorData, refreshRecordingColors, setUpPlaceViews, confirmEndLink, deviceName.
 */
public abstract class MainActivityPart13 extends MainActivityPart12 {

    void deleteAllSensorData()
    {
        AlertDialog.Builder builder;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            builder = new AlertDialog.Builder(MainActivityPart13.this, android.R.style.Theme_Material_Dialog_Alert);
        } else {
            builder = new AlertDialog.Builder(MainActivityPart13.this);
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

    /** The colors of the recordings' names checked again; the list is redrawn if one changed. */
    void refreshRecordingColors() {
        if (mFileListAdapter != null)
            mFileListAdapter.refreshColors();
    }

    /** A long press on a Bluetooth square or its name ends the link of that place after a Yes/No question. */
    void setUpPlaceViews() {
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

    void confirmEndLink(final int place) {
        if (mLinks.isEmpty(place))
            return;
        String name = mLinks.name(place);
        new AlertDialog.Builder(MainActivityPart13.this)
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
    String deviceName(String address) {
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
}
