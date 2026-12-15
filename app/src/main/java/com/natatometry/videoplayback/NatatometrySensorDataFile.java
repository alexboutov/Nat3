package com.natatometry.videoplayback;

import android.graphics.Color;
import androidx.appcompat.app.AppCompatActivity;
import android.widget.TextView;
import com.natatometry.Constants;
import com.natatometry.SwimSession;
import com.sporttech.videosensorplayback.SensorDataModel;
import org.apache.commons.math3.stat.regression.SimpleRegression;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.util.ArrayList;


/**
 * Created by Keller on 12/14/2018.
 */
/** NatatometrySensorDataFile, the last of 2 classes, each extending the one before:
 * NatatometrySensorDataFilePart01 > NatatometrySensorDataFile. Split on 2026-12-15 (code moved, not changed).
 * This part: constructor, getSensorDispData, exportData, dispSwimData, normAngle180.
 */
public class NatatometrySensorDataFile extends NatatometrySensorDataFilePart01 {

    public NatatometrySensorDataFile(SwimSession swimSession) {
        super(swimSession.getSensorDataFilePath());

        mSwimSession = swimSession;
        mSensorTimestamp = 0.0f;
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

    float normAngle180(float angle) {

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

