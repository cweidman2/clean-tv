package home.cleantv;

import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import java.util.Locale;

/** The tiles, and how each one finds its installed app. */
final class Apps {
    final String id, name;
    /** Tile gradient, top left to bottom right. */
    final int from, to;
    final String[] packages;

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

    private boolean matches(String label) {
        String l = label.trim().toLowerCase(Locale.ROOT);
        return l.equals(name.toLowerCase(Locale.ROOT)) || (id.equals("hbo") && l.equals("max"));
    }
}
