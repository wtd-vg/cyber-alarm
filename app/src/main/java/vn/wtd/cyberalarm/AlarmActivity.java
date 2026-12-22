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
    private int partWrong = 0;
    private int questionsDone = 0;
    private int firstTry = 0;
    private boolean solved = false;

    private LessonReader reader;
    private TextView clock;
    private final List<View> tracks = new ArrayList<>();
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
                    OnBackInvokedDispatcher.PRIORITY_OVERLAY, () -> {
                        if (solved) finish();
                    });
        }
        if (!AlarmService.ringing) {
            // Mở lại từ thông báo cũ khi không còn reo
            finish();
            return;
        }
        bank = new LessonBank(this);
        restore();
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
        // Đang reo thì không cho thoát bằng nút Back
        if (solved) finish();
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        // Nút âm lượng không tắt được chuông, chỉ tạm hạ nhỏ khi đang làm bài
        if (!solved && (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN || keyCode == KeyEvent.KEYCODE_VOLUME_UP
                || keyCode == KeyEvent.KEYCODE_VOLUME_MUTE)) {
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
        content.setFocusableInTouchMode(true);
        return content;
    }

    /** Đầu trang: phần đang làm, giờ hiện tại, ba vạch tiến độ (mỗi vạch một phần, đầy dần theo số câu đúng). */
    private View header() {
        LinearLayout h = Ui.vbox(this);
        LinearLayout row = Ui.hbox(this);
        row.addView(Ui.text(this, "Phần " + (part + 1) + " trên " + PARTS, 15, Ui.TEXT, 700), Ui.weight(0));
        clock = Ui.text(this, new SimpleDateFormat("HH:mm", Locale.US).format(new Date()), 15, Ui.TEXT, 600);
        clock.setFontFeatureSettings("tnum");
        row.addView(clock);
        h.addView(row);

        LinearLayout bars = Ui.hbox(this);
        tracks.clear();
        for (int i = 0; i < PARTS; i++) {
            LinearLayout track = new LinearLayout(this);
            track.setBackground(Ui.rounded(this, 0x33FFFFFF, 0, 3));
            track.setWeightSum(1);
            View fill = new View(this);
            fill.setBackground(Ui.rounded(this, Ui.SIGNAL, 0, 3));
            track.addView(fill, new LinearLayout.LayoutParams(0, -1, 0));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(this, 5), 1f);
            if (i > 0) lp.leftMargin = Ui.dp(this, 6);
            bars.addView(track, lp);
            tracks.add(track);
        }
        h.addView(bars, Ui.lp(-1, -2, Ui.dp(this, 12)));
        if (part == 0) {
            h.addView(Ui.text(this, "Đọc hết bài rồi gõ đáp án, đáp án nằm ngay trong bài. Xong " + PARTS
                    + " phần thì chuông tắt.", 14, 0xB3FFFFFF, 400), Ui.lp(-1, -2, Ui.dp(this, 12)));
        }
        return h;
    }

    /** Tiến độ của lần reo hiện tại. Giữ ngoài activity để màn hình bị dựng lại cũng không phải làm từ đầu. */
    private static final class Session {
        long key;
        int part, questionsDone, firstTry;
        String lessonId;
        final Set<String> used = new HashSet<>();
        final Set<String> topics = new HashSet<>();
        final List<Lesson> history = new ArrayList<>();
        final List<Integer> historyState = new ArrayList<>();
    }

    private static Session session;
    private String resumeLesson;

    private void restore() {
        Session s = session;
        if (s != null && s.key == AlarmService.ringStartedAt) {
            part = s.part;
            questionsDone = s.questionsDone;
            firstTry = s.firstTry;
            used.addAll(s.used);
            topics.addAll(s.topics);
            history.addAll(s.history);
            historyState.addAll(s.historyState);
            resumeLesson = s.lessonId;
        } else {
            // App bị hệ thống tắt giữa chừng: ít nhất nhớ đang ở phần mấy
            part = Math.max(0, Math.min(PARTS - 1, AlarmService.state(this).getInt(AlarmService.KEY_PART, 0)));
        }
    }

    private void remember() {
        Session s = new Session();
        s.key = AlarmService.ringStartedAt;
        s.part = part;
        s.questionsDone = questionsDone;
        s.firstTry = firstTry;
        s.lessonId = lesson == null ? null : lesson.id;
        s.used.addAll(used);
        s.topics.addAll(topics);
        s.history.addAll(history);
        s.historyState.addAll(historyState);
        session = s;
        AlarmService.state(this).edit().putInt(AlarmService.KEY_PART, part).apply();
    }

    private void startPart() {
        lesson = resumeLesson != null ? bank.find(resumeLesson) : null;
        resumeLesson = null;
        if (lesson == null) lesson = bank.next(used, topics);
        if (lesson == null) {
            // Dữ liệu bài học hỏng: không để người dùng kẹt
            LinearLayout box = newContent();
            box.addView(Ui.text(this, "Không đọc được bài học nào. Bấm nút dưới để tắt báo thức.", 18, Ui.BAD, 500),
                    Ui.lp(-1, -2, Ui.dp(this, 40)));
            TextView off = Ui.primary(this, "Tắt báo thức");
            off.setOnClickListener(v -> onSolved());
            box.addView(off, Ui.lp(-1, -2, Ui.dp(this, 20)));
            setContentView(Ui.page(this, box, null));
            return;
        }
        used.add(lesson.id);
        topics.add(lesson.topic);
        partWrong = 0;
        remember();
        reader = new LessonReader(this, lesson, topicLabel(lesson), header(), new LessonReader.Host() {
            @Override public void onActive() {
                AlarmService.userActive();
            }

            @Override public void onAnswered(int k, boolean first) {
                questionsDone++;
                if (first) firstTry++;
                updateTracks();
            }

            @Override public void onWrong(int k, int count) {
                partWrong++;
                if (count >= 4) swapBtn.setVisibility(View.VISIBLE);
            }

            @Override public void onAllAnswered(boolean clean) {
                partDone();
            }
        });

        nextBtn = Ui.primary(this, "");
        nextBtn.setVisibility(View.GONE);
        nextBtn.setOnClickListener(v -> {
            part++;
            startPart();
        });
        reader.footer().addView(nextBtn, Ui.lp(-1, -2, Ui.dp(this, 8)));
        swapBtn = Ui.secondary(this, "Đổi bài khác", 0xD9FFFFFF);
        swapBtn.setVisibility(View.GONE);
        swapBtn.setOnClickListener(v -> swapLesson());
        reader.footer().addView(swapBtn, Ui.lp(-1, -2, Ui.dp(this, 12)));

        setContentView(reader.view());
        reader.view().requestApplyInsets();
        updateTracks();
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
        reader.scrollToEnd();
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
            else if (i > part || reader == null) frac = 0f;
            else frac = reader.total() == 0 ? 0f : (float) reader.answered() / reader.total();
            View fill = ((LinearLayout) tracks.get(i)).getChildAt(0);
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
        session = null;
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
        head.addView(Ui.text(this, "Bản tin sáng", 22, Ui.TEXT, 800), Ui.weight(0));
        TextView radar = Ui.chip(this, "Mở feed", false);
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
                if (i > 0) list.addView(new View(this), briefLine());
                list.addView(briefRow(top.get(i), false), new LinearLayout.LayoutParams(-1, Ui.dp(this, 150)));
            }
            box.addView(list, Ui.lp(-1, -2, Ui.dp(this, 12)));
        }
        if (!due.isEmpty()) {
            box.addView(Ui.text(this, "Hạn chót 3 ngày tới", 17, Ui.TEXT, 600), Ui.lp(-1, -2, Ui.dp(this, 22)));
            LinearLayout list = briefList();
            for (int i = 0; i < due.size(); i++) {
                if (i > 0) list.addView(new View(this), briefLine());
                list.addView(briefRow(due.get(i), true), new LinearLayout.LayoutParams(-1, Ui.dp(this, 150)));
            }
            box.addView(list, Ui.lp(-1, -2, Ui.dp(this, 10)));
        }
    }

    private LinearLayout briefList() {
        return Ui.vbox(this);
    }

    private LinearLayout.LayoutParams briefLine() {
        return new LinearLayout.LayoutParams(-1, Ui.dp(this, 10));
    }

    private String lastCat;
    private int lastVariant = -1, lastPalette = -1;

    /** Thẻ tin nhỏ kiểu allin: ảnh bài gốc (hoặc nền tranh theo loại tin), chữ trắng đậm ở dưới. */
    private View briefRow(RadarItem it, boolean deadlineFirst) {
        android.widget.FrameLayout card = new android.widget.FrameLayout(this);
        card.setBackground(Ui.rounded(this, Ui.SURFACE, 0, 22));
        card.setClipToOutline(true);
        card.setClickable(true);
        card.setForeground(Ui.pressable(this, 0x00000000, 0, 22));
        card.setOnClickListener(v -> {
            if (it.url != null) openUrl(it.url, it.id);
            else openRadar();
        });

        java.io.File img = RadarStore.imageFile(this, it.id);
        android.graphics.Bitmap bm = img.exists() ? RadarActivity.decode(img, 720) : null;
        if (bm != null) {
            android.widget.ImageView iv = new android.widget.ImageView(this);
            iv.setImageBitmap(bm);
            iv.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
            card.addView(iv, new android.widget.FrameLayout.LayoutParams(-1, -1));
        } else {
            int side = Ui.dp(this, 44);
            int seed = Scene.vary(it.cat, Ui.seed(it.id), it.cat.equals(lastCat) ? lastVariant : -1, lastPalette);
            lastCat = it.cat;
            lastVariant = Scene.variant(it.cat, seed);
            lastPalette = Scene.palette(it.cat, seed);
            card.addView(SceneArt.banner(this, it.cat, seed,
                            getResources().getDisplayMetrics().widthPixels - side, Ui.dp(this, 150)),
                    new android.widget.FrameLayout.LayoutParams(-1, -1));
        }
        View scrim = new View(this);
        scrim.setBackground(new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0x1A000000, 0x8C000000, 0xD9000000}));
        card.addView(scrim, new android.widget.FrameLayout.LayoutParams(-1, -1));

        LinearLayout text = Ui.vbox(this);
        text.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 14));
        LinearLayout labels = Ui.hbox(this);
        if (it.urgent) {
            labels.addView(Ui.onPhoto(this, "Gấp", 13, Ui.BAD, 800));
            labels.addView(new View(this), new LinearLayout.LayoutParams(Ui.dp(this, 10), 1));
        }
        labels.addView(Ui.onPhoto(this, it.catLabel(), 13, it.catColor(), 700));
        if (RadarStore.isSaved(this, it.id)) {
            labels.addView(new View(this), new LinearLayout.LayoutParams(Ui.dp(this, 10), 1));
            labels.addView(Ui.onPhoto(this, "Đã lưu", 13, Ui.SIGNAL, 700));
        }
        text.addView(labels);
        TextView title = Ui.onPhoto(this, it.title, 18, Ui.TEXT, 800);
        title.setMaxLines(3);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        title.setLineSpacing(0, 1.1f);
        text.addView(title, Ui.lp(-1, -2, Ui.dp(this, 4)));
        String dl = it.deadlineLabel();
        if (deadlineFirst && dl != null) {
            text.addView(Ui.onPhoto(this, dl, 13, it.deadlineColor() == Ui.MUTED ? 0xCCFFFFFF : it.deadlineColor(), 700),
                    Ui.lp(-1, -2, Ui.dp(this, 4)));
        } else {
            text.addView(Ui.onPhoto(this, it.shortMeta(), 13, 0xCCFFFFFF, 500), Ui.lp(-1, -2, Ui.dp(this, 4)));
        }
        card.addView(text, new android.widget.FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        card.setMinimumHeight(Ui.dp(this, 150));
        card.setLayoutParams(new LinearLayout.LayoutParams(-1, Ui.dp(this, 150)));
        return card;
    }

    private void openRadar() {
        afterUnlock(() -> {
            startActivity(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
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
        // Phần thưởng sau 6 câu hỏi: mặt trời lên. Tranh nằm yên phía sau, nội dung cuộn đè lên
        android.widget.FrameLayout page = new android.widget.FrameLayout(this);
        page.setBackgroundColor(Ui.BG);
        page.addView(SceneArt.full(this, "alarm", 4), new android.widget.FrameLayout.LayoutParams(-1, -1));
        View fade = new View(this);
        fade.setBackground(new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x000B0B10, 0x000B0B10, 0x000B0B10, 0x000B0B10, 0x8C0B0B10, 0xF00B0B10, Ui.BG, Ui.BG, Ui.BG}));
        page.addView(fade, new android.widget.FrameLayout.LayoutParams(-1, -1));
        android.widget.FrameLayout scroller = Ui.page(this, box, null);
        scroller.setBackground(null);
        page.addView(scroller, new android.widget.FrameLayout.LayoutParams(-1, -1));

        int screen = getResources().getDisplayMetrics().heightPixels;
        box.addView(Ui.headline(this, "Chào buổi sáng.", 36), Ui.lp(-1, -2, Math.round(screen * 0.38f)));
        box.addView(Ui.onPhoto(this, "Tỉnh sau " + StatsStore.formatDur(secs) + ". Đúng ngay lần đầu " + firstTry
                + " trên " + questionsDone + " câu.", 16, 0xD9FFFFFF, 500), Ui.lp(-1, -2, Ui.dp(this, 6)));
        morningBrief(box);
        box.addView(Ui.text(this, "Ôn lại sáng nay", 22, Ui.TEXT, 800), Ui.lp(-1, -2, Ui.dp(this, 40)));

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
                TextView link = Ui.text(this, "Đọc bài gốc trên " + LessonReader.hostOf(url), 14, Ui.SIGNAL, 600);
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
