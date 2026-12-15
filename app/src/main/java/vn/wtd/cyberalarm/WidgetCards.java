package vn.wtd.cyberalarm;

import android.content.Context;
import android.content.Intent;
import android.util.TypedValue;
import android.view.View;
import android.widget.RemoteViews;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Dựng các thẻ cho widget. Trộn 3 loại: tin Radar (ảnh bài gốc nếu có, không thì hoạ tiết theo loại tin),
 * bài học hôm nay, và giờ báo thức kế tiếp kèm chuỗi ngày. Nền đổi sắc theo giờ trong ngày.
 */
final class WidgetCards {
    static final int SIZE_COMPACT = 0;  // 4x2
    static final int SIZE_MEDIUM = 1;   // 4x3
    static final int SIZE_LARGE = 2;    // 4x4 trở lên

    static final String EXTRA_KIND = "kind";
    static final String EXTRA_URL = "url";
    static final String EXTRA_ID = "id";

    private static final int MAX_RADAR = 8;

    private WidgetCards() { }

    /** Nền theo giờ: rạng sáng hổ phách, ban ngày xanh trong, chiều tím hồng, đêm chàm sâu. */
    static int timeBg() {
        int h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        if (h >= 5 && h < 9) return R.drawable.wbg_dawn;
        if (h >= 9 && h < 16) return R.drawable.wbg_day;
        if (h >= 16 && h < 19) return R.drawable.wbg_dusk;
        return R.drawable.wbg_night;
    }

    static List<RemoteViews> build(Context c, int size) {
        List<RemoteViews> radar = new ArrayList<>();
        for (RadarItem it : pickRadar(c)) radar.add(radarCard(c, it, size));
        RemoteViews alarm = alarmCard(c, size);
        RemoteViews lesson = lessonCard(c, size);

        List<RemoteViews> out = new ArrayList<>();
        int h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        boolean evening = h >= 20 || h < 3;
        // Buổi tối, thẻ báo thức lên đầu để nhắc giờ dậy sáng mai; ban ngày, tin nóng nhất lên đầu
        if (evening || radar.isEmpty()) out.add(alarm);
        for (int i = 0; i < radar.size(); i++) {
            out.add(radar.get(i));
            if (i == 0 && !evening) out.add(alarm);
            if (i == 1 && lesson != null) out.add(lesson);
        }
        if (radar.size() < 2 && lesson != null) out.add(lesson);
        return out;
    }

    /** Tin chưa đọc lên trước, bỏ tin đã hết hạn hoặc sự kiện đã qua. */
    private static List<RadarItem> pickRadar(Context c) {
        List<RadarItem> all = RadarStore.load(c);
        Set<String> read = RadarStore.set(c, "read");
        List<RadarItem> out = new ArrayList<>();
        for (int pass = 0; pass < 2 && out.size() < MAX_RADAR; pass++) {
            for (RadarItem it : all) {
                if (out.size() >= MAX_RADAR) break;
                if (read.contains(it.id) != (pass == 1)) continue;
                long dl = RadarItem.daysUntil(it.deadline);
                long ev = RadarItem.daysUntil(it.eventDate);
                if (dl != RadarItem.NONE && dl < 0) continue;
                if (ev != RadarItem.NONE && ev < 0) continue;
                out.add(it);
            }
        }
        return out;
    }

    // ---------- Từng loại thẻ ----------

    private static RemoteViews base(Context c, int size) {
        RemoteViews rv = new RemoteViews(c.getPackageName(), R.layout.widget_card);
        rv.setInt(R.id.card, "setBackgroundResource", timeBg());
        int pad = dp(c, size == SIZE_COMPACT ? 16 : 20);
        rv.setViewPadding(R.id.content, pad, pad, pad, pad);
        rv.setViewVisibility(R.id.corner, size == SIZE_COMPACT ? View.GONE : View.VISIBLE);
        rv.setViewVisibility(R.id.clock, View.GONE);
        rv.setViewVisibility(R.id.urgent, View.GONE);
        return rv;
    }

