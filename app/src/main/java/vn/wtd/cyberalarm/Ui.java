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
 * Bảng màu "giờ xanh trước bình minh": nền chàm đêm, màu nhấn hổ phách như đèn báo thức.
 */
final class Ui {
    static final int BG = 0xFF14173A;        // chàm đêm
    static final int SURFACE = 0xFF1D2150;   // khối nổi
    static final int LINE = 0xFF2E3369;      // đường kẻ, ô trống
    static final int TEXT = 0xFFF1F2FF;
    static final int MUTED = 0xFF9EA4D2;
    static final int SIGNAL = 0xFFFFB547;    // hổ phách: hành động chính, trạng thái cần chú ý
    static final int ON_SIGNAL = 0xFF2A1C02; // chữ trên nền hổ phách
    static final int SIGNAL_BG = 0xFF3A3243; // nền hổ phách rất nhạt trên chàm
    static final int GOOD = 0xFF5BE3A4;
    static final int GOOD_BG = 0xFF183F45;
    static final int BAD = 0xFFFF6B7A;
    static final int BAD_BG = 0xFF3D1F45;
    static final int CODE = 0xFFFFD596;      // chữ code trong bài đọc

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
                b.setSpan(new BackgroundColorSpan(SURFACE), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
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
}
