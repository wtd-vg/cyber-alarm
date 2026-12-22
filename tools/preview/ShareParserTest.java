package vn.wtd.cyberalarm;

import java.time.LocalDate;

/**
 * javac -d build/preview app/src/main/java/vn/wtd/cyberalarm/ShareParser.java tools/preview/ShareParserTest.java
 * java -cp build/preview vn.wtd.cyberalarm.ShareParserTest
 */
public final class ShareParserTest {
    static final LocalDate T = LocalDate.of(2026, 12, 22);
    static int bad = 0;

    static void eq(String what, Object want, Object got) {
        boolean ok = want == null ? got == null : want.equals(got);
        if (!ok) bad++;
        System.out.println((ok ? "ĐẠT  " : "HỎNG ") + what + (ok ? "" : "\n       muốn: " + want + "\n       được: " + got));
    }

    public static void main(String[] a) {
        ShareParser p = ShareParser.of("https://www.facebook.com/share/p/1AbCdEf/?mibextid=wwXIfr", null, T);
        eq("Facebook chỉ đưa link: bỏ đuôi theo dõi", "https://www.facebook.com/share/p/1AbCdEf/", p.url);
        eq("  nhận ra Facebook", "Facebook", p.source);
        eq("  không bịa tiêu đề", "", p.title);
        eq("  không bịa hạn", null, p.deadline);

        p = ShareParser.of("🔥🔥 [HN] TUYỂN DỤNG THỰC TẬP SINH SOC TẠI VNPT 🔥🔥\n\nMô tả công việc: giám sát SIEM, phân tích log.\n📌 Hạn nộp hồ sơ: 05/01\n📩 Gửi CV về: hr@example.com\n#tuyendung #soc", null, T);
        eq("bài tuyển dụng viết hoa: tiêu đề", "Tuyển dụng thực tập sinh SOC tại VNPT", p.title);
        eq("  loại", "job", p.cat);
        eq("  hạn 05/01 là năm sau", "2027-01-05", p.deadline);
        eq("  không có link", null, p.url);

        p = ShareParser.of("Cuộc thi CTF dành cho sinh viên 2027 chính thức mở đăng ký!\nThời gian đăng ký: từ 20/12/2026 đến hết 31/12/2026. Vòng loại 10/01/2027.\nhttps://ctf.example.vn/dang-ky?utm_source=fb&id=7", null, T);
        eq("cuộc thi: loại", "talent", p.cat);
        eq("  hạn đăng ký, không nhầm ngày vòng loại", "2026-12-31", p.deadline);
        eq("  giữ tham số thật, bỏ utm", "https://ctf.example.vn/dang-ky?id=7", p.url);
        eq("  nguồn là tên miền", "ctf.example.vn", p.source);

        p = ShareParser.of("ALERT: We are seeing exploitation attempts of CVE-2026-142748. Patch now https://x.com/Shadowserver/status/2130669084396199994?t=abc&s=19", null, T);
        eq("bài X: link gọn", "https://x.com/Shadowserver/status/2130669084396199994", p.url);
        eq("  nguồn", "X", p.source);
        eq("  loại", "news", p.cat);
        eq("  CVE không bị đọc thành ngày", null, p.deadline);

        p = ShareParser.of("Webinar: Hành trình trở thành SOC Analyst\nDiễn giả: anh Nam, chị Hà\n20h00 ngày 28/12\nĐăng ký trước 27 tháng 12 năm 2026 nhé cả nhà", null, T);
        eq("webinar: loại", "event", p.cat);
        eq("  hạn viết bằng chữ", "2026-12-27", p.deadline);

        p = ShareParser.of("Bên mình đang tìm 2 bạn intern pentest, onsite Cầu Giấy, lương 5-7tr, deadline 25.12.26, inbox mình nhé", null, T);
        eq("bài viết kiểu nói chuyện: loại", "job", p.cat);
        eq("  hạn dạng 25.12.26", "2026-12-25", p.deadline);

        p = ShareParser.of("Hạn nộp: 10/12/2026. Tuyển SOC fresher", null, T);
        eq("hạn đã qua thì bỏ", null, p.deadline);

        p = ShareParser.of("Khai giảng khóa học Digital Forensics cơ bản cho người mới bắt đầu, học online buổi tối, có giảng viên kèm cặp từng bạn và cấp chứng chỉ cuối khóa. Liên hệ để biết thêm chi tiết nha", null, T);
        eq("khoá học: loại", "course", p.cat);
        eq("  tiêu đề dài được cắt gọn", true, p.title.length() <= 111 && p.title.endsWith("…"));
        System.out.println("     " + p.title);
        p = ShareParser.of("Tuyển Fresher SOC\nHạn nhận hồ sơ:\n30/12/2026", null, T);
        eq("hạn nằm ở dòng dưới", "2026-12-30", p.deadline);
        eq("tóm tắt không lặp tiêu đề, giữ nhãn", "[HN]\nLương 7tr", ShareParser.summaryOf("🔥 [HN] TUYỂN SOC FRESHER 🔥\nLương 7tr", "Tuyển SOC fresher"));
        eq("  chỉ có tiêu đề thì không có tóm tắt", null, ShareParser.summaryOf("Cuộc thi CTF sinh viên", "Cuộc thi CTF sinh viên"));
        eq("  tiêu đề tự đặt thì giữ nguyên nội dung", "Tuyển SOC fresher\nLương 7tr", ShareParser.summaryOf("Tuyển SOC fresher\nLương 7tr", "Nộp thử chỗ này"));
        String dai = "Khai giảng khóa học Digital Forensics cơ bản cho người mới bắt đầu, học online buổi tối, có giảng viên kèm cặp từng bạn và cấp chứng chỉ";
        eq("  dòng đầu dài thì không cắt mất chữ", dai, ShareParser.summaryOf(dai, ShareParser.titleOf(dai, null)));
        System.out.println(bad == 0 ? "TẤT CẢ ĐẠT" : bad + " HỎNG");
        System.exit(bad == 0 ? 0 : 1);
    }
}
