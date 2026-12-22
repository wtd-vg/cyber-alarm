package vn.wtd.cyberalarm;

import java.util.Random;

/**
 * Vẽ tranh phong cảnh cho tin không có ảnh. Mỗi loại tin một nhóm cảnh, mỗi tin (seed) một bức riêng:
 * việc làm là thành phố, cầu dây văng hoặc hồ có tháp; tin tức là hải đăng canh biển, bão, thuyền đêm;
 * thi đấu là đỉnh núi cắm cờ; sự kiện là đèn trời; khoá học là con đường; bài học là lều, nhà gỗ, cây đơn độc.
 *
 * Java thuần, không dùng gì của Android: vẽ qua Pen, nên tools/preview/ScenePreview.java vẽ thử được trên máy tính.
 * Toạ độ: rộng luôn là 1000, cao tuỳ tỉ lệ màn hình. Chữ nằm ở nửa dưới nên mọi thứ đáng xem nằm trong khoảng 12% tới 56%.
 */
final class Scene {
    /** Cây bút: bản Android vẽ lên Canvas, bản máy tính vẽ lên ảnh AWT. Màu dạng ARGB. */
    interface Pen {
        /** Dải màu dọc phủ kín một khung chữ nhật. */
        void vertical(float x, float y, float w, float h, int[] colors, float[] stops);

        /** Quầng sáng tròn, tắt dần ra ngoài. */
        void glow(float cx, float cy, float r, int color);

        void circle(float cx, float cy, float r, int color);

        /** Đa giác tô kín, xy là x0,y0,x1,y1… */
        void poly(float[] xy, int color);

        void line(float x0, float y0, float x1, float y1, float width, int color);
    }

    private static final int W = 1000;

    /** Bảng màu một buổi: bốn màu trời từ trên xuống, quầng sáng, ba lớp bóng từ xa tới gần, sương, đèn. */
    private static final int[][] PALETTES = {
            // hoàng hôn tím cam
            {0xFF171A4A, 0xFF4B2F7C, 0xFFC4577A, 0xFFFFB066, 0xFFFFD27A, 0xFF8A4A7C, 0xFF4C2B63, 0xFF1B1434, 0xFFE58A80, 0xFFFFCF7A},
            // giờ xanh
            {0xFF07122E, 0xFF14366B, 0xFF3A74A8, 0xFFE8D9B8, 0xFFFFE9C8, 0xFF4B7CA3, 0xFF23486D, 0xFF0A1A33, 0xFF9CC3D6, 0xFFFFD58A},
            // rạng đông xanh ngọc
            {0xFF06202B, 0xFF0F4A55, 0xFF3F8F84, 0xFFFFD9A0, 0xFFFFE3B0, 0xFF549389, 0xFF245E5E, 0xFF08262C, 0xFFAEDCC6, 0xFFFFE19A},
            // hồng sớm mai
            {0xFF2A1238, 0xFF6B2A5A, 0xFFD0607A, 0xFFFFC9A8, 0xFFFFE0CC, 0xFF9A4F72, 0xFF592C54, 0xFF200F2C, 0xFFF4A9A4, 0xFFFFD79A},
            // đêm sâu
            {0xFF050817, 0xFF0B1638, 0xFF1C2F63, 0xFF5266A3, 0xFFD5DFFF, 0xFF34457C, 0xFF1B2852, 0xFF080D20, 0xFF7C8FC6, 0xFFFFCB73},
            // đêm cực quang
            {0xFF030D14, 0xFF07283A, 0xFF10574F, 0xFF4FA57C, 0xFFC8FFDC, 0xFF2D6E66, 0xFF144047, 0xFF05151B, 0xFF7FD0B0, 0xFFFFD27A},
    };

    private final Pen g;
    private final Random r;
    private final float H;
    private int[] p;

    private Scene(Pen g, long seed, float height) {
        this.g = g;
        this.r = new Random(seed * 2654435761L);
        this.H = height;
        for (int i = 0; i < 4; i++) r.nextInt();
    }

    /** Màu trời trên cùng của bức tranh, dùng làm nền chờ trong lúc tranh đang được vẽ. */
    static int[] skyOf(String kind, int seed) {
        int[] p = PALETTES[palette(kind, seed)];
        return new int[]{p[0], p[1], 0xFF05060C};
    }

    /** Số thứ tự cảnh trong nhóm của loại tin (việc làm, tin tức, bài học có 3 cảnh; loại khác 1 cảnh). */
    static int variant(String kind, int seed) {
        boolean three = "job".equals(kind) || "news".equals(kind) || "lesson".equals(kind);
        return three ? ((seed >>> 2) & 0xFF) % 3 : 0;
    }

    /** Seed gần seed gốc nhất mà cảnh khác lastVariant và bảng màu khác lastPalette, để hai tin kề nhau không giống nhau. */
    static int vary(String kind, int seed, int lastVariant, int lastPalette) {
        for (int k = 0; k < 24; k++) {
            int s = seed + (k % 3) * 4 + (k / 3) * 36;
            boolean sameScene = variant(kind, s) == lastVariant && ("job".equals(kind) || "news".equals(kind));
            if (!sameScene && palette(kind, s) != lastPalette) return s;
        }
        return seed;
    }

    static int palette(String kind, int seed) {
        int s = (seed >>> 5) & 0xFFFF;
        int[] pick;
        switch (kind == null ? "" : kind) {
            case "job": pick = new int[]{0, 1, 2, 3, 4}; break;
            case "talent": pick = new int[]{0, 3, 1}; break;
            case "event": pick = new int[]{4, 0, 3}; break;
            case "course": pick = new int[]{2, 3, 0}; break;
            case "lesson": pick = new int[]{1, 5, 4, 3}; break;
            case "alarm": pick = new int[]{3}; break;
            default: pick = new int[]{4, 5, 1}; break; // tin tức: biển đêm
        }
        return pick[s % pick.length];
    }

