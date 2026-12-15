package com.natatometry.videocapture;

import android.app.Activity;
import android.graphics.SurfaceTexture;
import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.CaptureRequest;
import android.media.MediaRecorder;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import androidx.annotation.NonNull;
import android.util.Size;
import android.view.TextureView;
import android.widget.Button;
import android.widget.Chronometer;
import android.widget.TextView;
import com.agik.swipe_button.View.Swipe_Button_View;
import com.natatometry.PeerDevComm;
import org.apache.log4j.Logger;
import java.io.File;
import java.util.Calendar;
import java.util.concurrent.Semaphore;

/** VideoRecorderActivity, part 1 of 4 (code moved from VideoRecorderActivity.java on 2026-12-15, not changed):
 * the fields, RecordingState.
 */
public abstract class VideoRecorderActivityPart01 extends Activity implements Camera2Listener, PeerDevComm.PeerMsgListener {
    abstract void stopAndClose();  // implemented in a later part
    abstract void startPreview();  // implemented in a later part
    abstract void configureTransform(int viewWidth, int viewHeight);  // implemented in a later part
    abstract void updatePreview();  // implemented in a later part
    abstract void openCamera(int width, int height);  // implemented in a later part
    final Logger mLog = Logger.getLogger(VideoRecorderActivity.class);

    public static final String VIDEO_FILENAME_EXTRA = "video_filename_extra";
    /** Duration chosen in KARP-Video, ms (20000, 60000, 360000); 0 = MANUAL. */
    public static final String DURATION_MS_EXTRA = "duration_ms_extra";

    enum RecordingState {
        NOT_RECORDING, RECORDING, RECORDING_COMPLETE;
    }

    Button mStartRecordButton;
    Swipe_Button_View mStopRecordButton;
    Calendar mStartTime;
    RecordingState mRecordingState = RecordingState.NOT_RECORDING;

    TextView mSensorDevStartedText;
    TextureView mCameraLayout;
    CameraDevice mCameraDevice;
    CameraCaptureSession mPreviewSession;
    Size mPreviewSize;
    Size mVideoSize;
    CaptureRequest.Builder mPreviewBuilder;
    MediaRecorder mMediaRecorder;
    HandlerThread mBackgroundThread;
    Handler mBackgroundHandler;
    Semaphore mCameraOpenCloseLock = new Semaphore(1);
    boolean upsideDown;
    int mCameraFacing = CameraCharacteristics.LENS_FACING_BACK;
    File mCurrentFile;
    Camera2Listener mCamera2Listener;
    String mRationaleMessage;
    String mVideoFileName;
    Chronometer mStopWatch;
    int mDurationMs;
    /** A timed recording: the video stops by itself at the end of its duration (plan of 2026-12-14). */
    final Handler mTimedStopHandler = new Handler(Looper.getMainLooper());
    final Runnable mTimedStop = new Runnable() {
        @Override
        public void run() {
            mLog.info("Timed recording: video stopped by itself after " + mDurationMs + " ms");
            stopAndClose();
        }
    };

    // Listeners
    CameraDevice.StateCallback mStateCallback = new CameraDevice.StateCallback() {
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
            Activity activity = VideoRecorderActivityPart01.this;
            if (null != activity) {
                activity.finish();
            }
        }
    };

    CameraCaptureSession.StateCallback mSessionCallback = new CameraCaptureSession.StateCallback() {

        @Override
        public void onConfigured(@NonNull CameraCaptureSession cameraCaptureSession) {
            mPreviewSession = cameraCaptureSession;
            updatePreview();
        }

        @Override
        public void onConfigureFailed(@NonNull CameraCaptureSession cameraCaptureSession) {
            Activity activity = VideoRecorderActivityPart01.this;
            if (null != activity) {
                mCamera2Listener.onConfigurationFailed();
                activity.finish();
            }
        }
    };

    TextureView.SurfaceTextureListener mSurfaceTextureListener = new TextureView.SurfaceTextureListener() {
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
}
