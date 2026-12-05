package com.natatometry;

import android.content.Context;
import android.content.Intent;
import android.hardware.display.DisplayManager;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.util.Log;
import android.view.Display;

import java.util.Locale;

/**
 * Keeps a timed recording uninterrupted from its start to the end of its duration: the lock
 * window (SwimLockWindow) is up for the whole recording; if the watch leaves the awake state
 * (display not on, or not interactive) it is woken at once; if Nat3-Watch's screen is not in
 * front it is brought back; every time the watch is found "away" is counted and timed.
 * The state is checked every CHECK_MS and at every change of the display.
 * Ported from HelloWatch (SwimGuard.kt, commit 61b5b6a). Main thread only.
 */
public class SwimGuard {

    private static final String TAG = "SwimGuard";
    private static final long CHECK_MS = 250L;
    /** The watch is not woken twice within this time; a wake-up without effect is repeated after it. */
    private static final long WAKE_UP_AGAIN_MS = 500L;
    /** A return to the front that had no effect is asked again after this long. */
    private static final long RETURN_AGAIN_MS = 1000L;
    /** The wake-up holds the display on this long, or until the screen is in front again. */
    private static final long WAKE_HOLD_MS = 10000L;
    /** The guard ends itself this long after the duration if nothing else has ended it. */
    private static final long END_MARGIN_MS = 2000L;

    /** True while a recording is locked. Read by the screen, which then swallows touch and keys. */
    public static volatile boolean locked = false;
    /** True while the screen is in front (between its onResume and onPause). Set by the screen. */
    public static volatile boolean screenInFront = false;

    private final Context context;
    private final Class<?> screenClass;
    private final DisplayManager displayManager;
    private final PowerManager powerManager;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final SwimLockWindow lockWindow;
    private final PowerManager.WakeLock wakeUpLock;

    private boolean active = false, lockWasFull = false;
    private int awayCount = 0;
    private long awayTotalMs = 0L, awayMaxMs = 0L;
    /** SystemClock.elapsedRealtime() at which the watch was found away; -1 while it is not away. */
    private long awaySinceMs = -1L;
    private long lastWakeUpMs = -WAKE_UP_AGAIN_MS, lastReturnMs = -RETURN_AGAIN_MS;

