package com.natatometry;

import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Video phone: the record of the watch files a recording is to have (KARP-Video list colors,
 * plan of 2026-12-14). For every watch sent START_SENSORS_CMD: its letter, the time of the start
 * (phone clock), the duration (0 = MANUAL) and whether its data collection has ended.
 * Kept in the phone's preferences by recording root. A recording made before this build has none.
 */
public final class RecordingManifest {

    private static final String PREFS = "com.natatometry.recordings";
    private static final String LETTERS = ".letters";     // <root>.letters = "H,W"
    private static final String START = ".start";         // <root>.<letter>.start: ms, phone clock
    private static final String DURATION = ".duration";   // <root>.<letter>.duration: ms, 0 = MANUAL
    private static final String ENDED = ".ended";         // <root>.<letter>.ended
    private static final String LATEST = "latest.";       // latest.<letter>: root of the latest start of that watch

    private RecordingManifest() { }

    private static SharedPreferences prefs() {
        return BaseApp.getContext().getSharedPreferences(PREFS, 0);
    }

    /** "261214_103919.mp4" gives "261214_103919". */
    public static String rootOf(String fileName) {
        int slash = fileName.lastIndexOf('/');
        String name = (slash >= 0) ? fileName.substring(slash + 1) : fileName;
        int dot = name.lastIndexOf('.');
        return (dot > 0) ? name.substring(0, dot) : name;
    }

    /** At START_SENSORS_CMD to the watch with this letter. */
    public static void begin(String root, String letter, int durationMs) {
        List<String> letters = letters(root);
        if (!letters.contains(letter))
            letters.add(letter);
        prefs().edit()
                .putString(root + LETTERS, join(letters))
                .putLong(key(root, letter, START), System.currentTimeMillis())
                .putInt(key(root, letter, DURATION), durationMs)
                .putBoolean(key(root, letter, ENDED), false)
                .putString(LATEST + letter, root)
                .commit();
    }

    /** Letters of the watches sent the start; empty for a recording made before this build. */
    public static List<String> letters(String root) {
        List<String> list = new ArrayList<String>();
        for (String l : prefs().getString(root + LETTERS, "").split(","))
            if (!l.isEmpty())
                list.add(l);
        return list;
    }

    public static long startMs(String root, String letter) {
        return prefs().getLong(key(root, letter, START), 0L);
    }

    public static int durationMs(String root, String letter) {
        return prefs().getInt(key(root, letter, DURATION), 0);
    }

    public static boolean isEnded(String root, String letter) {
        return prefs().getBoolean(key(root, letter, ENDED), false);
    }

    /** Root of the latest recording started with this watch; null if none. */
    public static String latestRoot(String letter) {
        return prefs().getString(LATEST + letter, null);
    }

    /** Records that this watch's data collection for this recording has ended. Returns true if that is new. */
    public static boolean markEnded(String root, String letter) {
        if (root == null || isEnded(root, letter) || !letters(root).contains(letter))
            return false;
        prefs().edit().putBoolean(key(root, letter, ENDED), true).apply();
        return true;
    }

    /**
     * An answer of the watch when the connection is established: SENSOR_FILE_READY (its MANUAL
     * recording was ended) or NO_SENSOR_CAPTURE (no data collection in progress) ends the latest
     * recording started with that watch. Returns true if that changed the record.
     */
    public static boolean onWatchAnswer(String letter, String msg) {
        String cmd = msg.split(":")[0];
        if (cmd.equals(Constants.SENSOR_FILE_READY) || cmd.equals(Constants.NO_SENSOR_CAPTURE))
            return markEnded(latestRoot(letter), letter);
        return false;
    }

    /** Removes the record of one recording (Delete of that recording). */
    public static void delete(String root) {
        SharedPreferences p = prefs();
        SharedPreferences.Editor e = p.edit();
        for (Map.Entry<String, ?> entry : p.getAll().entrySet()) {
            String k = entry.getKey();
            if (k.startsWith(root + ".") || (k.startsWith(LATEST) && root.equals(entry.getValue())))
                e.remove(k);
        }
        e.apply();
    }

    /** Removes every record (Delete All on the phone). */
    public static void deleteAll() {
        prefs().edit().clear().apply();
    }

    private static String key(String root, String letter, String field) {
        return root + "." + letter + field;
    }

    private static String join(List<String> list) {
        StringBuilder sb = new StringBuilder();
        for (String s : list) {
            if (sb.length() > 0)
                sb.append(',');
            sb.append(s);
        }
        return sb.toString();
    }
}
