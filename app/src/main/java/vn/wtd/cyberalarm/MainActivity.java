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
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(Ui.BG);
        // Android 15+ bắt vẽ tràn dưới thanh trạng thái: chừa chỗ cho thanh trạng thái và thanh điều hướng
        sv.setFitsSystemWindows(true);
        root = Ui.vbox(this);
        int pad = Ui.dp(this, 18);
        root.setPadding(pad, Ui.dp(this, 28), pad, Ui.dp(this, 40));
        sv.addView(root, new FrameLayout.LayoutParams(-1, -2));
        setContentView(sv);
        AlarmScheduler.scheduleAll(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
        if (System.currentTimeMillis() - DailyFetcher.lastFetch(this) > 30L * 60 * 1000) {
            new Thread(() -> {
                int n = DailyFetcher.fetch(getApplicationContext());
                if (n > 0) runOnUiThread(() -> {
                    if (!isFinishing()) render();
                });
            }).start();
        }
    }

    private void render() {
        root.removeAllViews();
        root.addView(Ui.text(this, "Cyber Alarm", 28, Ui.TEXT, true));
        root.addView(Ui.text(this, "Báo thức chỉ tắt khi bạn trả lời đúng " + AlarmActivity.NEED
                + " câu an ninh mạng liên tiếp.", 14, Ui.MUTED, false), Ui.lp(-1, -2, Ui.dp(this, 4)));

        // Báo thức tiếp theo
        long next = AlarmScheduler.nextAny(this);
        LinearLayout nextCard = card();
        nextCard.addView(Ui.text(this, "BÁO THỨC TIẾP THEO", 12, Ui.ACCENT, true));
        nextCard.addView(Ui.text(this, next < 0 ? "Chưa bật báo thức nào" : formatNext(next), 22, Ui.TEXT, true),
                Ui.lp(-1, -2, Ui.dp(this, 6)));
        root.addView(nextCard, Ui.lp(-1, -2, Ui.dp(this, 18)));

        // Danh sách báo thức
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(Ui.text(this, "Báo thức", 20, Ui.TEXT, true), new LinearLayout.LayoutParams(0, -2, 1f));
        Button add = Ui.button(this, "+ Thêm", Ui.ACCENT, 0, Ui.BG);
        add.setOnClickListener(v -> editAlarm(null));
        header.addView(add, new LinearLayout.LayoutParams(-2, -2));
        root.addView(header, Ui.lp(-1, -2, Ui.dp(this, 22)));

        List<Alarm> alarms = AlarmStore.load(this);
        if (alarms.isEmpty()) {
            root.addView(Ui.text(this, "Bấm \"+ Thêm\" để đặt báo thức đầu tiên.", 14, Ui.MUTED, false),
                    Ui.lp(-1, -2, Ui.dp(this, 10)));
        }
        for (Alarm a : alarms) root.addView(alarmRow(a), Ui.lp(-1, -2, Ui.dp(this, 10)));
        if (!alarms.isEmpty()) {
            root.addView(Ui.text(this, "Chạm để sửa · giữ lâu để xoá", 12, Ui.MUTED, false),
                    Ui.lp(-1, -2, Ui.dp(this, 6)));
        }

        Button test = Ui.button(this, "🔔 Thử báo thức sau 10 giây", Ui.CARD, Ui.ACCENT, Ui.TEXT);
        test.setOnClickListener(v -> {
            AlarmScheduler.testIn(this, 10);
            Toast.makeText(this, "Khoá màn hình đi, 10 giây nữa sẽ reo", Toast.LENGTH_LONG).show();
        });
        root.addView(test, Ui.lp(-1, -2, Ui.dp(this, 14)));

        // Cài đặt để chắc chắn reo
        root.addView(Ui.text(this, "Để báo thức chắc chắn reo", 20, Ui.TEXT, true), Ui.lp(-1, -2, Ui.dp(this, 26)));
        LinearLayout setup = card();
        addCheck(setup, "Thông báo", notifOk(), this::openNotif);
        addCheck(setup, "Báo thức đúng giờ", AlarmScheduler.canExact(this), this::openExact);
        addCheck(setup, "Hiện toàn màn hình", fsiOk(), this::openFsi);
        addCheck(setup, "Hiện trên ứng dụng khác", Settings.canDrawOverlays(this), this::openOverlay);
        addCheck(setup, "Không tối ưu pin", batteryOk(), this::openBattery);
        if (isXiaomi()) {
            setup.addView(Ui.text(this, "RIÊNG XIAOMI / REDMI / POCO", 12, Ui.WARN, true), Ui.lp(-1, -2, Ui.dp(this, 18)));
            addManual(setup, "Bật Tự khởi động", this::openMiuiAutostart);
            addManual(setup, "Quyền khác: Hiện trên màn hình khoá, Mở cửa sổ mới khi chạy nền", this::openMiuiPerms);
            setup.addView(Ui.text(this,
                    "• Tiết kiệm pin của app: chọn \"Không hạn chế\" (Cài đặt → Ứng dụng → Cyber Alarm).\n"
                            + "• Mở đa nhiệm, giữ thẻ Cyber Alarm → bấm biểu tượng ổ khoá để MIUI không tắt app.",
                    14, Ui.MUTED, false), Ui.lp(-1, -2, Ui.dp(this, 10)));
        }
        root.addView(setup, Ui.lp(-1, -2, Ui.dp(this, 10)));

        // Câu hỏi
        QuestionBank qb = new QuestionBank(this);
        LinearLayout qcard = card();
        qcard.addView(Ui.text(this, "CÂU HỎI", 12, Ui.ACCENT, true));
        long lf = DailyFetcher.lastFetch(this);
        String fetched = lf == 0 ? "chưa tải"
                : "cập nhật " + new SimpleDateFormat("HH:mm dd/MM", Locale.US).format(new Date(lf));
        qcard.addView(Ui.text(this, "📚 Kho có sẵn: " + qb.bankSize() + " câu\n🆕 Câu mới từ tin tức: "
                + qb.dailySize() + " (" + fetched + ")\n📕 Câu từng trả lời sai: " + qb.wrongCount(),
                15, Ui.TEXT, false), Ui.lp(-1, -2, Ui.dp(this, 6)));
        Button refresh = Ui.button(this, "Tải câu hỏi mới", Ui.CARD, Ui.BORDER, Ui.ACCENT);
        refresh.setOnClickListener(v -> {
            Toast.makeText(this, "Đang tải…", Toast.LENGTH_SHORT).show();
            new Thread(() -> {
                int n = DailyFetcher.fetch(getApplicationContext());
                runOnUiThread(() -> {
                    Toast.makeText(this, n > 0 ? "Đã có " + n + " câu mới" : "Chưa tải được, thử lại sau",
                            Toast.LENGTH_SHORT).show();
                    if (!isFinishing()) render();
                });
            }).start();
        });
        qcard.addView(refresh, Ui.lp(-1, -2, Ui.dp(this, 12)));
        root.addView(qcard, Ui.lp(-1, -2, Ui.dp(this, 18)));

        // Thành tích
        LinearLayout st = card();
        st.addView(Ui.text(this, "THÀNH TÍCH", 12, Ui.ACCENT, true));
        st.addView(Ui.text(this, StatsStore.summary(this), 15, Ui.TEXT, false), Ui.lp(-1, -2, Ui.dp(this, 6)));
        root.addView(st, Ui.lp(-1, -2, Ui.dp(this, 12)));

        root.addView(Ui.text(this, "Phiên bản " + versionName(), 12, Ui.MUTED, false), Ui.lp(-1, -2, Ui.dp(this, 18)));
    }

    private LinearLayout card() {
        LinearLayout c = Ui.vbox(this);
        int p = Ui.dp(this, 16);
        c.setPadding(p, p, p, p);
        c.setBackground(Ui.rounded(this, Ui.CARD, Ui.BORDER, 16));
        return c;
    }

    private View alarmRow(Alarm a) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        int p = Ui.dp(this, 16);
        row.setPadding(p, p, p, p);
        row.setBackground(Ui.rounded(this, Ui.CARD, a.enabled ? Ui.ACCENT : Ui.BORDER, 16));

        LinearLayout texts = Ui.vbox(this);
        texts.addView(Ui.text(this, a.timeLabel(), 32, a.enabled ? Ui.TEXT : Ui.MUTED, true));
        texts.addView(Ui.text(this, a.daysLabel(), 14, Ui.MUTED, false));
        row.addView(texts, new LinearLayout.LayoutParams(0, -2, 1f));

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
        return h + " giờ " + m + " phút";
    }

    private String formatNext(long t) {
        String[] names = {"Chủ nhật", "Thứ 2", "Thứ 3", "Thứ 4", "Thứ 5", "Thứ 6", "Thứ 7"};
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(t);
        String d = names[c.get(Calendar.DAY_OF_WEEK) - 1];
        return d + " " + new SimpleDateFormat("HH:mm", Locale.US).format(new Date(t)) + "\n(còn " + untilLabel(t) + ")";
    }

    private void addCheck(LinearLayout parent, String label, boolean ok, Runnable fix) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(Ui.text(this, (ok ? "✅  " : "⚠️  ") + label, 15, ok ? Ui.TEXT : Ui.WARN, false),
                new LinearLayout.LayoutParams(0, -2, 1f));
        if (!ok) {
            Button b = Ui.button(this, "Bật", Ui.WARN, 0, Ui.BG);
            b.setPadding(Ui.dp(this, 14), Ui.dp(this, 6), Ui.dp(this, 14), Ui.dp(this, 6));
            b.setOnClickListener(v -> fix.run());
            row.addView(b, new LinearLayout.LayoutParams(-2, -2));
        }
        parent.addView(row, Ui.lp(-1, -2, parent.getChildCount() == 0 ? 0 : Ui.dp(this, 8)));
    }

    private void addManual(LinearLayout parent, String label, Runnable open) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(Ui.text(this, "👉  " + label, 15, Ui.TEXT, false), new LinearLayout.LayoutParams(0, -2, 1f));
        Button b = Ui.button(this, "Mở", Ui.CARD, Ui.ACCENT, Ui.ACCENT);
        b.setPadding(Ui.dp(this, 14), Ui.dp(this, 6), Ui.dp(this, 14), Ui.dp(this, 6));
        b.setOnClickListener(v -> open.run());
        row.addView(b, new LinearLayout.LayoutParams(-2, -2));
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
