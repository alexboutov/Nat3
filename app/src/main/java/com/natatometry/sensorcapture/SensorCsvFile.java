package com.natatometry.sensorcapture;

import android.bluetooth.BluetoothAdapter;

import com.natatometry.BuildConfig;

import org.apache.log4j.Logger;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * The sensor .csv of one recording, written while the recording runs (plan of 2026-12-09).
 *
 * The lines go through a buffer of 64 KB into "<name>.csv.part". close() renames it to
 * "<name>.csv", so the .csv exists only when it is complete. If the app or the watch stops
 * during a recording, the rows written up to a few seconds before the stop stay in the .part file.
 *
 * Line 1: <yyyy-MM-dd HH:mm:ss.SSS>,<H|W|->,<Bluetooth name>,heading=<n>,version=<versionName>
 *   date and time on the device's clock at which the timestamp column begins to count;
 *   H for a Bluetooth name ending in 3644, W for one ending in 7359 (the two watches fixed in
 *   Nat3-Video's SensorDeviceList), otherwise "-".
 * Line 2: SensorCsvRow.COLUMNS. Then one line per row.
 * Nat3-Video skips lines 1 and 2: their first field is not a number.
 */
public class SensorCsvFile {
    private static final Logger sLog = Logger.getLogger(SensorCsvFile.class);
    private static final int BUFFER_CHARS = 64 * 1024;
    private static final String PART_SUFFIX = ".part";

    /** The .part file being written by the recording in progress; null when none. */
    private static volatile String sActivePartPath;

    private final String mFinalPath;
    private final String mPartPath;
    private BufferedWriter mWriter;
    private boolean mWriteErrorLogged;

    /** finalPath: the full path of the .csv, as Nat3-Video asked for it. */
    public SensorCsvFile(String finalPath) {
        mFinalPath = finalPath;
        mPartPath = finalPath + PART_SUFFIX;
    }

    /** The full path of the .part file a recording is writing now, or null. Used by DirectoryDelete. */
    public static String activePartPath() {
        return sActivePartPath;
    }

    /** Creates the .part file and writes lines 1 and 2. Returns false if it cannot be created. */
    public synchronized boolean open(long startMillis, int heading) {
        try {
            mWriter = new BufferedWriter(new FileWriter(new File(mPartPath)), BUFFER_CHARS);
            sActivePartPath = mPartPath;
            mWriter.write(firstLine(startMillis, heading));
            mWriter.write('\n');
            mWriter.write(SensorCsvRow.COLUMNS);
            mWriter.write('\n');
            sLog.info("Sensor file opened: " + mPartPath);
            return true;
        } catch (IOException e) {
            sLog.error("Sensor file could not be created: " + mPartPath, e);
            mWriter = null;
            return false;
        }
    }

    /** Writes one row and its line end. Rows after close() or after a failed open() are dropped. */
    public synchronized void writeLine(CharSequence row) {
        if (mWriter == null) return;
        try {
            mWriter.append(row);
            mWriter.write('\n');
        } catch (IOException e) {
            if (!mWriteErrorLogged) {
                sLog.error("Sensor file write failed: " + mPartPath, e);
                mWriteErrorLogged = true;
            }
        }
    }

    /** Writes what is left in the buffer, closes the file and renames it to the .csv. */
    public synchronized boolean close() {
        if (mWriter == null) return false;
        boolean ok = true;
        try {
            mWriter.close();
        } catch (IOException e) {
            sLog.error("Sensor file close failed: " + mPartPath, e);
            ok = false;
        }
        mWriter = null;
        if (mPartPath.equals(sActivePartPath)) sActivePartPath = null;

        File part = new File(mPartPath);
        File done = new File(mFinalPath);
        if (done.exists() && !done.delete()) {
            sLog.error("Old sensor file could not be deleted: " + mFinalPath);
        }
        if (!part.renameTo(done)) {
            sLog.error("Sensor file could not be renamed: " + mPartPath);
            return false;
        }
        sLog.info("Sensor file closed: " + mFinalPath + ", " + done.length() + " bytes");
        return ok;
    }

    /** Line 1 of the file. */
    static String firstLine(long startMillis, int heading) {
        String start = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(new Date(startMillis));
        String name = bluetoothName();
        return start + "," + watchLetter(name) + "," + name
                + ",heading=" + heading + ",version=" + BuildConfig.VERSION_NAME;
    }

    static String watchLetter(String btName) {
        if (btName.endsWith("3644")) return "H";
        if (btName.endsWith("7359")) return "W";
        return "-";
    }

    /** The device's Bluetooth name without commas; "-" if it cannot be read. */
    static String bluetoothName() {
        try {
            BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
            String name = (adapter != null) ? adapter.getName() : null;
            if (name == null || name.trim().isEmpty()) return "-";
            return name.trim().replace(',', ' ');
        } catch (SecurityException e) {
            sLog.warn("Bluetooth name not readable: " + e.getMessage());
            return "-";
        }
    }
}
