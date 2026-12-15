package com.natatometry;

import android.os.Handler;
import android.os.Looper;

import org.apache.log4j.Logger;

import java.io.File;
import java.io.IOException;

/**
 * Video phone: playback of (H+W)/2, the approximate projection of pair of sensors onto pelvis
 * middle point (asked by Alex on 2026-12-15). Offered in the playback choice when both
 * <root>_H.csv and <root>_W.csv are on the phone.
 *
 * PairSeries makes the rows into <root>_HW.csv, next to the watches' files. The file is written
 * as <root>_HW.csv.part and renamed when complete; it is made again when H's or W's file is newer
 * than it. Line 1: "(H+W)/2,<root>_H.csv,<root>_W.csv,version=<versionName>"; line 2: the names
 * of the six fields; playback skips both. Playback keeps its settings (start, stop, sync offset)
 * for <root>_HW as for a watch's file; Delete of the recording deletes the file, its export and
 * those settings.
 */
public final class PairAverage {
    /** The item of the playback choice. */
    public static final String LABEL = "(H+W)/2";

    private static final Logger sLog = Logger.getLogger(PairAverage.class);

    /** Called on the main thread: the name of the (H+W)/2 file, or null and the reason. */
    public interface Done {
        void made(String csv, String error);
    }

    private PairAverage() { }

    /** "<root>_HW.csv" */
    public static String name(String root) {
        return root + "_HW.csv";
    }

    /** Both watches' files of the recording are on the phone. */
    public static boolean possible(String root) {
        return watchFile(root, "H").exists() && watchFile(root, "W").exists();
    }

    /** The (H+W)/2 file is on the phone and not older than either watch's file. */
    public static boolean upToDate(String root) {
        File out = new File(Constants.DATA_DIR + "/" + name(root));
        return out.exists() && out.lastModified() >= watchFile(root, "H").lastModified()
                && out.lastModified() >= watchFile(root, "W").lastModified();
    }

    /** Makes the file unless it is up to date, on a thread of its own (a 30-minute recording takes seconds). */
    public static void make(final String root, final Done done) {
        final Handler main = new Handler(Looper.getMainLooper());
        new Thread(new Runnable() {
            @Override
            public void run() {
                String csv = null;
                String error = null;
                try {
                    if (!upToDate(root)) write(root);
                    csv = name(root);
                } catch (Exception e) {
                    sLog.error(LABEL + " of " + root + " not made: ", e);
                    error = (e.getMessage() != null) ? e.getMessage() : e.toString();
                }
                final String made = csv, reason = error;
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        done.made(made, reason);
                    }
                });
            }
        }, "PairAverage").start();
    }

    /** Deletes the (H+W)/2 file of a recording, its export and its playback settings. */
    public static void delete(String root) {
        String base = Constants.DATA_DIR + "/" + root + "_HW";
        new File(base + ".csv").delete();
        new File(base + ".csv.part").delete();
        new File(base + "_exp.csv").delete();
        new SwimSession(base + ".csv").delete();
    }

    private static File watchFile(String root, String letter) {
        return new File(Constants.DATA_DIR + "/" + root + "_" + letter + ".csv");
    }

    private static void write(String root) throws IOException {
        File done = new File(Constants.DATA_DIR + "/" + name(root));
        File part = new File(done.getPath() + ".part");
        String line1 = LABEL + "," + root + "_H.csv," + root + "_W.csv,version=" + BuildConfig.VERSION_NAME;
        int[] counts = PairSeries.writeMean(watchFile(root, "H"), watchFile(root, "W"), part, line1);
        if (counts[2] == 0) {
            part.delete();
            throw new IOException("H and W have no time in common");
        }
        if (done.exists() && !done.delete())
            throw new IOException("the old " + done.getName() + " could not be deleted");
        if (!part.renameTo(done))
            throw new IOException(part.getName() + " could not be renamed");
        sLog.info(LABEL + " of " + root + ": rows of H " + counts[0] + ", of W " + counts[1] + ", written " + counts[2]);
    }
}
