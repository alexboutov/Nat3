package com.natatometry.videoplayback;

import android.app.Activity;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Color;
import android.hardware.Sensor;
import android.hardware.SensorManager;
import android.os.Bundle;
import android.os.Environment;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.RelativeLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.androidplot.Plot;
import com.androidplot.util.PlotStatistics;
import com.androidplot.util.Redrawer;
import com.androidplot.xy.BoundaryMode;
import com.androidplot.xy.LineAndPointFormatter;
import com.androidplot.xy.SimpleXYSeries;
import com.androidplot.xy.StepMode;
import com.androidplot.xy.XYGraphWidget;
import com.androidplot.xy.XYPlot;
import com.natatometry.BaseApp;
import com.natatometry.R;
import com.natatometry.sensorcapture.SensorCaptureActivity;

import org.apache.log4j.Logger;
import org.videolan.libvlc.IVLCVout;
import org.videolan.libvlc.LibVLC;
import org.videolan.libvlc.Media;
import org.videolan.libvlc.MediaPlayer;

import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.lang.ref.WeakReference;
import java.text.DecimalFormat;
import java.util.Arrays;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * Created by Keller Office on 3/23/2017.
 */

public class VideoPlaybackActivity extends Activity implements IVLCVout.Callback
{
    private final static Logger mLog = Logger.getLogger(VideoPlaybackActivity.class);

    private RelativeLayout mVideoPlayer;
    private LibVLC libvlc;
    private MediaPlayer mMediaPlayer = null;
    private int mVideoWidth;
    private int mVideoHeight;
    private final static int VideoSizeChanged = -1;
    private SurfaceView mVideoSurfaceView;
    private SurfaceHolder mVideoSurfaceViewHolder;
    private TextView mTimeLabel;

//    private static final int HISTORY_SIZE = 75;
    private static final int HISTORY_SIZE = 250;

    private SensorManager sensorMgr = null;
    private Sensor orSensor = null;
    private XYPlot mDataHistoryPlot = null;

    private CheckBox showFpsCb;

    private SimpleXYSeries mLinAccelHistorySeries = null;
    private SimpleXYSeries mAccelPHistorySeries = null; // Acceleration Projected onto lane AZIMUTH

//    private SimpleXYSeries mAccelXHistorySeries = null;
//    private SimpleXYSeries mAccelYHistorySeries = null;
//    private SimpleXYSeries mAccelZHistorySeries = null;

    private Redrawer redrawer;

    private static BufferedReader mSensorFileReader;
    private long mSavedVideoTime = 0;
    private long mSavedVideoTimeGlobal = 0;
    private float mLastSensorTimestamp = 0;
    private ScheduledFuture<?> mSensorFileReadTask;
    private float mSensorDataFlashTime;
    private float mSensorDataOffset;
//    private float[] mPrevSensorData = new float[3];
    private float[] mPrevSensorData = new float[4]; // include accel [P]rojected onto AZIMUTH
    private float[] p = new float[HISTORY_SIZE];

    private float mPrevSensorDataTimestamp;
    private StringBuilder trace = new StringBuilder();
//    private long videoPlayerTime;
    private long mInitialTime;
    private boolean mOneTime;
    private float mVideoStartupOffsetTime;
    private float mSensorAvg;

    private float RATE_SCALAR = 1.0f;  //playback at rate
    private final float SYNC_FUDGE_FACTOR = 1.6f;
    private final float PLOT_LINE_WIDTH = 15.0f;
    private final float ALPHA = 0.7f;


    /** Called when the activity is first created. */
    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.video_playback_activity);

        mVideoSurfaceView = (SurfaceView) findViewById(R.id.video_surfaceView);
        mVideoSurfaceViewHolder = mVideoSurfaceView.getHolder();
        mVideoPlayer = (RelativeLayout) findViewById(R.id.video_player);
        mTimeLabel = (TextView) findViewById(R.id.pb_info);
        mSensorAvg = 0;