    /** Vẽ bức tranh của một tin. height tính theo đơn vị rộng 1000. */
    static void draw(Pen g, String kind, int seed, float height) {
        Scene s = new Scene(g, seed, height);
        s.p = PALETTES[palette(kind, seed)];
        int v = variant(kind, seed);
        switch (kind == null ? "" : kind) {
            case "job":
                if (v == 0) s.skyline();
                else if (v == 1) s.lakeTower();
                else s.bridge();
                break;
            case "talent": s.summit(); break;
            case "event": s.lanterns(); break;
            case "course": s.road(); break;
            case "lesson":
                if (v == 0) s.tent();
                else if (v == 1) s.cabin();
                else s.loneTree();
                break;
            case "alarm": s.sunrise(); break;
            default:
                if (v == 0) s.lighthouse();
                else if (v == 1) s.storm();
                else s.nightBoat();
        }
    }

    // ---------- Các cảnh ----------

    private void skyline() {
        float hz = H * 0.50f;
        sky(hz);
        stars(110, H * 0.22f);
        float sx = 250 + rnd() * 500;
        g.glow(sx, hz - 60, 620, a(p[4], 0xB0));
        g.circle(sx, hz - 120, 92, mix(p[4], 0xFFFFFFFF, 0.45f));
        clouds(H * 0.20f, H * 0.36f, 4);
        buildings(hz + 10, 70, 170, p[5], 0f);
        fog(hz + 10, 120);
        buildings(hz + 90, 96, 270, p[6], 0.16f);
        fog(hz + 110, 130);
        buildings(hz + 210, 128, 380, p[7], 0.34f);
        ground(hz + 420);
    }

    private void buildings(float base, float bw, float bh, int color, float lit) {
        float x = -30 - rnd() * 40;
        while (x < W) {
            float w = bw * (0.7f + rnd() * 0.8f), h = bh * (0.35f + rnd() * 0.95f), top = base - h;
            rect(x, top, w + 1, H - top, color);
            float k = rnd();
            if (k < 0.18f) { // ăng-ten
                g.line(x + w * 0.5f, top, x + w * 0.5f, top - 40 - rnd() * 60, 5, color);
            } else if (k < 0.40f) { // tầng thượng giật cấp
                rect(x + w * 0.2f, top - 28, w * 0.6f, 30, color);
            } else if (k < 0.50f) { // mái vát
                g.poly(new float[]{x, top + 1, x + w, top + 1, x + w, top - w * 0.4f}, color);
            }
            if (lit > 0) {
                float step = bw * 0.20f;
                for (float yy = top + step; yy < base + H * 0.16f; yy += step * 1.25f) {
                    for (float xx = x + step * 0.6f; xx < x + w - step * 0.7f; xx += step) {
                        if (rnd() < lit) {
                            int c = rnd() < 0.82f ? p[9] : 0xFFA8E6FF;
                            float dim = Math.max(0, Math.min(1, 1.25f - (yy - base + bh * 0.3f) / (H * 0.15f)));
                            rect(xx, yy, step * 0.42f, step * 0.62f, a(c, (int) ((90 + r.nextInt(150)) * dim)));
                        }
                    }
                }
            }
            x += w + (rnd() < 0.3f ? rnd() * bw * 0.2f : 0);
        }
    }

    /** Hồ giữa phố lúc chạng vạng, tháp cổ trên gò, bóng đổ xuống nước. */
    private void lakeTower() {
        float hz = H * 0.47f;
        sky(hz);
        stars(90, H * 0.2f);
        float sx = rnd() < 0.5f ? 230 + rnd() * 120 : 680 + rnd() * 120;
        g.glow(sx, hz - 40, 640, a(p[4], 0xB8));
        g.circle(sx, hz - 170, 78, mix(p[4], 0xFFFFFFFF, 0.5f));
        clouds(H * 0.17f, H * 0.33f, 4);
        buildings(hz, 60, 120, mix(p[5], p[3], 0.25f), 0f);
        treeline(hz + 6, 58, mix(p[6], p[5], 0.4f));
        fog(hz, 70);
        water(hz + 6);
        reflection(sx, hz + 6, 130, a(p[4], 255));

        float cx = 500 + (rnd() - 0.5f) * 240, by = hz + 74;
        int c = p[7];
        // gò cỏ và cây
        g.poly(new float[]{cx - 270, by + 26, cx - 200, by - 4, cx - 90, by - 18, cx + 90, by - 18, cx + 210, by - 2, cx + 280, by + 26}, c);
        bush(cx - 190, by - 14, 56, c);
        bush(cx - 238, by + 2, 40, c);
        bush(cx + 196, by - 10, 62, c);
        bush(cx + 244, by + 4, 36, c);
        // tháp: ba tầng, có vòm cửa sáng đèn
        tier(cx, by - 14, 210, 92, 3, c);
        roof(cx, by - 106, 236, 24, c);
        tier(cx, by - 126, 150, 74, 3, c);
        roof(cx, by - 200, 174, 22, c);
        tier(cx, by - 218, 74, 48, 1, c);
        g.poly(new float[]{cx - 56, by - 262, cx - 44, by - 270, cx, by - 312, cx + 44, by - 270, cx + 56, by - 262}, c);
        g.line(cx, by - 306, cx, by - 336, 6, c);
        // bóng dưới nước
        for (int i = 0; i < 26; i++) {
            float y = by + 34 + i * 11, w = 110 * (1 - i / 34f);
            g.line(cx - w + rnd() * 30, y, cx + w - rnd() * 30, y, 5, a(c, 150 - i * 5));
        }
        for (int i = 0; i < 9; i++) g.line(cx - 20 - rnd() * 60, by + 50 + i * 22, cx + 20 + rnd() * 60, by + 50 + i * 22, 3, a(p[9], 110 - i * 9));
    }

    private void tier(float cx, float bottom, float w, float h, int arches, int c) {
        rect(cx - w / 2, bottom - h, w, h + 2, c);
        float slot = w / arches;
        for (int i = 0; i < arches; i++) {
            float ax = cx - w / 2 + slot * (i + 0.5f), aw = slot * 0.24f, ah = h * 0.58f;
            g.glow(ax, bottom - ah * 0.5f, aw * 3.2f, a(p[9], 0x66));
            rect(ax - aw, bottom - ah + aw, aw * 2, ah - aw, p[9]);
            g.circle(ax, bottom - ah + aw, aw, p[9]);
        }
    }

