package com.natatometry;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import org.apache.log4j.Logger;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Video phone: retrieves the sensor files of one recording, one after another, each from its
 * own watch (two watches in one recording, plan of 2026-12-09). For every available watch whose
 * file <root>_<letter>.csv is not on the phone, the file is asked for; a watch that answers that
 * it has no such file is skipped. The transfer of one file is the one MainActivity did before:
 * READ_FILE_ACK:<length>, then the bytes, only the announced length written.
 * MainActivity hands every message and every data block of a place to handleMsg / handleData,
 * and calls linkEnded when a place's link ends. The file arrives in <file>.part and is renamed
 * when complete; a transfer with no answer or data for 10 s is ended (transfer fix, 2026-12-09).
 */
public class SensorFileQueue {

    /** Called on the thread that delivered the message or the data block. */
    public interface Callback {
        void onProgress(String fileName, int bytes, int length);
        void onSkipped(String fileName, String reason);
        void onFinished(String root);
    }

    /** Letters a file of a recording can carry, in the order they are offered for playback. */
    public static final String[] LETTERS = {"H", "W", "1", "2"};

    private final Logger mLog = Logger.getLogger(SensorFileQueue.class);
    private final SensorLinks mLinks;
    private final List<Integer> mPlaces = new ArrayList<Integer>();
    private final List<String> mNames = new ArrayList<String>();
    private Callback mCallback;
    private String mRoot;

    private int mPlace = -1;          // place of the transfer in progress, -1 if none
    private String mFileName;
    private int mLength;
    private int mBytes;
    private FileOutputStream mOut;
    private static final long STALL_MS = 10000L;
    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private long mLastActivityMs;
    private final Runnable mWatchdog = new Runnable() { @Override public void run() { checkStalled(); } };

    public SensorFileQueue(SensorLinks links) { mLinks = links; }

    /** The sensor files of a recording that are on the phone, in the order of LETTERS; old <root>.csv last. */
    public static List<String> filesOnPhone(String root) {
        List<String> files = new ArrayList<String>();
        for (String l : LETTERS) {
            String name = root + "_" + l + ".csv";
            if (new File(Constants.DATA_DIR + "/" + name).exists()) files.add(name);
        }
        if (new File(Constants.DATA_DIR + "/" + root + ".csv").exists()) files.add(root + ".csv");
        return files;
    }

    /** Starts the retrieval for a recording. Returns false if nothing is to be retrieved. */
    public synchronized boolean start(String root, Callback callback) {
        if (isBusy()) return false;
        mRoot = root;
        mCallback = callback;
        mPlaces.clear();
        mNames.clear();
        for (int p = 0; p < SensorLinks.PLACES; p++) {
            if (!mLinks.isAvailable(p) || mLinks.isRecording(p)) continue;
            String name = root + "_" + mLinks.letter(p) + ".csv";
            if (new File(Constants.DATA_DIR + "/" + name).exists()) continue;
            mPlaces.add(p);
            mNames.add(name);
        }
        if (mNames.isEmpty()) return false;
        next();
        return true;
    }

    public synchronized boolean isBusy() { return mPlace >= 0 || !mNames.isEmpty(); }

    /** A message of a place. Returns true if it belonged to the retrieval in progress. */
    public synchronized boolean handleMsg(int place, String message) {
        if (place != mPlace) return false;
        String[] parts = message.split(":");
        String cmd = parts[0];
        if (cmd.equals(Constants.READ_FILE_ACK) && parts.length > 1) {
            try {
                mLength = Integer.parseInt(parts[1].trim());
                mBytes = 0;
                mLastActivityMs = SystemClock.elapsedRealtime();
                mOut = new FileOutputStream(partFile());
                mLinks.stopHeartbeat(place);
                mLinks.pdc(place).setPeerCommMode(PeerDevComm.PdcMode.DATA_MODE);
                mLog.info("Retrieving " + mFileName + ": " + mLength + " bytes");
                if (mLength == 0) finishFile();
            } catch (Exception e) {
                mLog.error("Retrieving " + mFileName + ": ", e);
                skip("could not be written on the phone");
            }
            return true;
        }
        if (cmd.equals(Constants.READ_FILE_ERROR_NOT_EXIST)) { skip("not on the watch"); return true; }
        if (cmd.equals(Constants.READ_FILE_ERROR_BUSY)) { skip("watch busy"); return true; }
        return false;
    }

    /** A data block of a place. Returns true if it belonged to the retrieval in progress. */
    public synchronized boolean handleData(int place, byte[] data, int len) {
        if (place != mPlace || mOut == null) return false;
        try {
            // Only the announced length is written; bytes behind it (a heartbeat reply) are left out.
            mLastActivityMs = SystemClock.elapsedRealtime();
            int toWrite = Math.min(len, Math.max(mLength - mBytes, 0));
            mOut.write(data, 0, toWrite);
            mBytes += toWrite;
            if (mCallback != null) mCallback.onProgress(mFileName, mBytes, mLength);
            if (mBytes >= mLength) finishFile();
        } catch (Exception e) {
            mLog.error("Retrieving " + mFileName + ": ", e);
            backToMessages();
            skip("transfer failed");
        }
        return true;
    }

    /** The link of a place has ended: a transfer from it stops here. */
    public synchronized void linkEnded(int place) {
        if (place != mPlace) return;
        backToMessages();
        skip("transfer stopped, link ended");
    }

    private synchronized void checkStalled() {
        if (mPlace < 0) return;
        if (SystemClock.elapsedRealtime() - mLastActivityMs > STALL_MS) {
            backToMessages();
            skip("transfer stopped, nothing for 10 s");
        } else {
            mHandler.postDelayed(mWatchdog, 1000L);
        }
    }

    private File partFile() { return new File(Constants.DATA_DIR + "/" + mFileName + ".part"); }

    private void finishFile() {
        closeOut();
        File done = new File(Constants.DATA_DIR + "/" + mFileName);
        if (!partFile().renameTo(done)) mLog.error("Could not rename " + partFile());
        mLog.info("Retrieved " + mFileName + ": " + mBytes + " bytes");
        backToMessages();
        mPlace = -1;
        next();
    }

    private void skip(String reason) {
        mLog.info("Not retrieved: " + mFileName + ", " + reason);
        if (mCallback != null) mCallback.onSkipped(mFileName, reason);
        closeOut();
        partFile().delete();
        mPlace = -1;
        next();
    }

    private void backToMessages() {
        PeerDevComm pdc = mLinks.pdc(mPlace);
        if (pdc != null) pdc.setPeerCommMode(PeerDevComm.PdcMode.MSG_MODE);
        mLinks.startHeartbeat(mPlace);
    }

    private void closeOut() {
        try { if (mOut != null) mOut.close(); } catch (Exception ignored) { /* already closed */ }
        mOut = null;
    }

    private void next() {
        while (!mNames.isEmpty()) {
            int place = mPlaces.remove(0);
            String name = mNames.remove(0);
            PeerDevComm pdc = mLinks.pdc(place);
            if (pdc == null) continue;
            mPlace = place;
            mFileName = name;
            mLastActivityMs = SystemClock.elapsedRealtime();
            mHandler.removeCallbacks(mWatchdog);
            mHandler.postDelayed(mWatchdog, 1000L);
            pdc.sendMsg(Constants.RETRIEVE_SENSOR_FILE_CMD + ":" + name);
            return;
        }
        if (mCallback != null) mCallback.onFinished(mRoot);
    }
}
