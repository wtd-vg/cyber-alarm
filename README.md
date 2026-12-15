# Cyber Alarm ⏰🛡️

Báo thức Android kiểu Alarmy cho dân an ninh mạng: **chỉ tắt được khi trả lời đúng 3 câu liên tiếp**, không có nút báo lại.

- 152 câu có sẵn trong app (web, mạng, pentest, SOC, DFIR, CTF, mật mã, reverse, malware, Linux), chạy cả khi mất mạng.
- Mỗi đêm có thêm câu mới soạn từ tin an ninh mạng trong ngày (`questions/daily.json`), app tự tải về.
- Câu trả lời sai sẽ được hỏi lại vào các buổi sau.
- Chuông to dần, nút Back và nút âm lượng không tắt được; thoát ra màn hình chính thì app tự mở lại (khi đã cấp quyền "Hiện trên ứng dụng khác").

## Cài đặt

1. Trên điện thoại, mở: **https://github.com/wtd-vg/cyber-alarm/releases/latest/download/CyberAlarm.apk**
2. Mở file vừa tải, cho phép "Cài ứng dụng không rõ nguồn gốc" khi được hỏi.
3. Mở app, bấm từng nút **Bật** trong mục "Để báo thức chắc chắn reo" cho tới khi tất cả có dấu ✅.
4. Bấm **Thử báo thức sau 10 giây**, khoá màn hình, chờ nó reo.

### Riêng Xiaomi / Redmi / POCO (HyperOS, MIUI)

MIUI rất hay tự tắt app chạy nền. Bắt buộc làm đủ:

- **Tự khởi động**: bật cho Cyber Alarm (nút "Mở" trong app).
- **Quyền khác**: bật "Hiện trên màn hình khoá" và "Mở cửa sổ mới khi chạy trong nền".
- **Tiết kiệm pin**: chọn **Không hạn chế**.
- **Khoá app trong đa nhiệm**: mở đa nhiệm, giữ thẻ Cyber Alarm, bấm biểu tượng ổ khoá.

## Giới hạn

App không chặn được việc vào Cài đặt bấm **Buộc dừng**, gỡ app hay tắt nguồn (muốn vậy phải root). Để an toàn, chuông tự dừng sau 60 phút.

## Cấu trúc

| Thư mục | Nội dung |
|---|---|
| `app/` | Mã nguồn Android (Java thuần, không thư viện ngoài) |
| `questions/daily.json` | Câu mới mỗi ngày |
| `tools/` | Kho câu hỏi gốc và script kiểm tra (`python3 tools/validate.py questions/daily.json --daily`) |
| `.github/workflows/build.yml` | GitHub Actions tự build APK mỗi lần đổi code |
