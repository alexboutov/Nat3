package com.sporttech.videosensorplayback;

import android.graphics.Color;
import android.os.Build;
import androidx.annotation.RequiresApi;
import android.util.Log;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/** SensorDataPlayer, part 5 of 6 (code moved from SensorDataPlayer.java on 2026-12-15, not changed):
 * startSensorPlayback, restartSensorPlayback.
 */
public abstract class SensorDataPlayerPart05 extends SensorDataPlayerPart04 {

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
}

// Commented-out code from the end of SensorDataPlayer.java, moved here on 2026-12-15:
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

