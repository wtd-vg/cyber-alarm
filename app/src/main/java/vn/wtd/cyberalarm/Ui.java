package vn.wtd.cyberalarm;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Màu và hàm dựng giao diện dùng chung (giao diện tối). */
final class Ui {
    static final int BG = 0xFF0B1220;
    static final int CARD = 0xFF111A2E;
    static final int TEXT = 0xFFE5E7EB;
    static final int MUTED = 0xFF94A3B8;
    static final int ACCENT = 0xFF22D3EE;
    static final int GOOD = 0xFF22C55E;
    static final int BAD = 0xFFEF4444;
    static final int WARN = 0xFFF59E0B;
    static final int BORDER = 0xFF1F2A44;
    static final int GOOD_BG = 0xFF0F2A1C;
    static final int BAD_BG = 0xFF2A1215;

    private Ui() { }

    static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    static TextView text(Context c, String s, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setLineSpacing(0, 1.15f);
        return t;
    }

    static GradientDrawable rounded(Context c, int fill, int stroke, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(c, radiusDp));
        if (stroke != 0) g.setStroke(dp(c, 1.5f), stroke);
        return g;
    }

    static Button button(Context c, String s, int fill, int stroke, int textColor) {
        Button b = new Button(c);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        b.setTextColor(textColor);
        b.setBackground(rounded(c, fill, stroke, 14));
        b.setPadding(dp(c, 16), dp(c, 14), dp(c, 16), dp(c, 14));
        b.setStateListAnimator(null);
        return b;
    }

    static LinearLayout vbox(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    static LinearLayout.LayoutParams lp(int w, int h, int topMarginPx) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.topMargin = topMarginPx;
        return p;
    }
}
