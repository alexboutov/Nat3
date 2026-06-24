package com.sporttech.videosensorplayback;

import android.app.Application;
import android.content.Context;
import android.graphics.Color;
import android.os.AsyncTask;
import android.os.Build;
import android.os.Handler;
import android.os.VibrationEffect;
import android.os.Vibrator;
import androidx.annotation.RequiresApi;
import android.util.ArrayMap;
import android.util.Log;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import com.androidplot.xy.BoundaryMode;
import com.androidplot.xy.FastLineAndPointRenderer;
import com.androidplot.xy.SimpleXYSeries;
import com.androidplot.xy.StepMode;
import com.androidplot.xy.XYGraphWidget;
import com.androidplot.xy.XYPlot;
import com.androidplot.xy.XYSeries;
import com.google.android.exoplayer2.SimpleExoPlayer;

import org.w3c.dom.Text;

import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

import com.natatometry.R;
/**
 * Created by Keller  on 11/16/2018.
 */

public class SensorDataPlayer extends Application {
    private VideoPlaybackActivity mParentActivity;
    private com.kaopiz.kprogresshud.KProgressHUD mHud;
    private SensorDataFile mSensorDataFile;
    private boolean mPlayerInitialized;

    private XYPlot mSensorDataPlot = null;
    private DynamicXYSeries mLinAccelSeries = null;
    private DynamicXYSeries mVelocitySeries = null;
    private DynamicXYSeries mPitchSeries = null;
    private DynamicXYSeries mRollSeries = null;
    private DynamicXYSeries mPlpfSeries = null;
    private DynamicXYSeries mThreshPlusSeries = null;
    private DynamicXYSeries mThreshMinusSeries = null;

    private TextView mLinAccelDisp;
    private TextView mTimeLabel;

    private ArrayList<SensorDataModel> mSensorDispData;
    private Integer mCurDataPoint;
    private ScheduledFuture<?> mSensorFileReadTask;
    private TaskScheduler mVideoTimeAcquisitionTask;
    private Runnable mTimeAcqRunnable;

    private int mDataPlaybackRate;
    private int mDataSeriesSize;
    private float mSyncOffset;
    private float mVideoPlayerTime;

    private boolean mDispPitchData;
    private boolean mDispRollData;
    private boolean mDispAccelData;
    private boolean mDispDecelData;
    private boolean mDispVelocityData;
    private boolean mDispPlpfData;
    private boolean mDispThreshPlusData;
    private boolean mDispThreshMinusData;


    /* scale of data */
    protected float mVertScale = 1.0f;
    protected float mHorizScale = 1.0f;
    protected float mVelScale = 1.0f;

    /* playback settings */
    private final int DEFAULT_DATA_PLAYBACK_RATE = 50;  //ms
    private final int DEFAULT_DATA_HIST_SIZE = 300;
    private final int TARGET_DATA_POINTS_PER_SEC = 40;
    private final float MAX_RANGE = 100.0f;
    private float SYNC_OFFSET_CHNG_SIZE = 0.05f;

    /* display visual settings */
    private int PLOT_LINE_ALPHA = 200;
    private final float PLOT_LINE_WIDTH = 8.0f;

