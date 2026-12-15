package com.sporttech.videosensorplayback;

import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.RadioGroup;
import android.widget.SeekBar;
import com.natatometry.R;

/** VideoPlaybackActivity, part 4 of 6 (code moved from VideoPlaybackActivity.java on 2026-12-15, not changed):
 * onCreateMenuAnalysis.
 */
public abstract class VideoPlaybackActivityPart04 extends VideoPlaybackActivityPart03 {
    protected abstract boolean isSrEnabled();  // implemented in a later part
    protected abstract boolean isNatSwimEnabled();  // implemented in a later part
    protected abstract boolean isVelScaleEnabled();  // implemented in a later part
    protected abstract boolean isVelMovAvgEnabled();  // implemented in a later part
    protected abstract boolean isLaMovAvgEnabled();  // implemented in a later part
    protected abstract boolean isForwardBackEnabled();  // implemented in a later part
    protected abstract boolean isSwimDataDispEnabled();  // implemented in a later part
    protected abstract boolean isExportDataEnabled();  // implemented in a later part

    /** onCreate, continued: the drawer menu items for stroke rate, swim, averaging, direction, export. Moved here on 2026-12-15. */
    void onCreateMenuAnalysis(Menu navMenu) {
        MenuItem menuItem;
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
    }
}
