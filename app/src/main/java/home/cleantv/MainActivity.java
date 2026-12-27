package home.cleantv;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.*;
import android.provider.Settings;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.util.List;

public class MainActivity extends Activity implements HomeView.Listener, Feed.Listener {
    HomeView view;
    TickerView ticker;
    private final Handler clock = new Handler(Looper.getMainLooper());
    private final Runnable arm = new Runnable() { @Override public void run() { HomeButton.arm(MainActivity.this); } };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        view = new HomeView(this, getPreferences(MODE_PRIVATE), this);
        FrameLayout f = new FrameLayout(this);
        f.addView(view);
        ticker = new TickerView(this);
        int h = Math.round(getResources().getDisplayMetrics().widthPixels * TickerView.HEIGHT / 1600f);
        f.addView(ticker, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, h, Gravity.BOTTOM));
        setContentView(f);
        view.requestFocus();
    }

    @Override protected void onResume() { super.onResume(); view.startClock(); refresh(); startTicker(); }
    @Override protected void onPause() { view.stopClock(); view.stopMoving(); stopTicker(); super.onPause(); }

    private void startTicker() {
        HomeButton.shown();
        clock.removeCallbacks(arm);
        clock.postDelayed(arm, 3000); // gives an already enabled service time to connect
        boolean on = !Feed.get(this).site().isEmpty();
        ticker.setVisibility(on ? View.VISIBLE : View.GONE);
        ticker.run(on);
        if (on) Feed.get(this).add(this); else Feed.get(this).remove(this);
        OverlayService.sync(this);
    }

    private void stopTicker() {
        HomeButton.hidden();
        clock.removeCallbacks(arm);
        ticker.run(false);
        OverlayService.sync(this); // before letting go, so the scores carry over
        Feed.get(this).remove(this);
    }

    @Override public void changed() { Feed.get(this).fill(ticker); }

    @Override public void openScores() {
        final EditText box = new EditText(this);
        box.setSingleLine(true);
        box.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        box.setHint("yourleague.example.com");
        box.setText(Feed.get(this).site());
        new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle("Fantasy score ticker")
            .setMessage("Type your league hub's web address. Over other apps, the ticker shows only while NFL games are on.")
            .setView(box)
            .setPositiveButton("Over every app", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface i, int w) { setSite(box.getText().toString(), true); }
            })
            .setNeutralButton("Home screen only", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface i, int w) { setSite(box.getText().toString(), false); }
            })
            .setNegativeButton("Turn off", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface i, int w) { setSite("", false); }
            })
            .show();
    }

    void setSite(String typed, boolean over) {
        String s = Scores.clean(typed);
        if (s.isEmpty() && !typed.trim().isEmpty()) { say("That doesn't look like a web address."); return; }
        Feed.get(this).set(s, over);
        startTicker();
        if (over && !s.isEmpty() && !OverlayService.allowed(this)) {
            say("This TV hasn't let Clean TV draw over other apps yet.");
            try { startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, android.net.Uri.parse("package:" + getPackageName()))); }
            catch (ActivityNotFoundException | SecurityException e) { say("Clean TV needs permission to draw over other apps, and this TV has no screen for it."); }
        }
    }

    /** Looks for installed apps in the background, so the screen is usable straight away. */
    private void refresh() {
        final PackageManager pm = getPackageManager();
        final String self = getPackageName();
        new Thread(new Runnable() {
            @Override public void run() {
                List<Apps> l;
                try { l = Apps.others(pm, self); } catch (RuntimeException e) { return; }
                final List<Apps> found = l;
                runOnUiThread(new Runnable() { @Override public void run() { view.setOthers(found); } });
            }
        }).start();
    }

    /** Back drops a tile being moved; otherwise this is home, so stay put. */
    @Override public void onBackPressed() { view.stopMoving(); }

    @Override public void open(Apps app) {
        Intent i = app.launchIntent(getPackageManager());
        if (i == null) say(app.name + " isn't installed on this TV, or can't be opened from here.");
        else start(i, app.name);
    }

    @Override public void openSettings() {
        final boolean on = HomeButton.on(this);
        new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle("Settings")
            .setItems(new String[]{"TV settings", "Home button opens Clean TV: " + HomeButton.status(this), "Go to Amazon's home screen"}, new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int i) {
                    if (i == 0) start(new Intent(Settings.ACTION_SETTINGS), "Settings");
                    else if (i == 1) {
                        HomeButton.set(MainActivity.this, !on);
                        HomeButton.arm(MainActivity.this);
                        OverlayService.sync(MainActivity.this);
                        say(on ? "Home now opens Amazon's screen." : "Home now opens Clean TV.");
                    } else {
                        HomeButton.allowAmazon();
                        start(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), "Amazon's home screen");
                    }
                }
            }).show();
    }

    private void start(Intent i, String name) {
        try { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
        catch (ActivityNotFoundException | SecurityException e) { say("Couldn't open " + name + "."); }
    }

    private void say(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
}
