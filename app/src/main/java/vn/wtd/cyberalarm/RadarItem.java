package vn.wtd.cyberalarm;

import org.json.JSONArray;
import org.json.JSONObject;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/** Một tin trong radar/feed.json (xem tools/validate_radar.py cho schema đầy đủ). */
final class RadarItem {
    static final long NONE = Long.MIN_VALUE;

    String id, cat, region, title, summary, org, url, source, published, deadline, eventDate, location, level, image;
    String[] tags = new String[0];
    boolean urgent;
    /** Bài người dùng tự chia sẻ vào app, nằm riêng trên máy, không thuộc feed. Có thể không có link. */
    boolean mine;
    int score;

    /** Trả về null nếu tin thiếu trường bắt buộc hoặc link không phải https. */
    static RadarItem from(JSONObject o) {
        RadarItem it = new RadarItem();
        it.id = str(o, "id");
        it.cat = str(o, "cat");
        it.title = str(o, "title");
        it.url = str(o, "url");
        if (it.id == null || it.title == null || it.url == null || !it.url.startsWith("https://")) return null;
        if (it.cat == null) it.cat = "news";
        it.region = str(o, "region");
        it.summary = str(o, "summary");
        it.org = str(o, "org");
        it.source = str(o, "source");
        it.published = date(o, "published");
        it.deadline = date(o, "deadline");
        it.eventDate = date(o, "event_date");
        it.location = str(o, "location");
        it.level = str(o, "level");
        String img = str(o, "image");
        it.image = img != null && img.startsWith("https://") ? img : null;
        it.urgent = o.optBoolean("urgent", false);
        it.score = Math.max(0, Math.min(100, o.optInt("score", 0)));
        JSONArray t = o.optJSONArray("tags");
        if (t != null) {
            it.tags = new String[t.length()];
            for (int i = 0; i < t.length(); i++) it.tags[i] = t.optString(i, "");
        }
        return it;
    }

    /** Đọc từ kho tin đã lưu trên máy: cho phép thiếu link, vì chữ chép từ Facebook thường không kèm link. */
    static RadarItem fromMine(JSONObject o) {
        boolean link = str(o, "url") != null;
        try {
            if (!link) o.put("url", "https://none");
        } catch (Exception e) {
            return null;
        }
        RadarItem it = from(o);
        if (it == null) return null;
        if (!link) it.url = null;
        it.mine = o.optBoolean("mine", false);
        return it;
    }

    JSONObject toJson() throws org.json.JSONException {
        JSONObject o = new JSONObject();
        // put với giá trị null thì JSONObject tự bỏ qua trường đó
        o.put("id", id).put("cat", cat).put("title", title).put("source", source).put("published", published).put("region", region)
                .put("score", score).put("url", url).put("summary", summary).put("deadline", deadline).put("event_date", eventDate)
                .put("org", org).put("location", location).put("level", level).put("image", image).put("tags", new JSONArray(java.util.Arrays.asList(tags)));
        if (mine) o.put("mine", true);
        return o;
    }

    /** JSON null và chuỗi rỗng đều thành null (optString trả về "null" cho JSON null). */
    static String str(JSONObject o, String key) {
        if (!o.has(key) || o.isNull(key)) return null;
        String s = o.optString(key, "").trim();
        return s.isEmpty() ? null : s;
    }

    private static String date(JSONObject o, String key) {
        String s = str(o, key);
        if (s == null) return null;
        try {
            LocalDate.parse(s);
            return s;
        } catch (Exception e) {
            return null;
        }
    }

    /** Số ngày từ hôm nay tới ngày iso (âm nếu đã qua), hoặc NONE nếu không có ngày. */
    static long daysUntil(String iso) {
        if (iso == null) return NONE;
        try {
            return ChronoUnit.DAYS.between(LocalDate.now(), LocalDate.parse(iso));
        } catch (Exception e) {
            return NONE;
        }
    }

    /** Hết hạn nộp, hoặc sự kiện đã qua: không còn làm gì được với tin này nữa. */
    boolean isOver() {
        long d = daysUntil(deadline);
        if (d != NONE) return d < 0;
        long e = daysUntil(eventDate);
        return e != NONE && e < 0;
    }

