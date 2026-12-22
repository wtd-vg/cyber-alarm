package vn.wtd.cyberalarm;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.BackgroundColorSpan;
import android.text.style.ForegroundColorSpan;
import android.text.style.TypefaceSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * Màu và hàm dựng giao diện dùng chung.
 * Học theo allin: nền gần đen, nội dung tràn màn hình, chữ trắng đậm cỡ lớn, nút kính mờ.
 * Màu nhấn hổ phách như đèn báo thức, dùng cho hành động chính và những gì cần chú ý.
 */
final class Ui {
    static final int BG = 0xFF0B0B10;        // gần đen, hơi lạnh
    static final int SURFACE = 0xFF17171F;   // khối nổi, bảng trượt
    static final int SURFACE_2 = 0xFF22222D; // khối nổi trong bảng trượt
    static final int LINE = 0xFF2C2C3A;      // đường kẻ, ô trống
    static final int TEXT = 0xFFF5F5FA;
    static final int MUTED = 0xFFA3A3B8;
    static final int SIGNAL = 0xFFFFB547;    // hổ phách: hành động chính, trạng thái cần chú ý
    static final int ON_SIGNAL = 0xFF2A1C02; // chữ trên nền hổ phách
    static final int SIGNAL_BG = 0xFF2E2614; // nền hổ phách rất nhạt trên nền tối
    static final int GOOD = 0xFF5BE3A4;
    static final int GOOD_BG = 0xFF12302A;
    static final int MARK_GOOD = 0xFF1E8A5C; // tô nền chữ đáp án đúng trong bài, như highlight xanh của allin
    static final int BAD = 0xFFFF6B7A;
    static final int BAD_BG = 0xFF3A1820;
    static final int CODE = 0xFFFFD596;      // chữ code trong bài đọc
    static final int GLASS = 0x59000000;     // kính tối trên ảnh
    static final int GLASS_LIGHT = 0x26FFFFFF; // kính sáng: nút tròn trên ảnh
    static final int GLASS_EDGE = 0x24FFFFFF;

    private Ui() { }

    static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    /** Họ sans của hệ thống với độ đậm tuỳ ý (100–900) từ Android 9; máy cũ hơn chỉ có thường/đậm. */
    static Typeface face(int weight) {
        if (Build.VERSION.SDK_INT >= 28) return Typeface.create(Typeface.SANS_SERIF, weight, false);
        return weight >= 600 ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT;
    }

