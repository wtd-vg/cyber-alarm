package vn.wtd.cyberalarm;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;

/**
 * Trung chuyển khi chạm thẻ trên widget, không hiện giao diện: tin Radar thì đánh dấu đã đọc rồi mở bài gốc,
 * thẻ báo thức mở màn hình chính, thẻ bài học mở bài gốc nếu có.
 */
public class WidgetOpenActivity extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Intent in = getIntent();
        String kind = in.getStringExtra(WidgetCards.EXTRA_KIND);
        String url = in.getStringExtra(WidgetCards.EXTRA_URL);
        String id = in.getStringExtra(WidgetCards.EXTRA_ID);
        boolean opened = false;
        if (url != null && url.startsWith("https://")) {
            if (id != null && id.matches("[0-9a-f]{12}")) RadarStore.setRead(this, id, true);
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
                opened = true;
            } catch (Exception ignored) {
            }
        }
        if (!opened) {
            Class<?> target = "radar".equals(kind) ? RadarActivity.class : MainActivity.class;
            startActivity(new Intent(this, target).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        }
        finish();
    }
}