    public SensorDataPlayer(VideoPlaybackActivity parentActivity, SensorDataFile sensorDataFile) {
        mParentActivity = parentActivity;
        mSensorDataPlot = (XYPlot) mParentActivity.findViewById(R.id.avHistoryPlot);
        mLinAccelDisp = (TextView) mParentActivity.findViewById(R.id.pb_lin_accel);
        mTimeLabel = (TextView) mParentActivity.findViewById(R.id.pb_info);

        mPlayerInitialized = false;
        mSensorDataFile = sensorDataFile;
        mDataSeriesSize = DEFAULT_DATA_HIST_SIZE;
        mDataPlaybackRate = DEFAULT_DATA_PLAYBACK_RATE;

        // setup the graph
        SimpleXYSeries test = new SimpleXYSeries("");
        test.useImplicitXVals();

        mLinAccelSeries = new DynamicXYSeries("", mDataSeriesSize);
        mVelocitySeries = new DynamicXYSeries("", mDataSeriesSize);
        mPitchSeries = new DynamicXYSeries("", mDataSeriesSize);
        mRollSeries = new DynamicXYSeries("", mDataSeriesSize);
        mPlpfSeries = new DynamicXYSeries("", mDataSeriesSize);
        mThreshPlusSeries = new DynamicXYSeries("", mDataSeriesSize);
        mThreshMinusSeries = new DynamicXYSeries("", mDataSeriesSize);

        mDispPitchData = AppPrefsManager.instance(mParentActivity).displayPitch();
        mDispRollData = AppPrefsManager.instance(mParentActivity).displayRoll();
        mDispAccelData = AppPrefsManager.instance(mParentActivity).displayAccel();
        mDispDecelData = AppPrefsManager.instance(mParentActivity).displayDecel();
        mDispVelocityData = AppPrefsManager.instance(mParentActivity).displayVelocity();
        mDispPlpfData = AppPrefsManager.instance(mParentActivity).displayPlpf();
        mDispThreshPlusData = AppPrefsManager.instance(mParentActivity).displayThreshPlus();
        mDispThreshMinusData = AppPrefsManager.instance(mParentActivity).displayThreshMinus();

        addPlotSeries();

//        mSensorDataPlot.setDomainStepMode(StepMode.INCREMENT_BY_VAL);
        mSensorDataPlot.setDomainStepMode(StepMode.SUBDIVIDE);
//        HISTORY_SIZE = Math.round(2 * mFrameRate);  //2 seconds of data
//        mSensorDataPlot.setDomainStepValue(HISTORY_SIZE / 10.0f);

//        mSensorDataPlot.setRangeBoundaries(-MAX_RANGE, MAX_RANGE, BoundaryMode.FIXED);
        mSensorDataPlot.setRangeBoundaries(-MAX_RANGE / mVertScale * 1.1f, MAX_RANGE / mVertScale * 1.1f, BoundaryMode.FIXED);
        mSensorDataPlot.setDomainStepValue(mDataSeriesSize);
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

        mHud = com.kaopiz.kprogresshud.KProgressHUD.create(mParentActivity)
                .setStyle(com.kaopiz.kprogresshud.KProgressHUD.Style.SPIN_INDETERMINATE)
                .setLabel("Preparing Video...")
                .setCancellable(true)
                .setAnimationSpeed(2)
                .setDimAmount(0.5f)
                .show();

        InitTask task = new InitTask();
        task.execute();
    }

    public void startSensorPlayback() {
        if (!mPlayerInitialized)
            return;

        mVideoTimeAcquisitionTask = new TaskScheduler();
        mTimeAcqRunnable = new Runnable() {
            public void run() {
                mVideoPlayerTime = mParentActivity.getMediaPlayer().getCurrentPosition() * 0.001f;
            }
        };
        mVideoTimeAcquisitionTask.scheduleAtFixedRate(mTimeAcqRunnable, mDataPlaybackRate/2);
//        Log.i("SDP", "Schedule mTimeAcqRunnable: " + mParentActivity.getMediaPlayer().getCurrentPosition() * 0.001f);
//        Log.i("SDP", "Schedule mSensorFileReadTask: " + mCurDataPoint);

        ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
        mSensorFileReadTask = scheduler.scheduleAtFixedRate
                (new Runnable() {
                    @RequiresApi(api = Build.VERSION_CODES.O)
                    public void run() {
                        synchronized (mCurDataPoint) {
                            try {
                                float videoTimestamp = mVideoPlayerTime;

                                if ((mCurDataPoint < mSensorDispData.size()) && (mCurDataPoint > 0)) {
                                    float convertedSensorTimestamp;
                                    SensorDataModel data = null;

                                    data = mSensorDispData.get(mCurDataPoint);
                                    convertedSensorTimestamp = convertSensorTimeToVideoTime(data.timestamp);

                                        while (((mCurDataPoint + mDataSeriesSize / 2) < mSensorDispData.size()) && (convertedSensorTimestamp < videoTimestamp)) {
                                            mLinAccelSeries.clear();
                                            mPlpfSeries.clear();
                                            mThreshPlusSeries.clear();
                                            mThreshMinusSeries.clear();
                                            mVelocitySeries.clear();
                                            mPitchSeries.clear();
                                            mRollSeries.clear();
                                            for (int i = mDataSeriesSize / 2; i > 0; i--) {
                                                if (mCurDataPoint >= i) {
                                                    data = mSensorDispData.get(mCurDataPoint - i);
                                                    addDataPoint(data);
                                                } else {
                                                    SensorDataModel emptyData = new SensorDataModel();
                                                    addDataPoint(emptyData);
                                                }
                                            }
                                            for (int i = 0; i < mDataSeriesSize / 2; i++) {
                                                data = mSensorDispData.get(mCurDataPoint + i);
                                                addDataPoint(data);
                                            }
                                            mSensorDataPlot.redraw();

                                            if (convertedSensorTimestamp < videoTimestamp)
                                                mCurDataPoint++;
                                            data = mSensorDispData.get(mCurDataPoint);
                                            convertedSensorTimestamp = convertSensorTimeToVideoTime(data.timestamp);
                                        }
//                                    } else {
//                                        mCurDataPoint++;
//                                    }
                                }
                            } catch (Exception ex) {
                                ex.printStackTrace();
                            }
                        }
                    }
                }, 0, mDataPlaybackRate, TimeUnit.MILLISECONDS);
    }

