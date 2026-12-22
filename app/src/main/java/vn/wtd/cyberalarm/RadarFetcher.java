package vn.wtd.cyberalarm;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Tải radar/feed.json về máy, tải ảnh cho các tin đầu bảng, rồi báo tin gấp và làm mới widget. */
final class RadarFetcher {
    static final String URL_FEED = "https://raw.githubusercontent.com/wtd-vg/cyber-alarm/main/radar/feed.json";
    private static final int MAX_IMAGES = 40;
    private static final int MAX_IMAGE_BYTES = 4 * 1024 * 1024;
    private static final int IMAGE_WIDTH = 1080;

    private RadarFetcher() { }

    /** Chạy trên luồng nền. Trả về số tin mới thấy lần này, hoặc -1 nếu lỗi (giữ nguyên bản đã lưu). */
    static synchronized int fetch(Context ctx) {
        List<RadarItem> items = new ArrayList<>();
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(URL_FEED + "?t=" + System.currentTimeMillis()).openConnection();
            c.setConnectTimeout(8000);
            c.setReadTimeout(15000);
            c.setRequestProperty("Cache-Control", "no-cache");
            if (c.getResponseCode() != 200) throw new Exception("HTTP " + c.getResponseCode());
            byte[] data;
            try (InputStream in = c.getInputStream()) {
                data = QuestionBank.readAll(in);
            }
            if (RadarStore.parse(new String(data, StandardCharsets.UTF_8), items) <= 0) throw new Exception("feed rỗng");
            File tmp = new File(ctx.getFilesDir(), RadarStore.FEED_FILE + ".tmp");
            try (FileOutputStream out = new FileOutputStream(tmp)) {
                out.write(data);
            }
            if (!tmp.renameTo(new File(ctx.getFilesDir(), RadarStore.FEED_FILE))) throw new Exception("không ghi được");
            RadarStore.prefs(ctx).edit().putLong("lastFetch", System.currentTimeMillis()).putLong("lastError", 0).apply();
        } catch (Exception e) {
            RadarStore.prefs(ctx).edit().putLong("lastError", System.currentTimeMillis()).apply();
            return -1;
        } finally {
            if (c != null) c.disconnect();
        }
        List<RadarItem> fresh = RadarStore.recordSeen(ctx, items);
        RadarStore.backfillKept(ctx, items);
        try {
            syncImages(ctx, items);
        } catch (Exception ignored) {
        }
        RadarNotifier.onFeed(ctx, items);
        RadarNotifier.scheduleMorningCheck(ctx);
        CyberWidget.refresh(ctx);
        return fresh.size();
    }

    /** Tải ảnh cho các tin đầu bảng chưa có ảnh, xoá ảnh của tin đã rời feed. */
    private static void syncImages(Context ctx, List<RadarItem> items) {
        File dir = new File(ctx.getFilesDir(), RadarStore.IMG_DIR);
        if (!dir.isDirectory() && !dir.mkdirs()) return;
        Set<String> keep = new HashSet<>();
        int n = 0;
        for (RadarItem it : items) {
            if (it.image == null) continue;
            keep.add(it.id);
            if (n++ >= MAX_IMAGES) continue;
            File dst = RadarStore.imageFile(ctx, it.id);
            File fail = new File(dir, it.id + ".fail");
            if (dst.exists() || fail.exists()) continue;
            if (!download(it.image, dst)) {
                try {
                    fail.createNewFile();
                } catch (Exception ignored) {
                }
            }
        }
        File[] files = dir.listFiles();
        if (files == null) return;
        for (File f : files) {
            String name = f.getName();
            int dot = name.indexOf('.');
            if (dot <= 0 || !keep.contains(name.substring(0, dot))) f.delete();
        }
    }

    /** Tải ảnh (chỉ https, tối đa 4 MB), thu nhỏ còn rộng 1080 px, lưu JPEG. */
    private static boolean download(String url, File dst) {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(8000);
            c.setReadTimeout(15000);
            c.setInstanceFollowRedirects(true);
            if (c.getResponseCode() != 200 || !"https".equals(c.getURL().getProtocol())) return false;
            ByteArrayOutputStream buf = new ByteArrayOutputStream();
            try (InputStream in = c.getInputStream()) {
                byte[] b = new byte[16384];
                int r;
                while ((r = in.read(b)) > 0) {
                    buf.write(b, 0, r);
                    if (buf.size() > MAX_IMAGE_BYTES) return false;
                }
            }
            byte[] data = buf.toByteArray();
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(data, 0, data.length, o);
            // Logo nhỏ phóng tràn thẻ sẽ vỡ hình: bỏ, để widget vẽ hoạ tiết
            if (o.outWidth < 480 || o.outHeight < 200) return false;
            int sample = 1;
            while (o.outWidth / (sample * 2) >= IMAGE_WIDTH) sample *= 2;
            BitmapFactory.Options d = new BitmapFactory.Options();
            d.inSampleSize = sample;
            Bitmap bm = BitmapFactory.decodeByteArray(data, 0, data.length, d);
            if (bm == null) return false;
            if (bm.getWidth() > IMAGE_WIDTH) {
                int h = Math.round(bm.getHeight() * (IMAGE_WIDTH / (float) bm.getWidth()));
                Bitmap s = Bitmap.createScaledBitmap(bm, IMAGE_WIDTH, Math.max(1, h), true);
                if (s != bm) bm.recycle();
                bm = s;
            }
            File tmp = new File(dst.getPath() + ".tmp");
            try (FileOutputStream out = new FileOutputStream(tmp)) {
                bm.compress(Bitmap.CompressFormat.JPEG, 82, out);
            }
            bm.recycle();
            return tmp.renameTo(dst);
        } catch (Exception e) {
            return false;
        } finally {
            if (c != null) c.disconnect();
        }
    }
}
