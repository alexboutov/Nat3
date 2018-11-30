package com.natatometry.videoplayback;

import android.app.Activity;
import android.content.Intent;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.net.Uri;
import android.os.Bundle;
import android.support.design.widget.NavigationView;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.Toast;

import com.google.android.exoplayer2.ExoPlaybackException;
import com.google.android.exoplayer2.ExoPlayerFactory;
import com.google.android.exoplayer2.PlaybackParameters;
import com.google.android.exoplayer2.SimpleExoPlayer;
import com.google.android.exoplayer2.Timeline;
import com.google.android.exoplayer2.source.ExtractorMediaSource;
import com.google.android.exoplayer2.source.MediaSource;
import com.google.android.exoplayer2.source.TrackGroupArray;
import com.google.android.exoplayer2.trackselection.TrackSelectionArray;
import com.google.android.exoplayer2.ui.PlayerView;
import com.google.android.exoplayer2.ui.TimeBar;
import com.google.android.exoplayer2.upstream.DataSource;
import com.google.android.exoplayer2.upstream.DefaultDataSourceFactory;
import com.google.android.exoplayer2.util.Util;
import com.natatometry.Constants;
import com.natatometry.R;
import com.natatometry.utils.AppPrefsManager;

import org.apache.log4j.Logger;

import java.io.File;
import java.io.FileDescriptor;
import java.io.FileInputStream;
import java.io.IOException;

/**
 * Created by Keller on 7/18/2017.
 */

/**
 * Created by Keller on 7/18/2017.
 */

public abstract class VideoPlaybackActivity extends Activity implements View.OnClickListener, CustomPlayerEventListener {
    private final static Logger mLog = Logger.getLogger(VideoPlaybackActivity.class);

    protected enum PlaybackState {PB_IDLE, PB_INIT, PB_SCREEN_CAPTURE_PERMISSION, PB_PLAYING, PB_PAUSE, PB_DONE, PB_ERROR};

    private SimpleExoPlayer mMediaPlayer;
    private PlayerView mPlayerView;
    protected SensorDataPlayer mSensorDataPlayer;
    private String mVideoPlaybackPath;
    protected String mDataPlaybackPath;

    private LinearLayout mDataSyncButtonView;
    private Button mDataSyncPlusButton;
    private Button mDataSyncMinusButton;
    private EditText mSyncOffsetTextEdit;

    private int mFrameRate;
    private float mPlaybackRate = 01.0f;
    private PlaybackState mPlaybackState;

    private int PLAYBACK_FF_RW_MS = 50;

    public static final String VIDEO_PLAYBACK_PATH_EXTRA = "video_playback_path_extra";
    public static final String DATA_PLAYBACK_PATH_EXTRA = "data_playback_path_extra";
    public static final String OFFSET_EXTRA = "offset_extra";

    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.video_playback_activity);

        mPlaybackState = PlaybackState.PB_INIT;

        mDataSyncButtonView = (LinearLayout) findViewById(R.id.video_sync_control_buttons);
        mDataSyncPlusButton = (Button) findViewById(R.id.data_sync_plus);
        mDataSyncMinusButton = (Button) findViewById(R.id.data_sync_minus);

        mDataSyncPlusButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (mSensorDataPlayer != null) {
                    mSensorDataPlayer.increaseDataOffset();
                    updateSyncOffsetDisp();
                }
            }
        });

        mDataSyncMinusButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (mSensorDataPlayer != null) {
                    mSensorDataPlayer.decreaseDataOffset();
                    updateSyncOffsetDisp();
                }
            }
        });
