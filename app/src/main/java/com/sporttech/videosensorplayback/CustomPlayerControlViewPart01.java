package com.sporttech.videosensorplayback;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.drawable.Drawable;
import androidx.annotation.Nullable;
import android.util.AttributeSet;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import com.google.android.exoplayer2.ExoPlayerLibraryInfo;
import com.google.android.exoplayer2.Player;
import com.google.android.exoplayer2.Timeline;
import com.google.android.exoplayer2.ui.TimeBar;
import com.google.android.exoplayer2.util.Assertions;
import com.google.android.exoplayer2.util.RepeatModeUtil;
import java.util.Formatter;
import com.natatometry.R;

/** CustomPlayerControlView, part 1 of 8 (code moved from CustomPlayerControlView.java on 2026-12-15, not
 * changed): the fields, VisibilityListener, getRepeatToggleModes, getPlayer, setShowMultiWindowTimeBar,
 * setExtraAdGroupMarkers.
 */
public abstract class CustomPlayerControlViewPart01 extends FrameLayout {
    abstract void updateTimeBarMode();  // implemented in a later part
    abstract void updateProgress();  // implemented in a later part
    /** Passes the arguments on to the class above (split on 2026-12-15). */
    CustomPlayerControlViewPart01(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }


    static {
        ExoPlayerLibraryInfo.registerModule("goog.exo.ui");
    }

    /** Listener to be notified about changes of the visibility of the UI control. */
    public interface VisibilityListener {

        /**
         * Called when the visibility changes.
         *
         * @param visibility The new visibility. Either {@link View#VISIBLE} or {@link View#GONE}.
         */
        void onVisibilityChange(int visibility);
    }

    /** The default fast forward increment, in milliseconds. */
    public static final int DEFAULT_FAST_FORWARD_MS = 15000;
    /** The default rewind increment, in milliseconds. */
    public static final int DEFAULT_REWIND_MS = 5000;
    /** The default show timeout, in milliseconds. */
    public static final int DEFAULT_SHOW_TIMEOUT_MS = 5000;
    /** The default repeat toggle modes. */
    public static final @RepeatModeUtil.RepeatToggleModes int DEFAULT_REPEAT_TOGGLE_MODES =
            RepeatModeUtil.REPEAT_TOGGLE_MODE_NONE;

    /** The maximum number of windows that can be shown in a multi-window time bar. */
    public static final int MAX_WINDOWS_FOR_MULTI_WINDOW_TIME_BAR = 100;

    static final long MAX_POSITION_FOR_SEEK_TO_PREVIOUS = 3000;
    View previousButton;
    View nextButton;
    View playButton;
    View pauseButton;
    View fastForwardButton;
    View rewindButton;
    ImageView repeatToggleButton;
    View shuffleButton;
    TextView durationView;
    TextView positionView;
    TimeBar timeBar;
    StringBuilder formatBuilder;
    Formatter formatter;
    Timeline.Period period;
    Timeline.Window window;
    Runnable updateProgressAction;
    Runnable hideAction;

    Drawable repeatOffButtonDrawable;
    Drawable repeatOneButtonDrawable;
    Drawable repeatAllButtonDrawable;
    String repeatOffButtonContentDescription;
    String repeatOneButtonContentDescription;
    String repeatAllButtonContentDescription;

    Player player;

    com.google.android.exoplayer2.ui.PlayerControlView.VisibilityListener visibilityListener;

    CustomPlayerEventListener mPlayerEventListener;

    boolean isAttachedToWindow;
    boolean showMultiWindowTimeBar;
    boolean multiWindowTimeBar;
    boolean scrubbing;
    int rewindMs;
    int fastForwardMs;
    int showTimeoutMs;
    @RepeatModeUtil.RepeatToggleModes int repeatToggleModes;
    boolean showShuffleButton;
    long hideAtMs;
    long[] adGroupTimesMs;
    boolean[] playedAdGroups;
    long[] extraAdGroupTimesMs;
    boolean[] extraPlayedAdGroups;

    @SuppressWarnings("ResourceType")
    static @RepeatModeUtil.RepeatToggleModes int getRepeatToggleModes(
            TypedArray a, @RepeatModeUtil.RepeatToggleModes int repeatToggleModes) {
        return a.getInt(R.styleable.PlayerControlView_repeat_toggle_modes, repeatToggleModes);
    }

    /**
     * Returns the {@link Player} currently being controlled by this view, or null if no player is
     * set.
     */
    public Player getPlayer() {
        return player;
    }

    /**
     * Sets whether the time bar should show all windows, as opposed to just the current one. If the
     * timeline has a period with unknown duration or more than {@link
     * #MAX_WINDOWS_FOR_MULTI_WINDOW_TIME_BAR} windows the time bar will fall back to showing a single
     * window.
     *
     * @param showMultiWindowTimeBar Whether the time bar should show all windows.
     */
    public void setShowMultiWindowTimeBar(boolean showMultiWindowTimeBar) {
        this.showMultiWindowTimeBar = showMultiWindowTimeBar;
        updateTimeBarMode();
    }

    /**
     * Sets the millisecond positions of extra ad markers relative to the start of the window (or
     * timeline, if in multi-window mode) and whether each extra ad has been played or not. The
     * markers are shown in addition to any ad markers for ads in the player's timeline.
     *
     * @param extraAdGroupTimesMs The millisecond timestamps of the extra ad markers to show, or
     *     {@code null} to show no extra ad markers.
     * @param extraPlayedAdGroups Whether each ad has been played, or {@code null} to show no extra ad
     *     markers.
     */
    public void setExtraAdGroupMarkers(
            @Nullable long[] extraAdGroupTimesMs, @Nullable boolean[] extraPlayedAdGroups) {
        if (extraAdGroupTimesMs == null) {
            this.extraAdGroupTimesMs = new long[0];
            this.extraPlayedAdGroups = new boolean[0];
        } else {
            Assertions.checkArgument(extraAdGroupTimesMs.length == extraPlayedAdGroups.length);
            this.extraAdGroupTimesMs = extraAdGroupTimesMs;
            this.extraPlayedAdGroups = extraPlayedAdGroups;
        }
        updateProgress();
    }

    /**
     * Returns which repeat toggle modes are enabled.
     *
     * @return The currently enabled {@link RepeatModeUtil.RepeatToggleModes}.
     */
    public @RepeatModeUtil.RepeatToggleModes int getRepeatToggleModes() {
        return repeatToggleModes;
    }
}
