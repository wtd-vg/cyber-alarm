package vn.wtd.cyberalarm;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.util.LruCache;
import android.widget.ImageView;

import java.io.File;
import java.io.FileOutputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Vẽ tranh của Scene ra ảnh trên Android: vẽ ở luồng nền, giữ vài bức gần nhất trong bộ nhớ, hiện dần khi xong. */
final class SceneArt {
    private static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private static final Handler UI = new Handler(Looper.getMainLooper());
    private static final LruCache<String, Bitmap> CACHE = new LruCache<String, Bitmap>(48 * 1024 * 1024) {
        @Override
        protected int sizeOf(String key, Bitmap b) {
            return b.getByteCount();
        }
    };

    private SceneArt() { }

    /** Ảnh phủ kín màn hình với bức tranh của (kind, seed). Trong lúc chờ thì hiện dải màu trời của chính bức đó. */
    static ImageView full(Context c, String kind, int seed) {
        DisplayMetrics m = c.getResources().getDisplayMetrics();
        int sw = Math.min(m.widthPixels, m.heightPixels), sh = Math.max(m.widthPixels, m.heightPixels);
        int w = Math.min(864, sw), h = Math.round(w * (float) sh / sw) + Math.round(w * 0.12f);
        ImageView v = new ImageView(c);
        v.setScaleType(ImageView.ScaleType.CENTER_CROP);
        v.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, Scene.skyOf(kind, seed)));
        into(v, kind, seed, w, h, 0);
        return v;
    }

    /** Dải ngang cắt đúng khúc đẹp nhất của bức tranh (quanh đường chân trời), cho thẻ nhỏ và đầu trang. */
    static ImageView banner(Context c, String kind, int seed, int wPx, int hPx) {
        ImageView v = new ImageView(c);
        v.setScaleType(ImageView.ScaleType.CENTER_CROP);
        v.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, Scene.skyOf(kind, seed)));
        float k = Math.min(1f, 720f / Math.max(1, wPx));
        into(v, kind, seed, Math.round(wPx * k), Math.round(hPx * k), 1);
        return v;
    }

    private static void into(ImageView v, String kind, int seed, int w, int h, int mode) {
        String key = kind + ":" + seed + ":" + w + "x" + h + ":" + mode;
        Bitmap hit = CACHE.get(key);
        if (hit != null) {
            v.setImageBitmap(hit);
            return;
        }
        IO.execute(() -> {
            Bitmap b = CACHE.get(key);
            if (b == null) {
                try {
                    b = mode == 0 ? render(kind, seed, w, h, 0) : strip(kind, seed, w, h);
                } catch (OutOfMemoryError e) {
                    CACHE.evictAll();
                    return;
                }
                CACHE.put(key, b);
            }
            Bitmap done = b;
            UI.post(() -> {
                v.setImageAlpha(0);
                v.setImageBitmap(done);
                ValueAnimator fade = ValueAnimator.ofInt(0, 255).setDuration(280);
                fade.addUpdateListener(x -> v.setImageAlpha((int) x.getAnimatedValue()));
                fade.start();
            });
        });
    }

    private static Bitmap strip(String kind, int seed, int w, int h) {
        float full = 2165f * w / 1000f; // chiều cao cả bức nếu vẽ đủ
        float top = Math.max(0, full * 0.50f - h * 0.80f);
        return render(kind, seed, w, h, top);
    }

    /** Vẽ phần bắt đầu từ top (px) của bức tranh. */
    private static Bitmap render(String kind, int seed, int w, int h, float top) {
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        float k = w / 1000f;
        c.translate(0, -top);
        c.scale(k, k);
        Scene.draw(new Brush(c), kind, seed, top > 0 ? 2165f : h / k);
        return b;
    }

    /** Ảnh cho widget: ghi ra file một lần rồi dùng lại. Trả về null nếu không vẽ được. */
    static synchronized File file(Context c, String name, String kind, int seed) {
        File dir = new File(c.getFilesDir(), "scene");
        File f = new File(dir, name + "_" + kind + "_" + Integer.toHexString(seed) + ".jpg");
        if (f.length() > 0) return f;
        if (!dir.isDirectory() && !dir.mkdirs()) return null;
        File[] old = dir.listFiles();
        if (old != null && old.length > 40) for (File o : old) o.delete();
        File tmp = new File(dir, name + ".tmp");
        Bitmap b = strip(kind, seed, 760, 800);
        try (FileOutputStream out = new FileOutputStream(tmp)) {
            b.compress(Bitmap.CompressFormat.JPEG, 90, out);
        } catch (Exception e) {
            return null;
        } finally {
            b.recycle();
        }
        return tmp.renameTo(f) ? f : null;
    }

    /** Bút vẽ lên Canvas của Android. */
    private static final class Brush implements Scene.Pen {
        private final Canvas c;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        private final Path path = new Path();

        Brush(Canvas c) {
            this.c = c;
            p.setStrokeCap(Paint.Cap.ROUND);
        }

        @Override
        public void vertical(float x, float y, float w, float h, int[] colors, float[] stops) {
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFFFFFFFF);
            p.setShader(new LinearGradient(0, y, 0, y + h, colors, stops, Shader.TileMode.CLAMP));
            c.drawRect(x, y, x + w, y + h, p);
            p.setShader(null);
        }

        @Override
        public void glow(float cx, float cy, float r, int color) {
            int rgb = color & 0x00FFFFFF, al = color >>> 24;
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFFFFFFFF);
            p.setShader(new RadialGradient(cx, cy, r, new int[]{color, rgb | ((al * 38 / 100) << 24), rgb},
                    new float[]{0, 0.45f, 1}, Shader.TileMode.CLAMP));
            c.drawCircle(cx, cy, r, p);
            p.setShader(null);
        }

        @Override
        public void circle(float cx, float cy, float r, int color) {
            p.setStyle(Paint.Style.FILL);
            p.setColor(color);
            c.drawCircle(cx, cy, r, p);
        }

        @Override
        public void poly(float[] xy, int color) {
            path.rewind();
            path.moveTo(xy[0], xy[1]);
            for (int i = 2; i < xy.length; i += 2) path.lineTo(xy[i], xy[i + 1]);
            path.close();
            p.setStyle(Paint.Style.FILL);
            p.setColor(color);
            c.drawPath(path, p);
        }

        @Override
        public void line(float x0, float y0, float x1, float y1, float width, int color) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(width);
            p.setColor(color);
            c.drawLine(x0, y0, x1, y1, p);
        }
    }
}
