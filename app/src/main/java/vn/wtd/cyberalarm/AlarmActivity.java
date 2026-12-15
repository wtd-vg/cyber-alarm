package vn.wtd.cyberalarm;

import android.animation.ObjectAnimator;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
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

/**
 * Màn hình khi báo thức reo: làm xong PARTS phần mới tắt được.
 * Mỗi phần: đọc một bài ngắn rồi gõ đáp án cho các câu hỏi (đáp án luôn nằm trong bài).
 */
public class AlarmActivity extends Activity {
    public static final int PARTS = 3;
    public static volatile boolean visible = false;

    private static final int STATE_CLEAN = 0;   // không gõ sai lần nào
    private static final int STATE_HELPED = 1;  // có gõ sai
    private static final int STATE_SWAPPED = 2; // bỏ, đổi sang bài khác

    private LessonBank bank;
    private final Set<String> used = new HashSet<>();
    private final Set<String> topics = new HashSet<>();
    private final List<Lesson> history = new ArrayList<>();
    private final List<Integer> historyState = new ArrayList<>();
    private int part = 0;
    private Lesson lesson;
    private int[] wrong;
    private boolean[] done;
    private int partWrong = 0;
    private int questionsDone = 0;
    private int firstTry = 0;
    private boolean solved = false;

    private ScrollView scroll;
    private TextView clock;
    private final List<LinearLayout> tracks = new ArrayList<>();
    private LinearLayout partBox;
    private EditText[] inputs;
    private TextView[] sendBtns;
    private LinearLayout[] feedbacks;
    private TextView nextBtn;
    private TextView swapBtn;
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
        bank = new LessonBank(this);
        buildUi();
        startPart();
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
        // Nút âm lượng không tắt được chuông, chỉ tạm hạ nhỏ khi đang làm bài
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

    private LinearLayout newContent() {
        LinearLayout content = Ui.vbox(this);
        int pad = Ui.dp(this, 22);
        content.setPadding(pad, Ui.dp(this, 12), pad, Ui.dp(this, 28));
        // Giữ tiêu điểm ở đây để bàn phím không tự bật lên che bài đọc
        content.setFocusableInTouchMode(true);
        return content;
    }

    private void buildUi() {
        LinearLayout root = newContent();
        ScrollView[] out = new ScrollView[1];
        View page = Ui.page(this, root, out);
        scroll = out[0];

        clock = Ui.clock(this, "", 52);
        root.addView(clock);
        root.addView(Ui.text(this, "Làm xong " + PARTS + " phần để tắt chuông: đọc bài, rồi gõ đáp án. Đáp án nằm ngay trong bài.",
                15, Ui.MUTED, 400), Ui.lp(-1, -2, Ui.dp(this, 2)));

        // Ba thanh tiến độ, mỗi thanh một phần, đầy dần theo số câu đã đúng
        LinearLayout row = Ui.hbox(this);
        for (int i = 0; i < PARTS; i++) {
            LinearLayout track = new LinearLayout(this);
            track.setBackground(Ui.rounded(this, Ui.LINE, 0, 5));
            track.setWeightSum(1);
            View fill = new View(this);
            fill.setBackground(Ui.rounded(this, Ui.SIGNAL, 0, 5));
            track.addView(fill, new LinearLayout.LayoutParams(0, -1, 0));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(this, 10), 1f);
            if (i > 0) lp.leftMargin = Ui.dp(this, 8);
            row.addView(track, lp);
            tracks.add(track);
        }
        root.addView(row, Ui.lp(-1, -2, Ui.dp(this, 16)));

