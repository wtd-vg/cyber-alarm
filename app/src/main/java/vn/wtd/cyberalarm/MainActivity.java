package vn.wtd.cyberalarm;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.NotificationManager;
import android.app.TimePickerDialog;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Insets;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.animation.DecelerateInterpolator;
import android.widget.CheckBox;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Màn chính kiểu allin: mở app là vào thẳng feed toàn màn hình, mỗi trang một tin Radar hoặc một bài học,
 * vuốt lên để sang trang sau. Báo thức, quyền và cài đặt nằm trong bảng trượt lên từ nút đồng hồ ở góc trên.
 */
public class MainActivity extends Activity {
    static final String EXTRA_FOCUS = "focus";
    static final String EXTRA_SHEET = "sheet";

    private static final int MAX_RADAR = 80;
    private static final String[][] TABS = {
            {"for_you", "Cho bạn"}, {"job", "Việc làm"}, {"talent", "Săn tài năng"}, {"event", "Sự kiện"},
            {"course", "Khoá học"}, {"news", "Tin tức"}, {"vn", "Việt Nam"}, {"intl", "Quốc tế"}, {"saved", "Đã lưu"}};

    /** Một trang trong feed. */
    private static final class Entry {
        String kind; // radar, lesson, onboard, empty, end
        String key;
        RadarItem item;
        Lesson lesson;
        ImageView photo;
    }

    private FrameLayout root;
    private FeedPager pager;
    private LinearLayout topBar;
    private LinearLayout tabRow;
    private HorizontalScrollView tabScroll;
    private LinearLayout alarmPill;
    private TextView banner;
    private final List<Entry> entries = new ArrayList<>();
    private String tab = "for_you";
    private String focusId;
    private boolean fetching = false;
    private int insetTop = 0;
    private int insetBottom = 0;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable pendingRead;
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    /** Tin đã đọc tính tới lúc xếp feed. Đọc thêm tin nào thì tin đó vẫn đứng yên tại chỗ tới lần xếp sau. */
    private Set<String> readSnapshot;
    private String rendered;
    private long pausedAt = 0;

