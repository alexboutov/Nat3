package com.natatometry;

import android.graphics.Color;
import android.os.Handler;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.Toast;
import com.kaopiz.kprogresshud.KProgressHUD;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;

/** MainActivity, part 9 of 14 (code moved from MainActivity.java on 2026-12-15, not changed): receivePeerMsg2,
 * showSensorAnswer.
 */
public abstract class MainActivityPart09 extends MainActivityPart08 {
    abstract void setDataCollectState(boolean state);  // implemented in a later part
    abstract void doStopSensorCollection();  // implemented in a later part

    /** receivePeerMsg, continued: the commands after RETRIEVE_SENSOR_FILE_CMD. Moved here on 2026-12-15. */
    void receivePeerMsg2(final String[] parts, String cmd) {
        if (cmd.equals(Constants.READ_FILE_ERROR_NOT_EXIST)) {
            if (mHud != null)
                mHud.dismiss();

            MainActivityPart09.this.runOnUiThread(new Runnable() {
                public void run() {
                    ImageView imageView = new ImageView(MainActivityPart09.this);
                    imageView.setBackgroundResource(R.drawable.ic_error_icon);
                    mHud = KProgressHUD.create(MainActivityPart09.this)
                            .setCustomView(imageView)
                            .setLabel("Couldn't read sensor file")
                            .setDetailsLabel("File doesn't exist")
                            .setCancellable(true)
                            .show();
                }
            });
        }  else if (cmd.equals(Constants.READ_FILE_ERROR_BUSY)) {
            if (mHud != null)
                mHud.dismiss();

            MainActivityPart09.this.runOnUiThread(new Runnable() {
                public void run() {
                    ImageView imageView = new ImageView(MainActivityPart09.this);
                    imageView.setBackgroundResource(R.drawable.ic_error_icon);
                    mHud = KProgressHUD.create(MainActivityPart09.this)
                            .setCustomView(imageView)
                            .setLabel("Couldn't read sensor file")
                            .setDetailsLabel("Sensor data capture active")
                            .setCancellable(true)
                            .show();
                }
            });
        }  else if (cmd.equals(Constants.READ_FILE_ACK)) {
            mSensorFileRetrieveLen = Integer.parseInt(parts[1]);
            mSensorFileRetrieveBytes = 0;

            //sensor device will send file, need to prepare to receive it
            PeerDevComm.instance().stopHeartbeat();
            PeerDevComm.instance().setPeerCommMode(PeerDevComm.PdcMode.DATA_MODE);

            if (mHud != null)
                mHud.dismiss();
            MainActivityPart09.this.runOnUiThread(new Runnable() {
                public void run() {
                    mHud = KProgressHUD.create(MainActivityPart09.this)
                            .setStyle(KProgressHUD.Style.ANNULAR_DETERMINATE)
                            .setLabel("Reading Sensor Data File...")
                            .setCancellable(true)
                            .setMaxProgress(mSensorFileRetrieveLen)
                            .setDimAmount(0.5f)
                            .show();
                }
            });

            try {
                mRcvSensorFileStream = new FileOutputStream(new File(Constants.DATA_DIR + "/" + mActiveSensorFileRetrieve + ".csv"));
            } catch (IOException e) {
                mLog.error("Exception opening sensor data file", e);
                e.printStackTrace();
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
        } else if (cmd.equals(Constants.SENSOR_DEV_CHECK_RESP)){
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    Toast myToast = Toast.makeText(MainActivityPart09.this, "Sensor Device Available!", Toast.LENGTH_LONG);
                    myToast.setGravity(Gravity.CENTER, 0, 0);
                    myToast.show();
                }
            });
        }  else if (cmd.equals(Constants.SENSOR_CAPTURE_STOP_RESP)){
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    Toast myToast = Toast.makeText(MainActivityPart09.this, "Sensor Capture Stopped", Toast.LENGTH_LONG);
                    myToast.setGravity(Gravity.CENTER, 0, 0);
                    myToast.show();
                    mSensorCaptureStatusIcon.setBackgroundColor(Color.RED);
                }
            });
        } else if (cmd.equals(Constants.SENSOR_FILE_READY)) {
            // from the watch, after the connection was established: a Manual recording was ended
            String name = (parts.length > 1) ? parts[1] : "";
            if (name.endsWith(".csv"))
                name = name.substring(0, name.length() - 4);
            showSensorAnswer("New data file " + name + " is ready");
        } else if (cmd.equals(Constants.NO_SENSOR_CAPTURE)) {
            showSensorAnswer("No data collection was in progress");
        } else if (cmd.equals(Constants.SENSOR_CAPTURE_TIMED)) {
            showSensorAnswer("Timed recording in progress, " + ((parts.length > 1) ? parts[1] : "?") + " s left");
        } else if (cmd.equals(Constants.START_SENSORS_CMD)) {
            setDataCollectState(true);
            PeerDevComm.instance().sendMsg(Constants.START_SENSORS_ACK);
            runOnUiThread(new Runnable() {
                public void run() {
                    if (mDuration != 0) {
                        mSensorStopButton.setVisibility(View.INVISIBLE);
                        Handler handler = new Handler();
                        Runnable runnable = new Runnable(){
                            public void run() {
                                doStopSensorCollection();
                            }
                        };
                        handler.postDelayed(runnable, mDuration);
                    } else {
                        mSensorStopButton.setVisibility(View.VISIBLE);
                    }
                    mDataCollSvc.startCollection(Constants.DATA_DIR + "/" + mSensorDataFileName, false);
                    mSensorCaptureStatusIcon.setBackgroundColor(Color.GREEN);
                }
            });
        } else if (cmd.equals(Constants.SENSOR_DEV_CHECK)){
            PeerDevComm.instance().sendMsg(Constants.SENSOR_DEV_CHECK_RESP);
        } else if (cmd.equals(Constants.SENSOR_CAPTURE_STOP_CMD)){
            doStopSensorCollection();
            PeerDevComm.instance().sendMsg(Constants.SENSOR_CAPTURE_STOP_RESP);
        } else if (cmd.contains(Constants.RETRIEVE_SENSOR_FILE_CMD)) {
            PeerDevComm.instance().sendMsg(Constants.READ_FILE_ERROR_BUSY);
        }
    }

    /** Shows for a few seconds what the sensor device answered when the connection was established. */
    void showSensorAnswer(String answer) {
        final String text = mAnswerFrom + answer;
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                Toast myToast = Toast.makeText(MainActivityPart09.this, text, Toast.LENGTH_LONG);
                myToast.setGravity(Gravity.CENTER, 0, 0);
                myToast.show();
            }
        });
    }
}
