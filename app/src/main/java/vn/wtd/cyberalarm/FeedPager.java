package vn.wtd.cyberalarm;

import android.content.Context;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;

/**
 * Feed dọc kiểu allin: mỗi trang cao đúng bằng màn hình, vuốt lên/xuống một lần là sang đúng một trang.
 * Dựng trên ScrollView có sẵn của Android (không thư viện ngoài): chặn fling tự do, tự bắt dính vào trang gần nhất.
 */
final class FeedPager extends ScrollView {
    interface OnPage {
        void onPage(int index);
    }

    /** Dựng trang khi sắp cần tới, bỏ đi khi đã lướt xa. */
    interface Factory {
        View create(int index);

        void drop(int index);
    }

    private static final int KEEP = 2;
    private Factory factory;

    private final LinearLayout column;
    private OnPage listener;
    private int page = 0;
    private int startPage = 0;
    private boolean flung = false;

    FeedPager(Context c) {
        super(c);
        setVerticalScrollBarEnabled(false);
        setOverScrollMode(OVER_SCROLL_NEVER);
        setFillViewport(true);
        column = new LinearLayout(c);
        column.setOrientation(LinearLayout.VERTICAL);
        addView(column, new LayoutParams(-1, -2));
    }

    void setOnPage(OnPage l) {
        listener = l;
    }

    int page() {
        return page;
    }

    /** Thay toàn bộ trang, rồi nhảy tới trang start (không có hiệu ứng). */
    void setPages(int count, int start, Factory f) {
        column.removeAllViews();
        factory = f;
        int h = Math.max(1, getHeight());
        for (int i = 0; i < count; i++) {
            column.addView(new FrameLayout(getContext()), new LinearLayout.LayoutParams(-1, h));
        }
        page = clamp(start);
        fill();
        post(() -> {
            scrollTo(0, page * Math.max(1, getHeight()));
            if (listener != null) listener.onPage(page);
        });
    }

    private void fill() {
        if (factory == null) return;
        for (int i = 0; i < column.getChildCount(); i++) {
            FrameLayout holder = (FrameLayout) column.getChildAt(i);
            boolean near = Math.abs(i - page) <= KEEP;
            if (near && holder.getChildCount() == 0) {
                holder.addView(factory.create(i), new FrameLayout.LayoutParams(-1, -1));
            } else if (!near && holder.getChildCount() > 0) {
                holder.removeAllViews();
                factory.drop(i);
            }
        }
    }

    void jumpTo(int p) {
        page = clamp(p);
        fill();
        scrollTo(0, page * Math.max(1, getHeight()));
        if (listener != null) listener.onPage(page);
    }

    /**
     * Đặt chiều cao trang ngay trong lúc đo. Trước đây đặt trong onSizeChanged, tức là giữa lúc đang xếp chỗ,
     * Android bỏ qua yêu cầu đó: lần đầu mở app mọi trang chỉ cao 1 pixel và màn hình đen thui.
     */
    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int h = MeasureSpec.getSize(heightSpec);
        if (h > 0) {
            boolean changed = false;
            for (int i = 0; i < column.getChildCount(); i++) {
                ViewGroup.LayoutParams lp = column.getChildAt(i).getLayoutParams();
                if (lp.height != h) {
                    lp.height = h;
                    column.getChildAt(i).forceLayout();
                    changed = true;
                }
            }
            if (changed) column.forceLayout();
        }
        super.onMeasure(widthSpec, heightSpec);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (h > 0 && h != oldh) post(() -> scrollTo(0, page * h));
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
            flung = false;
            startPage = Math.round(getScrollY() / (float) Math.max(1, getHeight()));
        }
        return super.dispatchTouchEvent(e);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int a = e.getActionMasked();
        boolean r = super.onTouchEvent(e);
        if ((a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) && !flung) {
            int h = Math.max(1, getHeight());
            int offset = getScrollY() - startPage * h;
            int target = startPage;
            if (offset > h * 0.18f) target = startPage + 1;
            else if (offset < -h * 0.18f) target = startPage - 1;
            snapTo(target);
        }
        return r;
    }

    /** Vuốt nhanh: sang đúng một trang theo hướng vuốt, không trôi qua nhiều trang. */
    @Override
    public void fling(int velocityY) {
        flung = true;
        snapTo(startPage + (velocityY > 0 ? 1 : -1));
    }

    private void snapTo(int target) {
        target = clamp(target);
        boolean changed = target != page;
        page = target;
        if (changed) fill();
        smoothScrollTo(0, target * Math.max(1, getHeight()));
        if (changed && listener != null) listener.onPage(page);
    }

    private int clamp(int p) {
        return Math.max(0, Math.min(p, column.getChildCount() - 1));
    }
}
