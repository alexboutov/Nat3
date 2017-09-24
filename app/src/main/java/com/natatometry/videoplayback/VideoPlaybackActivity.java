package com.natatometry.videoplayback;

import android.app.Activity;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.ThumbnailUtils;
import android.media.projection.MediaProjectionManager;
import android.os.Bundle;
import android.os.Handler;
import android.provider.MediaStore;
import android.support.v7.app.AlertDialog;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.androidplot.xy.BoundaryMode;
import com.androidplot.xy.FastLineAndPointRenderer;
import com.androidplot.xy.SimpleXYSeries;
import com.androidplot.xy.StepMode;
import com.androidplot.xy.XYGraphWidget;
import com.androidplot.xy.XYPlot;
import com.github.hiteshsondhi88.libffmpeg.ExecuteBinaryResponseHandler;
import com.github.hiteshsondhi88.libffmpeg.FFmpeg;
import com.github.hiteshsondhi88.libffmpeg.LoadBinaryResponseHandler;
import com.kaopiz.kprogresshud.KProgressHUD;
import com.natatometry.BaseApp;
import com.natatometry.Constants;
import com.natatometry.R;
import com.synnapps.carouselview.CarouselView;
import com.synnapps.carouselview.ImageListener;

import org.apache.log4j.Logger;
import org.videolan.libvlc.IVLCVout;
import org.videolan.libvlc.LibVLC;
import org.videolan.libvlc.Media;
import org.videolan.libvlc.MediaPlayer;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileDescriptor;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.lang.ref.WeakReference;
import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.LinkedList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * Created by Keller on 7/18/2017.
 */

public class VideoPlaybackActivity extends Activity implements IVLCVout.Callback, View.OnClickListener {
    private final static Logger mLog = Logger.getLogger(VideoPlaybackActivity.class);

    protected enum PlaybackState {PB_IDLE, PB_INIT, PB_SCREEN_CAPTURE_PERMISSION, PB_PLAYING, PB_PAUSE, PB_DONE, PB_ERROR};

    private LibVLC libvlc;
    private MediaPlayer mMediaPlayer = null;
    private KProgressHUD mHud;
    private int mVideoWidth;
    private int mVideoHeight;
    private SurfaceView mVideoSurfaceView;
    private SurfaceHolder mVideoSurfaceViewHolder;
    private TextView mTimeLabel;
    private TextView mLinAccelDisp;
    private TextView mVelocityDisp;
    private Button mPlayVideoForSyncButton;
    private Button mSelectSyncPointButton;
    private Button mSelectVideoSyncButton;
    private Button mSelectDataSyncButton;
    private Button mRecordWithOffsetButton;
    private LinearLayout mPbControlButtons;
    private View mVerticalBar;
    private View mHorizontalBar;
    private ImageView mVideoThumbnail;

    private XYPlot mSensorDataPlot = null;
    private SimpleXYSeries mLinAccelHistorySeries = null;
    private SimpleXYSeries mVelocityHistorySeries = null;
    private SimpleXYSeries mPitchHistorySeries = null;
    private SimpleXYSeries mRollHistorySeries = null;

    private ArrayList<LinAccelDataModel> mLinAccelData;
    private int mCurDataPoint;
    private long mSavedVideoTime = 0;
    private long mSavedVideoTimeGlobal = 0;
    private ScheduledFuture<?> mSensorFileReadTask;
    private long mSyncPointTime;
    private int mFrameRate;
    private PlaybackState mPlaybackState;
    private ButterworthFilter mBwFilter;

    private boolean mOneTime;
    private boolean mShowSyncOffset;
    private String mRecordScreenFilePath;
    private int mDataPlaybackRate;
    private int mDataHistorySize;
    private ArrayList<Float> mVideoFrameListTimestamps;
    private ArrayList<Float> mDataFrameListTimestamps;

    private CarouselView mSyncImgsCarousel;
    private ImageListener mSyncImgsCarouselListener;
    private ArrayList<String> mSyncImgFileList;
    private float mDataSyncPointTimestamp;
    private float mSyncOffset;

    private int RATE_DIVIDER = 1;  //playback at rate
    private float SYNC_OFFSET_BASELINE = 0.4f;
    private final float PLOT_LINE_WIDTH = 15.0f;
    private final int DEFAULT_DATA_PLAYBACK_RATE = 50;  //ms
    private final int MS_DATA_ONSCREEN = 2000;  //ms
    private int MAX_RANGE = 35000;  //default, overridden once read in sensor data file
    private boolean DISPLAY_PITCH_DATA = true;
    private boolean DISPLAY_ROLL_DATA = true;

    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.video_playback_activity);

        mVideoSurfaceView = (SurfaceView) findViewById(R.id.video_surfaceView);
        mTimeLabel = (TextView) findViewById(R.id.pb_info);
        mLinAccelDisp = (TextView) findViewById(R.id.pb_lin_accel);
        mVelocityDisp = (TextView) findViewById(R.id.pb_velocity);
        mSensorDataPlot = (XYPlot) findViewById(R.id.avHistoryPlot);
        mVerticalBar = (View) findViewById(R.id.va_vert_bar);
        mHorizontalBar = (View) findViewById(R.id.va_horiz_bar);
        mVideoThumbnail = (ImageView)findViewById(R.id.video_analysis_thumbnail);
        mPlayVideoForSyncButton = (Button)findViewById(R.id.play_for_sync);
        mSelectSyncPointButton = (Button)findViewById(R.id.select_sync_point);
        mSelectVideoSyncButton = (Button)findViewById(R.id.select_video_sync_button);
        mSelectDataSyncButton = (Button)findViewById(R.id.select_data_sync_button);
        mRecordWithOffsetButton = (Button) findViewById(R.id.record_w_offset_button);
        mPbControlButtons = (LinearLayout) findViewById(R.id.video_pb_control_buttons);

        mVideoSurfaceViewHolder = mVideoSurfaceView.getHolder();

        mDataPlaybackRate = getDataPlaybackRate();
        mDataHistorySize = getDataHistorySize();
        mBwFilter = new ButterworthFilter();
        mBwFilter.init(2, 15);

        mSyncImgsCarouselListener = new ImageListener() {
            @Override
            public void setImageForPosition(int position, ImageView imageView) {
                File image = new File(Constants.APP_DIR_ABSOLUTE_PATH, mSyncImgFileList.get(position));
                BitmapFactory.Options options = new BitmapFactory.Options();
                options.inSampleSize = 4;
                Bitmap bitmap = BitmapFactory.decodeFile(image.getAbsolutePath(), options);

                imageView.setImageBitmap(bitmap);
                imageView.setScaleType(ImageView.ScaleType.FIT_CENTER);
            }
        };
        mSyncImgsCarousel = (CarouselView) findViewById(R.id.sync_imgs_carousel);
        mSyncImgsCarousel.setImageListener(mSyncImgsCarouselListener);

        mPlayVideoForSyncButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                mVideoSurfaceView.setOnClickListener(VideoPlaybackActivity.this);
                mVerticalBar.setVisibility(View.GONE);
                mHorizontalBar.setVisibility(View.GONE);
                mVideoSurfaceView.setVisibility(View.VISIBLE);
                mLinAccelDisp.setVisibility(View.GONE);
                mVelocityDisp.setVisibility(View.GONE);
                mVideoThumbnail.setVisibility(View.GONE);

                mSyncOffset = 0;
                setRateDivider(1);
                mShowSyncOffset = true;
                DISPLAY_PITCH_DATA = DISPLAY_ROLL_DATA = false;
                startVideoPlayback(Constants.APP_DIR_ABSOLUTE_PATH + "/" + Constants.RECORD_VIDEO_FILE_NAME, null, false, false);
            }
        });

        mSelectSyncPointButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                mVideoSurfaceView.setOnClickListener(null);
                mMediaPlayer.pause();
                mSyncPointTime = mMediaPlayer.getTime();
                mVideoSurfaceView.setVisibility(View.GONE);
