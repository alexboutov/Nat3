package com.natatometry;

import android.content.Context;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * Video phone: the list of recordings in KARP-Video, each name in bold and in its RecordingColor
 * (plans of 2026-12-14 and 2026-12-15). A PINK line is not enabled, so a tap on it does nothing; its swipe menu stays.
 * The colors are computed again on the events MainActivity passes on (watch states and answers,
 * files, return to the screen) and, while a line is PINK, every second. The list is redrawn
 * only when a color changed, so an open swipe menu is not closed by a heartbeat.
 */
public class RecordingListAdapter extends ArrayAdapter<String> {

    private static final long TICK_MS = 1000L;

    private final List<String> mRoots;
    private final SensorLinks mLinks;
    private final List<Integer> mColors = new ArrayList<Integer>();
    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private boolean mResumed;

    private final Runnable mTick = new Runnable() {
        @Override
        public void run() {
            refreshColors();
        }
    };

    /** names: the lines shown; roots: the recording roots in the same order (MainActivity's two lists). */
    public RecordingListAdapter(Context context, List<String> names, List<String> roots, SensorLinks links) {
        super(context, android.R.layout.simple_list_item_1, android.R.id.text1, names);
        mRoots = roots;
        mLinks = links;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        View row = super.getView(position, convertView, parent);
        TextView text = (TextView) row.findViewById(android.R.id.text1);
        if (text != null) {
            text.setTextColor(colorAt(position));
            text.setTypeface(text.getTypeface(), Typeface.BOLD);
        }
        return row;
    }

    /** A PINK line cannot be tapped. */
    @Override
    public boolean isEnabled(int position) {
        return colorAt(position) != RecordingColor.PINK;
    }

    /** The lists have changed (MainActivity, after getFileNames): colors computed again, list redrawn. */
    @Override
    public void notifyDataSetChanged() {
        computeColors();
        super.notifyDataSetChanged();
        scheduleTick();
    }

    /** Colors computed again; the list is redrawn only if a color changed. */
    public void refreshColors() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mHandler.post(mTick);
            return;
        }
        if (computeColors())
            super.notifyDataSetChanged();
        scheduleTick();
    }

    /** MainActivity.onResume. */
    public void resume() {
        mResumed = true;
        refreshColors();
    }

    /** MainActivity.onPause. */
    public void pause() {
        mResumed = false;
        mHandler.removeCallbacks(mTick);
    }

    private int colorAt(int position) {
        if (mColors.size() != mRoots.size())
            computeColors();
        return (position < mColors.size()) ? mColors.get(position) : RecordingColor.RED;
    }

    /** Returns true if a color, or the number of lines, changed. */
    private boolean computeColors() {
        long now = System.currentTimeMillis();
        boolean changed = mColors.size() != mRoots.size();
        List<Integer> colors = new ArrayList<Integer>(mRoots.size());
        for (int i = 0; i < mRoots.size(); i++) {
            int c = RecordingColor.of(mRoots.get(i), mLinks, now);
            if (!changed && mColors.get(i) != c)
                changed = true;
            colors.add(c);
        }
        mColors.clear();
        mColors.addAll(colors);
        return changed;
    }

    private void scheduleTick() {
        mHandler.removeCallbacks(mTick);
        if (mResumed && mColors.contains(RecordingColor.PINK))
            mHandler.postDelayed(mTick, TICK_MS);
    }
}
