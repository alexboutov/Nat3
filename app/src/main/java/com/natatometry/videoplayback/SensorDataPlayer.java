package com.natatometry.videoplayback;

import android.graphics.Color;
import android.os.Handler;
import android.util.ArrayMap;
import android.view.View;
import android.widget.TextView;

import com.androidplot.xy.BoundaryMode;
import com.androidplot.xy.FastLineAndPointRenderer;
import com.androidplot.xy.SimpleXYSeries;
import com.androidplot.xy.StepMode;
import com.androidplot.xy.XYGraphWidget;
import com.androidplot.xy.XYPlot;
import com.google.android.exoplayer2.SimpleExoPlayer;
import com.natatometry.R;
import com.natatometry.utils.AppPrefsManager;

import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.LinkedList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * Created by Keller  on 11/16/2018.
 */

public abstract class SensorDataPlayer {
    private VideoPlaybackActivity mParentActivity;
    private String mSensorDataPath;

    private XYPlot mSensorDataPlot = null;
    private SimpleXYSeries mLinAccelHistorySeries = null;
    private SimpleXYSeries mVelocityHistorySeries = null;
    private SimpleXYSeries mPitchHistorySeries = null;
    private SimpleXYSeries mRollHistorySeries = null;

    private TextView mLinAccelDisp;
    private TextView mTimeLabel;

    private ArrayList<LinAccelDataModel> mLinAccelData;
    private Integer mCurDataPoint;
    private ScheduledFuture<?> mSensorFileReadTask;
    private TaskScheduler mVideoTimeAcquisitionTask;
    private Runnable mTimeAcqRunnable;

    private int mDataPlaybackRate;
    private int mDataHistorySize;
    private float mSyncOffset;
    private float mVideoPlayerTime;

    private boolean mDispPitchData;
    private boolean mDispRollData;
    private boolean mDispAccelData;
    private boolean mDispDecelData;

    private ButterworthFilter mBwFilter;

    /* scale of data */
    private int MAX_RANGE = 35000;  //default, overridden once read in sensor data file
    protected float mLaScaleMultiplier = 1.0f;

    /* playback settings */
    private final int DEFAULT_DATA_PLAYBACK_RATE = 50;  //ms
    private int RATE_DIVIDER = 1;  //playback at rate
    private final int MS_DATA_ONSCREEN = 2000;  //ms
    private float SYNC_OFFSET_CHNG_SIZE = 0.05f;

    /* display visual settings */
    private int PLOT_LINE_ALPHA = 150;
    private final float PLOT_LINE_WIDTH = 8.0f;

    public SensorDataPlayer(VideoPlaybackActivity parentActivity, String sensorDataPath) {
        mParentActivity = parentActivity;
        mSensorDataPlot = (XYPlot) mParentActivity.findViewById(R.id.avHistoryPlot);
        mLinAccelDisp = (TextView) mParentActivity.findViewById(R.id.pb_lin_accel);
        mTimeLabel = (TextView) mParentActivity.findViewById(R.id.pb_info);

        mSensorDataPath = sensorDataPath;

        mDataPlaybackRate = DEFAULT_DATA_PLAYBACK_RATE;//getDataPlaybackRate();
        mDataHistorySize = getDataHistorySize();
        mBwFilter = new ButterworthFilter();
        mBwFilter.init(2, 15);

        // setup the graph
        mLinAccelHistorySeries = new SimpleXYSeries("");
        mLinAccelHistorySeries.useImplicitXVals();
        mVelocityHistorySeries = new SimpleXYSeries("");
        mVelocityHistorySeries.useImplicitXVals();
        mPitchHistorySeries = new SimpleXYSeries("");
        mPitchHistorySeries.useImplicitXVals();
        mRollHistorySeries = new SimpleXYSeries("");
        mRollHistorySeries.useImplicitXVals();

        mDispPitchData = AppPrefsManager.instance().displayPitch();
        mDispRollData = AppPrefsManager.instance().displayRoll();
        mDispAccelData = AppPrefsManager.instance().displayAccel();
        mDispDecelData = AppPrefsManager.instance().displayDecel();

        addPlotSeries();

//        mSensorDataPlot.setDomainStepMode(StepMode.INCREMENT_BY_VAL);
        mSensorDataPlot.setDomainStepMode(StepMode.SUBDIVIDE);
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
        mLinAccelData = parseDataFile();
        if (mLinAccelData != null) {
            mCurDataPoint = 0;
        }
    }

