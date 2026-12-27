package home.cleantv;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.*;
import android.text.format.DateFormat;
import android.view.KeyEvent;
import android.view.View;
import java.text.SimpleDateFormat;
import java.util.*;

/** Draws the home screen on a 1600x900 canvas scaled to the TV, and handles the remote. */
class HomeView extends View {
    interface Listener { void open(Apps app); void openSettings(); }
    static final int SETTINGS = -1;

    final List<Apps> order = new ArrayList<>();
    int cur = 0;
    boolean moving;
    private boolean longPressed;
    private final SharedPreferences prefs;
    private final Listener listener;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path hills1 = new Path(), hills2 = new Path(), hills3 = new Path();
    private final Shader sky = new LinearGradient(0, 0, 0, 900,
        new int[]{0xFF33205F, 0xFFB5527A, 0xFFFF9B7A}, new float[]{0, .6f, 1}, Shader.TileMode.CLAMP);
    private final Typeface bold = Typeface.create("sans-serif", Typeface.BOLD);
    private final Typeface medium = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    private final Runnable tick = new Runnable() {
        @Override public void run() { invalidate(); postDelayed(this, 1000 * (60 - Calendar.getInstance().get(Calendar.SECOND))); }
    };

    HomeView(Context c, SharedPreferences prefs, Listener listener) {
        super(c);
        this.prefs = prefs; this.listener = listener;
        setFocusable(true); setFocusableInTouchMode(true);
        for (String id : prefs.getString("order", "").split(",")) {
            Apps a = Apps.byId(id);
            if (a != null && !order.contains(a)) order.add(a);
        }
        for (Apps a : Apps.ALL) if (!order.contains(a)) order.add(a);
        hills1.moveTo(0, 470); hills1.cubicTo(200, 360, 330, 400, 520, 450); hills1.cubicTo(710, 500, 880, 330, 1090, 400); hills1.cubicTo(1300, 470, 1420, 330, 1600, 400); close(hills1);
        hills2.moveTo(0, 590); hills2.cubicTo(260, 470, 420, 600, 700, 540); hills2.cubicTo(980, 480, 1200, 450, 1600, 570); close(hills2);
        hills3.moveTo(0, 740); hills3.cubicTo(300, 640, 600, 760, 900, 700); hills3.cubicTo(1200, 640, 1380, 660, 1600, 720); close(hills3);
        describe();
    }

    private static void close(Path h) { h.lineTo(1600, 900); h.lineTo(0, 900); h.close(); }

    void startClock() { stopClock(); tick.run(); }
    void stopClock() { removeCallbacks(tick); }
    void stopMoving() { moving = false; describe(); invalidate(); }

    static RectF tile(int i) {
        float w = 461, h = 184, x = 80 + (i % 3) * (w + 28.5f), y = 352 + (i / 3) * (h + 29);
        return new RectF(x, y, x + w, y + h);
    }

    @Override protected void onDraw(Canvas c) {
        c.save();
        c.scale(getWidth() / 1600f, getHeight() / 900f);
        p.setStyle(Paint.Style.FILL);
        p.setColor(Color.WHITE); p.setShader(sky); c.drawRect(0, 0, 1600, 900, p); p.setShader(null);
        p.setColor(0xFFFFD9B8); c.drawCircle(1120, 300, 95, p);
        p.setColor(0xFF8C4376); c.drawPath(hills1, p);
        p.setColor(0xFF5B2D63); c.drawPath(hills2, p);
        p.setColor(0xFF2A1740); c.drawPath(hills3, p);

        Date now = new Date();
        text(c, DateFormat.getTimeFormat(getContext()).format(now), 80, 180, 128, medium, Color.WHITE, Paint.Align.LEFT);
        text(c, new SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(now), 82, 246, 34, Typeface.DEFAULT, Color.WHITE, Paint.Align.LEFT);

        RectF s = new RectF(1330, 78, 1520, 150);
        p.setColor(0x33FFFFFF); c.drawRoundRect(s, 36, 36, p);
        text(c, "Settings", s.centerX(), s.centerY() + 10, 30, medium, Color.WHITE, Paint.Align.CENTER);
        if (cur == SETTINGS) ring(c, s, 44);

        for (int i = 0; i < order.size(); i++) if (i != cur) drawTile(c, i);
        if (cur >= 0) drawTile(c, cur);
        text(c, moving ? "Moving " + order.get(cur).name + ". Press OK to drop it." : "Hold OK to move an app",
            80, 836, 28, Typeface.DEFAULT, moving ? Color.WHITE : 0xFFCDBFDB, Paint.Align.LEFT);
        c.restore();
    }