    private void roof(float cx, float y, float w, float h, int c) {
        g.poly(new float[]{cx - w / 2 - 12, y - 8, cx - w / 2 + 6, y + 6, cx + w / 2 - 6, y + 6, cx + w / 2 + 12, y - 8,
                cx + w / 2 - 34, y - h, cx - w / 2 + 34, y - h}, c);
    }

    /** Cầu dây văng nhiều trụ bắc qua sông. */
    private void bridge() {
        float hz = H * 0.46f;
        sky(hz);
        stars(100, H * 0.2f);
        float sx = 300 + rnd() * 400;
        g.glow(sx, hz - 20, 680, a(p[4], 0xC0));
        g.circle(sx, hz - 60, 104, mix(p[4], 0xFFFFFFFF, 0.5f));
        clouds(H * 0.17f, H * 0.34f, 5);
        ridge(hz - 6, 90, mix(p[5], p[3], 0.35f));
        fog(hz - 10, 70);
        buildings(hz + 6, 44, 74, mix(p[5], p[6], 0.35f), 0f);
        water(hz + 4);
        reflection(sx, hz + 4, 150, a(p[4], 255));

        int c = p[7];
        float deckL = hz + 66, deckR = hz - 26; // cầu chạy xa dần về bên phải
        float[] xs = {70, 350, 575, 755, 900};
        float[] hs = {330, 262, 210, 168, 136};
        for (int i = 0; i < xs.length; i++) {
            float t = xs[i] / W, dy = deckL + (deckR - deckL) * t, h = hs[i], x = xs[i], s = h / 330f;
            // trụ hình chữ A
            g.poly(new float[]{x - 34 * s, dy + 96 * s, x - 22 * s, dy + 96 * s, x + 5 * s, dy - h, x - 5 * s, dy - h}, c);
            g.poly(new float[]{x + 34 * s, dy + 96 * s, x + 22 * s, dy + 96 * s, x - 5 * s, dy - h, x + 5 * s, dy - h}, c);
            for (int k = 1; k <= 9; k++) {
                float reach = k * 15.5f * s * 1.02f, top = dy - h + k * 9 * s;
                g.line(x, top, x - reach, dy + (deckL - deckR) * reach / W, 2.2f * s + 0.8f, a(c, 215));
                g.line(x, top, x + reach, dy - (deckL - deckR) * reach / W, 2.2f * s + 0.8f, a(c, 215));
            }
            g.glow(x, dy - h, 30 * s + 8, a(0xFFFF6B5A, 0xCC));
            g.circle(x, dy - h, 5 * s + 1.5f, 0xFFFFC2B0);
        }
        g.poly(new float[]{0, deckL - 10, W, deckR - 5, W, deckR + 5, 0, deckL + 16}, c);
        for (int i = 0; i < 34; i++) { // đèn cầu và đèn xe
            float x = i * 30 + rnd() * 12, y = deckL + (deckR - deckL) * x / W - 12 + 6 * x / W;
            g.circle(x, y, 3.6f - 2f * x / W, a(p[9], 230));
            float wy = deckL + 74 + rnd() * rnd() * 170, half = 5 + rnd() * 12;
            g.line(x - half, wy, x + half, wy, 3, a(p[9], 90 - (int) ((wy - deckL) * 0.3f)));
        }
        // thuyền chài gần bờ
        boat(660 + rnd() * 160, hz + 190, 1.1f, c, false);
    }

    /** Đỉnh núi cắm cờ, người leo để lại ánh đèn. */
    private void summit() {
        float hz = H * 0.52f;
        sky(hz);
        stars(120, H * 0.24f);
        float sx = rnd() < 0.5f ? 200 + rnd() * 120 : 700 + rnd() * 120;
        g.glow(sx, hz - 120, 700, a(p[4], 0xB8));
        g.circle(sx, hz - 210, 96, mix(p[4], 0xFFFFFFFF, 0.5f));
        clouds(H * 0.16f, H * 0.30f, 3);
        ridge(hz - 60, 210, mix(p[5], p[3], 0.42f));
        fog(hz - 10, 110);
        ridge(hz + 40, 180, p[5]);
        fog(hz + 90, 120);
        // núi chính
        float px = 500 + (sx < 500 ? 110 : -110) + (rnd() - 0.5f) * 60, py = H * 0.305f;
        int c = p[6];
        float[] left = jag(px, py, -160, H * 0.74f, 30), right = jag(px, py, W + 160, H * 0.74f, 30);
        float[] all = new float[left.length + right.length + 4];
        int n = 0;
        for (int i = left.length - 2; i >= 0; i -= 2) { all[n++] = left[i]; all[n++] = left[i + 1]; }
        for (float v : right) all[n++] = v;
        all[n++] = W + 160; all[n++] = H; all[n++] = -160; all[n] = H;
        g.poly(all, c);
        // sườn khuất nắng
        boolean lightLeft = sx < px;
        float[] shade = lightLeft ? right : left;
        float[] sh = new float[shade.length + 4];
        System.arraycopy(shade, 0, sh, 0, shade.length);
        sh[shade.length] = px + (lightLeft ? 60 : -60); sh[shade.length + 1] = H * 0.74f;
        sh[shade.length + 2] = px + (lightLeft ? -30 : 30); sh[shade.length + 3] = py + (H * 0.74f - py) * 0.42f;
        g.poly(sh, mix(c, 0xFF000000, 0.32f));
        // tuyết trên đỉnh
        g.poly(new float[]{px, py, px - 62, py + 96, px - 36, py + 84, px - 20, py + 122, px + 4, py + 90, px + 26, py + 128, px + 40, py + 88, px + 66, py + 104},
                mix(p[4], 0xFFFFFFFF, 0.55f));
        // cờ
        g.line(px, py + 6, px, py - 92, 6, 0xFFFFF4E0);
        g.poly(new float[]{px + 2, py - 92, px + 74, py - 78, px + 58, py - 62, px + 76, py - 42, px + 2, py - 48}, 0xFFFF6B4A);
        // vệt đèn của đoàn người leo
        float lx = px + (lightLeft ? -30 : 30), ly = py + 150;
        for (int i = 0; i < 8; i++) {
            g.glow(lx, ly, 26, a(p[9], 0xAA));
            g.circle(lx, ly, 4.4f, 0xFFFFF0C8);
            lx += (lightLeft ? -1 : 1) * (22 + rnd() * 26) * (i % 3 == 2 ? -0.7f : 1);
            ly += 34 + rnd() * 18;
        }
        fog(H * 0.63f, 130);
        pines(H * 0.68f, 26, 130, p[7]);
        ground(H * 0.68f);
    }

