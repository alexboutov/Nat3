package com.natatometry.videoplayback;

import com.sporttech.videosensorplayback.LinAccelDataModel;
import com.sporttech.videosensorplayback.SensorDataPlayer;
import com.sporttech.videosensorplayback.VideoPlaybackActivity;

/**
 * Created by Keller Office on 11/23/2018.
 */

public class NatatometrySensorDataPlayer extends SensorDataPlayer {

    public NatatometrySensorDataPlayer(VideoPlaybackActivity parentActivity, String sensorDataPath) {
        super(parentActivity, sensorDataPath);
    }

    protected float getLaScale() {
        return 0.9f;
    }

    protected LinAccelDataModel parseSensorDataLine(String line) {
        String[] sensorData = line.split(",");
        LinAccelDataModel linAccelData = new LinAccelDataModel();

        linAccelData.timestamp = Float.parseFloat(sensorData[0]);

        float linAccelVals[] = new float[3];
        linAccelVals[0] = Float.parseFloat(sensorData[2]);
        linAccelVals[1] = Float.parseFloat(sensorData[3]);
        linAccelVals[2] = Float.parseFloat(sensorData[4]);

//        linAccelData.linAccelDisp = (float) Math.sqrt(linAccelVals[0] * linAccelVals[0] +
//                linAccelVals[1] * linAccelVals[1] + linAccelVals[2] * linAccelVals[2]) * 100.0f;
//
//        linAccelData.linAccel = (float) Math.sqrt(linAccelVals[0] * linAccelVals[0] +
//                linAccelVals[1] * linAccelVals[1] + linAccelVals[2] * linAccelVals[2]);

        linAccelData.linAccelDisp = Float.parseFloat(sensorData[7]);

        linAccelData.pitch = Float.parseFloat(sensorData[5]);
        linAccelData.roll = Float.parseFloat(sensorData[6]);

        linAccelData.velocityDisp = Float.parseFloat(sensorData[8]) * 100.0f;
        linAccelData.velocity = Float.parseFloat(sensorData[8]);
        return linAccelData;
    }
}