    private void drawTile(Canvas c, int i) {
        Apps a = order.get(i);
        RectF r = tile(i);
        if (i == cur) r.inset(-10, -4);
        p.setColor(a.color); c.drawRoundRect(r, 18, 18, p);
        text(c, a.name, r.centerX(), r.centerY() + 17, 50, bold, a.ink, Paint.Align.CENTER);
        if (i == cur) ring(c, r, 24);
    }

    private void ring(Canvas c, RectF r, float radius) {
        RectF o = new RectF(r); o.inset(-9, -9);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(6); p.setColor(Color.WHITE);
        if (moving) p.setPathEffect(new DashPathEffect(new float[]{22, 14}, 0));
        c.drawRoundRect(o, radius, radius, p);
        p.setPathEffect(null); p.setStyle(Paint.Style.FILL);
    }

    private void text(Canvas c, String s, float x, float y, float size, Typeface t, int color, Paint.Align align) {
        p.setTextSize(size); p.setTypeface(t); p.setColor(color); p.setTextAlign(align); c.drawText(s, x, y, p);
    }

    private static boolean isOk(int k) {
        return k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER || k == KeyEvent.KEYCODE_NUMPAD_ENTER;
    }

    @Override public boolean onKeyDown(int k, KeyEvent e) {
        if (isOk(k)) {
            if (e.getRepeatCount() == 0) { longPressed = false; e.startTracking(); }
            return true;
        }
        int n = cur;
        switch (k) {
            case KeyEvent.KEYCODE_DPAD_LEFT: if (cur > 0 && cur % 3 > 0) n--; break;
            case KeyEvent.KEYCODE_DPAD_RIGHT: if (cur >= 0 && cur % 3 < 2) n++; break;
            case KeyEvent.KEYCODE_DPAD_DOWN: if (cur == SETTINGS) n = 2; else if (cur < 3) n += 3; break;
            case KeyEvent.KEYCODE_DPAD_UP: if (cur > 2) n -= 3; else if (!moving) n = SETTINGS; break;
            default: return super.onKeyDown(k, e);
        }
        if (moving && n != cur) {
            Collections.swap(order, cur, n);
            StringBuilder b = new StringBuilder();
            for (Apps a : order) b.append(a.id).append(',');
            prefs.edit().putString("order", b.toString()).apply();
        }
        cur = n;
        describe(); invalidate();
        return true;
    }

    @Override public boolean onKeyLongPress(int k, KeyEvent e) {
        if (!isOk(k)) return super.onKeyLongPress(k, e);
        longPressed = true;
        if (cur >= 0) { moving = true; describe(); invalidate(); }
        return true;
    }

    @Override public boolean onKeyUp(int k, KeyEvent e) {
        if (!isOk(k)) return super.onKeyUp(k, e);
        if (longPressed || e.isCanceled()) return true;
        if (moving) stopMoving();
        else if (cur == SETTINGS) listener.openSettings();
        else listener.open(order.get(cur));
        return true;
    }

    private void describe() {
        setContentDescription(cur == SETTINGS ? "Settings" : (moving ? "Moving " : "") + order.get(cur).name);
    }
}
