package home.cleantv;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.*;
import android.graphics.drawable.Drawable;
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
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Typeface medium = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    private final Typeface condensed = Typeface.create("sans-serif-condensed", Typeface.BOLD);
    /** Scenery and tiles are drawn once into bitmaps, so moving around stays quick on slow TVs. */
    private Bitmap scene;
    private int sceneHour = -1;
    private final Map<Apps, Bitmap> tiles = new HashMap<>();
    /** How far each app's tile has grown towards being selected, 0 to 1. */
    private final Map<Apps, Float> grown = new HashMap<>();
    private long lastFrame;
    int fixedHour = -1; // tests only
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
        describe();
    }

    void startClock() { stopClock(); tick.run(); }
    void stopClock() { removeCallbacks(tick); }
    void stopMoving() { moving = false; describe(); invalidate(); }

    static RectF tile(int i) {
        float w = 461, h = 232, x = 80 + (i % 3) * (w + 28.5f), y = 296 + (i / 3) * (h + 30);
        return new RectF(x, y, x + w, y + h);
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) { scene = null; tiles.clear(); }

    @Override protected void onDraw(Canvas c) {
        if (getWidth() == 0 || getHeight() == 0) return;
        int hour = fixedHour >= 0 ? fixedHour : Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        if (scene == null || hour != sceneHour) { scene = Scene.draw(getWidth(), getHeight(), hour); sceneHour = hour; }
        p.setColor(Color.WHITE);
        c.drawBitmap(scene, 0, 0, p);
        boolean settling = grow();
        c.save();
        c.scale(getWidth() / 1600f, getHeight() / 900f);

        Date now = new Date();
        text(c, DateFormat.getTimeFormat(getContext()).format(now), 78, 164, 112, medium, Color.WHITE, Paint.Align.LEFT);
        text(c, new SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(now), 82, 218, 32, Typeface.DEFAULT, Color.WHITE, Paint.Align.LEFT);

        RectF s = new RectF(1330, 84, 1520, 152);
        p.setColor(cur == SETTINGS ? Color.WHITE : 0x59000000); c.drawRoundRect(s, 34, 34, p);
        text(c, "Settings", s.centerX(), s.centerY() + 10, 30, medium, cur == SETTINGS ? 0xFF1B1230 : Color.WHITE, Paint.Align.CENTER);

        for (int i = 0; i < order.size(); i++) if (i != cur) drawTile(c, i);
        if (cur >= 0) drawTile(c, cur);
        text(c, moving ? "Moving " + order.get(cur).name + ". Press OK to drop it." : "Hold OK to move an app",
            80, 856, 27, Typeface.DEFAULT, Color.WHITE, Paint.Align.LEFT);
        c.restore();
        if (settling) postInvalidateOnAnimation();
    }

    /** Steps the select animation (about 130 ms). Returns true while anything is still moving. */
    private boolean grow() {
        long now = android.os.SystemClock.uptimeMillis();
        float step = Math.min(now - lastFrame, 32) / 130f;
        lastFrame = now;
        boolean busy = false;
        for (int i = 0; i < order.size(); i++) {
            Apps a = order.get(i);
            float want = i == cur ? 1 : 0, g = grown.containsKey(a) ? grown.get(a) : want;
            if (g < want) g = Math.min(want, g + step); else if (g > want) g = Math.max(want, g - step);
            grown.put(a, g);
            busy |= g != want;
        }
        return busy;
    }

    private void drawTile(Canvas c, int i) {
        Apps a = order.get(i);
        Bitmap b = tiles.get(a);
        if (b == null) tiles.put(a, b = tileArt(a));
        RectF r = tile(i);
        float g = grown.get(a);
        r.inset(-16 * g, -8 * g);
        p.setStyle(Paint.Style.FILL);
        for (int k = 5; k > 0; k--) { // soft shadow
            RectF o = new RectF(r); o.inset(-k * 2, -k * 2); o.offset(0, 6 + 6 * g);
            p.setColor(0x12000000); c.drawRoundRect(o, 24 + k * 2, 24 + k * 2, p);
        }
        p.setColor(Color.WHITE);
        c.drawBitmap(b, null, r, p);
        if (g > 0) {
            RectF o = new RectF(r); o.inset(-8, -8);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(6); p.setColor(Color.argb((int) (255 * g), 255, 255, 255));
            if (moving) p.setPathEffect(new DashPathEffect(new float[]{22, 14}, 0));
            c.drawRoundRect(o, 31, 31, p);
            p.setPathEffect(null); p.setStyle(Paint.Style.FILL);
        }
    }

    /** One tile: gradient, a curved sheen and the app's logo, on a 493x248 canvas. */
    private Bitmap tileArt(Apps a) {
        float k = getWidth() / 1600f;
        Bitmap b = Bitmap.createBitmap(Math.max(1, Math.round(493 * k)), Math.max(1, Math.round(248 * k)), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.scale(b.getWidth() / 493f, b.getHeight() / 248f);
        Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
        RectF r = new RectF(0, 0, 493, 248);
        q.setShader(new LinearGradient(0, 0, 493, 248, a.from, a.to, Shader.TileMode.CLAMP));
        c.drawRoundRect(r, 24, 24, q);
        q.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP));
        q.setShader(new LinearGradient(0, 0, 0, 190, 0x38FFFFFF, 0x08FFFFFF, Shader.TileMode.CLAMP));
        Path sheen = new Path();
        sheen.moveTo(0, 0); sheen.lineTo(493, 0); sheen.lineTo(493, 40); sheen.cubicTo(330, 60, 160, 110, 0, 190); sheen.close();
        c.drawPath(sheen, q);
        q.setXfermode(null); q.setShader(null);
        switch (a.id) {
            case "yt":
                logo(c, R.drawable.logo_youtube, 114, 124, 118);
                q.setTypeface(condensed); q.setTextSize(74); q.setColor(0xFF17171A); q.setTextAlign(Paint.Align.CENTER);
                c.drawText("YouTube", 313, 150, q);
                break;
            case "nf": logo(c, R.drawable.logo_netflix, 246, 124, 92); break;
            case "px": logo(c, R.drawable.logo_plex, 246, 124, 290); break;
            case "tv": logo(c, R.drawable.logo_youtubetv, 246, 124, 400); break;
            case "hbo": logo(c, R.drawable.logo_hbo, 146, 124, 190); logo(c, R.drawable.logo_max, 352, 128, 184); break;
            default: logo(c, R.drawable.logo_prime, 246, 130, 380);
        }
        return b;
    }

    private void logo(Canvas c, int res, float cx, float cy, float w) {
        Drawable d = getContext().getDrawable(res);
        float h = w * d.getIntrinsicHeight() / d.getIntrinsicWidth();
        d.setBounds(Math.round(cx - w / 2), Math.round(cy - h / 2), Math.round(cx + w / 2), Math.round(cy + h / 2));
        d.draw(c);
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
