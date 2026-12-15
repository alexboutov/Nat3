package com.natatometry;

import android.graphics.Color;
import com.kaopiz.kprogresshud.KProgressHUD;
import java.io.File;
import java.io.FileInputStream;

/** MainActivity, part 8 of 14 (code moved from MainActivity.java on 2026-12-15, not changed): dispCommState,
 * receivePeerMsg.
 */
public abstract class MainActivityPart08 extends MainActivityPart07 {
    abstract void showPeerDevName(boolean connected);  // implemented in a later part
    abstract void receivePeerMsg2(String[] parts, String cmd);  // implemented in a later part

    void dispCommState()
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
                MainActivityPart08.this.runOnUiThread(new Runnable() {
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
                MainActivityPart08.this.runOnUiThread(new Runnable() {
                    public void run() {
                        mHud = KProgressHUD.create(MainActivityPart08.this)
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
        } else {
            receivePeerMsg2(parts, cmd);
        }
    }
}
