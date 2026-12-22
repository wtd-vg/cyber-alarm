package vn.wtd.cyberalarm;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;

import java.io.File;
import java.io.FileNotFoundException;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Cho launcher đọc ảnh bài gốc đã tải về để vẽ lên widget (ảnh lớn không gửi qua binder được).
 * Chỉ đọc, chỉ phục vụ file ảnh Radar tên đúng 12 ký tự hex, không cho đi ra ngoài thư mục ảnh.
 */
public class WidgetImageProvider extends ContentProvider {
    static final String AUTHORITY = "vn.wtd.cyberalarm.images";
    private static final Pattern ID = Pattern.compile("[0-9a-f]{12}");

    static Uri uri(String id) {
        return new Uri.Builder().scheme("content").authority(AUTHORITY).appendPath(id).build();
    }

    private static final Pattern SEED = Pattern.compile("[0-9a-f]{1,8}");
    private static final List<String> KINDS = java.util.Arrays.asList("job", "news", "talent", "event", "course", "lesson");

    /** Tranh vẽ sẵn cho tin không có ảnh: /scene/loại/seed. */
    static Uri scene(String kind, int seed) {
        return new Uri.Builder().scheme("content").authority(AUTHORITY).appendPath("scene")
                .appendPath(KINDS.contains(kind) ? kind : "news").appendPath(Integer.toHexString(seed)).build();
    }

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        if (!"r".equals(mode)) throw new SecurityException("chỉ đọc");
        List<String> seg = uri.getPathSegments();
        if (seg.size() == 3 && "scene".equals(seg.get(0)) && KINDS.contains(seg.get(1)) && SEED.matcher(seg.get(2)).matches()
                && getContext() != null) {
            File s = SceneArt.file(getContext(), "w", seg.get(1), (int) Long.parseLong(seg.get(2), 16));
            if (s == null) throw new FileNotFoundException();
            return ParcelFileDescriptor.open(s, ParcelFileDescriptor.MODE_READ_ONLY);
        }
        if (seg.size() != 1 || !ID.matcher(seg.get(0)).matches() || getContext() == null) {
            throw new FileNotFoundException();
        }
        File f = RadarStore.imageFile(getContext(), seg.get(0));
        if (!f.isFile()) throw new FileNotFoundException();
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override
    public String getType(Uri uri) {
        return "image/jpeg";
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] args, String sortOrder) {
        return null;
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        throw new UnsupportedOperationException();
    }

    @Override
    public int delete(Uri uri, String selection, String[] args) {
        return 0;
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] args) {
        return 0;
    }
}
