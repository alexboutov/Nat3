package com.natatometry.sensorcapture;

/**
 * The fields added to each row of the sensor .csv (plan of 2026-12-09), after the six fields
 * timestamp, duration, heading, pitch, roll, P, which NataDataCollectService writes as before.
 *
 * Added fields, in this order:
 *   ax, ay, az      the row's linear-acceleration reading, watch axes, m/s^2, 2 decimals
 *   gvx, gvy, gvz   the latest gravity reading, watch axes, m/s^2, 3 decimals
 *   gx, gy, gz      the latest gyroscope reading, rad/s, 4 decimals
 *   press           the latest pressure reading, hPa, 2 decimals
 *   dtgv, dtg, dtpress  time stamp of the row's linear-acceleration reading minus the time stamp
 *                   of the gravity, gyroscope, pressure reading written in the row, ms, 1 decimal
 *
 * No field is ever empty: Nat3-Video counts a row with empty last fields as 9 fields and reads
 * it in the old 9-field form. Until a sensor has delivered its first reading its values are
 * written as 0 and its dt as -1.0.
 *
 * All methods are called from the sensor listener's one thread; no locking.
 */
public class SensorCsvRow {

    /** Line of names of the .csv (line 2 of the file). */
    public static final String COLUMNS =
            "timestamp,duration,heading,pitch,roll,P,"
            + "ax,ay,az,gvx,gvy,gvz,gx,gy,gz,press,dtgv,dtg,dtpress";

    /** Value of a dt field while that sensor has not delivered a reading yet. */
    private static final double NO_READING_DT_MS = -1.0;

    private final float[] gravity = new float[3];
    private final float[] gyro = new float[3];
    private float pressure;

    private long gravityNs;
    private long gyroNs;
    private long pressureNs;

    private boolean hasGravity;
    private boolean hasGyro;
    private boolean hasPressure;

    /** Call at the start of every recording. */
    public void reset() {
        gravity[0] = gravity[1] = gravity[2] = 0f;
        gyro[0] = gyro[1] = gyro[2] = 0f;
        pressure = 0f;
        gravityNs = gyroNs = pressureNs = 0L;
        hasGravity = hasGyro = hasPressure = false;
    }

    /** values: SensorEvent.values of TYPE_GRAVITY; sensorNs: SensorEvent.timestamp. */
    public void onGravity(float[] values, long sensorNs) {
        System.arraycopy(values, 0, gravity, 0, 3);
        gravityNs = sensorNs;
        hasGravity = true;
    }

    /** values: SensorEvent.values of TYPE_GYROSCOPE; sensorNs: SensorEvent.timestamp. */
    public void onGyro(float[] values, long sensorNs) {
        System.arraycopy(values, 0, gyro, 0, 3);
        gyroNs = sensorNs;
        hasGyro = true;
    }

    /** hPa: SensorEvent.values[0] of TYPE_PRESSURE; sensorNs: SensorEvent.timestamp. */
    public void onPressure(float hPa, long sensorNs) {
        pressure = hPa;
        pressureNs = sensorNs;
        hasPressure = true;
    }

    /**
     * Appends the 13 added fields, each preceded by a comma, to a row that holds the six
     * present fields. No line end is appended.
     * acc: SensorEvent.values of the row's TYPE_LINEAR_ACCELERATION reading;
     * accNs: its SensorEvent.timestamp.
     */
    public StringBuilder appendTo(StringBuilder row, float[] acc, long accNs) {
        for (int i = 0; i < 3; i++) fixed(row.append(','), acc[i], 2);
        for (int i = 0; i < 3; i++) fixed(row.append(','), gravity[i], 3);
        for (int i = 0; i < 3; i++) fixed(row.append(','), gyro[i], 4);
        fixed(row.append(','), pressure, 2);
        fixed(row.append(','), dtMs(hasGravity, accNs, gravityNs), 1);
        fixed(row.append(','), dtMs(hasGyro, accNs, gyroNs), 1);
        fixed(row.append(','), dtMs(hasPressure, accNs, pressureNs), 1);
        return row;
    }

    private static double dtMs(boolean has, long accNs, long otherNs) {
        return has ? (accNs - otherNs) / 1_000_000.0 : NO_READING_DT_MS;
    }

    /**
     * Appends value rounded half away from zero to the given number of decimals, as
     * String.format("%.Nf") does, without its cost at 100 rows a second; a value that
     * rounds to zero is written without a sign (0.00, not -0.00). Method of HelloWatch's
     * SwimRow.fixed (commit 61b5b6a).
     */
    static StringBuilder fixed(StringBuilder sb, double value, int decimals) {
        if (Double.isNaN(value) || Double.isInfinite(value)) return sb.append(value);
        long scale = 1L;
        for (int i = 0; i < decimals; i++) scale *= 10L;
        long magnitude = Math.round((value < 0 ? -value : value) * scale);
        if (value < 0 && magnitude != 0L) sb.append('-');
        sb.append(magnitude / scale);
        if (decimals > 0) {
            sb.append('.');
            String fraction = Long.toString(magnitude % scale);
            for (int i = fraction.length(); i < decimals; i++) sb.append('0');
            sb.append(fraction);
        }
        return sb;
    }
}
