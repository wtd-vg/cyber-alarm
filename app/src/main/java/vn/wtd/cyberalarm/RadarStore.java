package vn.wtd.cyberalarm;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Bản feed Radar đã lưu trên máy, cùng trạng thái của người dùng: đã đọc, đã lưu, đã báo, lần đầu thấy,
 * và cài đặt thông báo. Mất mạng hay feed mới bị hỏng thì app vẫn dùng bản đã lưu.
 */
final class RadarStore {
    static final String FEED_FILE = "radar_feed.json";
    static final String IMG_DIR = "radar_img";

    private RadarStore() { }

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("radar", Context.MODE_PRIVATE);
    }

    private static SharedPreferences seen(Context c) {
        return c.getSharedPreferences("radar_seen", Context.MODE_PRIVATE);
    }

    // ---------- Feed ----------

    /** Đọc JSON feed, thêm tin hợp lệ vào out (đã sắp urgent → score → mới nhất). Trả về số tin. */
    static int parse(String json, List<RadarItem> out) throws Exception {
        JSONObject root = new JSONObject(json);
        JSONArray arr = root.getJSONArray("items");
        Set<String> ids = new HashSet<>();
        int n = 0;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            RadarItem it = RadarItem.from(o);
            if (it == null || !ids.add(it.id)) continue;
            out.add(it);
            n++;
        }
        sort(out);
        return n;
    }

    static void sort(List<RadarItem> list) {
        Collections.sort(list, (a, b) -> {
            if (a.urgent != b.urgent) return a.urgent ? -1 : 1;
            if (a.score != b.score) return b.score - a.score;
            String pa = a.published == null ? "" : a.published;
            String pb = b.published == null ? "" : b.published;
            return pb.compareTo(pa);
        });
    }

    static List<RadarItem> load(Context c) {
        List<RadarItem> out = new ArrayList<>();
        File f = new File(c.getFilesDir(), FEED_FILE);
        if (!f.exists()) return out;
        try (InputStream in = new FileInputStream(f)) {
            parse(new String(QuestionBank.readAll(in), StandardCharsets.UTF_8), out);
        } catch (Exception e) {
            out.clear();
        }
        return out;
    }

    static long lastFetch(Context c) {
        return prefs(c).getLong("lastFetch", 0);
    }

    static long lastError(Context c) {
        return prefs(c).getLong("lastError", 0);
    }

    // ---------- Đã đọc / đã lưu ----------

    static Set<String> set(Context c, String key) {
        return new HashSet<>(prefs(c).getStringSet(key, Collections.emptySet()));
    }

    static boolean isRead(Context c, String id) {
        return set(c, "read").contains(id);
    }

    static boolean isSaved(Context c, String id) {
        return set(c, "saved").contains(id);
    }

    static void setRead(Context c, String id, boolean read) {
        Set<String> s = set(c, "read");
        if (read) s.add(id);
        else s.remove(id);
        prefs(c).edit().putStringSet("read", s).apply();
    }

    static void markAllRead(Context c, List<RadarItem> items) {
        Set<String> s = set(c, "read");
        for (RadarItem it : items) s.add(it.id);
        prefs(c).edit().putStringSet("read", s).apply();
    }

    /** Đổi trạng thái lưu, trả về trạng thái mới. */
    static boolean toggleSaved(Context c, String id) {
        Set<String> s = set(c, "saved");
        boolean now = !s.remove(id);
        if (now) s.add(id);
        prefs(c).edit().putStringSet("saved", s).apply();
        return now;
    }

    static int unreadCount(Context c, List<RadarItem> items) {
        Set<String> read = set(c, "read");
        int n = 0;
        for (RadarItem it : items) if (!read.contains(it.id)) n++;
        return n;
    }

    /** Ghi thời điểm lần đầu thấy mỗi tin, trả về các tin mới thấy lần này. Dọn id không còn trong feed. */
    static List<RadarItem> recordSeen(Context c, List<RadarItem> items) {
        SharedPreferences sp = seen(c);
        SharedPreferences.Editor ed = sp.edit();
        long now = System.currentTimeMillis();
        List<RadarItem> fresh = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        for (RadarItem it : items) {
            ids.add(it.id);
            if (!sp.contains(it.id)) {
                ed.putLong(it.id, now);
                fresh.add(it);
            }
        }
        for (Map.Entry<String, ?> e : sp.getAll().entrySet()) {
            if (!ids.contains(e.getKey())) ed.remove(e.getKey());
        }
        ed.apply();
        // Giữ danh sách đã đọc/đã báo gọn theo feed hiện tại (đã lưu thì giữ nguyên)
        for (String key : new String[]{"read", "notified"}) {
            Set<String> s = set(c, key);
            if (s.retainAll(ids)) prefs(c).edit().putStringSet(key, s).apply();
        }
        return fresh;
    }

    static long firstSeen(Context c, String id) {
        return seen(c).getLong(id, 0);
    }

    // ---------- Cài đặt thông báo ----------

    static boolean setting(Context c, String key) {
        boolean def = !"loc_other".equals(key);
        return prefs(c).getBoolean(key, def);
    }

    static void setSetting(Context c, String key, boolean v) {
        prefs(c).edit().putBoolean(key, v).apply();
    }

    /** Vùng địa điểm của tin tuyển dụng: north (Hà Nội, miền Bắc), remote (từ xa, nước ngoài) hoặc other. */
    static String locBucket(RadarItem it) {
        String l = LessonBank.normalize(it.location == null ? "" : it.location);
        if (l.contains("remote") || l.contains("tu xa") || l.contains("online")) return "remote";
        if ("intl".equals(it.region)) return "remote";
        if (l.isEmpty()) return "north";
        String[] north = {"ha noi", "hanoi", "mien bac", "bac ninh", "hai phong", "hai duong", "hung yen", "thai nguyen",
                "vinh phuc", "quang ninh", "nam dinh", "ha nam", "bac giang", "phu tho", "thai binh", "ninh binh"};
        for (String n : north) if (l.contains(n)) return "north";
        return "other";
    }

    /** Tin tuyển dụng có khớp cấp độ và địa điểm người dùng muốn nhận báo không. Tin khác luôn khớp. */
    static boolean matchesJobPrefs(Context c, RadarItem it) {
        if (!"job".equals(it.cat)) return true;
        if (it.level != null && !setting(c, "lv_" + it.level)) return false;
        return setting(c, "loc_" + locBucket(it));
    }

    // ---------- Bản tin sáng ----------

    /** Tối đa 5 tin quan trọng nhất kể từ 18h tối qua (theo lúc app thấy tin hoặc ngày đăng). */
    static List<RadarItem> briefTop(Context c, List<RadarItem> all) {
        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.DAY_OF_YEAR, -1);
        cal.set(Calendar.HOUR_OF_DAY, 18);
        cal.set(Calendar.MINUTE, 0);
        long since = cal.getTimeInMillis();
        String yday = LocalDate.now().minusDays(1).toString();
        List<RadarItem> out = new ArrayList<>();
        for (RadarItem it : all) {
            if (!matchesJobPrefs(c, it)) continue;
            boolean recent = firstSeen(c, it.id) >= since || (it.published != null && it.published.compareTo(yday) >= 0);
            if (recent) out.add(it);
            if (out.size() == 5) break;
        }
        return out;
    }

    /** Các tin có hạn chót trong 3 ngày tới, tin đã lưu lên trước, rồi theo hạn gần nhất. */
    static List<RadarItem> briefDeadlines(Context c, List<RadarItem> all, List<RadarItem> exclude) {
        Set<String> saved = set(c, "saved");
        Set<String> skip = new HashSet<>();
        for (RadarItem it : exclude) skip.add(it.id);
        List<RadarItem> out = new ArrayList<>();
        for (RadarItem it : all) {
            long d = RadarItem.daysUntil(it.deadline);
            if (d != RadarItem.NONE && d >= 0 && d <= 3 && !skip.contains(it.id) && matchesJobPrefs(c, it)) out.add(it);
        }
        Collections.sort(out, (a, b) -> {
            boolean sa = saved.contains(a.id), sb = saved.contains(b.id);
            if (sa != sb) return sa ? -1 : 1;
            return a.deadline.compareTo(b.deadline);
        });
        return out.size() > 4 ? new ArrayList<>(out.subList(0, 4)) : out;
    }

    static File imageFile(Context c, String id) {
        return new File(new File(c.getFilesDir(), IMG_DIR), id + ".jpg");
    }
}
