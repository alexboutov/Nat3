package com.natatometry.videocapture;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.app.DialogFragment;
import android.content.DialogInterface;
import android.os.Bundle;

public class Camera2PermissionDialog extends DialogFragment {

    public static final String FRAGMENT_DIALOG = "PermissionDialog";

    public static final int REQUEST_VIDEO_PERMISSIONS = 1;
    public static final String[] VIDEO_PERMISSIONS = {
            Manifest.permission.CAMERA,
            Manifest.permission.RECORD_AUDIO,
    };

    private Activity mParentActivity;
    private String mRationaleMessage;

    public static Camera2PermissionDialog newInstance(Activity mParentActivity, String mRationaleMessage) {
        Camera2PermissionDialog f = new Camera2PermissionDialog();
        f.mParentActivity = mParentActivity;
        f.mRationaleMessage = mRationaleMessage;
        return f;
    }

    @Override
    public Dialog onCreateDialog(Bundle savedInstanceState) {
        return new AlertDialog.Builder(getActivity())
                .setMessage(mRationaleMessage)
                .setPositiveButton(android.R.string.ok, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        mParentActivity.requestPermissions(VIDEO_PERMISSIONS,
                                REQUEST_VIDEO_PERMISSIONS);
                    }
                })
                .setNegativeButton(android.R.string.cancel,
                        new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface dialog, int which) {
//                                mParentActivity.finish();
                            }
                        })
                .create();
    }

}
