package com.sporttech.videosensorplayback;

import android.net.Uri;
import androidx.appcompat.app.AppCompatActivity;
import android.view.MenuItem;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import com.google.android.exoplayer2.MediaItem;
import com.google.android.exoplayer2.PlaybackParameters;
import com.google.android.exoplayer2.SimpleExoPlayer;
import com.google.android.exoplayer2.source.MediaSource;
import com.google.android.exoplayer2.source.ProgressiveMediaSource;
import com.google.android.exoplayer2.ui.PlayerView;
import com.google.android.exoplayer2.upstream.DataSource;
import com.google.android.exoplayer2.upstream.DefaultDataSourceFactory;
import com.google.android.exoplayer2.util.Util;
import com.natatometry.R;

/** VideoPlaybackActivity, part 1 of 6 (code moved from VideoPlaybackActivity.java on 2026-12-15, not changed):
 * the fields, PlaybackState, SrEvent, getSensorDataFile, createVideoPlayer.
 */
public abstract class VideoPlaybackActivityPart01 extends AppCompatActivity implements View.OnClickListener, CustomPlayerEventListener {
    abstract void releasePlayer();  // implemented in a later part
    protected enum PlaybackState {PB_INIT, PB_PLAYING, PB_PAUSE, PB_DONE, PB_ERROR};
    protected enum SrEvent {SR_EVENT_START, SR_EVENT_TURN, SR_EVENT_STROKE, SR_EVENT_STOP, SR_EVENT_DELETE};

    SimpleExoPlayer mMediaPlayer;
    PlayerView mPlayerView;
    CustomPlayerControlView mPlayerControls;
    SensorDataPlayer mSensorDataPlayer;
    String mVideoPlaybackPath;
    protected String mDataPlaybackPath;
    protected String mSrCapturePath;

    LinearLayout mDataSyncButtonView;
    EditText mSyncOffsetTextEdit;
    LinearLayout mSrButtonsView;
    Button mSwimStartStopButton;
    TextView mSwimData;
    MenuItem mSrMenuItem;
    boolean mSrCaptureActive;
    boolean mSwimDetectStarted;

    int mFrameRate;
    float mPlaybackRate = 01.0f;
    PlaybackState mPlaybackState;

    int PLAYBACK_FF_RW_MS = 25;

    public static final String VIDEO_PLAYBACK_PATH_EXTRA = "video_playback_path_extra";
    public static final String DATA_PLAYBACK_PATH_EXTRA = "data_playback_path_extra";
    public static final String SR_CAPTURE_PATH_EXTRA = "sr_capture_path_extra";

    protected abstract SensorDataFile getSensorDataFile(String filePath);

    /*************
     * Players
     *************/

    void createVideoPlayer() {
        releasePlayer();
        try {
            // Create media player
            mMediaPlayer = new SimpleExoPlayer.Builder(VideoPlaybackActivityPart01.this).build();

            // Bind the player to the view.
            mPlayerView = (PlayerView)findViewById(R.id.player_view);
            mPlayerView.setPlayer(mMediaPlayer);
            mPlayerView.setControllerHideOnTouch(false);
            mPlayerView.showController();

            // Setup the player controller and add a listener
            mPlayerControls.setPlayer(mMediaPlayer);
            mPlayerControls.setFastForwardIncrementMs(PLAYBACK_FF_RW_MS);
            mPlayerControls.setRewindIncrementMs(PLAYBACK_FF_RW_MS);
            mPlayerControls.addListener(VideoPlaybackActivityPart01.this);

            // Produces DataSource instances through which media data is loaded.
            DataSource.Factory dataSourceFactory = new DefaultDataSourceFactory(VideoPlaybackActivityPart01.this,
                    Util.getUserAgent(VideoPlaybackActivityPart01.this, "yourApplicationName"));
            // This is the MediaSource representing the media to be played.
            Uri mp4VideoUri = Uri.parse(mVideoPlaybackPath);
            MediaSource videoSource = new ProgressiveMediaSource.Factory(dataSourceFactory)
                    .createMediaSource(MediaItem.fromUri(mp4VideoUri));
            // Prepare the player with the source.
            mMediaPlayer.setMediaSource(videoSource);
            mMediaPlayer.prepare();

            //mute the audio
            mMediaPlayer.setVolume(0f);

            PlaybackParameters param = new PlaybackParameters(mPlaybackRate);
            mMediaPlayer.setPlaybackParameters(param);

        } catch (Exception e) {
            e.printStackTrace();
            Toast.makeText(VideoPlaybackActivityPart01.this, "Error creating media player!", Toast.LENGTH_LONG).show();
        }
    }
}
