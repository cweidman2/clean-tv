package home.cleantv;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.*;
import android.text.format.DateFormat;
import java.util.*;

/** One source of scores for the home screen and the overlay. It only checks while someone is showing them. */
final class Feed {
    interface Listener { void changed(); }
    static Feed one; // tests clear this
    static synchronized Feed get(Context c) { return one == null ? one = new Feed(c.getApplicationContext()) : one; }

    Scores scores;
    String stale;    // set when the last check failed
    boolean failed;
    private String readAt;
    private int asked, session;
    private final Context app;
    private final Set<Listener> listeners = new LinkedHashSet<>();
    private final Handler clock = new Handler(Looper.getMainLooper());
    private final Runnable next = new Runnable() { @Override public void run() { pull(); } };

    private Feed(Context c) { app = c; }

    private SharedPreferences prefs() { return app.getSharedPreferences("scores", Context.MODE_PRIVATE); }
    String site() { return prefs().getString("site", ""); }
    boolean overApps() { return !site().isEmpty() && prefs().getBoolean("over", false); }

    void set(String site, boolean over) {
        boolean same = site.equals(site());
        prefs().edit().putString("site", site).putBoolean("over", over).apply();
        if (!same) { scores = null; stale = null; failed = false; restart(); tell(); }
    }

    void add(Listener l) { boolean first = listeners.isEmpty(); if (listeners.add(l)) { if (first) restart(); l.changed(); } }
    void remove(Listener l) { listeners.remove(l); if (listeners.isEmpty()) { session++; clock.removeCallbacks(next); } }

    private void restart() { session++; asked = 0; clock.removeCallbacks(next); if (!listeners.isEmpty()) pull(); }
    private void tell() { for (Listener l : new ArrayList<>(listeners)) l.changed(); }

    private void pull() {
        final int mine = session;
        final String site = site();
        if (site.isEmpty()) return;
        PowerManager pm = (PowerManager) app.getSystemService(Context.POWER_SERVICE);
        if (pm != null && !pm.isInteractive()) { asked = 0; clock.postDelayed(next, 30000); return; } // TV is off
        new Thread(new Runnable() {
            @Override public void run() {
                Scores s = null;
                try { s = Scores.load(site); } catch (Exception e) { android.util.Log.w("CleanTV", "Scores: " + e); }
                final Scores got = s;
                clock.post(new Runnable() { @Override public void run() { if (mine == session) answer(got); } });
            }
        }).start();
    }

    void answer(Scores got) {
        asked++;
        failed = got == null;
        if (got != null) { scores = got; stale = null; readAt = DateFormat.getTimeFormat(app).format(new Date()); }
        else if (scores != null) stale = "as of " + readAt;
        // Sleeper's first answer after a quiet spell can be old, so ask again soon. Then every 30 seconds during games.
        long wait = got == null ? 30000 : asked == 1 ? 4000 : got.busy ? 30000
            : Math.max(5000, Math.min(300000, got.nextKickoff - System.currentTimeMillis()));
        clock.removeCallbacks(next);
        clock.postDelayed(next, wait);
        tell();
    }

    void fill(TickerView t) {
        if (scores != null) t.show(scores, stale);
        else t.message(failed ? "Can't get the scores. Press OK on Scores to check the league address." : "Getting the latest scores");
    }
}
