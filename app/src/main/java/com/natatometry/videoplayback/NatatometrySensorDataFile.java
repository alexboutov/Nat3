package com.natatometry.videoplayback;

import android.graphics.Color;
import androidx.appcompat.app.AppCompatActivity;
import android.widget.TextView;

import com.natatometry.Constants;
import com.natatometry.SwimSession;
import com.sporttech.videosensorplayback.SensorDataFile;
import com.sporttech.videosensorplayback.SensorDataModel;

import org.apache.commons.math3.stat.regression.SimpleRegression;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.util.ArrayList;

/**
 * Created by Keller on 12/14/2018.
 */

public class NatatometrySensorDataFile extends SensorDataFile {

    private SwimSession mSwimSession;
    private float mSensorTimestamp;
    private int mPercPosAccel;

    public NatatometrySensorDataFile(SwimSession swimSession) {
        super(swimSession.getSensorDataFilePath());

        mSwimSession = swimSession;
        mSensorTimestamp = 0.0f;
    }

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

    @Override
    protected ArrayList<SensorDataModel> getSensorDispData(AppCompatActivity activity) {
        ArrayList<SensorDataModel> sensorDispList = new ArrayList<>();

        float startTime = mSwimSession.getStartDataNormTime();
        float stopTime = mSwimSession.getStopDataNormTime();
        float velAvgPerCycle = mSwimSession.getVelAvgPerCycle();
        boolean forward = mSwimSession.isForward();
        int VEL_MA_Window = mSwimSession.getVelMoveAvgWindow();
        int LA_MA_Window = mSwimSession.getLaMoveAvgWindow();

        /* calculate the raw velocity value */
        float prevVelocity = 0;
        for (SensorDataModel rawData : mRawDataList) {
            rawData.velocity = prevVelocity + rawData.linAccel * rawData.duration;
            prevVelocity = rawData.velocity;
        }

        /* use regression to find the slope and intercept for the velocity data we are interested in */
        SimpleRegression simpleRegression = new SimpleRegression();
        for (SensorDataModel rawData : mRawDataList) {
            if (((rawData.timestamp > startTime) && (rawData.timestamp < stopTime)) || (stopTime == 0)) {
                //should timestamp here be based on duration times instead of data capture times?
                simpleRegression.addData(rawData.timestamp, ((forward) ? rawData.velocity : -rawData.velocity));
            }
        }
        float slope = (float) simpleRegression.getSlope();
        float intercept = (float) simpleRegression.getIntercept();

        /* populate the display data from the raw data */
        for (SensorDataModel rawData : mRawDataList) {
            SensorDataModel sdm = new SensorDataModel();

            sdm.timestamp = rawData.timestamp;
            sdm.duration = rawData.duration;
            sdm.heading = rawData.heading;
            sdm.pitch = rawData.pitch;
            sdm.roll = normAngle180(rawData.roll);
            sdm.linAccel = ((forward) ? rawData.linAccel : -rawData.linAccel);
            sdm.velocity = ((forward) ? rawData.velocity : -rawData.velocity) - (rawData.timestamp * slope + intercept) + velAvgPerCycle;
//            String logStr = String.format("%f :: %f", rawData.timestamp, rawData.velocity);
//            Log.i("VELOCITY", logStr);

            sensorDispList.add(sdm);
        }

        /* now apply the moving average smoothing of the velocity data if there is enough data */
        if (sensorDispList.size() > VEL_MA_Window * 2) {
            float V_MA = 0.0f;
            for (int i = VEL_MA_Window; i < sensorDispList.size() - VEL_MA_Window; i++) {
                /* calculate velocity moving average */
                for (int j = 0; j < 2 * VEL_MA_Window; j++) {
                    SensorDataModel sdm = sensorDispList.get(i - VEL_MA_Window + j);
                    V_MA = V_MA + sdm.velocity;
                }
                V_MA = V_MA / (2 * VEL_MA_Window + 1);
                SensorDataModel dispData = sensorDispList.get(i);
                dispData.velocity = V_MA;
            }
        }

        /* now apply the moving average smoothing of the linear accel data if there is enough data */
        if (sensorDispList.size() > LA_MA_Window * 2) {
            float LA_MA = 0.0f;
            for (int i = LA_MA_Window; i < sensorDispList.size() - LA_MA_Window; i++) {
                /* calculate velocity moving average */
                for (int j = 0; j < 2 * LA_MA_Window; j++) {
                    SensorDataModel sdm = sensorDispList.get(i - LA_MA_Window + j);
                    LA_MA = LA_MA + sdm.linAccel;
                }
                LA_MA = LA_MA / (2 * LA_MA_Window + 1);
                SensorDataModel dispData = sensorDispList.get(i);
                dispData.linAccel = LA_MA;
            }
        }

        return sensorDispList;
    }

    @Override
    protected void exportData(ArrayList<SensorDataModel> sensorDispList) {
        try {
            StringBuffer sb = new StringBuffer();
            float startTime = mSwimSession.getStartDataNormTime();
            float stopTime = mSwimSession.getStopDataNormTime();
            float syncOffset = mSwimSession.getSyncOffset() + 0.115f;  //emperical offset
            int numPosAccels = 0, totalNumAccels = 0;

            sb.append("timestamp,duration,heading,pitch,roll,P,velocity");
            sb.append(System.getProperty("line.separator"));

            for (SensorDataModel sdm : sensorDispList) {
                float offsetTimestamp = sdm.timestamp + syncOffset;
                if (((offsetTimestamp >= startTime) && (offsetTimestamp <= stopTime)) || (stopTime == 0)) {
                    String outStr = String.format("%f,%f,%f,%f,%f,%f,%f",
                            offsetTimestamp, sdm.duration, sdm.heading, sdm.pitch, sdm.roll, sdm.linAccel, sdm.velocity);
                    sb.append(outStr);
                    sb.append(System.getProperty("line.separator"));

                    if (sdm.linAccel > 0)
                        numPosAccels++;

                    totalNumAccels++;
                }
            }

            mPercPosAccel = (int)((float)numPosAccels/(float)totalNumAccels * 100.0f);

            File outFile = new File(Constants.DATA_DIR + "/" + mSwimSession.getBaseName() + "_" + Integer.toString((int)startTime) + "_exp.csv");
            BufferedWriter bwr = new BufferedWriter(new FileWriter(outFile));

            bwr.write(sb.toString());
            bwr.flush();
            bwr.close();

        } catch (Exception ex) {
            ex.printStackTrace();
        }
    }

    @Override
    protected void dispSwimData(TextView textView) {
        textView.setText(String.format("A = %d%%", mPercPosAccel));
        if (mPercPosAccel >= 50)
            textView.setTextColor(Color.BLUE);
        else
            textView.setTextColor(Color.RED);
    }

    private float normAngle180(float angle) {

        return angle;
//        float norm_angle;
//
//        angle += 180.0f;
//
//        if (angle > 180.0f)
//            norm_angle = angle - 360.0f;
//        else if (angle < -180.0f)
//            norm_angle = angle + 360.0f;
//        else
//            norm_angle = angle;
//
//        return norm_angle;
    }
}

