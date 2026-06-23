package com.sporttech.videosensorplayback;

import android.net.Uri;
import android.os.Bundle;
import android.support.annotation.Nullable;
import android.support.design.widget.NavigationView;
import android.support.v7.app.AppCompatActivity;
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
import android.widget.RadioGroup;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import com.google.android.exoplayer2.ExoPlaybackException;
import com.google.android.exoplayer2.ExoPlayerFactory;
import com.google.android.exoplayer2.PlaybackParameters;
import com.google.android.exoplayer2.Player;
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

/**
 * Created by Keller on 7/18/2017.
 */

public abstract class VideoPlaybackActivity extends AppCompatActivity implements View.OnClickListener, CustomPlayerEventListener {
    protected enum PlaybackState {PB_INIT, PB_PLAYING, PB_PAUSE, PB_DONE, PB_ERROR};
    protected enum SrEvent {SR_EVENT_START, SR_EVENT_TURN, SR_EVENT_STROKE, SR_EVENT_STOP, SR_EVENT_DELETE};

    private SimpleExoPlayer mMediaPlayer;
    private PlayerView mPlayerView;
    private CustomPlayerControlView mPlayerControls;
    private SensorDataPlayer mSensorDataPlayer;
    private String mVideoPlaybackPath;
    protected String mDataPlaybackPath;
    protected String mSrCapturePath;

    private LinearLayout mDataSyncButtonView;
    private EditText mSyncOffsetTextEdit;
    private LinearLayout mSrButtonsView;
    private Button mSwimStartStopButton;
    private TextView mSwimData;
    private MenuItem mSrMenuItem;
    private boolean mSrCaptureActive;
    private boolean mSwimDetectStarted;

    private int mFrameRate;
    private float mPlaybackRate = 01.0f;
    private PlaybackState mPlaybackState;

    private int PLAYBACK_FF_RW_MS = 25;

    public static final String VIDEO_PLAYBACK_PATH_EXTRA = "video_playback_path_extra";
    public static final String DATA_PLAYBACK_PATH_EXTRA = "data_playback_path_extra";
    public static final String SR_CAPTURE_PATH_EXTRA = "sr_capture_path_extra";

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
        MenuItem menuItem;
        CheckBox cbView;

