package app.morphed.extension.twitch.ui;

import android.app.Activity;
import android.content.Context;
import android.content.res.Configuration;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import app.morphed.extension.twitch.App;
import app.morphed.extension.twitch.patches.DebugLog;
import app.morphed.extension.twitch.settings.PatchSettings;

/**
 * The Interface page's changes made on the views of Twitch's React Native screens, found by their test ids, where
 * they depend on the screen's state (InterfacePrelude leaves the rest out before layout): the gift and subscribe
 * buttons over the video in full screen with chat open, and Home's Following tab picked once a start. Run on every
 * layout pass of a screen, so what's hidden never shows first; what's switched off again is given back.
 */
public final class InterfaceTweaks {
    /** The buttons over the video in full screen beside chat. */
    static final String[] PLAYER_GIFTS = {"gift-button", "subscribe-button"};
    /** Chat, shown: what tells full screen with chat open from full screen alone. */
    static final String CHAT = "chat-area";
    static final String FOLLOWING_TAB = "feed-tabs-following";

    /** The views hidden here (and nothing else): given back when they're no longer to be hidden. */
    private static final Map<View, String> HID = new WeakHashMap<>();
    private static boolean followingPicked;
    private static boolean listening;
    private static int testIdKey = -1;

    private InterfaceTweaks() {
    }

    /** A layout pass of a screen's window. */
    public static void apply(Activity activity, View root) {
        listen();
        dumpNow(activity, root);
        boolean gifts = PatchSettings.get(PatchSettings.HIDE_PLAYER_GIFTS);
        boolean following = !followingPicked && PatchSettings.get(PatchSettings.OPEN_FOLLOWING);
        boolean landscape = activity.getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        if (!(gifts && landscape) && !following) {
            if (!HID.isEmpty()) giveBack(PatchSettings.HIDE_PLAYER_GIFTS); // (back to portrait, or switched off)
            return;
        }
        Map<String, List<View>> found = new HashMap<>();
        find(activity, root, found);
        if (gifts && landscape) {
            if (shown(found.get(CHAT))) {
                for (String id : PLAYER_GIFTS) hide(found.get(id), PatchSettings.HIDE_PLAYER_GIFTS, id);
            } else if (!HID.isEmpty()) {
                giveBack(PatchSettings.HIDE_PLAYER_GIFTS); // (chat closed: full screen keeps Twitch's own)
            }
        } else if (!HID.isEmpty()) {
            giveBack(PatchSettings.HIDE_PLAYER_GIFTS);
        }
        if (following) pickFollowing(found.get(FOLLOWING_TAB));
    }

    /** The views with the test ids looked for here, by id. */
    private static void find(Context context, View view, Map<String, List<View>> found) {
        String id = testId(context, view);
        if (id != null && wanted(id)) {
            List<View> views = found.get(id);
            if (views == null) found.put(id, views = new ArrayList<>(2));
            views.add(view);
        }
        if (!(view instanceof ViewGroup)) return;
        ViewGroup group = (ViewGroup) view;
        for (int i = 0; i < group.getChildCount(); i++) find(context, group.getChildAt(i), found);
    }

    static boolean wanted(String id) {
        if (id.equals(CHAT) || id.equals(FOLLOWING_TAB)) return true;
        for (String gift : PLAYER_GIFTS) {
            if (id.equals(gift)) return true;
        }
        return false;
    }

    private static boolean shown(List<View> views) {
        if (views == null) return false;
        for (View view : views) {
            if (view.isShown() && view.getWidth() > 0 && view.getHeight() > 0) return true;
        }
        return false;
    }

    private static void hide(List<View> views, String key, String id) {
        if (views == null) return;
        for (View view : views) {
            if (view.getVisibility() == View.GONE) continue;
            view.setVisibility(View.GONE);
            if (HID.put(view, key) == null) DebugLog.log("Interface: " + id + " hidden");
        }
    }

    /** The views a change hid, shown again, as Twitch had them. */
    private static void giveBack(String key) {
        int given = 0;
        for (Map.Entry<View, String> hidden : new ArrayList<>(HID.entrySet())) {
            if (!hidden.getValue().equals(key)) continue;
            HID.remove(hidden.getKey());
            if (hidden.getKey().getVisibility() == View.GONE) hidden.getKey().setVisibility(View.VISIBLE);
            given++;
        }
        if (given > 0) DebugLog.log("Interface: " + given + " views of " + key + " shown again");
    }

    /**
     * Home's Following tab, picked once a start (the app opens on Home; a later visit is the viewer's own): a tap
     * on it, as React Native takes taps (its tabs take no clicks).
     */
    private static void pickFollowing(List<View> tabs) {
        if (tabs == null) return;
        for (View tab : tabs) {
            if (!tab.isShown() || tab.getWidth() == 0 || tab.getHeight() == 0) continue;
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
            return;
        }
    }

    /** A switch went off: the views it hid are given back. */
    private static void listen() {
        if (listening) return;
        listening = true;
        PatchSettings.addListener((key, on) -> {
            if (!on && PatchSettings.HIDE_PLAYER_GIFTS.equals(key)) App.onMain(() -> giveBack(key));
        });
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
