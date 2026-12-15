package com.sporttech.videosensorplayback;

import android.widget.TextView;
import android.widget.Toast;

/** SensorDataPlayer, part 2 of 6 (code moved from SensorDataPlayer.java on 2026-12-15, not changed):
 * scaleHorizontalScale, setVelScale, setVelMovAvgWindow, setLaMovAvgWindow, setPitchDisp, setRollDisp,
 * setAccelDisp, setDecelDisp, setPlpfDisp, setThreshPlusDisp, setThreshMinusDisp, setVelocityDisp,
 * increaseDataOffset, decreaseDataOffset, getSyncOffset, setSyncOffset, getCurDataTimestamp, getStartTime,
 * exportData, dispSwimData, setIsForward, getIsForward.
 */
public abstract class SensorDataPlayerPart02 extends SensorDataPlayerPart01 {
    public abstract void restartSensorPlayback(boolean reloadDataFile);  // implemented in a later part
    abstract float convertSensorTimeToVideoTime(float sensorTimestamp);  // implemented in a later part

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
}
