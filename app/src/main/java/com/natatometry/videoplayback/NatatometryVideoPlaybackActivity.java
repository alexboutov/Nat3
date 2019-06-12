package com.natatometry.videoplayback;

import android.util.Log;
import android.view.View;

import com.natatometry.SwimSession;
import com.sporttech.videosensorplayback.SensorDataFile;
import com.sporttech.videosensorplayback.VideoPlaybackActivity;

/**
 * Created by Keller on 11/23/2018.
 */


public class NatatometryVideoPlaybackActivity extends VideoPlaybackActivity {
    private SwimSession mSwimSession;

    @Override
    protected SensorDataFile getSensorDataFile(String filePath) {
        mSwimSession = new SwimSession(filePath);
        dispStartStopTimesOnTimebar();

        return new NatatometrySensorDataFile(mSwimSession);
    }

    @Override
    protected boolean isVelScaleEnabled() {
        return false;
    }

    @Override
    protected boolean isNatSwimEnabled() {
        return true;
    }

    @Override
    protected boolean isVelMovAvgEnabled() { return true; }

    @Override
    protected boolean isLaMovAvgEnabled() { return true; }

    @Override
    protected boolean isForwardBackEnabled() { return true; }

    @Override
    protected boolean isExportDataEnabled() { return true; }

    @Override
    protected boolean isSwimDataDispEnabled() { return true; }

    @Override
    protected void handleSwimStartStopEvent(float timestamp, boolean swimming) {
        Log.i("SPD", "Start/stop: " + timestamp);
        if (swimming)
            mSwimSession.setStartDataNormTime(timestamp);
        else
            mSwimSession.setStopDataNormTime(timestamp);

        dispStartStopTimesOnTimebar();
    }

    @Override
    protected void setSyncOffset(float syncOffset) {
        mSwimSession.setSyncOffset(syncOffset);
    }

    @Override
    protected float getSyncOffset() {
        return mSwimSession.getSyncOffset();
    }

    private void dispStartStopTimesOnTimebar() {
        long[] times = new long[2];
        boolean[] played = new boolean[]{false, false};

        times[0] = (long)(mSwimSession.getStartDataNormTime() * 1000);
        times[1] = (long)(mSwimSession.getStopDataNormTime() * 1000);

        setExtraAdGroupMarkers(times, played);
    }
}