    private long age() {
        long d = daysUntil(published);
        return d == NONE ? 7 : Math.max(0, -d);
    }

    /** Còn gấp thật không: cờ urgent chỉ có giá trị trong 2 ngày đầu, hoặc khi hạn chót còn tối đa 3 ngày. */
    boolean isHot() {
        long d = daysUntil(deadline);
        return urgent && !isOver() && (age() <= 2 || (d != NONE && d <= 3));
    }

    /** Điểm xếp hàng: điểm gốc trừ dần theo tuổi. Tin tức nguội nhanh, việc làm còn hạn nguội chậm. */
    int rank() {
        boolean news = "news".equals(cat);
        int r = score - (int) Math.min(news ? 60 : 24, age() * (news ? 6 : 2));
        long d = daysUntil(deadline);
        if (d != NONE && d >= 0 && d <= 7) r += d <= 3 ? 10 : 4;
        return r;
    }

    /** "2026-12-26" -> "26/12" */
    static String dm(String iso) {
        return iso == null || iso.length() < 10 ? "" : iso.substring(8, 10) + "/" + iso.substring(5, 7);
    }

    String catLabel() {
        switch (cat) {
            case "job": return "Việc làm";
            case "talent": return "Săn tài năng";
            case "event": return "Sự kiện";
            case "course": return "Khoá học";
            default: return "Tin tức";
        }
    }

    int catColor() {
        switch (cat) {
            case "job": return Ui.GOOD;
            case "talent": return Ui.SIGNAL;
            case "event": return 0xFF9DB4FF;
            case "course": return 0xFFC8A8FF;
            default: return Ui.MUTED;
        }
    }

    String levelLabel() {
        if (level == null) return null;
        switch (level) {
            case "intern": return "Thực tập";
            case "fresher": return "Fresher";
            case "junior": return "Junior";
            default: return null;
        }
    }

    /** "hôm nay", "hôm qua", "3 ngày trước" theo ngày đăng. */
    String ageLabel() {
        long d = daysUntil(published);
        if (d == NONE) return "";
        if (d >= 0) return "hôm nay";
        if (d == -1) return "hôm qua";
        return (-d) + " ngày trước";
    }

    /** Nhãn hạn chót, hoặc null nếu tin không có hạn. */
    String deadlineLabel() {
        long d = daysUntil(deadline);
        if (d == NONE) return null;
        if (d < 0) return "Đã hết hạn";
        if (d == 0) return "Hết hạn hôm nay";
        if (d == 1) return "Hạn chót ngày mai";
        return "Còn " + d + " ngày, hạn " + dm(deadline);
    }

    /** Đỏ khi còn ≤ 1 ngày, hổ phách khi ≤ 3 ngày, còn lại màu phụ. */
    int deadlineColor() {
        long d = daysUntil(deadline);
        if (d == NONE || d < 0) return Ui.MUTED;
        if (d <= 1) return Ui.BAD;
        if (d <= 3) return Ui.SIGNAL;
        return Ui.MUTED;
    }

    String eventLabel() {
        long d = daysUntil(eventDate);
        if (d == NONE) return null;
        if (d < 0) return "Đã diễn ra " + dm(eventDate);
        if (d == 0) return "Diễn ra hôm nay";
        if (d == 1) return "Diễn ra ngày mai";
        return "Diễn ra " + dm(eventDate) + (d <= 7 ? ", còn " + d + " ngày" : "");
    }

    /** Một dòng ngắn: nguồn và hạn/ngày diễn ra, dùng cho widget và bản tin sáng. */
    String shortMeta() {
        StringBuilder b = new StringBuilder(source != null ? source : catLabel());
        String dl = deadlineLabel();
        String ev = eventLabel();
        if (dl != null && daysUntil(deadline) >= 0) b.append(", ").append(Character.toLowerCase(dl.charAt(0))).append(dl.substring(1));
        else if (ev != null && daysUntil(eventDate) >= 0) b.append(", ").append(Character.toLowerCase(ev.charAt(0))).append(ev.substring(1));
        else if (!ageLabel().isEmpty()) b.append(", ").append(ageLabel());
        return b.toString();
    }
}