    /** Đèn trời thả lên từ bờ nước. */
    private void lanterns() {
        float hz = H * 0.52f;
        sky(hz);
        stars(150, H * 0.34f);
        moon(180 + rnd() * 120, H * 0.17f, 58);
        ridge(hz - 40, 200, mix(p[5], p[3], 0.2f));
        fog(hz, 100);
        ridge(hz + 26, 120, p[6]);
        g.glow(500, hz + 40, 520, a(p[9], 0x50));
        water(hz + 60);
        for (int i = 0; i < 46; i++) {
            float d = rnd(), s = 0.22f + d * d * 0.95f;
            float x = 40 + rnd() * 920, y = H * 0.12f + (1 - rnd() * rnd()) * (hz - H * 0.10f) * (0.35f + 0.65f * rnd());
            lantern(x, y, s);
            if (y > hz - 260) g.line(x, hz + 90 + (hz - y) * 0.5f, x, hz + 90 + (hz - y) * 0.5f + 46 * s + 14, 9 * s + 2, a(p[9], (int) (50 + 90 * s)));
        }
        lantern(650 + rnd() * 120, H * 0.25f, 1.5f);
        lantern(330 + rnd() * 90, H * 0.36f, 1.2f);
        // người đứng xem
        int c = p[7];
        g.poly(new float[]{0, H, 0, hz + 210, 180, hz + 192, 420, hz + 206, 640, hz + 190, W, hz + 214, W, H}, c);
        for (int i = 0; i < 7; i++) person(120 + i * 118 + rnd() * 50, hz + 200, 0.85f + rnd() * 0.35f, c, rnd() < 0.5f);
    }

    private void lantern(float x, float y, float s) {
        g.glow(x, y, 86 * s, a(p[9], 0x8C));
        float w = 24 * s, h = 34 * s;
        g.poly(new float[]{x - w * 0.72f, y + h, x + w * 0.72f, y + h, x + w, y - h * 0.5f, x + w * 0.6f, y - h, x - w * 0.6f, y - h, x - w, y - h * 0.5f}, 0xFFFFB04A);
        g.poly(new float[]{x - w * 0.5f, y + h, x + w * 0.5f, y + h, x + w * 0.6f, y - h * 0.1f, x - w * 0.6f, y - h * 0.1f}, 0xFFFFE9B0);
    }

    /** Con đường uốn lượn về phía mặt trời mọc. */
    private void road() {
        float hz = H * 0.40f;
        sky(hz);
        stars(50, H * 0.16f);
        float sx = 420 + rnd() * 160;
        g.glow(sx, hz, 740, a(p[4], 0xD0));
        g.circle(sx, hz - 40, 112, mix(p[4], 0xFFFFFFFF, 0.55f));
        clouds(H * 0.15f, H * 0.29f, 5);
        birds(sx + (sx < 500 ? 170 : -260), H * 0.25f);
        ridge(hz - 10, 170, mix(p[5], p[3], 0.45f));
        fog(hz + 10, 80);
        ridge(hz + 46, 110, mix(p[5], p[6], 0.3f));
        // đồi gần
        g.poly(hill(hz + 100, 60, 0.2f), mix(p[6], p[5], 0.35f));
        g.poly(hill(hz + 170, 70, 1.9f), p[6]);
        // đường: từ xa hẹp tới gần rộng, lượn hai nhịp
        int n = 40;
        float[] xy = new float[n * 4];
        float end = H * 0.80f, top = hz + 92, phase = rnd() < 0.5f ? 0 : 3.14f;
        for (int i = 0; i < n; i++) {
            float t = i / (n - 1f), y = top + (end - top) * t * t, w = 5 + 150 * t * t;
            float x = sx + (float) Math.sin(t * 6.6 + phase) * (30 + 190 * t) * (1 - t * 0.25f);
            xy[i * 2] = x - w; xy[i * 2 + 1] = y;
            xy[(2 * n - 1 - i) * 2] = x + w; xy[(2 * n - 1 - i) * 2 + 1] = y;
        }
        g.poly(xy, mix(p[4], p[6], 0.35f));
        for (int i = 6; i < n - 4; i += 2) { // vạch kẻ giữa đường
            float t = i / (n - 1f), t2 = (i + 0.8f) / (n - 1f);
            g.line(sx + (float) Math.sin(t * 6.6 + phase) * (30 + 190 * t) * (1 - t * 0.25f), top + (end - top) * t * t,
                    sx + (float) Math.sin(t2 * 6.6 + phase) * (30 + 190 * t2) * (1 - t2 * 0.25f), top + (end - top) * t2 * t2,
                    1 + 7 * t * t, a(0xFFFFFFFF, 190));
        }
        for (int i = 0; i < 16; i++) {
            float side = rnd() < 0.5f ? rnd() * 260 : W - rnd() * 260, y = hz + 170 + rnd() * 260;
            pine(side, y, 60 + (y - hz) * 0.34f, p[7]);
        }
    }

    private void lighthouse() {
        float hz = H * 0.52f;
        sky(hz);
        stars(180, H * 0.40f);
        boolean right = rnd() < 0.6f;
        float lx = right ? 720 + rnd() * 60 : 220 + rnd() * 60, ly = H * 0.335f;
        // hai luồng đèn quét
        float dir = right ? -1 : 1;
        beam(lx, ly, dir, 0.02f + rnd() * 0.1f, 0.085f, 0x86);
        beam(lx, ly, dir, 0.42f, 0.085f, 0x34);
        g.glow(lx, ly, 330, a(0xFFFFE9A8, 0xD8));
        ridge(hz - 6, 60, mix(p[6], p[5], 0.4f));
        water(hz);
        reflection(lx, hz + 60, 190, 0xFFFFDFA0);
        int c = p[7];
        float s = right ? 1 : -1, b = hz + 30;
        g.poly(new float[]{lx - 270 * s, b + 70, lx - 150 * s, b + 10, lx - 60 * s, b - 26, lx + 70 * s, b - 32, lx + 190 * s, b - 6,
                lx + 420 * s, b - 40, lx + 420 * s, b + 120, lx - 300 * s, b + 120}, c);
        tower(lx, b - 26, ly, c);
        house(lx + 96 * s, b - 26, c);
        boat(right ? 200 + rnd() * 120 : 680 + rnd() * 120, hz + 90, 1.25f, c, true);
    }

