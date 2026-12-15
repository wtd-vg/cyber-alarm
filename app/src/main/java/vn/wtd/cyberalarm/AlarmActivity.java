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
import android.widget.Button;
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
    private LinearLayout root;
    private TextView clock;
    private TextView progress;
    private TextView topic;
    private TextView question;
    private TextView feedback;
    private LinearLayout optionsBox;
    private Button nextBtn;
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

    private void buildUi() {
        int pad = Ui.dp(this, 20);
        scroll = new ScrollView(this);
        scroll.setBackgroundColor(Ui.BG);
        // Android 15+ bắt vẽ tràn dưới thanh trạng thái: chừa chỗ cho thanh trạng thái và thanh điều hướng
        scroll.setFitsSystemWindows(true);
        scroll.setFillViewport(true);
        root = Ui.vbox(this);
        root.setPadding(pad, Ui.dp(this, 36), pad, pad);
        scroll.addView(root, new FrameLayout.LayoutParams(-1, -2));

        clock = Ui.text(this, "", 56, Ui.TEXT, true);
        clock.setGravity(Gravity.CENTER);
        root.addView(clock, Ui.lp(-1, -2, 0));

        TextView sub = Ui.text(this, "Trả lời đúng " + NEED + " câu liên tiếp để tắt báo thức", 15, Ui.MUTED, false);
        sub.setGravity(Gravity.CENTER);
        root.addView(sub, Ui.lp(-1, -2, Ui.dp(this, 4)));

        progress = Ui.text(this, "", 28, Ui.ACCENT, true);
        progress.setGravity(Gravity.CENTER);
        root.addView(progress, Ui.lp(-1, -2, Ui.dp(this, 12)));

        LinearLayout card = Ui.vbox(this);
        card.setBackground(Ui.rounded(this, Ui.CARD, Ui.BORDER, 18));
        card.setPadding(pad, pad, pad, pad);
        root.addView(card, Ui.lp(-1, -2, Ui.dp(this, 16)));

        topic = Ui.text(this, "", 13, Ui.ACCENT, true);
        card.addView(topic, Ui.lp(-1, -2, 0));
        question = Ui.text(this, "", 19, Ui.TEXT, true);
        card.addView(question, Ui.lp(-1, -2, Ui.dp(this, 8)));

        optionsBox = Ui.vbox(this);
        root.addView(optionsBox, Ui.lp(-1, -2, Ui.dp(this, 14)));

        feedback = Ui.text(this, "", 15, Ui.TEXT, false);
        feedback.setPadding(pad, pad, pad, pad);
        feedback.setVisibility(View.GONE);
        root.addView(feedback, Ui.lp(-1, -2, Ui.dp(this, 14)));

        nextBtn = Ui.button(this, "Câu tiếp theo →", Ui.ACCENT, 0, Ui.BG);
        nextBtn.setVisibility(View.GONE);
        nextBtn.setOnClickListener(v -> nextQuestion());
        root.addView(nextBtn, Ui.lp(-1, -2, Ui.dp(this, 12)));

        setContentView(scroll);
    }

    private void nextQuestion() {
        if (solved) return;
        current = bank.next(asked);
        answeredCurrent = false;
        feedback.setVisibility(View.GONE);
        nextBtn.setVisibility(View.GONE);
        optionsBox.removeAllViews();
        updateProgress();
        if (current == null) {
            // Dữ liệu câu hỏi hỏng: không để người dùng kẹt
            topic.setText("LỖI DỮ LIỆU");
            question.setText("Không đọc được câu hỏi nào. Bấm nút dưới để tắt báo thức.");
            Button off = Ui.button(this, "Tắt báo thức", Ui.BAD, 0, Ui.TEXT);
            off.setOnClickListener(v -> onSolved());
            optionsBox.addView(off, Ui.lp(-1, -2, 0));
            return;
        }
        asked.add(current.id);
        topic.setText(topicLabel(current));
        question.setText(current.q);
        for (int i = 0; i < current.options.length; i++) {
            final int idx = i;
            Button o = Ui.button(this, (char) ('A' + i) + ".  " + current.options[i], Ui.CARD, Ui.BORDER, Ui.TEXT);
            o.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            o.setOnClickListener(v -> answer(idx));
            optionsBox.addView(o, Ui.lp(-1, -2, i == 0 ? 0 : Ui.dp(this, 10)));
        }
        scroll.post(() -> scroll.smoothScrollTo(0, 0));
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

        for (int i = 0; i < optionsBox.getChildCount(); i++) {
            View v = optionsBox.getChildAt(i);
            v.setEnabled(false);
            if (i == current.answer) v.setBackground(Ui.rounded(this, Ui.GOOD_BG, Ui.GOOD, 14));
            else if (i == idx) v.setBackground(Ui.rounded(this, Ui.BAD_BG, Ui.BAD, 14));
        }
        updateProgress();

        String head = ok
                ? "✅ Đúng! (" + streak + "/" + NEED + ")"
                : "❌ Sai rồi, chuỗi về 0. Đáp án đúng: " + (char) ('A' + current.answer);
        feedback.setText(head + "\n\n" + current.explain);
        feedback.setBackground(Ui.rounded(this, ok ? Ui.GOOD_BG : Ui.BAD_BG, ok ? Ui.GOOD : Ui.BAD, 14));
        feedback.setVisibility(View.VISIBLE);

        if (ok && streak >= NEED) {
            handler.postDelayed(this::onSolved, 1500);
        } else {
            nextBtn.setText(ok ? "Câu tiếp theo →" : "Thử câu khác →");
            nextBtn.setVisibility(View.VISIBLE);
        }
        scroll.post(() -> scroll.smoothScrollTo(0, feedback.getTop()));
    }

    private void updateProgress() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < NEED; i++) {
            if (i > 0) sb.append("  ");
            sb.append(i < streak ? "●" : "○");
        }
        progress.setText(sb.toString());
    }

    private String topicLabel(Question q) {
        String t;
        switch (q.topic == null ? "" : q.topic) {
            case "web": t = "WEB"; break;
            case "network": t = "MẠNG"; break;
            case "pentest": t = "PENTEST / RED TEAM"; break;
            case "soc": t = "SOC / BLUE TEAM"; break;
            case "dfir": t = "DFIR / ĐIỀU TRA SỐ"; break;
            case "ctf": t = "CTF"; break;
            case "crypto": t = "MẬT MÃ"; break;
            case "reverse": t = "REVERSE"; break;
            case "malware": t = "MALWARE"; break;
            case "linux": t = "LINUX"; break;
            case "news": t = "TIN AN NINH"; break;
            default: t = "AN NINH MẠNG"; break;
        }
        if (q.daily) {
            t = "🆕 " + t;
            if (q.date != null && !q.date.isEmpty()) t += " · " + q.date;
        }
        return t;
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
        int pad = Ui.dp(this, 20);
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(Ui.BG);
        sv.setFitsSystemWindows(true);
        LinearLayout box = Ui.vbox(this);
        box.setPadding(pad, Ui.dp(this, 40), pad, pad);
        sv.addView(box, new FrameLayout.LayoutParams(-1, -2));

        box.addView(Ui.text(this, "☀️ Chào buổi sáng!", 30, Ui.TEXT, true));
        box.addView(Ui.text(this, "Tỉnh sau " + StatsStore.formatDur(secs) + " · trả lời " + answered
                + " câu, đúng " + correct, 15, Ui.MUTED, false), Ui.lp(-1, -2, Ui.dp(this, 6)));
        box.addView(Ui.text(this, "Ôn lại sáng nay", 18, Ui.ACCENT, true), Ui.lp(-1, -2, Ui.dp(this, 22)));

        for (int i = 0; i < history.size(); i++) {
            Question q = history.get(i);
            boolean ok = historyOk.get(i);
            LinearLayout card = Ui.vbox(this);
            card.setPadding(pad, Ui.dp(this, 14), pad, Ui.dp(this, 14));
            card.setBackground(Ui.rounded(this, Ui.CARD, ok ? Ui.GOOD : Ui.BAD, 14));
            card.addView(Ui.text(this, (ok ? "✅ " : "❌ ") + q.q, 15, Ui.TEXT, true));
            card.addView(Ui.text(this, "→ " + q.options[q.answer], 14, Ui.GOOD, true), Ui.lp(-1, -2, Ui.dp(this, 6)));
            card.addView(Ui.text(this, q.explain, 14, Ui.MUTED, false), Ui.lp(-1, -2, Ui.dp(this, 6)));
            if (q.source != null) {
                final String url = q.source;
                TextView link = Ui.text(this, "🔗 Đọc bài gốc", 14, Ui.ACCENT, true);
                link.setOnClickListener(v -> {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
                    } catch (Exception ignored) {
                    }
                });
                card.addView(link, Ui.lp(-1, -2, Ui.dp(this, 8)));
            }
            box.addView(card, Ui.lp(-1, -2, Ui.dp(this, 10)));
        }

        Button done = Ui.button(this, "Xong", Ui.ACCENT, 0, Ui.BG);
        done.setOnClickListener(v -> finish());
        box.addView(done, Ui.lp(-1, -2, Ui.dp(this, 20)));
        setContentView(sv);
        sv.requestApplyInsets();
    }
}
