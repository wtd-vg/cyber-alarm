package vn.wtd.cyberalarm;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Kho câu hỏi: câu có sẵn trong app (assets/questions.json) + câu mới tải về mỗi ngày (files/daily.json).
 * Thứ tự chọn: đôi khi hỏi lại câu từng sai, rồi câu mới chưa gặp, rồi câu trong kho chưa gặp, rồi câu gặp lâu nhất.
 */
public class QuestionBank {
    public static final String DAILY_FILE = "daily.json";

    private final List<Question> bank = new ArrayList<>();
    private final List<Question> daily = new ArrayList<>();
    private final SharedPreferences seen;
    private final SharedPreferences wrong;
    private final Random rnd = new Random();

    public QuestionBank(Context ctx) {
        seen = ctx.getSharedPreferences("seen", Context.MODE_PRIVATE);
        wrong = ctx.getSharedPreferences("wrong", Context.MODE_PRIVATE);
        try (InputStream in = ctx.getAssets().open("questions.json")) {
            parse(new String(readAll(in), StandardCharsets.UTF_8), bank, false);
        } catch (Exception ignored) {
        }
        File f = new File(ctx.getFilesDir(), DAILY_FILE);
        if (f.exists()) {
            try (InputStream in = new FileInputStream(f)) {
                parse(new String(readAll(in), StandardCharsets.UTF_8), daily, true);
            } catch (Exception ignored) {
            }
        }
    }

    static byte[] readAll(InputStream in) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
        return bos.toByteArray();
    }

    /** Đọc JSON, thêm các câu hợp lệ vào out. Trả về số câu hợp lệ. */
    static int parse(String json, List<Question> out, boolean isDaily) throws Exception {
        JSONObject root = new JSONObject(json);
        JSONArray arr = root.getJSONArray("questions");
        int count = 0;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            JSONArray opts = o.optJSONArray("options");
            int ans = o.optInt("answer", -1);
            String text = o.optString("q", "");
            if (opts == null || opts.length() < 2 || ans < 0 || ans >= opts.length() || text.isEmpty()) continue;
            Question q = new Question();
            q.id = o.optString("id", (isDaily ? "d" : "b") + i);
            q.topic = o.optString("topic", "");
            q.q = text;
            q.options = new String[opts.length()];
            for (int k = 0; k < opts.length(); k++) q.options[k] = opts.optString(k, "");
            q.answer = ans;
            q.explain = o.optString("explain", "");
            String src = o.optString("source", "");
            q.source = (src.isEmpty() || "null".equals(src)) ? null : src;
            q.date = o.optString("date", "");
            q.daily = isDaily;
            out.add(q);
            count++;
        }
        return count;
    }

    public int bankSize() {
        return bank.size();
    }

    public int dailySize() {
        return daily.size();
    }

    public int wrongCount() {
        return wrong.getAll().size();
    }

    private List<Question> all() {
        List<Question> a = new ArrayList<>(daily);
        a.addAll(bank);
        return a;
    }

    /** Câu tiếp theo (đã đảo thứ tự đáp án), bỏ qua các id trong exclude. */
    public Question next(Set<String> exclude) {
        Question q = null;
        if (rnd.nextFloat() < 0.35f) q = pickWrong(exclude);
        if (q == null) q = pickUnseen(daily, exclude, true);
        if (q == null) q = pickUnseen(bank, exclude, false);
        if (q == null) q = pickOldest(exclude);
        if (q == null && !bank.isEmpty()) q = bank.get(rnd.nextInt(bank.size()));
        if (q == null) return null;
        seen.edit().putLong(q.id, System.currentTimeMillis()).apply();
        return shuffled(q);
    }

    /** Ghi nhận đúng/sai: câu sai sẽ được hỏi lại vào các buổi sau. */
    public void markResult(String id, boolean correct) {
        if (correct) wrong.edit().remove(id).apply();
        else wrong.edit().putInt(id, wrong.getInt(id, 0) + 1).apply();
    }

    private Question pickWrong(Set<String> exclude) {
        List<Question> cand = new ArrayList<>();
        for (Question q : all()) if (!exclude.contains(q.id) && wrong.contains(q.id)) cand.add(q);
        return cand.isEmpty() ? null : cand.get(rnd.nextInt(cand.size()));
    }

    private Question pickUnseen(List<Question> list, Set<String> exclude, boolean newestFirst) {
        List<Question> cand = new ArrayList<>();
        for (Question q : list) if (!exclude.contains(q.id) && !seen.contains(q.id)) cand.add(q);
        if (cand.isEmpty()) return null;
        if (newestFirst) {
            String newest = "";
            for (Question q : cand) if (q.date != null && q.date.compareTo(newest) > 0) newest = q.date;
            List<Question> top = new ArrayList<>();
            for (Question q : cand) if (newest.equals(q.date)) top.add(q);
            if (!top.isEmpty()) cand = top;
        }
        return cand.get(rnd.nextInt(cand.size()));
    }

    private Question pickOldest(Set<String> exclude) {
        List<Question> list = all();
        Collections.shuffle(list, rnd);
        Question best = null;
        long bestT = Long.MAX_VALUE;
        for (Question q : list) {
            if (exclude.contains(q.id)) continue;
            long t = seen.getLong(q.id, 0);
            if (t < bestT) {
                bestT = t;
                best = q;
            }
        }
        return best;
    }

    /** Đảo thứ tự đáp án để không học thuộc vị trí. */
    private Question shuffled(Question src) {
        Question q = new Question();
        q.id = src.id;
        q.topic = src.topic;
        q.q = src.q;
        q.explain = src.explain;
        q.source = src.source;
        q.date = src.date;
        q.daily = src.daily;
        List<Integer> idx = new ArrayList<>();
        for (int i = 0; i < src.options.length; i++) idx.add(i);
        Collections.shuffle(idx, rnd);
        q.options = new String[src.options.length];
        for (int i = 0; i < idx.size(); i++) {
            q.options[i] = src.options[idx.get(i)];
            if (idx.get(i) == src.answer) q.answer = i;
        }
        return q;
    }
}
