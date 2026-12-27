package home.cleantv;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.text.TextPaint;
import android.text.format.DateFormat;
import android.view.KeyEvent;
import android.view.View;
import java.text.SimpleDateFormat;
import java.util.*;

/** Draws the home screen on a 1600x900 canvas scaled to the TV, and handles the remote. */
class HomeView extends View {
    interface Listener { void open(Apps app); void openSettings(); void openScores(); }
    static final int SETTINGS = -1, BACKGROUND = -2, SCORES = -3, COLS = 4;
    private static final float TOP = 296, W = 344, H = 194, GAP_X = 64 / 3f, ROW = 218;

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
    int background;
    float scroll;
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
        background = Math.min(Math.max(0, prefs.getInt("background", 0)), Scene.NAMES.length - 1);
        arrange(Collections.<Apps>emptyList());
        describe();
    }

    /** Saved order first, then favourites, then everything else by name. */
    private void arrange(List<Apps> others) {
        Map<String, Apps> all = new LinkedHashMap<>();
        for (Apps a : Apps.ALL) all.put(a.id, a);
        for (Apps a : others) all.put(a.id, a);
        order.clear();
        for (String id : prefs.getString("order", "").split(",")) {
            Apps a = all.remove(id);
            if (a != null) order.add(a);
        }
        order.addAll(all.values());
    }

    private boolean loaded;

    void setOthers(List<Apps> others) {
        if (moving) return;
        String selected = cur >= 0 ? order.get(cur).id : null;
        arrange(others);
        loaded = true;
        grown.clear();
        for (Iterator<Apps> i = tiles.keySet().iterator(); i.hasNext(); ) if (!order.contains(i.next())) i.remove();
        if (selected != null) {
            cur = 0;
            for (int i = 0; i < order.size(); i++) if (order.get(i).id.equals(selected)) cur = i;
        }
        describe(); invalidate();
    }

    void startClock() { stopClock(); tick.run(); }
    void stopClock() { removeCallbacks(tick); }
    void stopMoving() { moving = false; describe(); invalidate(); }

    static RectF tile(int i) {
        float x = 80 + (i % COLS) * (W + GAP_X), y = TOP + (i / COLS) * ROW;
        return new RectF(x, y, x + W, y + H);
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) { scene = null; tiles.clear(); }

    @Override protected void onDraw(Canvas c) {
        if (getWidth() == 0 || getHeight() == 0) return;
        int hour = fixedHour >= 0 ? fixedHour : Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        if (scene == null || hour != sceneHour) { scene = Scene.draw(getWidth(), getHeight(), background, hour); sceneHour = hour; }
        p.setColor(Color.WHITE);
        c.drawBitmap(scene, 0, 0, p);
        boolean settling = grow();
        c.save();
        c.scale(getWidth() / 1600f, getHeight() / 900f);
        c.save();
        c.translate(0, -scroll);

        Date now = new Date();
        text(c, DateFormat.getTimeFormat(getContext()).format(now), 78, 164, 112, medium, Color.WHITE, Paint.Align.LEFT);
        text(c, new SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(now), 82, 218, 32, Typeface.DEFAULT, Color.WHITE, Paint.Align.LEFT);

        pill(c, 1330, 1520, "Settings", cur == SETTINGS);
        pill(c, 920, 1306, "Background: " + Scene.NAMES[background], cur == BACKGROUND);
        pill(c, 730, 896, "Scores", cur == SCORES);
        text(c, "Hold OK to move an app", 1520, 218, 27, Typeface.DEFAULT, Color.WHITE, Paint.Align.RIGHT);

        int first = Math.max(0, (int) ((scroll - TOP - H) / ROW)) * COLS;
        int last = Math.min(order.size(), ((int) ((scroll + 900 - TOP) / ROW) + 1) * COLS);
        for (int i = first; i < last; i++) if (i != cur) drawTile(c, i);
        if (cur >= 0) drawTile(c, cur);
        c.restore();
        if (moving) {
            p.setColor(0xE6101020); c.drawRoundRect(new RectF(400, 758, 1200, 824), 33, 33, p);
            text(c, "Moving " + order.get(cur).name + ". Press OK to drop it.", 800, 801, 28, medium, Color.WHITE, Paint.Align.CENTER);
        }
        c.restore();
        if (settling) postInvalidateOnAnimation();
    }

    private void pill(Canvas c, float left, float right, String s, boolean on) {
        RectF r = new RectF(left, 84, right, 152);
        p.setColor(on ? Color.WHITE : 0x59000000); c.drawRoundRect(r, 34, 34, p);
        text(c, s, r.centerX(), r.centerY() + 10, 28, medium, on ? 0xFF1B1230 : Color.WHITE, Paint.Align.CENTER);
    }

    /** Steps the select animation (about 130 ms). Returns true while anything is still moving. */
    private boolean grow() {
        long now = android.os.SystemClock.uptimeMillis();
        float step = Math.min(now - lastFrame, 32) / 130f;
        lastFrame = now;
        float to = Math.max(0, cur / COLS - 1) * ROW, by = (to - scroll) * Math.min(1, step * 1.6f);
        scroll = Math.abs(to - scroll) < 1 ? to : scroll + by;
        boolean busy = scroll != to;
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
        r.inset(-12 * g, -6.8f * g);
        p.setStyle(Paint.Style.FILL);
        for (int k = 3; k > 0; k--) { // soft shadow
            RectF o = new RectF(r); o.inset(-k * 3, -k * 3); o.offset(0, 6 + 6 * g);
            p.setColor(0x1A000000); c.drawRoundRect(o, 24 + k * 2, 24 + k * 2, p);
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

    /** One tile: gradient, a curved sheen and the app's logo, on a 493x278 canvas. */
    private Bitmap tileArt(Apps a) {
        float k = getWidth() / 1600f;
        Bitmap b = Bitmap.createBitmap(Math.max(1, Math.round(368 * k)), Math.max(1, Math.round(207.6f * k)), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.scale(b.getWidth() / 493f, b.getHeight() / 278f);
        Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
        RectF r = new RectF(0, 0, 493, 278);
        int from = a.from, to = a.to;
        if (a.icon != null) { int t = tint(a.icon); from = shade(t, .95f); to = shade(t, .4f); }
        q.setShader(new LinearGradient(0, 0, 493, 278, from, to, Shader.TileMode.CLAMP));
        c.drawRoundRect(r, 24, 24, q);
        q.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP));
        q.setShader(new LinearGradient(0, 0, 0, 190, 0x38FFFFFF, 0x08FFFFFF, Shader.TileMode.CLAMP));
        Path sheen = new Path();
        sheen.moveTo(0, 0); sheen.lineTo(493, 0); sheen.lineTo(493, 40); sheen.cubicTo(330, 60, 160, 110, 0, 190); sheen.close();
        c.drawPath(sheen, q);
        if (a.banner != null) { // the app's own artwork, cropped to fill
            Bitmap art = Bitmap.createBitmap(b.getWidth(), b.getHeight(), Bitmap.Config.ARGB_8888);
            int iw = Math.max(1, a.banner.getIntrinsicWidth()), ih = Math.max(1, a.banner.getIntrinsicHeight());
            float z = Math.max(art.getWidth() / (float) iw, art.getHeight() / (float) ih);
            int bw = Math.round(iw * z), bh = Math.round(ih * z), bx = (art.getWidth() - bw) / 2, by = (art.getHeight() - bh) / 2;
            a.banner.setBounds(bx, by, bx + bw, by + bh);
            a.banner.draw(new Canvas(art));
            q.setShader(null);
            c.drawBitmap(art, null, r, q);
            return b;
        }
        q.setXfermode(null); q.setShader(null);
        c.translate(0, 15);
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
            case "pv": logo(c, R.drawable.logo_prime, 246, 130, 380); break;
            default:
                if (a.icon != null) { a.icon.setBounds(181, 22, 311, 152); a.icon.draw(c); }
                TextPaint t = new TextPaint(Paint.ANTI_ALIAS_FLAG);
                t.setTypeface(medium); t.setTextSize(a.icon != null ? 40 : 54); t.setColor(Color.WHITE); t.setTextAlign(Paint.Align.CENTER);
                String n = a.name;
                while (n.length() > 1 && t.measureText(n) > 440) n = n.substring(0, n.length() - (n.endsWith("…") ? 2 : 1)).trim() + "…";
                c.drawText(n, 0, n.length(), 246, a.icon != null ? 208 : 142, t);
        }
        return b;
    }

    /** Average colour of an icon. */
    private static int tint(Drawable d) {
        Bitmap b = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888);
        d.setBounds(0, 0, 16, 16);
        d.draw(new Canvas(b));
        long r = 0, g = 0, l = 0, n = 0;
        for (int i = 0; i < 256; i++) {
            int k = b.getPixel(i % 16, i / 16), w = Color.alpha(k) * (8 + Math.max(Color.red(k), Math.max(Color.green(k), Color.blue(k))) - Math.min(Color.red(k), Math.min(Color.green(k), Color.blue(k))));
            r += Color.red(k) * w; g += Color.green(k) * w; l += Color.blue(k) * w; n += w;
        }
        if (n == 0) return 0xFF56607A;
        float[] hsv = new float[3];
        Color.RGBToHSV((int) (r / n), (int) (g / n), (int) (l / n), hsv);
        hsv[2] = Math.min(.62f, Math.max(.35f, hsv[2])); // keeps white names readable
        return Color.HSVToColor(hsv);
    }

    private static int shade(int k, float f) {
        return Color.rgb((int) (Color.red(k) * f), (int) (Color.green(k) * f), (int) (Color.blue(k) * f));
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
        int n = cur, size = order.size();
        switch (k) {
            case KeyEvent.KEYCODE_DPAD_LEFT: if (cur < 0) n = Math.max(SCORES, cur - 1); else if (cur > 0 && cur % COLS > 0) n--; break;
            case KeyEvent.KEYCODE_DPAD_RIGHT: if (cur < 0) n = Math.min(SETTINGS, cur + 1); else if (cur >= 0 && cur % COLS < COLS - 1 && cur + 1 < size) n++; break;
            case KeyEvent.KEYCODE_DPAD_DOWN:
                if (cur < 0) n = cur == SETTINGS ? 3 : cur == BACKGROUND ? 2 : 1;
                else if (cur / COLS < (size - 1) / COLS) n = Math.min(cur + COLS, size - 1);
                break;
            case KeyEvent.KEYCODE_DPAD_UP: if (cur >= COLS) n -= COLS; else if (!moving && cur >= 0) n = cur == 2 ? BACKGROUND : cur == 1 ? SCORES : SETTINGS; break;
            default: return super.onKeyDown(k, e);
        }
        if (moving && n != cur) {
            order.add(n, order.remove(cur));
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
        if (cur >= 0 && loaded) { moving = true; describe(); invalidate(); }
        return true;
    }

    @Override public boolean onKeyUp(int k, KeyEvent e) {
        if (!isOk(k)) return super.onKeyUp(k, e);
        if (longPressed || e.isCanceled()) return true;
        if (moving) stopMoving();
        else if (cur == BACKGROUND) {
            background = (background + 1) % Scene.NAMES.length;
            prefs.edit().putInt("background", background).apply();
            scene = null; describe(); invalidate();
        }
        else if (cur == SCORES) listener.openScores();
        else if (cur == SETTINGS) listener.openSettings();
        else listener.open(order.get(cur));
        return true;
    }

    private void describe() {
        setContentDescription(cur == SETTINGS ? "Settings" : cur == SCORES ? "Scores" : cur == BACKGROUND ? "Background: " + Scene.NAMES[background] : (moving ? "Moving " : "") + order.get(cur).name);
    }
}
