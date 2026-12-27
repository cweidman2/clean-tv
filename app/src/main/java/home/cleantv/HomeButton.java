package home.cleantv;

import android.content.*;
import android.graphics.*;
import android.os.*;
import android.provider.Settings;
import android.view.*;

/**
 * Makes the Home button open Clean TV. Android announces a Home press to running apps, and Clean TV answers by opening.
 * Pressing Home while Clean TV is already up lets Amazon's home screen through.
 */
final class HomeButton {
    static final String AMAZON = "com.amazon.tv.launcher";
    private static final long NEVER = -100000;
    static boolean showing;          // Clean TV is on screen
    static long hiddenAt = NEVER;    // when it last left the screen
    private static long openedAt = NEVER;
    private static boolean amazonOk; // the viewer asked for Amazon's screen
    private static View cover;
    private static final Handler clock = new Handler(Looper.getMainLooper());

    static boolean on(Context c) { return prefs(c).getBoolean("home", true); }
    static void set(Context c, boolean on) { prefs(c).edit().putBoolean("home", on).apply(); }
    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences("scores", Context.MODE_PRIVATE); }

    /** Switches on the Home button service, once the one-time permission has been given. Leaves other apps' services alone. */
    static void arm(Context c) {
        if (!on(c) || HomeWatcher.connected || !permitted(c)) return;
        String me = new ComponentName(c, HomeWatcher.class).flattenToString(), key = Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES;
        try {
            String was = Settings.Secure.getString(c.getContentResolver(), key);
            StringBuilder rest = new StringBuilder();
            if (was != null) for (String s : was.split(":")) if (!s.isEmpty() && !s.equals(me)) rest.append(s).append(':');
            // Listed but not running, as after a crash: taking it out and putting it back starts it again.
            if (was != null && was.contains(me)) Settings.Secure.putString(c.getContentResolver(), key, rest.toString().replaceFirst(":$", ""));
            Settings.Secure.putString(c.getContentResolver(), key, rest + me);
            Settings.Secure.putInt(c.getContentResolver(), Settings.Secure.ACCESSIBILITY_ENABLED, 1);
        } catch (RuntimeException e) { android.util.Log.w("CleanTV", "Arm: " + e); }
    }

    static boolean permitted(Context c) {
        return c.checkCallingOrSelfPermission(android.Manifest.permission.WRITE_SECURE_SETTINGS) == android.content.pm.PackageManager.PERMISSION_GRANTED;
    }

    static String status(Context c) {
        return !on(c) ? "Off" : HomeWatcher.connected ? "On" : permitted(c) ? "On, starting" : "On, setup not finished";
    }

    static void shown() { showing = true; amazonOk = false; uncover(); }
    static void hidden() { showing = false; hiddenAt = SystemClock.elapsedRealtime(); }
    static void allowAmazon() { amazonOk = true; }
    static void otherApp() { amazonOk = false; }

    /** Home was pressed, or Amazon's home screen came up. */
    static void pressed(Context c) {
        long now = SystemClock.elapsedRealtime();
        if (!on(c)) return;
        if (showing || now - hiddenAt < 1500) { amazonOk = true; return; }
        if (now - openedAt < 1500) return; // the same press, noticed twice
        openedAt = now;
        cover(c);
        open(c);
    }

    /** Amazon's screen came up by itself or by a press; only the accessibility service can tell. */
    static void amazonShown(Context c) { if (!amazonOk) pressed(c); }

    static void open(Context c) {
        try {
            c.startActivity(new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION));
        } catch (RuntimeException e) { android.util.Log.w("CleanTV", "Home: " + e); uncover(); }
    }

    /** Some Fire TV versions hold an app back for up to five seconds after Home. This hides Amazon's screen meanwhile. */
    private static void cover(Context c) {
        final Context app = c.getApplicationContext();
        if (cover != null || !OverlayService.allowed(app)) return;
        View v = new View(app) {
            private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas k) {
                p.setShader(new LinearGradient(0, 0, 0, getHeight(), 0xFF33205F, 0xFFC2507A, Shader.TileMode.CLAMP));
                k.drawRect(0, 0, getWidth(), getHeight(), p);
                p.setShader(null); p.setColor(Color.WHITE); p.setTextAlign(Paint.Align.CENTER); p.setTextSize(getHeight() / 14f);
                k.drawText("Clean TV", getWidth() / 2f, getHeight() / 2f, p);
            }
        };
        WindowManager.LayoutParams l = new WindowManager.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
            OverlayService.windowType(), WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS, PixelFormat.OPAQUE);
        try { ((WindowManager) app.getSystemService(Context.WINDOW_SERVICE)).addView(v, l); cover = v; }
        catch (RuntimeException e) { android.util.Log.w("CleanTV", "Cover: " + e); return; }
        clock.postDelayed(new Runnable() { @Override public void run() { uncover(); } }, 6000); // never stay up if opening fails
    }

    static boolean covered() { return cover != null; }

    private static void uncover() {
        clock.removeCallbacksAndMessages(null);
        if (cover == null) return;
        try { ((WindowManager) cover.getContext().getSystemService(Context.WINDOW_SERVICE)).removeView(cover); }
        catch (RuntimeException e) { android.util.Log.w("CleanTV", "Cover: " + e); }
        cover = null;
    }

    static void reset() { uncover(); showing = false; amazonOk = false; hiddenAt = openedAt = NEVER; } // tests only

    static final class Receiver extends BroadcastReceiver {
        @Override public void onReceive(Context c, Intent i) { if ("homekey".equals(i.getStringExtra("reason"))) pressed(c); }
    }
}
