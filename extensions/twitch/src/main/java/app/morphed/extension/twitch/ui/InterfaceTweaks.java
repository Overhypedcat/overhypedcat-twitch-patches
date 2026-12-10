package app.morphed.extension.twitch.ui;

import android.app.Activity;
import android.content.Context;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;

import app.morphed.extension.twitch.App;
import app.morphed.extension.twitch.patches.DebugLog;
import app.morphed.extension.twitch.settings.PatchSettings;

/**
 * The Interface page's change made on the views of Twitch's React Native screens (InterfacePrelude makes the others
 * before layout): Home's Following tab picked once a start, found by its test id on a layout pass of a screen.
 */
public final class InterfaceTweaks {
    static final String FOLLOWING_TAB = "feed-tabs-following";

    private static volatile boolean followingPicked;
    private static int testIdKey = -1;

    private InterfaceTweaks() {
    }

    /** React Native's screens start (the app's start, or their restart after a change): Following is picked again. */
    static void newStart() {
        followingPicked = false;
    }

    /** A layout pass of a screen's window. */
    public static void apply(Activity activity, View root) {
        dumpNow(activity, root);
        if (followingPicked || !InterfacePrelude.patched() || !PatchSettings.get(PatchSettings.OPEN_FOLLOWING)) return;
        View tab = find(activity, root, FOLLOWING_TAB);
        if (tab != null) pickFollowing(tab);
    }

    /** The first view with a test id, or null. */
    static View find(Context context, View view, String id) {
        if (id.equals(testId(context, view))) return view;
        if (!(view instanceof ViewGroup)) return null;
        ViewGroup group = (ViewGroup) view;
        for (int i = 0; i < group.getChildCount(); i++) {
            View found = find(context, group.getChildAt(i), id);
            if (found != null) return found;
        }
        return null;
    }

    /**
     * Home's Following tab, picked once a start (the app opens on Home; a later visit is the viewer's own): a tap
     * on it, as React Native takes taps (its tabs take no clicks).
     */
    private static void pickFollowing(View tab) {
        if (!tab.isShown() || tab.getWidth() == 0 || tab.getHeight() == 0) return;
        followingPicked = true; // (one try: it's there)
        if (tab.isSelected()) {
            DebugLog.log("Interface: already on Following");
            return;
        }
        int[] at = new int[2];
        tab.getLocationInWindow(at);
        float x = at[0] + tab.getWidth() / 2f, y = at[1] + tab.getHeight() / 2f;
        View window = tab.getRootView();
        long down = SystemClock.uptimeMillis();
        MotionEvent press = MotionEvent.obtain(down, down, MotionEvent.ACTION_DOWN, x, y, 0);
        MotionEvent release = MotionEvent.obtain(down, down + 50, MotionEvent.ACTION_UP, x, y, 0);
        try {
            boolean taken = window.dispatchTouchEvent(press) & window.dispatchTouchEvent(release);
            DebugLog.log(taken ? "Interface: opened on Following"
                    : "Interface: Home didn't take the tap on Following; the app stays on its own first tab");
        } finally {
            press.recycle();
            release.recycle();
        }
    }

    /** The test id React Native gives a view (a tag), or null: how Twitch's React Native screens are found. */
    static String testId(Context context, View view) {
        if (testIdKey == -1) {
            testIdKey = context.getResources().getIdentifier("react_test_id", "id", context.getPackageName());
            if (testIdKey == 0) DebugLog.log("Interface: Twitch has no react_test_id in this version");
        }
        Object tag = testIdKey == 0 ? null : view.getTag(testIdKey);
        return tag instanceof String ? (String) tag : null;
    }

    private static final long DUMP_GAP_MS = 10_000;
    private static final int DUMP_MAX_LINES = 600;
    private static long lastDump;

    /**
     * Debug mode: the screen's React Native test ids, as a tree (at most every DUMP_GAP_MS), to the log: what the
     * Interface changes look for, and what to look for when a Twitch update renames it.
     */
    private static void dumpNow(Activity activity, View root) {
        long now = SystemClock.uptimeMillis();
        if (now - lastDump < DUMP_GAP_MS || !DebugMode.isOn(activity)) return;
        lastDump = now;
        StringBuilder out = new StringBuilder("Interface: test ids on " + activity.getClass().getSimpleName() + "\n");
        dump(activity, root, 0, out, new int[]{0});
        for (String line : out.toString().split("\n")) android.util.Log.d(App.TAG, line);
    }

    private static void dump(Context context, View view, int depth, StringBuilder out, int[] lines) {
        if (lines[0] >= DUMP_MAX_LINES) return;
        String id = testId(context, view);
        int next = depth;
        if (id != null) {
            int[] at = new int[2];
            view.getLocationOnScreen(at);
            out.append(dumpLine(id, depth, at[0], at[1], view.getWidth(), view.getHeight(),
                    view.getVisibility() == View.VISIBLE)).append('\n');
            lines[0]++;
            next = depth + 1;
        }
        if (!(view instanceof ViewGroup)) return;
        ViewGroup group = (ViewGroup) view;
        String previous = null;
        int repeats = 0;
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            String childId = testId(context, child);
            // (a list's rows, chat lines say, alike after the first three: left out, not each dumped)
            if (childId != null && childId.equals(previous)) {
                if (++repeats >= 3) continue;
            } else {
                repeats = 0;
            }
            previous = childId;
            dump(context, child, next, out, lines);
        }
    }

    static String dumpLine(String id, int depth, int x, int y, int width, int height, boolean visible) {
        StringBuilder line = new StringBuilder();
        for (int i = Math.min(depth, 40); i > 0; i--) line.append("  ");
        return line.append(id).append(' ').append(x).append(',').append(y).append(' ').append(width).append('x')
                .append(height).append(visible ? "" : " hidden").toString();
    }
}
