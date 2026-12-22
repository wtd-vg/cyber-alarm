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
    static final String ACTION_RESCUE = "vn.wtd.cyberalarm.RESCUE";
    private static final int RESCUE_CODE = 999998;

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

    private static PendingIntent rescuePi(Context ctx, int alarmId) {
        Intent i = new Intent(ctx, AlarmReceiver.class).setAction(ACTION_RESCUE).putExtra(EXTRA_ALARM_ID, alarmId);
        return PendingIntent.getBroadcast(ctx, RESCUE_CODE, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    /** Chuông cứu hộ: lần reo đang dở mà app bị tắt ngang thì reo lại sau từng này mili giây. */
    static void rescueIn(Context ctx, int alarmId, long ms) {
        AlarmManager am = ctx.getSystemService(AlarmManager.class);
        if (am == null) return;
        long at = System.currentTimeMillis() + ms;
        try {
            if (canExact(ctx)) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, rescuePi(ctx, alarmId));
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, rescuePi(ctx, alarmId));
        } catch (SecurityException e) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, rescuePi(ctx, alarmId));
        }
    }

    static void cancelRescue(Context ctx) {
        AlarmManager am = ctx.getSystemService(AlarmManager.class);
        if (am != null) am.cancel(rescuePi(ctx, -1));
    }

    /** Báo thức sẽ reo sớm nhất, hoặc null. */
    static Alarm nextAlarm(Context ctx) {
        long now = System.currentTimeMillis();
        Alarm best = null;
        for (Alarm a : AlarmStore.load(ctx)) {
            if (a.enabled && (best == null || a.nextTrigger(now) < best.nextTrigger(now))) best = a;
        }
        return best;
    }

    /** Bỏ qua đúng một lần reo sắp tới của báo thức lặp lại (nghỉ lễ), các ngày sau vẫn reo như thường. */
    static void skipNext(Context ctx, Alarm a) {
        a.skipUntil = a.nextTrigger(System.currentTimeMillis());
        AlarmStore.put(ctx, a);
        StatsStore.setSkipped(ctx, a.skipUntil, true);
        schedule(ctx, a);
    }

    static void undoSkip(Context ctx, Alarm a) {
        StatsStore.setSkipped(ctx, a.skipUntil, false);
        a.skipUntil = 0;
        AlarmStore.put(ctx, a);
        schedule(ctx, a);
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
