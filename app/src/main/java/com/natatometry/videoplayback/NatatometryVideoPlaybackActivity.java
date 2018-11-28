package com.natatometry.videoplayback;

/**
 * Created by Keller on 11/23/2018.
 */

public class NatatometryVideoPlaybackActivity extends VideoPlaybackActivity {

    protected void createSensorDataPlayer() {
        mSensorDataPlayer = new NatatometrySensorDataPlayer(NatatometryVideoPlaybackActivity.this, mDataPlaybackPath);
    }
}
