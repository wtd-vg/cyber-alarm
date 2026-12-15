package vn.wtd.cyberalarm;

import android.content.Context;
import android.content.SharedPreferences;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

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
        Calendar y = Calendar.getInstance();
        y.add(Calendar.DAY_OF_YEAR, -1);
        String yesterday = day(y.getTimeInMillis());
        String last = sp.getString("lastWakeDay", "");
        int streak = sp.getInt("dayStreak", 0);
        if (!today.equals(last)) {
            streak = yesterday.equals(last) ? streak + 1 : 1;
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

    /** Chuỗi ngày dậy đúng giờ còn hiệu lực: lần dậy gần nhất là hôm nay hoặc hôm qua. */
    public static int currentStreak(Context c) {
        SharedPreferences sp = p(c);
        String last = sp.getString("lastWakeDay", "");
        Calendar y = Calendar.getInstance();
        y.add(Calendar.DAY_OF_YEAR, -1);
        boolean alive = last.equals(day(System.currentTimeMillis())) || last.equals(day(y.getTimeInMillis()));
        return alive ? sp.getInt("dayStreak", 0) : 0;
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
        return "Dậy đúng giờ " + sp.getInt("dayStreak", 0) + " ngày liền, kỷ lục " + sp.getInt("bestStreak", 0) + " ngày."
                + "\n" + wakes + " buổi sáng, đúng ngay lần đầu " + correct + " trên " + answered + " câu (" + pct + "%)."
                + "\nSáng gần nhất tỉnh sau " + formatDur(sp.getLong("lastSeconds", 0)) + "."
                + (missed > 0 ? "\nNgủ quên " + missed + " lần." : "");
    }

    static String formatDur(long s) {
        if (s < 60) return s + " giây";
        return (s / 60) + " phút " + (s % 60) + " giây";
    }
}