//        /* display a thumbnail of the video */
//        File videoFile = new File(Constants.APP_DIR_ABSOLUTE_PATH + "/" + Constants.RECORD_VIDEO_FILE_NAME);
//        Bitmap bMap = ThumbnailUtils.createVideoThumbnail(videoFile.getAbsolutePath(), MediaStore.Video.Thumbnails.FULL_SCREEN_KIND);
//        mVideoThumbnail.setImageBitmap(bMap);
//
//        Thread thread = new Thread() {
//            @Override
//            public void run() {
//                FFmpeg ffmpeg = FFmpeg.getInstance(VideoPlaybackActivity.this);
//                try {
//                    ffmpeg.loadBinary(new LoadBinaryResponseHandler() {
//
//                        @Override
//                        public void onStart() {
//                        }
//
//                        @Override
//                        public void onFailure() {}
//
//                        @Override
//                        public void onSuccess() {
//                        }
//
//                        @Override
//                        public void onFinish() {}
//                    });
//                } catch (Exception e) {
//                    e.printStackTrace();
//                }
//            }
//        };
//
//        thread.start();

        /* add listeners for drawer menu items */
        NavigationView nav = (NavigationView) findViewById(R.id.nav_view);
        Menu navMenu = nav.getMenu();
        MenuItem menuItem;
        CheckBox cbView;

        /* add listener for drawer menu disp pitch */
        menuItem = navMenu.findItem(R.id.nav_vp_pitch);
        cbView = (CheckBox)menuItem.getActionView();
        cbView.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                                              @Override
                                              public void onCheckedChanged(CompoundButton buttonView,boolean isChecked) {
                                                  if (mSensorDataPlayer != null)
                                                      mSensorDataPlayer.setPitchDisp(isChecked);
                                              }
                                          }
        );
        cbView.setChecked(AppPrefsManager.instance().displayPitch());

        /* add listener for drawer menu disp roll */
        menuItem = navMenu.findItem(R.id.nav_vp_roll);
        cbView = (CheckBox)menuItem.getActionView();
        cbView.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                                              @Override
                                              public void onCheckedChanged(CompoundButton buttonView,boolean isChecked) {
                                                  if (mSensorDataPlayer != null)
                                                      mSensorDataPlayer.setRollDisp(isChecked);
                                              }
                                          }
        );
        cbView.setChecked(AppPrefsManager.instance().displayRoll());

        /* add listener for drawer menu disp accel */
        menuItem = navMenu.findItem(R.id.nav_vp_accel);
        cbView = (CheckBox)menuItem.getActionView();
        cbView.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                                              @Override
                                              public void onCheckedChanged(CompoundButton buttonView,boolean isChecked) {
                                                  if (mSensorDataPlayer != null)
                                                      mSensorDataPlayer.setAccelDisp(isChecked);
                                              }
                                          }
        );
        cbView.setChecked(AppPrefsManager.instance().displayAccel());

        /* add listener for drawer menu disp decel */
        menuItem = navMenu.findItem(R.id.nav_vp_decel);
        cbView = (CheckBox)menuItem.getActionView();
        cbView.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                                              @Override
                                              public void onCheckedChanged(CompoundButton buttonView,boolean isChecked) {
                                                  if (mSensorDataPlayer != null)
                                                      mSensorDataPlayer.setDecelDisp(isChecked);
                                              }
                                          }
        );
        cbView.setChecked(AppPrefsManager.instance().displayDecel());

        /* add listener for drawer menu adjust sync switch */
        menuItem = navMenu.findItem(R.id.nav_vp_adj_sync);
        CompoundButton switchView = (CompoundButton)menuItem.getActionView();
        switchView.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                if (isChecked) {
                    mDataSyncButtonView.setVisibility(View.VISIBLE);
                    mSyncOffsetTextEdit.setEnabled(true);
                } else {
                    mDataSyncButtonView.setVisibility(View.INVISIBLE);
                    mSyncOffsetTextEdit.setEnabled(false);
                }
            }
        });
        mDataSyncButtonView.setEnabled(false);

        /* sync offset text edit */
        menuItem = navMenu.findItem(R.id.nav_vp_sync_offset);
        mSyncOffsetTextEdit = (EditText)menuItem.getActionView();
        mSyncOffsetTextEdit.addTextChangedListener(new TextWatcher() {

            public void afterTextChanged(Editable s) {
                if (mMediaPlayer != null) {
                    float offset = Float.parseFloat(mSyncOffsetTextEdit.getText().toString());
                    if (mSensorDataPlayer != null)
                        mSensorDataPlayer.setSyncOffset(offset);
                }
            }

            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            public void onTextChanged(CharSequence s, int start, int before, int count) {}
        });
        mSyncOffsetTextEdit.setEnabled(false);

        /* add listener for drawer menu to adjust lin accel scale */
        menuItem = navMenu.findItem(R.id.nav_vp_la_scale);
        SeekBar laScaleBar = (SeekBar)menuItem.getActionView();
        laScaleBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                int progress = seekBar.getProgress();
                mSensorDataPlayer.scaleLinearAccel(1.0f + (float)progress/50.0f);
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
                // TODO Auto-generated method stub
            }

            @Override
            public void onProgressChanged(SeekBar seekBar, int progress,boolean fromUser) {
                // TODO Auto-generated method stub

            }
        });
        laScaleBar.setMax(100);
        laScaleBar.setEnabled(true);

        mVideoPlaybackPath = getIntent().getStringExtra(VIDEO_PLAYBACK_PATH_EXTRA);
        mDataPlaybackPath = getIntent().getStringExtra(DATA_PLAYBACK_PATH_EXTRA);

        /* must create video player first, it is referenced by the sensor data player */
        createVideoPlayer();
        createSensorDataPlayer();
        mSensorDataPlayer.setSyncOffset(getIntent().getFloatExtra(OFFSET_EXTRA, 0));
        updateSyncOffsetDisp();
        startVideoPlayback();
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
        stopService(new Intent(VideoPlaybackActivity.this, ScreenCaptureService.class));
    }

