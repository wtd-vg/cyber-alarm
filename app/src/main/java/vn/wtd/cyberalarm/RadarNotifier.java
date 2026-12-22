package vn.wtd.cyberalarm;

import android.Manifest;
import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Set;

/**
 * Thông báo của Radar, tách khỏi kênh báo thức:
 * - Kênh "Radar gấp": mỗi lần tải chỉ một thông báo, gộp mọi tin gấp mới; mỗi tin chỉ báo một lần.
 * - Giờ yên lặng 23h–7h: không kêu, tin gấp được gom vào bản tin sáng sau khi tắt báo thức.
 * - Kênh "Nhắc hạn chót": 8h sáng, nhắc tin đã lưu có hạn chót vào ngày mai.
 */
final class RadarNotifier {
    static final String CH_URGENT = "radar_urgent";
    static final String CH_DEADLINE = "radar_deadline";
    static final String ACTION_MORNING = "vn.wtd.cyberalarm.RADAR_MORNING";
    private static final int NOTIF_URGENT = 7001;
    private static final int NOTIF_DEADLINE = 7002;

    private RadarNotifier() { }

    static void ensureChannels(Context ctx) {
        NotificationManager nm = ctx.getSystemService(NotificationManager.class);
        if (nm == null) return;
        if (nm.getNotificationChannel(CH_URGENT) == null) {
            NotificationChannel ch = new NotificationChannel(CH_URGENT, "Radar gấp", NotificationManager.IMPORTANCE_HIGH);
            ch.setDescription("Việc làm hợp với bạn vừa đăng, hạn chót sắp hết, lỗ hổng đang bị khai thác");
            nm.createNotificationChannel(ch);
        }
        if (nm.getNotificationChannel(CH_DEADLINE) == null) {
            NotificationChannel ch = new NotificationChannel(CH_DEADLINE, "Nhắc hạn chót", NotificationManager.IMPORTANCE_DEFAULT);
            ch.setDescription("Tin đã lưu sắp hết hạn, nhắc lúc 8h sáng hôm trước");
            nm.createNotificationChannel(ch);
        }
    }

    static boolean quietHours() {
        int h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        return h >= 23 || h < 7;
    }

    private static boolean canPost(Context ctx) {
        return Build.VERSION.SDK_INT < 33
                || ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
    }

    /** Gọi sau mỗi lần tải feed. */
    static void onFeed(Context ctx, List<RadarItem> items) {
        Set<String> notified = RadarStore.set(ctx, "notified");
        List<RadarItem> fresh = new ArrayList<>();
        for (RadarItem it : items) {
            if (it.isHot() && !notified.contains(it.id) && RadarStore.matchesJobPrefs(ctx, it)) fresh.add(it);
        }
        if (fresh.isEmpty()) return;
        // Đánh dấu đã xử lý trước: giờ yên lặng hay tắt thông báo thì tin vẫn vào bản tin sáng, không báo bù
        for (RadarItem it : fresh) notified.add(it.id);
        RadarStore.prefs(ctx).edit().putStringSet("notified", notified).apply();
        if (!RadarStore.setting(ctx, "notify") || quietHours() || !canPost(ctx)) return;
        post(ctx, fresh, false);
    }

    /** Thông báo thử với tin gấp đầu bảng (nút trong màn Radar). Trả về false nếu chưa có tin hoặc chưa có quyền. */
    static boolean test(Context ctx) {
        List<RadarItem> items = RadarStore.load(ctx);
        if (items.isEmpty() || !canPost(ctx)) return false;
        List<RadarItem> one = new ArrayList<>();
        one.add(items.get(0));
        post(ctx, one, true);
        return true;
    }

