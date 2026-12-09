package app.morphed.extension.twitch.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.os.SystemClock;
import android.view.View;

import app.morphed.extension.twitch.musicfilter.EarCondomLevels;
import app.morphed.extension.twitch.settings.PatchSettings;

/**
 * The Ear condom's graph (as Mor's): how loud the stream was over the last seconds, newest at the right; the limit as
 * a line across it, and what went over it (what the limiter turned down) in the accent colour. As wide as it's given;
 * redrawn 20 times a second while it's on screen.
 */
public final class EarCondomGraph extends View {
    static final long SPAN_MS = 8_000;
    static final double TOP_DB = 0;
    static final double BOTTOM_DB = -60;
    private static final long FRAME_MS = 50;
    private static final int ACCENT = 0xFF9146FF; // Twitch's purple

    private final Paint level = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint over = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path area = new Path();
    private final long[] times = new long[512];
    private final double[] levels = new double[512];
    private final Runnable frame = this::invalidate;

    public EarCondomGraph(Context context, Theme theme) {
        super(context);
        level.setColor(theme.dark ? 0xFF5C5C66 : 0xFFB8B8C2);
        level.setStyle(Paint.Style.FILL);
        over.setColor(ACCENT);
        over.setStyle(Paint.Style.FILL);
        line.setColor(theme.text);
        line.setStyle(Paint.Style.FILL);
        setContentDescription("Ear condom: the stream's loudness and the limit");
    }

    /** Where a level sits, from the top (0) to the bottom (height). */
    static float yOf(double db, float height) {
        double clamped = Math.min(TOP_DB, Math.max(BOTTOM_DB, db));
        return (float) ((TOP_DB - clamped) / (TOP_DB - BOTTOM_DB) * height);
    }

    /** Where a level told at t sits, from the left (0) to the right edge (width: now). */
    static float xOf(long t, long now, float width) {
        return width - (float) (now - t) / SPAN_MS * width;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float width = getWidth(), height = getHeight();
        if (width <= 0 || height <= 0) return;
        long now = SystemClock.uptimeMillis();
        int n = EarCondomLevels.since(now - SPAN_MS - FRAME_MS * 2, times, levels);
        float limitY = yOf(PatchSettings.earCondomDb(), height);
        if (n > 1) {
            area.rewind();
            area.moveTo(xOf(times[0], now, width), height);
            for (int i = 0; i < n; i++) area.lineTo(xOf(times[i], now, width), yOf(levels[i], height));
            area.lineTo(xOf(times[n - 1], now, width), height);
            area.close();
            // under the limit: as heard; over it: what the limiter took off
            canvas.save();
            canvas.clipRect(0, limitY, width, height);
            canvas.drawPath(area, level);
            canvas.restore();
            canvas.save();
            canvas.clipRect(0, 0, width, limitY);
            canvas.drawPath(area, over);
            canvas.restore();
        }
        // (the line wholly inside the graph, at its top and bottom too)
        float thick = Math.max(1f, 1.5f * getResources().getDisplayMetrics().density);
        float top = Math.min(height - thick, Math.max(0, limitY - thick / 2));
        canvas.drawRect(0, top, width, top + thick, line);
        removeCallbacks(frame); // (one frame waiting at a time, however often it's drawn)
        if (isShown()) postDelayed(frame, FRAME_MS);
    }

    @Override
    protected void onDetachedFromWindow() {
        removeCallbacks(frame);
        super.onDetachedFromWindow();
    }

    @Override
    protected void onVisibilityChanged(View changed, int visibility) {
        super.onVisibilityChanged(changed, visibility);
        removeCallbacks(frame);
        if (isShown()) invalidate();
    }
}
