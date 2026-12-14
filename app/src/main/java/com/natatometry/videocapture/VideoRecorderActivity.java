package com.natatometry.videocapture;

import android.app.Activity;
import android.content.Context;
import android.graphics.Matrix;
import android.graphics.RectF;
import android.graphics.SurfaceTexture;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CameraMetadata;
import android.hardware.camera2.CaptureRequest;
import android.hardware.camera2.params.StreamConfigurationMap;
import android.media.MediaRecorder;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.SystemClock;
import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import android.util.Range;
import android.util.Size;
import android.view.Gravity;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;
import android.widget.Button;
import android.widget.Chronometer;
import android.widget.TextView;
import android.widget.Toast;

import com.agik.swipe_button.Controller.OnSwipeCompleteListener;
import com.agik.swipe_button.View.Swipe_Button_View;
import com.natatometry.Constants;
import com.natatometry.PeerDevComm;
import com.natatometry.R;
import com.natatometry.RecordingManifest;
import com.natatometry.SensorLinks;

import org.apache.log4j.Logger;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

/**
 * Created by wesley on 2016/03/04.
 */
public class VideoRecorderActivity extends Activity implements Camera2Listener, PeerDevComm.PeerMsgListener {
    private final Logger mLog = Logger.getLogger(VideoRecorderActivity.class);

    public static final String VIDEO_FILENAME_EXTRA = "video_filename_extra";
    /** Duration chosen in KARP-Video, ms (20000, 60000, 360000); 0 = MANUAL. */
    public static final String DURATION_MS_EXTRA = "duration_ms_extra";

    private enum RecordingState {
        NOT_RECORDING, RECORDING, RECORDING_COMPLETE;
    }

    private Button mStartRecordButton;
    private Swipe_Button_View mStopRecordButton;
    private Calendar mStartTime;
    private RecordingState mRecordingState = RecordingState.NOT_RECORDING;

    private TextView mSensorDevStartedText;
    private TextureView mCameraLayout;
    private CameraDevice mCameraDevice;
    private CameraCaptureSession mPreviewSession;
    private Size mPreviewSize;
    private Size mVideoSize;
    private CaptureRequest.Builder mPreviewBuilder;
    private MediaRecorder mMediaRecorder;
    private HandlerThread mBackgroundThread;
    private Handler mBackgroundHandler;
    private Semaphore mCameraOpenCloseLock = new Semaphore(1);
    private boolean upsideDown;
    private int mCameraFacing = CameraCharacteristics.LENS_FACING_BACK;
    private File mCurrentFile;
    private Camera2Listener mCamera2Listener;
    private String mRationaleMessage;
    private String mVideoFileName;
    private Chronometer mStopWatch;
    private int mDurationMs;
    /** A timed recording: the video stops by itself at the end of its duration (plan of 2026-12-14). */
    private final Handler mTimedStopHandler = new Handler(Looper.getMainLooper());
    private final Runnable mTimedStop = new Runnable() {
        @Override
        public void run() {
            mLog.info("Timed recording: video stopped by itself after " + mDurationMs + " ms");
            stopAndClose();
        }
    };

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
                    Toast myToast = Toast.makeText(VideoRecorderActivity.this, "Sensor Collection Started", Toast.LENGTH_LONG);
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
    private void stopAndClose() {
        mTimedStopHandler.removeCallbacks(mTimedStop);
        if (mRecordingState == RecordingState.RECORDING) {
            /* STOP recording and release camera */
            stopRecordingVideo();
            mStopRecordButton.setVisibility(View.GONE);

            VideoRecorderActivity.this.finish();
        }
    }

    public void stopRecordingVideo() {
        stopRecordingVideo(true);
    }

    private void stopRecordingVideo(boolean kill) {
        // UI
        mRecordingState = RecordingState.RECORDING_COMPLETE;
        mStopRecordButton.setVisibility(View.GONE);

        // Stop Recording
        closeCamera();
        if (!kill) {
            openCamera(mCameraLayout.getWidth(), mCameraLayout.getHeight());
        }
    }

    private void startBackgroundThread() {
        mBackgroundThread = new HandlerThread("CameraBackground");
        mBackgroundThread.start();
        mBackgroundHandler = new Handler(mBackgroundThread.getLooper());
    }

