package com.natatometry;

import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * The sensor devices (watches, sensor phone) that the video device can connect to: name and
 * Bluetooth address of each. Two watches are fixed in the code; every other device is added
 * after its first successful connection and stored in the app's settings on the phone.
 * Order of {@link #devices()}: the last connected device first, the others by name.
 */
public class SensorDeviceList {

    public static class Device {
        public final String name;
        public final String address;
        /** true: fixed in the code, cannot be deleted from the list. */
        public final boolean fixed;

        Device(String name, String address, boolean fixed) {
            this.name = name;
            this.address = address;
            this.fixed = fixed;
        }
    }

    /** Fixed in the code: name, Bluetooth address. */
    private static final String[][] FIXED = {
            {"WSD-F30 3644", "08:00:74:70:6F:91"},   // watchH
            {"WSD-F30 7359", "08:00:74:71:68:36"},   // watchW
    };

    private static final String PREF_STORED = "sensor_device_list";       // lines "ADDRESS<tab>NAME"
    private static final String PREF_LAST = "sensor_device_last_connected";
    private static final String UNNAMED = "SENSOR ";

    /** Name typed in "New address...", kept until that address has connected. */
    private static String sPendingAddress;
    private static String sPendingName;

    private final SharedPreferences mPrefs;

    public SensorDeviceList(SharedPreferences prefs) {
        mPrefs = prefs;
    }

    /** "08:00:74:70:6f:91 " becomes "08:00:74:70:6F:91". */
    public static String normalize(String address) {
        return address == null ? "" : address.trim().toUpperCase(Locale.US);
    }

    /** Six pairs of hexadecimal digits separated by ":". */
    public static boolean isValid(String address) {
        return normalize(address).matches("([0-9A-F]{2}:){5}[0-9A-F]{2}");
    }

    public String lastConnected() {
        return mPrefs.getString(PREF_LAST, "");
    }

    /** The last connected device first, the others by name. */
    public List<Device> devices() {
        List<Device> all = new ArrayList<>();
        for (String[] f : FIXED) {
            all.add(new Device(f[0], f[1], true));
        }
        all.addAll(stored());
        final String last = lastConnected();
        Collections.sort(all, new Comparator<Device>() {
            @Override
            public int compare(Device a, Device b) {
                boolean aLast = a.address.equals(last);
                boolean bLast = b.address.equals(last);
                if (aLast != bLast) return aLast ? -1 : 1;
                return a.name.compareToIgnoreCase(b.name);
            }
        });
        return all;
    }

    /** Remembers the name typed for a new address until that address has connected. */
    public void setPendingName(String address, String name) {
        sPendingAddress = normalize(address);
        sPendingName = name == null ? "" : name.trim();
    }

    /**
     * Call after a successful connection. Marks the device as the last connected one and adds
     * it to the list if it is new. Name of a new device: the typed name; if none, the name
     * the phone reports; if none, "SENSOR 1", "SENSOR 2", ...
     */
    public void connected(String address, String reportedName) {
        String addr = normalize(address);
        if (!isValid(addr)) return;
        SharedPreferences.Editor editor = mPrefs.edit();
        editor.putString(PREF_LAST, addr);
        if (find(addr) == null) {
            String name = addr.equals(sPendingAddress) ? sPendingName : "";
            if (name == null || name.isEmpty()) name = reportedName == null ? "" : reportedName.trim();
            if (name.isEmpty()) name = nextUnnamed();
            List<Device> stored = stored();
            stored.add(new Device(clean(name), addr, false));
            editor.putString(PREF_STORED, encode(stored));
        }
        editor.commit();
        sPendingAddress = null;
        sPendingName = null;
    }

    /** Deletes a stored device. Returns false for a device fixed in the code or not in the list. */
    public boolean delete(String address) {
        String addr = normalize(address);
        List<Device> stored = stored();
        for (int i = 0; i < stored.size(); i++) {
            if (stored.get(i).address.equals(addr)) {
                stored.remove(i);
                mPrefs.edit().putString(PREF_STORED, encode(stored)).commit();
                return true;
            }
        }
        return false;
    }

    private Device find(String addr) {
        for (Device d : devices()) {
            if (d.address.equals(addr)) return d;
        }
        return null;
    }

    private List<Device> stored() {
        List<Device> list = new ArrayList<>();
        for (String line : mPrefs.getString(PREF_STORED, "").split("\n")) {
            int tab = line.indexOf('\t');
            if (tab <= 0) continue;
            String addr = normalize(line.substring(0, tab));
            if (!isValid(addr) || isFixed(addr)) continue;
            list.add(new Device(line.substring(tab + 1), addr, false));
        }
        return list;
    }

    private static boolean isFixed(String addr) {
        for (String[] f : FIXED) {
            if (f[1].equals(addr)) return true;
        }
        return false;
    }

    private static String encode(List<Device> stored) {
        StringBuilder sb = new StringBuilder();
        for (Device d : stored) {
            sb.append(d.address).append('\t').append(d.name).append('\n');
        }
        return sb.toString();
    }

    private static String clean(String name) {
        return name.replace('\t', ' ').replace('\n', ' ').trim();
    }

    /** "SENSOR n" with n one above the highest n in use. */
    private String nextUnnamed() {
        int highest = 0;
        for (Device d : devices()) {
            if (!d.name.startsWith(UNNAMED)) continue;
            try {
                highest = Math.max(highest, Integer.parseInt(d.name.substring(UNNAMED.length()).trim()));
            } catch (NumberFormatException ignored) {
                // a name like "SENSOR phone": not numbered
            }
        }
        return UNNAMED + (highest + 1);
    }
}
