package home.cleantv;

import android.graphics.*;
import java.util.Random;

/** The backgrounds. The mountain lake follows the time of day; the others stay as they are. */
final class Scene {
    // sky top, sky middle, horizon, sun or moon, far, middle, near, shore
    private static final int[] MORNING = {0xFF3C5A9A, 0xFFE59AA0, 0xFFFFD9A8, 0xFFFFF3D6, 0xFFB98BA8, 0xFF7F6591, 0xFF4A4270, 0xFF1D2242};
    private static final int[] DAY = {0xFF1565B8, 0xFF4FA3E0, 0xFFBFE6F5, 0xFFFFFBE8, 0xFF8DB6D4, 0xFF4F86AD, 0xFF2A5C80, 0xFF0F2E45};
    private static final int[] SUNSET = {0xFF33205F, 0xFFC2507A, 0xFFFFA36B, 0xFFFFE0B0, 0xFFA5507F, 0xFF6E3470, 0xFF431F58, 0xFF1C0F33};
    private static final int[] NIGHT = {0xFF050B24, 0xFF14255A, 0xFF3E5A9C, 0xFFF3F1E4, 0xFF34508A, 0xFF203568, 0xFF122148, 0xFF060C20};

    static final String[] NAMES = {"Mountains", "Aurora", "Beach", "City", "Space", "Desert"};

