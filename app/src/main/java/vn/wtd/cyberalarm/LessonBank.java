package vn.wtd.cyberalarm;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;

/**
 * Kho bài học: bài có sẵn trong app (assets/lessons.json) + bài mới tải về mỗi ngày (files/lessons_daily.json).
 * Thứ tự chọn: đôi khi ôn lại bài từng vất vả, rồi bài mới chưa học, rồi bài kho chưa học, rồi bài học lâu nhất.
 * Cố tránh hai bài cùng chủ đề trong một buổi sáng.
 */
public class LessonBank {
    public static final String DAILY_FILE = "lessons_daily.json";

    private final List<Lesson> bank = new ArrayList<>();
    private final List<Lesson> daily = new ArrayList<>();
    private final SharedPreferences seen;
    private final SharedPreferences review;
    private final Random rnd = new Random();

    public LessonBank(Context ctx) {
        seen = ctx.getSharedPreferences("lseen", Context.MODE_PRIVATE);
        review = ctx.getSharedPreferences("lreview", Context.MODE_PRIVATE);
        try (InputStream in = ctx.getAssets().open("lessons.json")) {
            parse(new String(QuestionBank.readAll(in), StandardCharsets.UTF_8), bank, false);
        } catch (Exception ignored) {
        }
        File f = new File(ctx.getFilesDir(), DAILY_FILE);
        if (f.exists()) {
            try (InputStream in = new FileInputStream(f)) {
                parse(new String(QuestionBank.readAll(in), StandardCharsets.UTF_8), daily, true);
            } catch (Exception ignored) {
            }
        }
    }

