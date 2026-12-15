# Cyber Alarm: bối cảnh cho Claude Code

Trả lời người dùng bằng **tiếng Việt**, thân mật, đi thẳng vào việc. Người dùng là sinh viên an ninh mạng (GitHub: `wtd-vg`), dùng **Xiaomi/Redmi/POCO**, máy tính Windows (Legion 5).

## App này là gì

Báo thức Android kiểu Alarmy: muốn tắt chuông phải **trả lời đúng 3 câu an ninh mạng liên tiếp** (sai một câu là đếm lại), **không có snooze**.

Những gì người dùng đã chốt:
- 3 câu đúng liên tiếp, không snooze.
- Câu hỏi = kho offline cài sẵn (152 câu) + câu mới mỗi ngày soạn từ tin an ninh mạng, app tự tải về.
- Độ khó vừa, bám tin tức. Chủ đề quan tâm: pentest/red team, SOC/blue team/DFIR, CTF, malware/reverse.

## Trạng thái hiện tại (15/12/2026)

- ✅ Code xong: Java thuần, không thư viện ngoài, AGP 8.7.3, compileSdk 35, minSdk 26. Đã soát cú pháp bằng javac, **CHƯA từng build với Android SDK**, nên lần build đầu có thể còn lỗi cần sửa.
- ✅ Kho 152 câu: nguồn ở `tools/bank_*.py`, chạy `python3 tools/build_questions.py` để tạo `app/src/main/assets/questions.json`. Mọi câu đều qua `tools/validate.py`.
- ✅ `questions/daily.json`: 6 câu mẫu từ tin ngày 15/12.
- ✅ Workflow `.github/workflows/build.yml`: mỗi lần push vào main sẽ build APK release và đăng lên GitHub Releases. Link cố định: `https://github.com/wtd-vg/cyber-alarm/releases/latest/download/CyberAlarm.apk`
- ⏳ **Repo GitHub chưa có.** Đây là việc đầu tiên phải làm.

## Việc tiếp theo, theo thứ tự

1. **Tạo repo và đẩy code** (repo phải Public, vì app tải `daily.json` qua raw.githubusercontent.com mà không đăng nhập):
   ```bash
   gh auth status
   gh repo create wtd-vg/cyber-alarm --public --source . --push
   ```
2. **Theo dõi build**, sửa lỗi cho tới khi xanh:
   ```bash
   gh run watch
   gh run view --log-failed
   ```
   Không có Android SDK trên máy thì cứ sửa → push → đọc log. Nếu máy có Android SDK (thư mục `~/.android` đã có) thì build tại chỗ cho nhanh: `gradle assembleRelease`.
3. **Tải APK và thử**:
   ```bash
   gh release download --pattern CyberAlarm.apk --clobber
   ```
   Có thể thử trên giả lập MuMu (máy có cài) bằng `adb connect 127.0.0.1:7555` rồi `adb install -r CyberAlarm.apk`. Hoặc cắm điện thoại Xiaomi, bật USB debugging.
   Kiểm tra: đặt báo thức → bấm "Thử báo thức sau 10 giây" → khoá màn hình → phải reo và hiện quiz; Back và nút âm lượng không tắt được; trả lời đúng 3 câu liên tiếp thì tắt.
4. **Tác vụ soạn câu mới mỗi đêm** (chưa làm): tạo một scheduled task của Claude (hoặc GitHub Action có Anthropic API key) chạy khoảng 22:00 giờ VN, làm các bước:
   - Tìm tin an ninh mạng trong ngày (The Hacker News, BleepingComputer, khonggianmang.vn, CTFtime…).
   - Soạn khoảng 8–10 câu tiếng Việt mức vừa theo đúng schema bên dưới. Đáp án đúng đặt ở `answer`; app tự đảo thứ tự nên **không** dùng đáp án kiểu "tất cả đều đúng" hay "đáp án A".
   - Giữ các câu của 7 ngày gần nhất, xoá câu cũ hơn.
   - Chạy `python3 tools/validate.py questions/daily.json --daily`; có lỗi thì sửa, không push file lỗi.
   - Commit rồi push lên main. Workflow build bỏ qua thư mục `questions/**`, nên push câu hỏi không build lại APK.
