package com.natatometry;

import com.natatometry.sensorcapture.SensorCsvRow;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.util.Arrays;

/**
 * The (H+W)/2 rows of a recording for PairAverage (asked by Alex on 2026-12-15): the approximate
 * projection of pair of sensors onto pelvis middle point. Plain Java, no Android class.
 *
 * A watch's row is read as playback reads a Nat3-Watch file (NatatometrySensorDataFile.
 * parseSensorDataLine): a line whose first field is not a number is skipped (lines 1 and 2, the
 * "g," lines, the "end," line); fields 1 to 6 are timestamp, duration, heading, pitch, roll, P;
 * the row's time is the first row's timestamp, then the time before plus the row's duration.
 * Both files' times count from the start command each watch received; W's times are taken as
 * H's, with no shift.
 *
 * One row out for each row of H from W's first row to W's last: the row's time, H's duration,
 * then the mean of H and W of heading, pitch, roll and P. W's values are interpolated linearly to
 * the row's time between W's two rows around it. Angles are interpolated and averaged on the
 * short arc; for two angles less than 180 degrees apart that is (H+W)/2. Heading 0 to 360, pitch
 * and roll -180 to 180.
 */
final class PairSeries {
    static final int TIMESTAMP = 0, DURATION = 1, HEADING = 2, PITCH = 3, ROLL = 4, P = 5, FIELDS = 6;
    static final String COLUMNS = "timestamp,duration,heading,pitch,roll,P";

    int n;
    float[] t = new float[4096];
    float[] heading = new float[4096];
    float[] pitch = new float[4096];
    float[] roll = new float[4096];
    float[] p = new float[4096];
    /** The row at or before the time asked for last. */
    private int k;

    /** The time playback gives a row: the first row's timestamp, then the time before plus the row's duration. */
    static final class Clock {
        private float time;

        float next(float[] row) {
            time = (time == 0f) ? row[TIMESTAMP] : time + row[DURATION];
            return time;
        }
    }

    /**
     * Writes line1, the names and the (H+W)/2 rows of the files h and w to out.
     * Returns {rows of H, rows of W, rows written}. W's rows are held in memory, H's read one by one.
     */
    static int[] writeMean(File h, File w, File out, String line1) throws IOException {
        PairSeries ws = read(w);
        Clock clock = new Clock();
        float[] hv = new float[FIELDS], wv = new float[FIELDS], m = new float[FIELDS];
        int rowsH = 0, written = 0;
        StringBuilder sb = new StringBuilder(96);
        BufferedReader in = new BufferedReader(new FileReader(h));
        BufferedWriter bw = null;
        try {
            bw = new BufferedWriter(new FileWriter(out), 64 * 1024);
            bw.write(line1 + "\n" + COLUMNS + "\n");
            String line;
            while ((line = in.readLine()) != null) {
                if (!parse(line, hv)) continue;
                rowsH++;
                float time = clock.next(hv);
                if (!ws.valuesAt(time, wv)) continue;
                mean(hv, wv, m);
                sb.setLength(0);
                SensorCsvRow.fixed(sb, time, 6).append(',');
                SensorCsvRow.fixed(sb, hv[DURATION], 6).append(',');
                SensorCsvRow.fixed(sb, m[HEADING], 2).append(',');
                SensorCsvRow.fixed(sb, m[PITCH], 2).append(',');
                SensorCsvRow.fixed(sb, m[ROLL], 2).append(',');
                SensorCsvRow.fixed(sb, m[P], 6).append('\n');
                bw.append(sb);
                written++;
            }
        } finally {
            in.close();
            if (bw != null) bw.close();
        }
        return new int[]{rowsH, ws.n, written};
    }

    /** The rows of one watch's file with their times. */
    static PairSeries read(File file) throws IOException {
        PairSeries s = new PairSeries();
        Clock clock = new Clock();
        float[] row = new float[FIELDS];
        BufferedReader in = new BufferedReader(new FileReader(file));
        try {
            String line;
            while ((line = in.readLine()) != null) {
                if (parse(line, row)) s.add(clock.next(row), row);
            }
        } finally {
            in.close();
        }
        return s;
    }

    /** Fields 1 to 6 of a line into row; false for a line that playback skips. */
    static boolean parse(String line, float[] row) throws IOException {
        String[] f = line.split(",");
        try {
            row[TIMESTAMP] = Float.parseFloat(f[0]);
        } catch (NumberFormatException e) {
            return false;
        }
        if (f.length == 9 || f.length == 10)
            throw new IOException("a row of an older file form (" + f.length + " fields)");
        if (f.length < FIELDS) return false;
        try {
            for (int i = 1; i < FIELDS; i++) row[i] = Float.parseFloat(f[i]);
        } catch (NumberFormatException e) {
            return false;
        }
        return true;
    }

    private void add(float time, float[] row) {
        if (n == t.length) {
            t = Arrays.copyOf(t, 2 * n);
            heading = Arrays.copyOf(heading, 2 * n);
            pitch = Arrays.copyOf(pitch, 2 * n);
            roll = Arrays.copyOf(roll, 2 * n);
            p = Arrays.copyOf(p, 2 * n);
        }
        t[n] = time;
        heading[n] = row[HEADING];
        pitch[n] = row[PITCH];
        roll[n] = row[ROLL];
        p[n] = row[P];
        n++;
    }

    /** The values at a time into out; false before the first row or after the last. */
    boolean valuesAt(float time, float[] out) {
        if (n == 0 || time < t[0] || time > t[n - 1]) return false;
        if (time < t[k]) k = 0;
        while (k + 1 < n && t[k + 1] <= time) k++;
        int j = (k + 1 < n) ? k + 1 : k;
        float f = (t[j] > t[k]) ? (time - t[k]) / (t[j] - t[k]) : 0f;
        out[HEADING] = heading360(onArc(heading[k], heading[j], f));
        out[PITCH] = wrap180(onArc(pitch[k], pitch[j], f));
        out[ROLL] = wrap180(onArc(roll[k], roll[j], f));
        out[P] = p[k] + (p[j] - p[k]) * f;
        return true;
    }

    /** (H+W)/2 of heading, pitch and roll (on the short arc) and of P, into out. */
    static void mean(float[] h, float[] w, float[] out) {
        out[HEADING] = heading360(onArc(h[HEADING], w[HEADING], 0.5f));
        out[PITCH] = wrap180(onArc(h[PITCH], w[PITCH], 0.5f));
        out[ROLL] = wrap180(onArc(h[ROLL], w[ROLL], 0.5f));
        out[P] = (h[P] + w[P]) / 2f;
    }

    /** The angle a moved toward b by the fraction f of the short arc between them, degrees. */
    static float onArc(float a, float b, float f) {
        return a + wrap180(b - a) * f;
    }

    /** The same angle in (-180, 180]. */
    static float wrap180(float x) {
        float y = x % 360f;
        if (y > 180f) y -= 360f;
        else if (y <= -180f) y += 360f;
        return y;
    }

    /** The same angle in [0, 360). */
    static float heading360(float x) {
        float y = x % 360f;
        return (y < 0f) ? y + 360f : y;
    }
}
