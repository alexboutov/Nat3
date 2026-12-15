package com.sporttech.videosensorplayback;

import androidx.annotation.Nullable;
import android.view.View;
import android.widget.Button;
import com.google.android.exoplayer2.SimpleExoPlayer;
import com.natatometry.R;

/** VideoPlaybackActivity, part 5 of 6 (code moved from VideoPlaybackActivity.java on 2026-12-15, not changed):
 * onCreateButtons, onResume, onPause, onDestroy, onClick, getMediaPlayer, notifySensorDataPlayerReady,
 * setExtraAdGroupMarkers, startVideoPlayback, stopPlayback, restartSyncPlayback, getSyncOffset, setSyncOffset,
 * isSrEnabled, isNatSwimEnabled, isVelScaleEnabled.
 */
public abstract class VideoPlaybackActivityPart05 extends VideoPlaybackActivityPart04 {
    abstract void updateSyncOffsetDisp();  // implemented in a later part
    protected abstract void handleSrBeginEnd();  // implemented in a later part
    protected abstract void handleSrEvent(float timestamp, SrEvent event);  // implemented in a later part
    protected abstract void handleSwimStartStopEvent(float timestamp, boolean swimming);  // implemented in a later part
    abstract void releasePlayer();  // implemented in a later part

    /** onCreate, continued: the sync and stroke-rate buttons. Moved here on 2026-12-15. */
    void onCreateButtons() {
        Button dataSyncPlusButton = findViewById(R.id.data_sync_plus);
        dataSyncPlusButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if ((mSensorDataPlayer != null) && (mPlaybackState != PlaybackState.PB_INIT)) {
                    mSensorDataPlayer.increaseDataOffset();
                    updateSyncOffsetDisp();
                    VideoPlaybackActivityPart05.this.setSyncOffset(mSensorDataPlayer.getSyncOffset());
                }
            }
        });

        Button dataSyncMinusButton = findViewById(R.id.data_sync_minus);
        dataSyncMinusButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if ((mSensorDataPlayer != null) && (mPlaybackState != PlaybackState.PB_INIT)) {
                    mSensorDataPlayer.decreaseDataOffset();
                    updateSyncOffsetDisp();
                    VideoPlaybackActivityPart05.this.setSyncOffset(mSensorDataPlayer.getSyncOffset());
                }
            }
        });

        Button srBeginEndButton = findViewById(R.id.sr_button_begin_end);
        srBeginEndButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                handleSrBeginEnd();
                mSrCaptureActive = !mSrCaptureActive;
                srBeginEndButton.setText((mSrCaptureActive ? "END" : "BEGIN"));
            }
        });

        Button srStartButton = findViewById(R.id.sr_start);
        srStartButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                handleSrEvent(mSensorDataPlayer.getCurDataTimestamp(), SrEvent.SR_EVENT_START);
            }
        });

        Button srTurnButton = findViewById(R.id.sr_turn);
        srTurnButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                handleSrEvent(mSensorDataPlayer.getCurDataTimestamp(), SrEvent.SR_EVENT_TURN);
            }
        });

        Button srStopButton = findViewById(R.id.sr_stop);
        srStopButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                handleSrEvent(mSensorDataPlayer.getCurDataTimestamp(), SrEvent.SR_EVENT_STOP);
            }
        });

        Button deleteButton = findViewById(R.id.sr_delete);
        deleteButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                handleSrEvent(mSensorDataPlayer.getCurDataTimestamp(), SrEvent.SR_EVENT_DELETE);
            }
        });

        Button srStrokeButton = findViewById(R.id.sr_button);
        srStrokeButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                handleSrEvent(mSensorDataPlayer.getCurDataTimestamp(), SrEvent.SR_EVENT_STROKE);
            }
        });
        mSrCaptureActive = false;

        Button natStartStopButton = findViewById(R.id.swim_start_stop_button);
        natStartStopButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                boolean restartPlayback = false;

                if (!mSwimDetectStarted) {
                    mSwimDetectStarted = true;
                    natStartStopButton.setText("STOP");
                } else {
                    mSwimDetectStarted = false;
                    natStartStopButton.setText("START");
                    restartPlayback = true;
                }

                handleSwimStartStopEvent(mSensorDataPlayer.getCurDataTimestamp(), mSwimDetectStarted);

                if (restartPlayback)
                    mSensorDataPlayer.restartSensorPlayback(true);
            }
        });
        mSwimDetectStarted = false;
    }

    @Override
    public void onResume() {
        super.onResume();
    }

    @Override
    public void onPause() {
        stopPlayback();
        super.onPause();
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        releasePlayer();
    }

    @Override
    public void onClick(View v) {
        if (mPlaybackState == PlaybackState.PB_PLAYING) {
            mMediaPlayer.setPlayWhenReady(false);
            mPlaybackState = PlaybackState.PB_PAUSE;
        }
        else if (mPlaybackState == PlaybackState.PB_PAUSE) {
            mMediaPlayer.setPlayWhenReady(true);
            mPlaybackState = PlaybackState.PB_PLAYING;
        }
    }

    public SimpleExoPlayer getMediaPlayer()
    {
        return mMediaPlayer;
    }

    public void notifySensorDataPlayerReady() {
        mMediaPlayer.seekTo(mSensorDataPlayer.getStartTime());
        startVideoPlayback();
    }

    public void setExtraAdGroupMarkers(
            @Nullable long[] extraAdGroupTimesMs, @Nullable boolean[] extraPlayedAdGroups) {
        mPlayerControls.setExtraAdGroupMarkers(extraAdGroupTimesMs, extraPlayedAdGroups);
    }

    void startVideoPlayback() {
        mPlaybackState = PlaybackState.PB_PLAYING;
        mSensorDataPlayer.startSensorPlayback();
    }

    void stopPlayback() {
        if ((mPlaybackState == PlaybackState.PB_PLAYING) || (mPlaybackState == PlaybackState.PB_PAUSE)) {
            mMediaPlayer.stop();
            mSensorDataPlayer.stopSensorPlayback();
        } else {
            releasePlayer();
        }
        mPlaybackState = PlaybackState.PB_DONE;
    }

    void restartSyncPlayback() {
        stopPlayback();
        mSensorDataPlayer.restartSensorPlayback(false);
        mMediaPlayer.setPlayWhenReady(true);
    }
    protected float getSyncOffset() { return 0.0f; }
    protected void setSyncOffset(float syncOffset) {}
    protected boolean isSrEnabled() { return false; }
    protected boolean isNatSwimEnabled() { return false; }
    protected boolean isVelScaleEnabled() { return false; }
}
