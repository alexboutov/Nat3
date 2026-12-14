package com.natatometry;

import java.io.File;
import java.util.List;

/**
 * Video phone: the color of a recording's name in the KARP-Video list (plan of 2026-12-14).
 * The expected files of a recording are <root>_<letter>.csv for each watch sent the start
 * (RecordingManifest).
 *   PINK:   at least one watch is possibly collecting for the recording; the name cannot be tapped.
 *   GREEN:  every expected file is on the phone.
 *   YELLOW: at least one expected file is on the phone and at least one is not.
 *   RED:    no expected file is on the phone.
 * A recording made before this build has no record of its expected files: GREEN if a .csv of it
 * is on the phone, RED if none.
 */
public final class RecordingColor {

    public static final int GREEN = 0xFF008000;
    public static final int YELLOW = 0xFFB8A000;
    public static final int RED = 0xFFD00000;
    public static final int PINK = 0xFFFF69B4;

    /** Nat3-Watch ends a MANUAL recording at 30:00 (its TMAX_MS). */
    private static final long TMAX_MS = 30L * 60L * 1000L;
    /** Margin after the expected end of a collection of a watch out of reach. */
    private static final long END_MARGIN_MS = 5000L;

    private RecordingColor() { }

    /** The color of the recording with this root, at the time nowMs (phone clock). */
    public static int of(String root, SensorLinks links, long nowMs) {
        List<String> letters = RecordingManifest.letters(root);
        if (letters.isEmpty())
            return SensorFileQueue.filesOnPhone(root).isEmpty() ? RED : GREEN;
        int onPhone = 0;
        for (String letter : letters) {
            if (isOnPhone(root, letter))
                onPhone++;
            else if (possiblyCollecting(root, letter, links, nowMs))
                return PINK;
        }
        if (onPhone == letters.size())
            return GREEN;
        return (onPhone > 0) ? YELLOW : RED;
    }

    private static boolean isOnPhone(String root, String letter) {
        return new File(Constants.DATA_DIR + "/" + root + "_" + letter + ".csv").exists();
    }

    /**
     * The watch's file of this recording is not on the phone (checked by the caller) and its
     * collection has not ended. The collection has ended when:
     *  - a later recording was started with that watch; or
     *  - the watch is connected and its heartbeat answer says it is not recording; or
     *  - the watch is out of reach and start + duration (30:00 for MANUAL) + 5 s is past; or
     *  - the watch answered SENSOR_FILE_READY or NO_SENSOR_CAPTURE (RecordingManifest.onWatchAnswer).
     * Every end found here is recorded, so it holds when the watch is out of reach again.
     */
    static boolean possiblyCollecting(String root, String letter, SensorLinks links, long nowMs) {
        if (RecordingManifest.isEnded(root, letter))
            return false;
        boolean ended;
        int place = links.placeOfLetter(letter);
        if (!root.equals(RecordingManifest.latestRoot(letter))) {
            ended = true;
        } else if (place >= 0 && links.isAvailable(place)) {
            ended = !links.isRecording(place);
        } else {
            long d = RecordingManifest.durationMs(root, letter);
            long limit = (d <= 0 || d > TMAX_MS) ? TMAX_MS : d;
            ended = nowMs >= RecordingManifest.startMs(root, letter) + limit + END_MARGIN_MS;
        }
        if (ended)
            RecordingManifest.markEnded(root, letter);
        return !ended;
    }
}
