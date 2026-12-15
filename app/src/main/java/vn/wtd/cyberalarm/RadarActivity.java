package vn.wtd.cyberalarm;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;

import java.io.File;

/**
 * Lối vào cũ của Radar (thông báo, widget vẫn trỏ tới đây). Radar giờ là feed ở màn chính,
 * nên activity này chỉ chuyển sang MainActivity, kèm id tin cần mở nếu có.
 */
public class RadarActivity extends Activity {
    static final String EXTRA_FOCUS = "focus";

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Intent i = new Intent(this, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        String focus = getIntent().getStringExtra(EXTRA_FOCUS);
        if (focus != null) i.putExtra(MainActivity.EXTRA_FOCUS, focus);
        startActivity(i);
        finish();
    }

    /** Giải mã ảnh đã lưu, thu nhỏ theo chiều rộng tối đa để không tốn bộ nhớ. */
    static Bitmap decode(File f, int maxWidth) {
        if (f == null || !f.exists()) return null;
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(f.getPath(), o);
        if (o.outWidth <= 0) return null;
        int s = 1;
        while (o.outWidth / (s * 2) >= maxWidth) s *= 2;
        BitmapFactory.Options d = new BitmapFactory.Options();
        d.inSampleSize = s;
        return BitmapFactory.decodeFile(f.getPath(), d);
    }
}
