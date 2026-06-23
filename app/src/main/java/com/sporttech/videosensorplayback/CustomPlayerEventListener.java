package com.sporttech.videosensorplayback;

import com.google.android.exoplayer2.Player;
import com.google.android.exoplayer2.ui.TimeBar;

/**
 * Created by Keller on 11/17/2018.
 */

public interface CustomPlayerEventListener extends Player.Listener, TimeBar.OnScrubListener {
    void onFastForward();

    void onRewind();

    void onPlaybackRateChanged(float playbackRate);
}