    public void restartSensorPlayback(boolean reloadDataFile)
    {
        if (mPlayerInitialized) {
            stopSensorPlayback();
            clearPlot();

            if (reloadDataFile)
                mSensorDispData = parseDataFile();

            addPlotSeries();
            refreshDataPosition();
            //        baselinePlot();
            startSensorPlayback();
        }
    }

    public boolean isValidData() {
        return mSensorDataFile.isValidData();
    }

    public void scaleVerticalScale(float vertScale) {
        mVertScale = vertScale;
        mSensorDataPlot.setRangeBoundaries(-MAX_RANGE / mVertScale * 1.1f, MAX_RANGE / mVertScale * 1.1f, BoundaryMode.FIXED);
        mSensorDataPlot.redraw();
//        mSensorDispData = parseDataFile();
//        restartSensorPlayback();
    }

    public void scaleHorizontalScale(float horizScale) {
        mHorizScale = horizScale;
        mDataSeriesSize = (int)((float)DEFAULT_DATA_HIST_SIZE / mHorizScale);

        mLinAccelSeries.setSeriesSize(mDataSeriesSize);
        mVelocitySeries.setSeriesSize(mDataSeriesSize);
        mPitchSeries.setSeriesSize(mDataSeriesSize);
        mRollSeries.setSeriesSize(mDataSeriesSize);
        mPlpfSeries.setSeriesSize(mDataSeriesSize);
        mThreshPlusSeries.setSeriesSize(mDataSeriesSize);
        mThreshMinusSeries.setSeriesSize(mDataSeriesSize);

        restartSensorPlayback(false);
    }

    public void setVelScale(float velScale) {
        mVelScale = velScale;
        restartSensorPlayback(true);
    }

    public void setVelMovAvgWindow(int moveAvgWindow) {
        mSensorDataFile.setVelMoveAvgWindow(moveAvgWindow);
        restartSensorPlayback(true);
    }

    public void setLaMovAvgWindow(int moveAvgWindow) {
        mSensorDataFile.setLaMoveAvgWindow(moveAvgWindow);
        restartSensorPlayback(true);
    }

    public void setPitchDisp(boolean enabled) {
        mDispPitchData = enabled;
        AppPrefsManager.instance(mParentActivity).setDisplayPitch(enabled);
        restartSensorPlayback(false);
    }

    public void setRollDisp(boolean enabled) {
        mDispRollData = enabled;
        AppPrefsManager.instance(mParentActivity).setDisplayRoll(enabled);
        restartSensorPlayback(false);
    }

    public void setAccelDisp(boolean enabled) {
        mDispAccelData = enabled;
        AppPrefsManager.instance(mParentActivity).setDisplayAccel(enabled);
        restartSensorPlayback(false);
    }

    public void setDecelDisp(boolean enabled) {
        mDispDecelData = enabled;
        AppPrefsManager.instance(mParentActivity).setDisplayDecel(enabled);
        restartSensorPlayback(false);
    }

    public void setPlpfDisp(boolean enabled) {
        mDispPlpfData = enabled;
        AppPrefsManager.instance(mParentActivity).setDisplayPlpf(enabled);
        restartSensorPlayback(false);
    }

    public void setThreshPlusDisp(boolean enabled) {
        mDispThreshPlusData = enabled;
        AppPrefsManager.instance(mParentActivity).setDisplayThreshPlus(enabled);
        restartSensorPlayback(false);
    }

    public void setThreshMinusDisp(boolean enabled) {
        mDispThreshMinusData = enabled;
        AppPrefsManager.instance(mParentActivity).setDisplayThreshMinus(enabled);
        restartSensorPlayback(false);
    }

    public void setVelocityDisp(boolean enabled) {
        mDispVelocityData = enabled;
        AppPrefsManager.instance(mParentActivity).setDisplayVelocity(enabled);
        restartSensorPlayback(false);
    }