    /** Đọc JSON, thêm các bài hợp lệ vào out. Trả về số bài hợp lệ. */
    static int parse(String json, List<Lesson> out, boolean isDaily) throws Exception {
        JSONArray arr = new JSONObject(json).getJSONArray("lessons");
        int count = 0;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            String body = o.optString("body", "");
            JSONArray qs = o.optJSONArray("questions");
            if (body.isEmpty() || qs == null || qs.length() == 0) continue;
            List<Lesson.Item> items = new ArrayList<>();
            for (int k = 0; k < qs.length(); k++) {
                JSONObject qo = qs.optJSONObject(k);
                if (qo == null) continue;
                JSONArray ans = qo.optJSONArray("answers");
                String q = qo.optString("q", "");
                if (ans == null || ans.length() == 0 || q.isEmpty()) continue;
                Lesson.Item it = new Lesson.Item();
                it.q = q;
                it.answers = new String[ans.length()];
                for (int a = 0; a < ans.length(); a++) it.answers[a] = ans.optString(a, "");
                if (normalize(it.answers[0]).isEmpty()) continue;
                String hint = qo.optString("hint", "");
                it.hint = (hint.isEmpty() || "null".equals(hint)) ? null : hint;
                it.explain = qo.optString("explain", "");
                items.add(it);
            }
            if (items.isEmpty()) continue;
            Lesson l = new Lesson();
            l.id = o.optString("id", (isDaily ? "d" : "L") + i);
            l.topic = o.optString("topic", "");
            l.title = o.optString("title", "");
            l.body = body;
            String src = o.optString("source", "");
            l.source = (src.isEmpty() || "null".equals(src)) ? null : src;
            l.date = o.optString("date", "");
            l.daily = isDaily;
            l.items = items.toArray(new Lesson.Item[0]);
            out.add(l);
            count++;
        }
        return count;
    }

    /** Chuẩn hoá để so đáp án. Phải giống hệt norm() trong tools/validate_lessons.py. */
    public static String normalize(String s) {
        if (s == null) return "";
        s = s.replace('đ', 'd').replace('Đ', 'D');
        s = Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{Mn}+", "");
        s = s.toLowerCase(Locale.ROOT);
        s = s.replaceAll("[`\"'“”‘’]", "");
        s = s.replaceAll("[-_]", " ");
        s = s.replaceAll("\\s+", " ").trim();
        while (s.endsWith(".")) s = s.substring(0, s.length() - 1).trim();
        return s;
    }

    public static boolean matches(Lesson.Item it, String input) {
        String in = normalize(input);
        if (in.isEmpty()) return false;
        for (String a : it.answers) if (in.equals(normalize(a))) return true;
        return false;
    }

    /** Định dạng đáp án kiểu "****.***": chữ và số thành *, giữ nguyên dấu câu và khoảng trắng. */
    public static String mask(String answer) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < answer.length(); ) {
            int cp = answer.codePointAt(i);
            sb.append(Character.isLetterOrDigit(cp) ? "*" : new String(Character.toChars(cp)));
            i += Character.charCount(cp);
        }
        return sb.toString();
    }

    public int bankSize() {
        return bank.size();
    }

    public int dailySize() {
        return daily.size();
    }

    public int reviewCount() {
        return review.getAll().size();
    }

    /** Bài để giới thiệu trên widget: bài mới nhất trong ngày, không có thì một bài kho đổi theo ngày. */
    public Lesson featured() {
        Lesson best = null;
        for (Lesson l : daily) {
            String d = l.date == null ? "" : l.date;
            if (best == null || d.compareTo(best.date == null ? "" : best.date) > 0) best = l;
        }
        if (best != null) return best;
        if (bank.isEmpty()) return null;
        int day = (int) (System.currentTimeMillis() / 86_400_000L);
        return bank.get(Math.floorMod(day * 7, bank.size()));
    }

    /** Tìm bài theo id (bài mới trước, rồi tới kho). */
    public Lesson find(String id) {
        if (id == null) return null;
        for (Lesson l : all()) if (id.equals(l.id)) return l;
        return null;
    }

    /** Bài để xen vào feed: tối đa n bài mới nhất trong ngày; chưa có bài mới thì lấy bài giới thiệu. */
    public List<Lesson> forFeed(int n) {
        List<Lesson> out = new ArrayList<>(daily);
        out.sort((x, y) -> (y.date == null ? "" : y.date).compareTo(x.date == null ? "" : x.date));
        if (out.size() > n) out = new ArrayList<>(out.subList(0, n));
        if (out.isEmpty()) {
            Lesson f = featured();
            if (f != null) out.add(f);
        }
        return out;
    }

    private List<Lesson> all() {
        List<Lesson> a = new ArrayList<>(daily);
        a.addAll(bank);
        return a;
    }

    /** Bài tiếp theo, bỏ qua các id trong exclude và cố tránh chủ đề trong avoidTopics. */
    public Lesson next(Set<String> exclude, Set<String> avoidTopics) {
        Lesson l = null;
        if (rnd.nextFloat() < 0.3f) l = pick(all(), exclude, avoidTopics, Mode.REVIEW);
        if (l == null) l = pick(daily, exclude, avoidTopics, Mode.UNSEEN_NEWEST);
        if (l == null) l = pick(bank, exclude, avoidTopics, Mode.UNSEEN);
        if (l == null) l = pick(all(), exclude, avoidTopics, Mode.OLDEST);
        if (l == null) l = pick(all(), exclude, Collections.emptySet(), Mode.OLDEST);
        if (l != null) seen.edit().putLong(l.id, System.currentTimeMillis()).apply();
        return l;
    }

    /** Ghi nhận kết quả: bài phải gõ sai nhiều hay phải đổi sẽ được ôn lại vào buổi sau. */
    public void markResult(String id, boolean clean) {
        if (clean) review.edit().remove(id).apply();
        else review.edit().putInt(id, review.getInt(id, 0) + 1).apply();
    }

    private enum Mode { REVIEW, UNSEEN_NEWEST, UNSEEN, OLDEST }

    private Lesson pick(List<Lesson> list, Set<String> exclude, Set<String> avoidTopics, Mode mode) {
        // Lượt đầu tránh chủ đề đã có; không còn bài nào thì bỏ ràng buộc chủ đề (trừ OLDEST đã có lượt riêng)
        Lesson l = pickOnce(list, exclude, avoidTopics, mode);
        if (l == null && mode != Mode.OLDEST && !avoidTopics.isEmpty()) {
            l = pickOnce(list, exclude, Collections.emptySet(), mode);
        }
        return l;
    }

    private Lesson pickOnce(List<Lesson> list, Set<String> exclude, Set<String> avoidTopics, Mode mode) {
        List<Lesson> cand = new ArrayList<>();
        for (Lesson l : list) {
            if (exclude.contains(l.id) || avoidTopics.contains(l.topic)) continue;
            switch (mode) {
                case REVIEW: if (review.contains(l.id)) cand.add(l); break;
                case UNSEEN_NEWEST:
                case UNSEEN: if (!seen.contains(l.id)) cand.add(l); break;
                default: cand.add(l); break;
            }
        }
        if (cand.isEmpty()) return null;
        if (mode == Mode.UNSEEN_NEWEST) {
            String newest = "";
            for (Lesson l : cand) if (l.date != null && l.date.compareTo(newest) > 0) newest = l.date;
            List<Lesson> top = new ArrayList<>();
            for (Lesson l : cand) if (newest.equals(l.date)) top.add(l);
            if (!top.isEmpty()) cand = top;
        }
        if (mode == Mode.OLDEST) {
            Collections.shuffle(cand, rnd);
            Lesson best = null;
            long bestT = Long.MAX_VALUE;
            for (Lesson l : cand) {
                long t = seen.getLong(l.id, 0);
                if (t < bestT) {
                    bestT = t;
                    best = l;
                }
            }
            return best;
        }
        return cand.get(rnd.nextInt(cand.size()));
    }
}
