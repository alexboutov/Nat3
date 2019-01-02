package com.natatometry.videoplayback;

import android.support.v7.app.AppCompatActivity;
import android.util.Log;

import com.natatometry.BaseApp;
import com.sporttech.videosensorplayback.SensorDataFile;
import com.sporttech.videosensorplayback.SensorDataModel;

import org.apache.commons.math3.stat.regression.SimpleRegression;

import java.util.ArrayList;

/**
 * Created by Keller on 12/14/2018.
 */

public class NatatometrySensorDataFile extends SensorDataFile {

    private float alpha = 0.01f;

    public NatatometrySensorDataFile(String filePath) {
        super(filePath);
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
    protected ArrayList<SensorDataModel> getSensorDispData(AppCompatActivity activity, ArrayList<SensorDataModel> rawDataList) {
        ArrayList<SensorDataModel> sensorDispList = new ArrayList<>();
        float prevVelocity = 0;
        float prevFilteredVelocity = 0;
        SimpleRegression sr = new SimpleRegression();
        float intercept;
        float slope;
        float velAvgPerCycle;
        boolean north;

        north = ((BaseApp)activity.getApplicationContext()).isNorth();
        velAvgPerCycle = ((BaseApp)activity.getApplicationContext()).getVelAvgPerCycle();

        for (SensorDataModel rawData : rawDataList) {
            if (!north)
                rawData.velocity = -rawData.velocity;

            sr.addData(rawData.timestamp, rawData.velocity);
        }
        slope = (float)sr.getSlope();
        intercept = (float)sr.getIntercept();
        Log.i("Nata", "Slope: " + slope);
        Log.i("Nata", "Intercept: " + intercept);

        for (SensorDataModel rawData : rawDataList) {
            SensorDataModel dispData = new SensorDataModel();

            dispData.timestamp = rawData.timestamp;
            dispData.linAccel = rawData.linAccel;
            dispData.pitch = rawData.pitch;
            dispData.roll = rawData.roll;

            dispData.velocity = rawData.velocity - (rawData.timestamp * slope + intercept) + velAvgPerCycle;

//            dispData.velocity = alpha * (prevFilteredVelocity + rawData.velocity - prevVelocity);
//
//            prevFilteredVelocity = dispData.velocity;
//            prevVelocity = rawData.velocity;

            sensorDispList.add(dispData);
        }

        return sensorDispList;
    }
}