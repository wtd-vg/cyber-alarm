# Cyber Alarm

Báo thức Android cho dân an ninh mạng, kèm Radar tin tức và việc làm.

**Giao diện học theo allin:** mở app là vào thẳng feed toàn màn hình. Mỗi trang là một tin Radar hoặc một bài học: ảnh bài gốc tràn màn hình, tin không có ảnh thì app tự vẽ một bức phong cảnh riêng (phố đêm, hồ có tháp, cầu dây văng cho việc làm; hải đăng, bão biển cho tin tức; lều, nhà gỗ cho bài học), tiêu đề chữ đậm lớn, bong bóng hạn chót và địa điểm, nút Lưu, Đọc, Gửi xếp dọc bên phải. Chạm vào tin để đọc trọn tóm tắt tại chỗ, bấm Đọc để mở bài gốc, vuốt lên để sang trang sau. Nút đồng hồ ở góc trên mở bảng báo thức trượt lên, gồm danh sách báo thức, quyền cần bật, cài đặt Radar, bài học và thành tích.

**Báo thức kiểu lab:** muốn tắt chuông phải làm xong 3 phần. Mỗi phần là một bài đọc ngắn, kèm 2 câu hỏi phải gõ đúng đáp án (giống TryHackMe). Đáp án luôn nằm ngay trong bài, không có nút báo lại.

- Bài đọc từng đoạn: đoạn đang đọc sáng rõ, đoạn khác mờ đi, chạm để đọc tiếp. Đọc hết mới hiện câu hỏi. Gõ đúng câu nào thì chữ đáp án trong bài được tô nền xanh.

- 102 bài có sẵn trong app (web, mạng, pentest, SOC, DFIR, CTF, mật mã, reverse, malware, Linux, cloud), dùng được cả khi mất mạng.
- Mỗi tối có thêm 3–5 bài mới soạn từ tin an ninh mạng trong ngày (`questions/lessons.json`). App tự tải về, nên tin hôm nay thành bài báo thức sáng mai.
- Gõ sai nhiều thì hiện gợi ý, sau đó lộ dần chữ đầu của đáp án. Bài phải gõ sai sẽ được ôn lại vào các buổi sau.
- Xoay máy, tắt màn hình, app bị hệ thống tắt hay cả khởi động lại máy cũng không làm mất lần reo đang dở.
- Nghỉ lễ thì bấm **Bỏ qua lần này** trong bảng báo thức: chỉ lần reo sắp tới im lặng, các ngày sau vẫn reo, chuỗi ngày không bị đứt.
- Chuông to dần. Nút Back và nút âm lượng không tắt được chuông. Thoát ra màn hình chính thì app tự mở lại, nếu đã cấp quyền "Hiện trên ứng dụng khác".

**Radar Cyber:** theo dõi 5 mục ở Việt Nam và quốc tế: tuyển dụng (thực tập, fresher, junior), tin tức, săn tài năng (CTF, cuộc thi, học bổng, bug bounty), khoá học, hội thảo và sự kiện.

- Tab trên cùng: Cho bạn (tin chưa đọc lên trước, xen bài học), từng mục, Việt Nam, Quốc tế, Đã lưu. Xem một tin quá 1,5 giây thì tính là đã đọc. Tin có hạn chót hiện số ngày còn lại.
- Tin gấp được báo ngay: việc hợp với bạn vừa đăng, hạn chót còn dưới 3 ngày, lỗ hổng đang bị khai thác. Từ 23h đến 7h máy không kêu.
- Tin đã lưu được nhắc lúc 8h sáng, trước hạn chót 1 ngày.
- Thấy bài hay trên Facebook hay X thì bấm **Chia sẻ**, chọn **Cyber Alarm**. App tự đọc tên bài, loại tin, hạn nộp rồi cất vào Đã lưu. Facebook thường chỉ gửi đường link, lúc đó bạn chép nội dung bài rồi bấm **Dán nội dung đã chép**.
- Tắt chuông xong sẽ thấy **bản tin sáng**: 5 tin đáng đọc nhất từ tối qua và các hạn chót trong 3 ngày tới.