    private FrameLayout sheet;
    private View sheetScrim;
    private LinearLayout sheetPanel;
    private LinearLayout sheetContent;
    private ScrollView sheetScroll;
    private boolean sheetOpen = false;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
        // Tràn màn hình: feed nằm dưới cả thanh trạng thái và thanh điều hướng
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
        } else {
            getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        }

        root = new FrameLayout(this);
        root.setBackgroundColor(Ui.BG);
        pager = new FeedPager(this);
        pager.setOnPage(this::onPage);
        root.addView(pager, new FrameLayout.LayoutParams(-1, -1));

        topBar = Ui.vbox(this);
        topBar.setBackground(Ui.scrimTop());
        LinearLayout row = Ui.hbox(this);
        tabRow = Ui.hbox(this);
        tabScroll = new HorizontalScrollView(this);
        tabScroll.setHorizontalScrollBarEnabled(false);
        tabScroll.addView(tabRow);
        row.addView(tabScroll, Ui.weight(0));
        alarmPill = Ui.hbox(this);
        alarmPill.setBackground(Ui.glass(this, Ui.GLASS, 20));
        alarmPill.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 14), 0);
        alarmPill.setMinimumHeight(Ui.dp(this, 40));
        alarmPill.setClickable(true);
        alarmPill.setFocusable(true);
        alarmPill.setOnClickListener(v -> openSheet());
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(-2, Ui.dp(this, 40));
        plp.leftMargin = Ui.dp(this, 8);
        row.addView(alarmPill, plp);
        topBar.addView(row);
        banner = Ui.text(this, "", 14, Ui.TEXT, 600);
        banner.setBackground(Ui.glass(this, 0xCC3A1820, 16));
        banner.setPadding(Ui.dp(this, 14), Ui.dp(this, 10), Ui.dp(this, 14), Ui.dp(this, 10));
        banner.setOnClickListener(v -> openSheet());
        banner.setVisibility(View.GONE);
        topBar.addView(banner, Ui.lp(-1, -2, Ui.dp(this, 8)));
        root.addView(topBar, new FrameLayout.LayoutParams(-1, -2, Gravity.TOP));

        root.setOnApplyWindowInsetsListener((v, insets) -> {
            int t, b;
            if (Build.VERSION.SDK_INT >= 30) {
                Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                t = bars.top;
                b = bars.bottom;
            } else {
                t = insets.getSystemWindowInsetTop();
                b = insets.getSystemWindowInsetBottom();
            }
            if (t != insetTop || b != insetBottom) {
                insetTop = t;
                insetBottom = b;
                applyTopPadding();
                render();
            }
            return insets;
        });
        applyTopPadding();
        setContentView(root);
        focusId = getIntent().getStringExtra(EXTRA_FOCUS);
        AlarmScheduler.scheduleAll(this);
        if (getIntent().getBooleanExtra(EXTRA_SHEET, false)) root.post(this::openSheet);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        String f = intent.getStringExtra(EXTRA_FOCUS);
        if (f != null) {
            focusId = f;
            tab = "for_you";
            if (sheetOpen) closeSheet();
            render();
        }
        if (intent.getBooleanExtra(EXTRA_SHEET, false)) openSheet();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Quay lại sau khi đọc một tin thì giữ nguyên chỗ; bỏ đi lâu rồi mới xếp lại feed
        if (pausedAt > 0 && System.currentTimeMillis() - pausedAt > 30L * 60 * 1000) readSnapshot = null;
        render();
        if (sheetOpen) renderSheet();
        long now = System.currentTimeMillis();
        boolean lessons = now - DailyFetcher.lastFetch(this) > 30L * 60 * 1000;
        boolean radar = now - RadarStore.lastFetch(this) > 30L * 60 * 1000;
        if (lessons || radar) fetch(lessons, radar);
    }

    @Override
    protected void onPause() {
        super.onPause();
        pausedAt = System.currentTimeMillis();
        if (pendingRead != null) handler.removeCallbacks(pendingRead);
    }

    @Override
    protected void onDestroy() {
        io.shutdownNow();
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    @SuppressWarnings("deprecation")
    @Override
    public void onBackPressed() {
        if (sheetOpen) closeSheet();
        else super.onBackPressed();
    }

    private void fetch(boolean lessons, boolean radar) {
        if (fetching) return;
        fetching = true;
        new Thread(() -> {
            int n = lessons ? DailyFetcher.fetch(getApplicationContext()) : 0;
            int r = radar ? RadarFetcher.fetch(getApplicationContext()) : -1;
            runOnUiThread(() -> {
                fetching = false;
                if (isFinishing()) return;
                if (n > 0 || r >= 0 || entries.isEmpty() || "empty".equals(entries.get(0).kind)) render();
                if (sheetOpen) renderSheet();
            });
        }).start();
    }

    private void applyTopPadding() {
        topBar.setPadding(Ui.dp(this, 12), insetTop + Ui.dp(this, 8), Ui.dp(this, 16), Ui.dp(this, 26));
    }

    // ---------- Feed ----------

    private void render() {
        String focus = focusId;
        focusId = null;
        renderTabs();
        renderAlarmPill();
        renderBanner();

        // Không có gì đổi thì để nguyên feed đang xem
        String sig = tab + "|" + RadarStore.stamp(this) + "|" + DailyFetcher.lastFetch(this) + "|" + insetTop + "|" + insetBottom
                + "|" + (AlarmScheduler.nextAny(this) < 0) + "|" + AlarmStore.load(this).isEmpty() + "|" + fetching + "|" + (readSnapshot == null);
        if (focus == null && !entries.isEmpty() && sig.equals(rendered)) return;

        boolean restart = readSnapshot == null && !entries.isEmpty();
        String keepKey = null;
        int cur = pager.page();
        if (!restart && cur >= 0 && cur < entries.size()) keepKey = entries.get(cur).key;
        if (focus != null) keepKey = focus;
        if (readSnapshot == null) readSnapshot = RadarStore.set(this, "read");
        rendered = sig.substring(0, sig.lastIndexOf('|') + 1) + "false";

        entries.clear();
        buildEntries(focus);
        int start = 0;
        for (int i = 0; i < entries.size(); i++) if (entries.get(i).key.equals(keepKey)) start = i;
        pager.setPages(entries.size(), start, new FeedPager.Factory() {
            @Override
            public View create(int i) {
                return pageFor(entries.get(i));
            }

            @Override
            public void drop(int i) {
                if (i < entries.size()) entries.get(i).photo = null;
            }
        });
        CyberWidget.refresh(this);
    }

    private void buildEntries(String focus) {
        List<RadarItem> all = RadarStore.load(this);
        Set<String> saved = RadarStore.set(this, "saved");
        List<RadarItem> fresh = new ArrayList<>();
        List<RadarItem> old = new ArrayList<>();
        RadarItem wanted = null;
        for (RadarItem it : all) {
            if (it.id.equals(focus)) wanted = it;
            boolean ok;
            switch (tab) {
                case "for_you": ok = true; break;
                case "vn": case "intl": ok = tab.equals(it.region); break;
                case "saved": ok = saved.contains(it.id); break;
                default: ok = tab.equals(it.cat);
            }
            // Tin hết hạn, sự kiện đã qua chỉ còn chỗ trong mục Đã lưu
            if (!ok || (it.isOver() && !"saved".equals(tab))) continue;
            if (readSnapshot.contains(it.id)) old.add(it);
            else fresh.add(it);
        }
        boolean forYou = "for_you".equals(tab);
        List<RadarItem> list = new ArrayList<>(forYou ? RadarStore.mixed(fresh) : fresh);
        list.addAll(old);
        if (wanted != null && !list.contains(wanted)) list.add(0, wanted);
        if (list.size() > MAX_RADAR) list = new ArrayList<>(list.subList(0, MAX_RADAR));

        if (forYou && AlarmScheduler.nextAny(this) < 0) entries.add(simple("onboard"));
        if (all.isEmpty()) entries.add(simple("empty"));
        List<Lesson> lessons = forYou ? new LessonBank(this).forFeed(3) : new ArrayList<>();
        int li = 0;
        for (int i = 0; i < list.size(); i++) {
            // Xen bài học vào giữa tin, như allin trộn kiến thức với tin mới: sau tin 1, 5, 9
            if (li < lessons.size() && (i == 1 || i == 5 || i == 9)) entries.add(lessonEntry(lessons.get(li++)));
            Entry e = new Entry();
            e.kind = "radar";
            e.key = list.get(i).id;
            e.item = list.get(i);
            entries.add(e);
        }
        while (li < lessons.size()) entries.add(lessonEntry(lessons.get(li++)));
        entries.add(simple("end"));
    }

    private Entry simple(String kind) {
        Entry e = new Entry();
        e.kind = kind;
        e.key = kind;
        return e;
    }

    private Entry lessonEntry(Lesson l) {
        Entry e = new Entry();
        e.kind = "lesson";
        e.key = "lesson:" + l.id;
        e.lesson = l;
        return e;
    }

    private View pageFor(Entry e) {
        switch (e.kind) {
            case "radar": return radarPage(e);
            case "lesson": return lessonPage(e);
            case "onboard": return onboardPage();
            case "empty": return emptyPage();
            default: return endPage();
        }
    }

    private void onPage(int p) {
        if (pendingRead != null) handler.removeCallbacks(pendingRead);
        if (p < 0 || p >= entries.size()) return;
        Entry e = entries.get(p);
        if ("radar".equals(e.kind) && !RadarStore.isRead(this, e.item.id)) {
            // Xem một lúc mới tính là đã đọc, lướt qua thì chưa
            pendingRead = () -> {
                RadarStore.setRead(this, e.item.id, true);
                renderTabs();
            };
            handler.postDelayed(pendingRead, 1500);
        }
    }

    /** Giải mã ảnh ở luồng nền rồi hiện dần, để lúc vuốt không bị khựng. */
    private void loadPhoto(Entry e, File f) {
        ImageView target = e.photo;
        try {
            io.execute(() -> {
                Bitmap bm = RadarActivity.decode(f, 1080);
                if (bm == null) return;
                handler.post(() -> {
                    if (e.photo != target) return;
                    target.setAlpha(0f);
                    target.setImageBitmap(bm);
                    target.animate().alpha(1f).setDuration(240).start();
                });
            });
        } catch (java.util.concurrent.RejectedExecutionException ignored) {
        }
    }

    private FrameLayout basePage(String kind, boolean pattern) {
        return basePage(kind, pattern, 0, null);
    }

    /** Nền tranh của một trang. Có seed thì mỗi tin một kiểu; có ghost thì thay hoạ tiết bằng chữ khổng lồ mờ. */
    private FrameLayout basePage(String kind, boolean pattern, int seed, String ghost) {
        FrameLayout p = new FrameLayout(this);
        p.setBackground(Ui.art(this, kind, seed));
        if (!pattern) return p;
        boolean left = seed != 0 && ((seed >>> 4) & 1) == 1;
        if (ghost != null) {
            TextView g = Ui.ghost(this, ghost);
            g.setRotation(((seed >>> 5) & 1) == 1 ? -8 : 6);
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | (left ? Gravity.START : Gravity.END));
            lp.topMargin = insetTop + Ui.dp(this, 96 + ((seed >>> 8) & 7) * 12);
            if (left) lp.leftMargin = -Ui.dp(this, 18);
            else lp.rightMargin = -Ui.dp(this, 18);
            p.addView(g, lp);
            return p;
        }
        ImageView pat = new ImageView(this);
        pat.setImageResource(Ui.pattern(kind));
        int size = Ui.dp(this, seed == 0 ? 340 : 300 + ((seed >>> 12) & 7) * 20);
        if (seed != 0) {
            pat.setRotation((((seed >>> 16) & 7) - 3) * 9);
            pat.setScaleX(left ? -1 : 1);
        }
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(size, size, Gravity.TOP | (left ? Gravity.START : Gravity.END));
        lp.topMargin = insetTop + Ui.dp(this, 70 + (seed == 0 ? 0 : ((seed >>> 19) & 7) * 10));
        p.addView(pat, lp);
        return p;
    }

    /**
     * Chữ lớn làm nền cho tin tuyển dụng, lấy từ phần "tại …" trong tiêu đề: FPT, VRB, 3AS, Aladin.
     * Tên nhiều chữ thì ghép chữ cái đầu: Viettel Cyber Security thành VCS.
     */
    static String monogram(RadarItem it) {
        if (!"job".equals(it.cat)) return null;
        int at = it.title.lastIndexOf(" tại ");
        if (at < 0) return null;
        String place = it.title.substring(at + 5).replaceAll("\\(.*", "").replaceAll("[/,.&-]", " ").trim();
        StringBuilder initials = new StringBuilder();
        String only = null;
        int names = 0;
        for (String w : place.split("\\s+")) {
            if (w.isEmpty() || Character.isLowerCase(w.charAt(0))) continue;
            // Từ viết hoa cả (hoặc có số) là tên riêng sẵn rồi: MB, CMC, VNPAY, 3AS
            if (w.length() >= 2 && w.length() <= 7 && w.equals(w.toUpperCase(Locale.ROOT))) return w;
            names++;
            only = w;
            if (initials.length() < 3) initials.append(w.charAt(0));
        }
        if (names == 1 && only.length() <= 8) return only;
        return initials.length() == 0 ? null : initials.toString();
    }

    private View radarPage(Entry e) {
        RadarItem it = e.item;
        File img = RadarStore.imageFile(this, it.id);
        boolean hasPhoto = img.exists();
        FrameLayout p = basePage(it.cat, !hasPhoto, Ui.seed(it.id), monogram(it));
        if (hasPhoto) {
            ImageView photo = new ImageView(this);
            photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
            p.addView(photo, new FrameLayout.LayoutParams(-1, -1));
            e.photo = photo;
            loadPhoto(e, img);
        }
        View scrim = new View(this);
        scrim.setBackground(Ui.scrimBottom());
        p.addView(scrim, new FrameLayout.LayoutParams(-1, -1));
        // Chạm vào tin để đọc trọn phần tóm tắt ngay tại đây; muốn mở bài gốc thì có nút Đọc
        View dim = new View(this);
        dim.setBackgroundColor(0x8C000000);
        dim.setVisibility(View.GONE);
        p.addView(dim, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout col = Ui.vbox(this);
        LinearLayout kicker = Ui.hbox(this);
        if (it.urgent) {
            TextView u = Ui.text(this, "Gấp", 12, 0xFFFFFFFF, 800);
            u.setBackground(Ui.rounded(this, 0xFFE5484D, 0, 8));
            u.setPadding(Ui.dp(this, 8), Ui.dp(this, 3), Ui.dp(this, 8), Ui.dp(this, 3));
            LinearLayout.LayoutParams ulp = new LinearLayout.LayoutParams(-2, -2);
            ulp.rightMargin = Ui.dp(this, 10);
            kicker.addView(u, ulp);
        }
        kicker.addView(Ui.onPhoto(this, it.catLabel(), 14, it.catColor() == Ui.MUTED ? 0xFFFF9AA5 : it.catColor(), 800));
        String meta = (it.source != null ? it.source : "") + (it.ageLabel().isEmpty() ? "" : ", " + it.ageLabel());
        TextView src = Ui.onPhoto(this, meta, 13, 0xB3FFFFFF, 500);
        src.setSingleLine(true);
        src.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams slp = Ui.weight(0);
        slp.leftMargin = Ui.dp(this, 10);
        kicker.addView(src, slp);
        col.addView(kicker);

        int len = it.title.length();
        TextView title = Ui.headline(this, it.title, len <= 60 ? 31 : len <= 100 ? 27 : 23);
        title.setMaxLines(6);
        title.setEllipsize(TextUtils.TruncateAt.END);
        col.addView(title, Ui.lp(-1, -2, Ui.dp(this, 10)));
        TextView sum = Ui.onPhoto(this, it.summary == null ? "" : it.summary, 15.5f, 0xDEFFFFFF, 400);
        sum.setMaxLines(3);
        sum.setEllipsize(TextUtils.TruncateAt.END);
        if (it.summary != null) col.addView(sum, Ui.lp(-1, -2, Ui.dp(this, 10)));
        TextView more = Ui.onPhoto(this, detailLine(it), 13, 0xB3FFFFFF, 500);
        more.setVisibility(View.GONE);
        col.addView(more, Ui.lp(-1, -2, Ui.dp(this, 10)));
        p.setOnClickListener(v -> {
            boolean open = more.getVisibility() != View.VISIBLE;
            android.transition.TransitionManager.beginDelayedTransition(p,
                    new android.transition.AutoTransition().setDuration(180));
            sum.setMaxLines(open ? 20 : 3);
            more.setVisibility(open ? View.VISIBLE : View.GONE);
            dim.setVisibility(open ? View.VISIBLE : View.GONE);
        });
        // Hai bong bóng ý chính dưới tiêu đề: hạn chót hoặc ngày diễn ra, và cấp độ cùng địa điểm
        String dl = it.deadlineLabel();
        String ev = it.eventLabel();
        if (dl != null && RadarItem.daysUntil(it.deadline) >= 0) {
            int c = it.deadlineColor() == Ui.MUTED ? 0xF2FFFFFF : it.deadlineColor();
            col.addView(Ui.bubble(this, dl, c), Ui.lp(-2, -2, Ui.dp(this, 14)));
        } else if (ev != null) {
            col.addView(Ui.bubble(this, ev, 0xF2FFFFFF), Ui.lp(-2, -2, Ui.dp(this, 14)));
        }
        String where = joinNonNull(it.levelLabel(), it.location);
        if (where != null) col.addView(Ui.bubble(this, where, 0xF2FFFFFF), Ui.lp(-2, -2, Ui.dp(this, 8)));

        LinearLayout rail = Ui.vbox(this);
        rail.setGravity(Gravity.CENTER_HORIZONTAL);
        boolean saved = RadarStore.isSaved(this, it.id);
        LinearLayout[] saveRef = new LinearLayout[1];
        saveRef[0] = railButton(saved ? R.drawable.ic_bookmark_on : R.drawable.ic_bookmark, saved ? "Đã lưu" : "Lưu",
                saved ? Ui.SIGNAL : Ui.TEXT, v -> {
                    boolean now = RadarStore.toggleSaved(this, it.id);
                    if (now) RadarNotifier.scheduleMorningCheck(this);
                    updateRail(saveRef[0], now ? R.drawable.ic_bookmark_on : R.drawable.ic_bookmark,
                            now ? "Đã lưu" : "Lưu", now ? Ui.SIGNAL : Ui.TEXT);
                    String note = now ? saveNote(it) : "Đã bỏ lưu";
                    Toast.makeText(this, note, Toast.LENGTH_SHORT).show();
                });
        rail.addView(saveRef[0]);
        rail.addView(railButton(R.drawable.ic_open, "Đọc", Ui.TEXT, v -> openItem(it)), Ui.lp(-2, -2, Ui.dp(this, 16)));
        rail.addView(railButton(R.drawable.ic_send, "Gửi", Ui.TEXT, v -> share(it)), Ui.lp(-2, -2, Ui.dp(this, 16)));

        p.addView(bottomRow(col, rail), new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        return p;
    }

    /** Dòng phụ khi mở rộng tin: nơi đăng, ngày đăng, các nhãn. */
    private static String detailLine(RadarItem it) {
        StringBuilder b = new StringBuilder();
        if (it.org != null) b.append(it.org).append(". ");
        if (it.published != null) b.append("Đăng ngày ").append(RadarItem.dm(it.published)).append(". ");
        if (it.tags.length > 0) b.append("Chủ đề: ").append(String.join(", ", it.tags).replace('-', ' ')).append(".");
        return b.toString().trim();
    }

    private View lessonPage(Entry e) {
        Lesson l = e.lesson;
        FrameLayout p = basePage("lesson", true, Ui.seed(l.id), null);
        View scrim = new View(this);
        scrim.setBackground(Ui.scrimBottom());
        p.addView(scrim, new FrameLayout.LayoutParams(-1, -1));
        p.setOnClickListener(v -> openLesson(l));

        LinearLayout col = Ui.vbox(this);
        String kick = "Bài học, " + AlarmActivity.topicName(l.topic);
        if (l.daily && l.date != null) kick += ", bài mới " + AlarmActivity.shortDate(l.date);
        col.addView(Ui.onPhoto(this, kick, 14, 0xFF7FDBFF, 800));
        int len = l.title.length();
        col.addView(Ui.headline(this, l.title, len <= 50 ? 32 : 27), Ui.lp(-1, -2, Ui.dp(this, 10)));
        List<String> paras = LessonReader.split(l.body);
        if (!paras.isEmpty()) {
            TextView teaser = Ui.onPhoto(this, "", 16, 0xDEFFFFFF, 400);
            teaser.setText(Ui.rich(paras.get(0)));
            teaser.setLineSpacing(0, 1.32f);
            teaser.setMaxLines(5);
            teaser.setEllipsize(TextUtils.TruncateAt.END);
            col.addView(teaser, Ui.lp(-1, -2, Ui.dp(this, 12)));
        }
        int mins = Math.max(1, Math.round(l.body.length() / 900f));
        col.addView(Ui.bubble(this, l.items.length + " câu hỏi gõ đáp án", 0xF2FFFFFF), Ui.lp(-2, -2, Ui.dp(this, 14)));
        col.addView(Ui.bubble(this, "Đọc khoảng " + mins + " phút", 0xF2FFFFFF), Ui.lp(-2, -2, Ui.dp(this, 8)));

        LinearLayout rail = Ui.vbox(this);
        rail.setGravity(Gravity.CENTER_HORIZONTAL);
        rail.addView(railButton(R.drawable.ic_open, "Đọc", Ui.TEXT, v -> openLesson(l)));
        p.addView(bottomRow(col, rail), new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        return p;
    }

    private View onboardPage() {
        FrameLayout p = basePage("alarm", true);
        View scrim = new View(this);
        scrim.setBackground(Ui.scrimBottom());
        p.addView(scrim, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout col = Ui.vbox(this);
        col.setPadding(Ui.dp(this, 24), 0, Ui.dp(this, 24), insetBottom + Ui.dp(this, 32));
        col.addView(Ui.onPhoto(this, "Bắt đầu", 14, Ui.SIGNAL, 800));
        col.addView(Ui.headline(this, AlarmStore.load(this).isEmpty() ? "Đặt giờ dậy đầu tiên" : "Bạn đang tắt hết báo thức", 34),
                Ui.lp(-1, -2, Ui.dp(this, 10)));
        col.addView(Ui.onPhoto(this, "Muốn tắt chuông phải đọc " + AlarmActivity.PARTS
                        + " bài ngắn và gõ đúng đáp án. Không có nút báo lại.", 16, 0xDEFFFFFF, 400),
                Ui.lp(-1, -2, Ui.dp(this, 12)));
        TextView set = Ui.primary(this, AlarmStore.load(this).isEmpty() ? "Đặt báo thức" : "Mở danh sách báo thức");
        set.setOnClickListener(v -> {
            if (AlarmStore.load(this).isEmpty()) editAlarm(null);
            else openSheet();
        });
        col.addView(set, Ui.lp(-1, -2, Ui.dp(this, 24)));
        TextView test = Ui.secondary(this, "Thử báo thức sau 10 giây", 0xF2FFFFFF);
        test.setOnClickListener(v -> testAlarm());
        col.addView(test, Ui.lp(-1, -2, Ui.dp(this, 10)));
        p.addView(col, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        return p;
    }

    private View emptyPage() {
        FrameLayout p = basePage("news", true);
        LinearLayout col = Ui.vbox(this);
        col.setPadding(Ui.dp(this, 24), 0, Ui.dp(this, 24), insetBottom + Ui.dp(this, 32));
        boolean err = RadarStore.lastError(this) > 0 && !fetching;
        col.addView(Ui.headline(this, fetching ? "Đang lấy tin về máy" : err ? "Chưa tải được tin" : "Radar chưa có tin", 32));
        col.addView(Ui.onPhoto(this, fetching ? "Lần đầu mất vài giây. Sau đó app tự tải mỗi giờ khi có mạng."
                        : "Radar gom tin tuyển dụng, CTF, sự kiện, khoá học và tin an ninh mạng mỗi giờ. "
                        + "Bật mạng rồi bấm Tải lại.", 16, 0xDEFFFFFF, 400),
                Ui.lp(-1, -2, Ui.dp(this, 12)));
        TextView again = Ui.primary(this, "Tải lại");
        again.setOnClickListener(v -> {
            fetch(true, true);
            Toast.makeText(this, "Đang tải…", Toast.LENGTH_SHORT).show();
        });
        col.addView(again, Ui.lp(-1, -2, Ui.dp(this, 24)));
        p.addView(col, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        return p;
    }

    private View endPage() {
        FrameLayout p = new FrameLayout(this);
        p.setBackgroundColor(Ui.BG);
        LinearLayout col = Ui.vbox(this);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setPadding(Ui.dp(this, 28), 0, Ui.dp(this, 28), 0);
        boolean savedTab = "saved".equals(tab);
        int n = 0;
        for (Entry e : entries) if ("radar".equals(e.kind)) n++;
        String head = savedTab && n == 0 ? "Chưa lưu tin nào" : n == 0 ? "Mục này chưa có tin" : "Hết rồi";
        String body = savedTab && n == 0 ? "Bấm Lưu ở tin muốn xem lại. Tin có hạn chót sẽ được nhắc lúc 8h, trước hạn 1 ngày."
                : statusLine();
        TextView h = Ui.headline(this, head, 30);
        h.setGravity(Gravity.CENTER);
        col.addView(h);
        TextView b = Ui.text(this, body, 15, Ui.MUTED, 400);
        b.setGravity(Gravity.CENTER);
        col.addView(b, Ui.lp(-1, -2, Ui.dp(this, 10)));
        LinearLayout btns = Ui.hbox(this);
        btns.setGravity(Gravity.CENTER);
        TextView reload = Ui.chip(this, fetching ? "Đang tải…" : "Làm mới", false);
        reload.setOnClickListener(v -> {
            readSnapshot = null;
            fetch(true, true);
            Toast.makeText(this, "Đang tải tin mới…", Toast.LENGTH_SHORT).show();
        });
        btns.addView(reload);
        if (entries.size() > 1) {
            TextView top = Ui.chip(this, "Lên đầu", true);
            top.setOnClickListener(v -> pager.jumpTo(0));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.leftMargin = Ui.dp(this, 10);
            btns.addView(top, lp);
        }
        col.addView(btns, Ui.lp(-1, -2, Ui.dp(this, 22)));
        p.addView(col, new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER));
        return p;
    }

    private LinearLayout bottomRow(LinearLayout col, LinearLayout rail) {
        LinearLayout row = Ui.hbox(this);
        row.setGravity(Gravity.BOTTOM);
        row.setPadding(Ui.dp(this, 22), 0, Ui.dp(this, 14), insetBottom + Ui.dp(this, 30));
        row.addView(col, Ui.weight(0));
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-2, -2);
        rlp.leftMargin = Ui.dp(this, 14);
        row.addView(rail, rlp);
        return row;
    }

    /** Nút tròn kính mờ kèm nhãn nhỏ, xếp dọc bên phải như allin. */
    private LinearLayout railButton(int icon, String label, int tint, View.OnClickListener l) {
        LinearLayout b = Ui.vbox(this);
        b.setGravity(Gravity.CENTER_HORIZONTAL);
        FrameLayout circle = Ui.roundButton(this, icon, Ui.GLASS_LIGHT, tint, 50);
        circle.setContentDescription(label);
        circle.setOnClickListener(l);
        b.addView(circle, new LinearLayout.LayoutParams(Ui.dp(this, 50), Ui.dp(this, 50)));
        TextView t = Ui.onPhoto(this, label, 12, 0xE6FFFFFF, 600);
        t.setGravity(Gravity.CENTER);
        b.addView(t, Ui.lp(-2, -2, Ui.dp(this, 5)));
        return b;
    }

    private void updateRail(LinearLayout b, int icon, String label, int tint) {
        FrameLayout circle = (FrameLayout) b.getChildAt(0);
        ImageView iv = (ImageView) circle.getChildAt(0);
        iv.setImageResource(icon);
        iv.setImageTintList(android.content.res.ColorStateList.valueOf(tint));
        circle.setContentDescription(label);
        ((TextView) b.getChildAt(1)).setText(label);
    }

    private static String joinNonNull(String... parts) {
        StringBuilder b = new StringBuilder();
        for (String s : parts) {
            if (s == null || s.isEmpty()) continue;
            if (b.length() > 0) b.append(", ");
            b.append(s);
        }
        return b.length() == 0 ? null : b.toString();
    }

    private static String saveNote(RadarItem it) {
        long d = RadarItem.daysUntil(it.deadline);
        if (d == RadarItem.NONE || d < 0) return "Đã lưu";
        if (d >= 2) {
            String day = java.time.LocalDate.parse(it.deadline).minusDays(1).toString();
            return "Đã lưu. Sẽ nhắc lúc 8h ngày " + RadarItem.dm(day) + ", trước hạn 1 ngày.";
        }
        return "Đã lưu. Hạn chót gần quá, xem ngay nhé.";
    }

    private void openItem(RadarItem it) {
        RadarStore.setRead(this, it.id, true);
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(it.url)));
        } catch (Exception e) {
            Toast.makeText(this, "Không mở được link", Toast.LENGTH_SHORT).show();
        }
    }

    private void share(RadarItem it) {
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_TEXT, it.title + "\n" + it.url);
        try {
            startActivity(Intent.createChooser(i, "Gửi tin này"));
        } catch (Exception ignored) {
        }
    }

    private void openLesson(Lesson l) {
        startActivity(new Intent(this, LessonActivity.class).putExtra(LessonActivity.EXTRA_ID, l.id));
    }

    // ---------- Thanh trên ----------

    private void renderTabs() {
        tabRow.removeAllViews();
        int unread = RadarStore.unreadCount(this, RadarStore.load(this));
        for (String[] t : TABS) {
            boolean on = t[0].equals(tab);
            SpannableStringBuilder label = new SpannableStringBuilder(t[1]);
            if ("for_you".equals(t[0]) && unread > 0) {
                int s = label.length();
                label.append(" ").append(String.valueOf(unread));
                label.setSpan(new ForegroundColorSpan(Ui.SIGNAL), s, label.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            TextView v = Ui.onPhoto(this, "", 16, on ? Ui.TEXT : 0xB3FFFFFF, on ? 800 : 600);
            v.setText(label);
            v.setGravity(Gravity.CENTER);
            v.setMinHeight(Ui.dp(this, 40));
            v.setPadding(Ui.dp(this, 14), 0, Ui.dp(this, 14), 0);
            if (on) v.setBackground(Ui.glass(this, Ui.GLASS, 20));
            v.setClickable(true);
            v.setOnClickListener(x -> {
                if (tab.equals(t[0])) {
                    pager.jumpTo(0);
                    return;
                }
                tab = t[0];
                readSnapshot = null;
                entries.clear();
                render();
            });
            tabRow.addView(v, new LinearLayout.LayoutParams(-2, Ui.dp(this, 40)));
        }
    }

    private void renderAlarmPill() {
        alarmPill.removeAllViews();
        long next = AlarmScheduler.nextAny(this);
        ImageView ic = Ui.icon(this, R.drawable.ic_alarm, next >= 0 ? Ui.SIGNAL : Ui.TEXT);
        alarmPill.addView(ic, new LinearLayout.LayoutParams(Ui.dp(this, 18), Ui.dp(this, 18)));
        TextView t = Ui.onPhoto(this, next >= 0 ? new SimpleDateFormat("HH:mm", Locale.US).format(new Date(next)) : "Đặt giờ",
                15, Ui.TEXT, 700);
        t.setFontFeatureSettings("tnum");
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.leftMargin = Ui.dp(this, 6);
        alarmPill.addView(t, lp);
        alarmPill.setContentDescription(next >= 0 ? "Báo thức tiếp theo lúc " + t.getText() + ", mở danh sách báo thức"
                : "Chưa có báo thức, mở để đặt");
    }

    private void renderBanner() {
        int missing = missingPermissions();
        if (missing == 0) {
            banner.setVisibility(View.GONE);
            return;
        }
        banner.setText("Còn " + missing + " quyền chưa bật, báo thức có thể không reo. Chạm để bật.");
        banner.setVisibility(View.VISIBLE);
    }

    // ---------- Bảng trượt: báo thức, quyền, cài đặt ----------

    private void buildSheet() {
        sheet = new FrameLayout(this);
        sheet.setVisibility(View.GONE);
        sheetScrim = new View(this);
        sheetScrim.setBackgroundColor(0x99000000);
        sheetScrim.setOnClickListener(v -> closeSheet());
        sheet.addView(sheetScrim, new FrameLayout.LayoutParams(-1, -1));

        sheetPanel = Ui.vbox(this);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Ui.SURFACE);
        float r = Ui.dp(this, 28);
        bg.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        sheetPanel.setBackground(bg);
        sheetPanel.setClickable(true);

        View handle = new View(this);
        handle.setBackground(Ui.rounded(this, 0x55FFFFFF, 0, 3));
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(Ui.dp(this, 40), Ui.dp(this, 5));
        hlp.gravity = Gravity.CENTER_HORIZONTAL;
        hlp.topMargin = Ui.dp(this, 10);
        sheetPanel.addView(handle, hlp);

        sheetScroll = new ScrollView(this);
        sheetScroll.setVerticalScrollBarEnabled(false);
        sheetContent = Ui.vbox(this);
        sheetScroll.addView(sheetContent, new FrameLayout.LayoutParams(-1, -2));
        sheetPanel.addView(sheetScroll, new LinearLayout.LayoutParams(-1, 0, 1f));
        sheet.addView(sheetPanel, new FrameLayout.LayoutParams(-1, -1, Gravity.BOTTOM));
        root.addView(sheet, new FrameLayout.LayoutParams(-1, -1));
    }

    private void openSheet() {
        if (sheet == null) buildSheet();
        renderSheet();
        int h = root.getHeight() > 0 ? root.getHeight() : getResources().getDisplayMetrics().heightPixels;
        int panelH = Math.round(h * 0.9f);
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) sheetPanel.getLayoutParams();
        lp.height = panelH;
        sheetPanel.setLayoutParams(lp);
        sheet.setVisibility(View.VISIBLE);
        sheet.bringToFront();
        if (!sheetOpen) {
            sheetScroll.scrollTo(0, 0);
            sheetScrim.setAlpha(0f);
            sheetScrim.animate().alpha(1f).setDuration(240).start();
            sheetPanel.setTranslationY(panelH);
            sheetPanel.animate().translationY(0).setDuration(300).setInterpolator(new DecelerateInterpolator(2f)).start();
        }
        sheetOpen = true;
    }

    private void closeSheet() {
        if (!sheetOpen) return;
        sheetOpen = false;
        sheetScrim.animate().alpha(0f).setDuration(200).start();
        sheetPanel.animate().translationY(sheetPanel.getHeight()).setDuration(220)
                .withEndAction(() -> sheet.setVisibility(View.GONE)).start();
        render();
    }

    private void renderSheet() {
        if (sheetContent == null) return;
        LinearLayout c = sheetContent;
        c.removeAllViews();
        int pad = Ui.dp(this, 22);
        c.setPadding(pad, Ui.dp(this, 14), pad, insetBottom + Ui.dp(this, 32));

        LinearLayout head = Ui.hbox(this);
        head.addView(Ui.text(this, "Báo thức", 28, Ui.TEXT, 800), Ui.weight(0));
        TextView add = Ui.chip(this, "Thêm", true);
        add.setOnClickListener(v -> editAlarm(null));
        head.addView(add);
        FrameLayout close = Ui.roundButton(this, R.drawable.ic_close, Ui.SURFACE_2, Ui.TEXT, 40);
        close.setContentDescription("Đóng");
        close.setOnClickListener(v -> closeSheet());
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(Ui.dp(this, 40), Ui.dp(this, 40));
        clp.leftMargin = Ui.dp(this, 10);
        head.addView(close, clp);
        c.addView(head);

        // Giờ báo thức kế tiếp: thứ to nhất trong bảng
        long next = AlarmScheduler.nextAny(this);
        List<Alarm> alarms = AlarmStore.load(this);
        if (next < 0) {
            c.addView(Ui.text(this, alarms.isEmpty() ? "Chưa đặt giờ dậy." : "Đang tắt hết báo thức.", 18, Ui.MUTED, 400),
                    Ui.lp(-1, -2, Ui.dp(this, 12)));
        } else {
            c.addView(Ui.clock(this, new SimpleDateFormat("HH:mm", Locale.US).format(new Date(next)), 76),
                    Ui.lp(-1, -2, Ui.dp(this, 8)));
            c.addView(Ui.text(this, "Reo " + dayName(next) + ", còn " + untilLabel(next) + ".", 16, Ui.MUTED, 400));
        }
        addSkipRow(c, alarms);

        if (!alarms.isEmpty()) {
            LinearLayout list = block();
            for (int i = 0; i < alarms.size(); i++) {
                if (i > 0) list.addView(Ui.divider(this), hairline());
                list.addView(alarmRow(alarms.get(i)));
            }
            c.addView(list, Ui.lp(-1, -2, Ui.dp(this, 18)));
            c.addView(Ui.text(this, "Chạm để sửa, giữ lâu để xoá.", 13, Ui.MUTED, 400), Ui.lp(-1, -2, Ui.dp(this, 8)));
        }
        TextView test = Ui.secondary(this, "Thử báo thức sau 10 giây", Ui.SIGNAL);
        test.setOnClickListener(v -> testAlarm());
        c.addView(test, Ui.lp(-1, -2, Ui.dp(this, 18)));

        // Quyền cần có để báo thức reo
        c.addView(section("Để báo thức chắc chắn reo"), Ui.lp(-1, -2, Ui.dp(this, 36)));
        boolean[] ok = {notifOk(), AlarmScheduler.canExact(this), fsiOk(), Settings.canDrawOverlays(this), batteryOk()};
        int missing = 0;
        for (boolean b : ok) if (!b) missing++;
        LinearLayout setup = block();
        int p = Ui.dp(this, 18);
        setup.setPadding(p, Ui.dp(this, 16), p, Ui.dp(this, 8));
        setup.addView(Ui.text(this, missing == 0 ? "Đã bật đủ 5 quyền." : "Còn " + missing + " quyền chưa bật.",
                15, missing == 0 ? Ui.GOOD : Ui.SIGNAL, 700));
        addCheck(setup, "Thông báo", ok[0], this::openNotif);
        addCheck(setup, "Báo thức đúng giờ", ok[1], this::openExact);
        addCheck(setup, "Hiện toàn màn hình", ok[2], this::openFsi);
        addCheck(setup, "Hiện trên ứng dụng khác", ok[3], this::openOverlay);
        addCheck(setup, "Không tối ưu pin", ok[4], this::openBattery);
        if (isXiaomi()) {
            setup.addView(Ui.divider(this), hairlineAt(Ui.dp(this, 10)));
            setup.addView(Ui.text(this, "Riêng Xiaomi, Redmi, POCO", 15, Ui.TEXT, 700), Ui.lp(-1, -2, Ui.dp(this, 16)));
            setup.addView(Ui.text(this, "App không tự kiểm tra được mấy mục này, bạn bật tay một lần.",
                    14, Ui.MUTED, 400), Ui.lp(-1, -2, Ui.dp(this, 4)));
            addManual(setup, "Tự khởi động", this::openMiuiAutostart);
            addManual(setup, "Hiện trên màn hình khoá, mở cửa sổ mới khi chạy nền", this::openMiuiPerms);
            setup.addView(Ui.text(this,
                    "Tiết kiệm pin của app: chọn Không hạn chế.\n"
                            + "Mở đa nhiệm, giữ thẻ Cyber Alarm rồi bấm ổ khoá để máy không tự tắt app.",
                    14, Ui.MUTED, 400), Ui.lp(-1, -2, Ui.dp(this, 14)));
            setup.setPadding(p, Ui.dp(this, 16), p, Ui.dp(this, 18));
        }
        c.addView(setup, Ui.lp(-1, -2, Ui.dp(this, 12)));

        // Radar: thông báo và việc làm muốn nhận báo
        LinearLayout rh = Ui.hbox(this);
        rh.addView(section("Radar"), Ui.weight(0));
        TextView reload = Ui.chip(this, fetching ? "Đang tải…" : "Làm mới", false);
        reload.setOnClickListener(v -> {
            fetch(true, true);
            renderSheet();
        });
        rh.addView(reload);
        c.addView(rh, Ui.lp(-1, -2, Ui.dp(this, 36)));
        c.addView(Ui.text(this, statusLine(), 14, Ui.MUTED, 400), Ui.lp(-1, -2, Ui.dp(this, 6)));
        LinearLayout rb = block();
        rb.setPadding(p, Ui.dp(this, 14), p, Ui.dp(this, 16));
        LinearLayout sw = Ui.hbox(this);
        sw.addView(Ui.text(this, "Báo tin gấp", 16, Ui.TEXT, 600), Ui.weight(0));
        Switch s = new Switch(this);
        s.setChecked(RadarStore.setting(this, "notify"));
        s.setOnCheckedChangeListener((b, on) -> RadarStore.setSetting(this, "notify", on));
        sw.addView(s);
        rb.addView(sw);
        rb.addView(Ui.text(this, "Việc hợp với bạn vừa đăng, hạn chót còn dưới 3 ngày, lỗ hổng đang bị khai thác. "
                + "Từ 23h đến 7h máy không kêu, tin gấp trong khoảng đó được gom vào bản tin sáng sau khi tắt báo thức.",
                14, Ui.MUTED, 400), Ui.lp(-1, -2, Ui.dp(this, 4)));
        rb.addView(Ui.divider(this), hairlineAt(Ui.dp(this, 16)));
        rb.addView(Ui.text(this, "Việc làm muốn nhận báo", 16, Ui.TEXT, 600), Ui.lp(-1, -2, Ui.dp(this, 14)));
        rb.addView(Ui.text(this, "Cấp độ", 13, Ui.MUTED, 600), Ui.lp(-1, -2, Ui.dp(this, 8)));
        rb.addView(check("Thực tập", "lv_intern"));
        rb.addView(check("Fresher", "lv_fresher"));
        rb.addView(check("Junior", "lv_junior"));
        rb.addView(Ui.text(this, "Địa điểm", 13, Ui.MUTED, 600), Ui.lp(-1, -2, Ui.dp(this, 8)));
        rb.addView(check("Hà Nội và miền Bắc", "loc_north"));
        rb.addView(check("Remote hoặc nước ngoài", "loc_remote"));
        rb.addView(check("Nơi khác", "loc_other"));
        rb.addView(Ui.divider(this), hairlineAt(Ui.dp(this, 12)));
        LinearLayout testRow = Ui.hbox(this);
        testRow.addView(Ui.text(this, "Tin đã lưu có hạn chót được nhắc lúc 8h sáng, trước hạn 1 ngày.", 14, Ui.MUTED, 400),
                Ui.weight(0));
        TextView tb = Ui.chip(this, "Thử báo", false);
        tb.setOnClickListener(v -> {
            if (!RadarNotifier.test(this)) {
                Toast.makeText(this, "Chưa có tin hoặc app chưa được phép gửi thông báo", Toast.LENGTH_LONG).show();
            }
        });
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-2, -2);
        tlp.leftMargin = Ui.dp(this, 12);
        testRow.addView(tb, tlp);
        rb.addView(testRow, Ui.lp(-1, -2, Ui.dp(this, 12)));
        c.addView(rb, Ui.lp(-1, -2, Ui.dp(this, 12)));

        // Bài học
        LessonBank lb = new LessonBank(this);
        LinearLayout qh = Ui.hbox(this);
        qh.addView(section("Bài học"), Ui.weight(0));
        TextView refresh = Ui.chip(this, "Tải bài mới", false);
        refresh.setOnClickListener(v -> {
            Toast.makeText(this, "Đang tải bài mới…", Toast.LENGTH_SHORT).show();
            new Thread(() -> {
                int n = DailyFetcher.fetch(getApplicationContext());
                runOnUiThread(() -> {
                    Toast.makeText(this, n > 0 ? "Đã tải " + n + " bài mới" : "Chưa có bài mới hoặc mất mạng, thử lại sau",
                            Toast.LENGTH_SHORT).show();
                    if (!isFinishing()) renderSheet();
                });
            }).start();
        });
        qh.addView(refresh);
        c.addView(qh, Ui.lp(-1, -2, Ui.dp(this, 36)));
        long lf = DailyFetcher.lastFetch(this);
        StringBuilder qs = new StringBuilder();
        qs.append("Mỗi sáng làm ").append(AlarmActivity.PARTS)
                .append(" phần: đọc một bài ngắn rồi gõ đáp án, đáp án nằm ngay trong bài.\n");
        qs.append(lb.bankSize()).append(" bài có sẵn trong app, dùng được cả khi mất mạng.\n");
        qs.append(lb.dailySize()).append(" bài mới soạn từ tin an ninh mạng");
        qs.append(lf == 0 ? ", chưa tải lần nào." : ", tải lúc "
                + new SimpleDateFormat("HH:mm 'ngày' dd/MM", Locale.US).format(new Date(lf)) + ".");
        int review = lb.reviewCount();
        if (review > 0) qs.append("\n").append(review).append(" bài từng gõ sai sẽ được ôn lại.");
        c.addView(Ui.text(this, qs.toString(), 15, Ui.MUTED, 400), Ui.lp(-1, -2, Ui.dp(this, 8)));

        // Thành tích
        c.addView(section("Thành tích"), Ui.lp(-1, -2, Ui.dp(this, 36)));
        c.addView(Ui.text(this, StatsStore.summary(this), 15, Ui.MUTED, 400), Ui.lp(-1, -2, Ui.dp(this, 8)));
        c.addView(Ui.text(this, "Phiên bản " + versionName(), 13, Ui.LINE, 400), Ui.lp(-1, -2, Ui.dp(this, 36)));
    }

    /** Bỏ qua đúng một lần reo sắp tới (nghỉ lễ), khỏi phải tắt báo thức rồi quên bật lại. */
    private void addSkipRow(LinearLayout c, List<Alarm> alarms) {
        long now = System.currentTimeMillis();
        for (Alarm a : alarms) {
            if (!a.enabled || a.days == 0 || a.skipUntil <= now) continue;
            LinearLayout row = Ui.hbox(this);
            row.addView(Ui.text(this, "Đang bỏ qua lần reo " + a.timeLabel() + " " + dayName(a.skipUntil) + ".", 15, Ui.SIGNAL, 500), Ui.weight(0));
            TextView undo = Ui.chip(this, "Reo lại", false);
            undo.setOnClickListener(v -> {
                AlarmScheduler.undoSkip(this, a);
                afterAlarmChange();
            });
            row.addView(undo);
            c.addView(row, Ui.lp(-1, -2, Ui.dp(this, 12)));
            return;
        }
        Alarm next = AlarmScheduler.nextAlarm(this);
        if (next == null || next.days == 0) return;
        TextView skip = Ui.chip(this, "Bỏ qua lần này", false);
        skip.setOnClickListener(v -> {
            AlarmScheduler.skipNext(this, next);
            afterAlarmChange();
        });
        c.addView(skip, Ui.lp(-2, -2, Ui.dp(this, 12)));
    }

    private TextView section(String s) {
        return Ui.text(this, s, 21, Ui.TEXT, 800);
    }

    private CheckBox check(String label, String key) {
        CheckBox cb = new CheckBox(this);
        cb.setText(label);
        cb.setTextColor(Ui.TEXT);
        cb.setTextSize(15);
        cb.setMinHeight(Ui.dp(this, 44));
        cb.setChecked(RadarStore.setting(this, key));
        cb.setOnCheckedChangeListener((b, on) -> RadarStore.setSetting(this, key, on));
        return cb;
    }

    private String statusLine() {
        long last = RadarStore.lastFetch(this);
        long err = RadarStore.lastError(this);
        StringBuilder b = new StringBuilder();
        if (fetching) b.append("Đang tải tin mới. ");
        if (last > 0) {
            boolean today = new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date(last))
                    .equals(new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date()));
            b.append("Cập nhật lúc ").append(new SimpleDateFormat(today ? "HH:mm" : "HH:mm 'ngày' dd/MM", Locale.US)
                    .format(new Date(last))).append(".");
        } else if (!fetching) {
            b.append("Chưa tải tin lần nào.");
        }
        if (err > last) b.append(" Lần tải gần nhất không thành công, đang hiện bản đã lưu.");
        // App tải đều nhưng nguồn đứng yên thì phải nói thật, kẻo tưởng tin cũ là tin mới
        long source = RadarStore.sourceUpdated(this);
        if (source > 0 && System.currentTimeMillis() - source > 30L * 60 * 60 * 1000) {
            b.append(" Nguồn tin chưa có gì mới từ ").append(new SimpleDateFormat("dd/MM", Locale.US).format(new Date(source))).append(".");
        }
        return b.toString().trim();
    }

    /** Khối nền nổi cho nhóm nội dung có thao tác. */
    private LinearLayout block() {
        LinearLayout c = Ui.vbox(this);
        c.setBackground(Ui.rounded(this, Ui.SURFACE_2, 0, 22));
        return c;
    }

    private LinearLayout.LayoutParams hairline() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, Math.max(1, Ui.dp(this, 1)));
        lp.leftMargin = Ui.dp(this, 18);
        lp.rightMargin = Ui.dp(this, 18);
        return lp;
    }

    private LinearLayout.LayoutParams hairlineAt(int top) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, Math.max(1, Ui.dp(this, 1)));
        lp.topMargin = top;
        return lp;
    }

    private View alarmRow(Alarm a) {
        LinearLayout row = Ui.hbox(this);
        int p = Ui.dp(this, 18);
        row.setPadding(p, Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 16));
        row.setBackground(Ui.pressable(this, Ui.SURFACE_2, 0, 22));

        LinearLayout texts = Ui.vbox(this);
        TextView time = Ui.clock(this, a.timeLabel(), 46);
        time.setTypeface(Ui.face(300));
        time.setTextColor(a.enabled ? Ui.TEXT : Ui.MUTED);
        texts.addView(time);
        texts.addView(daysRow(a), Ui.lp(-2, -2, Ui.dp(this, 6)));
        row.addView(texts, Ui.weight(0));

        Switch sw = new Switch(this);
        sw.setChecked(a.enabled);
        sw.setOnCheckedChangeListener((btn, on) -> {
            a.enabled = on;
            AlarmStore.put(this, a);
            AlarmScheduler.schedule(this, a);
            if (on) {
                Toast.makeText(this, "Reo sau " + untilLabel(a.nextTrigger(System.currentTimeMillis())),
                        Toast.LENGTH_SHORT).show();
            }
            root.post(this::renderSheet);
        });
        row.addView(sw, new LinearLayout.LayoutParams(-2, -2));

        row.setOnClickListener(v -> editAlarm(a));
        row.setOnLongClickListener(v -> {
            new AlertDialog.Builder(this)
                    .setTitle("Xoá báo thức " + a.timeLabel() + "?")
                    .setPositiveButton("Xoá", (d, w) -> {
                        AlarmScheduler.cancel(this, a.id);
                        AlarmStore.delete(this, a.id);
                        afterAlarmChange();
                    })
                    .setNegativeButton("Huỷ", null)
                    .show();
            return true;
        });
        return row;
    }

    /** Bảy ô thứ trong tuần, ô sáng là ngày báo thức lặp lại. */
    private View daysRow(Alarm a) {
        if (a.days == 0) return Ui.text(this, "Một lần", 14, Ui.MUTED, 400);
        LinearLayout r = Ui.hbox(this);
        String[] names = {"2", "3", "4", "5", "6", "7", "CN"};
        for (int i = 0; i < 7; i++) {
            boolean on = (a.days & (1 << i)) != 0;
            TextView d = Ui.text(this, names[i], 13, on ? (a.enabled ? Ui.SIGNAL : Ui.MUTED) : Ui.LINE, on ? 700 : 400);
            d.setGravity(Gravity.CENTER);
            d.setIncludeFontPadding(false);
            if (on) d.setBackground(Ui.rounded(this, a.enabled ? Ui.SIGNAL_BG : Ui.BG, 0, 8));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(this, 30), Ui.dp(this, 26));
            if (i > 0) lp.leftMargin = Ui.dp(this, 4);
            r.addView(d, lp);
        }
        return r;
    }

    private void testAlarm() {
        AlarmScheduler.testIn(this, 10);
        Toast.makeText(this, "Khoá màn hình đi, 10 giây nữa sẽ reo", Toast.LENGTH_LONG).show();
    }

    private void afterAlarmChange() {
        renderAlarmPill();
        if (sheetOpen) renderSheet();
        else render();
    }

    private void editAlarm(Alarm existing) {
        final Alarm a;
        if (existing == null) {
            a = new Alarm();
            a.id = AlarmStore.nextId(this);
            a.hour = 6;
            a.minute = 30;
            a.days = 0x7F;
            a.enabled = true;
        } else {
            a = existing;
        }
        new TimePickerDialog(this, (tp, h, m) -> {
            a.hour = h;
            a.minute = m;
            pickDays(a);
        }, a.hour, a.minute, true).show();
    }

    private void pickDays(Alarm a) {
        final boolean[] checked = new boolean[7];
        for (int i = 0; i < 7; i++) checked[i] = (a.days & (1 << i)) != 0;
        String[] names = {"Thứ 2", "Thứ 3", "Thứ 4", "Thứ 5", "Thứ 6", "Thứ 7", "Chủ nhật"};
        new AlertDialog.Builder(this)
                .setTitle("Lặp lại vào (bỏ trống = một lần)")
                .setMultiChoiceItems(names, checked, (d, which, isChecked) -> checked[which] = isChecked)
                .setPositiveButton("Lưu", (d, w) -> {
                    int days = 0;
                    for (int i = 0; i < 7; i++) if (checked[i]) days |= (1 << i);
                    a.days = days;
                    a.enabled = true;
                    a.skipUntil = 0;
                    AlarmStore.put(this, a);
                    AlarmScheduler.schedule(this, a);
                    Toast.makeText(this, "Reo sau " + untilLabel(a.nextTrigger(System.currentTimeMillis())),
                            Toast.LENGTH_LONG).show();
                    afterAlarmChange();
                })
                .setNegativeButton("Huỷ", null)
                .show();
    }

    private String untilLabel(long t) {
        long mins = Math.max(0, (t - System.currentTimeMillis() + 59999) / 60000);
        long h = mins / 60;
        long m = mins % 60;
        if (h == 0) return m + " phút";
        if (m == 0) return h + " giờ";
        return h + " giờ " + m + " phút";
    }

    /** "hôm nay", "ngày mai" hoặc tên thứ. */
    private String dayName(long t) {
        LocalDate day = java.time.Instant.ofEpochMilli(t).atZone(java.time.ZoneId.systemDefault()).toLocalDate();
        long diff = java.time.temporal.ChronoUnit.DAYS.between(LocalDate.now(), day);
        if (diff <= 0) return "hôm nay";
        if (diff == 1) return "ngày mai";
        String[] names = {"thứ 2", "thứ 3", "thứ 4", "thứ 5", "thứ 6", "thứ 7", "Chủ nhật"};
        String name = names[day.getDayOfWeek().getValue() - 1];
        return diff < 7 ? name : name + " ngày " + new SimpleDateFormat("dd/MM", Locale.US).format(new Date(t));
    }

    // ---------- Quyền ----------

    private int missingPermissions() {
        boolean[] ok = {notifOk(), AlarmScheduler.canExact(this), fsiOk(), Settings.canDrawOverlays(this), batteryOk()};
        int missing = 0;
        for (boolean b : ok) if (!b) missing++;
        return missing;
    }

    private void addCheck(LinearLayout parent, String label, boolean ok, Runnable fix) {
        LinearLayout row = Ui.hbox(this);
        row.setMinimumHeight(Ui.dp(this, 48));
        row.addView(Ui.text(this, label, 16, ok ? Ui.MUTED : Ui.TEXT, 400), Ui.weight(0));
        if (ok) {
            row.addView(Ui.text(this, "Đã bật", 14, Ui.GOOD, 600));
        } else {
            TextView b = Ui.chip(this, "Bật", true);
            b.setOnClickListener(v -> fix.run());
            row.addView(b);
        }
        parent.addView(row, Ui.lp(-1, -2, Ui.dp(this, 6)));
    }

    private void addManual(LinearLayout parent, String label, Runnable open) {
        LinearLayout row = Ui.hbox(this);
        row.setMinimumHeight(Ui.dp(this, 48));
        LinearLayout.LayoutParams w = Ui.weight(0);
        w.rightMargin = Ui.dp(this, 12);
        row.addView(Ui.text(this, label, 16, Ui.TEXT, 400), w);
        TextView b = Ui.chip(this, "Mở", false);
        b.setOnClickListener(v -> open.run());
        row.addView(b);
        parent.addView(row, Ui.lp(-1, -2, Ui.dp(this, 8)));
    }

    private boolean notifOk() {
        NotificationManager nm = getSystemService(NotificationManager.class);
        return nm != null && nm.areNotificationsEnabled();
    }

    private boolean fsiOk() {
        if (Build.VERSION.SDK_INT < 34) return true;
        NotificationManager nm = getSystemService(NotificationManager.class);
        return nm != null && nm.canUseFullScreenIntent();
    }

    private boolean batteryOk() {
        PowerManager pm = getSystemService(PowerManager.class);
        return pm != null && pm.isIgnoringBatteryOptimizations(getPackageName());
    }

    private boolean isXiaomi() {
        String m = Build.MANUFACTURER == null ? "" : Build.MANUFACTURER.toLowerCase(Locale.US);
        String b = Build.BRAND == null ? "" : Build.BRAND.toLowerCase(Locale.US);
        return m.contains("xiaomi") || b.contains("xiaomi") || b.contains("redmi") || b.contains("poco");
    }

    private Uri pkgUri() {
        return Uri.parse("package:" + getPackageName());
    }

    private Intent appDetails() {
        return new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkgUri());
    }

    private void tryStart(Intent... intents) {
        for (Intent i : intents) {
            try {
                startActivity(i);
                return;
            } catch (Exception ignored) {
            }
        }
        Toast.makeText(this, "Không mở được, hãy vào Cài đặt, Ứng dụng, Cyber Alarm", Toast.LENGTH_LONG).show();
    }

    private void openNotif() {
        Intent i = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS);
        i.putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
        tryStart(i, appDetails());
    }

    private void openExact() {
        if (Build.VERSION.SDK_INT >= 31) {
            tryStart(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, pkgUri()), appDetails());
        } else {
            tryStart(appDetails());
        }
    }

    private void openFsi() {
        if (Build.VERSION.SDK_INT >= 34) {
            tryStart(new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, pkgUri()), appDetails());
        } else {
            tryStart(appDetails());
        }
    }

    private void openOverlay() {
        tryStart(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, pkgUri()), appDetails());
    }

    private void openBattery() {
        tryStart(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, pkgUri()),
                new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS), appDetails());
    }

    private void openMiuiAutostart() {
        Intent i = new Intent();
        i.setComponent(new ComponentName("com.miui.securitycenter",
                "com.miui.permcenter.autostart.AutoStartManagementActivity"));
        tryStart(i, appDetails());
    }

    private void openMiuiPerms() {
        Intent i = new Intent("miui.intent.action.APP_PERM_EDITOR");
        i.setClassName("com.miui.securitycenter", "com.miui.permcenter.permissions.PermissionsEditorActivity");
        i.putExtra("extra_pkgname", getPackageName());
        Intent j = new Intent("miui.intent.action.APP_PERM_EDITOR");
        j.setClassName("com.miui.securitycenter", "com.miui.permcenter.permissions.AppPermissionsEditorActivity");
        j.putExtra("extra_pkgname", getPackageName());
        tryStart(i, j, appDetails());
    }

    private String versionName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "?";
        }
    }
}
