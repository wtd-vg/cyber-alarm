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
import java.time.OffsetDateTime;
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
            boolean ha = a.isHot(), hb = b.isHot();
            if (ha != hb) return ha ? -1 : 1;
            int ra = a.rank(), rb = b.rank();
            if (ra != rb) return rb - ra;
            String pa = a.published == null ? "" : a.published;
            String pb = b.published == null ? "" : b.published;
            return pb.compareTo(pa);
        });
    }

    // Feed đã đọc sẵn: màn chính, widget và thông báo hỏi liên tục, đọc lại file mỗi lần thì vuốt bị khựng
    private static List<RadarItem> cache;
    private static String cacheKey;
    private static long cacheUpdated;

    /** Dấu nhận biết bản feed trên máy (đổi khi tải bản mới hoặc sang ngày mới). */
    static String stamp(Context c) {
        File f = new File(c.getFilesDir(), FEED_FILE), m = new File(c.getFilesDir(), KEPT_FILE);
        return f.lastModified() + ":" + f.length() + ":" + m.lastModified() + ":" + m.length() + ":" + LocalDate.now();
    }

    static synchronized List<RadarItem> load(Context c) {
        String key = stamp(c);
        if (cache == null || !key.equals(cacheKey)) {
            List<RadarItem> out = new ArrayList<>();
            long updated = 0;
            File f = new File(c.getFilesDir(), FEED_FILE);
            if (f.exists()) {
                try (InputStream in = new FileInputStream(f)) {
                    String json = new String(QuestionBank.readAll(in), StandardCharsets.UTF_8);
                    parse(json, out);
                    updated = OffsetDateTime.parse(new JSONObject(json).optString("updated")).toInstant().toEpochMilli();
                } catch (Exception e) {
                    if (out.isEmpty()) updated = 0;
                }
            }
            // Tin đã lưu có bản riêng trên máy: tin rời feed, hay bài tự chia sẻ vào, thì lấy từ đây
            Set<String> inFeed = new HashSet<>();
            for (RadarItem it : out) inFeed.add(it.id);
            for (RadarItem it : readKept(c)) if (!inFeed.contains(it.id)) out.add(it);
            sort(out);
            cache = out;
            cacheKey = key;
            cacheUpdated = updated;
        }
        return new ArrayList<>(cache);
    }

    // ---------- Tin đã lưu: bản riêng trên máy ----------

    static final String KEPT_FILE = "radar_kept.json";
    private static final int MAX_KEPT = 200;

    private static List<RadarItem> readKept(Context c) {
        List<RadarItem> out = new ArrayList<>();
        File f = new File(c.getFilesDir(), KEPT_FILE);
        if (!f.exists()) return out;
        try (InputStream in = new FileInputStream(f)) {
            JSONArray arr = new JSONArray(new String(QuestionBank.readAll(in), StandardCharsets.UTF_8));
            for (int i = 0; i < arr.length(); i++) {
                RadarItem it = RadarItem.fromMine(arr.getJSONObject(i));
                if (it != null) out.add(it);
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    /** Ghi ra file tạm rồi đổi tên, để mất điện giữa chừng không làm mất các bài đã lưu. */
    private static boolean writeKept(Context c, List<RadarItem> items) {
        File tmp = new File(c.getFilesDir(), KEPT_FILE + ".tmp");
        try (java.io.FileOutputStream out = new java.io.FileOutputStream(tmp)) {
            JSONArray arr = new JSONArray();
            for (int i = 0; i < Math.min(MAX_KEPT, items.size()); i++) arr.put(items.get(i).toJson());
            out.write(arr.toString().getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            return false;
        }
        boolean ok = tmp.renameTo(new File(c.getFilesDir(), KEPT_FILE));
        cacheKey = null;
        return ok;
    }

    /** Lưu một tin (cùng id thì thay bản cũ). Bài tự chia sẻ vào thì tính luôn là đã đọc. */
    static synchronized boolean keep(Context c, RadarItem it) {
        List<RadarItem> all = readKept(c);
        for (int i = all.size() - 1; i >= 0; i--) if (all.get(i).id.equals(it.id)) all.remove(i);
        all.add(0, it);
        if (!writeKept(c, all)) return false;
        Set<String> s = set(c, "saved");
        s.add(it.id);
        prefs(c).edit().putStringSet("saved", s).apply();
        if (it.mine) setRead(c, it.id, true);
        return true;
    }

    /** Tin đã lưu từ các bản app cũ chưa có bản riêng: chép lại trong lúc nó còn nằm trong feed. */
    static synchronized void backfillKept(Context c, List<RadarItem> feed) {
        Set<String> saved = set(c, "saved");
        if (saved.isEmpty()) return;
        List<RadarItem> all = readKept(c);
        Set<String> have = new HashSet<>();
        for (RadarItem it : all) have.add(it.id);
        boolean changed = false;
        for (RadarItem it : feed) {
            if (saved.contains(it.id) && have.add(it.id)) {
                all.add(it);
                changed = true;
            }
        }
        if (changed) writeKept(c, all);
    }

    /** Bấm Lưu trên thẻ, trả về trạng thái mới. Bài tự chia sẻ mà bỏ lưu là xoá khỏi máy, bấm lại ngay thì lấy lại được. */
    static synchronized boolean toggleSaved(Context c, RadarItem it) {
        if (!isSaved(c, it.id)) return keep(c, it);
        List<RadarItem> all = readKept(c);
        for (int i = all.size() - 1; i >= 0; i--) if (all.get(i).id.equals(it.id)) all.remove(i);
        writeKept(c, all);
        Set<String> s = set(c, "saved");
        s.remove(it.id);
        prefs(c).edit().putStringSet("saved", s).apply();
        return false;
    }

    /** Lúc nguồn tin được soạn lần cuối (khác với lúc app tải về), 0 nếu không rõ. */
    static synchronized long sourceUpdated(Context c) {
        load(c);
        return cacheUpdated;
    }

    /** Tin còn dùng được: bỏ tin hết hạn nộp và sự kiện đã qua. */
    static List<RadarItem> alive(Context c) {
        List<RadarItem> out = new ArrayList<>();
        for (RadarItem it : load(c)) if (!it.isOver()) out.add(it);
        return out;
    }

    /**
     * Trộn cho đỡ ngán: không để quá hai tin cùng loại đứng liền nhau, miễn là tin loại khác không kém quá xa.
     * Tin gấp giữ nguyên chỗ ở đầu.
     */
    static List<RadarItem> mixed(List<RadarItem> in) {
        List<RadarItem> rest = new ArrayList<>(in);
        List<RadarItem> out = new ArrayList<>();
        while (!rest.isEmpty()) {
            int pick = 0;
            int n = out.size();
            RadarItem first = rest.get(0);
            if (n >= 2 && !first.isHot() && out.get(n - 1).cat.equals(first.cat) && out.get(n - 2).cat.equals(first.cat)) {
                for (int i = 1; i < rest.size(); i++) {
                    if (first.rank() - rest.get(i).rank() > 40) break;
                    if (!rest.get(i).cat.equals(first.cat)) {
                        pick = i;
                        break;
                    }
                }
            }
            out.add(rest.remove(pick));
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

    static int unreadCount(Context c, List<RadarItem> items) {
        Set<String> read = set(c, "read");
        int n = 0;
        for (RadarItem it : items) if (!it.isOver() && !read.contains(it.id)) n++;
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
            for (RadarItem it : readKept(c)) ids.add(it.id);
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
            if (it.isOver() || !matchesJobPrefs(c, it)) continue;
            boolean recent = firstSeen(c, it.id) >= since || (it.published != null && it.published.compareTo(yday) >= 0);
            if (recent) out.add(it);
        }
        out = mixed(out);
        return out.size() > 5 ? new ArrayList<>(out.subList(0, 5)) : out;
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
