package vn.wtd.cyberalarm;

/** Một bài học: đoạn kiến thức ngắn và vài câu hỏi phải gõ đáp án. */
public class Lesson {
    public String id;
    public String topic;
    public String title;
    /** Đoạn kiến thức; code đặt giữa hai dấu ` */
    public String body;
    /** Link bài gốc (bài từ tin tức), có thể null */
    public String source;
    /** Ngày soạn (bài mới mỗi ngày), dạng yyyy-MM-dd */
    public String date;
    public boolean daily;
    public Item[] items;

    /** Một câu hỏi gõ đáp án. */
    public static class Item {
        public String q;
        /** Các cách viết được chấp nhận; cách đầu tiên là đáp án chuẩn để hiển thị */
        public String[] answers;
        /** Gợi ý soạn sẵn, có thể null */
        public String hint;
        public String explain;
    }
}
