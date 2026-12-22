package vn.wtd.cyberalarm;

import java.text.Normalizer;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Đọc bài được chia sẻ từ Facebook, X… (chữ và link) rồi đoán tiêu đề, loại tin, hạn nộp.
 * Chỉ là đoán để điền sẵn, người dùng luôn sửa được trước khi lưu. Java thuần, thử bằng tools/preview/ShareParserTest.java.
 */
final class ShareParser {
    String url;      // https, đã bỏ đuôi theo dõi; null nếu bài không kèm link
    String source;   // Facebook, X, LinkedIn… hoặc tên miền
    String title = "";
    String body = "";
    String cat = "news";
    String deadline; // yyyy-MM-dd hoặc null

    private static final Pattern URL = Pattern.compile("https?://[^\\s<>\"]+", Pattern.CASE_INSENSITIVE);
    private static final Pattern DATE = Pattern.compile("(?<![\\d/.-])(\\d{1,2})\\s?[/.-]\\s?(\\d{1,2})(?:\\s?[/.-]\\s?(20\\d{2}|\\d{2}))?(?![\\d/])");
    private static final Pattern DATE_WORDS = Pattern.compile("(\\d{1,2})\\s+thang\\s+(\\d{1,2})(?:\\s*(?:nam|,|/)?\\s*(20\\d{2}))?");
    private static final Pattern DUE = Pattern.compile("(han|deadline|chot|truoc|den het|het ngay|ket thuc|dong don|nop ho so|nhan ho so|toi ngay|den ngay|until|before|due|apply by|closes?)");
    private static final Set<String> KEEP_CAPS = new HashSet<>(Arrays.asList("SOC", "CTF", "IT", "AI", "ATTT", "ANM", "ANTT", "VCS", "DFIR",
            "CV", "HN", "HCM", "TPHCM", "FPT", "VNPT", "CMC", "MB", "VIB", "VPBANK", "BIDV", "VNPAY", "VNG", "VSEC", "CEH", "OSCP", "CVE", "API", "SIEM",
            "EDR", "XDR", "TTS", "HR", "NCA", "A05", "BTL", "BTL86", "JD", "USTH", "PTIT", "HUST", "KMA", "HCMUT", "UIT", "THREAT", "VIN", "VINSOC", "VINCSS"));

    static ShareParser of(String text, String subject, LocalDate today) {
        ShareParser p = new ShareParser();
        String t = text == null ? "" : text.replace("\r", "");
        Matcher m = URL.matcher(t);
        while (m.find() && p.url == null) p.url = clean(m.group());
        p.source = sourceOf(p.url);
        p.body = URL.matcher(t).replaceAll(" ").replaceAll("[ \\t\\u00A0]+", " ").replaceAll(" ?\\n ?", "\n").replaceAll("\\n{3,}", "\n\n").trim();
        p.title = titleOf(p.body, subject);
        String flat = plain(p.body + "\n" + (subject == null ? "" : subject));
        p.cat = catOf(flat);
        p.deadline = deadlineOf(flat, today);
        return p;
    }

    /** Bỏ các đuôi theo dõi của Facebook, X và quảng cáo; đổi http thành https. */
    static String clean(String u) {
        u = u.replaceAll("[)\\].,;!?'”’]+$", "").replaceFirst("(?i)^http://", "https://");
        int q = u.indexOf('?');
        if (q < 0) return u;
        String host = hostOf(u), base = u.substring(0, q), frag = "";
        String query = u.substring(q + 1);
        int h = query.indexOf('#');
        if (h >= 0) query = query.substring(0, h);
        if (host.equals("x.com") || host.equals("twitter.com")) return base;
        StringBuilder keep = new StringBuilder();
        for (String kv : query.split("&")) {
            String k = kv.split("=", 2)[0].toLowerCase(Locale.ROOT);
            if (k.isEmpty() || k.startsWith("utm_") || k.startsWith("__") || k.equals("fbclid") || k.equals("mibextid") || k.equals("rdid")
                    || k.equals("share_url") || k.equals("igsh") || k.equals("gclid") || k.equals("ref") || k.equals("si")) continue;
            keep.append(keep.length() == 0 ? "?" : "&").append(kv);
        }
        return base + keep + frag;
    }

