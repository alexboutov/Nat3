package com.sporttech.videosensorplayback;

import android.app.Application;
import android.os.Handler;
import android.util.ArrayMap;
import android.widget.TextView;
import com.androidplot.xy.BoundaryMode;
import com.androidplot.xy.XYPlot;
import com.androidplot.xy.XYSeries;
import java.util.ArrayList;
import java.util.concurrent.ScheduledFuture;

/** SensorDataPlayer, part 1 of 6 (code moved from SensorDataPlayer.java on 2026-12-15, not changed): the fields,
 * isValidData, scaleVerticalScale, TaskScheduler, DynamicXYSeries.
 */
public abstract class SensorDataPlayerPart01 extends Application {
    VideoPlaybackActivity mParentActivity;
    com.kaopiz.kprogresshud.KProgressHUD mHud;
    SensorDataFile mSensorDataFile;
    boolean mPlayerInitialized;

    XYPlot mSensorDataPlot = null;
    DynamicXYSeries mLinAccelSeries = null;
    DynamicXYSeries mVelocitySeries = null;
    DynamicXYSeries mPitchSeries = null;
    DynamicXYSeries mRollSeries = null;
    DynamicXYSeries mPlpfSeries = null;
    DynamicXYSeries mThreshPlusSeries = null;
    DynamicXYSeries mThreshMinusSeries = null;

    TextView mLinAccelDisp;
    TextView mTimeLabel;

    ArrayList<SensorDataModel> mSensorDispData;
    Integer mCurDataPoint;
    ScheduledFuture<?> mSensorFileReadTask;
    TaskScheduler mVideoTimeAcquisitionTask;
    Runnable mTimeAcqRunnable;

    int mDataPlaybackRate;
    int mDataSeriesSize;
    float mSyncOffset;
    float mVideoPlayerTime;

    boolean mDispPitchData;
    boolean mDispRollData;
    boolean mDispAccelData;
    boolean mDispDecelData;
    boolean mDispVelocityData;
    boolean mDispPlpfData;
    boolean mDispThreshPlusData;
    boolean mDispThreshMinusData;


    /* scale of data */
    protected float mVertScale = 1.0f;
    protected float mHorizScale = 1.0f;
    protected float mVelScale = 1.0f;

    /* playback settings */
    final int DEFAULT_DATA_PLAYBACK_RATE = 50;  //ms
    final int DEFAULT_DATA_HIST_SIZE = 300;
    final int TARGET_DATA_POINTS_PER_SEC = 40;
    final float MAX_RANGE = 100.0f;
    float SYNC_OFFSET_CHNG_SIZE = 0.05f;

    /* display visual settings */
    int PLOT_LINE_ALPHA = 200;
    final float PLOT_LINE_WIDTH = 8.0f;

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

    /* https://stackoverflow.com/questions/6700802/android-timer-updating-a-textview-ui */
    public class TaskScheduler extends Handler {
        ArrayMap<Runnable,Runnable> tasks = new ArrayMap<>();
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
        String mTitle;
        int mWriteLoc = 0;
        int mSeriesSize;
        Number mDataBuf[];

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