    public void increaseDataOffset() {
        mSyncOffset += SYNC_OFFSET_CHNG_SIZE;
        restartSensorPlayback(false);
    }

    public void decreaseDataOffset() {
        mSyncOffset -= SYNC_OFFSET_CHNG_SIZE;
        restartSensorPlayback(false);
    }

    public float getSyncOffset()
    {
        return -mSyncOffset;
    }

    public void setSyncOffset(float syncOffset)
    {
        mSyncOffset = -syncOffset;
        restartSensorPlayback(false);
    }

    public float getCurDataTimestamp() {
        float convertedSensorTimestamp = 0;

        if ((mCurDataPoint < mSensorDispData.size()) && (mCurDataPoint > 0)) {
            SensorDataModel data = mSensorDispData.get(mCurDataPoint);
            convertedSensorTimestamp = convertSensorTimeToVideoTime(data.timestamp);
        }

        return convertedSensorTimestamp;
    }

    public long getStartTime() {
        return (long)(mSensorDataFile.getStartDataNormTime() * 1000);
    }

    public void exportData() {
        mSensorDataFile.exportData(mSensorDispData);
        Toast.makeText(mParentActivity, "Export complete.", Toast.LENGTH_SHORT).show();
    }

    public void dispSwimData(TextView textView) {
        mSensorDataFile.dispSwimData(textView);
    }

    public void setIsForward(boolean isForward) {
        mSensorDataFile.setIsForward(isForward);
        restartSensorPlayback(true);
    }

    public boolean getIsForward() {
        return mSensorDataFile.getIsForward();
    }

    @RequiresApi(api = Build.VERSION_CODES.O)
    private void addDataPoint(SensorDataModel data) {
        if (mDispAccelData && data.linAccel > 0)
            mLinAccelSeries.add(data.linAccel);
        else if (mDispDecelData && data.linAccel < 0)
            mLinAccelSeries.add(data.linAccel);
        else
            mLinAccelSeries.add(0);

        if (mDispVelocityData)
            mVelocitySeries.add(data.velocity);
        else
            mVelocitySeries.add(0);

        if (mDispPitchData)
            mPitchSeries.add(data.pitch);

        if (mDispRollData)
            mRollSeries.add(data.roll);

        if (mDispPlpfData)
            mPlpfSeries.add(data.Plpf );


        if (mDispThreshPlusData)
        mThreshPlusSeries.add(data.threshPlus );

        if (mDispThreshMinusData)
            mThreshMinusSeries.add(data.threshMinus );

        Log.d("Apple", "addDataPoint: " +
                " data.roll " + data.roll +
                " data.Plpf " + data.Plpf +
                " data.threshPlus " + data.threshPlus +
                " data.threshMinus " + data.threshMinus
        );
        if ((data.Plpf >= data.threshPlus) || (data.Plpf <= data.threshMinus)){
            // TODO: ADD a vibration (and a beep would help too)
            //  in a separate background thread here

            // Context context = getApplicationContext();
            //((Vibrator)getSystemService(VIBRATOR_SERVICE)).vibrate(VibrationEffect.createOneShot(1000, 255));

        /*
                @RequiresApi(api = Build.VERSION_CODES.O)
                public void vibrateNow(long millis, int amp) {
                    Context context = getApplicationContext();
                    ((Vibrator)getSystemService(VIBRATOR_SERVICE)).vibrate(VibrationEffect.createOneShot(millis, amp));
                }
        */
        }

    }

    private void clearPlot() {
        mSensorDataPlot.clear();
        mLinAccelSeries.clear();
        mVelocitySeries.clear();
        mPitchSeries.clear();
        mRollSeries.clear();
        mPlpfSeries.clear();
        mThreshPlusSeries.clear();
        mThreshMinusSeries.clear();
    }

