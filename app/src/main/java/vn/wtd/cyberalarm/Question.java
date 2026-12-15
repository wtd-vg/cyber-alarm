package vn.wtd.cyberalarm;

/** Một câu trắc nghiệm. */
public class Question {
    public String id;
    public String topic;
    public String q;
    public String[] options;
    public int answer;
    public String explain;
    /** Link bài gốc (câu từ tin tức), có thể null */
    public String source;
    /** Ngày soạn (câu mới mỗi ngày), dạng yyyy-MM-dd */
    public String date;
    public boolean daily;
}
