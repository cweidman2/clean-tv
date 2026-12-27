package home.cleantv;

import android.app.*;
import android.content.*;
import android.graphics.PixelFormat;
import android.os.*;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.view.*;

/** Runs behind other apps: listens for the Home button, and draws the ticker over them while NFL games are on. The remote passes straight through it. */
public class OverlayService extends Service implements Feed.Listener {
    static OverlayService running;
    TickerView view;
    private BroadcastReceiver homeKey;

    static boolean allowed(Context c) { return Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(c); }

    static int windowType() { return Build.VERSION.SDK_INT >= 26 ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY : WindowManager.LayoutParams.TYPE_SYSTEM_ALERT; }

    private static boolean ticking(Context c) { return Feed.get(c).overApps() && allowed(c); }

    /** Starts, stops or updates the overlay to match the settings. */
    static void sync(Context c) {
        Intent i = new Intent(c, OverlayService.class);
        if (!ticking(c) && !HomeButton.on(c)) { c.stopService(i); return; }
        if (running != null) running.update();
        else try { c.startService(i); } catch (RuntimeException e) { android.util.Log.w("CleanTV", "Overlay: " + e); }
    }

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public int onStartCommand(Intent i, int flags, int id) {
        if (!ticking(this) && !HomeButton.on(this)) { stopSelf(); return START_NOT_STICKY; }
        running = this;
        startForeground(1, new Notification.Builder(this).setSmallIcon(R.drawable.logo_plain)
            .setContentTitle("Clean TV").setContentText("Home button and score ticker")
            .setContentIntent(PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0)).build());
        update();
        return START_STICKY;
    }

    private void update() {
        boolean listen = HomeButton.on(this);
        if (listen && homeKey == null) registerReceiver(homeKey = new HomeButton.Receiver(), new IntentFilter("android.intent.action.CLOSE_SYSTEM_DIALOGS"));
        if (!listen && homeKey != null) { unregisterReceiver(homeKey); homeKey = null; }
        if (ticking(this)) Feed.get(this).add(this); else Feed.get(this).remove(this);
        changed();
    }

    @Override public void changed() {
        Feed f = Feed.get(this);
        boolean want = ticking(this) && !HomeButton.showing && f.scores != null && f.scores.busy;
        if (want && view == null) show();
        if (!want && view != null) hide();
        if (view != null) f.fill(view);
    }

    @SuppressWarnings("deprecation")
    private void show() {
        DisplayMetrics m = new DisplayMetrics();
        WindowManager w = (WindowManager) getSystemService(WINDOW_SERVICE);
        w.getDefaultDisplay().getRealMetrics(m);
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT,
            Math.round(m.widthPixels * TickerView.HEIGHT / 1600f),
            windowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.BOTTOM;
        p.setTitle("Clean TV ticker");
        TickerView v = new TickerView(this);
        try { w.addView(v, p); view = v; v.run(true); }
        catch (RuntimeException e) { android.util.Log.w("CleanTV", "Overlay: " + e); }
    }

    private void hide() {
        view.run(false);
        ((WindowManager) getSystemService(WINDOW_SERVICE)).removeView(view);
        view = null;
    }

    @Override public void onDestroy() {
        running = null;
        if (homeKey != null) { unregisterReceiver(homeKey); homeKey = null; }
        Feed.get(this).remove(this);
        if (view != null) hide();
        super.onDestroy();
    }
}
