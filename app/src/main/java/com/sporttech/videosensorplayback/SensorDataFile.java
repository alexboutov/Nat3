package com.sporttech.videosensorplayback;

import android.support.v7.app.AppCompatActivity;
import android.widget.TextView;

import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;

/**
 * Created by Keller on 12/14/2018.
 */

public abstract class SensorDataFile {

    protected String mSensorDataPath;
    protected ArrayList<SensorDataModel> mRawDataList;
    protected boolean mValidData;

    public SensorDataFile(String filePath) {
        mSensorDataPath = filePath;
    }

    public boolean processDataFile() {
        mRawDataList = new ArrayList<>();

        try {
            // Open the file
            FileInputStream fstream = new FileInputStream(mSensorDataPath);

            if (fstream.getChannel().size() > 0) {
                BufferedReader br = new BufferedReader(new InputStreamReader(fstream));
                String strLine;

                while ((strLine = br.readLine()) != null) {
                    try {
                        SensorDataModel linAccelData = parseSensorDataLine(strLine);
                        if (linAccelData != null)
                            mRawDataList.add(linAccelData);
                    } catch (Exception ex) {
                        //ignore likely incorrectly formatted line
                        ex.printStackTrace();
                    }
                }
                br.close();
                mValidData = true;
            } else {
                mValidData = false;
            }
        } catch (Exception ex) {
            ex.printStackTrace();
            mValidData = false;
        }

        return mValidData;
    }

    public boolean isValidData() {
        return mValidData;
    }

    protected float getStartDataNormTime() {
        if (mValidData)
            return mRawDataList.get(0).timestamp;
        else
            return 0.0f;
    }

    protected float getStopDataNormTime() {
        if (mValidData)
            return mRawDataList.get(mRawDataList.size()-1).timestamp;
        else
            return 0.0f;
    }

    protected void setVelMoveAvgWindow(int moveAvgWindow) { }
    protected void setLaMoveAvgWindow(int moveAvgWindow) { }
    protected void exportData(ArrayList<SensorDataModel> sensorDispList) { }
    protected void setIsForward(boolean isForward) {}
    protected boolean getIsForward() { return true; }
    protected void dispSwimData(TextView textView) { }

    abstract protected SensorDataModel parseSensorDataLine(String line);
    abstract protected ArrayList<SensorDataModel> getSensorDispData(AppCompatActivity activity);
}


//class ButterworthFilter {
//    public double cutoffFreq;
//    public double sampleFreq;
//    public double w;
//    public double a0;
//    public double a1;
//    public double a2;
//    public double b1;
//    public double b2;
//    public double k1;
//    public double k2;
//    public double k3;
//
//    public void init(double cutoffFreq, double sampleFreq)
//    {
//        cutoffFreq = cutoffFreq;
//        sampleFreq = sampleFreq;
//        w = Math.tan(3.1412*(cutoffFreq)/(sampleFreq))/0.802;
//        k1 = Math.sqrt(2)*w;
//        k2 = w*w;
//        a0 = k2/ (1 + k1 + k2);
//        a1 = 2*a0;
//        a2 = a0;
//        k3 = a1/k2;
//        b1 = -2*a0 + k3;
//        b2 = 1 - 2*a0 - k3;
//    }
//}