//        Button b1 = (Button) findViewById(R.id.one_tenth_x);
//        b1.setOnClickListener(new View.OnClickListener() {
//            public void onClick(View v) {
//                RATE_SCALAR = 0.1f;
//                if (mMediaPlayer != null)
//                    mMediaPlayer.setRate(RATE_SCALAR);
//                if (mDataHistoryPlot != null)
//                    mDataHistoryPlot.setDomainStepValue(HISTORY_SIZE/(10*RATE_SCALAR));
//            }
//        });
//
//        Button b2 = (Button) findViewById(R.id.one_half_x);
//        b2.setOnClickListener(new View.OnClickListener() {
//            public void onClick(View v) {
//                RATE_SCALAR = 0.5f;
//                if (mMediaPlayer != null)
//                    mMediaPlayer.setRate(RATE_SCALAR);
//                if (mDataHistoryPlot != null)
//                    mDataHistoryPlot.setDomainStepValue(HISTORY_SIZE/(10*RATE_SCALAR));
//            }
//        });
//
//        Button b3 = (Button) findViewById(R.id.one_x);
//        b3.setOnClickListener(new View.OnClickListener() {
//            public void onClick(View v) {
//                RATE_SCALAR = 1.0f;
//                if (mMediaPlayer != null)
//                    mMediaPlayer.setRate(RATE_SCALAR);
//                if (mDataHistoryPlot != null)
//                    mDataHistoryPlot.setDomainStepValue(HISTORY_SIZE/(10*RATE_SCALAR));
//            }
//        });
//
//        Button b4 = (Button) findViewById(R.id.two_x);
//        b4.setOnClickListener(new View.OnClickListener() {
//            public void onClick(View v) {
//                RATE_SCALAR = 2.0f;
//                if (mMediaPlayer != null)
//                    mMediaPlayer.setRate(RATE_SCALAR);
//                if (mDataHistoryPlot != null)
//                    mDataHistoryPlot.setDomainStepValue(HISTORY_SIZE/(10*RATE_SCALAR));
//            }
//        });
//
//        Button b5 = (Button) findViewById(R.id.four_x);
//        b5.setOnClickListener(new View.OnClickListener() {
//            public void onClick(View v) {
//                RATE_SCALAR = 4.0f;
//                if (mMediaPlayer != null)
//                    mMediaPlayer.setRate(RATE_SCALAR);
//                if (mDataHistoryPlot != null)
//                    mDataHistoryPlot.setDomainStepValue(HISTORY_SIZE/(10*RATE_SCALAR));
//            }
//        });

    // setup the accel/velocity History plot:
        mDataHistoryPlot = (XYPlot) findViewById(R.id.avHistoryPlot);

        mLinAccelHistorySeries = new SimpleXYSeries("la");
        mLinAccelHistorySeries.useImplicitXVals();
        mAccelPHistorySeries = new SimpleXYSeries("pa");
        mAccelPHistorySeries.useImplicitXVals();

//        mAccelXHistorySeries = new SimpleXYSeries("ax");
//        mAccelXHistorySeries.useImplicitXVals();
//        mAccelYHistorySeries = new SimpleXYSeries("ay");
//        mAccelYHistorySeries.useImplicitXVals();
//        mAccelZHistorySeries = new SimpleXYSeries("az");
//        mAccelZHistorySeries.useImplicitXVals();

//        mDataHistoryPlot.setRangeBoundaries(-15, 15, BoundaryMode.FIXED);
        mDataHistoryPlot.setRangeBoundaries(-15, 15, BoundaryMode.FIXED);
        mDataHistoryPlot.setDomainBoundaries(0, HISTORY_SIZE, BoundaryMode.GROW);
        LineAndPointFormatter lpf;

        lpf = new LineAndPointFormatter(Color.rgb(0, 0, 0), null, null, null);
        lpf.getLinePaint().setStrokeWidth(PLOT_LINE_WIDTH);
        mDataHistoryPlot.addSeries(mLinAccelHistorySeries, lpf);

        lpf = new LineAndPointFormatter(Color.rgb(200, 100, 100), null, null, null);
        lpf.getLinePaint().setStrokeWidth(PLOT_LINE_WIDTH);
        mDataHistoryPlot.addSeries(mAccelPHistorySeries, lpf);

