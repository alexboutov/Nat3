package com.natatometry;

import android.view.WindowManager;
import android.widget.Toast;

/** WearableMainActivity, the last of 4 classes, each extending the one before: WearableMainActivityPart01 >
 * WearableMainActivityPart02 > WearableMainActivityPart03 > WearableMainActivity. Split on 2026-12-15 (code
 * moved, not changed). This part: doStopSensorCollection.
 */
public class WearableMainActivity extends WearableMainActivityPart03 {

    void doStopSensorCollection() {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                mSensorStartButton.setEnabled(true);
                mSensorStopButton.setEnabled(false);
                mSensorStartedCheckbox.setChecked(false);
                mMainHandler.removeCallbacks(mEndRunnable);
                mRecordingKind = KIND_NONE;
                setDataCollectState(false);
                mDataCollSvc.stopCollection();
                if (sGuard != null && SwimGuard.locked) {
                    sGuard.stop();
                    getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                    Toast.makeText(WearableMainActivity.this, sGuard.summary(), Toast.LENGTH_LONG).show();
                }
                PeerDevComm.instance().startHeartbeatListener(WearableMainActivity.this);
            }
        });
    }
}
