package home.cleantv;

import android.app.*;
import android.content.*;
import android.graphics.PixelFormat;
import android.os.*;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.view.*;

/** Keeps the ticker along the bottom of whatever app is open, while NFL games are on. The remote passes straight through it. */
public class OverlayService extends Service implements Feed.Listener {
    static boolean homeShowing; // Clean TV has its own ticker
    static OverlayService running;
    TickerView view;

    static boolean allowed(Context c) { return Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(c); }

    /** Starts, stops or updates the overlay to match the settings. */
    static void sync(Context c) {
        Intent i = new Intent(c, OverlayService.class);
        if (!Feed.get(c).overApps() || !allowed(c)) { c.stopService(i); return; }
        if (running != null) running.changed();
        else try { c.startService(i); } catch (RuntimeException e) { android.util.Log.w("CleanTV", "Overlay: " + e); }
    }

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public int onStartCommand(Intent i, int flags, int id) {
        if (!Feed.get(this).overApps() || !allowed(this)) { stopSelf(); return START_NOT_STICKY; }
        running = this;
        startForeground(1, new Notification.Builder(this).setSmallIcon(R.drawable.logo_plain)
            .setContentTitle("Fantasy score ticker").setContentText("Showing scores over other apps")
            .setContentIntent(PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0)).build());
        Feed.get(this).add(this);
        changed();
        return START_STICKY;
    }

    @Override public void changed() {
        Feed f = Feed.get(this);
        boolean want = !homeShowing && f.scores != null && f.scores.busy;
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
            Build.VERSION.SDK_INT >= 26 ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY : WindowManager.LayoutParams.TYPE_SYSTEM_ALERT,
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
        Feed.get(this).remove(this);
        if (view != null) hide();
        super.onDestroy();
    }
}
