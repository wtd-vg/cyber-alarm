package vn.wtd.cyberalarm;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.NotificationManager;
import android.app.TimePickerDialog;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {
    private LinearLayout root;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
        root = Ui.vbox(this);
        int pad = Ui.dp(this, 22);
        root.setPadding(pad, Ui.dp(this, 20), pad, Ui.dp(this, 48));
        setContentView(Ui.page(this, root, null));
        AlarmScheduler.scheduleAll(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
        long now = System.currentTimeMillis();
        boolean lessons = now - DailyFetcher.lastFetch(this) > 30L * 60 * 1000;
        boolean radar = now - RadarStore.lastFetch(this) > 30L * 60 * 1000;
        if (lessons || radar) {
            new Thread(() -> {
                int n = lessons ? DailyFetcher.fetch(getApplicationContext()) : 0;
                int r = radar ? RadarFetcher.fetch(getApplicationContext()) : -1;
                if (n > 0 || r >= 0) runOnUiThread(() -> {
                    if (!isFinishing()) render();
                });
            }).start();
        }
    }

    private void render() {
        root.removeAllViews();
        root.addView(Ui.text(this, "Cyber Alarm", 16, Ui.MUTED, 500));

        // Giờ báo thức kế tiếp: thứ to nhất trên màn hình
        long next = AlarmScheduler.nextAny(this);
        List<Alarm> alarms = AlarmStore.load(this);
        if (next < 0) {
            boolean none = alarms.isEmpty();
            root.addView(Ui.text(this, none ? "Chưa đặt giờ dậy" : "Đang tắt hết báo thức", 40, Ui.TEXT, 300),
                    Ui.lp(-1, -2, Ui.dp(this, 28)));
            root.addView(Ui.text(this, none ? "Bấm Thêm để đặt báo thức đầu tiên."
                    : "Bật công tắc một báo thức bên dưới.", 16, Ui.MUTED, 400), Ui.lp(-1, -2, Ui.dp(this, 6)));
        } else {
            TextView big = Ui.clock(this, new SimpleDateFormat("HH:mm", Locale.US).format(new Date(next)), 92);
            root.addView(big, Ui.lp(-1, -2, Ui.dp(this, 18)));
            root.addView(Ui.text(this, "Báo thức tiếp theo: " + dayName(next) + ", còn " + untilLabel(next) + ".",
                    16, Ui.MUTED, 400), Ui.lp(-1, -2, Ui.dp(this, 2)));
        }

        TextView test = Ui.secondary(this, "Thử báo thức sau 10 giây", Ui.SIGNAL);
        test.setOnClickListener(v -> {
            AlarmScheduler.testIn(this, 10);
            Toast.makeText(this, "Khoá màn hình đi, 10 giây nữa sẽ reo", Toast.LENGTH_LONG).show();
        });
        root.addView(test, Ui.lp(-1, -2, Ui.dp(this, 22)));

        // Danh sách báo thức
        LinearLayout header = Ui.hbox(this);
        header.addView(Ui.text(this, "Báo thức", 22, Ui.TEXT, 500), Ui.weight(0));
        TextView add = Ui.chip(this, "Thêm", true);
        add.setOnClickListener(v -> editAlarm(null));
        header.addView(add);
        root.addView(header, Ui.lp(-1, -2, Ui.dp(this, 40)));

        if (!alarms.isEmpty()) {
            LinearLayout list = block();
            for (int i = 0; i < alarms.size(); i++) {
                if (i > 0) list.addView(Ui.divider(this), hairline());
                list.addView(alarmRow(alarms.get(i)));
            }
            root.addView(list, Ui.lp(-1, -2, Ui.dp(this, 14)));
            root.addView(Ui.text(this, "Chạm để sửa, giữ lâu để xoá.", 13, Ui.MUTED, 400), Ui.lp(-1, -2, Ui.dp(this, 8)));
        }

        // Radar: số tin chưa đọc và tin đáng chú ý nhất, chạm để mở
        root.addView(radarBlock(), Ui.lp(-1, -2, Ui.dp(this, 40)));

        // Quyền cần có để báo thức reo
        root.addView(Ui.text(this, "Để báo thức chắc chắn reo", 22, Ui.TEXT, 500), Ui.lp(-1, -2, Ui.dp(this, 40)));
        boolean[] ok = {notifOk(), AlarmScheduler.canExact(this), fsiOk(), Settings.canDrawOverlays(this), batteryOk()};
        int missing = 0;
        for (boolean b : ok) if (!b) missing++;
        LinearLayout setup = block();
        int p = Ui.dp(this, 18);
        setup.setPadding(p, Ui.dp(this, 16), p, Ui.dp(this, 8));
        setup.addView(Ui.text(this, missing == 0 ? "Đã bật đủ 5 quyền." : "Còn " + missing + " quyền chưa bật.",
                15, missing == 0 ? Ui.GOOD : Ui.SIGNAL, 600));
        addCheck(setup, "Thông báo", ok[0], this::openNotif);
        addCheck(setup, "Báo thức đúng giờ", ok[1], this::openExact);
        addCheck(setup, "Hiện toàn màn hình", ok[2], this::openFsi);
        addCheck(setup, "Hiện trên ứng dụng khác", ok[3], this::openOverlay);
        addCheck(setup, "Không tối ưu pin", ok[4], this::openBattery);
        if (isXiaomi()) {
            setup.addView(Ui.divider(this), hairlineAt(Ui.dp(this, 10)));
            setup.addView(Ui.text(this, "Riêng Xiaomi, Redmi, POCO", 15, Ui.TEXT, 600), Ui.lp(-1, -2, Ui.dp(this, 16)));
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
        root.addView(setup, Ui.lp(-1, -2, Ui.dp(this, 14)));

        // Bài học
        LessonBank lb = new LessonBank(this);
        LinearLayout qHeader = Ui.hbox(this);
        qHeader.addView(Ui.text(this, "Bài học", 22, Ui.TEXT, 500), Ui.weight(0));
        TextView refresh = Ui.chip(this, "Tải bài mới", false);
        refresh.setOnClickListener(v -> {
            Toast.makeText(this, "Đang tải bài mới…", Toast.LENGTH_SHORT).show();
            new Thread(() -> {
                int n = DailyFetcher.fetch(getApplicationContext());
                runOnUiThread(() -> {
                    Toast.makeText(this, n > 0 ? "Đã tải " + n + " bài mới" : "Chưa có bài mới hoặc mất mạng, thử lại sau",
                            Toast.LENGTH_SHORT).show();
                    if (!isFinishing()) render();
                });
            }).start();
        });
        qHeader.addView(refresh);
        root.addView(qHeader, Ui.lp(-1, -2, Ui.dp(this, 40)));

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
        root.addView(Ui.text(this, qs.toString(), 15, Ui.MUTED, 400), Ui.lp(-1, -2, Ui.dp(this, 10)));

        // Thành tích
        root.addView(Ui.text(this, "Thành tích", 22, Ui.TEXT, 500), Ui.lp(-1, -2, Ui.dp(this, 40)));
        root.addView(Ui.text(this, StatsStore.summary(this), 15, Ui.MUTED, 400), Ui.lp(-1, -2, Ui.dp(this, 10)));

        root.addView(Ui.text(this, "Phiên bản " + versionName(), 13, Ui.LINE, 400), Ui.lp(-1, -2, Ui.dp(this, 40)));
        CyberWidget.refresh(this);
    }

    private View radarBlock() {
        List<RadarItem> items = RadarStore.load(this);
        java.util.Set<String> read = RadarStore.set(this, "read");
        int unread = 0, urgent = 0;
        RadarItem top = null;
        for (RadarItem it : items) {
            if (read.contains(it.id)) continue;
            unread++;
            if (it.urgent) urgent++;
            if (top == null) top = it;
        }
        LinearLayout b = Ui.vbox(this);
        b.setBackground(Ui.pressable(this, Ui.SURFACE, 0, 22));
        int p = Ui.dp(this, 18);
        b.setPadding(p, Ui.dp(this, 16), p, Ui.dp(this, 16));
        b.setClickable(true);
        b.setOnClickListener(v -> startActivity(new Intent(this, RadarActivity.class)));

        LinearLayout head = Ui.hbox(this);
        head.addView(Ui.text(this, "Radar", 22, Ui.TEXT, 500), Ui.weight(0));
        if (unread > 0) {
            TextView badge = Ui.text(this, unread + " chưa đọc", 13, Ui.ON_SIGNAL, 700);
            badge.setBackground(Ui.rounded(this, Ui.SIGNAL, 0, 14));
            badge.setPadding(Ui.dp(this, 10), Ui.dp(this, 4), Ui.dp(this, 10), Ui.dp(this, 4));
            head.addView(badge);
        }
        b.addView(head);

        if (top == null) {
            String s = items.isEmpty()
                    ? "Việc làm, CTF, sự kiện, khoá học và tin an ninh mạng, cập nhật mỗi giờ. Chạm để tải lần đầu."
                    : "Đọc hết rồi. Tin mới về mỗi giờ từ 7h đến 23h.";
            b.addView(Ui.text(this, s, 15, Ui.MUTED, 400), Ui.lp(-1, -2, Ui.dp(this, 6)));
        } else {
            if (urgent > 0) {
                b.addView(Ui.text(this, urgent + " tin gấp đang chờ", 14, Ui.BAD, 600), Ui.lp(-1, -2, Ui.dp(this, 4)));
            }
            b.addView(Ui.text(this, top.catLabel(), 13, top.catColor(), 600), Ui.lp(-1, -2, Ui.dp(this, 14)));
            TextView t = Ui.text(this, top.title, 17, Ui.TEXT, 500);
            t.setMaxLines(3);
            t.setEllipsize(android.text.TextUtils.TruncateAt.END);
            b.addView(t, Ui.lp(-1, -2, Ui.dp(this, 2)));
            b.addView(Ui.text(this, top.shortMeta(), 13, Ui.MUTED, 400), Ui.lp(-1, -2, Ui.dp(this, 4)));
        }
        b.addView(Ui.text(this, "Mở Radar", 15, Ui.SIGNAL, 600), Ui.lp(-1, -2, Ui.dp(this, 14)));
        return b;
    }

    /** Khối nền nổi cho nhóm nội dung có thao tác. */
    private LinearLayout block() {
        LinearLayout c = Ui.vbox(this);
        c.setBackground(Ui.rounded(this, Ui.SURFACE, 0, 22));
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
        row.setBackground(Ui.pressable(this, Ui.SURFACE, 0, 22));

        LinearLayout texts = Ui.vbox(this);
        TextView time = Ui.clock(this, a.timeLabel(), 44);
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
            root.post(this::render);
        });
        row.addView(sw, new LinearLayout.LayoutParams(-2, -2));

        row.setOnClickListener(v -> editAlarm(a));
        row.setOnLongClickListener(v -> {
            new AlertDialog.Builder(this)
                    .setTitle("Xoá báo thức " + a.timeLabel() + "?")
                    .setPositiveButton("Xoá", (d, w) -> {
                        AlarmScheduler.cancel(this, a.id);
                        AlarmStore.delete(this, a.id);
                        render();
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
            TextView d = Ui.text(this, names[i], 13, on ? (a.enabled ? Ui.SIGNAL : Ui.MUTED) : Ui.LINE, on ? 600 : 400);
            d.setGravity(Gravity.CENTER);
            d.setIncludeFontPadding(false);
            if (on) d.setBackground(Ui.rounded(this, a.enabled ? Ui.SIGNAL_BG : Ui.BG, 0, 8));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(this, 30), Ui.dp(this, 26));
            if (i > 0) lp.leftMargin = Ui.dp(this, 4);
            r.addView(d, lp);
        }
        return r;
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
                    AlarmStore.put(this, a);
                    AlarmScheduler.schedule(this, a);
                    Toast.makeText(this, "Reo sau " + untilLabel(a.nextTrigger(System.currentTimeMillis())),
                            Toast.LENGTH_LONG).show();
                    render();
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
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(t);
        Calendar today = Calendar.getInstance();
        int diff = c.get(Calendar.DAY_OF_YEAR) - today.get(Calendar.DAY_OF_YEAR);
        if (c.get(Calendar.YEAR) != today.get(Calendar.YEAR)) diff = diff < 0 ? 1 : diff; // qua năm mới
        if (diff == 0) return "hôm nay";
        if (diff == 1) return "ngày mai";
        String[] names = {"Chủ nhật", "thứ 2", "thứ 3", "thứ 4", "thứ 5", "thứ 6", "thứ 7"};
        return names[c.get(Calendar.DAY_OF_WEEK) - 1];
    }

    private void addCheck(LinearLayout parent, String label, boolean ok, Runnable fix) {
        LinearLayout row = Ui.hbox(this);
        row.setMinimumHeight(Ui.dp(this, 48));
        row.addView(Ui.text(this, label, 16, ok ? Ui.MUTED : Ui.TEXT, 400), Ui.weight(0));
        if (ok) {
            row.addView(Ui.text(this, "Đã bật", 14, Ui.GOOD, 500));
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
        Toast.makeText(this, "Không mở được, hãy vào Cài đặt → Ứng dụng → Cyber Alarm", Toast.LENGTH_LONG).show();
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
