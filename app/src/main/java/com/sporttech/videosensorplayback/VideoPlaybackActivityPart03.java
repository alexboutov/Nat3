package com.sporttech.videosensorplayback;

import android.text.Editable;
import android.text.TextWatcher;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.SeekBar;
import com.natatometry.R;

/** VideoPlaybackActivity, part 3 of 6 (code moved from VideoPlaybackActivity.java on 2026-12-15, not changed):
 * onCreateMenuSync.
 */
public abstract class VideoPlaybackActivityPart03 extends VideoPlaybackActivityPart02 {
    protected abstract void setSyncOffset(float syncOffset);  // implemented in a later part

    /** onCreate, continued: the drawer menu items for the sync offset and the scales. Moved here on 2026-12-15. */
    void onCreateMenuSync(Menu navMenu) {
        MenuItem menuItem;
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
                        VideoPlaybackActivityPart03.this.setSyncOffset(offset);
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
                AppPrefsManager.instance(VideoPlaybackActivityPart03.this).setVertScale(progress);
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
        int vertScale = AppPrefsManager.instance(VideoPlaybackActivityPart03.this).getVertScale();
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
                AppPrefsManager.instance(VideoPlaybackActivityPart03.this).setHorizScale(progress);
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
        int horizScale = AppPrefsManager.instance(VideoPlaybackActivityPart03.this).getHorizScale();
        horizScaleBar.setProgress(horizScale);
        mSensorDataPlayer.scaleHorizontalScale(1.0f + (float)horizScale/50.0f);
        horizScaleBar.setEnabled(true);
    }
}
