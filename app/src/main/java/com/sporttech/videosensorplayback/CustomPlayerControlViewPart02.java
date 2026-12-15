package com.sporttech.videosensorplayback;

import android.content.Context;
import android.os.Looper;
import androidx.annotation.Nullable;
import android.util.AttributeSet;
import android.view.View;
import com.google.android.exoplayer2.C;
import com.google.android.exoplayer2.Player;
import com.google.android.exoplayer2.Timeline;
import com.google.android.exoplayer2.ui.TimeBar;
import com.google.android.exoplayer2.util.Assertions;
import com.google.android.exoplayer2.util.RepeatModeUtil;
import com.google.android.exoplayer2.util.Util;

/** CustomPlayerControlView, part 2 of 8 (code moved from CustomPlayerControlView.java on 2026-12-15, not
 * changed): the fields, setPlayer, canShowMultiWindowTimeBar, ComponentListener.
 */
public abstract class CustomPlayerControlViewPart02 extends CustomPlayerControlViewPart01 {
    abstract void updateAll();  // implemented in a later part
    abstract void seekToTimeBarPosition(long positionMs);  // implemented in a later part
    abstract void updatePlayPauseButton();  // implemented in a later part
    abstract void updateProgress();  // implemented in a later part
    abstract void updateRepeatModeButton();  // implemented in a later part
    abstract void updateNavigation();  // implemented in a later part
    abstract void updateShuffleButton();  // implemented in a later part
    abstract void updateTimeBarMode();  // implemented in a later part
    abstract void next();  // implemented in a later part
    abstract void previous();  // implemented in a later part
    abstract void fastForward();  // implemented in a later part
    abstract void rewind();  // implemented in a later part
    /** Passes the arguments on to the class above (split on 2026-12-15). */
    CustomPlayerControlViewPart02(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }


    ComponentListener componentListener;

    /**
     * Sets the {@link Player} to control.
     *
     * @param player The {@link Player} to control, or {@code null} to detach the current player. Only
     *     players which are accessed on the main thread are supported ({@code
     *     player.getApplicationLooper() == Looper.getMainLooper()}).
     */
    public void setPlayer(@Nullable Player player) {
        Assertions.checkState(Looper.myLooper() == Looper.getMainLooper());
        Assertions.checkArgument(
                player == null || player.getApplicationLooper() == Looper.getMainLooper());
        if (this.player == player) {
            return;
        }
        if (this.player != null) {
            this.player.removeListener(componentListener);
        }
        this.player = player;
        if (player != null) {
            player.addListener(componentListener);
        }
        updateAll();
    }

    /**
     * Returns whether the specified {@code timeline} can be shown on a multi-window time bar.
     *
     * @param timeline The {@link Timeline} to check.
     * @param window A scratch {@link Timeline.Window} instance.
     * @return Whether the specified timeline can be shown on a multi-window time bar.
     */
    static boolean canShowMultiWindowTimeBar(Timeline timeline, Timeline.Window window) {
        if (timeline.getWindowCount() > MAX_WINDOWS_FOR_MULTI_WINDOW_TIME_BAR) {
            return false;
        }
        int windowCount = timeline.getWindowCount();
        for (int i = 0; i < windowCount; i++) {
            if (timeline.getWindow(i, window).durationUs == C.TIME_UNSET) {
                return false;
            }
        }
        return true;
    }

    final class ComponentListener
            implements Player.Listener, TimeBar.OnScrubListener, OnClickListener {

        @Override
        public void onScrubStart(TimeBar timeBar, long position) {
            scrubbing = true;
            if (mPlayerEventListener != null)
                mPlayerEventListener.onScrubStart(timeBar, position);
        }

        @Override
        public void onScrubMove(TimeBar timeBar, long position) {
            if (positionView != null) {
                positionView.setText(Util.getStringForTime(formatBuilder, formatter, position));
            }
            if (mPlayerEventListener != null)
                mPlayerEventListener.onScrubMove(timeBar, position);
        }

        @Override
        public void onScrubStop(TimeBar timeBar, long position, boolean canceled) {
            scrubbing = false;
            if (!canceled && player != null) {
                seekToTimeBarPosition(position);
            }
            if (mPlayerEventListener != null)
                mPlayerEventListener.onScrubStop(timeBar, position, canceled);
        }

        @Override
        public void onPlayerStateChanged(boolean playWhenReady, int playbackState) {
            updatePlayPauseButton();
            updateProgress();
            if (mPlayerEventListener != null)
                mPlayerEventListener.onPlayerStateChanged(playWhenReady, playbackState);
        }

        @Override
        public void onRepeatModeChanged(int repeatMode) {
            updateRepeatModeButton();
            updateNavigation();
        }

        @Override
        public void onShuffleModeEnabledChanged(boolean shuffleModeEnabled) {
            updateShuffleButton();
            updateNavigation();
        }

        @Override
        public void onPositionDiscontinuity(@Player.DiscontinuityReason int reason) {
            updateNavigation();
            updateProgress();
            if (mPlayerEventListener != null)
                mPlayerEventListener.onPositionDiscontinuity(reason);
        }

        @Override
        public void onTimelineChanged(
                Timeline timeline, @Player.TimelineChangeReason int reason) {
            updateNavigation();
            updateTimeBarMode();
            updateProgress();
        }

        @Override
        public void onClick(View view) {
            if (player != null) {
                if (nextButton == view) {
                    next();
                } else if (previousButton == view) {
                    previous();
                } else if (fastForwardButton == view) {
                    fastForward();
                    if (mPlayerEventListener != null)
                        mPlayerEventListener.onFastForward();
                } else if (rewindButton == view) {
                    rewind();
                    if (mPlayerEventListener != null)
                        mPlayerEventListener.onRewind();
                } else if (playButton == view) {
                    if (player.getPlaybackState() == Player.STATE_IDLE) {
                        player.prepare();
                    } else if (player.getPlaybackState() == Player.STATE_ENDED) {
                        player.seekTo(player.getCurrentWindowIndex(), C.TIME_UNSET);
                    }
                    player.setPlayWhenReady(true);
                } else if (pauseButton == view) {
                    player.setPlayWhenReady(false);
                } else if (repeatToggleButton == view) {
                    player.setRepeatMode(
                            RepeatModeUtil.getNextRepeatMode(player.getRepeatMode(), repeatToggleModes));
                } else if (shuffleButton == view) {
                    player.setShuffleModeEnabled(!player.getShuffleModeEnabled());
                }
            }
        }
    }
}
