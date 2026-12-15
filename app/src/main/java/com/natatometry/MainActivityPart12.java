package com.natatometry;

import android.app.AlertDialog;
import android.app.Dialog;
import android.content.DialogInterface;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.Bundle;
import android.os.Handler;
import androidx.fragment.app.DialogFragment;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.RadioButton;
import android.widget.RadioGroup;

/** MainActivity, part 12 of 14 (code moved from MainActivity.java on 2026-12-15, not changed):
 * PlaybackInputDialog, BeepHelper.
 */
public abstract class MainActivityPart12 extends MainActivityPart11 {

    public static class PlaybackInputDialog extends DialogFragment {
        EditText mVelAvgPerCycleEditText;
        RadioGroup mForwardBackRg;

        public PlaybackInputDialog() {

        }

        @Override
        public void onActivityCreated(Bundle savedInstanceState) {
            super.onActivityCreated(savedInstanceState);
        }

        @Override
        public Dialog onCreateDialog(Bundle savedInstanceState) {
            AlertDialog.Builder myDialog = new AlertDialog.Builder(getActivity());
            final LayoutInflater inflater = getActivity().getLayoutInflater();
            final View dialogView = inflater.inflate(R.layout.playback_input_dialog, null);
            SwimSession swimSession = new SwimSession(Constants.DATA_DIR + "/" + mActivity.mFileNameRoot + ".csv");

            mVelAvgPerCycleEditText = dialogView.findViewById(R.id.pb_vel_avg_per_cycle);
            mForwardBackRg = dialogView.findViewById(R.id.pb_forward_back_rb);

            if (swimSession.isForward()) {
                RadioButton b = dialogView.findViewById(R.id.pb_forward_rb);
                b.setChecked(true);
            } else {
                RadioButton b = dialogView.findViewById(R.id.pb_back_rb);
                b.setChecked(true);
            }

            mVelAvgPerCycleEditText.setText(String.format("%.2f", swimSession.getVelAvgPerCycle()));

            myDialog.setTitle("Swim Parameters");
            myDialog.setView(dialogView);

            // configure button actions
            myDialog.setPositiveButton("OK",
                    new DialogInterface.OnClickListener()
                    {
                        public void onClick(DialogInterface dialog, int whichButton) {
                            int checkedRadioButtonId = mForwardBackRg.getCheckedRadioButtonId();
                            if ((checkedRadioButtonId == -1) || (checkedRadioButtonId == R.id.pb_forward_rb)) {
                                swimSession.setIsForward(true);
                            } else {
                                swimSession.setIsForward(false);
                            }
                            float avgVel;
                            if (mVelAvgPerCycleEditText.getText().toString().equals(""))
                                avgVel = 0.0f;
                            else
                                avgVel = Float.parseFloat(mVelAvgPerCycleEditText.getText().toString());
                            swimSession.setVelAvgPerCycle(avgVel);

                            if (mLaunchPlaybackAcvitity)
                                doLaunchPlaybackActivity();
                        }
                    });

            myDialog.setNegativeButton("CANCEL",
                    new DialogInterface.OnClickListener()
                    {
                        public void onClick(DialogInterface dialog, int whichButton)
                        {
                        }
                    });

            // return the created Dialog
            Dialog newDialog = myDialog.create();
            newDialog.setCanceledOnTouchOutside(false);

            return newDialog;
        }
    }

    public static class BeepHelper
    {
        public static void beep(int duration)
        {
            final ToneGenerator toneGen1 = new ToneGenerator(AudioManager.STREAM_ALARM, 100);
            toneGen1.startTone(ToneGenerator.TONE_CDMA_PIP, duration);
            new Handler().postDelayed (() -> {
                toneGen1.release();
            }, duration + 50);
        }
    }
}
