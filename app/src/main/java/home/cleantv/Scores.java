package home.cleantv;

import android.util.JsonReader;
import android.util.JsonToken;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.*;
import org.json.*;

/**
 * Fantasy scores. Lineups, team names and scoring rules come from the league site's live.json;
 * player stats and game status come from Sleeper. Same sums as the league site.
 */
final class Scores {
    static final String SLEEPER = "https://api.sleeper.app/";

    static final class Side { String name; double points; int playing, toPlay; }
    static final class Game { String stage; Side a, b; }

    int week;
    /** True while a game is on or starts within a minute, so scores are worth checking often. */
    boolean busy;
    long nextKickoff = Long.MAX_VALUE;
    final List<Game> games = new ArrayList<>();

    /** Turns what someone typed into a plain https address, or "" if it can't be one. */
    static String clean(String typed) {
        String s = typed.trim().replaceAll("\\s", "").replaceFirst("(?i)^https?://", "");
        int cut = s.indexOf('#');
        if (cut >= 0) s = s.substring(0, cut);
        s = s.replaceFirst("/+$", "");
        return s.matches("[A-Za-z0-9.-]+\\.[A-Za-z]{2,}(/[A-Za-z0-9._~/-]*)?") ? s.toLowerCase(Locale.ROOT) : "";
    }

    static Scores load(String site) throws IOException, JSONException {
        JSONObject league = new JSONObject(text("https://" + site + "/live.json"));
        String at = "nfl/regular/" + league.getString("season") + "/" + league.getInt("week");
        JSONArray sched = new JSONArray(text(SLEEPER + "scores/" + at));
        HttpURLConnection c = open(SLEEPER + "v1/stats/" + at);
        try (Reader r = new InputStreamReader(c.getInputStream(), "UTF-8")) {
            return work(league, sched, r, System.currentTimeMillis());
        } finally { c.disconnect(); }
    }

    static Scores work(JSONObject league, JSONArray sched, Reader statsJson, long now) throws IOException, JSONException {
        JSONArray games = league.getJSONArray("games");
        Set<String> want = new HashSet<>();
        for (int g = 0; g < games.length(); g++) {
            JSONArray sides = games.getJSONObject(g).getJSONArray("sides");
            for (int s = 0; s < sides.length(); s++) {
                JSONArray men = sides.getJSONArray(s).getJSONArray(1);
                for (int i = 0; i < men.length(); i++) want.add(men.getJSONArray(i).optString(1));
            }
        }
        Map<String, Map<String, Double>> stats = stats(statsJson, want);
        Scores out = new Scores();
        out.week = league.getInt("week");
        Map<String, String> state = new HashMap<>();
        for (int i = 0; i < sched.length(); i++) {
            JSONObject g = sched.getJSONObject(i), m = g.getJSONObject("metadata");
            String status = g.optString("status");
            long start = g.optLong("start_time");
            for (String k : new String[]{"home_team", "away_team"}) {
                String team = m.getString(k);
                Map<String, Double> t = stats.get("TEAM_" + team);
                boolean on = status.equals("in_game") || (t != null && t.containsKey("gp") && t.get("gp") > 0);
                String st = status.equals("complete") ? "final" : on ? "live" : "pre";
                state.put(team, st);
                if (st.equals("live") || (st.equals("pre") && start - now < 60000 && now - start < 21600000L)) out.busy = true;
            }
            if (status.equals("pre_game") && start > now) out.nextKickoff = Math.min(out.nextKickoff, start);
        }
        JSONObject rules = league.getJSONObject("rules"), teams = league.optJSONObject("teams");
        for (int g = 0; g < games.length(); g++) {
            JSONObject o = games.getJSONObject(g);
            JSONArray sides = o.getJSONArray("sides");
            if (sides.length() != 2) continue;
            Game game = new Game();
            game.stage = o.optString("k");
            game.a = side(sides.getJSONArray(0), rules, teams, state, stats);
            game.b = side(sides.getJSONArray(1), rules, teams, state, stats);
            out.games.add(game);
        }
        return out;
    }

    private static Side side(JSONArray s, JSONObject rules, JSONObject teams, Map<String, String> state, Map<String, Map<String, Double>> stats) throws JSONException {
        Side out = new Side();
        String who = s.getString(0);
        out.name = teams == null ? who : teams.optString(who, who);
        JSONArray men = s.getJSONArray(1);
        for (int i = 0; i < men.length(); i++) {
            JSONArray p = men.getJSONArray(i);
            String slot = p.optString(0), id = p.isNull(1) ? "" : p.optString(1);
            if (slot.equals("BN") || slot.equals("IR") || id.isEmpty()) continue;
            String st = state.get(p.optString(3).toUpperCase(Locale.ROOT));
            if (st == null) continue; // no game this week
            if (st.equals("pre")) { out.toPlay++; continue; }
            if (st.equals("live")) out.playing++;
            out.points += points(id, stats.get(id), rules);
        }
        return out;
    }

    private static double points(String id, Map<String, Double> s, JSONObject rules) throws JSONException {
        if (s == null) return 0;
        boolean player = id.matches("\\d+");
        JSONObject r = rules.getJSONObject(player ? "offense" : "defense");
        double sum = 0;
        for (Iterator<String> k = r.keys(); k.hasNext(); ) { String n = k.next(); sum += get(s, n) * r.getDouble(n); }
        JSONObject bonus = player ? rules.optJSONObject("bonus") : null;
        if (bonus != null) for (Iterator<String> k = bonus.keys(); k.hasNext(); ) {
            String n = k.next();
            JSONArray steps = bonus.getJSONArray(n);
            for (int i = 0; i < steps.length(); i++) if (get(s, n) >= steps.getJSONArray(i).getDouble(0)) sum += steps.getJSONArray(i).getDouble(1);
        }
        return sum;
    }

    private static double get(Map<String, Double> s, String k) { Double d = s.get(k); return d == null ? 0 : d; }

    /** Reads the big stats file as a stream, keeping only players in a lineup and team totals. */
    private static Map<String, Map<String, Double>> stats(Reader in, Set<String> want) throws IOException {
        Map<String, Map<String, Double>> out = new HashMap<>();
        JsonReader r = new JsonReader(in);
        r.beginObject();
        while (r.hasNext()) {
            String id = r.nextName();
            if (r.peek() != JsonToken.BEGIN_OBJECT || !(want.contains(id) || id.startsWith("TEAM_"))) { r.skipValue(); continue; }
            Map<String, Double> m = new HashMap<>();
            r.beginObject();
            while (r.hasNext()) {
                String k = r.nextName();
                if (r.peek() == JsonToken.NUMBER) m.put(k, r.nextDouble()); else r.skipValue();
            }
            r.endObject();
            out.put(id, m);
        }
        r.endObject();
        return out;
    }

    private static HttpURLConnection open(String url) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(12000); c.setReadTimeout(15000);
        c.setUseCaches(false);
        if (c.getResponseCode() != 200) { c.disconnect(); throw new IOException("Reply " + c.getResponseCode()); }
        return c;
    }

    private static String text(String url) throws IOException {
        HttpURLConnection c = open(url);
        try (InputStream in = c.getInputStream()) {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            for (int n; (n = in.read(buf)) > 0; ) b.write(buf, 0, n);
            return b.toString("UTF-8");
        } finally { c.disconnect(); }
    }
}