**Widget màn hình chính:** chồng thẻ lớn, vuốt để lật như ảnh trên Locket. Thẻ gồm tin Radar có ảnh bài gốc, bài học hôm nay, giờ báo thức kế tiếp kèm chuỗi ngày dậy đúng giờ. Màu nền đổi theo giờ trong ngày. Mặc định vuông 4x4, kéo nhỏ còn 4x2 thì thẻ tự gọn lại.

## Cài đặt

1. Trên điện thoại, mở: **https://github.com/wtd-vg/cyber-alarm/releases/latest/download/CyberAlarm.apk**
2. Mở file vừa tải. Khi được hỏi, cho phép trình duyệt "Cài ứng dụng không rõ nguồn gốc".
3. Mở app, cho phép gửi thông báo. Bấm nút đồng hồ ở góc trên (hoặc dòng đỏ "Còn … quyền chưa bật"), trong mục "Để báo thức chắc chắn reo" bấm từng mục chưa bật cho tới khi đủ 5 quyền.
4. Trong bảng đó bấm **Thử báo thức sau 10 giây**, khoá màn hình rồi chờ chuông reo.
5. Thêm widget: giữ tay lên chỗ trống trên màn hình chính, chọn **Tiện ích** (Widgets), tìm Cyber Alarm và kéo ra.

Cài bản mới thì làm lại bước 1 và 2: app được cài đè, giữ nguyên báo thức và dữ liệu.

### Riêng Xiaomi / Redmi / POCO (HyperOS, MIUI)

HyperOS rất hay tự tắt app chạy nền. Phải bật đủ các mục sau, nếu không chuông có thể không reo:

- **Tự khởi động**: bật cho Cyber Alarm (nút "Mở" trong app).
- **Quyền khác**: bật "Hiện trên màn hình khoá" và "Mở cửa sổ mới khi chạy trong nền".
- **Tiết kiệm pin**: chọn **Không hạn chế**.
- **Khoá app trong đa nhiệm**: mở đa nhiệm, giữ thẻ Cyber Alarm, bấm biểu tượng ổ khoá.
- **Thông báo**: Cài đặt → Thông báo → Cyber Alarm → bật kênh "Radar gấp", cho phép hiện trên màn hình khoá và hiện dạng nổi.

Cài qua USB bằng `adb install` thì phải bật thêm "Cài đặt qua USB" trong Tuỳ chọn nhà phát triển.

## Giới hạn

App không chặn được việc vào Cài đặt bấm **Buộc dừng**, gỡ app hay tắt nguồn (muốn vậy phải root). Để an toàn, chuông tự dừng sau 60 phút.

## Dữ liệu cập nhật thế nào

Một tác vụ Claude chạy trên cloud 3 lượt mỗi ngày (5h30, 12h30, 21h30), làm theo `radar/AGENT_PROMPT.md`:

1. Tìm tin mới từ các nguồn đã kiểm tra, ghi vào `radar/feed.json`, chạy `tools/validate_radar.py` rồi push.
2. Lượt 5h30 và 21h30 viết thêm bản tóm tắt các tin mới.
3. Lượt 21h30 soạn bài học mới vào `questions/lessons.json`, chạy `tools/validate_lessons.py --daily`.

App tải cả hai file qua raw.githubusercontent.com mỗi giờ và mỗi lần mở app. Mất mạng hay file mới bị hỏng thì app dùng bản đã lưu lần trước. Push dữ liệu không làm build lại APK.

## Cấu trúc

| Thư mục | Nội dung |
|---|---|
| `app/` | Mã nguồn Android (Java thuần, không thư viện ngoài) |
| `questions/lessons.json` | Bài học mới mỗi ngày, giữ 7 ngày gần nhất |
| `radar/feed.json` | Tin Radar, tối đa 300 tin, giữ 30 ngày |
| `radar/AGENT_PROMPT.md` | Hướng dẫn đầy đủ cho tác vụ cập nhật 3 lượt mỗi ngày |
| `tools/` | Kho bài gốc (`lessons_bank.py` → `build_lessons.py`) và các script kiểm tra |
| `.github/workflows/build.yml` | GitHub Actions tự build APK mỗi lần đổi code |
