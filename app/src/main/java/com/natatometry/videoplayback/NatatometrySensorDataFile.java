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
    protected ArrayList<SensorDataModel> getSensorDispData(AppCompatActivity activity) {
        ArrayList<SensorDataModel> sensorDispList = new ArrayList<>();
        float prevVelocity = 0;
        float prevFilteredVelocity = 0;
        SimpleRegression simpleRegression = new SimpleRegression();
        float intercept;
        float slope;

        float startTime = mSwimSession.getStartDataNormTime();
        float stopTime = mSwimSession.getStopDataNormTime();
        float velAvgPerCycle = mSwimSession.getVelAvgPerCycle();
        boolean north = mSwimSession.isNorth();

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
            SensorDataModel dispData = new SensorDataModel();

            dispData.timestamp = rawData.timestamp;
            dispData.linAccel = rawData.linAccel;
            dispData.pitch = rawData.pitch;
            dispData.roll = rawData.roll;

            dispData.velocity = ((north)?rawData.velocity:-rawData.velocity) - (rawData.timestamp * slope + intercept) + velAvgPerCycle;

//            dispData.velocity = alpha * (prevFilteredVelocity + rawData.velocity - prevVelocity);
//
//            prevFilteredVelocity = dispData.velocity;
//            prevVelocity = rawData.velocity;

            sensorDispList.add(dispData);
        }

        return sensorDispList;
    }
}