//                mVideoThumbnail.setVisibility(View.VISIBLE);
                mSensorDataPlot.setVisibility(View.VISIBLE);

                mHud = KProgressHUD.create(VideoPlaybackActivity.this)
                        .setStyle(KProgressHUD.Style.SPIN_INDETERMINATE)
                        .setLabel("Creating Images...")
                        .setCancellable(true)
                        .setAnimationSpeed(2)
                        .setDimAmount(0.5f)
                        .show();

                final Handler handler = new Handler();
                handler.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        File dir = new File (Constants.APP_DIR_ABSOLUTE_PATH);

                        if (dir.exists())
                        {
                            File[] files = dir.listFiles();
                            for (File file : files)
                            {
                                String[] fileNameParts = file.getName().split("\\.");
                                if (fileNameParts.length == 2)
                                    try {
                                        if (fileNameParts[1].equals("png"))
                                            file.delete();
                                    } catch (Exception ex) {
                                    }
                            }
                        }

                        createSensorDataImgs();
                        createVideoImgs();
                    }
                }, 1000);
            }
        });

        mSelectVideoSyncButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                mVideoSurfaceView.setOnClickListener(null);
                float videoSyncPointTimestamp = (mSyncPointTime - 500)/1000.0f + mVideoFrameListTimestamps.get(mSyncImgsCarousel.getCurrentItem()-mDataFrameListTimestamps.size());
                mSyncOffset = mDataSyncPointTimestamp - videoSyncPointTimestamp;

                SharedPreferences settings = BaseApp.getContext().getSharedPreferences(Constants.APP_PREFS, 0);
                SharedPreferences.Editor editor = settings.edit();
                editor.putFloat(Constants.APP_PREFS + "." + Constants.RECORD_VIDEO_FILE_NAME, mSyncOffset);
                editor.commit();

                runOnUiThread(new Runnable() {
                    public void run() {
                        Toast.makeText(VideoPlaybackActivity.this, "Setting offset: " + mSyncOffset, Toast.LENGTH_LONG).show();
                    }
                });
            }
        });

        mSelectDataSyncButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                mVideoSurfaceView.setOnClickListener(null);
                mDataSyncPointTimestamp = mDataFrameListTimestamps.get(mSyncImgsCarousel.getCurrentItem());
                mSyncImgsCarousel.setCurrentItem(mDataFrameListTimestamps.size());
            }
        });

        mRecordWithOffsetButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                mVideoSurfaceView.setOnClickListener(null);
                mVerticalBar.setVisibility(View.VISIBLE);
                mHorizontalBar.setVisibility(View.VISIBLE);
                mLinAccelDisp.setVisibility(View.VISIBLE);
                mVelocityDisp.setVisibility(View.VISIBLE);
                mVideoSurfaceView.setVisibility(View.VISIBLE);
                mSyncImgsCarousel.setVisibility(View.GONE);
                SharedPreferences settings = BaseApp.getContext().getSharedPreferences(Constants.APP_PREFS, 0);
                mSyncOffset = settings.getFloat(Constants.APP_PREFS + "." + Constants.RECORD_VIDEO_FILE_NAME, 0);

                setRateDivider(1);
                mShowSyncOffset = false;
                mPbControlButtons.setVisibility(View.GONE);

                if ((mPlaybackState == PlaybackState.PB_PLAYING) || (mPlaybackState == PlaybackState.PB_PAUSE)) {
                    stopPlayback();
                }

                File vidFile = new File(Constants.APP_DIR_ABSOLUTE_PATH + "/" + Constants.SYNC_VIDEO_FILE_W_OFFSET);
                vidFile.delete();

                final Handler handler = new Handler();
                handler.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        mVideoThumbnail.setVisibility(View.GONE);
                    }
                }, 1000);

                AlertDialog.Builder builder = new AlertDialog.Builder(VideoPlaybackActivity.this);
                builder.setTitle("Display Pitch & Roll?");

                builder.setPositiveButton("YES", new DialogInterface.OnClickListener() {

                    public void onClick(DialogInterface dialog, int which) {
                        DISPLAY_PITCH_DATA = DISPLAY_ROLL_DATA = true;
                        clearPlot();
                        addPlotSeries();
                        baselinePlot();
//                        DateFormat fileFormat =
//                                new SimpleDateFormat("'fb_'yyyy-MM-dd-HH-mm-ss'.mp4'", Locale.US);
//                        String outputName = fileFormat.format(new Date());

                        startVideoPlayback(Constants.APP_DIR_ABSOLUTE_PATH + "/" + Constants.RECORD_VIDEO_FILE_NAME,
                                Constants.APP_DIR_ABSOLUTE_PATH + "/" + Constants.SYNC_VIDEO_FILE_W_OFFSET, true, true);
                        dialog.dismiss();
                    }
                });

                builder.setNegativeButton("NO", new DialogInterface.OnClickListener() {

                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        DISPLAY_PITCH_DATA = DISPLAY_ROLL_DATA = false;
                        clearPlot();
                        addPlotSeries();
                        baselinePlot();
//                        DateFormat fileFormat =
//                                new SimpleDateFormat("'fb_'yyyy-MM-dd-HH-mm-ss'.mp4'", Locale.US);
//                        String outputName = fileFormat.format(new Date());

                        startVideoPlayback(Constants.APP_DIR_ABSOLUTE_PATH + "/" + Constants.RECORD_VIDEO_FILE_NAME,
                                Constants.APP_DIR_ABSOLUTE_PATH + "/" + Constants.SYNC_VIDEO_FILE_W_OFFSET, true, true);
                        dialog.dismiss();
                    }
                });

                AlertDialog alert = builder.create();
                alert.show();
            }
        });

        // setup the graph
        mLinAccelHistorySeries = new SimpleXYSeries("");
        mLinAccelHistorySeries.useImplicitXVals();
        mVelocityHistorySeries = new SimpleXYSeries("");
        mVelocityHistorySeries.useImplicitXVals();
        mPitchHistorySeries = new SimpleXYSeries("");
        mPitchHistorySeries.useImplicitXVals();
        mRollHistorySeries = new SimpleXYSeries("");
        mRollHistorySeries.useImplicitXVals();


        addPlotSeries();