    static String hostOf(String u) {
        if (u == null) return "";
        String h = u.replaceFirst("(?i)^https?://", "").split("[/?#:]", 2)[0].toLowerCase(Locale.ROOT);
        return h.replaceFirst("^(www|m|mobile|web|l)\\.", "");
    }

    static String sourceOf(String u) {
        String h = hostOf(u);
        if (h.isEmpty()) return "Tự lưu";
        if (h.endsWith("facebook.com") || h.equals("fb.watch") || h.equals("fb.me") || h.equals("fb.com")) return "Facebook";
        if (h.equals("x.com") || h.equals("twitter.com") || h.equals("t.co")) return "X";
        if (h.endsWith("linkedin.com") || h.equals("lnkd.in")) return "LinkedIn";
        if (h.endsWith("threads.net") || h.endsWith("threads.com")) return "Threads";
        if (h.endsWith("instagram.com")) return "Instagram";
        if (h.equals("t.me")) return "Telegram";
        if (h.endsWith("tiktok.com")) return "TikTok";
        if (h.endsWith("youtube.com") || h.equals("youtu.be")) return "YouTube";
        return h;
    }

    /** Phần nội dung để hiện dưới tiêu đề: bỏ dòng đầu nếu nó chỉ nhắc lại tiêu đề, nhưng giữ nhãn như [HN]. Không còn gì thì trả về null. */
    static String summaryOf(String body, String title) {
        String b = body.trim();
        int nl = b.indexOf('\n');
        String first = nl < 0 ? b : b.substring(0, nl);
        // Dòng dài hơn thế thì tiêu đề đã bị cắt bớt, bỏ đi là mất chữ
        if (first.length() <= 110 && titleOf(first, null).equalsIgnoreCase(title.trim())) {
            StringBuilder labels = new StringBuilder();
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\[[^\\]]{1,24}\\]|#[\\p{L}\\p{N}_]+").matcher(first);
            while (m.find()) labels.append(m.group()).append(' ');
            b = (labels.toString().trim() + "\n" + (nl < 0 ? "" : b.substring(nl + 1))).trim();
        }
        return b.isEmpty() ? null : b.length() > 1500 ? b.substring(0, 1500) + "…" : b;
    }

    /** Dòng đầu tiên có nghĩa của bài, bỏ biểu tượng, hashtag; viết hoa cả câu thì đưa về chữ thường. */
    static String titleOf(String body, String subject) {
        String best = "";
        for (String raw : ((subject == null ? "" : subject + "\n") + body).split("\n")) {
            String s = raw.replaceAll("#[\\p{L}\\p{N}_]+", " ").replaceAll("[^\\p{L}\\p{N}\\p{P}\\s+&%$€₫]", " ")
                    .replaceAll("[\\*_~`|•·]+", " ").replaceAll("^\\s*(\\[[^\\]]{1,24}\\]\\s*)+", "").replaceAll("^[\\s\\p{P}]+", "").replaceAll("\\s+", " ").trim();
            s = s.replaceAll("^(?i)(hot|new|urgent|gấp|khẩn)\\s*[:!\\]-]+\\s*", "").replaceAll("[\\s\\-–:,(\\[]+$", "");
            int letters = 0;
            for (int i = 0; i < s.length(); i++) if (Character.isLetter(s.charAt(i))) letters++;
            if (letters < 8) continue;
            best = s;
            break;
        }
        if (best.isEmpty()) return "";
        best = calm(best);
        if (best.length() > 110) {
            int stop = best.indexOf(". ");
            if (stop >= 30 && stop <= 110) best = best.substring(0, stop);
            else {
                int cut = best.lastIndexOf(' ', 107);
                best = best.substring(0, cut > 40 ? cut : 107).replaceAll("[\\s\\p{P}]+$", "") + "…";
            }
        }
        return best;
    }

    /** "TUYỂN DỤNG THỰC TẬP SINH SOC" thành "Tuyển dụng thực tập sinh SOC". */
    private static String calm(String s) {
        int up = 0, low = 0;
        for (int i = 0; i < s.length(); i++) {
            if (Character.isUpperCase(s.charAt(i))) up++;
            else if (Character.isLowerCase(s.charAt(i))) low++;
        }
        if (up < 8 || up < low * 1.5) return s;
        StringBuilder b = new StringBuilder();
        for (String w : s.split(" ")) {
            String core = w.replaceAll("[^\\p{L}\\p{N}]", "");
            b.append(b.length() == 0 ? "" : " ").append(KEEP_CAPS.contains(core) ? w : w.toLowerCase(Locale.forLanguageTag("vi")));
        }
        for (int i = 0; i < b.length(); i++) {
            if (Character.isLetter(b.charAt(i))) {
                b.setCharAt(i, Character.toUpperCase(b.charAt(i)));
                break;
            }
        }
        return b.toString();
    }

    static String catOf(String flat) {
        int job = hits(flat, "tuyen dung", "tuyen thuc tap", "tuyen nhan", "dang tuyen", "can tuyen", "tuyen \\d", "ung tuyen", "thuc tap sinh", "intern\\b", "internship",
                "fresher", "junior", "hiring", "recruit", "gui cv", "\\bcv\\b", "\\bjd\\b", "luong", "phuc loi", "mo ta cong viec");
        int talent = hits(flat, "\\bctf\\b", "cuoc thi", "hoc bong", "hackathon", "bug bounty", "vong loai", "chung ket", "dang ky doi", "tai nang", "giai thuong", "scholarship");
        int event = hits(flat, "hoi thao", "webinar", "su kien", "meetup", "conference", "toa dam", "dien gia", "speaker", "workshop", "talkshow");
        int course = hits(flat, "khoa hoc", "\\bcourse", "khai giang", "lop hoc", "giang vien", "hoc vien", "training", "chung chi", "lo trinh hoc");
        int top = Math.max(Math.max(job, talent), Math.max(event, course));
        if (top == 0) return "news";
        if (talent == top) return "talent";
        if (job == top) return "job";
        return event == top ? "event" : "course";
    }

    private static int hits(String s, String... pats) {
        int n = 0;
        for (String p : pats) if (Pattern.compile(p).matcher(s).find()) n++;
        return n;
    }

    /** Ngày nằm ngay sau một chữ kiểu "hạn nộp", "trước", "đến hết". Nhiều ngày thì lấy ngày muộn nhất. Ngày đã qua thì bỏ. */
    static String deadlineOf(String flat, LocalDate today) {
        LocalDate best = null;
        for (Pattern pat : new Pattern[]{DATE, DATE_WORDS}) {
            Matcher m = pat.matcher(flat);
            while (m.find()) {
                String before = flat.substring(Math.max(0, m.start() - 42), m.start());
                // Chữ "hạn" phải nằm cùng câu với ngày. Dòng trên kết thúc bằng dấu hai chấm thì coi như cùng câu
                int cut = Math.max(before.lastIndexOf(". "), before.lastIndexOf("; "));
                int nl = before.lastIndexOf('\n');
                if (nl > 0 && before.charAt(nl - 1) != ':') cut = Math.max(cut, nl);
                if (cut >= 0) before = before.substring(cut + 1);
                if (!DUE.matcher(before).find()) continue;
                LocalDate d = date(m.group(1), m.group(2), m.group(3), today);
                if (d == null || d.isBefore(today)) continue;
                if (best == null || d.isAfter(best)) best = d;
            }
        }
        return best == null ? null : best.toString();
    }

    private static LocalDate date(String d, String m, String y, LocalDate today) {
        try {
            int year = y == null ? today.getYear() : Integer.parseInt(y.length() == 2 ? "20" + y : y);
            LocalDate r = LocalDate.of(year, Integer.parseInt(m), Integer.parseInt(d));
            // Bài tháng 12 ghi "hạn 05/01" là nói năm sau
            if (y == null && r.isBefore(today.minusDays(60))) r = r.plusYears(1);
            return r.isAfter(today.plusDays(400)) ? null : r;
        } catch (Exception e) {
            return null;
        }
    }

    /** Bỏ dấu, chữ thường, giữ xuống dòng. */
    static String plain(String s) {
        s = Normalizer.normalize(s.replace('đ', 'd').replace('Đ', 'D'), Normalizer.Form.NFKD).replaceAll("\\p{Mn}+", "");
        return s.toLowerCase(Locale.ROOT);
    }
}