    private final DisplayManager.DisplayListener displayListener = new DisplayManager.DisplayListener() {
        @Override public void onDisplayAdded(int displayId) { }
        @Override public void onDisplayRemoved(int displayId) { }
        @Override public void onDisplayChanged(int displayId) {
            if (displayId == Display.DEFAULT_DISPLAY) check();
        }
    };

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            check();
            if (active) handler.postDelayed(this, CHECK_MS);
        }
    };

    private final Runnable ownEnd = new Runnable() {
        @Override public void run() {
            if (active) {
                Log.w(TAG, "Not ended by the screen: ending " + END_MARGIN_MS + " ms after the duration");
                stop();
            }
        }
    };

    /** screenClass: the activity that is brought back to the front. */
    @SuppressWarnings("deprecation") // On Android 9: how the display is turned on from outside a screen.
    public SwimGuard(Context context, Class<?> screenClass) {
        this.context = context.getApplicationContext();
        this.screenClass = screenClass;
        this.displayManager = (DisplayManager) this.context.getSystemService(Context.DISPLAY_SERVICE);
        this.powerManager = (PowerManager) this.context.getSystemService(Context.POWER_SERVICE);
        this.lockWindow = new SwimLockWindow(this.context);
        this.wakeUpLock = powerManager == null ? null : powerManager.newWakeLock(
                PowerManager.SCREEN_BRIGHT_WAKE_LOCK | PowerManager.ACQUIRE_CAUSES_WAKEUP,
                "Nat3Watch:SwimGuardWakeUp");
        if (wakeUpLock != null) wakeUpLock.setReferenceCounted(false);
    }

    /** True if this watch allows the lock window (permission "display over other apps"). */
    public boolean canLockFully() {
        return lockWindow.isAllowed();
    }

    /** Start of a recording that lasts durationMs. */
    public void start(long durationMs) {
        if (active) stop();
        active = true;
        awayCount = 0; awayTotalMs = 0L; awayMaxMs = 0L; awaySinceMs = -1L;
        lastWakeUpMs = -WAKE_UP_AGAIN_MS; lastReturnMs = -RETURN_AGAIN_MS;
        locked = true;
        lockWasFull = lockWindow.show();
        if (displayManager != null) displayManager.registerDisplayListener(displayListener, handler);
        handler.postDelayed(tick, CHECK_MS);
        handler.postDelayed(ownEnd, durationMs + END_MARGIN_MS);
        Log.i(TAG, "Start: " + durationMs + " ms, lock=" + (lockWasFull ? "full" : "screen"));
        check();
    }

    /** End of the recording. The counts stay readable until the next start. */
    public void stop() {
        if (!active) return;
        active = false;
        handler.removeCallbacks(tick);
        handler.removeCallbacks(ownEnd);
        if (displayManager != null) displayManager.unregisterDisplayListener(displayListener);
        if (awaySinceMs >= 0) closeAway(SystemClock.elapsedRealtime());
        if (wakeUpLock != null && wakeUpLock.isHeld()) wakeUpLock.release();
        lockWindow.hide();
        locked = false;
        Log.i(TAG, "End: " + summary());
    }

    /** The counts of the last recording, for the watch's log and screen. Call after stop. */
    public String summary() {
        return "away=" + awayCount + ",awaysec=" + seconds(awayTotalMs)
                + ",awaymax=" + seconds(awayMaxMs) + ",lock=" + (lockWasFull ? "full" : "screen");
    }

    private void check() {
        if (!active) return;
        try {
            long now = SystemClock.elapsedRealtime();
            boolean awake = isAwake();
            boolean inFront = screenInFront;
            if (awake && inFront) {
                if (awaySinceMs >= 0) closeAway(now);
                return;
            }
            if (awaySinceMs < 0) {
                awaySinceMs = now;
                awayCount++;
                Log.i(TAG, "Away #" + awayCount + ": awake=" + awake + ", screen in front=" + inFront);
            }
            if (!awake) wakeUp(now);
            if (!inFront) bringToFront(now);
        } catch (RuntimeException e) {
            // Whatever the watch refuses here must not take the recording down.
            Log.e(TAG, "Check failed", e);
        }
    }

    private boolean isAwake() {
        Display display = displayManager == null ? null
                : displayManager.getDisplay(Display.DEFAULT_DISPLAY);
        boolean displayOn = display == null || display.getState() == Display.STATE_ON;
        return displayOn && (powerManager == null || powerManager.isInteractive());
    }

    private void closeAway(long now) {
        long lastedMs = now - awaySinceMs;
        awaySinceMs = -1L;
        awayTotalMs += lastedMs;
        awayMaxMs = Math.max(awayMaxMs, lastedMs);
        if (wakeUpLock != null && wakeUpLock.isHeld()) wakeUpLock.release();
        Log.i(TAG, "Back after " + lastedMs + " ms");
    }

    private void wakeUp(long now) {
        if (now - lastWakeUpMs < WAKE_UP_AGAIN_MS) return;
        lastWakeUpMs = now;
        if (wakeUpLock == null) return;
        // The display is turned on at the moment the lock is acquired, so it must not be held.
        if (wakeUpLock.isHeld()) wakeUpLock.release();
        wakeUpLock.acquire(WAKE_HOLD_MS);
    }

    private void bringToFront(long now) {
        if (now - lastReturnMs < RETURN_AGAIN_MS) return;
        lastReturnMs = now;
        // "New task" is required from outside a screen. With "single top" the screen that
        // exists is brought forward and no second copy of it is made.
        Intent intent = new Intent(context, screenClass)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        try {
            context.startActivity(intent);
        } catch (RuntimeException e) {
            Log.e(TAG, "The screen could not be brought to the front", e);
        }
    }

    private static String seconds(long ms) {
        return String.format(Locale.US, "%.1f", ms / 1000.0);
    }
}