//        mSensorDataPlot.setDomainStepMode(StepMode.INCREMENT_BY_VAL);
        mSensorDataPlot.setDomainStepMode(StepMode.SUBDIVIDE);
        getVideoFrameRate();
//        HISTORY_SIZE = Math.round(2 * mFrameRate);  //2 seconds of data
//        mSensorDataPlot.setDomainStepValue(HISTORY_SIZE / 10.0f);

        mSensorDataPlot.setRangeBoundaries(-MAX_RANGE, MAX_RANGE, BoundaryMode.FIXED);
        mSensorDataPlot.setDomainStepValue(mDataHistorySize);
        mSensorDataPlot.setLinesPerRangeLabel(3);
        mSensorDataPlot.getDomainTitle().pack();
        mSensorDataPlot.getRangeTitle().pack();
        mSensorDataPlot.getGraph().getLineLabelStyle(XYGraphWidget.Edge.LEFT).
                setFormat(new DecimalFormat("#"));
        mSensorDataPlot.getGraph().getLineLabelStyle(XYGraphWidget.Edge.BOTTOM).
                setFormat(new DecimalFormat("#"));

        /* make the background transparent */
        XYGraphWidget widget = mSensorDataPlot.getGraph();
        mSensorDataPlot.setLayerType(View.LAYER_TYPE_SOFTWARE, null);

        int color = Color.argb(0, 255, 255, 255);
        mSensorDataPlot.getBorderPaint().setColor(color);
        mSensorDataPlot.getBackgroundPaint().setColor(color);
        widget.getBackgroundPaint().setColor(color);
        widget.getGridBackgroundPaint().setColor(color);
        widget.getDomainGridLinePaint().setColor(color);
        widget.getRangeGridLinePaint().setColor(color);
        widget.getRangeSubGridLinePaint().setColor(color);
        widget.getDomainOriginLinePaint().setColor(color);
        widget.getRangeOriginLinePaint().setColor(color);
        mSensorDataPlot.getLegend().setVisible(false);

        XYGraphWidget.LineLabelStyle lls = new XYGraphWidget.LineLabelStyle();
        lls.getPaint().setColor(color);
        widget.setLineLabelStyle(XYGraphWidget.Edge.BOTTOM, lls);
        widget.setLineLabelStyle(XYGraphWidget.Edge.LEFT, lls);

        /* parse the sensor data file */
        mLinAccelData = parseDataFile(Constants.APP_DIR_ABSOLUTE_PATH + "/" + Constants.VELOCITY_SENSOR_DATA_FILENAME);
        if (mLinAccelData != null) {
            mCurDataPoint = 0;
            mPlaybackState = PlaybackState.PB_INIT;
        }

        /* display a thumbnail of the video */
        File videoFile = new File(Constants.APP_DIR_ABSOLUTE_PATH + "/" + Constants.RECORD_VIDEO_FILE_NAME);
        Bitmap bMap = ThumbnailUtils.createVideoThumbnail(videoFile.getAbsolutePath(), MediaStore.Video.Thumbnails.FULL_SCREEN_KIND);
        mVideoThumbnail.setImageBitmap(bMap);

        Thread thread = new Thread() {
            @Override
            public void run() {
                FFmpeg ffmpeg = FFmpeg.getInstance(VideoPlaybackActivity.this);
                try {
                    ffmpeg.loadBinary(new LoadBinaryResponseHandler() {

                        @Override
                        public void onStart() {
                        }

                        @Override
                        public void onFailure() {}

                        @Override
                        public void onSuccess() {
                        }

                        @Override
                        public void onFinish() {}
                    });
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
        };

        thread.start();
    }

    @Override
    public void onResume() {
        super.onResume();
    }

    @Override
    public void onPause() {
        stopPlayback();
        super.onPause();
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        releasePlayer();
        stopService(new Intent(VideoPlaybackActivity.this, ScreenCaptureService.class));
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        setSize(mVideoWidth, mVideoHeight);
    }

    @Override
    public void onClick(View v) {
//        if (mSync) {
        if (mPlaybackState == PlaybackState.PB_PLAYING) {
            mMediaPlayer.pause();
            mPlaybackState = PlaybackState.PB_PAUSE;
        }
        else if (mPlaybackState == PlaybackState.PB_PAUSE) {
//                restartSyncPlayback();
            mMediaPlayer.play();
            mPlaybackState = PlaybackState.PB_PLAYING;
        }
//        }
    }

    private void startVideoPlayback(String playVideoFilePath, String recordScreenFilePath, boolean recordScreen, boolean sensorPlayback) {
        createPlayer(playVideoFilePath);
        mVideoThumbnail.setVisibility(View.GONE);
        mRecordScreenFilePath = recordScreenFilePath;

        if (recordScreen) {
            mPlaybackState = PlaybackState.PB_SCREEN_CAPTURE_PERMISSION;

            // This initiates a prompt dialog for the user to confirm screen projection.
            MediaProjectionManager mediaProjectionManager =
                    (MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE);
            Intent intent = mediaProjectionManager.createScreenCaptureIntent();
            startActivityForResult(intent, ScreenCaptureService.REQUEST_MEDIA_PROJECTION);
        } else {
            mPlaybackState = PlaybackState.PB_PLAYING;
            if (sensorPlayback)
                startSensorPlayback();
            mMediaPlayer.play();
        }
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == ScreenCaptureService.REQUEST_MEDIA_PROJECTION) {
            if (resultCode == Activity.RESULT_OK) {
                startService(ScreenCaptureService.newIntent(VideoPlaybackActivity.this, resultCode, data, mRecordScreenFilePath));
            } else {
                Toast.makeText(VideoPlaybackActivity.this, "User cancelled screen recording", Toast.LENGTH_SHORT).show();
            }
            startSensorPlayback();
            mMediaPlayer.play();
            mPlaybackState = PlaybackState.PB_PLAYING;
        }
    }

    private void stopPlayback() {
        if ((mPlaybackState == PlaybackState.PB_PLAYING) || (mPlaybackState == PlaybackState.PB_PAUSE)) {
            mMediaPlayer.stop();
            stopSensorPlayback();
        } else if (mPlaybackState != PlaybackState.PB_SCREEN_CAPTURE_PERMISSION) {
            releasePlayer();
        }
        stopService(new Intent(VideoPlaybackActivity.this, ScreenCaptureService.class));
        mPlaybackState = PlaybackState.PB_DONE;
    }

    private long initTime;

    private void startSensorPlayback() {
        mSavedVideoTime = 0;
        mOneTime = true;
        mSavedVideoTimeGlobal = System.currentTimeMillis();
        mCurDataPoint = 0;
        mCurDataPoint++;

        ScheduledExecutorService scheduler =
                Executors.newSingleThreadScheduledExecutor();

        mSensorFileReadTask = scheduler.scheduleAtFixedRate
                (new Runnable() {
                    public void run() {
                        try {
                            if (mOneTime) {
                                baselinePlot();

                                while (!mMediaPlayer.isPlaying());

                                initTime = System.currentTimeMillis();
                                /* setup start time for the video playback and catch up the sensor data */
                                long startTime=0;

//                                if (mSyncTurnOnly)
//                                    startTime = mTurnTime;
//                                else
//                                    startTime = mStartTime;
//                                mMediaPlayer.setTime(startTime);

                                LinAccelDataModel data;
                                float convertedSensorTimestamp;

                                /* display the initial data points to catch up to the start time */
                                do {
                                    data = mLinAccelData.get(mCurDataPoint);
                                    convertedSensorTimestamp = convertSensorTimeToVideoTime(data.timestamp);

//                                    if (convertedSensorTimestamp < startTime*0.001f) {
//                                        addDataPoint(data, mDataHistorySize/2);
//                                    }
                                    mCurDataPoint++;
                                } while ((mCurDataPoint < mLinAccelData.size()) && (convertedSensorTimestamp < startTime*0.001f));

                                mSensorDataPlot.redraw();
                                mOneTime = false;
                                return;
                            }

                            long videoPlayerTime = mMediaPlayer.getTime();

                            /* interpolate timestamp because the vlc player doesn't update playback time in real time */
                            if (mMediaPlayer.isPlaying()) {
                                long curTime = System.currentTimeMillis();
                                if ((mSavedVideoTime == videoPlayerTime) && (mSavedVideoTime != 0)) {
                                    videoPlayerTime += (long) ((float) (curTime - mSavedVideoTimeGlobal) / RATE_DIVIDER);
                                } else {
                                    mSavedVideoTime = videoPlayerTime;
                                    mSavedVideoTimeGlobal = curTime;
                                }

                                /* display the data */
                                float videoTimestamp = videoPlayerTime * 0.001f;    //to float

                                if (mCurDataPoint < mLinAccelData.size()) {
                                    float convertedSensorTimestamp;
                                    LinAccelDataModel data = null;

                                    data = mLinAccelData.get(mCurDataPoint);
                                    convertedSensorTimestamp = convertSensorTimeToVideoTime(data.timestamp);

                                    if (mCurDataPoint > (mDataHistorySize / 2)) {
                                        do {
                                            mLinAccelHistorySeries.clear();
                                            mVelocityHistorySeries.clear();
                                            mPitchHistorySeries.clear();
                                            mRollHistorySeries.clear();
                                            for (int i = mDataHistorySize / 2; i > 0; i--) {
                                                data = mLinAccelData.get(mCurDataPoint - i);
                                                addFirstDataPoint(data);
                                            }
                                            for (int i = 0; i < mDataHistorySize / 2; i++) {
                                                data = mLinAccelData.get(mCurDataPoint + i);
                                                addFirstDataPoint(data);
                                            }
                                            mSensorDataPlot.redraw();

                                            final String laStr = String.format("Accel: %4.2f", data.linAccel);
                                            final String velocityStr = String.format("Velocity: %4.2f", data.velocity);
                                            runOnUiThread(new Runnable() {
                                                public void run() {
                                                    mLinAccelDisp.setText(laStr);
                                                    mVelocityDisp.setText(velocityStr);
                                                }
                                            });

                                            if (convertedSensorTimestamp < videoTimestamp)
                                                mCurDataPoint++;
                                            data = mLinAccelData.get(mCurDataPoint);
                                            convertedSensorTimestamp = convertSensorTimeToVideoTime(data.timestamp);
                                        }
                                        while ((mCurDataPoint < mLinAccelData.size()) && (convertedSensorTimestamp < videoTimestamp));

                                        //                                    if (data.timestamp < (System.currentTimeMillis()-initTime+mStartTime)/1000.0f) //check against real time
//                                        final String tsStr = String.format("%.2f\n%.2f\n%.2f", videoTimestamp, data.timestamp + SYNC_OFFSET_BASELINE + SYNC_FUDGE_FACTOR,
//                                                offset);
                                        //                                    final String tsStr = String.format("%.2f\n%.2f\n%.2f", videoTimestamp, data.timestamp + SYNC_OFFSET_BASELINE + SYNC_FUDGE_FACTOR, (System.currentTimeMillis()-initTime+mStartTime)/1000.0f);
                                        //                                    final String tsStr = String.format("%.2f", videoTimestamp - data.timestamp - SYNC_OFFSET_BASELINE - SYNC_FUDGE_FACTOR);
                                        //                                    final String tsStr = String.format("%.2f", mMediaPlayer.getTime()/1000.0f);
                                        if (mShowSyncOffset) {
                                            final String tsStr = String.format("%.2f\n%.2f", videoTimestamp, -mSyncOffset);
                                            runOnUiThread(new Runnable() {
                                                public void run() {
                                                    mTimeLabel.setText(tsStr);
                                                }
                                            });
                                        } else {
                                            final String tsStr = String.format("%.2f", videoTimestamp);
                                            runOnUiThread(new Runnable() {
                                                public void run() {
                                                    mTimeLabel.setText(tsStr);
                                                }
                                            });
                                        }
                                    } else {
                                        mCurDataPoint++;
                                    }

//                                    /* determine how many data points need to be added to keep up with the video */
//                                    numInterpolatedDataPts = numExpectedDataPts - actNumDataPts;
//
//                                    for (int i = 0; i < actNumDataPts; i++) {
//                                        data = mLinAccelData.get(mCurDataPoint);
//                                        mCurDataPoint++;
//                                        addDataPoint(data.linAccel, data.pitch, data.roll);
//
////                                        final String tsStr = String.format("%.2f", data.timestamp);
////                                        runOnUiThread(new Runnable() {
////                                            public void run() {
////                                                mTimeLabel.setText(tsStr);
////                                            }
////                                        });
////                                        final String tsStr = String.format("%.2f\n%.2f", videoPlayerTime/1000.0f, data.timestamp);
//                                        final String tsStr = String.format("%.2f\n%.2f\n%.2f", videoPlayerTime/1000.0f, data.timestamp, (System.currentTimeMillis()-initTime+mStartTime)/1000.0f);
//                                        runOnUiThread(new Runnable() {
//                                            public void run() {
//                                                mTimeLabel.setText(tsStr);
//                                            }
//                                        });
//
////                                        if (numInterpolatedDataPts > 0) {
////                                            addDataPoint(data.linAccel, data.pitch, data.roll);
////                                            numInterpolatedDataPts--;
////                                        }
//                                    }
//                                    if (actNumDataPts > 0) {
//                                        mSensorDataPlot.redraw();
//                                        mLastSensorTimestamp = data.timestamp;
//                                    }
                                }
                            }
                        } catch (Exception ex) {
                            ex.printStackTrace();
                        }
                    }
                }, 0, mDataPlaybackRate, TimeUnit.MILLISECONDS);
    }

    private void restartSyncPlayback() {
        stopPlayback();
        clearPlot();
        addPlotSeries();
        baselinePlot();
        startSensorPlayback();
        mMediaPlayer.play();
    }

    private void addDataPoint(LinAccelDataModel data, int index) {
        // add the last sample to the data history
//        mLinAccelHistorySeries.addLast(null, data.linAccel);
        LinkedList<Number> laVals = mLinAccelHistorySeries.getyVals();
        laVals.add(index, data.linAccelDisp);
//        laVals.add(index, data.bwFiltLinAccel);

        // get rid the oldest sample in history
        if (mLinAccelHistorySeries.size() > mDataHistorySize) {
            mLinAccelHistorySeries.removeLast();
        }

        if (DISPLAY_PITCH_DATA) {
            // add the last sample to the data history
//            mPitchHistorySeries.addLast(null, data.pitch);
            LinkedList<Number> pitchVals = mPitchHistorySeries.getyVals();
            pitchVals.add(index, data.pitch);
            if (mPitchHistorySeries.size() > mDataHistorySize) {
                mPitchHistorySeries.removeLast();
            }
        }

        if (DISPLAY_ROLL_DATA) {
            // add the last sample to the data history
//            mRollHistorySeries.addLast(null, data.roll);
            LinkedList<Number> rollVals = mRollHistorySeries.getyVals();
            rollVals.add(index, data.roll);
            if (mRollHistorySeries.size() > mDataHistorySize) {
                mRollHistorySeries.removeLast();
            }
        }
    }

    private void addFirstDataPoint(LinAccelDataModel data) {
        // add the last sample to the data history
        mLinAccelHistorySeries.addLast(null, data.linAccelDisp);
//        mLinAccelHistorySeries.addLast(null, data.bwFiltLinAccel);
        // get rid the oldest sample in history
        if (mLinAccelHistorySeries.size() > mDataHistorySize) {
            mLinAccelHistorySeries.removeFirst();
        }

        mVelocityHistorySeries.addLast(null, data.velocityDisp);
        // get rid the oldest sample in history
        if (mVelocityHistorySeries.size() > mDataHistorySize) {
            mVelocityHistorySeries.removeFirst();
        }

        if (DISPLAY_PITCH_DATA) {
            // add the last sample to the data history
            mPitchHistorySeries.addLast(null, data.pitch);
            if (mPitchHistorySeries.size() > mDataHistorySize) {
                mPitchHistorySeries.removeFirst();
            }
        }

        if (DISPLAY_ROLL_DATA) {
            // add the last sample to the data history
            mRollHistorySeries.addLast(null, data.roll);
            if (mRollHistorySeries.size() > mDataHistorySize) {
                mRollHistorySeries.removeFirst();
            }
        }
    }

    private void addLastDataPoint(LinAccelDataModel data) {
        mLinAccelHistorySeries.addFirst(null, data.linAccelDisp);
//        mLinAccelHistorySeries.addFirst(null, data.bwFiltLinAccel);
        if (DISPLAY_PITCH_DATA)
            mPitchHistorySeries.addFirst(null, data.pitch);
        if (DISPLAY_ROLL_DATA)
            mRollHistorySeries.addFirst(null, data.roll);

        mLinAccelHistorySeries.removeLast();
        if (DISPLAY_PITCH_DATA)
            mPitchHistorySeries.removeLast();
        if (DISPLAY_ROLL_DATA)
            mRollHistorySeries.removeLast();
    }

    private void clearPlot() {
        mSensorDataPlot.clear();
        mLinAccelHistorySeries.clear();
        mVelocityHistorySeries.clear();
        mPitchHistorySeries.clear();
        mRollHistorySeries.clear();
    }

    private void addPlotSeries() {
        FastLineAndPointRenderer.Formatter lpf;

        lpf = new FastLineAndPointRenderer.Formatter(Color.argb(100, 100, 0, 0), null, null);
        lpf.getLinePaint().setStrokeWidth(PLOT_LINE_WIDTH);
        mSensorDataPlot.addSeries(mLinAccelHistorySeries, lpf);

        lpf = new FastLineAndPointRenderer.Formatter(Color.argb(100, 0, 0, 0), null, null);
        lpf.getLinePaint().setStrokeWidth(PLOT_LINE_WIDTH);
        mSensorDataPlot.addSeries(mVelocityHistorySeries, lpf);

        if (DISPLAY_PITCH_DATA) {
            lpf = new FastLineAndPointRenderer.Formatter(Color.argb(100, 0, 100, 0), null, null);
            lpf.getLinePaint().setStrokeWidth(PLOT_LINE_WIDTH);
            mSensorDataPlot.addSeries(mPitchHistorySeries, lpf);
        }

        if (DISPLAY_ROLL_DATA) {
            lpf = new FastLineAndPointRenderer.Formatter(Color.argb(100, 0, 0, 100), null, null);
            lpf.getLinePaint().setStrokeWidth(PLOT_LINE_WIDTH);
            mSensorDataPlot.addSeries(mRollHistorySeries, lpf);
        }
    }

    private void baselinePlot() {

        for (int i = 0; i < 3 * mDataHistorySize; i++) {
            mLinAccelHistorySeries.addLast(null, MAX_RANGE);
            if (mLinAccelHistorySeries.size() > mDataHistorySize) {
                mLinAccelHistorySeries.removeFirst();
            }

            mVelocityHistorySeries.addLast(null, MAX_RANGE);
            if (mVelocityHistorySeries.size() > mDataHistorySize) {
                mVelocityHistorySeries.removeFirst();
            }

            if (DISPLAY_PITCH_DATA) {
                mPitchHistorySeries.addLast(null, MAX_RANGE);
                if (mPitchHistorySeries.size() > mDataHistorySize) {
                    mPitchHistorySeries.removeFirst();
                }
            }

            if (DISPLAY_ROLL_DATA) {
                mRollHistorySeries.addLast(null, MAX_RANGE);
                if (mRollHistorySeries.size() > mDataHistorySize) {
                    mRollHistorySeries.removeFirst();
                }
            }
        }
        mSensorDataPlot.redraw();
    }

    private void stopSensorPlayback() {
        if (mSensorFileReadTask != null)
            mSensorFileReadTask.cancel(true);
        stopService(new Intent(VideoPlaybackActivity.this, ScreenCaptureService.class));
    }

    private float convertSensorTimeToVideoTime(float sensorTimestamp) {
//        return sensorTimestamp + SYNC_FUDGE_FACTOR + SYNC_OFFSET_BASELINE;
        return sensorTimestamp - mSyncOffset;
    }

    /*************
     * Surface
     *************/
    private void setSize(int width, int height) {
        mVideoWidth = width;
        mVideoHeight = height;
        if (mVideoWidth * mVideoHeight <= 1)
            return;

        if (mVideoSurfaceViewHolder == null || mVideoSurfaceView == null)
            return;

        // get screen size
        int w = getWindow().getDecorView().getWidth();
        int h = getWindow().getDecorView().getHeight();

        // getWindow().getDecorView() doesn't always take orientation into
        // account, we have to correct the values
        boolean isPortrait = getResources().getConfiguration().orientation == Configuration.ORIENTATION_PORTRAIT;
        if (w > h && isPortrait || w < h && !isPortrait) {
            int i = w;
            w = h;
            h = i;
        }

        float videoAR = (float) mVideoWidth / (float) mVideoHeight;
        float screenAR = (float) w / (float) h;

        if (screenAR < videoAR)
            h = (int) (w / videoAR);
        else
            w = (int) (h * videoAR);

        // force surface buffer size
        mVideoSurfaceViewHolder.setFixedSize(mVideoWidth, mVideoHeight);

        // set display size
        ViewGroup.LayoutParams lp = mVideoSurfaceView.getLayoutParams();
        lp.width = w;
        lp.height = h;
        mVideoSurfaceView.setLayoutParams(lp);
        mVideoSurfaceView.invalidate();
    }

    /*************
     * Player
     *************/

    private void createPlayer(String media) {
        releasePlayer();
        try {
            // Create LibVLC
            libvlc = new LibVLC(VideoPlaybackActivity.this);
//            libvlc.setOnHardwareAccelerationError(this);
            mVideoSurfaceViewHolder.setKeepScreenOn(true);

            // Create media player
            mMediaPlayer = new MediaPlayer(libvlc);
            mMediaPlayer.setEventListener(mPlayerListener);

            // Set up video output
            final IVLCVout vout = mMediaPlayer.getVLCVout();
            vout.setVideoView(mVideoSurfaceView);
            vout.addCallback(this);
            vout.attachViews();

            Media m = new Media(libvlc, media);
//            m.setHWDecoderEnabled(true,true);
            m.setHWDecoderEnabled(false, false);
            mMediaPlayer.setMedia(m);
            mMediaPlayer.setRate(1.0f/RATE_DIVIDER);
        } catch (Exception e) {
            e.printStackTrace();
            Toast.makeText(VideoPlaybackActivity.this, "Error creating media player!", Toast.LENGTH_LONG).show();
        }
    }

    // TODO: handle this cleaner
    private void releasePlayer() {
        if (libvlc == null)
            return;
        mMediaPlayer.stop();
        final IVLCVout vout = mMediaPlayer.getVLCVout();
        vout.removeCallback(this);
        vout.detachViews();
//        mVideoSurfaceViewHolder = null;
        libvlc.release();
        libvlc = null;

        mVideoWidth = 0;
        mVideoHeight = 0;
    }

    private void getVideoFrameRate() {
        MediaExtractor extractor = new MediaExtractor();
        mFrameRate = 30; //may be default
        File file = new File(Constants.APP_DIR_ABSOLUTE_PATH + "/" + Constants.RECORD_VIDEO_FILE_NAME);
        FileInputStream fis = null;

        try {
            //Adjust data source as per the requirement if file, URI, etc.
            fis = new FileInputStream(file);
            FileDescriptor fd = fis.getFD();
            extractor.setDataSource(fd);

            int numTracks = extractor.getTrackCount();
            for (int i = 0; i < numTracks; ++i) {
                MediaFormat format = extractor.getTrackFormat(i);
                String mime = format.getString(MediaFormat.KEY_MIME);
                if (mime.startsWith("video/")) {
                    if (format.containsKey(MediaFormat.KEY_FRAME_RATE)) {
                        mFrameRate = format.getInteger(MediaFormat.KEY_FRAME_RATE);
                    }
                }
            }
        } catch (IOException e) {
            e.printStackTrace();
        }finally {
            //Release stuff
            extractor.release();
        }
        mLog.info("Video frame rate: " + mFrameRate);
    }

    /*************
     * Events
     *************/

    private MediaPlayer.EventListener mPlayerListener = new MyPlayerListener(this);

    @Override
    public void onNewLayout(IVLCVout vout, int width, int height, int visibleWidth, int visibleHeight, int sarNum, int sarDen) {
        if (width * height == 0)
            return;

        // store video size
        mVideoWidth = width;
        mVideoHeight = height;
        setSize(mVideoWidth, mVideoHeight);
    }

    @Override
    public void onSurfacesCreated(IVLCVout vout) {

    }

    @Override
    public void onSurfacesDestroyed(IVLCVout vout) {

    }

    private class MyPlayerListener implements MediaPlayer.EventListener {
        private WeakReference<VideoPlaybackActivity> mOwner;

        public MyPlayerListener(VideoPlaybackActivity owner) {
            mOwner = new WeakReference<VideoPlaybackActivity>(owner);
        }

        @Override
        public void onEvent(MediaPlayer.Event event) {
            VideoPlaybackActivity player = mOwner.get();

            switch (event.type) {
                case MediaPlayer.Event.EndReached:
                    mPlaybackState = PlaybackState.PB_DONE;
                    stopSensorPlayback();
                    mMediaPlayer.stop();
                    stopService(new Intent(VideoPlaybackActivity.this, ScreenCaptureService.class));
                    mPbControlButtons.setVisibility(View.VISIBLE);
//                    final Handler handler = new Handler();
//                    handler.postDelayed(new Runnable() {
//                        @Override
//                        public void run() {
//                            cutVideoToStartTime();
//                        }
//                    }, 2000);  //delay to give file time to close
                    break;
                case MediaPlayer.Event.Playing:
                case MediaPlayer.Event.Paused:
                case MediaPlayer.Event.Stopped:
                default:
                    break;
            }
        }
    }

    @Override
    public void onHardwareAccelerationError(IVLCVout vlcVout) {
        // Handle errors with hardware acceleration
        mLog.error("Error with hardware acceleration");
        this.releasePlayer();
        Toast.makeText(VideoPlaybackActivity.this, "Error with hardware acceleration", Toast.LENGTH_LONG).show();
    }


    private ArrayList<LinAccelDataModel> parseDataFile(String filePath) {

        ArrayList<LinAccelDataModel> dataList = new ArrayList<>();
        float maxLinAccel = -Float.MAX_VALUE;
        float minLinAccel = Float.MAX_VALUE;
        int dataFilt = 0;

        try {
            // Open the file
            FileInputStream fstream =
                    new FileInputStream(Constants.APP_DIR_ABSOLUTE_PATH + "/" + Constants.VELOCITY_SENSOR_DATA_FILENAME);
            BufferedReader br = new BufferedReader(new InputStreamReader(fstream));
            String strLine;

            //Read File Line By Line and look for the flash time in the sensor data
            while ((strLine = br.readLine()) != null) {
                dataFilt++;
                dataFilt %= 5;
                if (dataFilt == 0) {
                    LinAccelDataModel linAccelData = new LinAccelDataModel();
                    String[] sensorData = strLine.split(",");

                    linAccelData.timestamp = Float.parseFloat(sensorData[0]);

                    float linAccelVals[] = new float[3];
                    linAccelVals[0] = Float.parseFloat(sensorData[2]);
                    linAccelVals[1] = Float.parseFloat(sensorData[3]);
                    linAccelVals[2] = Float.parseFloat(sensorData[4]);

                    linAccelData.linAccelDisp = (float) Math.sqrt(linAccelVals[0] * linAccelVals[0] +
                            linAccelVals[1] * linAccelVals[1] + linAccelVals[2] * linAccelVals[2]) * 100.0f;
                    if (linAccelData.linAccelDisp < minLinAccel)
                        minLinAccel = linAccelData.linAccelDisp;
                    if (linAccelData.linAccelDisp > maxLinAccel)
                        maxLinAccel = linAccelData.linAccelDisp;

                    linAccelData.linAccel = (float) Math.sqrt(linAccelVals[0] * linAccelVals[0] +
                            linAccelVals[1] * linAccelVals[1] + linAccelVals[2] * linAccelVals[2]);

                    linAccelData.pitch = Float.parseFloat(sensorData[5]);
                    linAccelData.roll = Float.parseFloat(sensorData[6]);

                    linAccelData.velocityDisp = Float.parseFloat(sensorData[8]) * 100.0f;
                    linAccelData.velocity = Float.parseFloat(sensorData[8]);

                    dataList.add(linAccelData);
                }
            }

            br.close();
        } catch (Exception ex) {
            ex.printStackTrace();
        }

        /* determine the max of the linear accel data and adjust everything accordingly */
        MAX_RANGE = (int) (0.9f * maxLinAccel);

        float sumTimestampDiff = 0;
        int count = 0;

        for (int i=0; i < dataList.size(); i++) {
            LinAccelDataModel data = dataList.get(i);

            data.pitch *= MAX_RANGE / 90.0f;
            data.roll *= MAX_RANGE / 180.0f;

//            if (i > 2) {
//                LinAccelDataModel prevData = dataList.get(i-1);
//                LinAccelDataModel prevPrevData = dataList.get(i-2);
//
//                sumTimestampDiff += data.timestamp - prevData.timestamp;
//                count++;
//
//                data.bwFiltLinAccel = (float)(mBwFilter.a0*data.linAccel +
//                        mBwFilter.a1*prevData.linAccel + mBwFilter.a2*prevPrevData.linAccel +
//                        mBwFilter.b1*prevData.bwFiltLinAccel + mBwFilter.b2*prevPrevData.bwFiltLinAccel);
//            }
        }

//        float timestampDiffAvg = sumTimestampDiff/count;
//        int numDataPtsPerTenth = (int)Math.ceil((double)(0.1f / timestampDiffAvg));
//
//        for (int i=numDataPtsPerTenth; i < dataList.size(); i++) {
//            LinAccelDataModel data = dataList.get(i);
//            LinAccelDataModel prevData = dataList.get(i-numDataPtsPerTenth);
//
//            prevData.bwFiltLinAccel = data.bwFiltLinAccel;
//        }

        /* adjust the plot range */
        mSensorDataPlot.setRangeBoundaries(-MAX_RANGE, MAX_RANGE, BoundaryMode.FIXED);

        return dataList;
    }

    private int getDataPlaybackRate() {
        return DEFAULT_DATA_PLAYBACK_RATE * RATE_DIVIDER;
    }

    private int getDataHistorySize() {
        return (MS_DATA_ONSCREEN / (DEFAULT_DATA_PLAYBACK_RATE / RATE_DIVIDER));
    }

    private void  setRateDivider(int rateDivider) {
        RATE_DIVIDER = rateDivider;
//        mDataPlaybackRate = getDataPlaybackRate();
//        mDataHistorySize = getDataHistorySize();
//        mSensorDataPlot.setDomainStepValue(mDataHistorySize);
    }

    private void createSensorDataImgs() {
        int outFileNum = 0;
        DisplayMetrics metrics = new DisplayMetrics();
        getWindowManager().getDefaultDisplay().getMetrics(metrics);

        int height = metrics.heightPixels;
        int width = metrics.widthPixels;

        mSensorDataPlot.getGraph().getBackgroundPaint().setColor(Color.WHITE);
        DISPLAY_PITCH_DATA = DISPLAY_ROLL_DATA = true;
        mDataFrameListTimestamps = new ArrayList<Float>();

        for (int curDataPoint = 0; curDataPoint < mLinAccelData.size(); curDataPoint++) {
            try {
                LinAccelDataModel data = mLinAccelData.get(curDataPoint);

                if ((data.timestamp > (mSyncPointTime/1000.0f - SYNC_OFFSET_BASELINE - 0.55f)) && (data.timestamp < (mSyncPointTime/1000.0f - SYNC_OFFSET_BASELINE + 0.55f))) {
                    if (curDataPoint > (mDataHistorySize / 2)) {
                        mLinAccelHistorySeries.clear();
                        mVelocityHistorySeries.clear();
                        mPitchHistorySeries.clear();
                        mRollHistorySeries.clear();
                        for (int i = mDataHistorySize / 2; i > 0; i--) {
                            data = mLinAccelData.get(curDataPoint - i);
                            addFirstDataPoint(data);
                        }
                        for (int i = 0; i < mDataHistorySize / 2; i++) {
                            data = mLinAccelData.get(curDataPoint + i);
                            addFirstDataPoint(data);
                        }
                        mSensorDataPlot.setDrawingCacheEnabled(true);
                        mSensorDataPlot.buildDrawingCache(true);
                        Bitmap cache = mSensorDataPlot.getDrawingCache();
                        if (cache != null) {
                            Bitmap b = Bitmap.createBitmap(cache);
                            mSensorDataPlot.redraw();
                            Canvas c = new Canvas(b);
                            Paint p = new Paint();
                            p.setStrokeWidth(10.0f);
                            p.setColor(Color.BLUE);
                            c.drawLine(width / 2, 0, width / 2, height, p);
                            String filename = String.format(Constants.APP_DIR_ABSOLUTE_PATH + "/%04d.png", outFileNum++);
                            mLog.info("Timestamp: " + data.timestamp);
                            mLog.info("Creating plot file: " + filename);
                            FileOutputStream fos = new FileOutputStream(filename, true);
                            b.compress(Bitmap.CompressFormat.PNG, 100, fos);
                            try {
                                fos.close();
                            } catch (Exception ex) {
                                ex.printStackTrace();
                            }
                        } else {
                            mLog.error("Couldn't get image from sensor data plot!");
                        }
                        data = mLinAccelData.get(curDataPoint);
                        mDataFrameListTimestamps.add(data.timestamp);
                        mSensorDataPlot.setDrawingCacheEnabled(false); // clear drawing cache
                    }
                }
            } catch (Exception ex) {
                ex.printStackTrace();
            }
        }
        int color = Color.argb(0, 255, 255, 255);
        mSensorDataPlot.getGraph().getBackgroundPaint().setColor(color);
    }

    private void createVideoImgs() {
        mVideoFrameListTimestamps = new ArrayList<Float>();

        final String[] cmd = new String[11];
        float time = (mSyncPointTime - 500)/1000.0f;
        int tenths = (int)Math.round((time - Math.floor(time))*10);
        int minutes = (int)Math.floor(time / 60.0f);
        int seconds = (int)(time - minutes*60);

        if (tenths == 10)
        {
            seconds++;
            tenths = 0;
        }

        cmd[0] = "-i";
        cmd[1] = Constants.APP_DIR_ABSOLUTE_PATH + "/" + Constants.RECORD_VIDEO_FILE_NAME;
        cmd[2] = "-ss";
        cmd[3] = String.format("00:00:%1$02d.%2$d", seconds, tenths);
        cmd[4] = "-t";
        cmd[5] = "00:00:01.0";
        cmd[6] = "-vf";
        cmd[7] = "fps=20, showinfo";
        cmd[8] = "-vsync";
        cmd[9] = "0";
        cmd[10] = Constants.APP_DIR_ABSOLUTE_PATH + "/" + "frame%4d.png";

//        ffmpeg -i input.flv -vf "select='eq(pict_type,PICT_TYPE_I)'" -vsync vfr thumb%04d.png
//        ffmpeg -ss <start_time> -i video.mp4 -t <duration> -q:v 2 -vf select="eq(pict_type\,PICT_TYPE_I)" -vsync 0 frame%03d.jpg
//        cmd[6] = "-vf";
//        cmd[7] = "select=eq(pict_type\\,PICT_TYPE_I)";

        FFmpeg ffmpeg = FFmpeg.getInstance(VideoPlaybackActivity.this);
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

                        mVideoFrameListTimestamps.add(Float.parseFloat(ts[0]));
                    }
                }

                @Override
                public void onFailure(String message) {

                    Log.e("FFMPEG", "FFMPEG failed");
                    if (mHud != null)
                        mHud.dismiss();
                }

                @Override
                public void onSuccess(String message) {
                    mLog.info("FFMPEG succeeded");
                    mLog.info("FFMPEG: " + message);

                    mSyncImgsCarousel.setVisibility(View.VISIBLE);
                    mSyncImgFileList = new ArrayList<>();

                    File dir = new File (Constants.APP_DIR_ABSOLUTE_PATH);

                    if (dir.exists())
                    {
                        File[] files = dir.listFiles();
                        for (File file : files)
                        {
                            String[] fileNameParts = file.getName().split("\\.");
                            if (fileNameParts.length == 2)
                                try {
                                    if (fileNameParts[1].equals("png"))
                                        mSyncImgFileList.add(file.getName());
                                } catch (Exception ex) {
                                }
                        }
                    }

                    mSyncImgsCarousel.setPageCount(mSyncImgFileList.size());

                    if (mHud != null)
                        mHud.dismiss();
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

//    private void cutVideoToStartTime() {
//        final String[] cmd = new String[7];
//        float time = (mStartTime - 500)/1000.0f;
//        int tenths = (int)Math.round((time - Math.floor(time))*10);
//        int minutes = (int)Math.floor(time / 60.0f);
//        int seconds = (int)(time - minutes*60);
//
//        if (tenths == 10)
//        {
//            seconds++;
//            tenths = 0;
//        }
//
//        cmd[0] = "-ss";
//        cmd[1] = String.format("00:00:%1$02d.%2$d", seconds, tenths);
//        cmd[2] = "-i";
//        cmd[3] = Constants.APP_DIR_ABSOLUTE_PATH + "/" + Constants.SYNC_VIDEO_FILE_W_OFFSET;
//        cmd[4] = "-c";
//        cmd[5] = "copy";
//        cmd[6] = Constants.SCREEN_CAPTURE_ABSOLUTE_PATH + "/" + "fb_nat_video_analysis.mp4";
//
//        File outputVidFile = new File (Constants.SCREEN_CAPTURE_ABSOLUTE_PATH + "/" + "fb_nat_video_analysis.mp4");
//        outputVidFile.delete();
//
////        ffmpeg -i movie.mp4 -ss 00:00:03 -t 00:00:08 -async 1 -c copy cut.mp4
//
//        FFmpeg ffmpeg = FFmpeg.getInstance(VideoPlaybackActivity.this);
//        try {
//            ffmpeg.execute(cmd, new ExecuteBinaryResponseHandler() {
//
//                @Override
//                public void onStart() {
//                    mLog.info("FFMPEG started");
//                }
//
//                @Override
//                public void onProgress(String message) {
//                    mLog.info("FFMPEG: " + message);
//                }
//
//                @Override
//                public void onFailure(String message) {
//
//                    Log.e("FFMPEG", "FFMPEG failed");
//                }
//
//                @Override
//                public void onSuccess(String message) {
//                    mLog.info("FFMPEG succeeded");
//                    mLog.info("FFMPEG: " + message);
//                    runOnUiThread(new Runnable() {
//                        public void run() {
//                            Toast.makeText(VideoPlaybackActivity.this, "Done!", Toast.LENGTH_LONG).show();
//                        }
//                    });
//                }
//
//                @Override
//                public void onFinish() {
//                    mLog.info("FFMPEG finish");
//                }
//            });
//        } catch (Exception e) {
//            e.printStackTrace();
//        }
//    }

    class LinAccelDataModel {
        public float timestamp;
        public float linAccel;
        public float linAccelDisp;
        public float velocity;
        public float velocityDisp;
//        public float bwFiltLinAccel;
        public float pitch;
        public float roll;
    }

    class ButterworthFilter {
        public double cutoffFreq;
        public double sampleFreq;
        public double w;
        public double a0;
        public double a1;
        public double a2;
        public double b1;
        public double b2;
        public double k1;
        public double k2;
        public double k3;

        public void init(double cutoffFreq, double sampleFreq)
        {
            cutoffFreq = cutoffFreq;
            sampleFreq = sampleFreq;
            w = Math.tan(3.1412*(cutoffFreq)/(sampleFreq))/0.802;
            k1 = Math.sqrt(2)*w;
            k2 = w*w;
            a0 = k2/ (1 + k1 + k2);
            a1 = 2*a0;
            a2 = a0;
            k3 = a1/k2;
            b1 = -2*a0 + k3;
            b2 = 1 - 2*a0 - k3;
        }
    }
}
