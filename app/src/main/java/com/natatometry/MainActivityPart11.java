package com.natatometry;

import android.graphics.Color;
import android.os.Build;
import androidx.annotation.RequiresApi;
import org.apache.commons.io.FilenameUtils;
import java.io.File;

/** MainActivity, part 11 of 14 (code moved from MainActivity.java on 2026-12-15, not changed):
 * notifyPeerDevStateChange, doPlayback, getFileNames, setDataCollectState.
 */
public abstract class MainActivityPart11 extends MainActivityPart10 {

    @Override
    public void notifyPeerDevStateChange(PeerDevComm.PdcDevStatus peerDevState) {
        if (peerDevState != null && peerDevState != PeerDevComm.PdcDevStatus.DEV_NOT_AVAIL)
            rememberConnectedSensorDevice();
        MainActivityPart11.this.runOnUiThread(new Runnable() {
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

    void doPlayback(String fileNameRoot) {
        mPlaybackCsv = null;
        mFileNameRoot = fileNameRoot;
//        String sensorDataFile = String.format("%s.csv", mFileNameRoot);
//        SwimSession swimSession = new SwimSession(sensorDataFile);
//        if (!swimSession.isValidParams()) {
//            mLaunchPlaybackAcvitity = true;
//            PlaybackInputDialog pbInput = new PlaybackInputDialog();
//            FragmentManager fm = MainActivityPart11.this.getSupportFragmentManager();
//            pbInput.show(fm, "tag");
//        } else {
            doLaunchPlaybackActivity();
//        }
    }

    @RequiresApi(api = Build.VERSION_CODES.N)
    boolean getFileNames() {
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

    void setDataCollectState(boolean state) {
        mDataCollectionActive = state;
        PeerDevComm.instance().notifySensorStateChange(mDataCollectionActive);
    }
}
