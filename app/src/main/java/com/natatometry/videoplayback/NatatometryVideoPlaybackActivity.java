package com.natatometry.videoplayback;

import com.sporttech.videosensorplayback.VideoPlaybackActivity;

/**
 * Created by Keller on 11/23/2018.
 */

public class NatatometryVideoPlaybackActivity extends VideoPlaybackActivity {

    protected void createSensorDataPlayer() {
        mSensorDataPlayer = new NatatometrySensorDataPlayer(NatatometryVideoPlaybackActivity.this, mDataPlaybackPath);
    }
}
