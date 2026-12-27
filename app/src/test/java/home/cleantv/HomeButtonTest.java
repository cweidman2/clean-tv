package home.cleantv;

import static org.junit.Assert.*;
import android.app.Application;
import android.content.Intent;
import java.time.Duration;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, qualifiers = "w960dp-h540dp-land-xhdpi")
public class HomeButtonTest {
    Application app;
    ActivityController<MainActivity> c;
    OverlayService o;

    @Before public void up() {
        Feed.one = null; OverlayService.running = null; HomeButton.reset(); HomeWatcher.connected = false;
        ShadowSettings.setCanDrawOverlays(true);
        app = RuntimeEnvironment.getApplication();
        c = Robolectric.buildActivity(MainActivity.class).setup();
        assertNotNull(Shadows.shadowOf(app).getNextStartedService()); // on by default
        o = Robolectric.buildService(OverlayService.class).create().startCommand(0, 1).get();
        Shadows.shadowOf(app).clearNextStartedActivities();
    }
    @After public void down() { if (OverlayService.running != null) o.onDestroy(); HomeButton.reset(); }

    void pressHome(String reason) {
        app.sendBroadcast(new Intent("android.intent.action.CLOSE_SYSTEM_DIALOGS").putExtra("reason", reason));
        ShadowLooper.idleMainLooper();
    }
    boolean opened() {
        Intent i = Shadows.shadowOf(app).getNextStartedActivity();
        return i != null && i.getComponent() != null && i.getComponent().getClassName().endsWith("MainActivity");
    }
    void wait(int s) { ShadowLooper.idleMainLooper(s, java.util.concurrent.TimeUnit.SECONDS); }

    @Test public void homeOpensCleanTvFromAnotherApp() {
        c.pause(); wait(5);
        pressHome("homekey");
        assertTrue(opened()); assertTrue(HomeButton.covered());
        c.resume();
        assertFalse(HomeButton.covered());
    }
    @Test public void secondPressReachesAmazon() {
        pressHome("homekey");
        assertFalse(opened());
        c.pause(); pressHome("homekey"); // announced just after Clean TV left the screen
        assertFalse(opened());
        HomeButton.amazonShown(app); assertFalse(opened());
    }
    @Test public void coverNeverSticks() {
        c.pause(); wait(5); pressHome("homekey"); assertTrue(HomeButton.covered());
        wait(7); assertFalse(HomeButton.covered());
    }
    @Test public void otherButtonsAndOffDoNothing() {
        c.pause(); wait(5);
        pressHome("recentapps"); assertFalse(opened());
        HomeButton.set(app, false); OverlayService.sync(app);
        pressHome("homekey"); assertFalse(opened());
    }
    @Test public void watcherOpensUnlessAmazonWasAskedFor() {
        c.pause(); wait(5);
        HomeButton.amazonShown(app); assertTrue(opened());
        wait(5); HomeButton.allowAmazon(); HomeButton.amazonShown(app); assertFalse(opened());
        HomeButton.otherApp(); HomeButton.amazonShown(app); assertTrue(opened());
    }
    String services() { return android.provider.Settings.Secure.getString(app.getContentResolver(), "enabled_accessibility_services"); }

    @Test public void armsItselfOncePermitted() {
        android.provider.Settings.Secure.putString(app.getContentResolver(), "enabled_accessibility_services", "x.y/x.y.Z");
        wait(4);
        assertEquals("x.y/x.y.Z", services()); // no permission yet
        assertEquals("On, setup not finished", HomeButton.status(app));
        Shadows.shadowOf(app).grantPermissions(android.Manifest.permission.WRITE_SECURE_SETTINGS);
        c.pause(); c.resume(); wait(4);
        assertEquals("x.y/x.y.Z:home.cleantv/home.cleantv.HomeWatcher", services()); // keeps the other app's service
        HomeButton.arm(app);
        assertEquals("x.y/x.y.Z:home.cleantv/home.cleantv.HomeWatcher", services()); // never listed twice
        HomeWatcher.connected = true;
        assertEquals("On", HomeButton.status(app));
    }
    @Test public void opensAfterRestart() {
        c.pause(); wait(5);
        new BootReceiver().onReceive(app, new Intent(Intent.ACTION_BOOT_COMPLETED));
        assertTrue(opened());
    }
}