//    @Override
//    public void onConfigurationChanged(Configuration newConfig) {
//        super.onConfigurationChanged(newConfig);
//        setSize(mVideoWidth, mVideoHeight);
//    }

    @Override
    public void onClick(View v) {
//        if (mSync) {
        if (mPlaybackState == PlaybackState.PB_PLAYING) {
            mMediaPlayer.setPlayWhenReady(false);
            mPlaybackState = PlaybackState.PB_PAUSE;
        }
        else if (mPlaybackState == PlaybackState.PB_PAUSE) {
//                restartSyncPlayback();
            mMediaPlayer.setPlayWhenReady(true);
            mPlaybackState = PlaybackState.PB_PLAYING;
        }
//        }
    }

    public SimpleExoPlayer getMediaPlayer()
    {
        return mMediaPlayer;
    }

    private void startVideoPlayback() {
        mPlaybackState = PlaybackState.PB_PLAYING;
        mSensorDataPlayer.startSensorPlayback();
    }

    private void stopPlayback() {
        if ((mPlaybackState == PlaybackState.PB_PLAYING) || (mPlaybackState == PlaybackState.PB_PAUSE)) {
            mMediaPlayer.stop();
            mSensorDataPlayer.stopSensorPlayback();
        } else if (mPlaybackState != PlaybackState.PB_SCREEN_CAPTURE_PERMISSION) {
            releasePlayer();
        }
        stopService(new Intent(VideoPlaybackActivity.this, ScreenCaptureService.class));
        mPlaybackState = PlaybackState.PB_DONE;
    }

    private void restartSyncPlayback() {
        stopPlayback();
        mSensorDataPlayer.restartSensorPlayback();
        mMediaPlayer.setPlayWhenReady(true);
    }

    /*************
     * Players
     *************/

    protected abstract void createSensorDataPlayer();

    private void createVideoPlayer() {
        releasePlayer();
        try {
            // Create media player
            mMediaPlayer = ExoPlayerFactory.newSimpleInstance(VideoPlaybackActivity.this);

            // Bind the player to the view.
            mPlayerView = (PlayerView)findViewById(R.id.player_view);
            mPlayerView.setPlayer(mMediaPlayer);
            mPlayerView.setControllerHideOnTouch(false);
            mPlayerView.showController();

            // Setup the player controller and add a listener
            CustomPlayerControlView controls = findViewById(R.id.player_controls);
            controls.setPlayer(mMediaPlayer);
            controls.setFastForwardIncrementMs(PLAYBACK_FF_RW_MS);
            controls.setRewindIncrementMs(PLAYBACK_FF_RW_MS);
            controls.addListener(VideoPlaybackActivity.this);

            // Produces DataSource instances through which media data is loaded.
            DataSource.Factory dataSourceFactory = new DefaultDataSourceFactory(VideoPlaybackActivity.this,
                    Util.getUserAgent(VideoPlaybackActivity.this, "yourApplicationName"));
            // This is the MediaSource representing the media to be played.
            Uri mp4VideoUri = Uri.parse(mVideoPlaybackPath);
            MediaSource videoSource = new ExtractorMediaSource.Factory(dataSourceFactory)
                    .createMediaSource(mp4VideoUri);
            // Prepare the player with the source.
            mMediaPlayer.prepare(videoSource);

            //mute the audio
            mMediaPlayer.setVolume(0f);

            PlaybackParameters param = new PlaybackParameters(mPlaybackRate);
            mMediaPlayer.setPlaybackParameters(param);
        } catch (Exception e) {
            e.printStackTrace();
            Toast.makeText(VideoPlaybackActivity.this, "Error creating media player!", Toast.LENGTH_LONG).show();
        }
    }

    // TODO: handle this cleaner
    private void releasePlayer() {
        if (mMediaPlayer != null)
            mMediaPlayer.stop();
    }

    private void getVideoFrameRate() {
        MediaExtractor extractor = new MediaExtractor();
        mFrameRate = 30; //may be default
        File file = new File(Constants.APP_DIR_ABSOLUTE_PATH + "/" + Constants.RECORD_VIDEO_FILE_NAME);
        FileInputStream fis = null;

        try {
            //Adjust data source as per the requirement if file, URI, etc.
            fis = new FileInputStream(file);
            FileDescriptor fd = fis.getFD();
            extractor.setDataSource(fd);

            int numTracks = extractor.getTrackCount();
            for (int i = 0; i < numTracks; ++i) {
                MediaFormat format = extractor.getTrackFormat(i);
                String mime = format.getString(MediaFormat.KEY_MIME);
                if (mime.startsWith("video/")) {
                    if (format.containsKey(MediaFormat.KEY_FRAME_RATE)) {
                        mFrameRate = format.getInteger(MediaFormat.KEY_FRAME_RATE);
                    }
                }
            }
        } catch (IOException e) {
            e.printStackTrace();
        }finally {
            //Release stuff
            extractor.release();
        }
        mLog.info("Video frame rate: " + mFrameRate);
    }

    @Override
    public void onFastForward() {
        String disp = String.format("Position: %d", mMediaPlayer.getCurrentPosition());
        mLog.info(disp);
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
        mLog.info("onScrubStart");
    }

    @Override
    public void onScrubMove(TimeBar timeBar, long position) {
        String disp = String.format("Position: %d", position);
        mLog.info(disp);
        mMediaPlayer.seekTo(position);
        mSensorDataPlayer.refreshDataPosition();
    }

    @Override
    public void onScrubStop(TimeBar timeBar, long position, boolean canceled) {
        String disp = String.format("Stop Position: %d", position);
        mLog.info(disp);
        mMediaPlayer.seekTo(position);
        mSensorDataPlayer.refreshDataPosition();
    }

    @Override
    public void onTimelineChanged(Timeline timeline, Object manifest, int reason) {}

    @Override
    public void onTracksChanged(TrackGroupArray trackGroups,
                                TrackSelectionArray trackSelections) {}
    @Override
    public void onLoadingChanged(boolean isLoading) {}

    @Override
    public void onPlayerStateChanged(boolean playWhenReady,int playbackState) {}

    @Override
    public void onPlayerError(ExoPlaybackException error) {}

    @Override
    public void onPositionDiscontinuity(int reason) {
        boolean videoPlaying = mMediaPlayer.getPlayWhenReady();

        if (videoPlaying)
            // pause the video and get the current timestamp
            mMediaPlayer.setPlayWhenReady(false);

        mSensorDataPlayer.refreshDataPosition();

        if (videoPlaying)
            // restart player
            mMediaPlayer.setPlayWhenReady(true);
    }

    @Override
    public void onPlaybackParametersChanged(PlaybackParameters playbackParameters) {}

    private void updateSyncOffsetDisp() {
        String offsetStr = String.format("%.2f", mSensorDataPlayer.getSyncOffset());
        mSyncOffsetTextEdit.setText(offsetStr);
    }
//    private int getDataPlaybackRate() {
//        return DEFAULT_DATA_PLAYBACK_RATE * RATE_DIVIDER;
//    }
//
//    private void  setRateDivider(int rateDivider) {
//        RATE_DIVIDER = rateDivider;
////        mDataPlaybackRate = getDataPlaybackRate();
////        mDataHistorySize = getDataHistorySize();
////        mSensorDataPlot.setDomainStepValue(mDataHistorySize);
//    }
}