        /* add listener for drawer menu disp pitch */
        menuItem = navMenu.findItem(R.id.nav_vp_pitch);
        cbView = (CheckBox)menuItem.getActionView();
        cbView.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                                              @Override
                                              public void onCheckedChanged(CompoundButton buttonView,boolean isChecked) {
                                                  if ((mSensorDataPlayer != null) && (mPlaybackState != PlaybackState.PB_INIT))
                                                      mSensorDataPlayer.setPitchDisp(isChecked);
                                              }
                                          }
        );
        cbView.setChecked(AppPrefsManager.instance(VideoPlaybackActivity.this).displayPitch());

        /* add listener for drawer menu disp roll */
        menuItem = navMenu.findItem(R.id.nav_vp_roll);
        cbView = (CheckBox)menuItem.getActionView();
        cbView.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                                              @Override
                                              public void onCheckedChanged(CompoundButton buttonView,boolean isChecked) {
                                                  if ((mSensorDataPlayer != null) && (mPlaybackState != PlaybackState.PB_INIT))
                                                      mSensorDataPlayer.setRollDisp(isChecked);
                                              }
                                          }
        );
        cbView.setChecked(AppPrefsManager.instance(VideoPlaybackActivity.this).displayRoll());

        /* add listener for drawer menu disp accel */
        menuItem = navMenu.findItem(R.id.nav_vp_accel);
        cbView = (CheckBox)menuItem.getActionView();
        cbView.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                                              @Override
                                              public void onCheckedChanged(CompoundButton buttonView,boolean isChecked) {
                                                  if ((mSensorDataPlayer != null) && (mPlaybackState != PlaybackState.PB_INIT))
                                                      mSensorDataPlayer.setAccelDisp(isChecked);
                                              }
                                          }
        );
        cbView.setChecked(AppPrefsManager.instance(VideoPlaybackActivity.this).displayAccel());

        /* add listener for drawer menu disp decel */
        menuItem = navMenu.findItem(R.id.nav_vp_decel);
        cbView = (CheckBox)menuItem.getActionView();
        cbView.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                                              @Override
                                              public void onCheckedChanged(CompoundButton buttonView,boolean isChecked) {
                                                  if ((mSensorDataPlayer != null) && (mPlaybackState != PlaybackState.PB_INIT))
                                                      mSensorDataPlayer.setDecelDisp(isChecked);
                                              }
                                          }
        );
        cbView.setChecked(AppPrefsManager.instance(VideoPlaybackActivity.this).displayDecel());


        /* add listener for drawer menu disp Plpf */
        menuItem = navMenu.findItem(R.id.nav_vp_plpf);
        cbView = (CheckBox)menuItem.getActionView();
        cbView.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                                              @Override
                                              public void onCheckedChanged(CompoundButton buttonView,boolean isChecked) {
                                                  if ((mSensorDataPlayer != null) && (mPlaybackState != PlaybackState.PB_INIT))
                                                      mSensorDataPlayer.setPlpfDisp(isChecked);
                                              }
                                          }
        );
        cbView.setChecked(AppPrefsManager.instance(VideoPlaybackActivity.this).displayPlpf());

        /* add listener for drawer menu disp Threshold+ */
        menuItem = navMenu.findItem(R.id.nav_vp_threshold_plus);
        cbView = (CheckBox)menuItem.getActionView();
        cbView.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                                              @Override
                                              public void onCheckedChanged(CompoundButton buttonView,boolean isChecked) {
                                                  if ((mSensorDataPlayer != null) && (mPlaybackState != PlaybackState.PB_INIT))
                                                      mSensorDataPlayer.setThreshPlusDisp(isChecked);
                                              }
                                          }
        );
        cbView.setChecked(AppPrefsManager.instance(VideoPlaybackActivity.this).displayThreshPlus());

        /* add listener for drawer menu disp Threshold- */
        menuItem = navMenu.findItem(R.id.nav_vp_threshold_minus);
        cbView = (CheckBox)menuItem.getActionView();
        cbView.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                                              @Override
                                              public void onCheckedChanged(CompoundButton buttonView,boolean isChecked) {
                                                  if ((mSensorDataPlayer != null) && (mPlaybackState != PlaybackState.PB_INIT))
                                                      mSensorDataPlayer.setThreshMinusDisp(isChecked);
                                              }
                                          }
        );
        cbView.setChecked(AppPrefsManager.instance(VideoPlaybackActivity.this).displayThreshMinus());

        /* add listener for drawer menu disp velocity */
        menuItem = navMenu.findItem(R.id.nav_vp_vel);
        cbView = (CheckBox)menuItem.getActionView();
        cbView.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                                              @Override
                                              public void onCheckedChanged(CompoundButton buttonView,boolean isChecked) {
                                                  if ((mSensorDataPlayer != null) && (mPlaybackState != PlaybackState.PB_INIT))
                                                      mSensorDataPlayer.setVelocityDisp(isChecked);
                                              }
                                          }
        );
        cbView.setChecked(AppPrefsManager.instance(VideoPlaybackActivity.this).displayVelocity());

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
                    if ((mSensorDataPlayer != null) && (mPlaybackState != PlaybackState.PB_INIT)) {
                        mSensorDataPlayer.setSyncOffset(offset);
                        VideoPlaybackActivity.this.setSyncOffset(offset);
                    }
                }
            }

            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            public void onTextChanged(CharSequence s, int start, int before, int count) {}
        });
        mSyncOffsetTextEdit.setEnabled(false);

        /* add listener for drawer menu to adjust graph scale */
        menuItem = navMenu.findItem(R.id.nav_vp_vert_scale);
        SeekBar vertScaleBar = (SeekBar)menuItem.getActionView();
        vertScaleBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                int progress = seekBar.getProgress();
                mSensorDataPlayer.scaleVerticalScale(1.0f + (float)progress/50.0f);
                AppPrefsManager.instance(VideoPlaybackActivity.this).setVertScale(progress);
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
        vertScaleBar.setMax(100);
        int vertScale = AppPrefsManager.instance(VideoPlaybackActivity.this).getVertScale();
        vertScaleBar.setProgress(vertScale);
        mSensorDataPlayer.scaleVerticalScale(1.0f + (float)vertScale/50.0f);
        vertScaleBar.setEnabled(true);

        /* add listener for drawer menu to adjust graph scale */
        menuItem = navMenu.findItem(R.id.nav_vp_horiz_scale);
        SeekBar horizScaleBar = (SeekBar)menuItem.getActionView();
        horizScaleBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                int progress = seekBar.getProgress();
                mSensorDataPlayer.scaleHorizontalScale(1.0f + (float)progress/50.0f);
                AppPrefsManager.instance(VideoPlaybackActivity.this).setHorizScale(progress);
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
        horizScaleBar.setMax(100);
        int horizScale = AppPrefsManager.instance(VideoPlaybackActivity.this).getHorizScale();
        horizScaleBar.setProgress(horizScale);
        mSensorDataPlayer.scaleHorizontalScale(1.0f + (float)horizScale/50.0f);
        horizScaleBar.setEnabled(true);

        /* add listener for drawer menu stroke rate switch */
        mSrMenuItem = navMenu.findItem(R.id.nav_vp_sr);
        CompoundButton srSwitchView = (CompoundButton)mSrMenuItem.getActionView();
        srSwitchView.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                if (isChecked) {
                    mSrButtonsView.setVisibility(View.VISIBLE);
                } else {
                    mSrButtonsView.setVisibility(View.INVISIBLE);
                }
            }
        });
        mSrMenuItem.setVisible(isSrEnabled());

        /* add listener for drawer menu Natatometry start/stop swim switch */
        MenuItem natSwim = navMenu.findItem(R.id.nav_vp_nat_swim_start_stop);
        CompoundButton natSwimSwitchView = (CompoundButton)natSwim.getActionView();
        natSwimSwitchView.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                if (isChecked) {
                    mSwimStartStopButton.setVisibility(View.VISIBLE);
                    mSwimStartStopButton.setText("START");
                } else {
                    mSwimStartStopButton.setVisibility(View.INVISIBLE);
                }
            }
        });
        natSwim.setVisible(isNatSwimEnabled());

        /* add listener for drawer menu velocity scale slider */
        menuItem = navMenu.findItem(R.id.nav_vp_vel_scale);
        SeekBar velScaleBar = (SeekBar)menuItem.getActionView();
        velScaleBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                int progress = seekBar.getProgress();
                mSensorDataPlayer.setVelScale(1.0f + (float)progress/50.0f);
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
        velScaleBar.setMax(100);
        velScaleBar.setEnabled(true);
        menuItem.setVisible(isVelScaleEnabled());

        /* add listener for drawer menu velocity moving avg slider */
        menuItem = navMenu.findItem(R.id.nav_vp_vel_mov_avg);
        SeekBar velMovAvgBar = (SeekBar)menuItem.getActionView();
        velMovAvgBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                int progress = seekBar.getProgress();
                mSensorDataPlayer.setVelMovAvgWindow((progress > 0) ? progress: 1);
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
        velMovAvgBar.setMax(30);
        velMovAvgBar.setProgress(20);
        velMovAvgBar.setEnabled(true);
        menuItem.setVisible(isVelMovAvgEnabled());

        /* add listener for drawer menu linear accel moving avg slider */
        menuItem = navMenu.findItem(R.id.nav_vp_accel_mov_avg);
        SeekBar accelMovAvgBar = (SeekBar)menuItem.getActionView();
        accelMovAvgBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                int progress = seekBar.getProgress();
                mSensorDataPlayer.setLaMovAvgWindow((progress > 0) ? progress: 1);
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
        accelMovAvgBar.setMax(100);
        accelMovAvgBar.setProgress(20);
        accelMovAvgBar.setEnabled(true);
        menuItem.setVisible(isLaMovAvgEnabled());

        /* add listener for drawer menu export forward/back radio button */
        menuItem = navMenu.findItem(R.id.nav_vp_swim_direction);
        RadioGroup fbRg = (RadioGroup)menuItem.getActionView();
        fbRg.setOnCheckedChangeListener(new RadioGroup.OnCheckedChangeListener()
        {
            public void onCheckedChanged(RadioGroup group, int checkedId)
            {
                int checkedRadioButtonId = group.getCheckedRadioButtonId();
                if ((checkedRadioButtonId == -1) || (checkedRadioButtonId == R.id.forwardRb)) {
                    mSensorDataPlayer.setIsForward(true);
                } else {
                    mSensorDataPlayer.setIsForward(false);
                }
            }
        });
        fbRg.setEnabled(true);
        if (mSensorDataPlayer.getIsForward())
            fbRg.check(R.id.forwardRb);
        else
            fbRg.check(R.id.backRb);
        menuItem.setVisible(isForwardBackEnabled());

        /* add listener for drawer menu export data button */
        menuItem = navMenu.findItem(R.id.nav_vp_export_data);
        Button exportDataButton = (Button)menuItem.getActionView();
        exportDataButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                mSensorDataPlayer.exportData();
                if (isSwimDataDispEnabled()) {
                    mSwimData.setVisibility(View.VISIBLE);
                    mSensorDataPlayer.dispSwimData(mSwimData);
                }
            }
        });
        exportDataButton.setEnabled(true);
        menuItem.setVisible(isExportDataEnabled());

        Button dataSyncPlusButton = findViewById(R.id.data_sync_plus);
        dataSyncPlusButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if ((mSensorDataPlayer != null) && (mPlaybackState != PlaybackState.PB_INIT)) {
                    mSensorDataPlayer.increaseDataOffset();
                    updateSyncOffsetDisp();
                    VideoPlaybackActivity.this.setSyncOffset(mSensorDataPlayer.getSyncOffset());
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
                    VideoPlaybackActivity.this.setSyncOffset(mSensorDataPlayer.getSyncOffset());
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

        /* must create video player first, it is referenced by the sensor data player */
        createVideoPlayer();
        mSensorDataPlayer.setSyncOffset(getSyncOffset());
        updateSyncOffsetDisp();
//        mMediaPlayer.seekTo(mSensorDataPlayer.getStartTime());
//        startVideoPlayback();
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

    public void notifySensorDataPlayerReady() {
        mMediaPlayer.seekTo(mSensorDataPlayer.getStartTime());
        startVideoPlayback();
    }

    public void setExtraAdGroupMarkers(
            @Nullable long[] extraAdGroupTimesMs, @Nullable boolean[] extraPlayedAdGroups) {
        mPlayerControls.setExtraAdGroupMarkers(extraAdGroupTimesMs, extraPlayedAdGroups);
    }

    private void startVideoPlayback() {
        mPlaybackState = PlaybackState.PB_PLAYING;
        mSensorDataPlayer.startSensorPlayback();
    }

    private void stopPlayback() {
        if ((mPlaybackState == PlaybackState.PB_PLAYING) || (mPlaybackState == PlaybackState.PB_PAUSE)) {
            mMediaPlayer.stop();
            mSensorDataPlayer.stopSensorPlayback();
        } else {
            releasePlayer();
        }
        mPlaybackState = PlaybackState.PB_DONE;
    }

    private void restartSyncPlayback() {
        stopPlayback();
        mSensorDataPlayer.restartSensorPlayback(false);
        mMediaPlayer.setPlayWhenReady(true);
    }

    protected abstract SensorDataFile getSensorDataFile(String filePath);
    protected float getSyncOffset() { return 0.0f; }
    protected void setSyncOffset(float syncOffset) {}
    protected boolean isSrEnabled() { return false; }
    protected boolean isNatSwimEnabled() { return false; }
    protected boolean isVelScaleEnabled() { return false; }
    protected boolean isVelMovAvgEnabled() { return false; }
    protected boolean isLaMovAvgEnabled() { return false; }
    protected boolean isForwardBackEnabled() { return false; }
    protected boolean isExportDataEnabled() { return false; }
    protected boolean isSwimDataDispEnabled() { return false; }
    protected void handleSrEvent(float timestamp, SrEvent event) { }
    protected void handleSwimStartStopEvent(float timestamp, boolean swimming) { }
    protected void handleSrBeginEnd() { }

    /*************
     * Players
     *************/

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
            mPlayerControls.setPlayer(mMediaPlayer);
            mPlayerControls.setFastForwardIncrementMs(PLAYBACK_FF_RW_MS);
            mPlayerControls.setRewindIncrementMs(PLAYBACK_FF_RW_MS);
            mPlayerControls.addListener(VideoPlaybackActivity.this);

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

//    private void getVideoFrameRate() {
//        MediaExtractor extractor = new MediaExtractor();
//        mFrameRate = 30; //may be default
//        File file = new File(Constants.APP_DIR_ABSOLUTE_PATH + "/" + Constants.RECORD_VIDEO_FILE_NAME);
//        FileInputStream fis = null;
//
//        try {
//            //Adjust data source as per the requirement if file, URI, etc.
//            fis = new FileInputStream(file);
//            FileDescriptor fd = fis.getFD();
//            extractor.setDataSource(fd);
//
//            int numTracks = extractor.getTrackCount();
//            for (int i = 0; i < numTracks; ++i) {
//                MediaFormat format = extractor.getTrackFormat(i);
//                String mime = format.getString(MediaFormat.KEY_MIME);
//                if (mime.startsWith("video/")) {
//                    if (format.containsKey(MediaFormat.KEY_FRAME_RATE)) {
//                        mFrameRate = format.getInteger(MediaFormat.KEY_FRAME_RATE);
//                    }
//                }
//            }
//        } catch (IOException e) {
//            e.printStackTrace();
//        }finally {
//            //Release stuff
//            extractor.release();
//        }
//    }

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
    public void onTimelineChanged(Timeline timeline, Object manifest, int reason) {}

    @Override
    public void onTracksChanged(TrackGroupArray trackGroups,
                                TrackSelectionArray trackSelections) {}
    @Override
    public void onLoadingChanged(boolean isLoading) {}

    @Override
    public void onPlayerStateChanged(boolean playWhenReady,int playbackState) {
        if (playbackState == Player.STATE_READY){
            mSensorDataPlayer.restartSensorPlayback(false);
        }
        if (playbackState == Player.STATE_ENDED){
            mSensorDataPlayer.restartSensorPlayback(false);
        }
    }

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

