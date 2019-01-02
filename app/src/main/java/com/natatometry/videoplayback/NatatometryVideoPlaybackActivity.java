package com.natatometry.videoplayback;

import com.sporttech.videosensorplayback.SensorDataFile;
import com.sporttech.videosensorplayback.VideoPlaybackActivity;

/**
 * Created by Keller on 11/23/2018.
 */


public class NatatometryVideoPlaybackActivity extends VideoPlaybackActivity {

    @Override
    protected SensorDataFile getSensorDataFile(String filePath) {
        return new NatatometrySensorDataFile(filePath);
    }
}