    private void tower(float x, float base, float lampY, int c) {
        float h = base - lampY - 26;
        g.poly(new float[]{x - 42, base + 4, x + 42, base + 4, x + 24, base - h, x - 24, base - h}, 0xFFF1E6D6);
        for (int i = 0; i < 3; i++) { // khoang đỏ
            float t0 = 0.12f + i * 0.31f, t1 = t0 + 0.155f;
            g.poly(new float[]{x - 42 + 18 * t0, base - h * t0, x + 42 - 18 * t0, base - h * t0, x + 42 - 18 * t1, base - h * t1, x - 42 + 18 * t1, base - h * t1}, 0xFFC4452F);
        }
        g.poly(new float[]{x + 6, base + 4, x + 42, base + 4, x + 24, base - h, x + 4, base - h}, 0x55000018); // mặt khuất
        rect(x - 36, base - h - 10, 72, 12, c);
        rect(x - 19, lampY - 22, 38, 40, 0xFFFFF6D8);
        g.line(x - 19, lampY - 22, x - 19, lampY + 18, 4, c);
        g.line(x + 19, lampY - 22, x + 19, lampY + 18, 4, c);
        g.poly(new float[]{x - 28, lampY - 20, x, lampY - 58, x + 28, lampY - 20}, c);
        g.line(x, lampY - 54, x, lampY - 82, 4, c);
    }

    private void beam(float x, float y, float dir, float angle, float half, int alpha) {
        // chồng nhiều lớp hẹp dần để mép luồng sáng mềm
        for (int k = 0; k < 5; k++) {
            float hw = half * (1 - k * 0.17f), len = 1150;
            float a0 = angle - hw, a1 = angle + hw;
            g.poly(new float[]{x, y - 5, x + dir * len, y - (float) Math.tan(a0) * len, x + dir * len, y - (float) Math.tan(a1) * len, x, y + 5},
                    a(0xFFFFE6A0, alpha / 5));
        }
    }

    /** Bão ngoài khơi, tia sét, thuyền vẫn sáng đèn. */
    private void storm() {
        float hz = H * 0.50f;
        sky(hz);
        float bx = 330 + rnd() * 340, by = H * 0.24f;
        g.glow(bx, by + 60, 560, a(0xFFCFE2FF, 0x9A));
        for (int row = 0; row < 4; row++) { // mây dông xếp tầng
            float y = H * (0.13f + row * 0.035f);
            int c = mix(p[7], p[2], 0.10f + row * 0.13f);
            for (int i = 0; i < 11; i++) g.circle(i * 104 - 30 + rnd() * 50, y + rnd() * 40, 78 + rnd() * 60, c);
            if (row == 0) rect(0, 0, W, y, c);
        }
        bolt(bx, by, hz - 4, 13);
        g.glow(bx, hz - 10, 300, a(0xFFDDEBFF, 0x88));
        ridge(hz - 4, 50, p[6]);
        water(hz);
        reflection(bx, hz + 4, 130, 0xFFDDEBFF);
        for (int i = 0; i < 90; i++) {
            float x = rnd() * W, y = H * 0.22f + rnd() * (hz - H * 0.16f);
            g.line(x, y, x - 12, y + 46, 2, a(0xFFFFFFFF, 26 + r.nextInt(34)));
        }
        boat(bx < 500 ? 720 : 270, hz + 100, 1.5f, p[7], true);
    }

    private void bolt(float x, float y, float end, float width) {
        float cx = x, cy = y;
        while (cy < end) {
            float nx = cx + (rnd() - 0.5f) * 90, ny = Math.min(end, cy + 34 + rnd() * 50);
            g.line(cx, cy, nx, ny, width + 12, a(0xFFBFD8FF, 60));
            g.line(cx, cy, nx, ny, width * 0.55f, 0xFFFFFFFF);
            if (width > 6 && rnd() < 0.34f) bolt(nx, ny, Math.min(end, ny + 90 + rnd() * 160), width * 0.45f);
            cx = nx;
            cy = ny;
            width = Math.max(4, width * 0.95f);
        }
    }

    /** Trăng tròn trên biển lặng, một con thuyền. */
    private void nightBoat() {
        float hz = H * 0.46f;
        sky(hz);
        stars(200, H * 0.36f);
        float mx = 330 + rnd() * 340, my = H * 0.235f;
        g.glow(mx, my, 480, a(p[4], 0x9C));
        g.circle(mx, my, 118, mix(p[4], 0xFFFFFFFF, 0.72f));
        g.circle(mx - 34, my - 22, 24, a(p[3], 0x46));
        g.circle(mx + 34, my + 26, 32, a(p[3], 0x3C));
        g.circle(mx + 22, my - 48, 14, a(p[3], 0x3C));
        clouds(my + 60, my + 170, 3);
        ridge(hz - 6, 110, mix(p[5], p[3], 0.25f));
        fog(hz - 8, 60);
        water(hz);
        reflection(mx, hz, 210, mix(p[4], 0xFFFFFFFF, 0.6f));
        boat(mx + (rnd() - 0.5f) * 160, hz + 130, 2.1f, p[7], true);
    }