    private void addPlotSeries() {
        FastLineAndPointRenderer.Formatter lpf;

        lpf = new FastLineAndPointRenderer.Formatter(Color.argb(PLOT_LINE_ALPHA, 100, 0, 0), null, null);
        lpf.getLinePaint().setStrokeWidth(PLOT_LINE_WIDTH);
        mSensorDataPlot.addSeries(mLinAccelSeries, lpf);

        lpf = new FastLineAndPointRenderer.Formatter(Color.argb(PLOT_LINE_ALPHA, 0, 0, 0), null, null);
        lpf.getLinePaint().setStrokeWidth(PLOT_LINE_WIDTH);
        mSensorDataPlot.addSeries(mVelocitySeries, lpf);

        if (mDispPitchData) {
            lpf = new FastLineAndPointRenderer.Formatter(Color.argb(PLOT_LINE_ALPHA, 0, 100, 0), null, null);
            lpf.getLinePaint().setStrokeWidth(PLOT_LINE_WIDTH);
            mSensorDataPlot.addSeries(mPitchSeries, lpf);
        }

        if (mDispRollData) {
            lpf = new FastLineAndPointRenderer.Formatter(Color.argb(PLOT_LINE_ALPHA, 0, 0, 100), null, null);
            lpf.getLinePaint().setStrokeWidth(PLOT_LINE_WIDTH);
            mSensorDataPlot.addSeries(mRollSeries, lpf);
        }

        if (mDispPlpfData) {
            lpf = new FastLineAndPointRenderer.Formatter(Color.argb(PLOT_LINE_ALPHA, 255, 255, 255), null, null);
            lpf.getLinePaint().setStrokeWidth(PLOT_LINE_WIDTH);
            mSensorDataPlot.addSeries(mPlpfSeries,lpf);
        }

        if (mDispThreshPlusData) {
            lpf = new FastLineAndPointRenderer.Formatter(Color.argb(PLOT_LINE_ALPHA, 50, 255, 50), null, null);
            lpf.getLinePaint().setStrokeWidth(PLOT_LINE_WIDTH);
            mSensorDataPlot.addSeries(mThreshPlusSeries,lpf);
        }

        if (mDispThreshMinusData) {
            lpf = new FastLineAndPointRenderer.Formatter(Color.argb(PLOT_LINE_ALPHA, 255, 50, 50), null, null);
            lpf.getLinePaint().setStrokeWidth(PLOT_LINE_WIDTH);
            mSensorDataPlot.addSeries(mThreshMinusSeries,lpf);
        }
    }

    public void refreshDataPosition()
    {
        SimpleExoPlayer mediaPlayer = mParentActivity.getMediaPlayer();

        if ((mediaPlayer != null) && (mCurDataPoint != null)) {
            //find the data point that corresponds to current timestamp
            synchronized (mCurDataPoint) {
                float videoPlayerTime = mediaPlayer.getCurrentPosition() * 0.001f;
                mCurDataPoint = 0;

                for (SensorDataModel data : mSensorDispData) {
                    if (convertSensorTimeToVideoTime(data.timestamp) > videoPlayerTime) {
                        if (mCurDataPoint > 1)
                            mCurDataPoint--;
                        else
                            mCurDataPoint = 1;
                        break;
                    }
                    else {
                        mCurDataPoint++;
                    }
                }
                //        mSensorDataPlot.redraw();
            }
        }

//        Log.i("SDP", "refreshDataPosition: " + mCurDataPoint);
    }

    public void stopSensorPlayback() {
        if (mSensorFileReadTask != null)
            mSensorFileReadTask.cancel(true);
        if (mVideoTimeAcquisitionTask != null)
            mVideoTimeAcquisitionTask.stop(mTimeAcqRunnable);
    }

    private float convertSensorTimeToVideoTime(float sensorTimestamp) {
        return sensorTimestamp - mSyncOffset;
    }

