package com.sporttech.videosensorplayback;

import android.graphics.Color;
import android.view.View;
import android.widget.TextView;
import com.androidplot.xy.BoundaryMode;
import com.androidplot.xy.SimpleXYSeries;
import com.androidplot.xy.StepMode;
import com.androidplot.xy.XYGraphWidget;
import com.androidplot.xy.XYPlot;
import java.text.DecimalFormat;
import com.natatometry.R;

/**
 * Created by Keller  on 11/16/2018.
 */
/** SensorDataPlayer, the last of 6 classes, each extending the one before: SensorDataPlayerPart01 >
 * SensorDataPlayerPart02 > SensorDataPlayerPart03 > SensorDataPlayerPart04 > SensorDataPlayerPart05 >
 * SensorDataPlayer. Split on 2026-12-15 (code moved, not changed). This part: constructor.
 */
public class SensorDataPlayer extends SensorDataPlayerPart05 {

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
