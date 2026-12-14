package com.natatometry;

import android.content.Context;

/**
 * Video phone: the two places for a sensor watch, "sensor 1" and "sensor 2" (two watches in one
 * recording, plan of 2026-12-09). Each place is empty or holds one watch, with its own
 * PeerDevComm.instance(address). Events of a place reach the one Listener set here, with the
 * place's number (0 or 1), so the screen in front (MainActivity, VideoRecorderActivity) knows
 * which watch they come from.
 */
public class SensorLinks {

    public static final int PLACES = 2;

    /** Events of the watch in a place; place is 0 or 1. Called on the main thread. */
    public interface Listener {
        void onCommState(int place, PeerDevComm.PdcCommStatus status);
        void onDevState(int place, PeerDevComm.PdcDevStatus status);
        void onMsg(int place, String msg);
        void onData(int place, byte[] data, int len);
    }

    private static final SensorLinks sInstance = new SensorLinks();

    private final String[] mAddr = new String[PLACES];
    private final String[] mName = new String[PLACES];
    private final PeerDevComm[] mPdc = new PeerDevComm[PLACES];
    private Listener mListener;
    /** Places whose watch got RECORD_SENSORS_CMD for the recording about to start. */
    private final boolean[] mArmed = new boolean[PLACES];

    public static SensorLinks get() { return sInstance; }

    public void setListener(Listener listener) { mListener = listener; }

    /**
     * Connects the watch into its place if it holds one, else into the first free place.
     * Returns the place, or -1 if both places hold other watches.
     */
    public int connect(Context context, String address, String name) {
        int place = placeOf(address);
        if (place < 0) place = freePlace();
        if (place < 0) return -1;
        mName[place] = name;
        if (mPdc[place] == null) {
            mAddr[place] = address;
            final int p = place;
            PeerDevComm pdc = PeerDevComm.instance(address);
            // Application context: the receivers and the service binding outlive the screen.
            pdc.init(context.getApplicationContext(), new PeerDevComm.PeerConnStateListener() {
                @Override public void notifyCommStateChange(PeerDevComm.PdcCommStatus s) {
                    if (mListener != null) mListener.onCommState(p, s);
                }
            }, address);
            pdc.setMsgListener(new PeerDevComm.PeerMsgListener() {
                @Override public void receivePeerMsg(String msg) {
                    if (mListener != null) mListener.onMsg(p, msg);
                }
                @Override public void receivePeerData(byte[] data, int len) {
                    if (mListener != null) mListener.onData(p, data, len);
                }
            });
            mPdc[place] = pdc;
            startHeartbeat(place);
        }
        mPdc[place].reconnect();
        return place;
    }

    /** Ends the link in a place and empties the place. */
    public void end(int place) {
        PeerDevComm pdc = mPdc[place];
        mPdc[place] = null;
        mAddr[place] = null;
        mName[place] = null;
        if (pdc != null) pdc.release();
        if (mListener != null) mListener.onDevState(place, PeerDevComm.PdcDevStatus.DEV_NOT_AVAIL);
    }

    /** The heartbeat of a place: sends a request every 2 s and reports the watch's state. */
    public void startHeartbeat(final int place) {
        PeerDevComm pdc = mPdc[place];
        if (pdc == null) return;
        pdc.startHeartbeat(new PeerDevComm.PeerDevStateListener() {
            @Override public void notifyPeerDevStateChange(PeerDevComm.PdcDevStatus s) {
                if (mListener != null) mListener.onDevState(place, s);
            }
        });
    }

    public void stopHeartbeat(int place) {
        if (mPdc[place] != null) mPdc[place].stopHeartbeat();
    }

    public void startHeartbeats() { for (int i = 0; i < PLACES; i++) startHeartbeat(i); }

    public void stopHeartbeats() { for (int i = 0; i < PLACES; i++) stopHeartbeat(i); }

    public PeerDevComm pdc(int place) { return mPdc[place]; }

    public String address(int place) { return mAddr[place]; }

    public String name(int place) { return mName[place]; }

    public boolean isEmpty(int place) { return mPdc[place] == null; }

    /** The watch in a place reports itself available (green square). */
    public boolean isAvailable(int place) {
        PeerDevComm.PdcDevStatus s = (mPdc[place] != null) ? mPdc[place].getPeerDevStatus() : null;
        return s == PeerDevComm.PdcDevStatus.DEV_AVAIL_SENSOR_NOT_ACTIVE
                || s == PeerDevComm.PdcDevStatus.DEV_AVAIL_SENSOR_ACTIVE;
    }

    public boolean isRecording(int place) {
        return mPdc[place] != null
                && mPdc[place].getPeerDevStatus() == PeerDevComm.PdcDevStatus.DEV_AVAIL_SENSOR_ACTIVE;
    }

    public int availableCount() {
        int n = 0;
        for (int i = 0; i < PLACES; i++) if (isAvailable(i)) n++;
        return n;
    }

    public boolean anyRecording() {
        for (int i = 0; i < PLACES; i++) if (isRecording(i)) return true;
        return false;
    }

    /** Record is allowed: at least one watch available, and no available watch is recording. */
    public boolean readyToRecord() { return availableCount() > 0 && !anyRecording(); }

    /** H for a name ending in 3644, W for one ending in 7359, otherwise the place's number (1, 2). */
    public String letter(int place) {
        String n = mName[place];
        if (n != null && n.endsWith("3644")) return "H";
        if (n != null && n.endsWith("7359")) return "W";
        return String.valueOf(place + 1);
    }

    /** Text of a place for the screen: "watchH 3644 (3.0.40)", the number as the watch reports it; "" if empty. */
    public String label(int place) {
        if (mPdc[place] == null) return "";
        String n = mName[place];
        if (n == null) n = mAddr[place];
        else if (n.endsWith("3644")) n = "watchH 3644";
        else if (n.endsWith("7359")) n = "watchW 7359";
        String v = AppVersion.number(mPdc[place].getPeerVersion());
        return (v == null) ? n : n + " (" + v + ")";
    }

    /** The place whose watch has this letter, or -1. */
    public int placeOfLetter(String letter) {
        for (int i = 0; i < PLACES; i++) if (mPdc[i] != null && letter(i).equals(letter)) return i;
        return -1;
    }

    /**
     * Sends the record command to every available watch, each with its own file
     * <root>_<letter>.csv, and remembers these places for the start command. The start is sent
     * from the recorder screen, when MainActivity has stopped the heartbeats and with them the
     * "available" state, so the start cannot go by isAvailable.
     */
    public int sendRecord(String root, int durationMs) {
        int n = 0;
        for (int i = 0; i < PLACES; i++) {
            mArmed[i] = isAvailable(i);
            if (!mArmed[i]) continue;
            mPdc[i].sendMsg(Constants.RECORD_SENSORS_CMD + ":" + root + "_" + letter(i) + ".csv" + ":" + durationMs);
            n++;
        }
        return n;
    }

    /** The place got the record command and still holds its watch. */
    public boolean isArmed(int place) { return mArmed[place] && mPdc[place] != null; }

    /** Sends a message to every available watch; returns how many it went to. */
    public int sendToAvailable(String msg) {
        int n = 0;
        for (int i = 0; i < PLACES; i++) {
            if (isAvailable(i)) { mPdc[i].sendMsg(msg); n++; }
        }
        return n;
    }

    private int placeOf(String address) {
        for (int i = 0; i < PLACES; i++) if (address.equals(mAddr[i])) return i;
        return -1;
    }

    private int freePlace() {
        for (int i = 0; i < PLACES; i++) if (mPdc[i] == null) return i;
        return -1;
    }
}
