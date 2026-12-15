package com.natatometry;

import android.bluetooth.BluetoothAdapter;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.view.View;

/** MainActivity, part 10 of 14 (code moved from MainActivity.java on 2026-12-15, not changed): receivePeerData,
 * notifyData, doStopSensorCollection, notifyCommStateChange, showPeerDevName, rememberConnectedSensorDevice.
 */
public abstract class MainActivityPart10 extends MainActivityPart09 {
    abstract void doPlayback(String fileNameRoot);  // implemented in a later part
    abstract void setDataCollectState(boolean state);  // implemented in a later part

    @Override
    public void receivePeerData(byte[] data, int len) {
        try {
            // Only the bytes that belong to the file are written. Bytes that arrive behind the
            // announced length (a heartbeat reply sent right after the file) are left out.
            int remaining = mSensorFileRetrieveLen - mSensorFileRetrieveBytes;
            int toWrite = Math.min(len, Math.max(remaining, 0));
            mRcvSensorFileStream.write(data, 0, toWrite);

            mSensorFileRetrieveBytes += toWrite;

            MainActivityPart10.this.runOnUiThread(new Runnable() {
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
                PeerDevComm.instance().startHeartbeatListener(MainActivityPart10.this);

                mRcvSensorFileStream.close();
                doPlayback(mActiveSensorFileRetrieve);
            }
        } catch (Exception ex) {
            mLog.error(ex);
        }

    }

    public void notifyData(final float gx, final float gy, final float gz, final float mx, final float my, final float mz, final float lax, final float lay, final float laz, final float P) {
    }

    void doStopSensorCollection() {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                setDataCollectState(false);
                mDataCollSvc.stopCollection();
                mSensorStopButton.setVisibility(View.INVISIBLE);
                mSensorCaptureStatusIcon.setBackgroundColor(Color.RED);
                PeerDevComm.instance().startHeartbeatListener(MainActivityPart10.this);
           }
        });
    }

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
    void showPeerDevName(boolean connected) {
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
    void rememberConnectedSensorDevice() {
        SharedPreferences settings = BaseApp.getContext().getSharedPreferences(Constants.APP_PREFS, 0);
        rememberConnectedSensorDevice(settings.getString(APP_PREF_BT_DEV_ADDR, ""));
    }

    void rememberConnectedSensorDevice(String address) {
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
}
