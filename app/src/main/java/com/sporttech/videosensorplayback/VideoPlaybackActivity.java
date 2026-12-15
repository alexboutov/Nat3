package com.sporttech.videosensorplayback;

import android.os.Bundle;
import com.google.android.material.navigation.NavigationView;
import android.view.Menu;
import android.widget.LinearLayout;
import com.google.android.exoplayer2.PlaybackParameters;
import com.google.android.exoplayer2.Player;
import com.google.android.exoplayer2.ui.TimeBar;
import com.natatometry.R;

/**
 * Created by Keller on 7/18/2017.
 */
/** VideoPlaybackActivity, the last of 6 classes, each extending the one before: VideoPlaybackActivityPart01 >
 * VideoPlaybackActivityPart02 > VideoPlaybackActivityPart03 > VideoPlaybackActivityPart04 >
 * VideoPlaybackActivityPart05 > VideoPlaybackActivity. Split on 2026-12-15 (code moved, not changed). This part:
 * onCreate, isVelMovAvgEnabled, isLaMovAvgEnabled, isForwardBackEnabled, isExportDataEnabled,
 * isSwimDataDispEnabled, handleSrEvent, handleSwimStartStopEvent, handleSrBeginEnd, releasePlayer,
 * onFastForward, onRewind, onPlaybackRateChanged, onScrubStart, onScrubMove, onScrubStop, onPlayerStateChanged,
 * onPlayerError, onPositionDiscontinuity, updateSyncOffsetDisp.
 */
public abstract class VideoPlaybackActivity extends VideoPlaybackActivityPart05 {

    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.video_playback_activity);

        mPlaybackState = PlaybackState.PB_INIT;
        mVideoPlaybackPath = getIntent().getStringExtra(VIDEO_PLAYBACK_PATH_EXTRA);
        mDataPlaybackPath = getIntent().getStringExtra(DATA_PLAYBACK_PATH_EXTRA);
        mSrCapturePath = getIntent().getStringExtra(SR_CAPTURE_PATH_EXTRA);

        mPlayerControls = findViewById(R.id.player_controls);  //must have controls before create the sensor data file
        mSensorDataPlayer = new SensorDataPlayer(VideoPlaybackActivity.this, getSensorDataFile(mDataPlaybackPath));

        mDataSyncButtonView = (LinearLayout) findViewById(R.id.video_sync_control_buttons);
        mSrButtonsView = (LinearLayout) findViewById(R.id.sr_buttons);
        mSwimStartStopButton = findViewById(R.id.swim_start_stop_button);
        mSwimData = findViewById(R.id.swim_data);

        /* add listeners for drawer menu items */
        NavigationView nav = (NavigationView) findViewById(R.id.nav_view);
        Menu navMenu = nav.getMenu();
        onCreateMenuDisplay(navMenu);
        onCreateMenuSync(navMenu);
        onCreateMenuAnalysis(navMenu);
        onCreateButtons();

        /* must create video player first, it is referenced by the sensor data player */
        createVideoPlayer();
        mSensorDataPlayer.setSyncOffset(getSyncOffset());
        updateSyncOffsetDisp();
    }
    protected boolean isVelMovAvgEnabled() { return false; }
    protected boolean isLaMovAvgEnabled() { return false; }
    protected boolean isForwardBackEnabled() { return false; }
    protected boolean isExportDataEnabled() { return false; }
    protected boolean isSwimDataDispEnabled() { return false; }
    protected void handleSrEvent(float timestamp, SrEvent event) { }
    protected void handleSwimStartStopEvent(float timestamp, boolean swimming) { }
    protected void handleSrBeginEnd() { }

    // TODO: handle this cleaner
    void releasePlayer() {
        if (mMediaPlayer != null)
            mMediaPlayer.stop();
    }

    @Override
    public void onFastForward() {
        String disp = String.format("Position: %d", mMediaPlayer.getCurrentPosition());
        mSensorDataPlayer.refreshDataPosition();
    }

    @Override
    public void onRewind() {
        mSensorDataPlayer.refreshDataPosition();
    }

    @Override
    public void onPlaybackRateChanged(float playbackRate) {
        mPlaybackRate = playbackRate;
        PlaybackParameters param = new PlaybackParameters(mPlaybackRate);
        mMediaPlayer.setPlaybackParameters(param);
    }

    @Override
    public void onScrubStart(TimeBar timeBar, long position) {

    }

    @Override
    public void onScrubMove(TimeBar timeBar, long position) {
        mMediaPlayer.seekTo(position);
        mSensorDataPlayer.refreshDataPosition();
    }

    @Override
    public void onScrubStop(TimeBar timeBar, long position, boolean canceled) {
        mMediaPlayer.seekTo(position);
        mSensorDataPlayer.refreshDataPosition();
    }

    @Override
    public void onPlayerStateChanged(boolean playWhenReady, int playbackState) {
        if (playbackState == Player.STATE_READY){
            mSensorDataPlayer.restartSensorPlayback(false);
        }
        if (playbackState == Player.STATE_ENDED){
            mSensorDataPlayer.restartSensorPlayback(false);
        }
    }

    @Override
    public void onPlayerError(com.google.android.exoplayer2.PlaybackException error) {}

    @Override
    public void onPositionDiscontinuity(Player.PositionInfo oldPosition, Player.PositionInfo newPosition, int reason) {
        boolean videoPlaying = mMediaPlayer.getPlayWhenReady();

        if (videoPlaying)
            // pause the video and get the current timestamp
            mMediaPlayer.setPlayWhenReady(false);

        mSensorDataPlayer.refreshDataPosition();

        if (videoPlaying)
            // restart player
            mMediaPlayer.setPlayWhenReady(true);
    }

    void updateSyncOffsetDisp() {
        String offsetStr = String.format("%.2f", mSensorDataPlayer.getSyncOffset());
        mSyncOffsetTextEdit.setText(offsetStr);
    }
}
