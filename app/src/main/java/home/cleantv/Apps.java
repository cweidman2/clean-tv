package home.cleantv;

import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import java.util.*;

/** One tile. Six favourites have designed tiles; every other installed app is found on the TV. */
final class Apps {
    final String id, name;
    /** Tile gradient, top left to bottom right. */
    final int from, to;
    final String[] packages;
    /** Set only for apps found on the TV. */
    Intent found;
    Drawable banner, icon;

    private Apps(String id, String name, int from, int to, String... packages) {
        this.id = id; this.name = name; this.from = from; this.to = to; this.packages = packages;
    }

    static final Apps[] ALL = {
        new Apps("yt", "YouTube", 0xFFFFFFFF, 0xFFE3E3EA, "com.amazon.firetv.youtube", "com.google.android.youtube.tv"),
        new Apps("nf", "Netflix", 0xFF2B0508, 0xFF050304, "com.netflix.ninja"),
        new Apps("px", "Plex", 0xFF3A3F47, 0xFF15171B, "com.plexapp.android"),
        new Apps("tv", "YouTube TV", 0xFFFF1F3D, 0xFF9E0018, "com.amazon.firetv.youtube.tv", "com.google.android.youtube.tvunplugged"),
        new Apps("hbo", "HBO Max", 0xFF5A2BE0, 0xFF0B0B3B, "com.wbd.stream", "com.wbd.hbomax", "com.hbo.hbonow"),
        new Apps("pv", "Prime Video", 0xFF1FA2FF, 0xFF0A3FB0, "com.amazon.firebat", "com.amazon.avod", "com.amazon.avod.thirdpartyclient"),
    };

    static Apps byId(String id) {
        for (Apps a : ALL) if (a.id.equals(id)) return a;
        return null;
    }

    /** Known package names first, then any installed app with the same name. Null if not found. */
    Intent launchIntent(PackageManager pm) {
        if (found != null) return new Intent(found);
        for (String p : packages) {
            Intent i = pm.getLeanbackLaunchIntentForPackage(p);
            if (i == null) i = pm.getLaunchIntentForPackage(p);
            if (i != null) return i;
        }
        for (String category : new String[]{Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER}) {
            for (ResolveInfo r : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(category), 0)) {
                CharSequence label = r.loadLabel(pm);
                if (label != null && matches(label.toString()))
                    return new Intent(Intent.ACTION_MAIN).addCategory(category)
                        .setComponent(new ComponentName(r.activityInfo.packageName, r.activityInfo.name));
            }
        }
        return null;
    }

    /** Every other app that can be opened, by name. Slow, so call it off the main thread. */
    static List<Apps> others(PackageManager pm, String self) {
        Set<String> seen = new HashSet<>();
        seen.add(self);
        for (Apps a : ALL) {
            Intent i = a.launchIntent(pm);
            if (i != null && i.getComponent() != null) seen.add(i.getComponent().getPackageName());
        }
        List<Apps> out = new ArrayList<>();
        for (String category : new String[]{Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER}) {
            for (ResolveInfo r : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(category), 0)) {
                String pkg = r.activityInfo.packageName;
                if (!r.activityInfo.exported || !seen.add(pkg)) continue;
                try {
                    CharSequence label = r.loadLabel(pm);
                    Apps a = new Apps(pkg, label == null ? pkg : label.toString().trim(), 0xFF56607A, 0xFF20263A);
                    a.found = new Intent(Intent.ACTION_MAIN).addCategory(category).setComponent(new ComponentName(pkg, r.activityInfo.name));
                    a.banner = r.activityInfo.loadBanner(pm);
                    if (a.banner == null) a.icon = r.loadIcon(pm);
                    out.add(a);
                } catch (RuntimeException e) { seen.remove(pkg); } // one broken app must not hide the rest
            }
        }
        Collections.sort(out, new Comparator<Apps>() {
            @Override public int compare(Apps a, Apps b) { return a.name.compareToIgnoreCase(b.name); }
        });
        return out;
    }

    private boolean matches(String label) {
        String l = label.trim().toLowerCase(Locale.ROOT);
        return l.equals(name.toLowerCase(Locale.ROOT)) || (id.equals("hbo") && l.equals("max"));
    }
}
