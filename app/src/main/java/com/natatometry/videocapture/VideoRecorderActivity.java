package com.natatometry.videocapture;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.hardware.Camera;
import android.media.CamcorderProfile;
import android.media.MediaRecorder;
import android.os.Bundle;
import android.os.Environment;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Toast;

import com.github.hiteshsondhi88.libffmpeg.ExecuteBinaryResponseHandler;
import com.github.hiteshsondhi88.libffmpeg.FFmpeg;
import com.github.hiteshsondhi88.libffmpeg.LoadBinaryResponseHandler;
import com.kaopiz.kprogresshud.KProgressHUD;
import com.natatometry.BaseApp;
import com.natatometry.PeerDevComm;
import com.natatometry.R;
import com.natatometry.utils.DirectoryDelete;
import com.natatometry.utils.LedOnOffDetector;

import org.apache.log4j.Logger;
import org.opencv.android.Utils;
import org.opencv.core.Core;
import org.opencv.core.CvType;
import org.opencv.core.Mat;
import org.opencv.core.Rect;
import org.opencv.video.BackgroundSubtractorMOG2;
import org.opencv.video.Video;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.util.ArrayList;

public class VideoRecorderActivity extends Activity implements KProgressHUD.KProgressHUDListener
{
    private final Logger mLog = Logger.getLogger(VideoRecorderActivity.class);

    private Camera mCamera;
    private CameraPreview mPreview;
    private MediaRecorder mMediaRecorder;
    private int mCameraId;
    private Context myContext;
    private LinearLayout mCameraPreview;
    private Button mStartRecordButton;
    private Button mStopRecordButton;
    private boolean mCameraFront = false;
    private KProgressHUD mHud;
    private FFmpeg ffmpeg;
    private BackgroundSubtractorMOG2 mBgSub;
    private ArrayList<Float> mFrameListTimestamps;
    private RecordingState mRecording = RecordingState.NOT_RECORDING;

    @Override
    protected void onCreate(Bundle savedInstanceState)
    {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.video_recorder_activity);

        myContext = this.getApplicationContext();

        mStopRecordButton = (Button) findViewById(R.id.stop_video_rec_button);