    private ArrayList<SensorDataModel> parseDataFile() {
        if (!mSensorDataFile.isValidData()) {
            return null;
        }

        ArrayList<SensorDataModel> dispDataList = mSensorDataFile.getSensorDispData(mParentActivity);
        ArrayList<SensorDataModel> filteredDispDataList = new ArrayList<>();
        float startTime = mSensorDataFile.getStartDataNormTime();
        float stopTime = mSensorDataFile.getStopDataNormTime();

        /* prepare data for display */
        float maxLinAccel = -Float.MAX_VALUE;
        float minLinAccel = Float.MAX_VALUE;
        float maxVel = -Float.MAX_VALUE;
        float minVel = Float.MAX_VALUE;
        float maxPitch = -Float.MAX_VALUE;
        float minPitch = Float.MAX_VALUE;
        float maxRoll = -Float.MAX_VALUE;
        float minRoll = Float.MAX_VALUE;
        float maxPlpf = -Float.MAX_VALUE;
        float minPlpf = Float.MAX_VALUE;

        float maxThreshUpper = -Float.MAX_VALUE;
        float minThreshUpper = Float.MAX_VALUE;
        float maxThreshLower = -Float.MAX_VALUE;
        float minThreshLower = Float.MAX_VALUE;

        /* find the min and max in the time window we are interested in so we can use it to normalize the data */
        for (SensorDataModel sensorDispData : dispDataList) {
            if ((sensorDispData.timestamp > startTime) && (sensorDispData.timestamp < stopTime)) {
                if (sensorDispData.linAccel < minLinAccel)
                    minLinAccel = sensorDispData.linAccel;
                if (sensorDispData.linAccel > maxLinAccel)
                    maxLinAccel = sensorDispData.linAccel;

                if (sensorDispData.velocity < minVel)
                    minVel = sensorDispData.velocity;
                if (sensorDispData.velocity > maxVel)
                    maxVel = sensorDispData.velocity;

                if (sensorDispData.pitch < minPitch)
                    minPitch = sensorDispData.pitch;
                if (sensorDispData.pitch > maxPitch)
                    maxPitch = sensorDispData.pitch;

                if (sensorDispData.roll < minRoll)
                    minRoll = sensorDispData.roll;
                if (sensorDispData.roll > maxRoll)
                    maxRoll = sensorDispData.roll;

                Log.d("Orange", " sensorDispData.roll:  " + sensorDispData.roll + " sensorDispData.Plpf:  " + sensorDispData.Plpf );

                if (sensorDispData.Plpf < minPlpf)    //???????
                    minPlpf = sensorDispData.Plpf;
                if (sensorDispData.Plpf > maxPlpf)
                    maxPlpf = sensorDispData.Plpf;
                //  TODO:  determine here maxThresholdPlus, minThresholdMinus.
                //   later in this file use for normalization of all three display values
                //   Plpf, thresholdPlus, and thresholdMin
                //   the larger of the two ranges:
                //   a) (maxPlpf - minPlpf),
                //   b) (maxThresholdPlus - minThresholdMinus)

                if (sensorDispData.threshPlus < minThreshUpper)
                    minThreshUpper = sensorDispData.threshPlus;
                if (sensorDispData.threshPlus > maxThreshUpper)
                    maxThreshUpper = sensorDispData.threshPlus;


                if (sensorDispData.threshMinus < minThreshLower)
                    minThreshLower = sensorDispData.threshMinus;
                if (sensorDispData.threshMinus > maxThreshLower)
                    maxThreshLower = sensorDispData.threshMinus;
            }
        }

        Log.i("SDP", "Max vel:  " + maxVel);
        Log.i("SDP", "Min vel:  " + minVel);

        /* scale each of the values to the max range */
        float x = (dispDataList.size()/(dispDataList.get(dispDataList.size()-1).timestamp - dispDataList.get(0).timestamp))/TARGET_DATA_POINTS_PER_SEC;
        int dataPtsFilter = (int) Math.ceil(x);
        int dataCount = 0;
        float linAccelNorm = ((maxLinAccel > Math.abs(minLinAccel)) ? maxLinAccel : Math.abs(minLinAccel));
        float velNorm = (((maxVel > Math.abs(minVel)) ? maxVel : Math.abs(minVel)) / mVelScale);
        float pitchNorm = ((maxPitch > Math.abs(minPitch)) ? maxPitch : Math.abs(minPitch)) * 1.1f;
        float rollNorm = ((maxRoll > Math.abs(minRoll)) ? maxRoll : Math.abs(minRoll)) * 1.1f;


        float PlpfNorm = ((maxPlpf > Math.abs(minPlpf)) ? maxPlpf : Math.abs(minPlpf)) * 1.1f;
        float ThreshUpperNorm = ((maxThreshUpper > Math.abs(minThreshUpper)) ? maxThreshUpper : Math.abs(minThreshUpper)) * 1.1f;
        float ThreshLowerNorm = ((maxThreshLower > Math.abs(minThreshLower)) ? maxThreshLower : Math.abs(minThreshLower)) * 1.1f;
        float PlpfTminTmaxNorm = (PlpfNorm > (maxThreshUpper - minThreshLower) ? PlpfNorm : (maxThreshUpper - minThreshLower)); // PlpfNorm or (maxThreshUpper - minThreshLower) ...  whichever is greater.

        //TODO: determine the norm as range between two thresholds range here
        // then find out which of the two is greater and use the greater one for all three
        // variables
        // a) thresholdMin,
        // b) thresholdMax
        // c) Plpf (or whatever filtered value we are to display).
        //
        // Log.d("Banana", " PlpfNorm:  " + PlpfNorm + " minPlpf:  " + minPlpf + " maxPlpf:  " + maxPlpf + " minRoll:  " + minRoll + " maxRoll:  " + maxRoll );
        //float thresholdNorm = ((maxThreshPlus > Math.abs(minRoll)) ? maxRoll : Math.abs(minThreshMinus)) * 1.1f;

        Log.i("SDP", "Vel norm:  " + velNorm);

        for (SensorDataModel data : dispDataList) {
            // data.linAccel *= (MAX_RANGE /linAccelNorm);
            data.velocity *= (MAX_RANGE / velNorm);
            data.pitch *= (MAX_RANGE / pitchNorm);
            data.roll *= (MAX_RANGE / rollNorm);
            ///TODO: calculate range for displaying all three - threshPlus, threshMinus, and Plpf
            Log.d("BANANA",
                    "data.threshPlus: " + data.threshPlus +
                    "maxThreshUpper: " + maxThreshUpper +
                    "minThreshLower: " + maxThreshUpper +
                    "PlpfTminTmaxNorm: " + minThreshLower +
                    "PlpfNorm: " + PlpfNorm
            );
            data.Plpf *= (MAX_RANGE / PlpfTminTmaxNorm);
            data.threshPlus *= (MAX_RANGE / PlpfTminTmaxNorm);
            data.threshMinus *= (MAX_RANGE / PlpfTminTmaxNorm);
            data.linAccel *= (MAX_RANGE /PlpfTminTmaxNorm);

            dataCount++;
            if ((dataCount % dataPtsFilter) == 0)
                filteredDispDataList.add(data);
        }
        return filteredDispDataList;
    }

