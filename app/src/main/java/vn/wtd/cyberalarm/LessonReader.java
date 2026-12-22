package vn.wtd.cyberalarm;

import android.animation.ObjectAnimator;
import android.app.Activity;
import android.graphics.Typeface;
import android.text.Editable;
import android.text.InputType;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextWatcher;
import android.text.style.BackgroundColorSpan;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Đọc bài theo kiểu màn Details của allin: đoạn đang đọc sáng rõ, đoạn khác mờ đi, chạm để sang đoạn sau.
 * Đọc hết thì hiện câu hỏi để gõ đáp án. Gõ đúng câu nào thì chữ đáp án trong bài được tô nền xanh.
 * Dùng chung cho màn báo thức (AlarmActivity) và màn đọc bài từ feed (LessonActivity).
 */
final class LessonReader {
    interface Host {
        /** Người dùng đang thao tác (chạm, gõ). */
        void onActive();

        /** Một câu vừa đúng; firstTry: đúng ngay lần đầu. */
        void onAnswered(int k, boolean firstTry);

        /** Một lần gõ sai; count: số lần sai của câu đó. */
        void onWrong(int k, int count);

        /** Xong mọi câu; clean: không sai lần nào. */
        void onAllAnswered(boolean clean);
    }

    private static final float PAST = 0.45f;
    private static final float FUTURE = 0.16f;

    private final Activity a;
    private final Lesson lesson;
    private final Host host;
    private final FrameLayout root;
    private final FrameLayout page;
    private final ScrollView scroll;
    private final LinearLayout content;
    private final LinearLayout paraBox;
    private final List<String> raw;
    private final List<TextView> paras = new ArrayList<>();
    private final List<String> marks = new ArrayList<>();
    private final LinearLayout control;
    private final LinearLayout questionBox;
    private final LinearLayout footer;
    private int focus = 0;
    private boolean revealed = false;

    private final EditText[] inputs;
    private final View[] sends;
    private final LinearLayout[] panels;
    private final LinearLayout[] feedbacks;
    private final int[] wrong;
    private final boolean[] done;
    private int totalWrong = 0;