    static Bitmap draw(int w, int h, int which, int hour) {
        if (which == 0) return mountains(w, h, hour);
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.scale(w / 1600f, h / 900f);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        switch (which) {
            case 1: aurora(c, p); break;
            case 2: beach(c, p); break;
            case 3: city(c, p); break;
            case 4: space(c, p); break;
            default: desert(c, p);
        }
        p.setShader(new RadialGradient(200, 120, 700, 0x55000018, 0x00000018, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, 1600, 900, p);
        return b;
    }

    private static void sky(Canvas c, Paint p, float bottom, int... k) {
        p.setShader(new LinearGradient(0, 0, 0, bottom, k, null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, 1600, 900, p);
        p.setShader(null);
    }

    private static void stars(Canvas c, Paint p, int n, float bottom) {
        Random r = new Random(3);
        for (int i = 0; i < n; i++) {
            p.setColor(Color.argb(70 + r.nextInt(185), 255, 255, 255));
            c.drawCircle(r.nextFloat() * 1600, r.nextFloat() * bottom, .6f + r.nextFloat() * r.nextFloat() * 2.4f, p);
        }
    }

    private static void glow(Canvas c, Paint p, float x, float y, float r, int color) {
        p.setShader(new RadialGradient(x, y, r, color, color & 0xFFFFFF, Shader.TileMode.CLAMP));
        c.drawCircle(x, y, r, p);
        p.setShader(null);
    }

    private static void aurora(Canvas c, Paint p) {
        sky(c, p, 900, 0xFF030A1C, 0xFF08263C, 0xFF0E4A55);
        stars(c, p, 200, 600);
        int[] glow = {0x2A3DFFB0, 0x2438F0D0, 0x20A05CFF};
        for (int band = 0; band < 3; band++) for (int x = -20; x < 1620; x += 5) {
            float t = x / 1600f, y = 330 + band * 75 + (float) (Math.sin(t * 6 + band * 1.7) * 75 + Math.sin(t * 15 + band) * 22);
            float tall = 230 + (float) (Math.sin(t * 38 + band * 2) * 45 + Math.sin(t * 91) * 22);
            p.setShader(new LinearGradient(0, y - tall, 0, y + 30, new int[]{glow[band] & 0xFFFFFF, glow[band] | 0x60000000, glow[band] & 0xFFFFFF}, new float[]{0, .85f, 1}, Shader.TileMode.CLAMP));
            c.drawRect(x, y - tall, x + 5, y + 30, p);
        }
        p.setShader(null);
        ridge(c, p, 0xFF0C2F40, 680, 130, 7, 4, true);
        ridge(c, p, 0xFF071C2B, 770, 90, 9, 9, false);
        p.setColor(0xFF030D17); c.drawRect(0, 845, 1600, 900, p);
        Random r = new Random(5);
        for (int i = 0; i < 46; i++) pine(c, p, i * 36 - 10, 862, 70 + r.nextInt(95));
    }

    private static void beach(Canvas c, Paint p) {
        sky(c, p, 560, 0xFF1D4E9E, 0xFFEF6F87, 0xFFFFC46B);
        glow(c, p, 1000, 500, 460, 0xB0FFE9A8);
        p.setColor(0xFFFFF0BE); c.drawCircle(1000, 500, 84, p);
        p.setColor(0x40FFFFFF); cloud(c, p, 700, 150, 1.1f); cloud(c, p, 1290, 250, .8f); cloud(c, p, 400, 300, .6f);
        p.setShader(new LinearGradient(0, 545, 0, 800, 0xFFF08A72, 0xFF12618A, Shader.TileMode.CLAMP));
        c.drawRect(0, 545, 1600, 900, p); p.setShader(null);
        Random r = new Random(8);
        for (int i = 0; i < 26; i++) {
            float y = 552 + i * 9, half = 60 + r.nextInt(70) + i * 3;
            p.setColor(Color.argb(150 - i * 5, 255, 236, 180)); c.drawRoundRect(new RectF(1000 - half, y, 1000 + half, y + 3.5f), 2, 2, p);
        }
        Path s = new Path();
        s.moveTo(0, 770); s.cubicTo(400, 800, 700, 860, 1050, 830); s.cubicTo(1300, 808, 1450, 790, 1600, 800); s.lineTo(1600, 900); s.lineTo(0, 900); s.close();
        c.save(); c.translate(0, -12); p.setColor(0xCCFFFFFF); c.drawPath(s, p); c.restore();
        p.setColor(0xFFE0A878); c.drawPath(s, p);
        palm(c, p, 60, 890, 1.15f, 1); palm(c, p, 1560, 900, 1.3f, -1); palm(c, p, 1450, 890, .85f, -1);
    }

    private static void palm(Canvas c, Paint p, float x, float y, float k, int lean) {
        c.save(); c.translate(x, y); c.scale(k * lean, k);
        p.setColor(0xFF2B1636);
        Path t = new Path();
        t.moveTo(-12, 0); t.quadTo(-4, -260, 70, -480); t.lineTo(84, -476); t.quadTo(20, -250, 14, 0); t.close();
        c.drawPath(t, p);
        for (int a : new int[]{-172, -140, -105, -70, -38, -8, 22, 158}) {
            c.save(); c.translate(77, -478); c.rotate(a);
            Path f = new Path(); f.moveTo(0, 0); f.quadTo(95, -46, 205, 26); f.quadTo(100, 4, 0, 10); f.close();
            if (Math.abs(a) > 90) c.scale(1, -1);
            c.drawPath(f, p); c.restore();
        }
        c.restore();
    }

    private static void city(Canvas c, Paint p) {
        sky(c, p, 760, 0xFF0B0F33, 0xFF3A2370, 0xFFD0568C);
        stars(c, p, 90, 330);
        glow(c, p, 1080, 200, 300, 0x70FFE8D0);
        p.setColor(0xFFFFEFDC); c.drawCircle(1080, 200, 52, p);
        int[] wall = {0xFF5A3580, 0xFF33205E, 0xFF140F2E};
        for (int row = 0; row < 3; row++) {
            Random r = new Random(20 + row);
            for (float x = -20; x < 1600; ) {
                float w = 62 + r.nextInt(70), h = 250 - row * 40 + r.nextInt(230 - row * 30), top = 800 - h + row * 30;
                p.setColor(wall[row]); c.drawRect(x, top, x + w, 900, p);
                if (r.nextInt(4) == 0) { c.drawRect(x + w / 2 - 2, top - 45, x + w / 2 + 2, top, p); c.drawRect(x + w * .25f, top - 16, x + w * .75f, top, p); }
                if (row > 0) for (float wy = top + 14; wy < 890; wy += 20) for (float wx = x + 10; wx < x + w - 12; wx += 16) if (r.nextInt(100) < 38) {
                    p.setColor(r.nextInt(5) == 0 ? 0xFF8FE3FF : row == 1 ? 0xB0FFC870 : 0xFFFFD98A); c.drawRect(wx, wy, wx + 7, wy + 10, p);
                }
                x += w + 5;
            }
        }
    }

    private static void space(Canvas c, Paint p) {
        sky(c, p, 900, 0xFF05030F, 0xFF120A2E, 0xFF070414);
        glow(c, p, 520, 640, 620, 0x66662BC0); glow(c, p, 860, 420, 480, 0x55D0408A); glow(c, p, 1420, 780, 520, 0x502A7BE0); glow(c, p, 300, 380, 360, 0x402AA0C0);
        stars(c, p, 420, 900);
        RectF ring = new RectF(780, 175, 1300, 285);
        c.save(); c.translate(715, 165); c.scale(.72f, .72f); c.translate(-1040, -230); c.rotate(-16, 1040, 230);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(20); p.setColor(0xFFC79A72); c.drawArc(ring, 180, 180, false, p);
        p.setStyle(Paint.Style.FILL);
        p.setShader(new LinearGradient(930, 120, 1150, 340, 0xFFFFDCA6, 0xFF8A3F66, Shader.TileMode.CLAMP)); c.drawCircle(1040, 230, 132, p); p.setShader(null);
        Path disc = new Path(); disc.addCircle(1040, 230, 132, Path.Direction.CW);
        c.save(); c.clipPath(disc); p.setColor(0x30703050); c.drawRect(900, 165, 1180, 185, p); c.drawRect(900, 262, 1180, 292, p); p.setColor(0x28FFFFFF); c.drawRect(900, 200, 1180, 216, p); c.restore();
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(20); p.setColor(0xFFF0CDA0); c.drawArc(ring, 0, 180, false, p);
        p.setStyle(Paint.Style.FILL); c.restore();
        p.setShader(new RadialGradient(760, 1330, 640, new int[]{0xFF1A2F6A, 0xFF2F62B8, 0xFF9AD8FF}, new float[]{0, .9f, 1}, Shader.TileMode.CLAMP));
        c.drawCircle(760, 1470, 640, p); p.setShader(null);
    }

    private static void desert(Canvas c, Paint p) {
        sky(c, p, 640, 0xFF2A5F8F, 0xFFF0A36A, 0xFFFFDC9A);
        glow(c, p, 1060, 210, 360, 0x90FFF2C8); p.setColor(0xFFFFF6DA); c.drawCircle(1060, 210, 62, p);
        mesa(c, p, 0xFFD98A62, 90, 330, 330, 620); mesa(c, p, 0xFFD98A62, 700, 390, 210, 620); mesa(c, p, 0xFFD98A62, 1250, 310, 300, 620);
        mesa(c, p, 0xFFB4583F, -60, 440, 300, 720); mesa(c, p, 0xFFB4583F, 480, 480, 170, 720); mesa(c, p, 0xFFB4583F, 1010, 450, 230, 720);
        int[] sand = {0xFFC96B42, 0xFFA34A33, 0xFF6B2A2A};
        for (int i = 0; i < 3; i++) {
            Path s = new Path(); float y = 640 + i * 78;
            s.moveTo(0, y + 20); s.cubicTo(300 + i * 90, y - 60, 620, y + 70, 900 + i * 60, y + 10); s.cubicTo(1200, y - 50, 1400, y + 30, 1600, y - 20); s.lineTo(1600, 900); s.lineTo(0, 900); s.close();
            p.setColor(sand[i]); c.drawPath(s, p);
        }
        cactus(c, p, 46, 860, 1.5f); cactus(c, p, 1556, 870, 1.9f); cactus(c, p, 1480, 850, .9f);
    }

    private static void mesa(Canvas c, Paint p, int color, float x, float top, float w, float base) {
        Path m = new Path();
        m.moveTo(x - 60, base + 60); m.lineTo(x - 8, top + 95); m.lineTo(x + 6, top); m.lineTo(x + w - 6, top); m.lineTo(x + w + 8, top + 95); m.lineTo(x + w + 60, base + 60); m.close();
        p.setColor(color); c.drawPath(m, p);
        c.save(); c.clipPath(m); p.setColor(0x22501020);
        c.drawRect(x - 60, top + 34, x + w + 60, top + 46, p); c.drawRect(x - 60, top + 88, x + w + 60, top + 96, p); c.drawRect(x - 60, top, x + w * .3f, base + 60, p);
        c.restore();
    }

    private static void cactus(Canvas c, Paint p, float x, float y, float k) {
        p.setColor(0xFF1F2F2A);
        c.drawRoundRect(new RectF(x - 12 * k, y - 150 * k, x + 12 * k, y + 30), 12 * k, 12 * k, p);
        for (int d = -1; d < 2; d += 2) {
            float a = x + d * 38 * k, t = y - (d < 0 ? 112 : 128) * k, b = y - (d < 0 ? 52 : 70) * k;
            c.drawRoundRect(new RectF(a - 8 * k, t, a + 8 * k, b), 8 * k, 8 * k, p);
            c.drawRoundRect(new RectF(Math.min(x, a) - 8 * k, b - 16 * k, Math.max(x, a) + 8 * k, b), 8 * k, 8 * k, p);
        }
    }

    private static Bitmap mountains(int w, int h, int hour) {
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
