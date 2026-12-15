package vn.wtd.cyberalarm;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

/** Đặt/huỷ báo thức với AlarmManager.setAlarmClock (loại chính xác nhất, không bị Doze trì hoãn). */
public final class AlarmScheduler {
    public static final String EXTRA_ALARM_ID = "alarm_id";
    public static final int TEST_ALARM_ID = 999999;

    private AlarmScheduler() { }

    public static boolean canExact(Context ctx) {
        if (Build.VERSION.SDK_INT < 31) return true;
        AlarmManager am = ctx.getSystemService(AlarmManager.class);
        return am != null && am.canScheduleExactAlarms();
    }

    private static PendingIntent firePi(Context ctx, int id) {
        Intent i = new Intent(ctx, AlarmReceiver.class);
        i.setAction("vn.wtd.cyberalarm.FIRE");
        i.putExtra(EXTRA_ALARM_ID, id);
        return PendingIntent.getBroadcast(ctx, id, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static PendingIntent showPi(Context ctx) {
        Intent i = new Intent(ctx, MainActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return PendingIntent.getActivity(ctx, 0, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    public static void scheduleAt(Context ctx, int id, long triggerAt) {
        AlarmManager am = ctx.getSystemService(AlarmManager.class);
        if (am == null) return;
        PendingIntent pi = firePi(ctx, id);
        try {
            if (canExact(ctx)) {
                am.setAlarmClock(new AlarmManager.AlarmClockInfo(triggerAt, showPi(ctx)), pi);
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi);
            }
        } catch (SecurityException e) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi);
        }
    }

    public static void schedule(Context ctx, Alarm a) {
        cancel(ctx, a.id);
        if (!a.enabled) return;
        scheduleAt(ctx, a.id, a.nextTrigger(System.currentTimeMillis()));
    }

    public static void cancel(Context ctx, int id) {
        AlarmManager am = ctx.getSystemService(AlarmManager.class);
        if (am != null) am.cancel(firePi(ctx, id));
    }

    public static void scheduleAll(Context ctx) {
        for (Alarm a : AlarmStore.load(ctx)) schedule(ctx, a);
        FetchJobService.ensureScheduled(ctx);
        RadarNotifier.scheduleMorningCheck(ctx);
        CyberWidget.refresh(ctx);
    }

    /** Thời điểm báo thức gần nhất đang bật, hoặc -1 nếu không có. */
    public static long nextAny(Context ctx) {
        long now = System.currentTimeMillis();
        long best = Long.MAX_VALUE;
        for (Alarm a : AlarmStore.load(ctx)) {
            if (!a.enabled) continue;
            best = Math.min(best, a.nextTrigger(now));
        }
        return best == Long.MAX_VALUE ? -1 : best;
    }

    public static void testIn(Context ctx, int seconds) {
        scheduleAt(ctx, TEST_ALARM_ID, System.currentTimeMillis() + seconds * 1000L);
    }
}
