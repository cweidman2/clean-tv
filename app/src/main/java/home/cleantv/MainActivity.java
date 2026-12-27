package home.cleantv;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.Toast;
import java.util.List;

public class MainActivity extends Activity implements HomeView.Listener {
    HomeView view;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        view = new HomeView(this, getPreferences(MODE_PRIVATE), this);
        setContentView(view);
        view.requestFocus();
    }

    @Override protected void onResume() { super.onResume(); view.startClock(); refresh(); }
    @Override protected void onPause() { view.stopClock(); view.stopMoving(); super.onPause(); }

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

    @Override public void openSettings() { start(new Intent(Settings.ACTION_SETTINGS), "Settings"); }

    private void start(Intent i, String name) {
        try { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
        catch (ActivityNotFoundException | SecurityException e) { say("Couldn't open " + name + "."); }
    }

    private void say(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
}