    class InitTask extends AsyncTask {
        @Override
        protected Object doInBackground(Object... params) {

            // parse the sensor data file to get display data
            mSensorDataFile.processDataFile();
            mSensorDispData = parseDataFile();

            /* check if sensor data file parsed correctly */
            if (mSensorDispData != null) {
                mCurDataPoint = 0;
                mPlayerInitialized = true;
            }

            if (mHud != null)
                mHud.dismiss();

            if (mSensorDispData == null) {
                mParentActivity.runOnUiThread(new Runnable() {
                    public void run() {
                        ImageView imageView = new ImageView(mParentActivity);
                        imageView.setBackgroundResource(R.drawable.ic_error_icon);
                        mHud = com.kaopiz.kprogresshud.KProgressHUD.create(mParentActivity)
                                .setCustomView(imageView)
                                .setLabel("Invalid sensor data file")
                                .setCancellable(true)
                                .show();
                    }
                });

            }

            mParentActivity.runOnUiThread(new Runnable() {
                public void run() {
                    mParentActivity.notifySensorDataPlayerReady();
                }
            });

            return null;
        }
    }

    /* https://stackoverflow.com/questions/6700802/android-timer-updating-a-textview-ui */
    public class TaskScheduler extends Handler {
        private ArrayMap<Runnable,Runnable> tasks = new ArrayMap<>();
        public void scheduleAtFixedRate(final Runnable task,long delay,final long period) {
            Runnable runnable = new Runnable() {
                @Override
                public void run() {
                    task.run();
                    postDelayed(this, period);
                }
            };
            tasks.put(task, runnable);
            postDelayed(runnable, delay);
        }
        public void scheduleAtFixedRate(final Runnable task,final long period) {
            Runnable runnable = new Runnable() {
                @Override
                public void run() {
                    task.run();
                    postDelayed(this, period);
                }
            };
            tasks.put(task, runnable);
            runnable.run();
        }
        public void stop(Runnable task) {
            Runnable removed = tasks.remove(task);
            if (removed!=null) removeCallbacks(removed);
        }
    }

    class DynamicXYSeries implements XYSeries {
        public final int MAX_SERIES_SIZE = DEFAULT_DATA_HIST_SIZE * 2;
        private String mTitle;
        private int mWriteLoc = 0;
        private int mSeriesSize;
        private Number mDataBuf[];

        public DynamicXYSeries(String title, int seriesSize) {
            mTitle = title;
            mDataBuf = new Number[MAX_SERIES_SIZE];
            mSeriesSize = seriesSize;
        }

        @Override
        public String getTitle() {
            return mTitle;
        }

        @Override
        public int size() {
            return mSeriesSize;
        }

        @Override
        public Number getX(int index) {
            return index;
        }

        @Override
        public Number getY(int index) {
            return mDataBuf[index];
        }

        public void clear() {
            mWriteLoc = 0;
        }

        public void add(Number data) {
            mDataBuf[mWriteLoc++] = data;
        }

        public void setSeriesSize(int seriesSize) {
            mSeriesSize = seriesSize;
            if (mWriteLoc > seriesSize)
                mWriteLoc = 0;
        }
    }
}


