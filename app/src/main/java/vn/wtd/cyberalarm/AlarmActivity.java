package vn.wtd.cyberalarm;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.window.OnBackInvokedDispatcher;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Màn hình khi báo thức reo: phải trả lời đúng NEED câu liên tiếp mới tắt được. */
public class AlarmActivity extends Activity {
    public static final int NEED = 3;
    public static volatile boolean visible = false;

    private QuestionBank bank;
    private final Set<String> asked = new HashSet<>();
    private final List<Question> history = new ArrayList<>();
    private final List<Boolean> historyOk = new ArrayList<>();
    private int streak = 0;
    private int answered = 0;
    private int correct = 0;
    private Question current;
    private boolean answeredCurrent = false;
    private boolean solved = false;

    private ScrollView scroll;
    private TextView clock;
    private final List<View> slots = new ArrayList<>();
    private TextView topic;
    private TextView question;
    private LinearLayout optionsBox;
    private final List<LinearLayout> optionRows = new ArrayList<>();
    private LinearLayout feedback;
    private TextView nextBtn;
    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
        } else {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                    | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        }
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (Build.VERSION.SDK_INT >= 33) {
            // Chặn cử chỉ/nút Back
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    OnBackInvokedDispatcher.PRIORITY_OVERLAY, () -> { });
        }
        if (!AlarmService.ringing) {
            // Mở lại từ thông báo cũ khi không còn reo
            finish();
            return;
        }
        bank = new QuestionBank(this);
        buildUi();
        nextQuestion();
        handler.post(clockTick);
    }

    @Override
    protected void onResume() {
        super.onResume();
        visible = true;
    }

    @Override
    protected void onPause() {
        super.onPause();
        visible = false;
    }

    @Override
    protected void onDestroy() {
        visible = false;
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    @SuppressWarnings("deprecation")
    @Override
    public void onBackPressed() {
        // Không cho thoát bằng nút Back
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        // Nút âm lượng không tắt được chuông, chỉ tạm hạ nhỏ khi đang trả lời
        if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN || keyCode == KeyEvent.KEYCODE_VOLUME_UP
                || keyCode == KeyEvent.KEYCODE_VOLUME_MUTE) {
            AlarmService.userActive();
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        AlarmService.userActive();
        return super.dispatchTouchEvent(ev);
    }

    private final Runnable clockTick = new Runnable() {
        @Override
        public void run() {
            if (clock != null) clock.setText(new SimpleDateFormat("HH:mm", Locale.US).format(new Date()));
            handler.postDelayed(this, 1000);
        }
    };

    private ScrollView page(LinearLayout content) {
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(Ui.BG);
        // Android 15+ bắt vẽ tràn dưới thanh trạng thái: chừa chỗ cho thanh trạng thái và thanh điều hướng
        sv.setFitsSystemWindows(true);
        sv.setFillViewport(true);
        int pad = Ui.dp(this, 22);
        content.setPadding(pad, Ui.dp(this, 12), pad, Ui.dp(this, 28));
        sv.addView(content, new FrameLayout.LayoutParams(-1, -2));
        return sv;
    }

    private void buildUi() {
        LinearLayout root = Ui.vbox(this);
        scroll = page(root);

        clock = Ui.clock(this, "", 76);
        root.addView(clock);
        root.addView(Ui.text(this, "Đúng " + NEED + " câu liên tiếp để tắt chuông. Sai một câu là tính lại từ đầu.",
                15, Ui.MUTED, 400), Ui.lp(-1, -2, Ui.dp(this, 2)));

        // Ba ô khoá: mỗi câu đúng sáng một ô
        LinearLayout slotRow = Ui.hbox(this);
        for (int i = 0; i < NEED; i++) {
            View s = new View(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(this, 10), 1f);
            if (i > 0) lp.leftMargin = Ui.dp(this, 8);
            slotRow.addView(s, lp);
            slots.add(s);
        }
        root.addView(slotRow, Ui.lp(-1, -2, Ui.dp(this, 18)));

        topic = Ui.text(this, "", 14, Ui.SIGNAL, 600);
        root.addView(topic, Ui.lp(-1, -2, Ui.dp(this, 34)));
        question = Ui.text(this, "", 22, Ui.TEXT, 500);
        root.addView(question, Ui.lp(-1, -2, Ui.dp(this, 8)));

        optionsBox = Ui.vbox(this);
        root.addView(optionsBox, Ui.lp(-1, -2, Ui.dp(this, 22)));

        feedback = Ui.vbox(this);
        int fp = Ui.dp(this, 18);
        feedback.setPadding(fp, fp, fp, fp);
        feedback.setVisibility(View.GONE);
        root.addView(feedback, Ui.lp(-1, -2, Ui.dp(this, 16)));

        nextBtn = Ui.primary(this, "Câu tiếp theo");
        nextBtn.setVisibility(View.GONE);
        nextBtn.setOnClickListener(v -> nextQuestion());
        root.addView(nextBtn, Ui.lp(-1, -2, Ui.dp(this, 14)));

        setContentView(scroll);
        updateProgress(false);
    }

    private void nextQuestion() {
        if (solved) return;
        current = bank.next(asked);
        answeredCurrent = false;
        feedback.setVisibility(View.GONE);
        nextBtn.setVisibility(View.GONE);
        optionsBox.removeAllViews();
        optionRows.clear();
        updateProgress(false);
        if (current == null) {
            // Dữ liệu câu hỏi hỏng: không để người dùng kẹt
            topic.setText("Lỗi dữ liệu");
            topic.setTextColor(Ui.BAD);
            question.setText("Không đọc được câu hỏi nào. Bấm nút dưới để tắt báo thức.");
            TextView off = Ui.primary(this, "Tắt báo thức");
            off.setOnClickListener(v -> onSolved());
            optionsBox.addView(off, Ui.lp(-1, -2, 0));
            return;
        }
        asked.add(current.id);
        topic.setText(topicLabel(current));
        question.setText(current.q);
        for (int i = 0; i < current.options.length; i++) {
            final int idx = i;
            LinearLayout row = optionRow(i, current.options[i]);
            row.setOnClickListener(v -> answer(idx));
            optionsBox.addView(row, Ui.lp(-1, -2, i == 0 ? 0 : Ui.dp(this, 10)));
            optionRows.add(row);
        }
        scroll.post(() -> scroll.smoothScrollTo(0, 0));
    }

    /** Một đáp án: ô chữ cái tròn bên trái, nội dung bên phải. */
    private LinearLayout optionRow(int i, String label) {
        LinearLayout row = Ui.hbox(this);
        row.setMinimumHeight(Ui.dp(this, 60));
        row.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 16), Ui.dp(this, 12));
        row.setBackground(Ui.pressable(this, Ui.SURFACE, 0, 18));
        row.setClickable(true);
        row.setFocusable(true);

        TextView badge = Ui.text(this, String.valueOf((char) ('A' + i)), 15, Ui.MUTED, 600);
        badge.setGravity(Gravity.CENTER);
        badge.setIncludeFontPadding(false);
        badge.setBackground(Ui.rounded(this, Ui.BG, 0, 17));
        int size = Ui.dp(this, 34);
        row.addView(badge, new LinearLayout.LayoutParams(size, size));

        TextView t = Ui.text(this, label, 17, Ui.TEXT, 400);
        LinearLayout.LayoutParams lp = Ui.weight(0);
        lp.leftMargin = Ui.dp(this, 14);
        row.addView(t, lp);
        return row;
    }

    private void styleOption(LinearLayout row, int fill, int stroke, int badgeFill, int badgeText, float alpha) {
        row.setBackground(Ui.rounded(this, fill, stroke, 18));
        TextView badge = (TextView) row.getChildAt(0);
        badge.setBackground(Ui.rounded(this, badgeFill, 0, 17));
        badge.setTextColor(badgeText);
        row.setAlpha(alpha);
    }

    private void answer(int idx) {
        if (current == null || answeredCurrent || solved) return;
        answeredCurrent = true;
        boolean ok = idx == current.answer;
        answered++;
        if (ok) {
            correct++;
            streak++;
        } else {
            streak = 0;
        }
        bank.markResult(current.id, ok);
        history.add(current);
        historyOk.add(ok);

        for (int i = 0; i < optionRows.size(); i++) {
            LinearLayout row = optionRows.get(i);
            row.setEnabled(false);
            row.setClickable(false);
            if (i == current.answer) styleOption(row, Ui.GOOD_BG, Ui.GOOD, Ui.GOOD, Ui.BG, 1f);
            else if (i == idx) styleOption(row, Ui.BAD_BG, Ui.BAD, Ui.BAD, Ui.BG, 1f);
            else row.setAlpha(0.45f);
        }
        updateProgress(!ok);

        feedback.removeAllViews();
        int left = NEED - streak;
        String head = ok
                ? (left > 0 ? "Đúng. Còn " + left + " câu nữa." : "Đúng cả " + NEED + " câu. Chuông tắt.")
                : "Chưa đúng, đáp án là " + (char) ('A' + current.answer) + ". Chuỗi tính lại từ đầu.";
        feedback.addView(Ui.text(this, head, 17, ok ? Ui.GOOD : Ui.BAD, 600));
        feedback.addView(Ui.text(this, current.explain, 15, Ui.TEXT, 400), Ui.lp(-1, -2, Ui.dp(this, 8)));
        feedback.setBackground(Ui.rounded(this, ok ? Ui.GOOD_BG : Ui.BAD_BG, 0, 18));
        feedback.setVisibility(View.VISIBLE);

        if (ok && streak >= NEED) {
            handler.postDelayed(this::onSolved, 1500);
        } else {
            nextBtn.setText(ok ? "Câu tiếp theo" : "Thử câu khác");
            nextBtn.setVisibility(View.VISIBLE);
        }
        scroll.post(() -> scroll.smoothScrollTo(0, feedback.getTop() - Ui.dp(this, 24)));
    }

    /** Tô ba ô khoá theo chuỗi hiện tại; trả lời sai thì cả ba nháy đỏ rồi tắt. */
    private void updateProgress(boolean wrongFlash) {
        for (int i = 0; i < slots.size(); i++) {
            View s = slots.get(i);
            if (wrongFlash) {
                s.setBackground(Ui.rounded(this, Ui.BAD, 0, 5));
                continue;
            }
            boolean on = i < streak;
            s.setBackground(Ui.rounded(this, on ? Ui.SIGNAL : Ui.LINE, 0, 5));
            if (on && i == streak - 1 && answeredCurrent) {
                s.setScaleY(0.3f);
                s.animate().scaleY(1f).setDuration(220).start();
            }
        }
        if (wrongFlash) handler.postDelayed(() -> updateProgress(false), 700);
    }

    private String topicLabel(Question q) {
        String t;
        switch (q.topic == null ? "" : q.topic) {
            case "web": t = "Web"; break;
            case "network": t = "Mạng"; break;
            case "pentest": t = "Pentest, red team"; break;
            case "soc": t = "SOC, blue team"; break;
            case "dfir": t = "DFIR, điều tra số"; break;
            case "ctf": t = "CTF"; break;
            case "crypto": t = "Mật mã"; break;
            case "reverse": t = "Reverse"; break;
            case "malware": t = "Malware"; break;
            case "linux": t = "Linux"; break;
            case "news": t = "Tin an ninh mạng"; break;
            default: t = "An ninh mạng"; break;
        }
        if (q.daily) {
            String d = shortDate(q.date);
            t += d.isEmpty() ? ", câu mới" : ", câu mới ngày " + d;
        }
        return t;
    }

    /** "2026-12-15" -> "15/12" */
    private static String shortDate(String iso) {
        if (iso == null || iso.length() < 10) return "";
        return iso.substring(8, 10) + "/" + iso.substring(5, 7);
    }

    private void onSolved() {
        if (solved) return;
        solved = true;
        long started = AlarmService.ringStartedAt;
        long secs = started > 0 ? (System.currentTimeMillis() - started) / 1000 : 0;
        if (AlarmService.ringingAlarmId != AlarmScheduler.TEST_ALARM_ID) {
            StatsStore.recordWake(this, secs, answered, correct);
        }
        AlarmService.stop(this);
        showSummary(secs);
    }

    private void showSummary(long secs) {
        handler.removeCallbacks(clockTick);
        clock = null;
        LinearLayout box = Ui.vbox(this);
        ScrollView sv = page(box);

        box.addView(Ui.text(this, "Chào buổi sáng.", 36, Ui.TEXT, 300), Ui.lp(-1, -2, Ui.dp(this, 16)));
        box.addView(Ui.text(this, "Tỉnh sau " + StatsStore.formatDur(secs) + ", trả lời " + answered
                + " câu, đúng " + correct + " câu.", 16, Ui.MUTED, 400), Ui.lp(-1, -2, Ui.dp(this, 6)));
        box.addView(Ui.text(this, "Ôn lại sáng nay", 22, Ui.TEXT, 500), Ui.lp(-1, -2, Ui.dp(this, 36)));

        for (int i = 0; i < history.size(); i++) {
            Question q = history.get(i);
            boolean ok = historyOk.get(i);
            LinearLayout item = Ui.hbox(this);
            item.setGravity(Gravity.TOP);

            View bar = new View(this);
            bar.setBackground(Ui.rounded(this, ok ? Ui.GOOD : Ui.BAD, 0, 2));
            item.addView(bar, new LinearLayout.LayoutParams(Ui.dp(this, 4), -1));

            LinearLayout body = Ui.vbox(this);
            body.addView(Ui.text(this, q.q, 16, Ui.TEXT, 500));
            body.addView(Ui.text(this, "Đáp án: " + q.options[q.answer], 15, Ui.GOOD, 500), Ui.lp(-1, -2, Ui.dp(this, 6)));
            body.addView(Ui.text(this, q.explain, 14, Ui.MUTED, 400), Ui.lp(-1, -2, Ui.dp(this, 6)));
            if (q.source != null) {
                final String url = q.source;
                TextView link = Ui.text(this, "Đọc bài gốc", 14, Ui.SIGNAL, 600);
                link.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
                link.setOnClickListener(v -> {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
                    } catch (Exception ignored) {
                    }
                });
                body.addView(link, Ui.lp(-2, -2, Ui.dp(this, 2)));
            }
            LinearLayout.LayoutParams blp = Ui.weight(0);
            blp.leftMargin = Ui.dp(this, 14);
            item.addView(body, blp);
            box.addView(item, Ui.lp(-1, -2, Ui.dp(this, i == 0 ? 16 : 26)));
        }

        TextView done = Ui.primary(this, "Xong");
        done.setOnClickListener(v -> finish());
        box.addView(done, Ui.lp(-1, -2, Ui.dp(this, 32)));
        setContentView(sv);
        sv.requestApplyInsets();
    }
}
