package com.natatometry;

import android.content.Context;
import android.graphics.PixelFormat;
import android.os.Build;
import android.provider.Settings;
import android.util.Log;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;

/**
 * The lock of a recording as a window of its own: invisible, as large as the display, on top
 * of every app. It swallows every touch and every key that reaches it (MAP, TOOL), whatever is
 * underneath: Nat-Watch's own screen, the watch face or another app. It also holds the
 * display on.
 *
 * It does not belong to a screen, so it stays in place when the watch puts something else in
 * front. Android shows a window of this kind ("application overlay") above all activity
 * windows and below critical system windows. The power button reaches no window.
 *
 * Needs the permission "display over other apps", given once per watch from the laptop:
 *   adb shell appops set com.natatometry.natatometryapp.watch SYSTEM_ALERT_WINDOW allow
 * Without it show() returns false and no window is put up.
 *
 * Ported from HelloWatch (SwimLockWindow.kt, commit 61b5b6a). Main thread only.
 */
public class SwimLockWindow {

    private static final String TAG = "SwimLockWindow";

    private final Context context;
    private final WindowManager windowManager;

    /** The view that is up, or null. */
    private View view;

    public SwimLockWindow(Context context) {
        this.context = context;
        this.windowManager = (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
    }

    /** True if this watch lets the app put the window up. */
    public boolean isAllowed() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && Settings.canDrawOverlays(context);
    }

    /** Puts the window up. Returns true if it is in place afterwards. */
    @SuppressWarnings("deprecation") // FLAG_LAYOUT_IN_SCREEN: the window covers the whole display.
    public boolean show() {
        if (view != null) return true;
        if (windowManager == null) return false;
        if (!isAllowed()) {
            Log.w(TAG, "No permission to display over other apps: lock window not put up");
            return false;
        }
        // FLAG_NOT_FOCUSABLE is left out on purpose: the window takes the key focus, so MAP
        // and TOOL come here. FLAG_ALT_FOCUSABLE_IM: no keyboard stands between the keys and
        // this window.
        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM,
                PixelFormat.TRANSLUCENT);
        params.setTitle("Nat-Watch swim lock");
        View newView = new SwallowingView(context);
        try {
            windowManager.addView(newView, params);
            view = newView;
            return true;
        } catch (RuntimeException e) {
            // Refused by the system: the recording goes on with the lock of the screen alone.
            Log.e(TAG, "Lock window refused", e);
            return false;
        }
    }

    /** Takes the window down. Does nothing if it is not up. */
    public void hide() {
        View oldView = view;
        if (oldView == null) return;
        view = null;
        try {
            windowManager.removeView(oldView);
        } catch (RuntimeException e) {
            Log.e(TAG, "Lock window could not be removed", e);
        }
    }

    /** Draws nothing and lets nothing through. */
    private static class SwallowingView extends View {
        SwallowingView(Context context) {
            super(context);
        }

        @Override
        public boolean dispatchTouchEvent(MotionEvent event) {
            return true;
        }

        @Override
        public boolean dispatchKeyEvent(KeyEvent event) {
            return true;
        }
    }
}