    public void startSensorPlayback() {
        mVideoTimeAcquisitionTask = new TaskScheduler();
        mTimeAcqRunnable = new Runnable() {
            public void run() {
                mVideoPlayerTime = mParentActivity.getMediaPlayer().getCurrentPosition() * 0.001f;
            }
        };
        mVideoTimeAcquisitionTask.scheduleAtFixedRate(mTimeAcqRunnable, mDataPlaybackRate/2);

        ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
        mSensorFileReadTask = scheduler.scheduleAtFixedRate
                (new Runnable() {
                    public void run() {
                        synchronized (mCurDataPoint) {
                            try {
                                float videoTimestamp = mVideoPlayerTime;

                                if ((mCurDataPoint < mLinAccelData.size()) && (mCurDataPoint > 0)) {
                                    float convertedSensorTimestamp;
                                    LinAccelDataModel data = null;

                                    data = mLinAccelData.get(mCurDataPoint);
                                    convertedSensorTimestamp = convertSensorTimeToVideoTime(data.timestamp);

                                    if (mCurDataPoint > (mDataHistorySize / 2)) {
                                        while ((mCurDataPoint < mLinAccelData.size()) && (convertedSensorTimestamp < videoTimestamp)) {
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

//                                        final String laStr = String.format("Accel: %4.2f", data.linAccel);
//                                        final String velocityStr = String.format("Velocity: %4.2f", data.velocity);
//                                        mParentActivity.runOnUiThread(new Runnable() {
//                                            public void run() {
//                                                mLinAccelDisp.setText(laStr);
//                                            }
//                                        });

                                            if (convertedSensorTimestamp < videoTimestamp)
                                                mCurDataPoint++;
                                            data = mLinAccelData.get(mCurDataPoint);
                                            convertedSensorTimestamp = convertSensorTimeToVideoTime(data.timestamp);
                                        }

//                                    if (data.timestamp < (System.currentTimeMillis()-initTime+mStartTime)/1000.0f) //check against real time
//                                        final String tsStr = String.format("%.2f\n%.2f\n%.2f", videoTimestamp, data.timestamp + SYNC_OFFSET_BASELINE + SYNC_FUDGE_FACTOR,
//                                                offset);
//                                    final String tsStr = String.format("%.2f\n%.2f\n%.2f", videoTimestamp, data.timestamp + SYNC_OFFSET_BASELINE + SYNC_FUDGE_FACTOR, (System.currentTimeMillis()-initTime+mStartTime)/1000.0f);
//                                    final String tsStr = String.format("%.2f", videoTimestamp - data.timestamp - SYNC_OFFSET_BASELINE - SYNC_FUDGE_FACTOR);
//                                    final String tsStr = String.format("%.2f", mMediaPlayer.getTime()/1000.0f);
//                                    final String tsStr = String.format("%.2f", videoTimestamp);
//                                    mParentActivity.runOnUiThread(new Runnable() {
//                                        public void run() {
//                                            mTimeLabel.setText(tsStr);
//                                        }
//                                    });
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
                            } catch (Exception ex) {
                                ex.printStackTrace();
                            }
                        }
                    }
                }, 0, mDataPlaybackRate, TimeUnit.MILLISECONDS);
    }

    public void restartSensorPlayback()
    {
        stopSensorPlayback();
        clearPlot();
        addPlotSeries();
        refreshDataPosition();
//        baselinePlot();
        startSensorPlayback();
    }

    public void scaleLinearAccel(float multiplier) {
        mLaScaleMultiplier = multiplier;
        mLinAccelData = parseDataFile();
        restartSensorPlayback();
    }

    public void setPitchDisp(boolean enabled) {
        mDispPitchData = enabled;
        AppPrefsManager.instance().setDisplayPitch(enabled);
        restartSensorPlayback();
    }

    public void setRollDisp(boolean enabled) {
        mDispRollData = enabled;
        AppPrefsManager.instance().setDisplayRoll(enabled);
        restartSensorPlayback();
    }

    public void setAccelDisp(boolean enabled) {
        mDispAccelData = enabled;
        AppPrefsManager.instance().setDisplayAccel(enabled);
        restartSensorPlayback();
    }

    public void setDecelDisp(boolean enabled) {
        mDispDecelData = enabled;
        AppPrefsManager.instance().setDisplayDecel(enabled);
        restartSensorPlayback();
    }

    public void increaseDataOffset() {
        mSyncOffset += SYNC_OFFSET_CHNG_SIZE;
        restartSensorPlayback();
    }

    public void decreaseDataOffset() {
        mSyncOffset -= SYNC_OFFSET_CHNG_SIZE;
        restartSensorPlayback();
    }

    public float getSyncOffset()
    {
        return -mSyncOffset;
    }

    public void setSyncOffset(float syncOffset)
    {
        mSyncOffset = -syncOffset;
        restartSensorPlayback();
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

        if (mDispPitchData) {
            // add the last sample to the data history
//            mPitchHistorySeries.addLast(null, data.pitch);
            LinkedList<Number> pitchVals = mPitchHistorySeries.getyVals();
            pitchVals.add(index, data.pitch);
            if (mPitchHistorySeries.size() > mDataHistorySize) {
                mPitchHistorySeries.removeLast();
            }
        }

        if (mDispRollData) {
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
        if (mDispAccelData && data.linAccelDisp > 0)
            mLinAccelHistorySeries.addLast(null, data.linAccelDisp);
        else if (mDispDecelData && data.linAccelDisp < 0)
            mLinAccelHistorySeries.addLast(null, data.linAccelDisp);
        else
            mLinAccelHistorySeries.addLast(null, 0);
//        mLinAccelHistorySeries.addLast(null, data.bwFiltLinAccel);
        // get rid the oldest sample in history
        try {
            if (mLinAccelHistorySeries.size() > mDataHistorySize) {
                mLinAccelHistorySeries.removeFirst();
            }
        } catch (Exception ex) {
            ex.printStackTrace();
        }

        mVelocityHistorySeries.addLast(null, data.velocityDisp);
        // get rid the oldest sample in history
        if (mVelocityHistorySeries.size() > mDataHistorySize) {
            mVelocityHistorySeries.removeFirst();
        }

        if (mDispPitchData) {
            // add the last sample to the data history
            mPitchHistorySeries.addLast(null, data.pitch);
            if (mPitchHistorySeries.size() > mDataHistorySize) {
                mPitchHistorySeries.removeFirst();
            }
        }

        if (mDispRollData) {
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
        if (mDispPitchData)
            mPitchHistorySeries.addFirst(null, data.pitch);
        if (mDispRollData)
            mRollHistorySeries.addFirst(null, data.roll);

        mLinAccelHistorySeries.removeLast();
        if (mDispPitchData)
            mPitchHistorySeries.removeLast();
        if (mDispRollData)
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

        lpf = new FastLineAndPointRenderer.Formatter(Color.argb(PLOT_LINE_ALPHA, 100, 0, 0), null, null);
        lpf.getLinePaint().setStrokeWidth(PLOT_LINE_WIDTH);
        mSensorDataPlot.addSeries(mLinAccelHistorySeries, lpf);

        lpf = new FastLineAndPointRenderer.Formatter(Color.argb(PLOT_LINE_ALPHA, 0, 0, 0), null, null);
        lpf.getLinePaint().setStrokeWidth(PLOT_LINE_WIDTH);
        mSensorDataPlot.addSeries(mVelocityHistorySeries, lpf);

        if (mDispPitchData) {
            lpf = new FastLineAndPointRenderer.Formatter(Color.argb(PLOT_LINE_ALPHA, 0, 100, 0), null, null);
            lpf.getLinePaint().setStrokeWidth(PLOT_LINE_WIDTH);
            mSensorDataPlot.addSeries(mPitchHistorySeries, lpf);
        }

        if (mDispRollData) {
            lpf = new FastLineAndPointRenderer.Formatter(Color.argb(PLOT_LINE_ALPHA, 0, 0, 100), null, null);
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

            if (mDispPitchData) {
                mPitchHistorySeries.addLast(null, MAX_RANGE);
                if (mPitchHistorySeries.size() > mDataHistorySize) {
                    mPitchHistorySeries.removeFirst();
                }
            }

            if (mDispRollData) {
                mRollHistorySeries.addLast(null, MAX_RANGE);
                if (mRollHistorySeries.size() > mDataHistorySize) {
                    mRollHistorySeries.removeFirst();
                }
            }
        }
        mSensorDataPlot.redraw();
    }

    public void refreshDataPosition()
    {
        SimpleExoPlayer mediaPlayer = mParentActivity.getMediaPlayer();

        if (mediaPlayer != null) {
            float videoPlayerTime = mediaPlayer.getCurrentPosition() * 0.001f;

            //find the data point that corresponds to current timestamp
            synchronized (mCurDataPoint) {
                mCurDataPoint = 0;

                for (LinAccelDataModel data : mLinAccelData) {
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

    private ArrayList<LinAccelDataModel> parseDataFile() {

        ArrayList<LinAccelDataModel> dataList = new ArrayList<>();
        float maxLinAccel = -Float.MAX_VALUE;
        float minLinAccel = Float.MAX_VALUE;
        int dataFilt = 0;

        try {
            // Open the file
            FileInputStream fstream = new FileInputStream(mSensorDataPath);
            BufferedReader br = new BufferedReader(new InputStreamReader(fstream));
            String strLine;

            while ((strLine = br.readLine()) != null) {
                dataFilt++;
                dataFilt %= 3;
                if (dataFilt == 0) {
                    LinAccelDataModel linAccelData;

                    linAccelData = parseSensorDataLine(strLine);

                    if (linAccelData.linAccelDisp < minLinAccel)
                        minLinAccel = linAccelData.linAccelDisp;
                    if (linAccelData.linAccelDisp > maxLinAccel)
                        maxLinAccel = linAccelData.linAccelDisp;

                    dataList.add(linAccelData);
                }
            }
            br.close();
        } catch (Exception ex) {
            ex.printStackTrace();
        }

        /* determine the max of the linear accel data and adjust everything accordingly */
//        MAX_RANGE = (int) (0.9f * maxLinAccel);
        MAX_RANGE = (int) (getLaScale() / mLaScaleMultiplier * maxLinAccel);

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

    abstract protected LinAccelDataModel parseSensorDataLine(String line);

    abstract protected float getLaScale();

    private int getDataHistorySize() {
        return (MS_DATA_ONSCREEN / (DEFAULT_DATA_PLAYBACK_RATE / RATE_DIVIDER));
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
