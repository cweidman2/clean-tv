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
    @org.junit.Before public void fresh() { Feed.one = null; OverlayService.running = null; HomeButton.reset(); }
    MainActivity a;
    @Before public void up() { a = Robolectric.buildActivity(MainActivity.class).setup().get(); load(a); }
    static void load(MainActivity m) { m.view.setOthers(Apps.others(m.getPackageManager(), m.getPackageName())); }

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
        for (ActivityInfo i : p.activities) { i.nonLocalizedLabel = label; i.exported = true; }
    }
    void shot(String name) throws Exception {
        Bitmap b = Bitmap.createBitmap(1920, 1080, Bitmap.Config.ARGB_8888);
        a.view.layout(0, 0, 1920, 1080);
        for (int i = 0; i < 40; i++) { android.os.SystemClock.sleep(20); a.view.draw(new Canvas(b)); }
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
        shadowOf(org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog()).clickOnItem(0);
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
    void more() {
        String[] n = {"Spotify", "Hulu", "Disney+", "Peacock", "Tubi", "Paramount+", "ESPN", "Pluto TV", "Twitch", "Downloader", "A very long application name here"};
        int[] k = {0xFF1DB954, 0xFF1CE783, 0xFF1130C0, 0xFFFFFFFF, 0xFF7B2FFF, 0xFF0064FF, 0xFFE0001B, 0xFFFFE600, 0xFF9146FF, 0xFFFF7A00, 0xFF202020};
        for (int i = 0; i < n.length; i++) {
            install("x.app" + i, "x.app" + i + ".Main", n[i], Intent.CATEGORY_LAUNCHER);
            android.graphics.drawable.GradientDrawable d = new android.graphics.drawable.GradientDrawable();
            d.setColor(k[i]); d.setCornerRadius(28);
            shadowOf(a.getPackageManager()).addActivityIcon(new ComponentName("x.app" + i, "x.app" + i + ".Main"), d);
        }
        load(a);
    }
    @Test public void showsAndOpensEveryInstalledApp() throws Exception {
        more();
        assertEquals(17, a.view.order.size());
        shot("all");
        for (int i = 0; i < 6; i++) press(KeyEvent.KEYCODE_DPAD_DOWN);
        assertEquals(16, a.view.cur); // ends on the last app, in a short last row
        shot("scrolled");
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        assertEquals(a.view.order.get(16).id, shadowOf(a).getNextStartedActivity().getComponent().getPackageName());
        for (int i = 0; i < 6; i++) press(KeyEvent.KEYCODE_DPAD_UP);
        assertEquals(HomeView.SETTINGS, a.view.cur);
    }
    @Test public void movedAppsSurviveReloadAndUninstall() {
        more();
        for (int i = 0; i < 2; i++) press(KeyEvent.KEYCODE_DPAD_DOWN);
        String id = a.view.order.get(8).id;
        hold(); press(KeyEvent.KEYCODE_DPAD_UP); press(KeyEvent.KEYCODE_DPAD_UP); press(KeyEvent.KEYCODE_DPAD_CENTER);
        assertEquals(id, a.view.order.get(0).id);
        load(a);
        assertEquals(id, a.view.order.get(0).id);
        assertFalse(a.view.moving);
        assertEquals(17, a.view.order.size());
        a.view.setOthers(java.util.Collections.<Apps>emptyList());
        assertEquals(6, a.view.order.size()); assertEquals("yt", a.view.order.get(0).id);
    }
    @Test public void bannerFillsTile() {
        more();
        android.graphics.drawable.GradientDrawable d = new android.graphics.drawable.GradientDrawable();
        d.setColor(0xFF00FF00); d.setSize(320, 180);
        a.view.order.get(6).banner = d;
        Bitmap b = Bitmap.createBitmap(1920, 1080, Bitmap.Config.ARGB_8888);
        a.view.layout(0, 0, 1920, 1080); a.view.draw(new Canvas(b));
        RectF r = HomeView.tile(6);
        assertEquals(0xFF00FF00, b.getPixel((int) (r.centerX() * 1.2f), (int) (r.centerY() * 1.2f)));
        assertEquals(0xFF00FF00, b.getPixel((int) (r.left * 1.2f) + 4, (int) (r.centerY() * 1.2f)));
    }
    @Test public void backgroundsCycleAndAreRemembered() throws Exception {
        press(KeyEvent.KEYCODE_DPAD_UP); press(KeyEvent.KEYCODE_DPAD_LEFT);
        assertEquals(HomeView.BACKGROUND, a.view.cur);
        for (int i = 1; i < Scene.NAMES.length; i++) { press(KeyEvent.KEYCODE_DPAD_CENTER); assertEquals(i, a.view.background); shot("bg" + i); }
        assertEquals(Scene.NAMES.length - 1, Robolectric.buildActivity(MainActivity.class).setup().get().view.background);
        press(KeyEvent.KEYCODE_DPAD_CENTER); assertEquals(0, a.view.background);
    }
    @Test public void focusStaysOnGrid() {
        int[] keys = {KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT};
        java.util.Random r = new java.util.Random(1);
        for (int i = 0; i < 2000; i++) { press(keys[r.nextInt(4)]); assertTrue(a.view.cur >= -3 && a.view.cur < a.view.order.size()); }
    }
}