    private void tent() {
        float hz = H * 0.44f;
        sky(hz);
        stars(200, H * 0.34f);
        moon(690 + rnd() * 120, H * 0.18f, 66);
        g.glow(300, hz + 20, 700, a(p[3], 0x80));
        ridge(hz - 40, 230, mix(p[5], p[3], 0.42f));
        fog(hz + 20, 100);
        ridge(hz + 50, 190, p[5]);
        fog(hz + 110, 100);
        ridge(hz + 140, 140, p[6]);
        float gy = H * 0.565f;
        pines(gy - 6, 24, 190, mix(p[7], p[6], 0.22f));
        g.glow(500, gy - 40, 330, a(p[9], 0xA8));
        ground(gy);
        float x = 440 + rnd() * 120;
        g.poly(new float[]{x, gy - 170, x - 130, gy + 6, x + 60, gy + 6}, 0xFFFFC060);
        g.poly(new float[]{x, gy - 170, x + 60, gy + 6, x + 168, gy + 6}, 0xFFD98A33);
        g.poly(new float[]{x - 8, gy - 96, x - 46, gy + 6, x + 24, gy + 6}, 0xFFFFE9B4);
        person(x - 14, gy + 6, 0.62f, 0xFF5A2D12, false);
        g.line(x, gy - 170, x - 170, gy + 14, 2, a(0xFFFFFFFF, 70));
        g.line(x, gy - 170, x + 206, gy + 14, 2, a(0xFFFFFFFF, 70));
        pine(120, gy + 40, 300, p[7]);
        pine(890, gy + 50, 340, p[7]);
    }

    private void cabin() {
        float hz = H * 0.43f;
        sky(hz);
        stars(220, H * 0.36f);
        if (p == PALETTES[5]) aurora();
        else moon(230 + rnd() * 120, H * 0.18f, 60);
        ridge(hz - 60, 260, mix(p[5], p[3], 0.3f));
        fog(hz + 10, 90);
        ridge(hz + 30, 170, p[5]);
        fog(hz + 80, 90);
        float gy = H * 0.55f;
        pines(gy - 30, 22, 210, p[6]);
        g.poly(hill(gy - 10, 40, 1.1f), mix(p[7], p[6], 0.3f));
        float x = 520 + rnd() * 140, y = gy - 4;
        g.glow(x, y - 50, 300, a(p[9], 0x92));
        rect(x - 110, y - 96, 220, 100, 0xFF3A2320);
        g.poly(new float[]{x - 140, y - 90, x - 66, y - 186, x + 66, y - 186, x + 140, y - 90}, 0xFF1D1420);
        rect(x + 40, y - 216, 26, 60, 0xFF1D1420);
        rect(x - 82, y - 72, 48, 44, 0xFFFFD98A);
        rect(x - 60, y - 72, 4, 44, 0xFF3A2320);
        rect(x + 34, y - 72, 48, 44, 0xFFFFD98A);
        rect(x + 56, y - 72, 4, 44, 0xFF3A2320);
        rect(x - 18, y - 74, 36, 78, 0xFFFFB65A);
        for (int i = 0; i < 6; i++) g.circle(x + 53 + i * i * 5, y - 236 - i * 30, 14 + i * 7, a(0xFFFFFFFF, 34 - i * 5)); // khói bếp
        ground(gy + 24);
        pine(90, gy + 60, 330, p[7]);
        pine(210, gy + 40, 230, p[7]);
        pine(930, gy + 60, 320, p[7]);
    }

    private void aurora() {
        for (int band = 0; band < 3; band++) {
            float y0 = H * (0.15f + band * 0.05f), ph = rnd() * 6;
            int c = band == 1 ? 0xFF7CF5FF : 0xFF6CFFB4;
            for (int i = 0; i < 125; i++) {
                float x = i * 8 + 4, y = y0 + (float) Math.sin(i * 0.055 + ph) * 60 + (float) Math.sin(i * 0.021 + ph * 2) * 50;
                float h = 130 + 90 * (float) Math.sin(i * 0.11 + ph);
                int al = (int) (26 + 22 * Math.sin(i * 0.17 + ph));
                g.vertical(x - 4, y - h, 8.5f, h * 1.25f, new int[]{a(c, 0), a(c, al), a(c, 0)}, new float[]{0, 0.8f, 1});
            }
        }
    }

    private void loneTree() {
        float hz = H * 0.50f;
        sky(hz);
        stars(200, H * 0.34f);
        float mx = 350 + rnd() * 300, my = H * 0.30f;
        g.glow(mx, my, 600, a(p[4], 0x90));
        g.circle(mx, my, 190, mix(p[4], 0xFFFFFFFF, 0.6f));
        g.circle(mx - 60, my - 40, 38, a(p[3], 0x30));
        g.circle(mx + 58, my + 50, 52, a(p[3], 0x28));
        ridge(hz + 10, 150, mix(p[5], p[3], 0.2f));
        fog(hz + 40, 90);
        ridge(hz + 70, 110, p[6]);
        float gy = H * 0.545f;
        int c = p[7];
        float[] h = new float[84];
        for (int i = 0; i < 40; i++) {
            float x = i / 39f * W;
            h[i * 2] = x;
            h[i * 2 + 1] = gy + (float) Math.pow((x - mx) / 520, 2) * 190;
        }
        h[80] = W; h[81] = H; h[82] = 0; h[83] = H;
        g.poly(h, c);
        branch(mx + 40, gy + 6, -1.62f, 96, 22, 0, c);
        person(mx - 66, gy + 6, 1.0f, c, false);
        g.glow(mx - 50, gy - 26, 46, a(p[9], 0xCC)); // đèn đọc sách
        birds(mx + 220, H * 0.22f);
    }

    private void branch(float x, float y, float ang, float len, float w, int depth, int c) {
        float nx = x + (float) Math.cos(ang) * len, ny = y + (float) Math.sin(ang) * len;
        g.line(x, y, nx, ny, w, c);
        if (depth >= 3) g.circle(nx, ny, 17 + rnd() * 15, a(c, 238));
        if (depth >= 6) return;
        int n = depth == 0 ? 3 : 2;
        for (int i = 0; i < n; i++) {
            float spread = (i - (n - 1) / 2f) * 0.78f + (rnd() - 0.5f) * 0.34f;
            branch(nx, ny, ang + spread, len * (0.70f + rnd() * 0.14f), w * 0.64f, depth + 1, c);
        }
    }

