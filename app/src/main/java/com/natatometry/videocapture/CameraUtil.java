package com.natatometry.videocapture;

import android.annotation.TargetApi;
import android.app.Activity;
import android.util.Size;
import android.view.Surface;

;

/**
 * Created by wesley on 2016/03/01.
 */
public class CameraUtil {

    /* Frame size of the recording (F88, 2026-12-10): 3 times the pixels of 640x480 along the lane */
    public static final int VIDEO_WIDTH = 1920;
    public static final int VIDEO_HEIGHT = 1080;
    /* Bit rate at that size: 0.26 bit per pixel at 30 frames/s (the file of 2026-12-07 had 0.20) */
    public static final int VIDEO_BIT_RATE = 16 * 1000 * 1000;
    /* Bit rate of any other size, as before */
    public static final int OLD_BIT_RATE = 1600 * 1000;

    /** 1920x1080 when the phone offers it; otherwise the rule of 2016: the first 4:3 size not wider than 720.
     *  Used for the recording and for the preview, so the screen shows the picture that is recorded. */
    @TargetApi(21)
    public static Size chooseVideoSize(Size[] choices) {
        for (Size size : choices) {
            if (size.getWidth() == VIDEO_WIDTH && size.getHeight() == VIDEO_HEIGHT) {
                return size;
            }
        }
        for (Size size : choices) {
            if (size.getWidth() == size.getHeight() * 4 / 3 && size.getWidth() <= 720) {
                return size;
            }
        }
        return choices[choices.length - 1];
    }

    /** Bit rate for the chosen frame size */
    @TargetApi(21)
    public static int videoBitRate(Size size) {
        if (size.getWidth() == VIDEO_WIDTH && size.getHeight() == VIDEO_HEIGHT) {
            return VIDEO_BIT_RATE;
        }
        return OLD_BIT_RATE;
    }

//    public static boolean shouldShowRequestPermissionRationale(Activity parentActivity, String[] permissions) {
//        for (String permission : permissions) {
//            if (parentActivity.shouldShowRequestPermissionRationale(permission)) {
//                return true;
//            }
//        }
//        return false;
//    }

    public static boolean hasPermissionsGranted(Activity context, String[]permissions) {
        for (String permission : permissions) {
//            if (ActivityCompat.checkSelfPermission(context, permission)
//                    != PackageManager.PERMISSION_GRANTED) {
//                return false;
//            }
        }
        return true;
    }

    public static int getOrientation(int rotation, boolean upsideDown) {
        if (upsideDown) {
            switch (rotation) {
                case Surface.ROTATION_0: return 270;
                case Surface.ROTATION_90: return 180;
                case Surface.ROTATION_180: return 90;
                case Surface.ROTATION_270: return 0;
            }
        } else {
            switch (rotation) {
                case Surface.ROTATION_0: return 90;
                case Surface.ROTATION_90: return 0;
                case Surface.ROTATION_180: return 270;
                case Surface.ROTATION_270: return 180;
            }
        }


        return 0;
    }
}