//    private void addLastDataPoint(SensorDataModel data) {
//        mLinAccelSeries.addFirst(null, data.linAccel);
//        if (mDispPitchData)
//            mPitchSeries.addFirst(null, data.pitch);
//        if (mDispRollData)
//            mRollSeries.addFirst(null, data.roll);
//
//        mLinAccelSeries.removeLast();
//        if (mDispPitchData)
//            mPitchSeries.removeLast();
//        if (mDispRollData)
//            mRollSeries.removeLast();
//    }

//    private void addDataPoint(SensorDataModel data, int index) {
//        // add the last sample to the data history
//        LinkedList<Number> laVals = mLinAccelSeries.getyVals();
//        laVals.add(index, data.linAccel);
//
//        // get rid the oldest sample in history
//        if (mLinAccelSeries.size() > mDataSeriesSize) {
//            mLinAccelSeries.removeLast();
//        }
//
//        if (mDispPitchData) {
//            // add the last sample to the data history
//            LinkedList<Number> pitchVals = mPitchSeries.getyVals();
//            pitchVals.add(index, data.pitch);
//            if (mPitchSeries.size() > mDataSeriesSize) {
//                mPitchSeries.removeLast();
//            }
//        }
//
//        if (mDispRollData) {
//            // add the last sample to the data history
//            LinkedList<Number> rollVals = mRollSeries.getyVals();
//            rollVals.add(index, data.roll);
//            if (mRollSeries.size() > mDataSeriesSize) {
//                mRollSeries.removeLast();
//            }
//        }
//    }


//    private void baselinePlot() {
//
//        for (int i = 0; i < 3 * mDataSeriesSize; i++) {
//            mLinAccelSeries.addLast(null, MAX_RANGE);
//            if (mLinAccelSeries.size() > mDataSeriesSize) {
//                mLinAccelSeries.removeFirst();
//            }
//
//            mVelocitySeries.addLast(null, MAX_RANGE);
//            if (mVelocitySeries.size() > mDataSeriesSize) {
//                mVelocitySeries.removeFirst();
//            }
//
//            if (mDispPitchData) {
//                mPitchSeries.addLast(null, MAX_RANGE);
//                if (mPitchSeries.size() > mDataSeriesSize) {
//                    mPitchSeries.removeFirst();
//                }
//            }
//
//            if (mDispRollData) {
//                mRollSeries.addLast(null, MAX_RANGE);
//                if (mRollSeries.size() > mDataSeriesSize) {
//                    mRollSeries.removeFirst();
//                }
//            }
//        }
//        mSensorDataPlot.redraw();
//    }

//        LineAndPointFormatter format;
//
//        format = new LineAndPointFormatter(Color.argb(PLOT_LINE_ALPHA, 100, 0, 0), null, null, null);
//        format.getLinePaint().setStrokeWidth(PLOT_LINE_WIDTH);
//        format.setInterpolationParams(
//                new CatmullRomInterpolator.Params(30, CatmullRomInterpolator.Type.Uniform));
//        mSensorDataPlot.addSeries(mLinAccelSeries, format);
//
//        format = new LineAndPointFormatter(Color.argb(PLOT_LINE_ALPHA, 0, 0, 0), null, null, null);
//        format.getLinePaint().setStrokeWidth(PLOT_LINE_WIDTH);
//        format.setInterpolationParams(
//                new CatmullRomInterpolator.Params(30, CatmullRomInterpolator.Type.Uniform));
//        mSensorDataPlot.addSeries(mVelocitySeries, format);
//
//        if (mDispPitchData) {
//            format = new LineAndPointFormatter(Color.argb(PLOT_LINE_ALPHA, 0, 100, 0), null, null, null);
//            format.getLinePaint().setStrokeWidth(PLOT_LINE_WIDTH);
//            format.setInterpolationParams(
//                    new CatmullRomInterpolator.Params(30, CatmullRomInterpolator.Type.Uniform));
//            mSensorDataPlot.addSeries(mPitchSeries, format);
//        }
//
//        if (mDispRollData) {
//            format = new LineAndPointFormatter(Color.argb(PLOT_LINE_ALPHA, 0, 0, 100), null, null, null);
//            format.getLinePaint().setStrokeWidth(PLOT_LINE_WIDTH);
//            format.setInterpolationParams(
//                    new CatmullRomInterpolator.Params(30, CatmullRomInterpolator.Type.Uniform));
//            mSensorDataPlot.addSeries(mRollSeries, format);
//        }

