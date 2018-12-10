package com.natatometry.videoplayback;

import com.sporttech.videosensorplayback.SensorDataPlayer;
import com.sporttech.videosensorplayback.SensorDispDataModel;
import com.sporttech.videosensorplayback.SensorRawDataModel;
import com.sporttech.videosensorplayback.VideoPlaybackActivity;

import java.util.ArrayList;

/**
 * Created by Keller Office on 11/23/2018.
 */

public class NatatometrySensorDataPlayer extends SensorDataPlayer {

    public NatatometrySensorDataPlayer(VideoPlaybackActivity parentActivity, String sensorDataPath) {
        super(parentActivity, sensorDataPath);
    }

    @Override
    protected SensorRawDataModel parseSensorDataLine(String line) {
        String[] sensorData = line.split(",");
        SensorRawDataModel rawData = new SensorRawDataModel();

        rawData.timestamp = Float.parseFloat(sensorData[0]);
        rawData.linAccel = Float.parseFloat(sensorData[7]);
        rawData.pitch = Float.parseFloat(sensorData[5]);
        rawData.roll = Float.parseFloat(sensorData[6]);
        rawData.velocity = Float.parseFloat(sensorData[8]);

        return rawData;
    }

    @Override
    protected ArrayList<SensorDispDataModel> getSensorDispData(ArrayList<SensorRawDataModel> rawDataList) {
        ArrayList<SensorDispDataModel> sensorDispList = new ArrayList<>();

        for (SensorRawDataModel data : rawDataList) {
            SensorDispDataModel dispData = new SensorDispDataModel();

            dispData.timestamp = data.timestamp;
            dispData.linAccel = data.linAccel;
            dispData.pitch = data.pitch;
            dispData.roll = data.roll;
            dispData.velocity = data.velocity;

            sensorDispList.add(dispData);
        }

        return sensorDispList;
    }
}