    private static RemoteViews radarCard(Context c, RadarItem it, int size) {
        RemoteViews rv = base(c, size);
        File img = RadarStore.imageFile(c, it.id);
        boolean photo = img.exists() && img.length() > 0;
        if (photo) {
            rv.setViewVisibility(R.id.photo, View.VISIBLE);
            rv.setImageViewUri(R.id.photo, WidgetImageProvider.uri(it.id));
            rv.setViewVisibility(R.id.pattern, View.GONE);
            rv.setImageViewResource(R.id.scrim, R.drawable.wscrim_photo);
        } else {
            rv.setViewVisibility(R.id.photo, View.GONE);
            rv.setViewVisibility(R.id.pattern, View.VISIBLE);
            rv.setImageViewResource(R.id.pattern, pattern(it.cat));
            rv.setImageViewResource(R.id.scrim, R.drawable.wscrim_soft);
        }
        rv.setTextViewText(R.id.pill, it.catLabel());
        rv.setViewVisibility(R.id.urgent, it.urgent ? View.VISIBLE : View.GONE);
        rv.setTextViewText(R.id.corner, nextAlarmCorner(c));

        rv.setTextViewText(R.id.title, it.title);
        rv.setTextViewTextSize(R.id.title, TypedValue.COMPLEX_UNIT_SP, size == SIZE_COMPACT ? 17 : size == SIZE_MEDIUM ? 20 : 22);
        rv.setInt(R.id.title, "setMaxLines", size == SIZE_COMPACT ? 2 : size == SIZE_MEDIUM ? 3 : 4);

        // Thẻ có ảnh: để ảnh nói, bỏ tóm tắt. Thẻ không ảnh: tóm tắt lấp chỗ trống.
        boolean showSummary = !photo && size != SIZE_COMPACT && it.summary != null;
        rv.setViewVisibility(R.id.summary, showSummary ? View.VISIBLE : View.GONE);
        if (showSummary) {
            rv.setTextViewText(R.id.summary, it.summary);
            rv.setInt(R.id.summary, "setMaxLines", size == SIZE_MEDIUM ? 2 : 3);
        }
        rv.setTextViewText(R.id.meta, it.shortMeta());
        rv.setViewVisibility(R.id.meta, View.VISIBLE);

        rv.setContentDescription(R.id.card, it.catLabel() + (it.urgent ? ", gấp" : "") + ". " + it.title + ". " + it.shortMeta());
        rv.setOnClickFillInIntent(R.id.card, new Intent()
                .putExtra(EXTRA_KIND, "radar").putExtra(EXTRA_URL, it.url).putExtra(EXTRA_ID, it.id));
        return rv;
    }

    private static RemoteViews alarmCard(Context c, int size) {
        RemoteViews rv = base(c, size);
        rv.setViewVisibility(R.id.photo, View.GONE);
        rv.setViewVisibility(R.id.pattern, View.VISIBLE);
        rv.setImageViewResource(R.id.pattern, R.drawable.wp_alarm);
        rv.setImageViewResource(R.id.scrim, R.drawable.wscrim_soft);
        rv.setTextViewText(R.id.pill, "Báo thức");
        rv.setTextViewText(R.id.corner, radarCorner(c));
        rv.setInt(R.id.title, "setMaxLines", 2);

        long next = AlarmScheduler.nextAny(c);
        int streak = StatsStore.currentStreak(c);
        String streakLine = streak > 0 ? "Dậy đúng giờ " + streak + " ngày liền. Giữ chuỗi nhé."
                : "Tắt chuông bằng 3 bài đọc ngắn và gõ đúng đáp án.";
        if (next > 0) {
            rv.setViewVisibility(R.id.clock, View.VISIBLE);
            rv.setTextViewText(R.id.clock, new SimpleDateFormat("HH:mm", Locale.US).format(new Date(next)));
            rv.setTextViewTextSize(R.id.clock, TypedValue.COMPLEX_UNIT_SP, size == SIZE_COMPACT ? 44 : size == SIZE_MEDIUM ? 58 : 68);
            rv.setTextViewText(R.id.title, dayLabel(next));
            rv.setTextViewTextSize(R.id.title, TypedValue.COMPLEX_UNIT_SP, size == SIZE_COMPACT ? 16 : 19);
            rv.setContentDescription(R.id.card, "Báo thức tiếp theo "
                    + new SimpleDateFormat("HH:mm", Locale.US).format(new Date(next)) + ", " + dayLabel(next));
        } else {
            rv.setTextViewText(R.id.title, "Chưa đặt báo thức");
            rv.setTextViewTextSize(R.id.title, TypedValue.COMPLEX_UNIT_SP, size == SIZE_COMPACT ? 20 : 26);
            rv.setContentDescription(R.id.card, "Chưa đặt báo thức. Chạm để đặt giờ dậy.");
        }
        boolean showSummary = size != SIZE_COMPACT;
        rv.setViewVisibility(R.id.summary, showSummary ? View.VISIBLE : View.GONE);
        rv.setTextViewText(R.id.summary, streakLine);
        rv.setInt(R.id.summary, "setMaxLines", 2);
        rv.setTextViewText(R.id.meta, next > 0 ? "Chạm để sửa giờ" : "Chạm để đặt giờ dậy");
        rv.setOnClickFillInIntent(R.id.card, new Intent().putExtra(EXTRA_KIND, "alarm"));
        return rv;
    }