        partBox = Ui.vbox(this);
        root.addView(partBox, Ui.lp(-1, -2, Ui.dp(this, 30)));
        setContentView(page);
    }

    private void startPart() {
        lesson = bank.next(used, topics);
        if (lesson == null) {
            // Dữ liệu bài học hỏng: không để người dùng kẹt
            partBox.removeAllViews();
            partBox.addView(Ui.text(this, "Không đọc được bài học nào. Bấm nút dưới để tắt báo thức.", 18, Ui.BAD, 500));
            TextView off = Ui.primary(this, "Tắt báo thức");
            off.setOnClickListener(v -> onSolved());
            partBox.addView(off, Ui.lp(-1, -2, Ui.dp(this, 20)));
            return;
        }
        used.add(lesson.id);
        topics.add(lesson.topic);
        wrong = new int[lesson.items.length];
        done = new boolean[lesson.items.length];
        partWrong = 0;
        renderPart();
        updateTracks();
        scroll.post(() -> scroll.scrollTo(0, 0));
    }

    private void renderPart() {
        partBox.removeAllViews();
        partBox.addView(Ui.text(this, "Phần " + (part + 1) + "/" + PARTS + ", " + topicLabel(lesson), 14, Ui.SIGNAL, 600));
        partBox.addView(Ui.text(this, lesson.title, 24, Ui.TEXT, 500), Ui.lp(-1, -2, Ui.dp(this, 6)));
        TextView body = Ui.text(this, "", 16.5f, Ui.TEXT, 400);
        body.setText(Ui.rich(lesson.body));
        body.setLineSpacing(0, 1.38f);
        partBox.addView(body, Ui.lp(-1, -2, Ui.dp(this, 14)));
        if (lesson.source != null) {
            partBox.addView(Ui.text(this, "Nguồn: " + host(lesson.source), 13, Ui.MUTED, 400), Ui.lp(-1, -2, Ui.dp(this, 10)));
        }
        partBox.addView(Ui.divider(this), new LinearLayout.LayoutParams(-1, Math.max(1, Ui.dp(this, 1))) {{
            topMargin = Ui.dp(AlarmActivity.this, 24);
        }});

        int n = lesson.items.length;
        inputs = new EditText[n];
        sendBtns = new TextView[n];
        feedbacks = new LinearLayout[n];
        for (int k = 0; k < n; k++) {
            final int idx = k;
            Lesson.Item it = lesson.items[k];
            partBox.addView(Ui.text(this, "Câu " + (k + 1), 13, Ui.MUTED, 600), Ui.lp(-1, -2, Ui.dp(this, k == 0 ? 20 : 26)));
            partBox.addView(Ui.text(this, it.q, 17, Ui.TEXT, 500), Ui.lp(-1, -2, Ui.dp(this, 4)));

            LinearLayout inputRow = Ui.hbox(this);
            EditText e = answerField(LessonBank.mask(it.answers[0]));
            e.setOnEditorActionListener((v, actionId, ev) -> {
                submit(idx);
                return true;
            });
            e.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
                @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
                @Override public void afterTextChanged(Editable s) {
                    AlarmService.userActive();
                    if (!done[idx]) e.setBackground(fieldBg(e.hasFocus() ? Ui.SIGNAL : Ui.LINE));
                }
            });
            inputRow.addView(e, Ui.weight(0));
            TextView send = Ui.chip(this, "Gửi", true);
            send.setOnClickListener(v -> submit(idx));
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-2, -2);
            slp.leftMargin = Ui.dp(this, 10);
            inputRow.addView(send, slp);
            partBox.addView(inputRow, Ui.lp(-1, -2, Ui.dp(this, 12)));

            LinearLayout fb = Ui.vbox(this);
            fb.setVisibility(View.GONE);
            partBox.addView(fb, Ui.lp(-1, -2, Ui.dp(this, 10)));
            inputs[k] = e;
            sendBtns[k] = send;
            feedbacks[k] = fb;
        }

        nextBtn = Ui.primary(this, "");
        nextBtn.setVisibility(View.GONE);
        nextBtn.setOnClickListener(v -> {
            part++;
            startPart();
        });
        partBox.addView(nextBtn, Ui.lp(-1, -2, Ui.dp(this, 28)));

        swapBtn = Ui.secondary(this, "Đổi bài khác", Ui.MUTED);
        swapBtn.setVisibility(View.GONE);
        swapBtn.setOnClickListener(v -> swapLesson());
        partBox.addView(swapBtn, Ui.lp(-1, -2, Ui.dp(this, 12)));
    }

    private EditText answerField(String mask) {
        EditText e = new EditText(this);
        e.setSingleLine(true);
        e.setTextSize(17);
        e.setTextColor(Ui.TEXT);
        e.setHintTextColor(Ui.MUTED);
        e.setHint(mask);
        e.setTypeface(Typeface.MONOSPACE);
        // Tắt gợi ý và tự sửa của bàn phím: đáp án là thuật ngữ, tự sửa chỉ làm sai thêm
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
        e.setImeOptions(EditorInfo.IME_ACTION_DONE | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        e.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
        e.setBackground(fieldBg(Ui.LINE));
        e.setOnFocusChangeListener((v, f) -> {
            if (v.isEnabled()) v.setBackground(fieldBg(f ? Ui.SIGNAL : Ui.LINE));
        });
        return e;
    }

    private android.graphics.drawable.Drawable fieldBg(int stroke) {
        return Ui.rounded(this, Ui.SURFACE, stroke, 14);
    }

    private void submit(int k) {
        if (solved || lesson == null || done[k]) return;
        Lesson.Item it = lesson.items[k];
        String in = inputs[k].getText().toString();
        if (LessonBank.normalize(in).isEmpty()) return;
        AlarmService.userActive();
        if (LessonBank.matches(it, in)) {
            done[k] = true;
            questionsDone++;
            if (wrong[k] == 0) firstTry++;
            EditText e = inputs[k];
            e.setText(it.answers[0]);
            e.setEnabled(false);
            e.setTextColor(Ui.GOOD);
            e.setBackground(Ui.rounded(this, Ui.GOOD_BG, Ui.GOOD, 14));
            sendBtns[k].setVisibility(View.GONE);
            showFeedback(k, true, "Đúng.", it.explain);
            updateTracks();
            int nextOpen = -1;
            for (int i = 0; i < done.length; i++) if (!done[i]) { nextOpen = i; break; }
            if (nextOpen < 0) partDone();
            else inputs[nextOpen].requestFocus();
        } else {
            wrong[k]++;
            partWrong++;
            inputs[k].setBackground(fieldBg(Ui.BAD));
            ObjectAnimator.ofFloat(inputs[k], "translationX", 0, 16, -16, 10, -10, 5, -5, 0).setDuration(360).start();
            StringBuilder help = new StringBuilder("Đọc lại bài rồi thử tiếp.");
            if (wrong[k] >= 2 && it.hint != null) help.append("\nGợi ý: ").append(it.hint);
            if (wrong[k] >= (it.hint != null ? 3 : 2)) {
                help.append("\nĐáp án bắt đầu bằng \"").append(prefix(it.answers[0])).append("\".");
            }
            showFeedback(k, false, "Chưa đúng (lần " + wrong[k] + ").", help.toString());
            if (wrong[k] >= 4) swapBtn.setVisibility(View.VISIBLE);
        }
    }

    /** Phần đầu của đáp án tới hết chữ/số đầu tiên, ví dụ "-sS" → "-s", "/etc/shadow" → "/e". */
    private static String prefix(String a) {
        for (int i = 0; i < a.length(); i++) {
            if (Character.isLetterOrDigit(a.charAt(i))) return a.substring(0, i + 1);
        }
        return a.substring(0, Math.min(1, a.length()));
    }

    private void showFeedback(int k, boolean ok, String head, String body) {
        LinearLayout fb = feedbacks[k];
        fb.removeAllViews();
        fb.addView(Ui.text(this, head, 15, ok ? Ui.GOOD : Ui.BAD, 600));
        if (body != null && !body.isEmpty()) {
            fb.addView(Ui.text(this, body, 15, ok ? Ui.MUTED : Ui.TEXT, 400), Ui.lp(-1, -2, Ui.dp(this, 2)));
        }
        fb.setVisibility(View.VISIBLE);
    }

    private void partDone() {
        history.add(lesson);
        historyState.add(partWrong == 0 ? STATE_CLEAN : STATE_HELPED);
        bank.markResult(lesson.id, partWrong == 0);
        swapBtn.setVisibility(View.GONE);
        hideKeyboard();
        if (part >= PARTS - 1) {
            nextBtn.setText("Xong cả " + PARTS + " phần, chuông tắt");
            nextBtn.setEnabled(false);
            nextBtn.setVisibility(View.VISIBLE);
            handler.postDelayed(this::onSolved, 1200);
        } else {
            nextBtn.setText("Sang phần " + (part + 2));
            nextBtn.setVisibility(View.VISIBLE);
        }
        scroll.post(() -> scroll.smoothScrollTo(0, partBox.getTop() + nextBtn.getBottom() - scroll.getHeight() + Ui.dp(this, 80)));
    }

    /** Bỏ bài đang làm (sau nhiều lần gõ sai), đổi sang bài khác cho phần này. */
    private void swapLesson() {
        if (solved || lesson == null) return;
        history.add(lesson);
        historyState.add(STATE_SWAPPED);
        bank.markResult(lesson.id, false);
        topics.remove(lesson.topic);
        hideKeyboard();
        startPart();
    }

    private void updateTracks() {
        for (int i = 0; i < tracks.size(); i++) {
            float frac;
            if (i < part) frac = 1f;
            else if (i > part || done == null) frac = 0f;
            else {
                int d = 0;
                for (boolean b : done) if (b) d++;
                frac = done.length == 0 ? 0f : (float) d / done.length;
            }
            View fill = tracks.get(i).getChildAt(0);
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) fill.getLayoutParams();
            lp.weight = frac;
            fill.setLayoutParams(lp);
        }
    }

    private void hideKeyboard() {
        View f = getCurrentFocus();
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (f != null && imm != null) imm.hideSoftInputFromWindow(f.getWindowToken(), 0);
        if (f != null) f.clearFocus();
    }

    private static String host(String url) {
        try {
            String h = Uri.parse(url).getHost();
            if (h == null) return url;
            return h.startsWith("www.") ? h.substring(4) : h;
        } catch (Exception e) {
            return url;
        }
    }

    static String topicName(String topic) {
        switch (topic == null ? "" : topic) {
            case "web": return "Web";
            case "network": return "Mạng";
            case "pentest": return "Pentest, red team";
            case "soc": return "SOC, blue team";
            case "dfir": return "DFIR, điều tra số";
            case "ctf": return "CTF";
            case "crypto": return "Mật mã";
            case "reverse": return "Reverse";
            case "malware": return "Malware";
            case "linux": return "Linux";
            case "cloud": return "Cloud";
            case "news": return "Tin an ninh mạng";
            default: return "An ninh mạng";
        }
    }

    private String topicLabel(Lesson l) {
        String t = topicName(l.topic);
        if (l.daily) {
            String d = shortDate(l.date);
            t += d.isEmpty() ? ", bài mới" : ", bài mới ngày " + d;
        }
        return t;
    }

    /** "2026-12-15" -> "15/12" */
    static String shortDate(String iso) {
        if (iso == null || iso.length() < 10) return "";
        return iso.substring(8, 10) + "/" + iso.substring(5, 7);
    }

    private void onSolved() {
        if (solved) return;
        solved = true;
        long started = AlarmService.ringStartedAt;
        long secs = started > 0 ? (System.currentTimeMillis() - started) / 1000 : 0;
        if (AlarmService.ringingAlarmId != AlarmScheduler.TEST_ALARM_ID) {
            StatsStore.recordWake(this, secs, questionsDone, firstTry);
        }
        AlarmService.stop(this);
        hideKeyboard();
        showSummary(secs);
        CyberWidget.refresh(getApplicationContext());
    }

    /**
     * Bản tin sáng: tối đa 5 tin quan trọng nhất từ 18h tối qua (gồm cả tin gấp bị giữ lại trong giờ yên lặng)
     * và các hạn chót trong 3 ngày tới. Đây là đoạn kết của buổi sáng, nên chỉ đưa thứ đáng đọc nhất.
     */
    private void morningBrief(LinearLayout box) {
        List<RadarItem> all = RadarStore.load(this);
        List<RadarItem> top = RadarStore.briefTop(this, all);
        List<RadarItem> due = RadarStore.briefDeadlines(this, all, top);

        LinearLayout head = Ui.hbox(this);
        head.addView(Ui.text(this, "Bản tin sáng", 22, Ui.TEXT, 500), Ui.weight(0));
        TextView radar = Ui.chip(this, "Mở Radar", false);
        radar.setOnClickListener(v -> openRadar());
        head.addView(radar);
        box.addView(head, Ui.lp(-1, -2, Ui.dp(this, 36)));

        if (top.isEmpty() && due.isEmpty()) {
            String s = all.isEmpty() ? "Radar chưa có tin trên máy. Mở Radar khi có mạng để tải lần đầu."
                    : "Từ tối qua tới giờ chưa có tin mới. Radar cập nhật mỗi giờ từ 7h.";
            box.addView(Ui.text(this, s, 15, Ui.MUTED, 400), Ui.lp(-1, -2, Ui.dp(this, 8)));
            return;
        }
        box.addView(Ui.text(this, top.isEmpty() ? "Không có tin mới từ tối qua." : "Đáng đọc nhất từ tối qua.",
                15, Ui.MUTED, 400), Ui.lp(-1, -2, Ui.dp(this, 4)));

        if (!top.isEmpty()) {
            LinearLayout list = briefList();
            for (int i = 0; i < top.size(); i++) {
                if (i > 0) list.addView(Ui.divider(this), briefLine());
                list.addView(briefRow(top.get(i), false));
            }
            box.addView(list, Ui.lp(-1, -2, Ui.dp(this, 12)));
        }
        if (!due.isEmpty()) {
            box.addView(Ui.text(this, "Hạn chót 3 ngày tới", 17, Ui.TEXT, 600), Ui.lp(-1, -2, Ui.dp(this, 22)));
            LinearLayout list = briefList();
            for (int i = 0; i < due.size(); i++) {
                if (i > 0) list.addView(Ui.divider(this), briefLine());
                list.addView(briefRow(due.get(i), true));
            }
            box.addView(list, Ui.lp(-1, -2, Ui.dp(this, 10)));
        }
    }

    private LinearLayout briefList() {
        LinearLayout l = Ui.vbox(this);
        l.setBackground(Ui.rounded(this, Ui.SURFACE, 0, 20));
        l.setClipToOutline(true);
        return l;
    }

    private LinearLayout.LayoutParams briefLine() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, Math.max(1, Ui.dp(this, 1)));
        lp.leftMargin = Ui.dp(this, 16);
        lp.rightMargin = Ui.dp(this, 16);
        return lp;
    }

    private View briefRow(RadarItem it, boolean deadlineFirst) {
        LinearLayout row = Ui.vbox(this);
        row.setBackground(Ui.pressable(this, Ui.SURFACE, 0, 20));
        row.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 14));
        row.setClickable(true);
        row.setOnClickListener(v -> openUrl(it.url, it.id));

        LinearLayout labels = Ui.hbox(this);
        if (it.urgent) {
            labels.addView(Ui.text(this, "Gấp", 13, Ui.BAD, 700));
            View gap = new View(this);
            labels.addView(gap, new LinearLayout.LayoutParams(Ui.dp(this, 10), 1));
        }
        labels.addView(Ui.text(this, it.catLabel(), 13, it.catColor(), 600));
        if (RadarStore.isSaved(this, it.id)) {
            View gap = new View(this);
            labels.addView(gap, new LinearLayout.LayoutParams(Ui.dp(this, 10), 1));
            labels.addView(Ui.text(this, "Đã lưu", 13, Ui.SIGNAL, 600));
        }
        row.addView(labels);

        TextView title = Ui.text(this, it.title, 16, Ui.TEXT, 500);
        title.setMaxLines(3);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        row.addView(title, Ui.lp(-1, -2, Ui.dp(this, 4)));
        String dl = it.deadlineLabel();
        if (deadlineFirst && dl != null) {
            row.addView(Ui.text(this, dl, 13, it.deadlineColor(), 600), Ui.lp(-1, -2, Ui.dp(this, 4)));
        } else {
            row.addView(Ui.text(this, it.shortMeta(), 13, Ui.MUTED, 400), Ui.lp(-1, -2, Ui.dp(this, 4)));
        }
        return row;
    }

    private void openRadar() {
        afterUnlock(() -> {
            startActivity(new Intent(this, RadarActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            finish();
        });
    }

    /** Mở bài gốc; máy đang khoá thì xin mở khoá trước, trình duyệt không hiện trên màn khoá. */
    private void openUrl(String url, String radarId) {
        if (radarId != null) RadarStore.setRead(this, radarId, true);
        afterUnlock(() -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
            } catch (Exception ignored) {
            }
        });
    }

    private void afterUnlock(Runnable r) {
        android.app.KeyguardManager km = getSystemService(android.app.KeyguardManager.class);
        if (km != null && km.isKeyguardLocked()) {
            km.requestDismissKeyguard(this, new android.app.KeyguardManager.KeyguardDismissCallback() {
                @Override
                public void onDismissSucceeded() {
                    r.run();
                }
            });
        } else {
            r.run();
        }
    }

    private void showSummary(long secs) {
        handler.removeCallbacks(clockTick);
        clock = null;
        LinearLayout box = newContent();
        View page = Ui.page(this, box, null);

        box.addView(Ui.text(this, "Chào buổi sáng.", 36, Ui.TEXT, 300), Ui.lp(-1, -2, Ui.dp(this, 16)));
        box.addView(Ui.text(this, "Tỉnh sau " + StatsStore.formatDur(secs) + ". Đúng ngay lần đầu " + firstTry
                + " trên " + questionsDone + " câu.", 16, Ui.MUTED, 400), Ui.lp(-1, -2, Ui.dp(this, 6)));
        morningBrief(box);
        box.addView(Ui.text(this, "Ôn lại sáng nay", 22, Ui.TEXT, 500), Ui.lp(-1, -2, Ui.dp(this, 40)));

        for (int i = 0; i < history.size(); i++) {
            Lesson l = history.get(i);
            int st = historyState.get(i);
            LinearLayout item = Ui.hbox(this);
            item.setGravity(Gravity.TOP);

            View bar = new View(this);
            int color = st == STATE_CLEAN ? Ui.GOOD : st == STATE_HELPED ? Ui.SIGNAL : Ui.BAD;
            bar.setBackground(Ui.rounded(this, color, 0, 2));
            item.addView(bar, new LinearLayout.LayoutParams(Ui.dp(this, 4), -1));

            LinearLayout body = Ui.vbox(this);
            body.addView(Ui.text(this, l.title, 17, Ui.TEXT, 500));
            String note = st == STATE_CLEAN ? "Không sai câu nào." : st == STATE_HELPED ? "Có gõ sai, bài này sẽ được ôn lại."
                    : "Đã đổi sang bài khác, bài này sẽ được ôn lại.";
            body.addView(Ui.text(this, note, 13, color, 500), Ui.lp(-1, -2, Ui.dp(this, 2)));
            for (Lesson.Item it : l.items) {
                body.addView(Ui.text(this, it.q, 14, Ui.MUTED, 400), Ui.lp(-1, -2, Ui.dp(this, 10)));
                TextView a = Ui.text(this, it.answers[0], 15, Ui.GOOD, 600);
                a.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
                body.addView(a, Ui.lp(-1, -2, Ui.dp(this, 2)));
                if (it.explain != null && !it.explain.isEmpty()) {
                    body.addView(Ui.text(this, it.explain, 14, Ui.MUTED, 400), Ui.lp(-1, -2, Ui.dp(this, 4)));
                }
            }
            if (l.source != null) {
                final String url = l.source;
                TextView link = Ui.text(this, "Đọc bài gốc trên " + host(url), 14, Ui.SIGNAL, 600);
                link.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
                link.setOnClickListener(v -> openUrl(url, null));
                body.addView(link, Ui.lp(-2, -2, Ui.dp(this, 4)));
            }
            LinearLayout.LayoutParams blp = Ui.weight(0);
            blp.leftMargin = Ui.dp(this, 14);
            item.addView(body, blp);
            box.addView(item, Ui.lp(-1, -2, Ui.dp(this, i == 0 ? 16 : 28)));
        }

        TextView finish = Ui.primary(this, "Xong");
        finish.setOnClickListener(v -> finish());
        box.addView(finish, Ui.lp(-1, -2, Ui.dp(this, 32)));
        setContentView(page);
        page.requestApplyInsets();
    }
}
