package home.cleantv;

import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import java.util.Locale;

/** The tiles, and how each one finds its installed app. */
final class Apps {
    final String id, name;
    final int color, ink;
    final String[] packages;

    private Apps(String id, String name, int color, int ink, String... packages) {
        this.id = id; this.name = name; this.color = color; this.ink = ink; this.packages = packages;
    }

    static final Apps[] ALL = {
        new Apps("yt", "YouTube", 0xFFFFFFFF, 0xFFD90000, "com.amazon.firetv.youtube", "com.google.android.youtube.tv"),
        new Apps("nf", "Netflix", 0xFF14090B, 0xFFFF2A35, "com.netflix.ninja"),
        new Apps("px", "Plex", 0xFFE5A00D, 0xFF1C1C1C, "com.plexapp.android"),
        new Apps("tv", "YouTube TV", 0xFFC4001A, 0xFFFFFFFF, "com.amazon.firetv.youtube.tv", "com.google.android.youtube.tvunplugged"),
        new Apps("hbo", "HBO Max", 0xFF101A9C, 0xFFFFFFFF, "com.wbd.stream", "com.wbd.hbomax", "com.hbo.hbonow"),
        new Apps("pv", "Prime Video", 0xFF0B74D8, 0xFFFFFFFF, "com.amazon.firebat", "com.amazon.avod", "com.amazon.avod.thirdpartyclient"),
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