    private void sunrise() {
        float hz = H * 0.44f;
        sky(hz);
        stars(40, H * 0.14f);
        g.glow(500, hz - 10, 860, a(p[4], 0xE0));
        g.circle(500, hz - 26, 190, mix(p[4], 0xFFFFFFFF, 0.6f));
        clouds(H * 0.14f, H * 0.33f, 6);
        birds(660, H * 0.2f);
        ridge(hz - 4, 130, mix(p[5], p[3], 0.4f));
        fog(hz, 90);
        water(hz + 10);
        reflection(500, hz + 10, 230, mix(p[4], 0xFFFFFFFF, 0.4f));
        boat(300, hz + 120, 1.5f, p[7], false);
    }

    // ---------- Nét vẽ dùng chung ----------

    private void sky(float horizon) {
        g.vertical(0, 0, W, horizon + 40, new int[]{p[0], p[1], p[2], p[3]}, new float[]{0, 0.42f, 0.78f, 1});
        rect(0, horizon + 38, W, H - horizon, p[6]);
    }

    private void stars(int n, float maxY) {
        for (int i = 0; i < n; i++) {
            float y = rnd() * maxY, fade = 1 - y / maxY * 0.75f, s = 1.1f + rnd() * rnd() * 3.4f;
            g.circle(rnd() * W, y, s, a(0xFFFFFFFF, (int) ((60 + r.nextInt(190)) * fade)));
        }
    }

    /** Trăng khuyết: nửa vòng ngoài và một cung trong lõm vào. */
    private void moon(float cx, float cy, float rad) {
        g.glow(cx, cy, rad * 4.2f, a(p[4], 0x66));
        int n = 30;
        float[] xy = new float[n * 4];
        double tilt = -0.55;
        for (int i = 0; i < n; i++) {
            double t = -Math.PI / 2 + Math.PI * i / (n - 1);
            put(xy, i, cx, cy, Math.cos(t) * rad, Math.sin(t) * rad, tilt);
            double u = Math.PI / 2 - Math.PI * i / (n - 1);
            put(xy, n + i, cx, cy, Math.cos(u) * rad * 0.42, Math.sin(u) * rad, tilt);
        }
        g.poly(xy, mix(p[4], 0xFFFFFFFF, 0.7f));
    }

    private static void put(float[] xy, int i, float cx, float cy, double x, double y, double rot) {
        xy[i * 2] = (float) (cx + x * Math.cos(rot) - y * Math.sin(rot));
        xy[i * 2 + 1] = (float) (cy + x * Math.sin(rot) + y * Math.cos(rot));
    }

    /** Mây dải: vài thấu kính mỏng chồng lệch nhau, mép tan dần. */
    private void clouds(float y0, float y1, int n) {
        for (int i = 0; i < n; i++) {
            float y = y0 + rnd() * (y1 - y0), x = rnd() * W, w = 170 + rnd() * 260;
            int c = mix(p[3], 0xFFFFFFFF, 0.25f), al = 26 + r.nextInt(26);
            for (int k = 0; k < 4; k++) {
                float ww = w * (0.55f + rnd() * 0.6f), hh = 9 + rnd() * 12, cx = x + (rnd() - 0.5f) * w * 0.6f, cy = y + (rnd() - 0.5f) * 22;
                lens(cx, cy, ww, hh, a(c, al));
                lens(cx, cy + 1, ww * 0.72f, hh * 0.6f, a(c, al));
            }
        }
    }

    private void lens(float cx, float cy, float half, float h, int color) {
        int n = 18;
        float[] xy = new float[n * 4];
        for (int i = 0; i < n; i++) {
            float t = i / (n - 1f) * 2 - 1, k = (float) Math.pow(1 - t * t, 1.4);
            xy[i * 2] = cx + t * half * 0.5f; xy[i * 2 + 1] = cy - h * k;
            xy[(2 * n - 1 - i) * 2] = cx + t * half * 0.5f; xy[(2 * n - 1 - i) * 2 + 1] = cy + h * 0.45f * k;
        }
        g.poly(xy, color);
    }

    private void fog(float y, float h) {
        g.vertical(0, y - h, W, h * 2, new int[]{a(p[8], 0), a(p[8], 0x6E), a(p[8], 0)}, new float[]{0, 0.5f, 1});
    }

    /** Dãy núi xa: chia đôi đoạn thẳng rồi xê dịch dần, ra đường gồ ghề tự nhiên. */
    private void ridge(float y, float amp, int color) {
        float[] v = {y + (rnd() - 0.5f) * amp, y + (rnd() - 0.5f) * amp, y + (rnd() - 0.5f) * amp};
        float k = amp * 0.62f;
        for (int step = 0; step < 6; step++) {
            float[] q = new float[v.length * 2 - 1];
            for (int i = 0; i < v.length; i++) {
                q[i * 2] = v[i];
                if (i < v.length - 1) q[i * 2 + 1] = (v[i] + v[i + 1]) / 2 + (rnd() - 0.5f) * k;
            }
            v = q;
            k *= 0.5f;
        }
        float[] xy = new float[v.length * 2 + 4];
        for (int i = 0; i < v.length; i++) {
            xy[i * 2] = i * (float) W / (v.length - 1);
            xy[i * 2 + 1] = v[i];
        }
        xy[v.length * 2] = W; xy[v.length * 2 + 1] = H;
        xy[v.length * 2 + 2] = 0; xy[v.length * 2 + 3] = H;
        g.poly(xy, color);
    }

    private float[] jag(float x0, float y0, float x1, float y1, float rough) {
        int n = 26;
        float[] xy = new float[n * 2];
        for (int i = 0; i < n; i++) {
            float t = i / (n - 1f);
            xy[i * 2] = x0 + (x1 - x0) * (float) Math.pow(t, 1.18) + (i == 0 ? 0 : (rnd() - 0.5f) * rough);
            xy[i * 2 + 1] = y0 + (y1 - y0) * t + (i == 0 ? 0 : (rnd() - 0.5f) * rough * 0.7f);
        }
        return xy;
    }