//        lpf = new LineAndPointFormatter(Color.rgb(100, 100, 200), null, null, null);
//        lpf.getLinePaint().setStrokeWidth(PLOT_LINE_WIDTH);
//        mDataHistoryPlot.addSeries(mAccelXHistorySeries, lpf);
//
//        lpf = new LineAndPointFormatter(Color.rgb(200, 100, 100), null, null, null);
//        lpf.getLinePaint().setStrokeWidth(PLOT_LINE_WIDTH);
//        mDataHistoryPlot.addSeries(mAccelYHistorySeries, lpf);
//
//        lpf = new LineAndPointFormatter(Color.rgb(100, 200, 100), null, null, null);
//        lpf.getLinePaint().setStrokeWidth(PLOT_LINE_WIDTH);
//        mDataHistoryPlot.addSeries(mAccelZHistorySeries, lpf);

        mDataHistoryPlot.setDomainStepMode(StepMode.INCREMENT_BY_VAL);
        mDataHistoryPlot.setDomainStepValue(HISTORY_SIZE/(10*RATE_SCALAR));
        mDataHistoryPlot.setLinesPerRangeLabel(3);
//        mDataHistoryPlot.setDomainLabel("Time");
        mDataHistoryPlot.getDomainTitle().pack();
        mDataHistoryPlot.setRangeLabel("m/s and m/s^2");
        mDataHistoryPlot.getRangeTitle().pack();

        mDataHistoryPlot.getGraph().getLineLabelStyle(XYGraphWidget.Edge.LEFT).
                setFormat(new DecimalFormat("#"));

        mDataHistoryPlot.getGraph().getLineLabelStyle(XYGraphWidget.Edge.BOTTOM).
                setFormat(new DecimalFormat("#"));


        /* make the background transparent */
        XYGraphWidget widget = mDataHistoryPlot.getGraph();
        mDataHistoryPlot.setLayerType(View.LAYER_TYPE_SOFTWARE, null);

//        int color = Color.TRANSPARENT;
        int color = Color.argb(0, 255, 255, 255);
        mDataHistoryPlot.getBorderPaint().setColor(color);
        mDataHistoryPlot.getBackgroundPaint().setColor(color);
        widget.getBackgroundPaint().setColor(color);
        widget.getGridBackgroundPaint().setColor(color);
        widget.getDomainGridLinePaint().setColor(color);
        widget.getRangeGridLinePaint().setColor(color);
        widget.getRangeSubGridLinePaint().setColor(color);

        XYGraphWidget.LineLabelStyle lls = new XYGraphWidget.LineLabelStyle();
        lls.getPaint().setColor(color);
        widget.setLineLabelStyle(XYGraphWidget.Edge.BOTTOM, lls);


//        // setup checkboxes:
//        hwAcceleratedCb = (CheckBox) findViewById(R.id.hwAccelerationCb);
//
//        mDataHistoryPlot.addListener(histStats);
//        hwAcceleratedCb.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
//            @Override
//            public void onCheckedChanged(CompoundButton compoundButton, boolean b) {
//                if(b) {
//                    mDataHistoryPlot.setLayerType(View.LAYER_TYPE_NONE, null);
//                } else {
//                    mDataHistoryPlot.setLayerType(View.LAYER_TYPE_SOFTWARE, null);
//                }
//            }
//        });

        final PlotStatistics histStats = new PlotStatistics(1000, false);
