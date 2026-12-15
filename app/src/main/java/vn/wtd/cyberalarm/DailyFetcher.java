package vn.wtd.cyberalarm;

import android.content.Context;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;

/** Tải bài học mới (Claude soạn mỗi đêm từ tin trong ngày) từ repo GitHub về máy. */
public final class DailyFetcher {
    public static final String URL_DAILY =
            "https://raw.githubusercontent.com/wtd-vg/cyber-alarm/main/questions/lessons.json";

    private DailyFetcher() { }

    /** Chạy trên luồng nền. Trả về số bài tải được, hoặc -1 nếu lỗi (giữ nguyên bản đã lưu). */
    public static synchronized int fetch(Context ctx) {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(URL_DAILY + "?t=" + System.currentTimeMillis()).openConnection();
            c.setConnectTimeout(8000);
            c.setReadTimeout(10000);
            c.setRequestProperty("Cache-Control", "no-cache");
            if (c.getResponseCode() != 200) return -1;
            byte[] data;
            try (InputStream in = c.getInputStream()) {
                data = QuestionBank.readAll(in);
            }
            int n = LessonBank.parse(new String(data, StandardCharsets.UTF_8), new ArrayList<>(), true);
            if (n <= 0) return -1;
            File tmp = new File(ctx.getFilesDir(), LessonBank.DAILY_FILE + ".tmp");
            try (FileOutputStream out = new FileOutputStream(tmp)) {
                out.write(data);
            }
            File dst = new File(ctx.getFilesDir(), LessonBank.DAILY_FILE);
            if (!tmp.renameTo(dst)) return -1;
            ctx.getSharedPreferences("fetch", Context.MODE_PRIVATE).edit()
                    .putLong("last", System.currentTimeMillis())
                    .putInt("count", n)
                    .apply();
            return n;
        } catch (Exception e) {
            return -1;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    public static long lastFetch(Context ctx) {
        return ctx.getSharedPreferences("fetch", Context.MODE_PRIVATE).getLong("last", 0);
    }
}
