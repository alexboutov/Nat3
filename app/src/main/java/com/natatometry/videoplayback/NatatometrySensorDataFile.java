package com.natatometry.videoplayback;

import android.support.v7.app.AppCompatActivity;
import android.util.Log;

import com.natatometry.SwimSession;
import com.sporttech.videosensorplayback.SensorDataFile;
import com.sporttech.videosensorplayback.SensorDataModel;

import org.apache.commons.math3.stat.regression.SimpleRegression;

import java.util.ArrayList;

/**
 * Created by Keller on 12/14/2018.
 */

public class NatatometrySensorDataFile extends SensorDataFile {

    private SwimSession mSwimSession;

    public NatatometrySensorDataFile(SwimSession swimSession) {
        super(swimSession.getSensorDataFilePath());

        mSwimSession = swimSession;
    }

    @Override
    protected SensorDataModel parseSensorDataLine(String line) {
        String[] sensorData = line.split(",");
        SensorDataModel rawData = new SensorDataModel();

        rawData.timestamp = Float.parseFloat(sensorData[0]);
        if (sensorData.length == 9) {
            rawData.heading = 0;
            rawData.pitch = Float.parseFloat(sensorData[5]);
            rawData.roll = Float.parseFloat(sensorData[6]);
            rawData.linAccel = Float.parseFloat(sensorData[7]);
            rawData.velocity = Float.parseFloat(sensorData[8]);
        } else {
            rawData.heading = Float.parseFloat(sensorData[5]);
            rawData.pitch = Float.parseFloat(sensorData[6]);
            rawData.roll = Float.parseFloat(sensorData[7]);
            rawData.linAccel = Float.parseFloat(sensorData[8]);
            rawData.velocity = Float.parseFloat(sensorData[9]);
        }

        return rawData;
    }

    @Override
    protected float getStartDataNormTime() {
        float startTime = mSwimSession.getStartDataNormTime();

        if (startTime == 0.0f)
            return mRawDataList.get(0).timestamp;
        else
            return startTime;
    }

    @Override
    protected float getStopDataNormTime() {
        float stopTime = mSwimSession.getStopDataNormTime();

        if (stopTime == 0.0f)
            return mRawDataList.get(mRawDataList.size()-1).timestamp;
        else
            return stopTime;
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
    protected ArrayList<SensorDataModel> getSensorDispData(AppCompatActivity activity) {
        ArrayList<SensorDataModel> tempDataList = new ArrayList<>();
        ArrayList<SensorDataModel> tempVelDataList;
        ArrayList<SensorDataModel> sensorDispList;
        float prevVelocity = 0;
        float prevFilteredVelocity = 0;
        SimpleRegression simpleRegression = new SimpleRegression();
        float intercept;
        float slope;

        float startTime = mSwimSession.getStartDataNormTime();
        float stopTime = mSwimSession.getStopDataNormTime();
        float velAvgPerCycle = mSwimSession.getVelAvgPerCycle();
        boolean north = mSwimSession.isNorth();
        int VEL_MA_Window = mSwimSession.getVelMoveAvgWindow();
        int LA_MA_Window = mSwimSession.getLaMoveAvgWindow();

        for (SensorDataModel rawData : mRawDataList) {
            if ((rawData.timestamp > startTime) && (rawData.timestamp < stopTime)) {
                simpleRegression.addData(rawData.timestamp, ((north) ? rawData.velocity : -rawData.velocity));
            }
        }
        slope = (float)simpleRegression.getSlope();
        intercept = (float)simpleRegression.getIntercept();
        Log.i("Nata", "Slope: " + slope);
        Log.i("Nata", "Intercept: " + intercept);

        for (SensorDataModel rawData : mRawDataList) {
            SensorDataModel tempData = new SensorDataModel();

            tempData.timestamp = rawData.timestamp;
            tempData.linAccel = rawData.linAccel;
            tempData.pitch = rawData.pitch;
            tempData.roll = rawData.roll;

            tempData.velocity = ((north)?rawData.velocity:-rawData.velocity) - (rawData.timestamp * slope + intercept) + velAvgPerCycle;

//            dispData.velocity = alpha * (prevFilteredVelocity + rawData.velocity - prevVelocity);
//
//            prevFilteredVelocity = dispData.velocity;
//            prevVelocity = rawData.velocity;

            tempDataList.add(tempData);
        }

        /* now apply the moving average smoothing of the velocity data if there is enough data */
        if (tempDataList.size() > VEL_MA_Window * 2) {
            tempVelDataList = new ArrayList<>();

            /* no filtering until hit the window size */
            for (int i=0; i < VEL_MA_Window; i++) {
                SensorDataModel dispData = tempDataList.get(i);
                tempVelDataList.add(dispData);
            }

            float V_MA = 0.0f;
            for (int i=VEL_MA_Window; i < tempDataList.size()-VEL_MA_Window; i++) {
                /* calculate velocity moving average */
                for (int j=0; j < 2 * VEL_MA_Window; j++) {
                    SensorDataModel sdm = tempDataList.get(i - VEL_MA_Window + j);
                    V_MA = V_MA + sdm.velocity;
                }
                V_MA = V_MA / (2 * VEL_MA_Window + 1);
                SensorDataModel dispData = tempDataList.get(i);
                dispData.velocity = V_MA;
                tempVelDataList.add(dispData);
            }

        } else {
            /* not enough data to do moving average, just pass through */
            tempVelDataList = new ArrayList<>(tempDataList);
        }

        /* now apply the moving average smoothing of the linear accel data if there is enough data */
        if (tempVelDataList.size() > LA_MA_Window * 2) {
            sensorDispList = new ArrayList<>();

            /* no filtering until hit the window size */
            for (int i=0; i < LA_MA_Window; i++) {
                SensorDataModel dispData = tempVelDataList.get(i);
                sensorDispList.add(dispData);
            }

            float LA_MA = 0.0f;
            for (int i=LA_MA_Window; i < tempVelDataList.size()-LA_MA_Window; i++) {
                /* calculate velocity moving average */
                for (int j=0; j < 2 * LA_MA_Window; j++) {
                    SensorDataModel sdm = tempVelDataList.get(i - LA_MA_Window + j);
                    LA_MA = LA_MA + sdm.linAccel;
                }
                LA_MA = LA_MA / (2 * LA_MA_Window + 1);
                SensorDataModel dispData = tempVelDataList.get(i);
                dispData.linAccel = LA_MA;
                sensorDispList.add(dispData);
            }

        } else {
            /* not enough data to do moving average, just pass through */
            sensorDispList = new ArrayList<>(tempVelDataList);
        }

        return sensorDispList;
    }
}