//        showFpsCb = (CheckBox) findViewById(R.id.showFpsCb);
//        showFpsCb.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
//            @Override
//            public void onCheckedChanged(CompoundButton compoundButton, boolean b) {
//                histStats.setAnnotatePlotEnabled(b);
//            }
//        });


        redrawer = new Redrawer(
                Arrays.asList(new Plot[]{mDataHistoryPlot}),
                5, false);

        try {
            // Open the file
            FileInputStream fstream =
                    new FileInputStream(Environment.getExternalStorageDirectory().getAbsolutePath()
                    + "/Android/data/com.natatometry/"
                    + SensorCaptureActivity.SENSOR_DATA_FILENAME);
            mSensorFileReader = new BufferedReader(new InputStreamReader(fstream));

            String strLine;

            //Read File Line By Line
            while ((strLine = mSensorFileReader.readLine()) != null) {
                String[] sensorData = strLine.split(",");
                Float timestamp = Float.parseFloat(sensorData[0]);

                if (       sensorData[2].equals("25.0")
                        && sensorData[3].equals("25.0")
                        && sensorData[4].equals("25.0"))
                {
                    mSensorDataFlashTime = timestamp;
                    break;
                }
            }

            fstream.getChannel().position(0);
            mSensorFileReader = new BufferedReader(new InputStreamReader(fstream));
        } catch (Exception ex) {
            ex.printStackTrace();
        }

        SharedPreferences settings = BaseApp.getContext().getSharedPreferences("com.natatometry", 0);
        float videoFlashTime = settings.getFloat("videoFlashTime", 0);
        mSensorDataOffset = videoFlashTime - mSensorDataFlashTime;
        mLog.info("VideoFlashTime: " + videoFlashTime);
        mLog.info("SensorDataFlashTime: " + mSensorDataFlashTime);
        mLog.info("Offset: " + mSensorDataOffset);

        /* prepopulate data to avoid initial graph display period that isn't constant rate of scroll across screen */
        for (int i=0; i < HISTORY_SIZE; i++) {
            mLinAccelHistorySeries.addLast(null, 0.0f);
            mAccelPHistorySeries.addLast(null, 0.0f);
            mDataHistoryPlot.redraw();
        }

        createPlayer(Environment.getExternalStorageDirectory() + "/Android/data/com.natatometry/nat_video.mp4");
    }

    @Override
    public void onResume() {
        super.onResume();
//        createPlayer(Environment.getExternalStorageDirectory() + "/Android/data/com.natatometry/nat_video.mp4");
    }

    @Override
    public void onPause() {
        if (mMediaPlayer != null)
            mMediaPlayer.stop();
        redrawer.pause();
        releasePlayer();
        super.onPause();
    }

    @Override
    public void onDestroy() {
        redrawer.finish();
        super.onDestroy();
        releasePlayer();
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        setSize(mVideoWidth, mVideoHeight);
    }

    private void cleanup() {
        finish();
    }


    private void startSensorPlayback() {
//        redrawer.start();
        mSavedVideoTime = 0;
//        videoPlayerTime = 0;
        mInitialTime = System.currentTimeMillis();
        mOneTime = true;

        mSavedVideoTimeGlobal = System.currentTimeMillis();

        try {
            String strLine;
            if ((mSensorFileReader != null) && (strLine = mSensorFileReader.readLine()) != null) {
                String[] sensorData = strLine.split(",");
                mLastSensorTimestamp = Float.parseFloat(sensorData[0]);
                mPrevSensorData[0] = Float.parseFloat(sensorData[2]);
                mPrevSensorData[1] = Float.parseFloat(sensorData[3]);
                mPrevSensorData[2] = Float.parseFloat(sensorData[4]);
                mPrevSensorData[3] = Float.parseFloat(sensorData[5]);
                mPrevSensorDataTimestamp = mLastSensorTimestamp;
            }
        } catch (Exception ex) {
            ex.printStackTrace();
        }

        ScheduledExecutorService scheduler =
            Executors.newSingleThreadScheduledExecutor();

        mSensorFileReadTask = scheduler.scheduleAtFixedRate
                (new Runnable() {
                    public void run() {
//                        // get rid the oldest sample in history:
//                        if (mAccelXHistorySeries.size() > HISTORY_SIZE) {
//                            mAccelXHistorySeries.removeFirst();
//                            mAccelYHistorySeries.removeFirst();
//                            mAccelZHistorySeries.removeFirst();
//                        }

                        try {
                            /**
                             * Get current play time (interpolated)
                             * @see https://github.com/caprica/vlcj/issues/74
                             * @return
                             */
                            long videoPlayerTime = mMediaPlayer.getTime();
                            /*if (videoPlayerTime/1000.0f > videoFlashTime) {
                                mMediaPlayer.pause();
                                mSensorFileReadTask.cancel(true);
                            } else */{

//                            videoPlayerTime += 100;
//                            mMediaPlayer.setTime(videoPlayerTime);

                                if ((videoPlayerTime != 0) && (mOneTime)) {
                                    mOneTime = false;
                                    mVideoStartupOffsetTime = (System.currentTimeMillis() - mInitialTime) * 0.001f;
                                    mLog.error("TIME: " + Float.toString(mVideoStartupOffsetTime));
                                }

                                if ((mSavedVideoTime == videoPlayerTime) && (mSavedVideoTime != 0)) {
                                    videoPlayerTime += (System.currentTimeMillis() - mSavedVideoTimeGlobal) * RATE_SCALAR;
                                } else {
                                    mSavedVideoTime = videoPlayerTime;
                                    mSavedVideoTimeGlobal = System.currentTimeMillis();
                                }

                                float videoTimestamp = videoPlayerTime * 0.001f;    //to float
                                final float tmpVideoTimestamp = videoTimestamp;
                                String strLine;
                                float newSensorVal;

                                trace.append("Video timestamp: " + videoTimestamp + "\n");

                                if (mSensorFileReader != null) {
                                    float convertedSensorTimestamp = convertSensorTimeToVideoTime(mLastSensorTimestamp);
//                                trace.append("Last converted sensor timestamp: " + convertedSensorTimestamp + "\n");

                                    if (videoTimestamp > convertedSensorTimestamp) {
                                        trace.append("Sensor timestamp: " + convertSensorTimeToVideoTime(mPrevSensorDataTimestamp) + "\n");

                                    /* read more from the sensor file until caught up to the video */
                                        if ((mSensorFileReader != null) && (strLine = mSensorFileReader.readLine()) != null) {
                                            String[] sensorData = strLine.split(",");
                                            Float sensorTimestamp = Float.parseFloat(sensorData[0]);
                                            convertedSensorTimestamp = convertSensorTimeToVideoTime(sensorTimestamp);
                                            mPrevSensorData[0] = Float.parseFloat(sensorData[2]);
                                            mPrevSensorData[1] = Float.parseFloat(sensorData[3]);
                                            mPrevSensorData[2] = Float.parseFloat(sensorData[4]);
                                            mPrevSensorData[3] = Float.parseFloat(sensorData[5]);
                                            mPrevSensorDataTimestamp = sensorTimestamp;
                                            newSensorVal =
                                                    (float)Math.sqrt(Math.pow(Float.parseFloat(sensorData[2]),2) +
                                                            Math.pow(Float.parseFloat(sensorData[3]), 2) +
                                                            Math.pow(Float.parseFloat(sensorData[4]),2)
                                                    );
                                            mSensorAvg = mSensorAvg * ALPHA + (1 - ALPHA) * newSensorVal;

                                            // add the last sample to the data history
                                            mLinAccelHistorySeries.addLast(null, mSensorAvg);
                                            mAccelPHistorySeries.addLast(null, Float.parseFloat((sensorData[5])));
//                                            mAccelXHistorySeries.addLast(null, Float.parseFloat(sensorData[2]));
//                                            mAccelYHistorySeries.addLast(null, Float.parseFloat(sensorData[3]));
//                                            mAccelZHistorySeries.addLast(null, Float.parseFloat(sensorData[4]));
                                            // get rid the oldest sample in history
//                                            if (mAccelXHistorySeries.size() > HISTORY_SIZE) {
//                                                mAccelXHistorySeries.removeFirst();
//                                                mAccelYHistorySeries.removeFirst();
//                                                mAccelZHistorySeries.removeFirst();
//                                            }
                                            if (mLinAccelHistorySeries.size() > HISTORY_SIZE) {
                                                mLinAccelHistorySeries.removeFirst();
                                                mAccelPHistorySeries.removeFirst();
                                            }
                                            trace.append("New sensor timestamp: " + convertedSensorTimestamp + "\n");

                                            while ((mSensorFileReader != null) && (videoTimestamp > convertedSensorTimestamp)) {
                                                if ((mSensorFileReader != null) && (strLine = mSensorFileReader.readLine()) != null) {
                                                    sensorData = strLine.split(",");
                                                    sensorTimestamp = Float.parseFloat(sensorData[0]);
                                                    convertedSensorTimestamp = convertSensorTimeToVideoTime(sensorTimestamp);
                                                    mPrevSensorData[0] = Float.parseFloat(sensorData[2]);
                                                    mPrevSensorData[1] = Float.parseFloat(sensorData[3]);
                                                    mPrevSensorData[2] = Float.parseFloat(sensorData[4]);
                                                    mPrevSensorData[3] = Float.parseFloat(sensorData[5]);
                                                    mPrevSensorDataTimestamp = sensorTimestamp;

                                                    newSensorVal =
                                                            (float)Math.sqrt(Math.pow(Float.parseFloat(sensorData[2]),2) +
                                                                      Math.pow(Float.parseFloat(sensorData[3]), 2) +
                                                                      Math.pow(Float.parseFloat(sensorData[4]),2)
                                                                     );
                                                    mSensorAvg = mSensorAvg * ALPHA + (1 - ALPHA) * newSensorVal;
                                                    // add the last sample to the data history
                                                    mLinAccelHistorySeries.addLast(null, mSensorAvg);
                                                    mAccelPHistorySeries.addLast(null, Float.parseFloat((sensorData[5])));
//                                                    mAccelXHistorySeries.addLast(null, Float.parseFloat(sensorData[2]));
//                                                    mAccelYHistorySeries.addLast(null, Float.parseFloat(sensorData[3]));
//                                                    mAccelZHistorySeries.addLast(null, Float.parseFloat(sensorData[4]));
                                                    // get rid the oldest sample in history
                                                    if (mLinAccelHistorySeries.size() > HISTORY_SIZE) {
                                                        mLinAccelHistorySeries.removeFirst();
                                                        mAccelPHistorySeries.removeFirst();
                                                    }
//                                                    if (mAccelXHistorySeries.size() > HISTORY_SIZE) {
//                                                        mAccelXHistorySeries.removeFirst();
//                                                        mAccelYHistorySeries.removeFirst();
//                                                        mAccelZHistorySeries.removeFirst();
//                                                    }
                                                    trace.append("Catching up sensor timestamp: " + convertedSensorTimestamp + "\n");
                                                } else {
                                                    break;
                                                }
                                            }






                                            mLastSensorTimestamp = sensorTimestamp;
                                        }
                                        mDataHistoryPlot.redraw();
                                    }
                                    runOnUiThread(new Runnable() {
                                        public void run() {
//                                        String tsStr = String.format("Video: %.2f\nSensor: %.2f\nDiff: %.2f", tmpCurTime, mLastSensorTimestamp, tmpCurTime-(mLastSensorTimestamp+ mSensorDataOffset));
                                            if (tmpVideoTimestamp != 0) {
                                                String tsStr = String.format("%.2fs\n%.2fx", tmpVideoTimestamp, RATE_SCALAR);
                                                mTimeLabel.setText(tsStr);
                                            }
                                        }
                                    });
                                } else {
                                    mSensorFileReadTask.cancel(true);
//                                    mLog.info("TRACE: " + trace.toString());
                                }
                            }
                        } catch (Exception ex) {
                            ex.printStackTrace();
                        }
                    }
                }, 100, 50, TimeUnit.MILLISECONDS);
    }
    /*************
     * Surface
     *************/
    private void setSize(int width, int height) {
        mVideoWidth = width;
        mVideoHeight = height;
        if (mVideoWidth * mVideoHeight <= 1)
            return;

        if(mVideoSurfaceViewHolder == null || mVideoSurfaceView == null)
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
            if (media.length() > 0) {
//                Toast toast = Toast.makeText(this, media, Toast.LENGTH_LONG);
//                toast.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL, 0,
//                        0);
//                toast.show();
            }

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
            m.setHWDecoderEnabled(true,true);
            mMediaPlayer.setMedia(m);
            mMediaPlayer.setRate(RATE_SCALAR);
            startSensorPlayback();
            mMediaPlayer.play();
        } catch (Exception e) {
            e.printStackTrace();
            Toast.makeText(this, "Error creating player!", Toast.LENGTH_LONG).show();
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
        mVideoSurfaceViewHolder = null;
        libvlc.release();
        libvlc = null;

        mVideoWidth = 0;
        mVideoHeight = 0;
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

    private static class MyPlayerListener implements MediaPlayer.EventListener {
        private WeakReference<VideoPlaybackActivity> mOwner;

        public MyPlayerListener(VideoPlaybackActivity owner) {
            mOwner = new WeakReference<VideoPlaybackActivity>(owner);
        }

        @Override
        public void onEvent(MediaPlayer.Event event) {
            VideoPlaybackActivity player = mOwner.get();

            switch(event.type) {
                case MediaPlayer.Event.EndReached:
                    mLog.debug("MediaPlayerEndReached");
                    player.releasePlayer();
                    try {
                        mSensorFileReader.close();
                        mSensorFileReader = null;
                    } catch (Exception ex) {
                        ex.printStackTrace();
                    }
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
        Toast.makeText(this, "Error with hardware acceleration", Toast.LENGTH_LONG).show();
    }

    private float convertSensorTimeToVideoTime(float sensorTimestamp) {
        return sensorTimestamp + mSensorDataOffset - SYNC_FUDGE_FACTOR;// - mVideoStartupOffsetTime;
    }
}



//                            if (mSensorFileReader != null) {
//                                    float convertedSensorTimestamp = convertSensorTimeToVideoTime(mLastSensorTimestamp);
////                                trace.append("Last converted sensor timestamp: " + convertedSensorTimestamp + "\n");
//
//                                    if (videoTimestamp > convertedSensorTimestamp) {
//                                    // add the last sample to the data history
//                                    mAccelXHistorySeries.addLast(null, mPrevSensorData[0]);
//                                    mAccelYHistorySeries.addLast(null, mPrevSensorData[1]);
//                                    mAccelZHistorySeries.addLast(null, mPrevSensorData[2]);
//                                    mDataHistoryPlot.redraw();
//                                    trace.append("Sensor timestamp: " + convertSensorTimeToVideoTime(mPrevSensorDataTimestamp) + "\n");
//
//                                    /* read more from the sensor file until caught up to the video */
//                                    if ((mSensorFileReader != null) && (strLine = mSensorFileReader.readLine()) != null) {
//                                    String[] sensorData = strLine.split(",");
//                                    Float sensorTimestamp = Float.parseFloat(sensorData[0]);
//                                    convertedSensorTimestamp = convertSensorTimeToVideoTime(sensorTimestamp);
//                                    mPrevSensorData[0] = Float.parseFloat(sensorData[2]);
//                                    mPrevSensorData[1] = Float.parseFloat(sensorData[3]);
//                                    mPrevSensorData[2] = Float.parseFloat(sensorData[4]);
//                                    mPrevSensorDataTimestamp = sensorTimestamp;
////                                        trace.append("Converted sensor timestamp: " + convertedSensorTimestamp + "\n");
//
//                                    while ((mSensorFileReader != null) && (videoTimestamp > convertedSensorTimestamp)) {
//                                    if ((mSensorFileReader != null) && (strLine = mSensorFileReader.readLine()) != null) {
//                                    sensorData = strLine.split(",");
//                                    sensorTimestamp = Float.parseFloat(sensorData[0]);
//                                    convertedSensorTimestamp = convertSensorTimeToVideoTime(sensorTimestamp);
//                                    mPrevSensorData[0] = Float.parseFloat(sensorData[2]);
//                                    mPrevSensorData[1] = Float.parseFloat(sensorData[3]);
//                                    mPrevSensorData[2] = Float.parseFloat(sensorData[4]);
//                                    mPrevSensorDataTimestamp = sensorTimestamp;
////                                                trace.append("Converted sensor timestamp: " + convertedSensorTimestamp + "\n");
//                                    } else {
//                                    trace.append("Caught up to video\n");
//                                    break;
//                                    }
//                                    }
//                                    mLastSensorTimestamp = sensorTimestamp;
//                                    }
//                                    }
//                                    runOnUiThread(new Runnable() {
//public void run() {
////                                        String tsStr = String.format("Video: %.2f\nSensor: %.2f\nDiff: %.2f", tmpCurTime, mLastSensorTimestamp, tmpCurTime-(mLastSensorTimestamp+ mSensorDataOffset));
//        if (tmpVideoTimestamp != 0) {
//        String tsStr = String.format("%.2fs\n%.2fx", tmpVideoTimestamp, RATE_SCALAR);
//        mTimeLabel.setText(tsStr);
//        }
//        }
//        });
//        } else {
//        mSensorFileReadTask.cancel(true);
//        Log.i("TRACE", trace.toString());
//        }