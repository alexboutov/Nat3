package com.sporttech.videosensorplayback;

import android.os.AsyncTask;
import android.util.Log;
import android.widget.ImageView;
import java.util.ArrayList;
import com.natatometry.R;

/** SensorDataPlayer, part 4 of 6 (code moved from SensorDataPlayer.java on 2026-12-15, not changed):
 * parseDataFile, InitTask.
 * Changed after the split, on 2026-12-15: in parseDataFile, P (Acceler, Deceler) is scaled by its own largest value
 * when Plpf and the thresholds give no scale.
 */
public abstract class SensorDataPlayerPart04 extends SensorDataPlayerPart03 {

    ArrayList<SensorDataModel> parseDataFile() {
        if (!mSensorDataFile.isValidData()) {
            return null;
        }

        ArrayList<SensorDataModel> dispDataList = mSensorDataFile.getSensorDispData(mParentActivity);
        ArrayList<SensorDataModel> filteredDispDataList = new ArrayList<>();
        float startTime = mSensorDataFile.getStartDataNormTime();
        float stopTime = mSensorDataFile.getStopDataNormTime();

        /* prepare data for display */
        float maxLinAccel = -Float.MAX_VALUE;
        float minLinAccel = Float.MAX_VALUE;
        float maxVel = -Float.MAX_VALUE;
        float minVel = Float.MAX_VALUE;
        float maxPitch = -Float.MAX_VALUE;
        float minPitch = Float.MAX_VALUE;
        float maxRoll = -Float.MAX_VALUE;
        float minRoll = Float.MAX_VALUE;
        float maxPlpf = -Float.MAX_VALUE;
        float minPlpf = Float.MAX_VALUE;

        float maxThreshUpper = -Float.MAX_VALUE;
        float minThreshUpper = Float.MAX_VALUE;
        float maxThreshLower = -Float.MAX_VALUE;
        float minThreshLower = Float.MAX_VALUE;

        /* find the min and max in the time window we are interested in so we can use it to normalize the data */
        for (SensorDataModel sensorDispData : dispDataList) {
            if ((sensorDispData.timestamp > startTime) && (sensorDispData.timestamp < stopTime)) {
                if (sensorDispData.linAccel < minLinAccel)
                    minLinAccel = sensorDispData.linAccel;
                if (sensorDispData.linAccel > maxLinAccel)
                    maxLinAccel = sensorDispData.linAccel;

                if (sensorDispData.velocity < minVel)
                    minVel = sensorDispData.velocity;
                if (sensorDispData.velocity > maxVel)
                    maxVel = sensorDispData.velocity;

                if (sensorDispData.pitch < minPitch)
                    minPitch = sensorDispData.pitch;
                if (sensorDispData.pitch > maxPitch)
                    maxPitch = sensorDispData.pitch;

                if (sensorDispData.roll < minRoll)
                    minRoll = sensorDispData.roll;
                if (sensorDispData.roll > maxRoll)
                    maxRoll = sensorDispData.roll;

                Log.d("Orange", " sensorDispData.roll:  " + sensorDispData.roll + " sensorDispData.Plpf:  " + sensorDispData.Plpf );

                if (sensorDispData.Plpf < minPlpf)    //???????
                    minPlpf = sensorDispData.Plpf;
                if (sensorDispData.Plpf > maxPlpf)
                    maxPlpf = sensorDispData.Plpf;
                //  TODO:  determine here maxThresholdPlus, minThresholdMinus.
                //   later in this file use for normalization of all three display values
                //   Plpf, thresholdPlus, and thresholdMin
                //   the larger of the two ranges:
                //   a) (maxPlpf - minPlpf),
                //   b) (maxThresholdPlus - minThresholdMinus)

                if (sensorDispData.threshPlus < minThreshUpper)
                    minThreshUpper = sensorDispData.threshPlus;
                if (sensorDispData.threshPlus > maxThreshUpper)
                    maxThreshUpper = sensorDispData.threshPlus;


                if (sensorDispData.threshMinus < minThreshLower)
                    minThreshLower = sensorDispData.threshMinus;
                if (sensorDispData.threshMinus > maxThreshLower)
                    maxThreshLower = sensorDispData.threshMinus;
            }
        }

        Log.i("SDP", "Max vel:  " + maxVel);
        Log.i("SDP", "Min vel:  " + minVel);

        /* scale each of the values to the max range */
        float x = (dispDataList.size()/(dispDataList.get(dispDataList.size()-1).timestamp - dispDataList.get(0).timestamp))/TARGET_DATA_POINTS_PER_SEC;
        int dataPtsFilter = (int) Math.ceil(x);
        int dataCount = 0;
        float linAccelNorm = ((maxLinAccel > Math.abs(minLinAccel)) ? maxLinAccel : Math.abs(minLinAccel));
        float velNorm = (((maxVel > Math.abs(minVel)) ? maxVel : Math.abs(minVel)) / mVelScale);
        float pitchNorm = ((maxPitch > Math.abs(minPitch)) ? maxPitch : Math.abs(minPitch)) * 1.1f;
        float rollNorm = ((maxRoll > Math.abs(minRoll)) ? maxRoll : Math.abs(minRoll)) * 1.1f;


        float PlpfNorm = ((maxPlpf > Math.abs(minPlpf)) ? maxPlpf : Math.abs(minPlpf)) * 1.1f;
        float ThreshUpperNorm = ((maxThreshUpper > Math.abs(minThreshUpper)) ? maxThreshUpper : Math.abs(minThreshUpper)) * 1.1f;
        float ThreshLowerNorm = ((maxThreshLower > Math.abs(minThreshLower)) ? maxThreshLower : Math.abs(minThreshLower)) * 1.1f;
        float PlpfTminTmaxNorm = (PlpfNorm > (maxThreshUpper - minThreshLower) ? PlpfNorm : (maxThreshUpper - minThreshLower)); // PlpfNorm or (maxThreshUpper - minThreshLower) ...  whichever is greater.

        //TODO: determine the norm as range between two thresholds range here
        // then find out which of the two is greater and use the greater one for all three
        // variables
        // a) thresholdMin,
        // b) thresholdMax
        // c) Plpf (or whatever filtered value we are to display).
        //
        // Log.d("Banana", " PlpfNorm:  " + PlpfNorm + " minPlpf:  " + minPlpf + " maxPlpf:  " + maxPlpf + " minRoll:  " + minRoll + " maxRoll:  " + maxRoll );
        //float thresholdNorm = ((maxThreshPlus > Math.abs(minRoll)) ? maxRoll : Math.abs(minThreshMinus)) * 1.1f;

        Log.i("SDP", "Vel norm:  " + velNorm);

        for (SensorDataModel data : dispDataList) {
            // data.linAccel *= (MAX_RANGE /linAccelNorm);
            data.velocity *= (MAX_RANGE / velNorm);
            data.pitch *= (MAX_RANGE / pitchNorm);
            data.roll *= (MAX_RANGE / rollNorm);
            ///TODO: calculate range for displaying all three - threshPlus, threshMinus, and Plpf
            Log.d("BANANA",
                    "data.threshPlus: " + data.threshPlus +
                    "maxThreshUpper: " + maxThreshUpper +
                    "minThreshLower: " + maxThreshUpper +
                    "PlpfTminTmaxNorm: " + minThreshLower +
                    "PlpfNorm: " + PlpfNorm
            );
            data.Plpf *= (MAX_RANGE / PlpfTminTmaxNorm);
            data.threshPlus *= (MAX_RANGE / PlpfTminTmaxNorm);
            data.threshMinus *= (MAX_RANGE / PlpfTminTmaxNorm);
            // Plpf and the thresholds are computed nowhere yet, so their norm is 0 and P would become +-infinity:
            // then P is scaled by its own largest value, as the line commented out above did (2026-12-15)
            if (PlpfTminTmaxNorm > 0)
                data.linAccel *= (MAX_RANGE /PlpfTminTmaxNorm);
            else if (linAccelNorm > 0)
                data.linAccel *= (MAX_RANGE / linAccelNorm);

            dataCount++;
            if ((dataCount % dataPtsFilter) == 0)
                filteredDispDataList.add(data);
        }
        return filteredDispDataList;
    }

    class InitTask extends AsyncTask {
        @Override
        protected Object doInBackground(Object... params) {

            // parse the sensor data file to get display data
            mSensorDataFile.processDataFile();
            mSensorDispData = parseDataFile();

            /* check if sensor data file parsed correctly */
            if (mSensorDispData != null) {
                mCurDataPoint = 0;
                mPlayerInitialized = true;
            }

            if (mHud != null)
                mHud.dismiss();

            if (mSensorDispData == null) {
                mParentActivity.runOnUiThread(new Runnable() {
                    public void run() {
                        ImageView imageView = new ImageView(mParentActivity);
                        imageView.setBackgroundResource(R.drawable.ic_error_icon);
                        mHud = com.kaopiz.kprogresshud.KProgressHUD.create(mParentActivity)
                                .setCustomView(imageView)
                                .setLabel("Invalid sensor data file")
                                .setCancellable(true)
                                .show();
                    }
                });

            }

            mParentActivity.runOnUiThread(new Runnable() {
                public void run() {
                    mParentActivity.notifySensorDataPlayerReady();
                }
            });

            return null;
        }
    }
}
