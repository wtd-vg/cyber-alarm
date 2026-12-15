package vn.wtd.cyberalarm;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Lưu danh sách báo thức trong SharedPreferences (dạng JSON). */
public final class AlarmStore {
    private static final String PREFS = "alarms";
    private static final String KEY = "list";

    private AlarmStore() { }

    public static synchronized List<Alarm> load(Context ctx) {
        List<Alarm> out = new ArrayList<>();
        String raw = prefs(ctx).getString(KEY, "[]");
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) out.add(Alarm.fromJson(arr.getJSONObject(i)));
        } catch (JSONException ignored) {
        }
        Collections.sort(out, (a, b) -> (a.hour * 60 + a.minute) - (b.hour * 60 + b.minute));
        return out;
    }

    public static synchronized void save(Context ctx, List<Alarm> list) {
        JSONArray arr = new JSONArray();
        try {
            for (Alarm a : list) arr.put(a.toJson());
        } catch (JSONException ignored) {
        }
        prefs(ctx).edit().putString(KEY, arr.toString()).commit();
    }

    public static synchronized Alarm get(Context ctx, int id) {
        for (Alarm a : load(ctx)) if (a.id == id) return a;
        return null;
    }

    public static synchronized void put(Context ctx, Alarm alarm) {
        List<Alarm> list = load(ctx);
        boolean found = false;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).id == alarm.id) {
                list.set(i, alarm);
                found = true;
                break;
            }
        }
        if (!found) list.add(alarm);
        save(ctx, list);
    }

    public static synchronized void delete(Context ctx, int id) {
        List<Alarm> list = load(ctx);
        for (int i = list.size() - 1; i >= 0; i--) if (list.get(i).id == id) list.remove(i);
        save(ctx, list);
    }

    public static synchronized int nextId(Context ctx) {
        int max = 0;
        for (Alarm a : load(ctx)) max = Math.max(max, a.id);
        return max + 1;
    }

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
}
