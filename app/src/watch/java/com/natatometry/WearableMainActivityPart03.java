package com.natatometry;

import android.os.SystemClock;
import android.view.WindowManager;
import com.natatometry.sensorcapture.SensorCaptureSettings;
import com.natatometry.utils.DirectoryDelete;
import java.io.File;
import java.io.FileInputStream;

/** WearableMainActivity, part 3 of 4 (code moved from WearableMainActivity.java on 2026-12-15, not changed):
 * dispCommState, notifyPeerDevStateChange, receivePeerMsg, receivePeerData, setDataCollectState.
 */
public abstract class WearableMainActivityPart03 extends WearableMainActivityPart02 {
    abstract void doStopSensorCollection();  // implemented in a later part

    void dispCommState() {
        PeerDevComm.PdcCommStatus commStatus = PeerDevComm.instance().getCommStatus();

        if (commStatus == PeerDevComm.PdcCommStatus.COMM_CONNECTED) {
            mCommCheckbox.setChecked(true);
        } else {
            mCommCheckbox.setChecked(false);
        }

//        PeerDevComm.PdcDevStatus peerDevState = PeerDevComm.instance().getPeerDevStatus();
//
//        if ((peerDevState == null) || (peerDevState == PeerDevComm.PdcDevStatus.DEV_NOT_AVAIL)) {
//            mCommCheckbox.setChecked(false);
//        } else {
//            mCommCheckbox.setChecked(true);
//        }
    }

    @Override
    public void notifyPeerDevStateChange(PeerDevComm.PdcDevStatus peerDevState) {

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
                WearableMainActivityPart03.this.runOnUiThread(new Runnable() {
                    public void run() {
//                        mHud = KProgressHUD.create(WearableMainActivityPart03.this)
//                                .setStyle(KProgressHUD.Style.SPIN_INDETERMINATE)
//                                .setLabel("Sending Sensor Data File...")
//                                .setCancellable(true)
//                                .setAnimationSpeed(2)
//                                .setDimAmount(0.5f)
//                                .show();

                        long fileLen = srcFile.length();
                        // Keep the watch awake while the file is sent: with the screen off the
                        // send stopped at 51 % on 2026-12-09 (plan of the transfer fix).
                        long sendStartMs = SystemClock.elapsedRealtime();
                        mWakeLock.acquire(10 * 60 * 1000L);
                        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                        mLog.info("Sending file " + srcFile.getName() + ": " + fileLen + " bytes");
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

//                            mHud.dismiss();
                            mLog.info("Sent file " + srcFile.getName() + ": " + numBytesSent + " bytes in "
                                    + (SystemClock.elapsedRealtime() - sendStartMs) + " ms");
                        } catch (Exception ex) {
                            ex.printStackTrace();
                            mLog.error("Exception: ", ex);
                        } finally {
                            if (mWakeLock.isHeld())
                                mWakeLock.release();
                            if (!(sGuard != null && SwimGuard.locked))
                                getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                        }
                    }
                });

            } else {
                PeerDevComm.instance().sendMsg(Constants.READ_FILE_ERROR_NOT_EXIST);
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
        } else if (cmd.equals(Constants.START_SENSORS_CMD)) {
            setDataCollectState(true);
            PeerDevComm.instance().sendMsg(Constants.START_SENSORS_ACK);
            runOnUiThread(new Runnable() {
                public void run() {
                    // Every recording started by the video device is locked and has an end: its
                    // own duration, or TMAX_MS for Manual (duration 0) and for anything longer.
                    mRecordingKind = (mDuration == 0) ? KIND_MANUAL : KIND_TIMED;
                    int lockedMs = (mDuration == 0 || mDuration > TMAX_MS) ? TMAX_MS : mDuration;
                    mEndAtMs = SystemClock.elapsedRealtime() + lockedMs;
                    getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                    sGuard.start(lockedMs);
                    mSensorStopButton.setEnabled(false);
                    mMainHandler.removeCallbacks(mEndRunnable);
                    mMainHandler.postDelayed(mEndRunnable, lockedMs);
                    mSensorStartButton.setEnabled(false);
                    mDataCollSvc.startCollection(Constants.DATA_DIR + "/" + mSensorDataFileName, true);
                    mSensorStartedCheckbox.setChecked(true);
                }
            });
        } else if (cmd.equals(Constants.SENSOR_DEV_CHECK)){
            PeerDevComm.instance().sendMsg(Constants.SENSOR_DEV_CHECK_RESP);
        } else if (cmd.equals(Constants.SENSOR_CAPTURE_STOP_CMD)){
            doStopSensorCollection();
            PeerDevComm.instance().sendMsg(Constants.SENSOR_CAPTURE_STOP_RESP);
        } else if  (cmd.contains(Constants.RETRIEVE_SENSOR_FILE_CMD)) {
            PeerDevComm.instance().sendMsg(Constants.READ_FILE_ERROR_BUSY);
        } else if (cmd.equals(Constants.DEL_SENSOR_DATA)) {
            mLog.debug("Deleting sensor data");
            DirectoryDelete.deleteDirectoryFiles(Constants.DATA_DIR);
        } else if (cmd.equals(Constants.SET_SENSOR_DEV_HEADING)) {
            if (parts.length > 1) {
                int heading = Integer.parseInt(parts[1]);
                SensorCaptureSettings scs = new SensorCaptureSettings();
                scs.setHeadingSetting(heading);
                mLog.debug("Setting heading: " + heading);
            }
        }    }

    @Override
    public void receivePeerData(byte[] data, int len) {

    }

    void setDataCollectState(boolean state) {
        mDataCollectionActive = state;
        PeerDevComm.instance().notifySensorStateChange(mDataCollectionActive);
    }
}
