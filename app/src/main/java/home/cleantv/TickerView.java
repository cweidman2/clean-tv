package home.cleantv;

import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.view.View;
import java.util.*;

/** The strip along the bottom. A view of its own, so scrolling never redraws the rest of the screen. */
class TickerView extends View {
    static final int HEIGHT = 58; // on the 1600x900 canvas
    private static final float SPEED = 95; // canvas units a second
    private static final int DIM = 0xFFA9B4C8;

    private static final class Bit { String s; float x; int color; boolean bold; }
    private final List<Bit> bits = new ArrayList<>();
    private float length, offset;
    private long last;
    private boolean running;
    private String tag = "Scores";
    private int tagColor = 0xFF1F5FD0;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Typeface bold = Typeface.create("sans-serif-medium", Typeface.NORMAL);

    TickerView(Context c) { super(c); setFocusable(false); message("Getting the latest scores"); }

    void message(String s) {
        bits.clear(); length = 0; tag = "Scores"; tagColor = 0xFF1F5FD0;
        add(s, Color.WHITE, false, 60);
        length = 0; // short, so it stands still
        invalidate();
    }

    /** stale: the last check failed, and this is when these scores were read. */
    void show(Scores s, String stale) {
        bits.clear(); length = 0;
        boolean live = false;
        for (Scores.Game g : s.games) {
            live |= g.a.playing + g.b.playing > 0;
            boolean a = shown(g.a).equals(shown(g.b)) || g.a.points > g.b.points, b = shown(g.a).equals(shown(g.b)) || !a;
            if (!g.stage.isEmpty()) add(g.stage, 0xFF7FB2FF, false, 18);
            add(g.a.name, a ? Color.WHITE : DIM, a, 12); add(shown(g.a), a ? Color.WHITE : DIM, true, 26);
            add(g.b.name, b ? Color.WHITE : DIM, b, 12); add(shown(g.b), b ? Color.WHITE : DIM, true, 20);
            add(left(g), g.a.playing + g.b.playing > 0 ? 0xFF6BE39A : DIM, false, 90);
        }
        if (s.games.isEmpty()) { message("No games this week"); }
        tag = "Week " + s.week + (stale == null ? live ? " live" : "" : ", " + stale);
        tagColor = stale != null ? 0xFF5B6274 : live ? 0xFFC8102E : 0xFF1F5FD0;
        setContentDescription(describe(s));
        invalidate();
    }

    static String shown(Scores.Side s) { return String.format(Locale.US, "%.2f", s.points); }

    static String left(Scores.Game g) {
        int on = g.a.playing + g.b.playing, to = g.a.toPlay + g.b.toPlay;
        return on + to == 0 ? "Final" : on == 0 ? to + " to play" : to == 0 ? on + " playing" : on + " playing, " + to + " to play";
    }

    private static String describe(Scores s) {
        StringBuilder b = new StringBuilder();
        for (Scores.Game g : s.games) b.append(g.a.name).append(' ').append(shown(g.a)).append(", ").append(g.b.name).append(' ').append(shown(g.b)).append(". ");
        return b.toString();
    }

    private void add(String s, int color, boolean strong, float gap) {
        Bit b = new Bit(); b.s = s; b.x = length; b.color = color; b.bold = strong;
        bits.add(b);
        font(b); length += p.measureText(s) + gap;
    }

    private void font(Bit b) { p.setTypeface(b.bold ? bold : Typeface.DEFAULT); p.setTextSize(28); p.setColor(b.color); }

    void run(boolean on) { running = on; last = 0; invalidate(); }

    @Override protected void onDraw(Canvas c) {
        float k = getWidth() / 1600f;
        c.save(); c.scale(k, k);
        p.setColor(0xF00B1020); c.drawRect(0, 0, 1600, HEIGHT, p);
        p.setTypeface(bold); p.setTextSize(26);
        float start = 80 + p.measureText(tag) + 28, room = 1600 - start;
        boolean moves = length > room;
        long now = SystemClock.uptimeMillis();
        if (moves && running) {
            if (last > 0) offset = (offset + Math.min(now - last, 100) / 1000f * SPEED) % length;
            last = now;
        } else if (!moves) offset = 0;
        c.save(); c.clipRect(start, 0, 1600, HEIGHT);
        for (float x = start + 28 - offset; x < 1600; x += length) {
            for (Bit b : bits) if (x + b.x < 1600 && x + b.x > start - 900) { font(b); c.drawText(b.s, x + b.x, 39, p); }
            if (!moves) break;
        }
        c.restore();
        p.setColor(tagColor); c.drawRect(0, 0, start, HEIGHT, p);
        p.setColor(Color.WHITE); p.setTypeface(bold); p.setTextSize(26); c.drawText(tag, 80, 38, p);
        c.restore();
        if (moves && running) postInvalidateOnAnimation();
    }
}