        mStartRecordButton = (Button) findViewById(R.id.start_video_rec_button);
        mStartRecordButton.setOnClickListener(new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                /* START recording */
                if (!prepareVideoRecorder())
                {
                    Toast.makeText(VideoRecorderActivity.this, "Fail in prepareMediaRecorder()!\n - Ended -", Toast.LENGTH_LONG).show();
                }
                else
                {
                    try {
                        mMediaRecorder.start();
                    } catch (final Exception ex) {
                        ex.printStackTrace();
                    }
                    mRecording = RecordingState.RECORDING;
                    mStartRecordButton.setVisibility(View.GONE);
                    mStopRecordButton.setVisibility(View.VISIBLE);
                }
                /* send start message to peer app to start recording sensor data */
                final PeerDevComm pdc = PeerDevComm.instance();
                pdc.sendMsg("START");
//                    final Handler handler = new Handler();
//                    handler.postDelayed(new Runnable() {
//                        @Override
//                        public void run() {
//                            pdc.closeConnection();
//                        }
//                    }, 2000);
            }
        });

        mStopRecordButton.setOnClickListener(new View.OnClickListener()
        {
            @Override
            public void onClick(View v)
            {
                if (mRecording == RecordingState.RECORDING)
                {
                    /* STOP recording and release camera */
                    mMediaRecorder.stop(); // stop the recording
                    releaseMediaRecorder(); // release the MediaRecorder object
                    mRecording = RecordingState.RECORDING_COMPLETE;
                    mStopRecordButton.setVisibility(View.GONE);

                    mHud = KProgressHUD.create(VideoRecorderActivity.this)
                            .setStyle(KProgressHUD.Style.SPIN_INDETERMINATE)
                            .setLabel("Processing Video. Please Wait...")
                            .setCancellable(true)
                            .setAnimationSpeed(2)
                            .setDimAmount(0.5f)
                            .show();

                    Thread thread = new Thread() {
                        @Override
                        public void run() {
                            ffmpeg = FFmpeg.getInstance(VideoRecorderActivity.this);
                            try {
                                ffmpeg.loadBinary(new LoadBinaryResponseHandler() {

                                    @Override
                                    public void onStart() {}

                                    @Override
                                    public void onFailure() {}

                                    @Override
                                    public void onSuccess() {}

                                    @Override
                                    public void onFinish() {}
                                });

                                detectFlash();

                            } catch (Exception e) {
                                e.printStackTrace();
                            }
                        }
                    };

                    thread.start();

                }
            }
        });

        mCameraPreview = (LinearLayout) findViewById(R.id.camera_preview);

        mPreview = new CameraPreview(myContext, mCamera, VideoRecorderActivity.this);
        mCameraPreview.addView(mPreview);

        if (mCamera == null)
        {
            mCameraId = findFrontFacingCamera();
            // if the front facing camera does not exist
            if (mCameraId < 0)
            {
                Toast.makeText(VideoRecorderActivity.this, "No front facing camera found.", Toast.LENGTH_LONG).show();
            }
            mCameraId = findBackFacingCamera();

            try {
                releaseCamera();
                mCamera = Camera.open(mCameraId);
                mPreview.refreshCamera(mCamera, mCameraId, 90);
            } catch (Exception ex) {
                Toast.makeText(VideoRecorderActivity.this, "Can't open rear camera. Check permissions.", Toast.LENGTH_LONG).show();
                ex.printStackTrace();
            }
        }

        mBgSub = Video.createBackgroundSubtractorMOG2();
    }

    @Override
    public void onResume()
    {
        super.onResume();
        if (!hasCamera(myContext))
        {
            Toast toast = Toast.makeText(VideoRecorderActivity.this, "Sorry, your phone does not have a camera!", Toast.LENGTH_LONG);
            toast.show();
//			finish();
        }
        else if (mPreview != null)
            mPreview.refreshCamera(mCamera, mCameraId);
    }

    @Override
    public void onPause()
    {
        super.onPause();
        // when on Pause, release camera in order to be used from other
        // applications
        releaseCamera();
    }


    @Override
    public void didDismissHud()
    {
        super.onBackPressed();
    }

    private int findFrontFacingCamera()
    {
        int cameraId = -1;
        // Search for the front facing camera
        int numberOfCameras = Camera.getNumberOfCameras();
        for (int i = 0; i < numberOfCameras; i++)
        {
            Camera.CameraInfo info = new Camera.CameraInfo();
            Camera.getCameraInfo(i, info);
            if (info.facing == Camera.CameraInfo.CAMERA_FACING_FRONT)
            {
                cameraId = i;
                mCameraFront = true;
                break;
            }
        }
        return cameraId;
    }

    private int findBackFacingCamera()
    {
        int cameraId = -1;
        // Search for the back facing camera
        // get the number of cameras
        int numberOfCameras = Camera.getNumberOfCameras();
        // for every camera check
        for (int i = 0; i < numberOfCameras; i++)
        {
            Camera.CameraInfo info = new Camera.CameraInfo();
            Camera.getCameraInfo(i, info);
            if (info.facing == Camera.CameraInfo.CAMERA_FACING_BACK)
            {
                cameraId = i;
                mCameraFront = false;
                break;
            }
        }
        return cameraId;
    }

    View.OnClickListener switchCameraListener = new View.OnClickListener()
    {
        @Override
        public void onClick(View v)
        {
            // get the number of cameras
            if (mRecording == RecordingState.NOT_RECORDING)
            {
                int camerasNumber = Camera.getNumberOfCameras();
                if (camerasNumber > 1)
                {
                    // release the old camera instance
                    // switch camera, from the front and the back and vice versa

                    releaseCamera();
                    chooseCamera();
                }
                else
                {
                    Toast toast = Toast.makeText(myContext, "Sorry, your phone has only one camera!", Toast.LENGTH_LONG);
                    toast.show();
                }
            }
        }
    };

    private void chooseCamera()
    {
        // if the camera preview is the front
        if (mCameraFront)
        {
            mCameraId = findBackFacingCamera();
            if (mCameraId >= 0)
            {
                // open the backFacingCamera
                // set a picture callback
                // refresh the preview

                mCamera = Camera.open(mCameraId);
                // mPicture = getPictureCallback();
                mPreview.refreshCamera(mCamera, mCameraId);
            }
        }
        else
        {
            mCameraId = findFrontFacingCamera();
            if (mCameraId >= 0)
            {
                // open the backFacingCamera
                // set a picture callback
                // refresh the preview

                mCamera = Camera.open(mCameraId);
                // mPicture = getPictureCallback();
                mPreview.refreshCamera(mCamera, mCameraId);
            }
        }
    }

    private boolean hasCamera(Context context)
    {
        // check if the device has camera
        if (context.getPackageManager().hasSystemFeature(PackageManager.FEATURE_CAMERA)) {
            return true;
        } else {
            return false;
        }
    }

    private void releaseMediaRecorder()
    {
        if (mMediaRecorder != null) {
            mMediaRecorder.reset(); // clear recorder configuration
            mMediaRecorder.release(); // release the recorder object
            mMediaRecorder = null;
            mCamera.lock(); // lock camera for later use
        }
    }

    private boolean prepareMediaRecorder()
    {
        mMediaRecorder = new MediaRecorder();

        mCamera.unlock();
        mMediaRecorder.setCamera(mCamera);

        mMediaRecorder.setAudioSource(MediaRecorder.AudioSource.CAMCORDER);
        mMediaRecorder.setVideoSource(MediaRecorder.VideoSource.CAMERA);
        mMediaRecorder.setProfile(CamcorderProfile.get(CamcorderProfile.QUALITY_HIGH));
//        mMediaRecorder.setVideoFrameRate(30);
//        mMediaRecorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
        mMediaRecorder.setOrientationHint(90);

        mMediaRecorder.setMaxDuration(600000); // Set max duration 10 minutes
//        mMediaRecorder.setMaxFileSize(200000000); // Set max file size 200M
        String path = new File(Environment.getExternalStorageDirectory() + "/Android/data/com.natatometry/nat_video.mp4").getAbsolutePath();
        mMediaRecorder.setOutputFile(path);

        try {
            mMediaRecorder.prepare();
        } catch (IllegalStateException e) {
            releaseMediaRecorder();
            return false;
        } catch (IOException e) {
            releaseMediaRecorder();
            return false;
        }
        return true;

    }

    private boolean prepareVideoRecorder() {

        mMediaRecorder = new MediaRecorder();

        // store the quality profile required
        CamcorderProfile profile = CamcorderProfile.get(mCameraId, CamcorderProfile.QUALITY_HIGH);

        // Step 1: Unlock and set camera to MediaRecorder
        mCamera.unlock();
        mMediaRecorder.setCamera(mCamera);

        // Step 2: Set sources
        mMediaRecorder.setVideoSource(MediaRecorder.VideoSource.CAMERA);

        // Step 3: Set all values contained in profile except audio settings
        mMediaRecorder.setOutputFormat(profile.fileFormat);
        mMediaRecorder.setVideoEncoder(profile.videoCodec);
        mMediaRecorder.setVideoEncodingBitRate(profile.videoBitRate);
        mMediaRecorder.setVideoFrameRate(profile.videoFrameRate);
        mMediaRecorder.setVideoSize(profile.videoFrameWidth, profile.videoFrameHeight);

        // Step 4: Set output file
        mMediaRecorder.setMaxFileSize(200000000); // Set max file size 200M
        String path = new File(Environment.getExternalStorageDirectory() + "/Android/data/com.natatometry/nat_video.mp4").getAbsolutePath();
        mMediaRecorder.setOutputFile(path);

        // Step 5: Set the preview output
        mMediaRecorder.setPreviewDisplay(mPreview.getHolder().getSurface());

        // Step 6: Prepare configured MediaRecorder
        try {
            mMediaRecorder.prepare();
        } catch (IllegalStateException e) {
            releaseMediaRecorder();
            return false;
        } catch (IOException e) {
            releaseMediaRecorder();
            return false;
        }
        return true;
    }

    private void releaseCamera()
    {
        // stop and release camera
        if (mCamera != null)
        {
            mCamera.release();
            mCamera = null;
        }
    }

    private enum RecordingState
    {
        NOT_RECORDING, RECORDING, RECORDING_COMPLETE;
    }

    private void detectFlash() {

        mFrameListTimestamps = new ArrayList<Float>();

        final String[] cmd = new String[11];
//        cmd[0] = "-i";
//        cmd[1] = Environment.getExternalStorageDirectory() + "/Android/data/com.natatometry/nat_video.mp4";

        cmd[0] = "-ss";
        cmd[1] = "00:00:00.5";
        cmd[2] = "-t";
        cmd[3] = "00:00:01.2";
        cmd[4] = "-i";
        cmd[5] = Environment.getExternalStorageDirectory() + "/Android/data/com.natatometry/nat_video.mp4";
        cmd[6] = "-filter:v";
        cmd[7] = "fps=fps=25, showinfo";
//        cmd[6] = "-r";
//        cmd[7] = "24.0";
        cmd[8] = "-pix_fmt";
        cmd[9] = "bgr24";
        cmd[10] = Environment.getExternalStorageDirectory() + "/Android/data/com.natatometry/videoFiles/" + "frame%4d.bmp";

//        cmd[0] = "-ss";
//        cmd[1] = "00:00:05.1";
//        cmd[2] = "-t";
//        cmd[3] = "00:00:00.6";
//        cmd[4] = "-i";
//        cmd[5] = Environment.getExternalStorageDirectory() + "/Android/data/com.natatometry/nat_video.mp4";
//        cmd[6] = "-filter:v";
//        cmd[7] = "fps=fps=25, showinfo";
////        cmd[6] = "-r";
////        cmd[7] = "24.0";
//        cmd[8] = "-pix_fmt";
//        cmd[9] = "bgr24";
//        cmd[10] = Environment.getExternalStorageDirectory() + "/Android/data/com.natatometry/videoFiles/" + "frame%4d.bmp";

        File dir = new File(Environment.getExternalStorageDirectory() + "/Android/data/com.natatometry/videoFiles/");
        if (!dir.exists())
            dir.mkdir();

        DirectoryDelete.deleteDirectoryFiles(Environment.getExternalStorageDirectory() + "/Android/data/com.natatometry/videoFiles");

        try {
            ffmpeg.execute(cmd, new ExecuteBinaryResponseHandler() {

                @Override
                public void onStart() {
                    mLog.info("FFMPEG started");
                }

                @Override
                public void onProgress(String message) {
                    mLog.info("FFMPEG: " + message);
                    if (message.contains("pts_time")) {
                        String[] info = message.split(":");
                        String[] ts = info[3].split(" ");

                        mLog.info("FFMPEG: " + ts[0]);

                        mFrameListTimestamps.add(Float.parseFloat(ts[0]));
                    }
                }

                @Override
                public void onFailure(String message) {
                    Log.e("FFMPEG", "FFMPEG failed");
                }

                @Override
                public void onSuccess(String message) {
                    mLog.info("FFMPEG succeeded");
                    mLog.info("FFMPEG: " + message);

                    Thread thread = new Thread() {
                        @Override
                        public void run() {
                            LedOnOffDetector detector = new LedOnOffDetector();
                            boolean ledDetected = false;
                            int count = 1;

                            while (!ledDetected && (count < 30)) {
                                try {
                                    Bitmap bmp = null;
                                    String formattedNum = String.format("%04d", count);
                                    File f = new File(Environment.getExternalStorageDirectory() +
                                            "/Android/data/com.natatometry/videoFiles/" + "frame" + formattedNum + ".bmp");
                                    BitmapFactory.Options options = new BitmapFactory.Options();
                                    options.inPreferredConfig = Bitmap.Config.ARGB_8888;

                                    bmp = BitmapFactory.decodeStream(new FileInputStream(f), null, options);
                                    Mat rgba1 = new Mat(bmp.getHeight(), bmp.getWidth(), CvType.CV_8UC4);
                                    Utils.bitmapToMat(bmp, rgba1);

                                    formattedNum = String.format("%04d", count+1);
                                    f = new File(Environment.getExternalStorageDirectory() +
                                            "/Android/data/com.natatometry/videoFiles/" + "frame" + formattedNum + ".bmp");

                                    bmp = BitmapFactory.decodeStream(new FileInputStream(f), null, options);
                                    Mat rgba2 = new Mat(bmp.getHeight(), bmp.getWidth(), CvType.CV_8UC4);
                                    Utils.bitmapToMat(bmp, rgba2);

                                    Mat rgba = new Mat(bmp.getHeight(), bmp.getWidth(), CvType.CV_8UC4);

                                    Mat fgmask = new Mat(bmp.getHeight(), bmp.getWidth(), CvType.CV_8UC4);
                                    mBgSub.apply(rgba1, fgmask);

                                    Core.absdiff(rgba2, rgba1, rgba);

                                    Rect roi = new Rect();
                                    roi.height = rgba1.height();
                                    roi.width = rgba1.width();

                                    //debugging: display image from video frame used for recognition
//                                    final Mat dispImg = rgba.clone();
//                                    VideoRecorderActivity.this.runOnUiThread(new Runnable() {
//                                        public void run() {
//                                            Bitmap out = Bitmap.createBitmap(dispImg.cols(), dispImg.rows(), Bitmap.Config.ARGB_8888);
//                                            try {
//                                                Utils.matToBitmap(dispImg, out);
//                                            } catch (CvException e) {
//                                                Log.d("Exception", e.getMessage());
//                                            }
//                                            ImageView detectBmp = (ImageView) findViewById(R.id.detect_bmp);
//                                            detectBmp.setVisibility(View.VISIBLE);
//                                            detectBmp.setImageBitmap(out);
//                                        }
//                                    });

//                                    if (detector.process(fgmask, roi) > 0) {  //background subtraction
                                    if (detector.process(rgba, roi) > 0) {      //absdiff between current frame and next frame
                                        float videoFlashTime = mFrameListTimestamps.get(count) + 0.5f;
                                        SharedPreferences settings = BaseApp.getContext().getSharedPreferences("com.natatometry", 0);
                                        SharedPreferences.Editor editor = settings.edit();
                                        editor.putFloat("videoFlashTime", videoFlashTime);
                                        editor.commit();

                                        mLog.error("LED on at time: " +  videoFlashTime);
                                        mLog.error("LED on at frame number: " + count);
                                        ledDetected = true;
                                        mHud.dismiss();

                                        VideoRecorderActivity.this.runOnUiThread(new Runnable() {
                                            public void run() {
                                                ImageView imageView = new ImageView(VideoRecorderActivity.this);
                                                imageView.setBackgroundResource(R.drawable.check_mark);
                                                mHud = KProgressHUD.create(VideoRecorderActivity.this)
                                                        .setCustomView(imageView)
                                                        .setLabel("Video Finished Processing!")
                                                        .setCancellable(true)
                                                        .setListener(VideoRecorderActivity.this)
                                                        .show();
                                            }
                                        });
                                    }
                                    //debugging: display image used during led detection
//                                    final Bitmap detectorImg = detector.getProcessedImg();
//                                    VideoRecorderActivity.this.runOnUiThread(new Runnable() {
//                                        public void run() {
//                                            ImageView detectBmp = (ImageView) findViewById(R.id.detect_bmp);
//                                            detectBmp.setVisibility(View.VISIBLE);
//                                            detectBmp.setImageBitmap(detectorImg);
//                                        }
//                                    });

                                } catch (FileNotFoundException e) {
                                    e.printStackTrace();
                                }
                                count++;
                            }
                            if (!ledDetected) {
                                mHud.dismiss();

                                VideoRecorderActivity.this.runOnUiThread(new Runnable() {
                                    public void run() {
                                        ImageView imageView = new ImageView(VideoRecorderActivity.this);
                                        imageView.setBackgroundResource(R.drawable.error_mark);
                                        mHud = KProgressHUD.create(VideoRecorderActivity.this)
                                                .setCustomView(imageView)
                                                .setLabel("Didn't detect flash!")
                                                .setCancellable(true)
                                                .setListener(VideoRecorderActivity.this)
                                                .show();
                                    }
                                });
                            }
                        }
                    };

                    thread.start();

                }

                @Override
                public void onFinish() {
                    mLog.info("FFMPEG finish");
                }
            });
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
