package home.cleantv;

import static org.junit.Assert.*;
import android.graphics.*;
import android.view.View;
import java.io.*;
import org.json.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;

/** All names here are made up. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, qualifiers = "w960dp-h540dp-land-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ScoresTest {
    @org.junit.Before public void fresh() { Feed.one = null; OverlayService.running = null; OverlayService.homeShowing = false; }
    static final String LEAGUE = "{'season':'2026','week':16,'teams':{'Ann':'Red Foxes','Bob':'Blue Jays'},"
        + "'rules':{'offense':{'pass_yd':0.04,'rush_yd':0.1,'rec':0.5,'pass_int':-2},'bonus':{'rush_yd':[[100,3],[200,2]]},'defense':{'sack':1,'pts_allow_0':10}},"
        + "'games':[{'k':'Final','sides':[['Ann',[['QB','1','A','Aaa','QB',9],['RB','2','B','Bbb','RB',9],['DEF','CCC','C','Ccc','DEF',5],['BN','3','D','Aaa','RB',9],['FLEX',null,'','','',0]]],"
        + "['Zed',[['QB','4','E','Ddd','QB',9],['WR','5','F','Zzz','WR',9]]]]}]}";
    static final String SCHED = "[{'status':'in_game','start_time':1,'metadata':{'home_team':'AAA','away_team':'BBB'}},{'status':'complete','start_time':1,'metadata':{'home_team':'CCC','away_team':'EEE'}},{'status':'pre_game','start_time':900000000,'metadata':{'home_team':'DDD','away_team':'FFF'}}]";
    static final String STATS = "{\"1\":{\"pass_yd\":250,\"pass_int\":1},\"2\":{\"rush_yd\":205,\"rec\":2,\"x\":null},\"3\":{\"rush_yd\":500},\"CCC\":{\"sack\":4,\"pts_allow_0\":1},\"4\":{\"pass_yd\":999},\"9\":null}";

    static Scores sample() throws Exception {
        return Scores.work(new JSONObject(LEAGUE.replace('\'', '"')), new JSONArray(SCHED.replace('\'', '"')), new StringReader(STATS), 1000);
    }

    @Test public void addsUpStartersOnly() throws Exception {
        Scores s = sample();
        Scores.Game g = s.games.get(0);
        assertEquals("Red Foxes", g.a.name);
        assertEquals("Zed", g.b.name); // no team name, so the manager's
        assertEquals(8 + 26.5 + 14, g.a.points, .001); // both rushing bonuses, no bench
        assertEquals(0, g.b.points, .001);             // hasn't kicked off
        assertEquals("2 playing, 1 to play", TickerView.left(g));
        assertTrue(s.busy);
        assertEquals(900000000L, s.nextKickoff);
    }
    @Test public void cleansAddresses() {
        assertEquals("a.b.dev", Scores.clean(" https://A.b.dev/#home "));
        assertEquals("a.dev/x", Scores.clean("a.dev/x/"));
        assertEquals("", Scores.clean("not an address"));
        assertEquals("", Scores.clean("user@evil.com"));
    }
    @Test public void tickerHiddenUntilSetUpAndKeepsOldScoresWhenOffline() throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        assertEquals(View.GONE, a.ticker.getVisibility());
        a.setSite("nowhere.invalid", false);
        assertEquals(View.VISIBLE, a.ticker.getVisibility());
        Feed f = Feed.get(a);
        f.answer(sample());
        f.answer(null);
        assertNotNull(f.stale);
        assertTrue(a.ticker.getContentDescription().toString().contains("Red Foxes 48.50"));
        a.setSite("", false);
        assertEquals(View.GONE, a.ticker.getVisibility());
        a.openScores();
        assertNotNull(org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog());
    }
    @Test public void overlayShowsOverOtherAppsOnlyDuringGames() throws Exception {
        org.robolectric.shadows.ShadowSettings.setCanDrawOverlays(true);
        org.robolectric.android.controller.ActivityController<MainActivity> c = Robolectric.buildActivity(MainActivity.class).setup();
        MainActivity a = c.get();
        a.setSite("nowhere.invalid", true);
        assertNotNull(Shadows.shadowOf(a.getApplication()).getNextStartedService());
        OverlayService o = Robolectric.buildService(OverlayService.class).create().startCommand(0, 1).get();
        Feed f = Feed.get(a);
        f.answer(sample());
        assertNull(o.view);                 // home screen has its own ticker
        c.pause();
        assertNotNull(o.view);              // another app is open
        int flags = ((android.view.WindowManager.LayoutParams) o.view.getLayoutParams()).flags;
        assertTrue((flags & android.view.WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE) != 0);
        Scores over = sample(); over.busy = false;
        f.answer(over);
        assertNull(o.view);                 // games finished
        f.answer(sample());
        c.resume();
        assertNull(o.view);
        c.pause();
        o.onDestroy();
        assertNull(o.view);
        f.set("", false);
    }
}
