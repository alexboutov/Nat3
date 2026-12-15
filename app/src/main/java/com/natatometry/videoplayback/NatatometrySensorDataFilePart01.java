package com.natatometry.videoplayback;

import com.natatometry.SwimSession;
import com.sporttech.videosensorplayback.SensorDataFile;
import com.sporttech.videosensorplayback.SensorDataModel;

/** NatatometrySensorDataFile, part 1 of 2 (code moved from NatatometrySensorDataFile.java on 2026-12-15, not
 * changed): the fields, parseSensorDataLine, getStartDataNormTime, getStopDataNormTime, setVelMoveAvgWindow,
 * setLaMoveAvgWindow, setIsForward, getIsForward.
 */
public abstract class NatatometrySensorDataFilePart01 extends SensorDataFile {
    /** Passes the arguments on to the class above (split on 2026-12-15). */
    NatatometrySensorDataFilePart01(String filePath) {
        super(filePath);
    }


    SwimSession mSwimSession;
    float mSensorTimestamp;
    int mPercPosAccel;

    @Override
    protected SensorDataModel parseSensorDataLine(String line) {
        String[] sensorData = line.split(",");
        SensorDataModel rawData = new SensorDataModel();

        try {
            // test for a non-numerical value (e.g. header row)
            float testFloat = Float.parseFloat(sensorData[0]);
        } catch (Exception ex) {
            return null;
        }

        if (sensorData.length == 10) {
            /* old way - 1.20 and before */
            rawData.timestamp = Float.parseFloat(sensorData[0]);
            rawData.duration = Float.parseFloat(sensorData[1]);

            float lax = Float.parseFloat(sensorData[2]);
            float lay = Float.parseFloat(sensorData[3]);
            float laz = Float.parseFloat(sensorData[4]);
            float linAccel = (float)Math.sqrt(lax*lax + lay*lay + laz*laz);

            rawData.heading = Float.parseFloat(sensorData[5]);
            rawData.pitch = Float.parseFloat(sensorData[6]);
            rawData.roll = Float.parseFloat(sensorData[7]);
            rawData.linAccel = Float.parseFloat(sensorData[8]);
            rawData.velocity = Float.parseFloat(sensorData[9]);
        } else if (sensorData.length == 9) {
            /* new way as of 1.21 */
            rawData.duration = Float.parseFloat(sensorData[1]);
            if (mSensorTimestamp == 0)
                mSensorTimestamp = Float.parseFloat(sensorData[0]);
            else
                mSensorTimestamp += rawData.duration;
            rawData.timestamp = mSensorTimestamp;

            float lax = Float.parseFloat(sensorData[2]);
            float lay = Float.parseFloat(sensorData[3]);
            float laz = Float.parseFloat(sensorData[4]);
            float linAccel = (float)Math.sqrt(lax*lax + lay*lay + laz*laz);

            rawData.heading = Float.parseFloat(sensorData[5]);
            rawData.pitch = Float.parseFloat(sensorData[6]);
            rawData.roll = Float.parseFloat(sensorData[7]);
            rawData.linAccel = Float.parseFloat(sensorData[8]);
        } else {
            /* new way as of 1.61 */
            rawData.duration = Float.parseFloat(sensorData[1]);
            if (mSensorTimestamp == 0)
                mSensorTimestamp = Float.parseFloat(sensorData[0]);
            else
                mSensorTimestamp += rawData.duration;
            rawData.timestamp = mSensorTimestamp;

            rawData.heading = Float.parseFloat(sensorData[2]);
            rawData.pitch = Float.parseFloat(sensorData[3]);
            rawData.roll = Float.parseFloat(sensorData[4]);
            rawData.linAccel = Float.parseFloat(sensorData[5]);
        }

        return rawData;
    }

    @Override
    protected float getStartDataNormTime() {
        if (mValidData) {
            float startTime = mSwimSession.getStartDataNormTime();
            if (startTime == 0.0f)
                return mRawDataList.get(0).timestamp;
            else
                return startTime;
        } else {
            return 0.0f;
        }
    }

    @Override
    protected float getStopDataNormTime() {
        if (mValidData) {
            float stopTime = mSwimSession.getStopDataNormTime();
            if (stopTime == 0.0f)
                return mRawDataList.get(mRawDataList.size() - 1).timestamp;
            else
                return stopTime;
        } else {
            return 0.0f;
        }
    }

    @Override
    protected void setVelMoveAvgWindow(int moveAvgWindow) {
        mSwimSession.setVelMoveAvgWindow(moveAvgWindow);
    }

    @Override
    protected void setLaMoveAvgWindow(int moveAvgWindow) {
        mSwimSession.setLaMoveAvgWindow(moveAvgWindow);
    }

    @Override
    protected void setIsForward(boolean isForward) {
        mSwimSession.setIsForward(isForward);
    }

    @Override
    protected boolean getIsForward() {
        return mSwimSession.isForward();
    }
}
