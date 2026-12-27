package home.cleantv;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;
import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.view.KeyEvent;
import java.io.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.shadows.ShadowToast;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, qualifiers = "w960dp-h540dp-land-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class HomeTest {
    MainActivity a;
    @Before public void up() { a = Robolectric.buildActivity(MainActivity.class).setup().get(); }

    void press(int k) {
        a.view.onKeyDown(k, new KeyEvent(KeyEvent.ACTION_DOWN, k));
        a.view.onKeyUp(k, new KeyEvent(KeyEvent.ACTION_UP, k));
    }
    void hold() {
        int k = KeyEvent.KEYCODE_DPAD_CENTER;
        KeyEvent d = new KeyEvent(KeyEvent.ACTION_DOWN, k);
        a.view.onKeyDown(k, d); a.view.onKeyLongPress(k, d);
        a.view.onKeyUp(k, new KeyEvent(KeyEvent.ACTION_UP, k));
    }
    void install(String pkg, String cls, String label, String category) {
        ComponentName c = new ComponentName(pkg, cls);
        shadowOf(a.getPackageManager()).addActivityIfNotPresent(c);
        IntentFilter f = new IntentFilter(Intent.ACTION_MAIN); f.addCategory(category);
        try { shadowOf(a.getPackageManager()).addIntentFilterForActivity(c, f); } catch (Exception e) { throw new RuntimeException(e); }
        PackageInfo p = shadowOf(a.getPackageManager()).getInternalMutablePackageInfo(pkg);
        p.applicationInfo.nonLocalizedLabel = label;
        for (ActivityInfo i : p.activities) i.nonLocalizedLabel = label;
    }
    void shot(String name) throws Exception {
        Bitmap b = Bitmap.createBitmap(1920, 1080, Bitmap.Config.ARGB_8888);
        a.view.layout(0, 0, 1920, 1080);
        for (int i = 0; i < 12; i++) { android.os.SystemClock.sleep(20); a.view.draw(new Canvas(b)); }
        new File("build/shots").mkdirs();
        try (OutputStream o = new FileOutputStream("build/shots/" + name + ".png")) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
    }

    @Test public void opensKnownPackage() {
        install("com.netflix.ninja", "com.netflix.ninja.Main", "Netflix", Intent.CATEGORY_LEANBACK_LAUNCHER);
        press(KeyEvent.KEYCODE_DPAD_RIGHT); press(KeyEvent.KEYCODE_DPAD_CENTER);
        assertEquals("com.netflix.ninja", shadowOf(a).getNextStartedActivity().getComponent().getPackageName());
    }
    @Test public void findsAppByNameWhenPackageDiffers() {
        install("some.other.plex", "some.other.plex.Main", "Plex", Intent.CATEGORY_LAUNCHER);
        press(KeyEvent.KEYCODE_DPAD_RIGHT); press(KeyEvent.KEYCODE_DPAD_RIGHT); press(KeyEvent.KEYCODE_DPAD_CENTER);
        assertEquals("some.other.plex", shadowOf(a).getNextStartedActivity().getComponent().getPackageName());
    }
    @Test public void youtubeDoesNotOpenYoutubeTv() {
        install("com.amazon.firetv.youtube.tv", "x.Main", "YouTube TV", Intent.CATEGORY_LAUNCHER);
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        assertNull(shadowOf(a).getNextStartedActivity());
        assertTrue(ShadowToast.getTextOfLatestToast().startsWith("YouTube isn't installed"));
    }
    @Test public void settingsOpens() {
        press(KeyEvent.KEYCODE_DPAD_UP); press(KeyEvent.KEYCODE_DPAD_CENTER);
        assertEquals(android.provider.Settings.ACTION_SETTINGS, shadowOf(a).getNextStartedActivity().getAction());
    }
    @Test public void moveIsSavedAndBackStaysHome() throws Exception {
        shot("home");
        hold(); assertTrue(a.view.moving);
        press(KeyEvent.KEYCODE_DPAD_RIGHT); shot("moving");
        press(KeyEvent.KEYCODE_DPAD_CENTER); assertFalse(a.view.moving);
        assertNull(shadowOf(a).getNextStartedActivity());
        a.onBackPressed(); assertFalse(a.isFinishing());
        MainActivity again = Robolectric.buildActivity(MainActivity.class).setup().get();
        assertEquals("nf", again.view.order.get(0).id);
        assertEquals("yt", again.view.order.get(1).id);
    }
    @Test public void everyTimeOfDayDraws() throws Exception {
        for (int h : new int[]{7, 12, 18, 22}) { a.view.fixedHour = h; shot("hour" + h); }
    }
    @Test public void focusStaysOnGrid() {
        int[] keys = {KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT};
        java.util.Random r = new java.util.Random(1);
        for (int i = 0; i < 2000; i++) { press(keys[r.nextInt(4)]); assertTrue(a.view.cur >= -1 && a.view.cur < 6); }
    }
}
