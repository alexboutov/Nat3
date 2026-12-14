package com.natatometry;

/**
 * The number of a build: <MAJOR>.<MINOR>.<PATCH> of app\version.properties at the time of the
 * build. A build's version name is this number, a hyphen and the flavor ("3.0.40-video",
 * "3.0.40-watch", "3.0.40-sensor"; app\build.gradle).
 */
public final class AppVersion {

    private AppVersion() {
    }

    /** The number of the build this code runs in, e.g. "3.0.40". */
    public static String own() {
        return number(BuildConfig.VERSION_NAME);
    }

    /** The number in a version name: "3.0.40" from "3.0.40-watch"; null for null or for no number. */
    public static String number(String versionName) {
        if (versionName == null) return null;
        int hyphen = versionName.indexOf('-');
        String number = ((hyphen < 0) ? versionName : versionName.substring(0, hyphen)).trim();
        return number.isEmpty() ? null : number;
    }
}
