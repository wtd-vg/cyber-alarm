package vn.wtd.cyberalarm;

import android.appwidget.AppWidgetManager;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;
import android.widget.RemoteViewsService;

import java.util.ArrayList;
import java.util.List;

/** Cấp thẻ cho StackView của widget. Dựng lại toàn bộ mỗi khi widget báo dữ liệu đổi. */
@SuppressWarnings("deprecation")
public class CyberWidgetService extends RemoteViewsService {
    @Override
    public RemoteViewsFactory onGetViewFactory(Intent intent) {
        return new Factory(getApplicationContext(), intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0));
    }

    private static final class Factory implements RemoteViewsFactory {
        private final Context ctx;
        private final int widgetId;
        private List<RemoteViews> cards = new ArrayList<>();

        Factory(Context ctx, int widgetId) {
            this.ctx = ctx;
            this.widgetId = widgetId;
        }

        @Override
        public void onCreate() { }

        @Override
        public void onDataSetChanged() {
            try {
                cards = WidgetCards.build(ctx, CyberWidget.size(ctx, widgetId));
            } catch (Exception e) {
                cards = new ArrayList<>();
            }
        }

        @Override
        public void onDestroy() {
            cards.clear();
        }

        @Override
        public int getCount() {
            return cards.size();
        }

        @Override
        public RemoteViews getViewAt(int position) {
            return position < cards.size() ? cards.get(position) : null;
        }

        @Override
        public RemoteViews getLoadingView() {
            return null;
        }

        @Override
        public int getViewTypeCount() {
            return 1;
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public boolean hasStableIds() {
            return false;
        }
    }
}