    LessonReader(Activity a, Lesson lesson, String kicker, View header, Host host) {
        this.a = a;
        this.lesson = lesson;
        this.host = host;
        int n = lesson.items.length;
        inputs = new EditText[n];
        sends = new View[n];
        panels = new LinearLayout[n];
        feedbacks = new LinearLayout[n];
        wrong = new int[n];
        done = new boolean[n];

        content = Ui.vbox(a);
        int pad = Ui.dp(a, 24);
        content.setPadding(pad, Ui.dp(a, 12), pad, Ui.dp(a, 40));
        // Giữ tiêu điểm ở đây để bàn phím không tự bật lên che bài đọc
        content.setFocusableInTouchMode(true);
        ScrollView[] out = new ScrollView[1];
        page = Ui.page(a, content, out);
        scroll = out[0];
        page.setBackground(null);
        // Bức tranh của bài nằm yên phía sau, phủ tối dần xuống dưới để chữ luôn dễ đọc
        root = new FrameLayout(a);
        root.setBackgroundColor(Ui.BG);
        root.addView(SceneArt.full(a, "lesson", Ui.seed(lesson.id)), new FrameLayout.LayoutParams(-1, -1));
        View dim = new View(a);
        dim.setBackground(new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0x9602060F, 0xD402060F, 0xE602060F, 0xF602060F}));
        root.addView(dim, new FrameLayout.LayoutParams(-1, -1));
        root.addView(page, new FrameLayout.LayoutParams(-1, -1));

        if (header != null) content.addView(header);
        content.addView(Ui.text(a, kicker, 14, Ui.SIGNAL, 700), Ui.lp(-1, -2, Ui.dp(a, header != null ? 28 : 8)));
        content.addView(Ui.headline(a, lesson.title, 28), Ui.lp(-1, -2, Ui.dp(a, 8)));

        raw = split(lesson.body);
        paraBox = Ui.vbox(a);
        for (int i = 0; i < raw.size(); i++) {
            final int idx = i;
            TextView t = Ui.text(a, "", 17.5f, Ui.TEXT, 400);
            t.setLineSpacing(0, 1.3f);
            t.setText(render(raw.get(i)));
            t.setOnClickListener(v -> tapParagraph(idx));
            paras.add(t);
            paraBox.addView(t, Ui.lp(-1, -2, Ui.dp(a, i == 0 ? 0 : 18)));
        }
        content.addView(paraBox, Ui.lp(-1, -2, Ui.dp(a, 22)));
        if (lesson.source != null) {
            content.addView(Ui.text(a, "Nguồn: " + hostOf(lesson.source), 13, Ui.MUTED, 400), Ui.lp(-1, -2, Ui.dp(a, 14)));
        }

        // Nút đọc tiếp ghim ở cạnh dưới, lúc nào cũng trong tầm ngón cái; để cuối bài thì phải cuộn mới thấy
        control = Ui.hbox(a);
        control.setBackground(new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0x0002060F, 0xE602060F, 0xF402060F}));
        control.setPadding(pad, Ui.dp(a, 40), pad, Ui.dp(a, 16));
        page.addView(control, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        content.setPadding(pad, Ui.dp(a, 12), pad, Ui.dp(a, 150));

        questionBox = Ui.vbox(a);
        questionBox.setVisibility(View.GONE);
        content.addView(questionBox, Ui.lp(-1, -2, Ui.dp(a, 8)));
        buildQuestions();

        footer = Ui.vbox(a);
        content.addView(footer, Ui.lp(-1, -2, Ui.dp(a, 20)));

        applyAlpha(false);
        renderControl();
    }

    View view() {
        return root;
    }

    /** Chỗ để màn chứa thêm nút (sang phần sau, đổi bài). */
    LinearLayout footer() {
        return footer;
    }

    int answered() {
        int d = 0;
        for (boolean b : done) if (b) d++;
        return d;
    }

    int total() {
        return done.length;
    }

    void scrollToEnd() {
        scroll.post(() -> scroll.smoothScrollTo(0, content.getHeight()));
    }

    // ---------- Đọc từng đoạn ----------

    private void tapParagraph(int i) {
        host.onActive();
        if (revealed) return;
        if (i == focus || i == focus + 1) advance();
        else if (i < focus) {
            focus = i;
            applyAlpha(true);
            renderControl();
            scrollToFocus();
        }
    }

    private void advance() {
        host.onActive();
        if (focus < paras.size() - 1) {
            focus++;
            applyAlpha(true);
            renderControl();
            scrollToFocus();
        } else {
            reveal();
        }
    }

    private void applyAlpha(boolean animate) {
        for (int i = 0; i < paras.size(); i++) {
            float target = revealed ? 1f : i < focus ? PAST : i == focus ? 1f : FUTURE;
            TextView t = paras.get(i);
            if (animate) t.animate().alpha(target).setDuration(260).start();
            else t.setAlpha(target);
        }
    }

    private void scrollToFocus() {
        TextView t = paras.get(focus);
        scroll.post(() -> {
            int y = paraBox.getTop() + t.getTop() - Math.round(scroll.getHeight() * 0.28f);
            scroll.smoothScrollTo(0, Math.max(0, y));
        });
    }

    private void renderControl() {
        control.removeAllViews();
        control.setVisibility(revealed ? View.GONE : View.VISIBLE);
        if (revealed) return;
        boolean last = focus >= paras.size() - 1;
        if (last) {
            TextView go = Ui.primary(a, "Trả lời " + lesson.items.length + " câu hỏi");
            go.setOnClickListener(v -> reveal());
            control.addView(go, new LinearLayout.LayoutParams(-1, -2));
            return;
        }
        FrameLayout next = Ui.roundButton(a, R.drawable.ic_down, Ui.GLASS_LIGHT, Ui.TEXT, 56);
        next.setContentDescription("Đọc đoạn tiếp theo");
        next.setOnClickListener(v -> advance());
        TextView hint = Ui.text(a, "Đoạn " + (focus + 1) + " trên " + paras.size() + ", chạm để đọc tiếp", 15, 0xD9FFFFFF, 500);
        hint.setOnClickListener(v -> advance());
        control.addView(hint, Ui.weight(0));
        control.addView(next, new LinearLayout.LayoutParams(Ui.dp(a, 56), Ui.dp(a, 56)));
    }

    private void reveal() {
        if (revealed) return;
        revealed = true;
        host.onActive();
        content.setPadding(content.getPaddingLeft(), content.getPaddingTop(), content.getPaddingRight(), Ui.dp(a, 40));
        applyAlpha(true);
        renderControl();
        questionBox.setAlpha(0f);
        questionBox.setVisibility(View.VISIBLE);
        questionBox.animate().alpha(1f).setDuration(320).start();
        scroll.post(() -> scroll.smoothScrollTo(0, questionBox.getTop() - Ui.dp(a, 24)));
    }

    /** Đoạn văn có code, cộng thêm nền xanh cho các đáp án đã gõ đúng. */
    private CharSequence render(String s) {
        SpannableStringBuilder b = new SpannableStringBuilder(Ui.rich(s));
        String lower = b.toString().toLowerCase(Locale.ROOT);
        for (String m : marks) {
            String ml = m.toLowerCase(Locale.ROOT);
            if (ml.isEmpty()) continue;
            int at = lower.indexOf(ml);
            if (at < 0) continue;
            int end = at + ml.length();
            b.setSpan(new BackgroundColorSpan(Ui.MARK_GOOD), at, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            b.setSpan(new ForegroundColorSpan(0xFFFFFFFF), at, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return b;
    }

    /** Tách bài thành đoạn ngắn: theo dòng trước, đoạn dài thì gom câu lại thành khúc khoảng 220 ký tự. */
    static List<String> split(String body) {
        List<String> out = new ArrayList<>();
        if (body == null) body = "";
        for (String block : body.split("\\n+")) {
            String b = block.trim();
            if (b.isEmpty()) continue;
            if (b.length() <= 240) {
                out.add(b);
                continue;
            }
            List<String> sents = new ArrayList<>();
            StringBuilder cur = new StringBuilder();
            boolean code = false;
            for (int i = 0; i < b.length(); i++) {
                char ch = b.charAt(i);
                cur.append(ch);
                if (ch == '`') code = !code;
                boolean end = !code && (ch == '.' || ch == '!' || ch == '?')
                        && i + 2 < b.length() && b.charAt(i + 1) == ' ' && !Character.isLowerCase(b.charAt(i + 2));
                if (end) {
                    sents.add(cur.toString().trim());
                    cur.setLength(0);
                }
            }
            if (cur.toString().trim().length() > 0) sents.add(cur.toString().trim());
            StringBuilder chunk = new StringBuilder();
            for (String s : sents) {
                if (chunk.length() > 0 && chunk.length() + 1 + s.length() > 220) {
                    out.add(chunk.toString());
                    chunk.setLength(0);
                }
                if (chunk.length() > 0) chunk.append(' ');
                chunk.append(s);
            }
            if (chunk.length() > 0) out.add(chunk.toString());
        }
        if (out.isEmpty()) out.add(body);
        return out;
    }

    // ---------- Câu hỏi ----------

    private void buildQuestions() {
        int n = lesson.items.length;
        for (int k = 0; k < n; k++) {
            final int idx = k;
            Lesson.Item it = lesson.items[k];
            LinearLayout panel = Ui.vbox(a);
            panel.setBackground(Ui.glass(a, 0x4D000000, 22));
            int p = Ui.dp(a, 18);
            panel.setPadding(p, Ui.dp(a, 16), p, Ui.dp(a, 18));
            panel.addView(Ui.text(a, "Câu " + (k + 1) + " trên " + n, 13, Ui.MUTED, 600));
            panel.addView(Ui.text(a, it.q, 18, Ui.TEXT, 600), Ui.lp(-1, -2, Ui.dp(a, 6)));

            LinearLayout row = Ui.hbox(a);
            EditText e = answerField(LessonBank.mask(it.answers[0]));
            e.setOnEditorActionListener((v, actionId, ev) -> {
                // Có bàn phím gửi Enter thành hai nhịp nhấn và nhả: chỉ tính nhịp nhấn, kẻo một lần sai thành hai
                if (ev == null || ev.getAction() == android.view.KeyEvent.ACTION_DOWN) submit(idx);
                return true;
            });
            e.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int st, int c, int af) { }
                @Override public void onTextChanged(CharSequence s, int st, int b, int c) { }
                @Override public void afterTextChanged(Editable s) {
                    host.onActive();
                }
            });
            row.addView(e, Ui.weight(0));
            FrameLayout send = Ui.roundButton(a, R.drawable.ic_up, Ui.SIGNAL, Ui.ON_SIGNAL, 50);
            send.setContentDescription("Gửi đáp án");
            send.setOnClickListener(v -> submit(idx));
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(Ui.dp(a, 50), Ui.dp(a, 50));
            slp.leftMargin = Ui.dp(a, 10);
            row.addView(send, slp);
            panel.addView(row, Ui.lp(-1, -2, Ui.dp(a, 14)));

            LinearLayout fb = Ui.vbox(a);
            fb.setVisibility(View.GONE);
            panel.addView(fb, Ui.lp(-1, -2, Ui.dp(a, 12)));

            questionBox.addView(panel, Ui.lp(-1, -2, Ui.dp(a, k == 0 ? 0 : 14)));
            inputs[k] = e;
            sends[k] = send;
            panels[k] = panel;
            feedbacks[k] = fb;
        }
    }

    private EditText answerField(String mask) {
        EditText e = new EditText(a);
        e.setSingleLine(true);
        e.setTextSize(17);
        e.setTextColor(Ui.TEXT);
        e.setHintTextColor(0x80FFFFFF);
        e.setHint(mask);
        e.setTypeface(Typeface.MONOSPACE);
        // Tắt gợi ý và tự sửa của bàn phím: đáp án là thuật ngữ, tự sửa chỉ làm sai thêm
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
        e.setImeOptions(EditorInfo.IME_ACTION_DONE | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        e.setPadding(Ui.dp(a, 16), Ui.dp(a, 13), Ui.dp(a, 16), Ui.dp(a, 13));
        e.setBackground(field(Ui.GLASS_EDGE));
        e.setOnFocusChangeListener((v, f) -> {
            if (v.isEnabled()) v.setBackground(field(f ? Ui.SIGNAL : Ui.GLASS_EDGE));
        });
        return e;
    }

    private android.graphics.drawable.GradientDrawable field(int stroke) {
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setColor(0x66000000);
        g.setCornerRadius(Ui.dp(a, 16));
        g.setStroke(Ui.dp(a, 1.5f), stroke);
        return g;
    }

    private void submit(int k) {
        if (done[k]) return;
        Lesson.Item it = lesson.items[k];
        String in = inputs[k].getText().toString();
        if (LessonBank.normalize(in).isEmpty()) return;
        host.onActive();
        if (LessonBank.matches(it, in)) {
            done[k] = true;
            EditText e = inputs[k];
            e.setText(it.answers[0]);
            e.setEnabled(false);
            e.setTextColor(Ui.GOOD);
            e.setBackground(field(Ui.GOOD));
            sends[k].setVisibility(View.GONE);
            panels[k].setBackground(Ui.glass(a, 0x5512302A, 22));
            showFeedback(k, true, "Đúng.", it.explain);
            marks.add(it.answers[0]);
            for (int i = 0; i < paras.size(); i++) paras.get(i).setText(render(raw.get(i)));
            host.onAnswered(k, wrong[k] == 0);
            int nextOpen = -1;
            for (int i = 0; i < done.length; i++) if (!done[i]) { nextOpen = i; break; }
            if (nextOpen < 0) host.onAllAnswered(totalWrong == 0);
            else inputs[nextOpen].requestFocus();
        } else {
            wrong[k]++;
            totalWrong++;
            inputs[k].setBackground(field(Ui.BAD));
            ObjectAnimator.ofFloat(inputs[k], "translationX", 0, 16, -16, 10, -10, 5, -5, 0).setDuration(360).start();
            StringBuilder help = new StringBuilder("Đọc lại bài ở trên rồi thử tiếp.");
            if (wrong[k] >= 2 && it.hint != null) help.append("\nGợi ý: ").append(it.hint);
            if (wrong[k] >= (it.hint != null ? 3 : 2)) {
                help.append("\nĐáp án bắt đầu bằng \"").append(prefix(it.answers[0])).append("\".");
            }
            showFeedback(k, false, "Chưa đúng (lần " + wrong[k] + ").", help.toString());
            // Bàn phím đang mở: kéo cả khung câu hỏi lên để thấy dòng báo sai và gợi ý
            panels[k].post(() -> panels[k].requestRectangleOnScreen(
                    new android.graphics.Rect(0, 0, panels[k].getWidth(), panels[k].getHeight() + Ui.dp(a, 12)), false));
            host.onWrong(k, wrong[k]);
        }
    }

    private void showFeedback(int k, boolean ok, String head, String body) {
        LinearLayout fb = feedbacks[k];
        fb.removeAllViews();
        fb.addView(Ui.text(a, head, 15, ok ? Ui.GOOD : Ui.BAD, 700));
        if (body != null && !body.isEmpty()) {
            fb.addView(Ui.text(a, body, 15, ok ? 0xD9FFFFFF : Ui.TEXT, 400), Ui.lp(-1, -2, Ui.dp(a, 2)));
        }
        fb.setVisibility(View.VISIBLE);
    }

    /** Phần đầu của đáp án tới hết chữ/số đầu tiên, ví dụ "-sS" thành "-s", "/etc/shadow" thành "/e". */
    static String prefix(String s) {
        for (int i = 0; i < s.length(); i++) {
            if (Character.isLetterOrDigit(s.charAt(i))) return s.substring(0, i + 1);
        }
        return s.substring(0, Math.min(1, s.length()));
    }

    static String hostOf(String url) {
        try {
            String h = android.net.Uri.parse(url).getHost();
            if (h == null) return url;
            return h.startsWith("www.") ? h.substring(4) : h;
        } catch (Exception e) {
            return url;
        }
    }
}
