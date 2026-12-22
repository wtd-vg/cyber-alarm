package vn.wtd.cyberalarm;

import android.app.Activity;
import android.app.DatePickerDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;

/**
 * Nhận bài từ nút Chia sẻ của Facebook, X, trình duyệt… rồi lưu vào mục Đã lưu, có hạn thì nhắc trước 1 ngày.
 * Facebook thường chỉ gửi mỗi đường link, nên có nút dán nội dung vừa chép để app tự điền giúp.
 * Mọi thứ ở lại trên máy, không gửi đi đâu và không tự mở trang nào.
 */
public class ShareActivity extends Activity {
    private static final int MAX_TEXT = 8000;
    private static final String[][] CATS = {{"job", "Việc làm"}, {"talent", "Cuộc thi"}, {"event", "Sự kiện"}, {"course", "Khoá học"}, {"news", "Tin tức"}};

    private ShareParser post;
    private String cat;
    private String deadline;
    private String guessed; // hạn app đọc được trong bài
    private FrameLayout root;
    private View scene;
    private LinearLayout content;
    private LinearLayout catRow;
    private LinearLayout dueRow;
    private LinearLayout pasteBox;
    private TextView dueNote;
    private TextView warn;
    private EditText titleField;
    private EditText bodyField;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Intent in = getIntent();
        String text = in == null ? null : in.getStringExtra(Intent.EXTRA_TEXT);
        String subject = in == null ? null : in.getStringExtra(Intent.EXTRA_SUBJECT);
        if ((text == null || text.trim().isEmpty()) && (subject == null || subject.trim().isEmpty())) {
            Toast.makeText(this, "Bài này không có chữ hay link nào để lưu", Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        post = ShareParser.of(cut(text), cut(subject), LocalDate.now());
        cat = post.cat;
        deadline = guessed = post.deadline;
        // Chỉ có link Facebook mà chưa có chữ: phần lớn là bài tuyển dụng trong nhóm
        if (post.body.isEmpty() && "Facebook".equals(post.source)) cat = "job";
        build();
    }

    private static String cut(String s) {
        return s == null ? null : s.length() > MAX_TEXT ? s.substring(0, MAX_TEXT) : s;
    }

    private void build() {
        root = new FrameLayout(this);
        root.setBackgroundColor(Ui.BG);
        View dim = new View(this);
        dim.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x8002060F, 0xD902060F, 0xF002060F, 0xF602060F}));
        root.addView(dim, new FrameLayout.LayoutParams(-1, -1));
        paintScene();

        content = Ui.vbox(this);
        int pad = Ui.dp(this, 22);
        content.setPadding(pad, Ui.dp(this, 14), pad, Ui.dp(this, 28));
        content.setFocusableInTouchMode(true);
        FrameLayout page = Ui.page(this, content, null);
        page.setBackground(null);
        root.addView(page, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout head = Ui.hbox(this);
        head.addView(Ui.headline(this, "Lưu bài này", 28), Ui.weight(0));
        FrameLayout close = Ui.roundButton(this, R.drawable.ic_close, Ui.GLASS_LIGHT, Ui.TEXT, 44);
        close.setContentDescription("Đóng, không lưu");
        close.setOnClickListener(v -> finish());
        head.addView(close, new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44)));
        content.addView(head);
        content.addView(Ui.onPhoto(this, post.url == null ? "Không kèm link" : "Từ " + post.source, 14, Ui.SIGNAL, 700),
                Ui.lp(-1, -2, Ui.dp(this, 2)));

        pasteBox = Ui.vbox(this);
        pasteBox.setBackground(Ui.glass(this, 0x73000000, 20));
        int p = Ui.dp(this, 16);
        pasteBox.setPadding(p, Ui.dp(this, 14), p, p);
        pasteBox.addView(Ui.text(this, post.source + " chỉ gửi mỗi đường link. Bạn chép nội dung bài rồi bấm nút này, app tự đọc ra tên, loại tin và hạn nộp.",
                15, 0xD9FFFFFF, 400));
        TextView paste = Ui.chip(this, "Dán nội dung đã chép", true);
        paste.setOnClickListener(v -> pasteClipboard());
        pasteBox.addView(paste, Ui.lp(-2, -2, Ui.dp(this, 12)));
        pasteBox.setVisibility(post.body.isEmpty() ? View.VISIBLE : View.GONE);
        content.addView(pasteBox, Ui.lp(-1, -2, Ui.dp(this, 18)));

        label("Tên bài");
        titleField = field(post.title, "Ví dụ: Thực tập SOC ở VNPT", 3);
        content.addView(titleField, Ui.lp(-1, -2, Ui.dp(this, 8)));
        warn = Ui.text(this, "Đặt cho bài một cái tên để sau này còn tìm lại.", 14, Ui.BAD, 500);
        warn.setVisibility(View.GONE);
        content.addView(warn, Ui.lp(-1, -2, Ui.dp(this, 6)));
        titleField.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) { }

            @Override
            public void afterTextChanged(Editable s) {
                if (warn.getVisibility() != View.VISIBLE || s.toString().trim().isEmpty()) return;
                warn.setVisibility(View.GONE);
                titleField.setBackground(box(titleField.hasFocus() ? Ui.SIGNAL : Ui.GLASS_EDGE));
            }
        });

        label("Loại tin");
        catRow = Ui.hbox(this);
        HorizontalScrollView cs = new HorizontalScrollView(this);
        cs.setHorizontalScrollBarEnabled(false);
        cs.addView(catRow);
        content.addView(cs, Ui.lp(-1, -2, Ui.dp(this, 8)));
        renderCats();

        label("Hạn chót");
        dueRow = Ui.hbox(this);
        HorizontalScrollView ds = new HorizontalScrollView(this);
        ds.setHorizontalScrollBarEnabled(false);
        ds.addView(dueRow);
        content.addView(ds, Ui.lp(-1, -2, Ui.dp(this, 8)));
        dueNote = Ui.text(this, "", 14, 0xB3FFFFFF, 400);
        content.addView(dueNote, Ui.lp(-1, -2, Ui.dp(this, 8)));
        renderDue();

        label("Nội dung, không bắt buộc");
        bodyField = field(post.body, "Ghi chú hoặc nội dung bài", 6);
        content.addView(bodyField, Ui.lp(-1, -2, Ui.dp(this, 8)));

        TextView save = Ui.primary(this, "Lưu vào Cyber Alarm");
        save.setOnClickListener(v -> save());
        content.addView(save, Ui.lp(-1, -2, Ui.dp(this, 24)));
        setContentView(root);
    }

    private void label(String s) {
        content.addView(Ui.text(this, s, 14, 0xB3FFFFFF, 600), Ui.lp(-1, -2, Ui.dp(this, 20)));
    }

    private EditText field(String value, String hint, int maxLines) {
        EditText e = new EditText(this);
        e.setText(value);
        e.setHint(hint);
        e.setHintTextColor(0x73FFFFFF);
        e.setTextColor(Ui.TEXT);
        e.setTextSize(maxLines > 3 ? 15 : 17);
        e.setTypeface(Ui.face(this, maxLines > 3 ? 400 : 600));
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        e.setMaxLines(maxLines);
        e.setGravity(Gravity.TOP | Gravity.START);
        e.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 16), Ui.dp(this, 12));
        e.setBackground(box(Ui.GLASS_EDGE));
        e.setOnFocusChangeListener((v, f) -> v.setBackground(box(f ? Ui.SIGNAL : Ui.GLASS_EDGE)));
        return e;
    }

    private GradientDrawable box(int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(0x80000000);
        g.setCornerRadius(Ui.dp(this, 16));
        g.setStroke(Ui.dp(this, 1.5f), stroke);
        return g;
    }

    /** Nền là đúng bức tranh mà bài này sẽ có trong feed, đổi theo loại tin đang chọn. */
    private void paintScene() {
        View next = SceneArt.full(this, cat, Ui.seed(id()));
        if (scene != null) root.removeView(scene);
        scene = next;
        root.addView(scene, 0, new FrameLayout.LayoutParams(-1, -1));
    }

    private void renderCats() {
        catRow.removeAllViews();
        for (String[] c : CATS) {
            TextView t = Ui.chip(this, c[1], c[0].equals(cat));
            t.setSelected(c[0].equals(cat));
            t.setOnClickListener(v -> {
                if (c[0].equals(cat)) return;
                cat = c[0];
                renderCats();
                paintScene();
            });
            add(catRow, t);
        }
    }

    private void renderDue() {
        dueRow.removeAllViews();
        TextView none = Ui.chip(this, "Không có", deadline == null);
        none.setOnClickListener(v -> setDue(null));
        add(dueRow, none);
        if (guessed != null) {
            TextView g = Ui.chip(this, RadarItem.dm(guessed) + ", đọc từ bài", guessed.equals(deadline));
            g.setOnClickListener(v -> setDue(guessed));
            add(dueRow, g);
        }
        boolean picked = deadline != null && !deadline.equals(guessed);
        TextView pick = Ui.chip(this, picked ? RadarItem.dm(deadline) : "Chọn ngày", picked);
        pick.setOnClickListener(v -> pickDate());
        add(dueRow, pick);

        long d = RadarItem.daysUntil(deadline);
        dueNote.setText(deadline == null ? "Không có hạn thì app không nhắc."
                : d >= 2 ? "App nhắc lúc 8h ngày " + RadarItem.dm(LocalDate.parse(deadline).minusDays(1).toString()) + ", trước hạn 1 ngày."
                : "Hạn gần quá, không kịp nhắc trước. Lưu xong xem luôn nhé.");
    }

    private void add(LinearLayout row, TextView chip) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.rightMargin = Ui.dp(this, 8);
        row.addView(chip, lp);
    }

    private void setDue(String d) {
        deadline = d;
        renderDue();
    }

    private void pickDate() {
        LocalDate d = deadline != null ? LocalDate.parse(deadline) : LocalDate.now().plusDays(7);
        DatePickerDialog dlg = new DatePickerDialog(this, (v, y, m, day) -> setDue(LocalDate.of(y, m + 1, day).toString()),
                d.getYear(), d.getMonthValue() - 1, d.getDayOfMonth());
        dlg.getDatePicker().setMinDate(System.currentTimeMillis() - 1000);
        dlg.show();
    }

    private void pasteClipboard() {
        ClipboardManager cm = getSystemService(ClipboardManager.class);
        ClipData clip = cm == null ? null : cm.getPrimaryClip();
        CharSequence s = clip == null || clip.getItemCount() == 0 ? null : clip.getItemAt(0).coerceToText(this);
        ShareParser p = s == null ? null : ShareParser.of(cut(s.toString()), null, LocalDate.now());
        if (p == null || p.body.isEmpty()) {
            Toast.makeText(this, "Chưa có chữ nào được chép. Quay lại bài, giữ vào phần chữ rồi chọn Sao chép.", Toast.LENGTH_LONG).show();
            return;
        }
        if (titleField.getText().toString().trim().isEmpty()) titleField.setText(p.title);
        bodyField.setText(p.body);
        guessed = p.deadline;
        if (deadline == null) deadline = guessed;
        if (!p.cat.equals("news") && !p.cat.equals(cat)) {
            cat = p.cat;
            paintScene();
        }
        warn.setVisibility(View.GONE);
        renderCats();
        renderDue();
        pasteBox.setVisibility(View.GONE);
    }

    private String id() {
        String key = post.url != null ? post.url : post.body.isEmpty() ? post.title : post.body;
        try {
            byte[] h = MessageDigest.getInstance("SHA-1").digest(key.getBytes(StandardCharsets.UTF_8));
            StringBuilder b = new StringBuilder();
            for (int i = 0; i < 6; i++) b.append(String.format("%02x", h[i]));
            return b.toString();
        } catch (Exception e) {
            return String.format("%012x", key.hashCode() & 0xFFFFFFFFL);
        }
    }

    private void save() {
        String title = titleField.getText().toString().trim().replaceAll("\\s+", " ");
        if (title.isEmpty()) {
            warn.setVisibility(View.VISIBLE);
            titleField.setBackground(box(Ui.BAD));
            titleField.requestFocus();
            return;
        }
        String body = bodyField.getText().toString().trim();
        RadarItem it = new RadarItem();
        it.id = id();
        it.mine = true;
        it.cat = cat;
        it.region = "vn";
        it.title = title.length() > 160 ? title.substring(0, 160) : title;
        it.summary = body.isEmpty() || body.equals(title) ? null : body.length() > 1500 ? body.substring(0, 1500) + "…" : body;
        it.url = post.url;
        it.source = post.source;
        it.published = LocalDate.now().toString();
        it.deadline = deadline;
        it.score = 60;
        if (!RadarStore.keep(this, it)) {
            Toast.makeText(this, "Không ghi được vào máy, bộ nhớ có thể đã đầy", Toast.LENGTH_LONG).show();
            return;
        }
        RadarNotifier.scheduleMorningCheck(this);
        CyberWidget.refresh(getApplicationContext());
        Toast.makeText(this, MainActivity.saveNote(it), Toast.LENGTH_LONG).show();
        finish();
    }
}
