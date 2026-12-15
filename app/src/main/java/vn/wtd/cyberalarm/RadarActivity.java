package vn.wtd.cyberalarm;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.View;
import android.widget.CheckBox;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Radar Cyber: tin tuyển dụng, tin tức, săn tài năng, khoá học, sự kiện. Dữ liệu từ radar/feed.json. */
public class RadarActivity extends Activity {
    static final String EXTRA_FOCUS = "focus";
    private static final int PAGE = 50;
    private static final String[][] CATS = {
            {"all", "Tất cả"}, {"job", "Việc làm"}, {"talent", "Săn tài năng"}, {"event", "Sự kiện"},
            {"course", "Khoá học"}, {"news", "Tin tức"}};

    private LinearLayout root;
    private ScrollView scroll;
    private List<RadarItem> items = new ArrayList<>();
    private String cat = "all";
    private String region = null;
    private boolean onlyUnread = false;
    private boolean onlySaved = false;
    private int shown = PAGE;
    private boolean fetching = false;
    private String focusId;
    private final Map<String, View> cards = new HashMap<>();
    private LinearLayout list;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        root = Ui.vbox(this);
        int pad = Ui.dp(this, 22);
        root.setPadding(pad, Ui.dp(this, 20), pad, Ui.dp(this, 48));
        ScrollView[] out = new ScrollView[1];
        setContentView(Ui.page(this, root, out));
        scroll = out[0];
        focusId = getIntent().getStringExtra(EXTRA_FOCUS);
        items = RadarStore.load(this);
        render();
        if (System.currentTimeMillis() - RadarStore.lastFetch(this) > 10 * 60 * 1000L) refresh();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        focusId = intent.getStringExtra(EXTRA_FOCUS);
        items = RadarStore.load(this);
        render();
    }

    private void refresh() {
        if (fetching) return;
        fetching = true;
        render();
        new Thread(() -> {
            int n = RadarFetcher.fetch(getApplicationContext());
            runOnUiThread(() -> {
                fetching = false;
                if (isFinishing()) return;
                if (n >= 0) items = RadarStore.load(this);
                render();
            });
        }).start();
    }

    // ---------- Dựng màn hình ----------

    private void render() {
        root.removeAllViews();
        cards.clear();

        LinearLayout head = Ui.hbox(this);
        head.addView(Ui.text(this, "Radar", 34, Ui.TEXT, 400), Ui.weight(0));
        TextView reload = Ui.chip(this, fetching ? "Đang tải…" : "Làm mới", false);
        reload.setEnabled(!fetching);
        reload.setAlpha(fetching ? 0.5f : 1f);
        reload.setOnClickListener(v -> refresh());
        head.addView(reload);
        root.addView(head);
        root.addView(Ui.text(this, statusLine(), 14, Ui.MUTED, 400), Ui.lp(-1, -2, Ui.dp(this, 4)));

        if (items.isEmpty()) {
            renderEmptyFeed();
            renderSettings();
            return;
        }

        LinearLayout row1 = Ui.hbox(this);
        for (String[] c : CATS) {
            row1.addView(filterChip(c[1], cat.equals(c[0]), v -> {
                cat = c[0];
                shown = PAGE;
                render();
            }), chipLp());
        }
        root.addView(hscroll(row1), Ui.lp(-1, -2, Ui.dp(this, 20)));

        LinearLayout row2 = Ui.hbox(this);
        row2.addView(filterChip("Việt Nam", "vn".equals(region), v -> toggleRegion("vn")), chipLp());
        row2.addView(filterChip("Quốc tế", "intl".equals(region), v -> toggleRegion("intl")), chipLp());
        row2.addView(filterChip("Chưa đọc", onlyUnread, v -> {
            onlyUnread = !onlyUnread;
            shown = PAGE;
            render();
        }), chipLp());
        row2.addView(filterChip("Đã lưu", onlySaved, v -> {
            onlySaved = !onlySaved;
            shown = PAGE;
            render();
        }), chipLp());
        root.addView(hscroll(row2), Ui.lp(-1, -2, Ui.dp(this, 8)));

        List<RadarItem> visible = filtered();
        Set<String> read = RadarStore.set(this, "read");
        int unread = 0;
        for (RadarItem it : visible) if (!read.contains(it.id)) unread++;

        LinearLayout countRow = Ui.hbox(this);
        String count = visible.size() + " tin" + (unread > 0 && !onlyUnread ? ", " + unread + " chưa đọc" : "");
        countRow.addView(Ui.text(this, count, 14, Ui.MUTED, 400), Ui.weight(0));
        if (unread > 0) {
            TextView all = textButton("Đánh dấu đã đọc hết", Ui.SIGNAL);
            all.setOnClickListener(v -> {
                RadarStore.markAllRead(this, visible);
                render();
            });
            countRow.addView(all);
        }
        root.addView(countRow, Ui.lp(-1, -2, Ui.dp(this, 16)));

        list = Ui.vbox(this);
        root.addView(list, Ui.lp(-1, -2, Ui.dp(this, 4)));
        if (visible.isEmpty()) {
            list.addView(Ui.text(this, "Không có tin nào khớp bộ lọc.", 16, Ui.TEXT, 400), Ui.lp(-1, -2, Ui.dp(this, 20)));
            TextView clear = Ui.chip(this, "Bỏ lọc", false);
            clear.setOnClickListener(v -> {
                cat = "all";
                region = null;
                onlyUnread = false;
                onlySaved = false;
                render();
            });
            list.addView(clear, Ui.lp(-2, -2, Ui.dp(this, 12)));
        }
        for (int i = 0; i < visible.size() && i < shown; i++) {
            RadarItem it = visible.get(i);
            View card = card(it);
            cards.put(it.id, card);
            list.addView(card, Ui.lp(-1, -2, Ui.dp(this, i == 0 ? 8 : 14)));
        }
        if (visible.size() > shown) {
            TextView more = Ui.secondary(this, "Hiện thêm " + Math.min(PAGE, visible.size() - shown) + " tin", Ui.SIGNAL);
            more.setOnClickListener(v -> {
                shown += PAGE;
                render();
            });
            root.addView(more, Ui.lp(-1, -2, Ui.dp(this, 18)));
        }

        renderSettings();
        focusIfNeeded();
    }

    private String statusLine() {
        long last = RadarStore.lastFetch(this);
        long err = RadarStore.lastError(this);
        if (items.isEmpty()) {
            if (fetching) return "Đang tải tin lần đầu…";
            if (err > 0) return "Chưa tải được tin nào. Kiểm tra mạng rồi bấm Làm mới.";
            return "Chưa có tin nào trên máy.";
        }
        StringBuilder b = new StringBuilder();
        if (fetching) b.append("Đang tải tin mới… ");
        if (last > 0) {
            boolean today = new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date(last))
                    .equals(new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date()));
            b.append("Cập nhật lúc ").append(new SimpleDateFormat(today ? "HH:mm" : "HH:mm 'ngày' dd/MM", Locale.US)
                    .format(new Date(last))).append(".");
        }
        if (err > last) b.append(" Lần tải gần nhất không thành công, đang hiện bản đã lưu.");
        return b.toString().trim();
    }

    private void renderEmptyFeed() {
        LinearLayout box = block();
        box.addView(Ui.text(this, fetching ? "Đang lấy tin về máy" : "Radar chưa có tin", 20, Ui.TEXT, 500));
        box.addView(Ui.text(this, fetching ? "Lần đầu mất vài giây. Sau đó app tự tải mỗi giờ khi có mạng."
                        : "Radar lấy tin tuyển dụng, CTF, sự kiện, khoá học và tin an ninh mạng mỗi giờ. "
                        + "Bật mạng rồi bấm Làm mới để tải lần đầu.", 15, Ui.MUTED, 400),
                Ui.lp(-1, -2, Ui.dp(this, 6)));
        root.addView(box, Ui.lp(-1, -2, Ui.dp(this, 24)));
    }

    private List<RadarItem> filtered() {
        Set<String> read = RadarStore.set(this, "read");
        Set<String> saved = RadarStore.set(this, "saved");
        List<RadarItem> out = new ArrayList<>();
        for (RadarItem it : items) {
            if (!"all".equals(cat) && !cat.equals(it.cat)) continue;
            if (region != null && !region.equals(it.region)) continue;
            if (onlyUnread && read.contains(it.id)) continue;
            if (onlySaved && !saved.contains(it.id)) continue;
            out.add(it);
        }
        return out;
    }

    private void toggleRegion(String r) {
        region = r.equals(region) ? null : r;
        shown = PAGE;
        render();
    }

    // ---------- Thẻ tin ----------

    private View card(RadarItem it) {
        boolean read = RadarStore.isRead(this, it.id);
        boolean saved = RadarStore.isSaved(this, it.id);
        LinearLayout card = Ui.vbox(this);
        card.setBackground(Ui.pressable(this, Ui.SURFACE, it.urgent && !read ? Ui.SIGNAL : 0, 20));
        card.setClipToOutline(true);
        card.setClickable(true);
        card.setOnClickListener(v -> openItem(it));

        File img = RadarStore.imageFile(this, it.id);
        if (img.exists()) {
            Bitmap bm = decode(img, 720);
            if (bm != null) {
                ImageView iv = new ImageView(this);
                iv.setImageBitmap(bm);
                iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                iv.setAlpha(read ? 0.6f : 1f);
                card.addView(iv, new LinearLayout.LayoutParams(-1, Ui.dp(this, 150)));
            }
        }

        LinearLayout body = Ui.vbox(this);
        body.setPadding(Ui.dp(this, 18), Ui.dp(this, 16), Ui.dp(this, 10), Ui.dp(this, 6));
        card.addView(body);

        LinearLayout top = Ui.hbox(this);
        if (it.urgent) {
            top.addView(Ui.text(this, "Gấp", 13, Ui.BAD, 700));
            LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(Ui.dp(this, 10), 1);
            top.addView(new View(this), sp);
        }
        top.addView(Ui.text(this, it.catLabel(), 13, it.catColor(), 600));
        TextView src = Ui.text(this, (it.source != null ? it.source : "") + (it.ageLabel().isEmpty() ? "" : ", " + it.ageLabel()),
                13, Ui.MUTED, 400);
        src.setSingleLine(true);
        src.setEllipsize(TextUtils.TruncateAt.END);
        src.setGravity(Gravity.END);
        LinearLayout.LayoutParams srcLp = new LinearLayout.LayoutParams(0, -2, 1f);
        srcLp.leftMargin = Ui.dp(this, 12);
        top.addView(src, srcLp);
        if (!read) {
            View dot = new View(this);
            dot.setBackground(Ui.rounded(this, Ui.SIGNAL, 0, 4));
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(Ui.dp(this, 8), Ui.dp(this, 8));
            dlp.leftMargin = Ui.dp(this, 8);
            top.addView(dot, dlp);
        }
        LinearLayout.LayoutParams topLp = new LinearLayout.LayoutParams(-1, -2);
        topLp.rightMargin = Ui.dp(this, 8);
        body.addView(top, topLp);

        TextView title = Ui.text(this, it.title, 18, read ? 0xFFC4C8EA : Ui.TEXT, read ? 400 : 600);
        LinearLayout.LayoutParams tlp = Ui.lp(-1, -2, Ui.dp(this, 8));
        tlp.rightMargin = Ui.dp(this, 8);
        body.addView(title, tlp);
        if (it.summary != null) {
            TextView sum = Ui.text(this, it.summary, 15, Ui.MUTED, 400);
            sum.setMaxLines(4);
            sum.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams slp = Ui.lp(-1, -2, Ui.dp(this, 6));
            slp.rightMargin = Ui.dp(this, 8);
            body.addView(sum, slp);
        }
        CharSequence meta = metaLine(it);
        if (meta.length() > 0) {
            TextView m = Ui.text(this, "", 14, Ui.MUTED, 500);
            m.setText(meta);
            body.addView(m, Ui.lp(-1, -2, Ui.dp(this, 10)));
        }

        LinearLayout actions = Ui.hbox(this);
        actions.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        TextView save = textButton(saved ? "Đã lưu" : "Lưu", saved ? Ui.SIGNAL : Ui.MUTED);
        save.setOnClickListener(v -> {
            boolean now = RadarStore.toggleSaved(this, it.id);
            if (now) RadarNotifier.scheduleMorningCheck(this);
            replaceCard(it);
        });
        TextView mark = textButton(read ? "Đánh dấu chưa đọc" : "Đánh dấu đã đọc", Ui.MUTED);
        mark.setOnClickListener(v -> {
            RadarStore.setRead(this, it.id, !read);
            replaceCard(it);
        });
        actions.addView(mark);
        actions.addView(save);
        body.addView(actions, Ui.lp(-1, -2, Ui.dp(this, 2)));

        if (saved && it.deadline != null) {
            String note = reminderNote(it);
            if (note != null) {
                TextView n = Ui.text(this, note, 13, Ui.SIGNAL, 400);
                n.setPadding(0, 0, Ui.dp(this, 8), Ui.dp(this, 10));
                body.addView(n);
            }
        }
        return card;
    }

    /** Hạn chót, ngày diễn ra, cấp độ, địa điểm: tô màu hạn chót theo độ gấp. */
    private CharSequence metaLine(RadarItem it) {
        SpannableStringBuilder b = new SpannableStringBuilder();
        String dl = it.deadlineLabel();
        if (dl != null) append(b, dl, it.deadlineColor());
        String ev = it.eventLabel();
        if (ev != null) append(b, ev, RadarItem.daysUntil(it.eventDate) >= 0 ? 0xFF9DB4FF : Ui.MUTED);
        String lv = it.levelLabel();
        if (lv != null) append(b, lv, Ui.TEXT);
        if (it.location != null) append(b, it.location, Ui.MUTED);
        return b;
    }

    private static void append(SpannableStringBuilder b, String s, int color) {
        if (b.length() > 0) b.append(",  ");
        int start = b.length();
        b.append(s);
        b.setSpan(new ForegroundColorSpan(color), start, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }

    /** Lưu tin có hạn chót: nói rõ khi nào sẽ được nhắc. */
    private static String reminderNote(RadarItem it) {
        long d = RadarItem.daysUntil(it.deadline);
        if (d == RadarItem.NONE || d < 0) return null;
        if (d >= 2) {
            String day = java.time.LocalDate.parse(it.deadline).minusDays(1).toString();
            return "Sẽ nhắc lúc 8h ngày " + RadarItem.dm(day) + ", trước hạn 1 ngày.";
        }
        if (d == 1 && java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY) < 8) {
            return "Sẽ nhắc lúc 8h sáng nay, hạn chót là ngày mai.";
        }
        return "Hạn chót gần quá, không kịp nhắc trước. Xem ngay nhé.";
    }

    private void replaceCard(RadarItem it) {
        View old = cards.get(it.id);
        if (old == null || list == null) {
            render();
            return;
        }
        int idx = list.indexOfChild(old);
        if (idx < 0) {
            render();
            return;
        }
        View fresh = card(it);
        list.removeViewAt(idx);
        list.addView(fresh, idx, old.getLayoutParams());
        cards.put(it.id, fresh);
    }

    private void openItem(RadarItem it) {
        RadarStore.setRead(this, it.id, true);
        replaceCard(it);
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(it.url)));
        } catch (Exception e) {
            Toast.makeText(this, "Không mở được link", Toast.LENGTH_SHORT).show();
        }
    }

    private void focusIfNeeded() {
        if (focusId == null) return;
        View v = cards.get(focusId);
        focusId = null;
        if (v == null) return;
        scroll.post(() -> {
            int y = 0;
            View cur = v;
            while (cur != null && cur != scroll) {
                y += cur.getTop();
                cur = (View) cur.getParent();
            }
            scroll.smoothScrollTo(0, Math.max(0, y - Ui.dp(this, 24)));
            v.animate().alpha(0.55f).setDuration(220).withEndAction(() -> v.animate().alpha(1f).setDuration(380).start()).start();
        });
    }

    // ---------- Cài đặt thông báo ----------

    private void renderSettings() {
        root.addView(Ui.text(this, "Thông báo", 22, Ui.TEXT, 500), Ui.lp(-1, -2, Ui.dp(this, 44)));
        LinearLayout box = block();

        LinearLayout sw = Ui.hbox(this);
        sw.addView(Ui.text(this, "Báo tin gấp", 16, Ui.TEXT, 500), Ui.weight(0));
        Switch s = new Switch(this);
        s.setChecked(RadarStore.setting(this, "notify"));
        s.setOnCheckedChangeListener((b, on) -> RadarStore.setSetting(this, "notify", on));
        sw.addView(s);
        box.addView(sw);
        box.addView(Ui.text(this, "Việc hợp với bạn vừa đăng, hạn chót còn dưới 3 ngày, lỗ hổng đang bị khai thác. "
                + "Từ 23h đến 7h máy không kêu, tin gấp trong khoảng đó được gom vào bản tin sáng sau khi tắt báo thức.",
                14, Ui.MUTED, 400), Ui.lp(-1, -2, Ui.dp(this, 4)));

        box.addView(Ui.divider(this), hairline(18));
        box.addView(Ui.text(this, "Việc làm muốn nhận báo", 16, Ui.TEXT, 500), Ui.lp(-1, -2, Ui.dp(this, 16)));
        box.addView(Ui.text(this, "Cấp độ", 13, Ui.MUTED, 500), Ui.lp(-1, -2, Ui.dp(this, 10)));
        box.addView(check("Thực tập", "lv_intern"));
        box.addView(check("Fresher", "lv_fresher"));
        box.addView(check("Junior", "lv_junior"));
        box.addView(Ui.text(this, "Địa điểm", 13, Ui.MUTED, 500), Ui.lp(-1, -2, Ui.dp(this, 10)));
        box.addView(check("Hà Nội và miền Bắc", "loc_north"));
        box.addView(check("Remote hoặc nước ngoài", "loc_remote"));
        box.addView(check("Nơi khác", "loc_other"));

        box.addView(Ui.divider(this), hairline(14));
        LinearLayout testRow = Ui.hbox(this);
        testRow.addView(Ui.text(this, "Tin đã lưu có hạn chót được nhắc lúc 8h sáng, trước hạn 1 ngày.", 14, Ui.MUTED, 400),
                Ui.weight(0));
        TextView test = Ui.chip(this, "Thử báo", false);
        test.setOnClickListener(v -> {
            if (!RadarNotifier.test(this)) {
                Toast.makeText(this, "Chưa có tin hoặc app chưa được phép gửi thông báo", Toast.LENGTH_LONG).show();
            }
        });
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-2, -2);
        tlp.leftMargin = Ui.dp(this, 12);
        testRow.addView(test, tlp);
        box.addView(testRow, Ui.lp(-1, -2, Ui.dp(this, 14)));
        root.addView(box, Ui.lp(-1, -2, Ui.dp(this, 14)));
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

    // ---------- Thành phần nhỏ ----------

    private TextView filterChip(String label, boolean on, View.OnClickListener l) {
        TextView t = Ui.text(this, label, 14, on ? Ui.ON_SIGNAL : Ui.TEXT, on ? 600 : 500);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(Ui.dp(this, 40));
        t.setPadding(Ui.dp(this, 16), Ui.dp(this, 8), Ui.dp(this, 16), Ui.dp(this, 8));
        t.setBackground(Ui.pressable(this, on ? Ui.SIGNAL : 0x00000000, on ? 0 : Ui.LINE, 20));
        t.setClickable(true);
        t.setOnClickListener(l);
        return t;
    }

    private LinearLayout.LayoutParams chipLp() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
        p.rightMargin = Ui.dp(this, 8);
        return p;
    }

    private HorizontalScrollView hscroll(View content) {
        HorizontalScrollView h = new HorizontalScrollView(this);
        h.setHorizontalScrollBarEnabled(false);
        h.setClipToPadding(false);
        h.addView(content);
        return h;
    }

    private TextView textButton(String s, int color) {
        TextView t = Ui.text(this, s, 14, color, 600);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(Ui.dp(this, 44));
        t.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8));
        t.setBackground(Ui.pressable(this, 0x00000000, 0, 12));
        t.setClickable(true);
        return t;
    }

    private LinearLayout block() {
        LinearLayout b = Ui.vbox(this);
        b.setBackground(Ui.rounded(this, Ui.SURFACE, 0, 22));
        int p = Ui.dp(this, 18);
        b.setPadding(p, Ui.dp(this, 16), p, Ui.dp(this, 16));
        return b;
    }

    private LinearLayout.LayoutParams hairline(int topDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, Math.max(1, Ui.dp(this, 1)));
        p.topMargin = Ui.dp(this, topDp);
        return p;
    }

    /** Giải mã ảnh đã lưu, thu nhỏ theo chiều rộng tối đa để không tốn bộ nhớ. */
    static Bitmap decode(File f, int maxWidth) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(f.getPath(), o);
        if (o.outWidth <= 0) return null;
        int s = 1;
        while (o.outWidth / (s * 2) >= maxWidth) s *= 2;
        BitmapFactory.Options d = new BitmapFactory.Options();
        d.inSampleSize = s;
        return BitmapFactory.decodeFile(f.getPath(), d);
    }
}