    private void stopBackgroundThread() {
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
//        if (CameraUtil.shouldShowRequestPermissionRationale(VideoRecorderActivity.this, Camera2PermissionDialog.VIDEO_PERMISSIONS)) {
//            Camera2PermissionDialog.newInstance(VideoRecorderActivity.this, mRationaleMessage).show(, Camera2PermissionDialog.FRAGMENT_DIALOG);
//        } else {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            requestPermissions(Camera2PermissionDialog.VIDEO_PERMISSIONS, Camera2PermissionDialog.REQUEST_VIDEO_PERMISSIONS);
        }
//        }
    }

    private void openCamera(int width, int height) {
        if (!CameraUtil.hasPermissionsGranted(VideoRecorderActivity.this, Camera2PermissionDialog.VIDEO_PERMISSIONS)) {
            requestVideoPermissions();
            return;
        }

        final Activity activity = VideoRecorderActivity.this;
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

    private void closeCamera() {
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

    private void startPreview() {
        if (mCameraDevice == null || !mCameraLayout.isAvailable() || mPreviewSize == null) {
            return;
        }
        try {
            setUpMediaRecorder();
            mCameraDevice.createCaptureSession(getSurfaces(), mSessionCallback, mBackgroundHandler);
        } catch (CameraAccessException cae) {
            cae.printStackTrace();
            mCamera2Listener.onCameraException(cae);
        }
    }

    private List<Surface> getSurfaces() {
        List<Surface> surfaces = new ArrayList<>();
        try {
            SurfaceTexture texture = mCameraLayout.getSurfaceTexture();
            assert texture != null;
            texture.setDefaultBufferSize(mPreviewSize.getWidth(), mPreviewSize.getHeight());
            mPreviewBuilder = mCameraDevice.createCaptureRequest(CameraDevice.TEMPLATE_RECORD);

            Surface previewSurface = new Surface(texture);
            surfaces.add(previewSurface);
            mPreviewBuilder.addTarget(previewSurface);

            Surface recorderSurface = mMediaRecorder.getSurface();
            surfaces.add(recorderSurface);
            mPreviewBuilder.addTarget(recorderSurface);

            //https://stackoverflow.com/questions/43628278/how-to-use-android-camera2-api-to-record-60-fps-video-with-fixed-exposure-time
//            mPreviewBuilder.set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_OFF);

        } catch (CameraAccessException cae) {
            cae.printStackTrace();
            mCamera2Listener.onCameraException(cae);
        }

        return surfaces;
    }

    private void updatePreview() {
        if (mCameraDevice == null) {
            return;
        }
        try {
            setUpCaptureRequestBuilder(mPreviewBuilder);
            HandlerThread thread = new HandlerThread("CameraPreview");
            thread.start();
            mPreviewSession.setRepeatingRequest(mPreviewBuilder.build(), null, mBackgroundHandler);
        } catch (CameraAccessException cae) {
            cae.printStackTrace();
            mCamera2Listener.onCameraException(cae);
        }
    }

    protected void setUpCaptureRequestBuilder(CaptureRequest.Builder builder) {
        builder.set(CaptureRequest.CONTROL_MODE, CameraMetadata.CONTROL_MODE_AUTO);
//        builder.set(CaptureRequest.CONTROL_AE_MODE, CameraMetadata.CONTROL_AE_MODE_OFF);
    }

    private void configureTransform(int viewWidth, int viewHeight) {
        Activity activity = VideoRecorderActivity.this;
        if (mCameraLayout == null || mPreviewSize == null || activity == null) {
            return;
        }
        int rotation = activity.getWindowManager().getDefaultDisplay().getRotation();
        Matrix matrix = new Matrix();
        RectF viewRect = new RectF(0, 0, viewWidth, viewHeight);
        RectF bufferRect = new RectF(0, 0, mPreviewSize.getHeight(), mPreviewSize.getWidth());
        float centerX = viewRect.centerX();
        float centerY = viewRect.centerY();
        if (rotation == Surface.ROTATION_90 || rotation == Surface.ROTATION_270) {
            bufferRect.offset(centerX - bufferRect.centerX(), centerY - bufferRect.centerY());
            matrix.setRectToRect(viewRect, bufferRect, Matrix.ScaleToFit.FILL);
            float scale = Math.max(
                    (float) viewHeight / mPreviewSize.getHeight(),
                    (float) viewWidth / mPreviewSize.getWidth());
            matrix.postScale(scale, scale, centerX, centerY);
            matrix.postRotate(90 * (rotation - 2), centerX, centerY);
        }
        mCameraLayout.setTransform(matrix);
    }

    protected boolean setUpMediaRecorder() {
        mCurrentFile = new File(Constants.DATA_DIR + "/" + mVideoFileName);

        mMediaRecorder.setVideoSource(MediaRecorder.VideoSource.SURFACE);
        mMediaRecorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
        mMediaRecorder.setOutputFile(mCurrentFile.getAbsolutePath());
        int bitRate = CameraUtil.videoBitRate(mVideoSize);
        mMediaRecorder.setVideoEncodingBitRate(bitRate);
        mMediaRecorder.setVideoFrameRate(30);
        mMediaRecorder.setVideoSize(mVideoSize.getWidth(), mVideoSize.getHeight());
        mMediaRecorder.setVideoEncoder(MediaRecorder.VideoEncoder.H264);
        int rotation = getWindowManager().getDefaultDisplay().getRotation();
        int orientation = CameraUtil.getOrientation(rotation, upsideDown);
        mMediaRecorder.setOrientationHint(orientation);
        mLog.info("Video " + mVideoSize.getWidth() + "x" + mVideoSize.getHeight() + " at " + bitRate
                + " bit/s, 30 frames/s; preview " + mPreviewSize.getWidth() + "x" + mPreviewSize.getHeight()
                + "; file " + mVideoFileName);
        try {
            mMediaRecorder.prepare();
        } catch (IllegalStateException e) {
            return false;
        } catch (IOException e) {
            return false;
        }
        return true;
    }

    // Listeners
    private CameraDevice.StateCallback mStateCallback = new CameraDevice.StateCallback() {
        @Override
        public void onOpened(@NonNull CameraDevice camera) {
            mCameraDevice = camera;
            startPreview();
            mCameraOpenCloseLock.release();
            if (null != mCameraLayout) {
                configureTransform(mCameraLayout.getWidth(), mCameraLayout.getHeight());
            }
        }

        @Override
        public void onDisconnected(@NonNull CameraDevice camera) {
            mCameraOpenCloseLock.release();
            camera.close();
            mCameraDevice = null;
        }

        @Override
        public void onError(@NonNull CameraDevice camera, int error) {
            mCameraOpenCloseLock.release();
            camera.close();
            mCameraDevice = null;
            Activity activity = VideoRecorderActivity.this;
            if (null != activity) {
                activity.finish();
            }
        }
    };

    private CameraCaptureSession.StateCallback mSessionCallback = new CameraCaptureSession.StateCallback() {

        @Override
        public void onConfigured(@NonNull CameraCaptureSession cameraCaptureSession) {
            mPreviewSession = cameraCaptureSession;
            updatePreview();
        }

        @Override
        public void onConfigureFailed(@NonNull CameraCaptureSession cameraCaptureSession) {
            Activity activity = VideoRecorderActivity.this;
            if (null != activity) {
                mCamera2Listener.onConfigurationFailed();
                activity.finish();
            }
        }
    };

    private TextureView.SurfaceTextureListener mSurfaceTextureListener = new TextureView.SurfaceTextureListener() {
        @Override
        public void onSurfaceTextureAvailable(SurfaceTexture surface, int width, int height) {
            openCamera(width, height);
        }

        @Override
        public void onSurfaceTextureSizeChanged(SurfaceTexture surface, int width, int height) {
            mLog.error("Change texture surface size: " + width + "x" + height);
            configureTransform(width, height);
        }

        @Override
        public boolean onSurfaceTextureDestroyed(SurfaceTexture surface) {
            return true;
        }

        @Override
        public void onSurfaceTextureUpdated(SurfaceTexture surface) {

        }
    };

    // Default Cam2Listener events

    @Override
    public void onCameraException(CameraAccessException cae) {
        cae.printStackTrace();
    }

    @Override
    public void onNullPointerException(NullPointerException npe) {
        npe.printStackTrace();
    }

    @Override
    public void onInterruptedException(InterruptedException ie) {
        ie.printStackTrace();
    }

    @Override
    public void onIOException(IOException ioe) {
        ioe.printStackTrace();
    }

    @Override
    public void onConfigurationFailed() {
        mLog.error("Failed to configure camera");
    }

}
