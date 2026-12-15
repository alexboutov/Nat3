package com.sporttech.videosensorplayback;

import android.view.Menu;
import android.view.MenuItem;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import com.natatometry.R;

/** VideoPlaybackActivity, part 2 of 6 (code moved from VideoPlaybackActivity.java on 2026-12-15, not changed):
 * onCreateMenuDisplay.
 */
public abstract class VideoPlaybackActivityPart02 extends VideoPlaybackActivityPart01 {

    /** onCreate, continued: the drawer menu items that switch the displayed curves. Moved here on 2026-12-15. */
    void onCreateMenuDisplay(Menu navMenu) {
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
        cbView.setChecked(AppPrefsManager.instance(VideoPlaybackActivityPart02.this).displayPitch());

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
        cbView.setChecked(AppPrefsManager.instance(VideoPlaybackActivityPart02.this).displayRoll());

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
        cbView.setChecked(AppPrefsManager.instance(VideoPlaybackActivityPart02.this).displayAccel());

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
        cbView.setChecked(AppPrefsManager.instance(VideoPlaybackActivityPart02.this).displayDecel());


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
        cbView.setChecked(AppPrefsManager.instance(VideoPlaybackActivityPart02.this).displayPlpf());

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
        cbView.setChecked(AppPrefsManager.instance(VideoPlaybackActivityPart02.this).displayThreshPlus());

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
        cbView.setChecked(AppPrefsManager.instance(VideoPlaybackActivityPart02.this).displayThreshMinus());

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
        cbView.setChecked(AppPrefsManager.instance(VideoPlaybackActivityPart02.this).displayVelocity());
    }
}
