package vn.wtd.cyberalarm;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.Calendar;
import java.util.Locale;

/** Một báo thức: giờ, phút, các ngày lặp lại. */
public class Alarm {
    public static final String[] DAY_SHORT = {"T2", "T3", "T4", "T5", "T6", "T7", "CN"};

    public int id;
    public int hour;
    public int minute;
    /** bit 0 = Thứ 2 ... bit 6 = Chủ nhật; 0 = chỉ reo một lần */
    public int days;
    public boolean enabled = true;
    /** Bỏ qua mọi lần reo tới hết thời điểm này (ms), 0 là không bỏ lần nào */
    public long skipUntil = 0;

    public JSONObject toJson() throws JSONException {
        JSONObject o = new JSONObject();
        o.put("id", id);
        o.put("hour", hour);
        o.put("minute", minute);
        o.put("days", days);
        o.put("enabled", enabled);
        if (skipUntil > 0) o.put("skipUntil", skipUntil);
        return o;
    }

    public static Alarm fromJson(JSONObject o) {
        Alarm a = new Alarm();
        a.id = o.optInt("id");
        a.hour = o.optInt("hour");
        a.minute = o.optInt("minute");
        a.days = o.optInt("days");
        a.enabled = o.optBoolean("enabled", true);
        a.skipUntil = o.optLong("skipUntil", 0);
        return a;
    }

    /** Thời điểm reo tiếp theo (ms) tính từ now. */
    public long nextTrigger(long now) {
        if (days != 0 && skipUntil > now) now = skipUntil;
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(now);
        c.set(Calendar.HOUR_OF_DAY, hour);
        c.set(Calendar.MINUTE, minute);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        if (c.getTimeInMillis() <= now) c.add(Calendar.DAY_OF_YEAR, 1);
        if (days == 0) return c.getTimeInMillis();
        for (int i = 0; i < 8; i++) {
            int bit = dayBit(c.get(Calendar.DAY_OF_WEEK));
            if ((days & (1 << bit)) != 0) return c.getTimeInMillis();
            c.add(Calendar.DAY_OF_YEAR, 1);
        }
        return c.getTimeInMillis();
    }

    /** Calendar.DAY_OF_WEEK (CN=1 ... T7=7) -> bit (T2=0 ... CN=6) */
    public static int dayBit(int calendarDay) {
        return (calendarDay + 5) % 7;
    }

    public String daysLabel() {
        if (days == 0) return "Một lần";
        if (days == 0x7F) return "Hằng ngày";
        if (days == 0x1F) return "Thứ 2 – Thứ 6";
        if (days == 0x60) return "Cuối tuần";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 7; i++) {
            if ((days & (1 << i)) != 0) {
                if (sb.length() > 0) sb.append(", ");
                sb.append(DAY_SHORT[i]);
            }
        }
        return sb.toString();
    }

    public String timeLabel() {
        return String.format(Locale.US, "%02d:%02d", hour, minute);
    }
}