5. **Tăng cường bảo mật (tuỳ chọn)**: `app/cyberalarm.keystore` (mật khẩu `cyberalarm`) đang nằm trong repo public, nghĩa là ai cũng ký được bản APK "cập nhật" giả. Rủi ro thấp với app cá nhân. Muốn chặt hơn: base64 keystore vào GitHub Secret, giải mã ra trong workflow, đọc mật khẩu từ biến môi trường, rồi xoá keystore khỏi repo. **Phải giữ nguyên keystore hiện tại**, đổi khoá là không cài đè được bản cũ.

## Schema `questions/daily.json`

```json
{
  "version": 1,
  "updated": "2026-12-15T22:00:00+07:00",
  "questions": [
    {
      "id": "d20261215-01",
      "date": "2026-12-15",
      "topic": "web|network|pentest|soc|dfir|ctf|crypto|reverse|malware|linux|news",
      "q": "Câu hỏi (≤ 320 ký tự)",
      "options": ["2–6 đáp án, mỗi đáp án ≤ 140 ký tự"],
      "answer": 0,
      "explain": "Giải thích ngắn, không nhắc chữ cái A/B/C/D",
      "source": "https://link-bai-goc hoặc null"
    }
  ]
}
```

## Kiến trúc app (`app/src/main/java/vn/wtd/cyberalarm/`)

| File | Vai trò |
|---|---|
| `MainActivity` | Danh sách báo thức, nút thử 10 giây, checklist quyền (có mục riêng cho MIUI/HyperOS), thống kê |
| `AlarmScheduler` | `AlarmManager.setAlarmClock`, đặt lại sau reboot (`BootReceiver`) |
| `AlarmReceiver` → `AlarmService` | Foreground service: chuông to dần (STREAM_ALARM, tự đẩy âm lượng lên max), rung, mở lại `AlarmActivity` mỗi giây nếu người dùng thoát ra |
| `AlarmActivity` | Màn hình quiz: chặn Back và phím âm lượng, chạm màn hình thì hạ chuông 15 giây để đọc câu, xong thì hiện màn ôn lại |
| `QuestionBank` | Chọn câu: khoảng 35% hỏi lại câu từng sai → câu mới chưa gặp → câu kho chưa gặp → câu gặp lâu nhất; đảo thứ tự đáp án |
| `DailyFetcher` + `FetchJobService` | Tải `daily.json` mỗi 4 giờ và khi mở app |
| `StatsStore` | Chuỗi ngày dậy đúng giờ, tỉ lệ đúng |

Giới hạn đã biết: không chặn được Buộc dừng / gỡ app / tắt nguồn. Chuông tự dừng sau 60 phút để an toàn. Mở activity từ nền trên MIUI cần quyền "Hiện trên ứng dụng khác" và "Mở cửa sổ mới khi chạy trong nền".

## Dự án khác đang chờ: Radar Cyber (chưa bắt đầu code)

Theo dõi tin an ninh mạng VN và quốc tế (tuyển dụng, tin tức, săn tài năng/CTF, khoá học, hội thảo). Người dùng đã chốt:
- Claude chạy theo lịch, mỗi giờ từ 7h đến 23h. Còn nhiều hạn mức nên không cần tiết kiệm.
- Email tóm tắt lúc 7h và 21h.
- Tin gấp gửi Telegram qua GitHub: Claude ghi vào repo `radar-cyber` (private), GitHub Action đọc secrets `TELEGRAM_BOT_TOKEN` và `TELEGRAM_CHAT_ID` rồi gửi.
- Lọc tuyển dụng: thực tập, fresher, junior; Hà Nội/miền Bắc hoặc remote/nước ngoài.
- Facebook không quét được (cần đăng nhập, cào FB vi phạm điều khoản).
- Người dùng đã được hướng dẫn tạo bot Telegram và repo, nhưng chưa xác nhận đã làm xong.
