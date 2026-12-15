package com.sporttech.videosensorplayback;

import android.content.Context;
import android.graphics.Color;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;
import androidx.annotation.RequiresApi;
import android.util.Log;
import com.androidplot.xy.FastLineAndPointRenderer;
import com.google.android.exoplayer2.SimpleExoPlayer;

/** SensorDataPlayer, part 3 of 6 (code moved from SensorDataPlayer.java on 2026-12-15, not changed):
 * addDataPoint, clearPlot, addPlotSeries, refreshDataPosition, stopSensorPlayback, convertSensorTimeToVideoTime.
 */
public abstract class SensorDataPlayerPart03 extends SensorDataPlayerPart02 {

    @RequiresApi(api = Build.VERSION_CODES.O)
    void addDataPoint(SensorDataModel data) {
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

    void clearPlot() {
        mSensorDataPlot.clear();
        mLinAccelSeries.clear();
        mVelocitySeries.clear();
        mPitchSeries.clear();
        mRollSeries.clear();
        mPlpfSeries.clear();
        mThreshPlusSeries.clear();
        mThreshMinusSeries.clear();
    }

    void addPlotSeries() {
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

    float convertSensorTimeToVideoTime(float sensorTimestamp) {
        return sensorTimestamp - mSyncOffset;
    }
}
