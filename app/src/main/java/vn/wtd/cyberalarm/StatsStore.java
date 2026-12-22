package vn.wtd.cyberalarm;

import android.content.Context;
import android.content.SharedPreferences;

import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/** Thống kê: chuỗi ngày dậy đúng giờ, tỉ lệ trả lời đúng. */
public final class StatsStore {
    private StatsStore() { }

    private static SharedPreferences p(Context c) {
        return c.getSharedPreferences("stats", Context.MODE_PRIVATE);
    }

    private static String day(long t) {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date(t));
    }

    public static void recordWake(Context c, long seconds, int answered, int correct) {
        SharedPreferences sp = p(c);
        String today = day(System.currentTimeMillis());
        String last = sp.getString("lastWakeDay", "");
        int streak = sp.getInt("dayStreak", 0);
        if (!today.equals(last)) {
            streak = unbroken(c, last) ? streak + 1 : 1;
        }
        sp.edit()
                .putString("lastWakeDay", today)
                .putInt("dayStreak", streak)
                .putInt("bestStreak", Math.max(streak, sp.getInt("bestStreak", 0)))
                .putInt("wakes", sp.getInt("wakes", 0) + 1)
                .putInt("answered", sp.getInt("answered", 0) + answered)
                .putInt("correct", sp.getInt("correct", 0) + correct)
                .putLong("lastSeconds", seconds)
                .apply();
    }

    /** Đánh dấu một ngày người dùng chủ động bỏ qua báo thức (nghỉ lễ), để không làm đứt chuỗi. */
    static void setSkipped(Context c, long trigger, boolean on) {
        Set<String> s = new HashSet<>(p(c).getStringSet("skipped", Collections.emptySet()));
        if (on) s.add(day(trigger));
        else s.remove(day(trigger));
        p(c).edit().putStringSet("skipped", s).apply();
    }

    /**
     * Từ lần dậy gần nhất tới hôm nay có bỏ lỡ buổi nào không. Ngày không đặt báo thức (cuối tuần, chẳng hạn)
     * và ngày chủ động bỏ qua thì không tính là lỡ.
     */
    private static boolean unbroken(Context c, String last) {
        LocalDate from;
        try {
            from = LocalDate.parse(last);
        } catch (Exception e) {
            return false;
        }
        LocalDate today = LocalDate.now();
        if (from.isAfter(today) || from.plusDays(21).isBefore(today)) return false;
        int mask = 0;
        for (Alarm a : AlarmStore.load(c)) if (a.enabled) mask |= a.days;
        if (mask == 0) return !from.plusDays(1).isBefore(today);
        Set<String> skipped = p(c).getStringSet("skipped", Collections.emptySet());
        for (LocalDate d = from.plusDays(1); d.isBefore(today); d = d.plusDays(1)) {
            boolean had = (mask & (1 << (d.getDayOfWeek().getValue() - 1))) != 0;
            if (had && !skipped.contains(d.toString())) return false;
        }
        return true;
    }

    /** Chuỗi ngày dậy đúng giờ còn hiệu lực: từ lần dậy gần nhất tới nay chưa lỡ buổi nào. */
    public static int currentStreak(Context c) {
        SharedPreferences sp = p(c);
        return unbroken(c, sp.getString("lastWakeDay", "")) ? sp.getInt("dayStreak", 0) : 0;
    }

    public static void recordMissed(Context c) {
        SharedPreferences sp = p(c);
        sp.edit().putInt("missed", sp.getInt("missed", 0) + 1).putInt("dayStreak", 0).apply();
    }

    public static String summary(Context c) {
        SharedPreferences sp = p(c);
        int wakes = sp.getInt("wakes", 0);
        if (wakes == 0) return "Chưa có buổi sáng nào. Lần thử báo thức không được tính.";
        int answered = sp.getInt("answered", 0);
        int correct = sp.getInt("correct", 0);
        int pct = answered == 0 ? 0 : Math.round(100f * correct / answered);
        int missed = sp.getInt("missed", 0);
        return "Dậy đúng giờ " + currentStreak(c) + " buổi liền, kỷ lục " + sp.getInt("bestStreak", 0) + " buổi."
                + "\n" + wakes + " buổi sáng, đúng ngay lần đầu " + correct + " trên " + answered + " câu (" + pct + "%)."
                + "\nSáng gần nhất tỉnh sau " + formatDur(sp.getLong("lastSeconds", 0)) + "."
                + (missed > 0 ? "\nNgủ quên " + missed + " lần." : "");
    }

    static String formatDur(long s) {
        if (s < 60) return s + " giây";
        return (s / 60) + " phút " + (s % 60) + " giây";
    }
}
