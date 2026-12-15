package com.natatometry.videocapture;

import android.app.Activity;
import android.content.Context;
import android.graphics.SurfaceTexture;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.params.StreamConfigurationMap;
import android.media.MediaRecorder;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.util.Range;
import android.view.View;
import java.util.concurrent.TimeUnit;

/** VideoRecorderActivity, part 3 of 4 (code moved from VideoRecorderActivity.java on 2026-12-15, not changed):
 * startRecordingVideo, stopAndClose, stopRecordingVideo, startBackgroundThread, stopBackgroundThread,
 * requestVideoPermissions, openCamera, closeCamera.
 */
public abstract class VideoRecorderActivityPart03 extends VideoRecorderActivityPart02 {
    abstract void configureTransform(int viewWidth, int viewHeight);  // implemented in a later part

    public void startRecordingVideo() {
        try {
            // Start recording
            mMediaRecorder.start();
            mRecordingState = RecordingState.RECORDING;
        } catch (IllegalStateException e) {
            e.printStackTrace();
        }
    }

    /** STOP by the swipe, or by itself at the end of a timed recording: stops the video only, as before. */
    void stopAndClose() {
        mTimedStopHandler.removeCallbacks(mTimedStop);
        if (mRecordingState == RecordingState.RECORDING) {
            /* STOP recording and release camera */
            stopRecordingVideo();
            mStopRecordButton.setVisibility(View.GONE);

            VideoRecorderActivityPart03.this.finish();
        }
    }

    public void stopRecordingVideo() {
        stopRecordingVideo(true);
    }

    void stopRecordingVideo(boolean kill) {
        // UI
        mRecordingState = RecordingState.RECORDING_COMPLETE;
        mStopRecordButton.setVisibility(View.GONE);

        // Stop Recording
        closeCamera();
        if (!kill) {
            openCamera(mCameraLayout.getWidth(), mCameraLayout.getHeight());
        }
    }

    void startBackgroundThread() {
        mBackgroundThread = new HandlerThread("CameraBackground");
        mBackgroundThread.start();
        mBackgroundHandler = new Handler(mBackgroundThread.getLooper());
    }

    void stopBackgroundThread() {
        mBackgroundThread.quitSafely();
        try {
            mBackgroundThread.join();
            mBackgroundThread = null;
            mBackgroundHandler = null;
        } catch (InterruptedException e) {
            e.printStackTrace();
            mCamera2Listener.onInterruptedException(e);
        }
    }

    protected void requestVideoPermissions() {
//        if (CameraUtil.shouldShowRequestPermissionRationale(VideoRecorderActivityPart03.this, Camera2PermissionDialog.VIDEO_PERMISSIONS)) {
//            Camera2PermissionDialog.newInstance(VideoRecorderActivityPart03.this, mRationaleMessage).show(, Camera2PermissionDialog.FRAGMENT_DIALOG);
//        } else {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            requestPermissions(Camera2PermissionDialog.VIDEO_PERMISSIONS, Camera2PermissionDialog.REQUEST_VIDEO_PERMISSIONS);
        }
//        }
    }

    void openCamera(int width, int height) {
        if (!CameraUtil.hasPermissionsGranted(VideoRecorderActivityPart03.this, Camera2PermissionDialog.VIDEO_PERMISSIONS)) {
            requestVideoPermissions();
            return;
        }

        final Activity activity = VideoRecorderActivityPart03.this;
        if (activity == null || activity.isFinishing()) {
            return;
        }

        CameraManager cameraManager = (CameraManager) activity.getSystemService(Context.CAMERA_SERVICE);
        try {
            if (!mCameraOpenCloseLock.tryAcquire(2500, TimeUnit.MILLISECONDS)) {
                throw new RuntimeException("Time out waiting to lock camera opening.");
            }

            String cameraId = cameraManager.getCameraIdList()[0]; // Default to back camera
            for (String id : cameraManager.getCameraIdList()) {
                CameraCharacteristics characteristics = cameraManager.getCameraCharacteristics(id);
                int cameraFacing = characteristics.get(CameraCharacteristics.LENS_FACING);
                if (cameraFacing == mCameraFacing) {
                    cameraId = id;
                    break;
                }
            }

            CameraCharacteristics characteristics = cameraManager.getCameraCharacteristics(cameraId);
            StreamConfigurationMap map = characteristics
                    .get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
            mVideoSize = CameraUtil.chooseVideoSize(map.getOutputSizes(MediaRecorder.class));
            mPreviewSize = CameraUtil.chooseVideoSize(map.getOutputSizes(SurfaceTexture.class));
            Range<Integer>[] fpsRange = map.getHighSpeedVideoFpsRanges();
            mLog.error("fps ranges: " + fpsRange.length);

//            int orientation = getResources().getConfiguration().orientation;
//            if (orientation == Configuration.ORIENTATION_LANDSCAPE) {
//                mCameraLayout.setAspectRatio(mPreviewSize.getWidth(), mPreviewSize.getHeight());
//            } else {
//                mCameraLayout.setAspectRatio(mPreviewSize.getHeight(), mPreviewSize.getWidth());
//            }

            int sensorOrientation = characteristics.get(CameraCharacteristics.SENSOR_ORIENTATION);
            if (sensorOrientation == 270) {
                // Camera is mounted the wrong way...
                upsideDown = true;
            }

            configureTransform(width, height);
            mMediaRecorder = new MediaRecorder();
            cameraManager.openCamera(cameraId, mStateCallback, null);

        } catch (CameraAccessException cae) {
            cae.printStackTrace();
            mCamera2Listener.onCameraException(cae);
        } catch (NullPointerException npe) {
            npe.printStackTrace();
            mCamera2Listener.onNullPointerException(npe);
        } catch (InterruptedException ie) {
            ie.printStackTrace();
            mCamera2Listener.onInterruptedException(ie);
            throw new RuntimeException("Interrupted while trying to lock camera opening.");
        } catch (SecurityException se) {
            requestVideoPermissions();
        }
    }

    void closeCamera() {
        try {
            mCameraOpenCloseLock.acquire();
            if (mPreviewSession != null) {
                mPreviewSession.close();
                mPreviewSession = null;
            }
            if (mCameraDevice != null) {
                mCameraDevice.close();
                mCameraDevice = null;
            }
            if (mMediaRecorder != null) {
                mMediaRecorder.stop();
                mMediaRecorder.release();
                mMediaRecorder = null;
            }
        } catch (InterruptedException ie) {
            ie.printStackTrace();
            mCamera2Listener.onInterruptedException(ie);
            throw new RuntimeException("Interrupted while trying to lock camera closing.");
        } finally {
            mCameraOpenCloseLock.release();
        }
    }
}
