package com.natatometry.videoplayback;

import android.app.Service;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.CamcorderProfile;
import android.media.MediaRecorder;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.IBinder;
import android.provider.MediaStore;
import android.support.annotation.NonNull;
import android.util.DisplayMetrics;
import android.view.Surface;

import org.apache.log4j.Logger;

import java.io.File;
import java.io.IOException;

import static android.media.MediaRecorder.OutputFormat.MPEG_4;
import static android.media.MediaRecorder.VideoEncoder.H264;
import static android.media.MediaRecorder.VideoSource.SURFACE;

/**
 * Created by Keller Office on 8/9/2017.
 */

public class ScreenCaptureService extends Service {
    private final static Logger mLog = Logger.getLogger(ScreenCaptureService.class);

    private static final String SCREEN_CAPTURE_EXTRA_RESULT_CODE = "sc_result-code";
    private static final String SCREEN_CAPTURE_EXTRA_DATA = "sc_data";
    private static final String SCREEN_CAPTURE_EXTRA_FILE_PATH = "sc_file_path";

    public static final int REQUEST_MEDIA_PROJECTION = 4242;

    private int mScreenDensity;
    private int mScreenWidth;
    private int mScreenHeight;
    private int mResultCode;
    private Intent mResultData;
    private String mOutFilePath;
    private File mOutputFile;

    private MediaProjection mMediaProjection;
    private VirtualDisplay mVirtualDisplay;
    private MediaProjectionManager mMediaProjectionManager;
    private MediaRecorder mMediaRecorder;

    private boolean mRunning = false;

    static Intent newIntent(Context context, int resultCode, Intent data, String videoFilePath) {
        Intent intent = new Intent(context, ScreenCaptureService.class);
        intent.putExtra(SCREEN_CAPTURE_EXTRA_RESULT_CODE, resultCode);
        intent.putExtra(SCREEN_CAPTURE_EXTRA_DATA, data);
        intent.putExtra(SCREEN_CAPTURE_EXTRA_FILE_PATH, videoFilePath);
        return intent;
    }

    @Override
    public int onStartCommand(@NonNull Intent intent, int flags, int startId) {
        if (mRunning) {
            mLog.debug("Already running! Ignoring...");
            return START_NOT_STICKY;
        }

        mLog.debug("Starting up!");
        mRunning = true;

        mResultCode = intent.getIntExtra(SCREEN_CAPTURE_EXTRA_RESULT_CODE, 0);
        mResultData = intent.getParcelableExtra(SCREEN_CAPTURE_EXTRA_DATA);
        if (mResultCode == 0 || mResultData == null) {
            throw new IllegalStateException("Result code or data missing.");
        }
        mOutFilePath = intent.getStringExtra(SCREEN_CAPTURE_EXTRA_FILE_PATH);

        DisplayMetrics metrics = getApplicationContext().getResources().getDisplayMetrics();
        mScreenDensity = metrics.densityDpi;
        mScreenWidth = metrics.widthPixels;
        mScreenHeight = metrics.heightPixels;

        mMediaProjectionManager = (MediaProjectionManager)getSystemService(Context.MEDIA_PROJECTION_SERVICE);

        startRecording();

        return START_NOT_STICKY;
    }

    @Override
    public void onDestroy() {
        ContentValues values = new ContentValues(3);
        values.put(MediaStore.Video.Media.TITLE, "Screen Capture");
        values.put(MediaStore.Video.Media.MIME_TYPE, "video/mp4");
        values.put(MediaStore.Video.Media.DATA, mOutputFile.getAbsolutePath());
        getContentResolver().insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values);

        mMediaRecorder.stop();
        mMediaRecorder.release();
        mMediaRecorder = null;
        stopScreenCapture();
        tearDownMediaProjection();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(@NonNull Intent intent) {
       throw new AssertionError("Not supported.");
    }

    private void setUpMediaProjection() {
        mMediaProjection = mMediaProjectionManager.getMediaProjection(mResultCode, mResultData);
    }


    public void startRecording() {
        CamcorderProfile camcorderProfile;
        if (CamcorderProfile.hasProfile(CamcorderProfile.QUALITY_HIGH_SPEED_HIGH))
            camcorderProfile = CamcorderProfile.get(CamcorderProfile.QUALITY_HIGH_SPEED_HIGH);
        else
            camcorderProfile = CamcorderProfile.get(CamcorderProfile.QUALITY_HIGH);

        int cameraWidth = camcorderProfile != null ? camcorderProfile.videoFrameWidth : -1;
        int cameraHeight = camcorderProfile != null ? camcorderProfile.videoFrameHeight : -1;
        int cameraFrameRate = camcorderProfile != null ? camcorderProfile.videoFrameRate : 30;
        int cameraBitRate = camcorderProfile != null ? camcorderProfile.videoBitRate : 8000000;

        mLog.info("VFR: " + cameraFrameRate);
        mLog.info("VBR: " + cameraBitRate);

        mMediaRecorder = new MediaRecorder();
        mMediaRecorder.setVideoSource(SURFACE);
        mMediaRecorder.setOutputFormat(MPEG_4);
        mMediaRecorder.setVideoFrameRate(cameraFrameRate);
        mMediaRecorder.setVideoEncoder(H264);
        mMediaRecorder.setVideoSize(cameraWidth, cameraHeight);
        mMediaRecorder.setVideoEncodingBitRate(cameraBitRate);

        mOutputFile = new File(mOutFilePath);

        try {
            mMediaRecorder.setOutputFile(mOutputFile.getAbsolutePath());
            mMediaRecorder.prepare();
        } catch (IOException e) {
            e.printStackTrace();
//            throw new RuntimeException("Unable to prepare MediaRecorder.", e);
        }

        setUpMediaProjection();
        setUpVirtualDisplay();

        mMediaRecorder.start();
    }

    private void setUpVirtualDisplay() {
        Surface surface = mMediaRecorder.getSurface();

        mVirtualDisplay = mMediaProjection.createVirtualDisplay("ScreenCapture",
                mScreenWidth, mScreenHeight, mScreenDensity,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                surface, null, null);
    }

    private void stopScreenCapture() {
        if (mVirtualDisplay == null) {
            return;
        }
        mVirtualDisplay.release();
        mVirtualDisplay = null;
    }

    private void tearDownMediaProjection() {
        if (mMediaProjection != null) {
            mMediaProjection.stop();
            mMediaProjection = null;
        }
    }
}