    private static RemoteViews lessonCard(Context c, int size) {
        Lesson l = new LessonBank(c).featured();
        if (l == null) return null;
        RemoteViews rv = base(c, size);
        rv.setViewVisibility(R.id.photo, View.GONE);
        rv.setViewVisibility(R.id.pattern, View.VISIBLE);
        rv.setImageViewResource(R.id.pattern, R.drawable.wp_lesson);
        rv.setImageViewResource(R.id.scrim, R.drawable.wscrim_soft);
        rv.setTextViewText(R.id.pill, AlarmActivity.topicName(l.topic));
        rv.setTextViewText(R.id.corner, l.daily ? "Bài mới " + AlarmActivity.shortDate(l.date) : "Ôn lại");

        rv.setTextViewText(R.id.title, l.title);
        rv.setTextViewTextSize(R.id.title, TypedValue.COMPLEX_UNIT_SP, size == SIZE_COMPACT ? 17 : size == SIZE_MEDIUM ? 20 : 22);
        rv.setInt(R.id.title, "setMaxLines", size == SIZE_COMPACT ? 2 : 3);
        boolean showSummary = size != SIZE_COMPACT && l.body != null;
        rv.setViewVisibility(R.id.summary, showSummary ? View.VISIBLE : View.GONE);
        if (showSummary) {
            rv.setTextViewText(R.id.summary, Ui.rich(firstParagraph(l.body)));
            rv.setInt(R.id.summary, "setMaxLines", size == SIZE_MEDIUM ? 3 : 5);
        }
        rv.setTextViewText(R.id.meta, l.source != null ? "Chạm để đọc bài gốc" : "Kiến thức để mai gõ đáp án");
        rv.setContentDescription(R.id.card, "Kiến thức, " + AlarmActivity.topicName(l.topic) + ". " + l.title);
        Intent fill = new Intent().putExtra(EXTRA_KIND, "lesson");
        if (l.source != null) fill.putExtra(EXTRA_URL, l.source);
        rv.setOnClickFillInIntent(R.id.card, fill);
        return rv;
    }

    // ---------- Chữ nhỏ ----------

    private static int pattern(String cat) {
        switch (cat == null ? "" : cat) {
            case "job": return R.drawable.wp_job;
            case "talent": return R.drawable.wp_talent;
            case "course": return R.drawable.wp_course;
            case "event": return R.drawable.wp_event;
            default: return R.drawable.wp_news;
        }
    }

    private static String nextAlarmCorner(Context c) {
        long next = AlarmScheduler.nextAny(c);
        return next > 0 ? "Báo thức " + new SimpleDateFormat("HH:mm", Locale.US).format(new Date(next)) : "";
    }

    private static String radarCorner(Context c) {
        List<RadarItem> items = RadarStore.load(c);
        int unread = RadarStore.unreadCount(c, items);
        return unread > 0 ? unread + " tin Radar chưa đọc" : "";
    }

    private static String firstParagraph(String body) {
        String p = body.trim();
        int cut = p.indexOf("\n\n");
        if (cut > 0) p = p.substring(0, cut);
        return p.replace('\n', ' ');
    }

    /** "Hôm nay, 16/12", "Ngày mai, thứ Tư 16/12", "Thứ Sáu, 18/12". */
    static String dayLabel(long t) {
        Calendar a = Calendar.getInstance();
        Calendar b = Calendar.getInstance();
        b.setTimeInMillis(t);
        String dm = new SimpleDateFormat("dd/MM", Locale.US).format(new Date(t));
        String wd = weekday(b.get(Calendar.DAY_OF_WEEK));
        if (sameDay(a, b)) return "Hôm nay, " + wd + " " + dm;
        a.add(Calendar.DAY_OF_YEAR, 1);
        if (sameDay(a, b)) return "Ngày mai, " + wd + " " + dm;
        return Character.toUpperCase(wd.charAt(0)) + wd.substring(1) + ", " + dm;
    }

    private static boolean sameDay(Calendar a, Calendar b) {
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR);
    }

    private static String weekday(int d) {
        switch (d) {
            case Calendar.MONDAY: return "thứ Hai";
            case Calendar.TUESDAY: return "thứ Ba";
            case Calendar.WEDNESDAY: return "thứ Tư";
            case Calendar.THURSDAY: return "thứ Năm";
            case Calendar.FRIDAY: return "thứ Sáu";
            case Calendar.SATURDAY: return "thứ Bảy";
            default: return "chủ nhật";
        }
    }

    private static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }
}
