package vn.wtd.cyberalarm;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.RemoteViews;

/** Widget màn hình chính kiểu Locket: chồng thẻ lớn vuốt lật, co giãn từ 4x4 xuống 4x2. */
public class CyberWidget extends AppWidgetProvider {
    private static final String PREFS = "widget";

    @Override
    public void onUpdate(Context ctx, AppWidgetManager mgr, int[] ids) {
        for (int id : ids) mgr.updateAppWidget(id, root(ctx, id));
        mgr.notifyAppWidgetViewDataChanged(ids, R.id.stack);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context ctx, AppWidgetManager mgr, int id, Bundle opts) {
        int size = sizeFor(opts);
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt("size_" + id, size).apply();
        mgr.updateAppWidget(id, root(ctx, id));
        mgr.notifyAppWidgetViewDataChanged(id, R.id.stack);
    }

    @Override
    public void onDeleted(Context ctx, int[] ids) {
        android.content.SharedPreferences.Editor ed = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit();
        for (int id : ids) ed.remove("size_" + id);
        ed.apply();
    }

    /** Chiều cao thật khi dọc là MAX_HEIGHT; thẻ trong StackView chiếm khoảng 90% khung. */
    private static int sizeFor(Bundle opts) {
        int h = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0);
        if (h <= 0) h = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0);
        if (h <= 0) return WidgetCards.SIZE_LARGE;
        if (h < 230) return WidgetCards.SIZE_COMPACT;
        if (h < 330) return WidgetCards.SIZE_MEDIUM;
        return WidgetCards.SIZE_LARGE;
    }

    static int size(Context ctx, int id) {
        int s = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt("size_" + id, -1);
        if (s >= 0) return s;
        try {
            return sizeFor(AppWidgetManager.getInstance(ctx).getAppWidgetOptions(id));
        } catch (Exception e) {
            return WidgetCards.SIZE_LARGE;
        }
    }

    @SuppressWarnings("deprecation")
    private static RemoteViews root(Context ctx, int id) {
        RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_root);
        Intent svc = new Intent(ctx, CyberWidgetService.class).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id);
        svc.setData(Uri.parse(svc.toUri(Intent.URI_INTENT_SCHEME)));
        rv.setRemoteAdapter(R.id.stack, svc);
        rv.setEmptyView(R.id.stack, R.id.empty);
        rv.setInt(R.id.empty, "setBackgroundResource", WidgetCards.timeBg());

        // Mẫu cho mọi thẻ; mỗi thẻ điền thêm link hoặc loại thẻ. Phải MUTABLE để launcher điền được.
        Intent open = new Intent(ctx, WidgetOpenActivity.class);
        rv.setPendingIntentTemplate(R.id.stack, PendingIntent.getActivity(ctx, 20, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE));
        rv.setOnClickPendingIntent(R.id.empty, PendingIntent.getActivity(ctx, 21,
                new Intent(ctx, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        return rv;
    }

    /** Vẽ lại mọi widget đang đặt: sau khi tải tin, đổi báo thức, giải xong chuông. */
    @SuppressWarnings("deprecation")
    static void refresh(Context ctx) {
        try {
            AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
            if (mgr == null) return;
            int[] ids = mgr.getAppWidgetIds(new ComponentName(ctx, CyberWidget.class));
            if (ids == null || ids.length == 0) return;
            for (int id : ids) mgr.updateAppWidget(id, root(ctx, id));
            mgr.notifyAppWidgetViewDataChanged(ids, R.id.stack);
        } catch (Exception ignored) {
        }
    }
}
