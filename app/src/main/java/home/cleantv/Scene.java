package home.cleantv;

import android.graphics.*;
import java.util.Random;

/** The mountain lake behind the tiles. Its light follows the time of day. */
final class Scene {
    // sky top, sky middle, horizon, sun or moon, far, middle, near, shore
    private static final int[] MORNING = {0xFF3C5A9A, 0xFFE59AA0, 0xFFFFD9A8, 0xFFFFF3D6, 0xFFB98BA8, 0xFF7F6591, 0xFF4A4270, 0xFF1D2242};
    private static final int[] DAY = {0xFF1565B8, 0xFF4FA3E0, 0xFFBFE6F5, 0xFFFFFBE8, 0xFF8DB6D4, 0xFF4F86AD, 0xFF2A5C80, 0xFF0F2E45};
    private static final int[] SUNSET = {0xFF33205F, 0xFFC2507A, 0xFFFFA36B, 0xFFFFE0B0, 0xFFA5507F, 0xFF6E3470, 0xFF431F58, 0xFF1C0F33};
    private static final int[] NIGHT = {0xFF050B24, 0xFF14255A, 0xFF3E5A9C, 0xFFF3F1E4, 0xFF34508A, 0xFF203568, 0xFF122148, 0xFF060C20};

    static Bitmap draw(int w, int h, int hour) {
        boolean night = hour >= 20 || hour < 5;
        int[] k = night ? NIGHT : hour < 9 ? MORNING : hour < 17 ? DAY : SUNSET;
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.scale(w / 1600f, h / 900f);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        Random r = new Random(7);

        p.setShader(new LinearGradient(0, 0, 0, 620, new int[]{k[0], k[1], k[2]}, new float[]{0, .6f, 1}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, 1600, 900, p);
        p.setShader(null);
        if (night) for (int i = 0; i < 170; i++) {
            p.setColor(Color.argb(90 + r.nextInt(165), 255, 255, 255));
            c.drawCircle(r.nextFloat() * 1600, r.nextFloat() * 430, .7f + r.nextFloat() * 1.7f, p);
        }
        float sx = 1010, sy = night ? 150 : hour >= 9 && hour < 17 ? 130 : 250;
        p.setShader(new RadialGradient(sx, sy, 380, (k[3] & 0xFFFFFF) | 0x90000000, k[3] & 0xFFFFFF, Shader.TileMode.CLAMP));
        c.drawCircle(sx, sy, 380, p);
        p.setShader(null); p.setColor(k[3]); c.drawCircle(sx, sy, 58, p);
        if (night) { p.setColor(0x22405080); c.drawCircle(sx - 18, sy - 12, 13, p); c.drawCircle(sx + 20, sy + 16, 9, p); c.drawCircle(sx + 10, sy - 26, 6, p); }

        if (!night) { p.setColor(0x4DFFFFFF); cloud(c, p, 640, 120, 1); cloud(c, p, 1230, 215, .75f); cloud(c, p, 420, 262, .6f); }

        ridge(c, p, k[4], 455, 150, 7, 11, true);
        ridge(c, p, k[5], 540, 130, 6, 5, false);
        ridge(c, p, k[6], 625, 80, 9, 23, false);

        // lake, with the light lying across it
        p.setShader(new LinearGradient(0, 640, 0, 900, k[1], k[6], Shader.TileMode.CLAMP));
        c.drawRect(0, 640, 1600, 900, p);
        p.setShader(null);
        for (int i = 0; i < 26; i++) {
            float y = 648 + i * 8, half = 30 + i * 5 + r.nextInt(40);
            p.setColor((k[3] & 0xFFFFFF) | (90 - i * 3) << 24);
            c.drawRoundRect(new RectF(sx - half, y, sx + half, y + 3), 2, 2, p);
        }
        // shore and pines
        p.setColor(k[7]);
        Path s = new Path();
        s.moveTo(0, 800); s.cubicTo(320, 770, 520, 850, 820, 846); s.cubicTo(1120, 842, 1300, 780, 1600, 796); s.lineTo(1600, 900); s.lineTo(0, 900); s.close();
        c.drawPath(s, p);
        for (int i = 0; i < 9; i++) { pine(c, p, 8 + i * 34, 822, 110 + r.nextInt(130)); pine(c, p, 1592 - i * 36, 822, 110 + r.nextInt(150)); }
        // darken the top left a little so the clock always reads well
        p.setShader(new RadialGradient(200, 120, 700, 0x66000020, 0x00000020, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, 1600, 900, p);
        p.setShader(new LinearGradient(0, 790, 0, 900, 0, 0x80000010, Shader.TileMode.CLAMP));
        c.drawRect(0, 790, 1600, 900, p);
        return b;
    }

    private static void ridge(Canvas c, Paint p, int color, float base, float height, int peaks, int seed, boolean snow) {
        Random r = new Random(seed);
        Path m = new Path(), caps = new Path();
        m.moveTo(-50, 900); m.lineTo(-50, base);
        float step = 1700f / peaks;
        for (int i = 0; i < peaks; i++) {
            float x = -50 + i * step, top = base - height * (.55f + .75f * r.nextFloat()), px = x + step * (.4f + .2f * r.nextFloat());
            m.lineTo(px, top); m.lineTo(x + step, base - height * .15f * r.nextFloat());
            float d = height * .3f, l = (px - x) * .27f;
            caps.moveTo(px, top); caps.lineTo(px - l, top + d); caps.lineTo(px - l * .4f, top + d * .75f); caps.lineTo(px, top + d * 1.15f); caps.lineTo(px + l * .45f, top + d * .7f); caps.lineTo(px + l, top + d); caps.close();
        }
        m.lineTo(1700, 900); m.close();
        p.setColor(color); c.drawPath(m, p);
        if (snow) { c.save(); c.clipPath(m); p.setColor(0x66FFFFFF); c.drawPath(caps, p); c.restore(); }
    }

    private static void cloud(Canvas c, Paint p, float x, float y, float k) {
        Path u = new Path();
        u.addRoundRect(new RectF(x - 130 * k, y, x + 130 * k, y + 34 * k), 17 * k, 17 * k, Path.Direction.CW);
        Path a = new Path(); a.addCircle(x - 34 * k, y + 2 * k, 38 * k, Path.Direction.CW); u.op(a, Path.Op.UNION);
        a.reset(); a.addCircle(x + 34 * k, y + 8 * k, 28 * k, Path.Direction.CW); u.op(a, Path.Op.UNION);
        c.drawPath(u, p);
    }

    private static void pine(Canvas c, Paint p, float x, float y, float h) {
        Path t = new Path();
        for (int i = 0; i < 4; i++) {
            float top = y - h + i * h * .2f, w = h * (.1f + i * .05f);
            t.moveTo(x, top); t.lineTo(x + w, top + h * .36f); t.lineTo(x - w, top + h * .36f); t.close();
        }
        t.addRect(x - 3, y - h * .1f, x + 3, y + 20, Path.Direction.CW);
        c.drawPath(t, p);
    }
}