    private float[] hill(float y, float amp, float phase) {
        float[] xy = new float[84];
        for (int i = 0; i < 40; i++) {
            xy[i * 2] = i / 39f * W;
            xy[i * 2 + 1] = y + (float) Math.sin(i * 0.13 + phase) * amp;
        }
        xy[80] = W; xy[81] = H; xy[82] = 0; xy[83] = H;
        return xy;
    }

    private void water(float y) {
        g.vertical(0, y, W, H - y, new int[]{mix(p[2], p[6], 0.45f), mix(p[6], p[7], 0.5f), p[7]}, new float[]{0, 0.22f, 0.6f});
        for (int i = 0; i < 150; i++) {
            float k = rnd() * rnd(), yy = y + 6 + k * H * 0.24f, w = (24 + rnd() * 90) * (0.4f + k * 1.6f), x = rnd() * W;
            g.line(x, yy, x + w, yy, 1.6f + 2.6f * k, a(mix(p[3], 0xFFFFFFFF, 0.2f), (int) (20 + 42 * rnd() * (1 - k * 0.6f))));
        }
    }

    /** Ánh sáng vỡ thành vệt trên mặt nước, càng gần càng rộng. */
    private void reflection(float x, float y, float width, int color) {
        for (int i = 0; i < 74; i++) {
            float k = i / 74f, yy = y + 4 + k * k * H * 0.21f, half = width * (0.30f + k * 0.85f) * (0.35f + rnd() * 0.65f), off = (rnd() - 0.5f) * width * 0.4f * k;
            g.line(x - half * 0.5f + off, yy, x + half * 0.5f + off, yy, 2.4f + 3.4f * k, a(color, (int) (190 * (1 - k * 0.86f))));
        }
    }

    private void ground(float y) {
        rect(0, y, W, H - y, p[7]);
    }

    private void treeline(float y, float h, int c) {
        for (int i = 0; i < 34; i++) g.circle(i * 31 + rnd() * 14, y - h * 0.2f + rnd() * h * 0.2f, h * (0.34f + rnd() * 0.34f), c);
        rect(0, y - h * 0.2f, W, h * 0.4f, c);
    }

    private void bush(float x, float y, float s, int c) {
        for (int i = 0; i < 7; i++) g.circle(x + (rnd() - 0.5f) * s * 1.3f, y - rnd() * s * 0.9f, s * (0.34f + rnd() * 0.22f), c);
    }

    private void pines(float y, int n, float h, int c) {
        for (int i = 0; i < n; i++) pine(i * (float) W / n + rnd() * 34, y + 12 + rnd() * 26, h * (0.55f + rnd() * 0.65f), c);
    }

    private void pine(float x, float y, float h, int c) {
        for (int k = 0; k < 5; k++) {
            float w = h * (0.085f + k * 0.045f), top = y - h + k * h * 0.17f;
            g.poly(new float[]{x, top, x - w, top + h * 0.27f, x + w, top + h * 0.27f}, c);
        }
        rect(x - h * 0.018f, y - h * 0.08f, h * 0.036f, h * 0.12f, c);
    }

    private void house(float x, float y, int c) {
        rect(x - 34, y - 34, 68, 38, c);
        g.poly(new float[]{x - 42, y - 32, x, y - 66, x + 42, y - 32}, c);
        g.glow(x, y - 16, 40, a(p[9], 0x88));
        rect(x - 9, y - 26, 18, 18, p[9]);
    }

    private void boat(float x, float y, float s, int c, boolean lit) {
        g.poly(new float[]{x - 62 * s, y - 12 * s, x + 66 * s, y - 14 * s, x + 44 * s, y + 10 * s, x - 44 * s, y + 10 * s}, c);
        g.line(x - 4 * s, y - 12 * s, x - 4 * s, y - 96 * s, 3.4f * s, c);
        g.poly(new float[]{x + 2 * s, y - 92 * s, x + 2 * s, y - 22 * s, x + 48 * s, y - 22 * s}, c);
        g.poly(new float[]{x - 9 * s, y - 80 * s, x - 9 * s, y - 22 * s, x - 38 * s, y - 22 * s}, c);
        if (lit) {
            g.glow(x - 30 * s, y - 16 * s, 44 * s, a(p[9], 0xBB));
            g.circle(x - 30 * s, y - 15 * s, 4.4f * s, 0xFFFFF0C4);
            for (int i = 0; i < 6; i++) g.line(x - 38 * s + rnd() * 8, y + (18 + i * 9) * s, x - 22 * s + rnd() * 8, y + (18 + i * 9) * s, 3 * s, a(p[9], 130 - i * 20));
        }
    }

    private void person(float x, float y, float s, int c, boolean raised) {
        g.circle(x, y - 66 * s, 10.5f * s, c);
        g.poly(new float[]{x - 13 * s, y - 54 * s, x + 13 * s, y - 54 * s, x + 15 * s, y - 20 * s, x + 11 * s, y + 6, x - 11 * s, y + 6, x - 15 * s, y - 20 * s}, c);
        if (raised) {
            g.line(x - 10 * s, y - 50 * s, x - 22 * s, y - 84 * s, 6 * s, c);
            g.line(x + 10 * s, y - 50 * s, x + 22 * s, y - 84 * s, 6 * s, c);
        }
    }

    private void birds(float x, float y) {
        for (int i = 0; i < 6; i++) {
            float bx = x + i * 30 + rnd() * 20, by = y + rnd() * 70, s = 9 + rnd() * 9;
            g.line(bx - s, by - s * 0.5f, bx, by, 3, a(p[7], 210));
            g.line(bx, by, bx + s, by - s * 0.5f, 3, a(p[7], 210));
        }
    }

    private void rect(float x, float y, float w, float h, int c) {
        g.poly(new float[]{x, y, x + w, y, x + w, y + h, x, y + h}, c);
    }

    private float rnd() {
        return r.nextFloat();
    }

    private static int a(int color, int alpha) {
        return (color & 0x00FFFFFF) | (Math.max(0, Math.min(255, alpha)) << 24);
    }

    static int mix(int a, int b, float t) {
        int out = 0;
        for (int s = 0; s <= 24; s += 8) {
            int ca = (a >>> s) & 255, cb = (b >>> s) & 255;
            out |= Math.round(ca + (cb - ca) * t) << s;
        }
        return out;
    }
}