    private static void post(Context ctx, List<RadarItem> fresh, boolean test) {
        ensureChannels(ctx);
        NotificationManager nm = ctx.getSystemService(NotificationManager.class);
        if (nm == null) return;
        RadarItem top = fresh.get(0);
        Intent open = new Intent(ctx, RadarActivity.class).putExtra(RadarActivity.EXTRA_FOCUS, top.id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent content = PendingIntent.getActivity(ctx, 1, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = new Notification.Builder(ctx, CH_URGENT)
                .setSmallIcon(R.drawable.ic_radar)
                .setColor(Ui.SIGNAL)
                .setAutoCancel(true)
                .setContentIntent(content)
                .setCategory(Notification.CATEGORY_RECOMMENDATION);
        if (fresh.size() == 1) {
            String text = top.summary != null ? top.summary : top.shortMeta();
            b.setContentTitle((test ? "Thử thông báo: " : "") + top.title)
                    .setContentText(top.shortMeta())
                    .setStyle(new Notification.BigTextStyle().bigText(text + "\n" + top.shortMeta()));
            if (top.url != null) {
                PendingIntent view = PendingIntent.getActivity(ctx, 2,
                        new Intent(Intent.ACTION_VIEW, Uri.parse(top.url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                b.addAction(new Notification.Action.Builder(null, "Mở bài gốc", view).build());
            }
        } else {
            Notification.InboxStyle inbox = new Notification.InboxStyle();
            for (int i = 0; i < Math.min(5, fresh.size()); i++) inbox.addLine(fresh.get(i).title);
            if (fresh.size() > 5) inbox.setSummaryText("và " + (fresh.size() - 5) + " tin khác");
            b.setContentTitle(fresh.size() + " tin gấp mới trên Radar")
                    .setContentText(top.title)
                    .setStyle(inbox);
        }
        nm.notify(NOTIF_URGENT, b.build());
    }

    // ---------- Nhắc hạn chót lúc 8h ----------

    /** Đặt lần kiểm tra 8h sáng kế tiếp (không cần quyền báo thức chính xác, lệch vài phút không sao). */
    static void scheduleMorningCheck(Context ctx) {
        AlarmManager am = ctx.getSystemService(AlarmManager.class);
        if (am == null) return;
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, 8);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        if (cal.getTimeInMillis() <= System.currentTimeMillis()) cal.add(Calendar.DAY_OF_YEAR, 1);
        PendingIntent pi = PendingIntent.getBroadcast(ctx, 3,
                new Intent(ctx, RadarReceiver.class).setAction(ACTION_MORNING),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.getTimeInMillis(), pi);
    }

    /** 8h sáng: nhắc các tin đã lưu có hạn chót vào ngày mai. */
    static void remindDeadlines(Context ctx) {
        if (!canPost(ctx)) return;
        Set<String> saved = RadarStore.set(ctx, "saved");
        if (saved.isEmpty()) return;
        List<RadarItem> due = new ArrayList<>();
        for (RadarItem it : RadarStore.load(ctx)) {
            if (saved.contains(it.id) && RadarItem.daysUntil(it.deadline) == 1) due.add(it);
        }
        if (due.isEmpty()) return;
        ensureChannels(ctx);
        NotificationManager nm = ctx.getSystemService(NotificationManager.class);
        if (nm == null) return;
        RadarItem top = due.get(0);
        PendingIntent content = PendingIntent.getActivity(ctx, 4,
                new Intent(ctx, RadarActivity.class).putExtra(RadarActivity.EXTRA_FOCUS, top.id)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = new Notification.Builder(ctx, CH_DEADLINE)
                .setSmallIcon(R.drawable.ic_radar)
                .setColor(Ui.SIGNAL)
                .setAutoCancel(true)
                .setContentIntent(content);
        if (due.size() == 1) {
            b.setContentTitle("Mai hết hạn: " + top.title).setContentText(top.shortMeta());
        } else {
            Notification.InboxStyle inbox = new Notification.InboxStyle();
            for (RadarItem it : due) inbox.addLine(it.title);
            b.setContentTitle(due.size() + " tin đã lưu hết hạn vào ngày mai").setContentText(top.title).setStyle(inbox);
        }
        nm.notify(NOTIF_DEADLINE, b.build());
    }
}
