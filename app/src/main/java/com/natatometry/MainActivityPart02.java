package com.natatometry;

import android.content.ComponentName;
import android.content.ServiceConnection;
import android.graphics.Color;
import android.os.IBinder;
import android.view.View;
import android.widget.TextView;
import com.natatometry.sensorcapture.NataDataCollectService;

/** MainActivity, part 2 of 14 (code moved from MainActivity.java on 2026-12-15, not changed): the fields,
 * showPlace, showPlaces.
 */
public abstract class MainActivityPart02 extends MainActivityPart01 {
    abstract void rememberConnectedSensorDevice(String address);  // implemented in a later part
    abstract void dispCommState();  // implemented in a later part
    abstract void refreshRecordingColors();  // implemented in a later part
    abstract void showSensorAnswer(String answer);  // implemented in a later part
    abstract void playbackWithChoice(String root);  // implemented in a later part

    /** Defines callbacks for service binding, passed to bindService() */
    ServiceConnection myNatCollConnection = new ServiceConnection()
    {
        public void onServiceConnected(ComponentName className, IBinder binder)
        {
            mDataCollSvc = ((NataDataCollectService.LocalBinder) binder).getService();
            mDataCollSvc.setListener(MainActivityPart02.this);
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

    /* ---------- Video device: two places for a sensor watch (plan of 2026-12-09) ---------- */

    /** Events of the watches, by place (SensorLinks). */
    final SensorLinks.Listener mLinksListener = new SensorLinks.Listener() {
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

    final SensorFileQueue.Callback mFileQueueCallback = new SensorFileQueue.Callback() {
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

    /**
     * The row of one place: name with version; Bluetooth square (green: the watch answers);
     * swimmer square (green: it collects data; red: it answers and does not; yellow: no answer).
     * Call on the UI thread.
     */
    void showPlace(int place, boolean available) {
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
    void showPlaces() {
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
}
