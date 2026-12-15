package com.natatometry.videocapture;

import android.os.Bundle;
import android.os.SystemClock;
import androidx.annotation.StringRes;
import android.view.Gravity;
import android.view.TextureView;
import android.view.View;
import android.widget.Button;
import android.widget.Chronometer;
import android.widget.Toast;
import com.agik.swipe_button.Controller.OnSwipeCompleteListener;
import com.agik.swipe_button.View.Swipe_Button_View;
import com.natatometry.Constants;
import com.natatometry.PeerDevComm;
import com.natatometry.R;
import com.natatometry.RecordingManifest;
import com.natatometry.SensorLinks;
import java.util.ArrayList;
import java.util.List;

/** VideoRecorderActivity, part 2 of 4 (code moved from VideoRecorderActivity.java on 2026-12-15, not changed):
 * onCreate, onResume, onPause, onBackPressed, receivePeerMsg, receivePeerData, getCameraFacing, setCameraFacing,
 * setRationaleMessage.
 */
public abstract class VideoRecorderActivityPart02 extends VideoRecorderActivityPart01 {
    public abstract void startRecordingVideo();  // implemented in a later part
    abstract void stopAndClose();  // implemented in a later part
    abstract void startBackgroundThread();  // implemented in a later part
    abstract void openCamera(int width, int height);  // implemented in a later part
    abstract void stopRecordingVideo(boolean kill);  // implemented in a later part
    abstract void closeCamera();  // implemented in a later part
    abstract void stopBackgroundThread();  // implemented in a later part

    @Override
    protected void onCreate(Bundle savedInstanceState)
    {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.video_recorder_activity);

        mCameraLayout = (TextureView) findViewById(R.id.video_recorder_texture);
        mCamera2Listener = this;
        mSensorDevStartedText = findViewById(R.id.sd_started_text);

        mStartRecordButton = (Button) findViewById(R.id.start_video_rec_button);
        mStartRecordButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                /* START recording */
                mRecordingState = RecordingState.RECORDING;

                startRecordingVideo();
                if (mDurationMs > 0)
                    mTimedStopHandler.postDelayed(mTimedStop, mDurationMs);
                mStartRecordButton.setVisibility(View.GONE);
                mStopRecordButton.setVisibility(View.VISIBLE);

                /* send start message to every available watch, one after the other (plan of 2026-12-09);
                   the time of each send goes into the log, for the offset between the watches' files */
                SensorLinks links = SensorLinks.get();
                List<String> started = new ArrayList<String>();
                for (int p = 0; p < SensorLinks.PLACES; p++) {
                    if (!links.isArmed(p)) continue;
                    links.pdc(p).sendMsg(Constants.START_SENSORS_CMD);
                    mLog.info("START_SENSORS_CMD to " + links.letter(p) + " " + links.address(p)
                            + " at elapsedRealtime " + SystemClock.elapsedRealtime() + " ms");
                    started.add(links.letter(p));
                }
                /* the record of the expected watch files, written after the sends (list colors, plan of 2026-12-14) */
                for (String letter : started)
                    RecordingManifest.begin(RecordingManifest.rootOf(mVideoFileName), letter, mDurationMs);

                mStopWatch.setBase(SystemClock.elapsedRealtime());
                mStopWatch.start();
            }
        });

        /* swipe button: https://github.com/gratusik/AGIKSwipeButton?utm_source=android-arsenal.com&utm_medium=referral&utm_campaign=7213 */
        mStopRecordButton = (Swipe_Button_View) findViewById(R.id.stop_video_rec_button);
        mStopRecordButton.setOnSwipeCompleteListener_forward_reverse(new OnSwipeCompleteListener() {
            @Override
            public void onSwipe_Forward(Swipe_Button_View swipeView) {
                stopAndClose();
            }
            @Override
            public void onSwipe_Reverse(Swipe_Button_View swipeView) {
                //inactive function
            }
        });

        mStopWatch = (Chronometer) findViewById(R.id.stopwatch);
        mStopWatch.setFormat("HH:MM:SS");
        mStopWatch.setText("00:00:00");
        mStopWatch.setOnChronometerTickListener(new Chronometer.OnChronometerTickListener(){
            @Override
            public void onChronometerTick(Chronometer cArg) {
                long time = SystemClock.elapsedRealtime() - cArg.getBase();
                int h   = (int)(time /3600000);
                int m = (int)(time - h*3600000)/60000;
                int s= (int)(time - h*3600000- m*60000)/1000 ;
                cArg.setText(String.format("%02d:%02d:%02d", h, m, s ));
            }
        });

        mVideoFileName = getIntent().getStringExtra(VIDEO_FILENAME_EXTRA);
        mDurationMs = getIntent().getIntExtra(DURATION_MS_EXTRA, 0);
    }

    @Override
    public void onResume() {
        super.onResume();
        startBackgroundThread();
        if (mCameraLayout.isAvailable()) {
            openCamera(mCameraLayout.getWidth(), mCameraLayout.getHeight());
        } else {
            mCameraLayout.setSurfaceTextureListener(mSurfaceTextureListener);
        }
        // The answers of the watches (START_SENSORS_ACK) come here while this screen is in front.
        SensorLinks.get().setListener(new SensorLinks.Listener() {
            @Override public void onCommState(int place, PeerDevComm.PdcCommStatus status) { }
            @Override public void onDevState(int place, PeerDevComm.PdcDevStatus status) { }
            @Override public void onMsg(int place, String msg) {
                if (msg != null) receivePeerMsg(msg);
            }
            @Override public void onData(int place, byte[] data, int len) { }
        });
    }

    @Override
    public void onPause() {
        mTimedStopHandler.removeCallbacks(mTimedStop);
        if (mRecordingState == RecordingState.RECORDING) {
            stopRecordingVideo(true);
        } else {
            mMediaRecorder = null;
            closeCamera();
        }
        stopBackgroundThread();
        super.onPause();
    }

    @Override
    public void onBackPressed() {
        if (mRecordingState != RecordingState.RECORDING) {
            if (mCurrentFile != null) {
                if (mCurrentFile.length() == 0)
                    mCurrentFile.delete();
            }
            super.onBackPressed();
        }
    }

    @Override
    public void receivePeerMsg(String msg) {
        if (msg.equals(Constants.START_SENSORS_ACK)) {
            runOnUiThread(new Runnable() {
                public void run() {
                    mSensorDevStartedText.setVisibility(View.INVISIBLE);
                    Toast myToast = Toast.makeText(VideoRecorderActivityPart02.this, "Sensor Collection Started", Toast.LENGTH_LONG);
                    myToast.setGravity(Gravity.CENTER, 0, 0);
                    myToast.show();
                }
            });
        }
    }

    @Override
    public void receivePeerData(byte[] data, int len) {}

    public int getCameraFacing() {
        return mCameraFacing;
    }

    public void setCameraFacing(int mCameraFacing) {
        this.mCameraFacing = mCameraFacing;
    }

    public void setRationaleMessage(String message) {
        mRationaleMessage = message;
    }

    public void setRationaleMessage(@StringRes int messageResource) {
        mRationaleMessage = getString(messageResource);
    }
}