    static TextView text(Context c, String s, float sp, int color, int weight) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setTypeface(face(weight));
        t.setLineSpacing(0, sp >= 24 ? 1.1f : 1.22f);
        t.setIncludeFontPadding(sp < 40);
        return t;
    }

    /** Số giờ cỡ lớn: nét mảnh, chữ số đều nhau để giờ không nhảy khi đổi phút. */
    static TextView clock(Context c, String s, float sp) {
        TextView t = text(c, s, sp, TEXT, 200);
        t.setFontFeatureSettings("tnum");
        t.setLetterSpacing(-0.03f);
        return t;
    }

    /** Đoạn văn có code: phần giữa hai dấu ` hiện bằng font monospace, màu hổ phách nhạt trên nền nổi. */
    static CharSequence rich(String s) {
        SpannableStringBuilder b = new SpannableStringBuilder();
        String[] parts = s.split("`", -1);
        for (int i = 0; i < parts.length; i++) {
            int start = b.length();
            b.append(parts[i]);
            if (i % 2 == 1 && !parts[i].isEmpty()) {
                int end = b.length();
                b.setSpan(new TypefaceSpan("monospace"), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                b.setSpan(new ForegroundColorSpan(CODE), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                b.setSpan(new BackgroundColorSpan(0x66000000), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
        }
        return b;
    }

    static GradientDrawable rounded(Context c, int fill, int stroke, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(c, radiusDp));
        if (stroke != 0) g.setStroke(dp(c, 1.5f), stroke);
        return g;
    }

    /** Nền có hiệu ứng gợn khi chạm. */
    static Drawable pressable(Context c, int fill, int stroke, float radiusDp) {
        return new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF),
                rounded(c, fill, stroke, radiusDp), rounded(c, 0xFFFFFFFF, 0, radiusDp));
    }

    /** Nút chính: nền hổ phách, chữ tối. */
    static TextView primary(Context c, String s) {
        TextView b = button(c, s, SIGNAL, 0, ON_SIGNAL);
        b.setTypeface(face(600));
        return b;
    }

    /** Nút phụ: viền, nền trong suốt. */
    static TextView secondary(Context c, String s, int color) {
        return button(c, s, 0x00000000, color, color);
    }

    static TextView button(Context c, String s, int fill, int stroke, int textColor) {
        TextView b = text(c, s, 16, textColor, 500);
        b.setGravity(Gravity.CENTER);
        b.setMinHeight(dp(c, 52));
        b.setPadding(dp(c, 18), dp(c, 12), dp(c, 18), dp(c, 12));
        b.setBackground(pressable(c, fill, stroke, 26));
        b.setClickable(true);
        b.setFocusable(true);
        return b;
    }

    /** Nút nhỏ dạng viên thuốc, dùng trong hàng danh sách. */
    static TextView chip(Context c, String s, boolean filled) {
        TextView b = text(c, s, 14, filled ? ON_SIGNAL : SIGNAL, 600);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(c, 16), dp(c, 8), dp(c, 16), dp(c, 8));
        b.setBackground(pressable(c, filled ? SIGNAL : 0x00000000, filled ? 0 : SIGNAL, 20));
        b.setClickable(true);
        b.setFocusable(true);
        return b;
    }

    /**
     * Trang cuộn được, chừa chỗ cho thanh trạng thái, thanh điều hướng và bàn phím.
     * Padding đặt ở khung ngoài nên ScrollView co lại khi bàn phím hiện, và tự cuộn tới ô đang nhập.
     */
    static FrameLayout page(Context c, LinearLayout content, ScrollView[] outScroll) {
        FrameLayout frame = new FrameLayout(c);
        frame.setBackgroundColor(BG);
        frame.setOnApplyWindowInsetsListener((v, insets) -> {
            if (Build.VERSION.SDK_INT >= 30) {
                Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                Insets ime = insets.getInsets(WindowInsets.Type.ime());
                v.setPadding(bars.left, bars.top, bars.right, Math.max(bars.bottom, ime.bottom));
            } else {
                v.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                        insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            }
            return insets;
        });
        ScrollView sv = new ScrollView(c);
        sv.setFillViewport(true);
        sv.addView(content, new FrameLayout.LayoutParams(-1, -2));
        frame.addView(sv, new FrameLayout.LayoutParams(-1, -1));
        if (outScroll != null) outScroll[0] = sv;
        return frame;
    }

    static View divider(Context c) {
        View v = new View(c);
        v.setBackgroundColor(LINE);
        return v;
    }

    static LinearLayout vbox(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    static LinearLayout hbox(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    static LinearLayout.LayoutParams lp(int w, int h, int topMarginPx) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.topMargin = topMarginPx;
        return p;
    }

    static LinearLayout.LayoutParams weight(int topMarginPx) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1f);
        p.topMargin = topMarginPx;
        return p;
    }

    // ---------- Phong cách allin: chữ đậm, kính mờ, nền tranh ----------

    /** Tiêu đề lớn đậm, có bóng nhẹ để đọc được trên ảnh. */
    static TextView headline(Context c, String s, float sp) {
        TextView t = text(c, s, sp, TEXT, 800);
        t.setLineSpacing(0, 1.06f);
        t.setLetterSpacing(-0.012f);
        t.setShadowLayer(dp(c, 10), 0, dp(c, 1), 0x66000000);
        return t;
    }

    /** Chữ đặt trên ảnh: thêm bóng mờ. */
    static TextView onPhoto(Context c, String s, float sp, int color, int weight) {
        TextView t = text(c, s, sp, color, weight);
        t.setShadowLayer(dp(c, 6), 0, dp(c, 1), 0x80000000);
        return t;
    }

    /** Ô kính tối bo tròn, viền sáng mảnh. */
    static GradientDrawable glass(Context c, int fill, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(c, radiusDp));
        g.setStroke(Math.max(1, dp(c, 1)), GLASS_EDGE);
        return g;
    }

    /** Bong bóng gợi ý dưới tiêu đề, như allin đặt 2 ý chính dưới mỗi bài. */
    static TextView bubble(Context c, CharSequence s, int color) {
        TextView t = text(c, "", 14, color, 500);
        t.setText(s);
        t.setPadding(dp(c, 12), dp(c, 8), dp(c, 12), dp(c, 8));
        t.setBackground(glass(c, GLASS, 14));
        return t;
    }

    static android.widget.ImageView icon(Context c, int res, int tint) {
        android.widget.ImageView v = new android.widget.ImageView(c);
        v.setImageResource(res);
        v.setImageTintList(ColorStateList.valueOf(tint));
        v.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        return v;
    }

    /** Nút tròn kính mờ có biểu tượng, cỡ ngón tay (48dp). */
    static FrameLayout roundButton(Context c, int res, int fill, int tint, float sizeDp) {
        FrameLayout f = new FrameLayout(c);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(fill);
        g.setStroke(Math.max(1, dp(c, 1)), GLASS_EDGE);
        GradientDrawable mask = new GradientDrawable();
        mask.setShape(GradientDrawable.OVAL);
        mask.setColor(0xFFFFFFFF);
        f.setBackground(new RippleDrawable(ColorStateList.valueOf(0x40FFFFFF), g, mask));
        int pad = Math.round(dp(c, sizeDp) * 0.26f);
        android.widget.ImageView i = icon(c, res, tint);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-1, -1);
        lp.setMargins(pad, pad, pad, pad);
        f.addView(i, lp);
        f.setClickable(true);
        f.setFocusable(true);
        return f;
    }

    /** Màu nền tranh cho từng loại nội dung: [màu trên, màu dưới, màu quầng sáng]. */
    static int[] artColors(String kind) {
        switch (kind == null ? "" : kind) {
            case "job": return new int[]{0xFF0F4A3C, 0xFF04130F, 0xFF2BD49A};
            case "talent": return new int[]{0xFF5A3508, 0xFF140B02, 0xFFFFB547};
            case "event": return new int[]{0xFF1C2F6B, 0xFF070C22, 0xFF7FA2FF};
            case "course": return new int[]{0xFF43207A, 0xFF100620, 0xFFC08CFF};
            case "lesson": return new int[]{0xFF0E3E5C, 0xFF041019, 0xFF4FD1FF};
            case "alarm": return new int[]{0xFF3B1E4A, 0xFF0B0712, 0xFFFFB547};
            default: return new int[]{0xFF4A1626, 0xFF120509, 0xFFFF6B7A}; // tin tức, lỗ hổng
        }
    }

    /** Nền tranh tràn màn hình: dải màu dọc và một quầng sáng phía trên bên phải. */
    static Drawable art(Context c, String kind) {
        return art(c, kind, 0);
    }

    /**
     * Nền tranh có biến tấu: cùng loại thì cùng họ màu (nhìn là biết loại tin), nhưng sắc độ, vị trí và cỡ
     * quầng sáng lệch đi theo seed, để vuốt mười tin việc làm liền không thấy mười trang giống hệt nhau.
     */
    static Drawable art(Context c, String kind, int seed) {
        int[] k = artColors(kind);
        float hue = seed == 0 ? 0 : (seed & 63) - 31;                 // lệch tông tối đa 31 độ
        float cx = seed == 0 ? 0.85f : 0.1f + ((seed >>> 6) & 15) / 15f * 0.85f;
        float cy = seed == 0 ? 0.18f : 0.08f + ((seed >>> 10) & 15) / 15f * 0.34f;
        float size = seed == 0 ? 420 : 300 + ((seed >>> 14) & 15) * 18;
        GradientDrawable base = new GradientDrawable(
                (seed & 1) == 0 ? GradientDrawable.Orientation.TOP_BOTTOM : GradientDrawable.Orientation.TL_BR,
                new int[]{shift(k[0], hue), shift(k[1], hue)});
        GradientDrawable glow = new GradientDrawable();
        glow.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        glow.setColors(new int[]{(shift(k[2], hue * 0.6f) & 0x00FFFFFF) | 0x66000000, 0x00000000});
        glow.setGradientCenter(cx, cy);
        glow.setGradientRadius(dp(c, size));
        return new android.graphics.drawable.LayerDrawable(new Drawable[]{base, glow});
    }

    private static int shift(int color, float degrees) {
        float[] hsv = new float[3];
        android.graphics.Color.colorToHSV(color, hsv);
        hsv[0] = (hsv[0] + degrees + 360f) % 360f;
        return android.graphics.Color.HSVToColor(color >>> 24, hsv);
    }

    /** Số cố định theo chuỗi (id tin), để mỗi tin luôn giữ một nền của riêng nó. */
    static int seed(String id) {
        int h = id == null ? 0 : id.hashCode();
        h ^= (h >>> 15);
        h *= 0x2c1b3c6d;
        h ^= (h >>> 12);
        return (h & 0x7fffffff) | 2;
    }

    /** Chữ khổng lồ mờ sau nội dung: tên viết tắt của nơi tuyển, như chữ cái lớn trong ảnh giới thiệu của allin. */
    static TextView ghost(Context c, String s) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_DIP, s.length() <= 2 ? 250 : s.length() <= 3 ? 190 : s.length() <= 5 ? 128 : 100);
        t.setTypeface(face(900));
        t.setTextColor(0x1FFFFFFF);
        t.setLetterSpacing(-0.05f);
        t.setIncludeFontPadding(false);
        t.setSingleLine(true);
        t.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return t;
    }

    /** Hoạ tiết lớn theo loại nội dung (dùng chung với widget). */
    static int pattern(String kind) {
        switch (kind == null ? "" : kind) {
            case "job": return R.drawable.wp_job;
            case "talent": return R.drawable.wp_talent;
            case "event": return R.drawable.wp_event;
            case "course": return R.drawable.wp_course;
            case "lesson": return R.drawable.wp_lesson;
            case "alarm": return R.drawable.wp_alarm;
            default: return R.drawable.wp_news;
        }
    }

    /** Lớp tối dần về phía dưới để chữ trắng luôn đọc được trên ảnh. */
    static Drawable scrimBottom() {
        return new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x00000000, 0x00000000, 0x99000000, 0xEE000000});
    }

    static Drawable scrimTop() {
        return new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0xA6000000, 0x00000000});
    }
}
