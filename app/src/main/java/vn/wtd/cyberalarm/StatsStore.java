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

    public static void recordMissed(Context c) {
        SharedPreferences sp = p(c);
        sp.edit().putInt("missed", sp.getInt("missed", 0) + 1).putInt("dayStreak", 0).apply();
    }

    public static String summary(Context c) {
        SharedPreferences sp = p(c);
        int wakes = sp.getInt("wakes", 0);
        if (wakes == 0) return "Chưa có lần dậy nào. Bấm \"Thử báo thức\" để làm quen trước.";
        int answered = sp.getInt("answered", 0);
        int correct = sp.getInt("correct", 0);
        int pct = answered == 0 ? 0 : Math.round(100f * correct / answered);
        return "🔥 Chuỗi " + sp.getInt("dayStreak", 0) + " ngày (kỷ lục " + sp.getInt("bestStreak", 0) + ")"
                + "\n✅ " + wakes + " lần dậy · đúng " + pct + "% (" + correct + "/" + answered + " câu)"
                + "\n⏱ Lần gần nhất tỉnh sau " + formatDur(sp.getLong("lastSeconds", 0))
                + (sp.getInt("missed", 0) > 0 ? "\n😴 Ngủ quên: " + sp.getInt("missed", 0) + " lần" : "");
    }

    static String formatDur(long s) {
        if (s < 60) return s + " giây";
        return (s / 60) + " phút " + (s % 60) + " giây";
    }
}
