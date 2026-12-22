# Cyber Alarm: bối cảnh cho Claude Code

Trả lời người dùng bằng **tiếng Việt**, thân mật, đi thẳng vào việc. Người dùng là sinh viên an ninh mạng (GitHub: `wtd-vg`), dùng **Xiaomi/Redmi/POCO**, máy tính Windows (Legion 5).

## App này là gì

1. **Báo thức kiểu lab** (thay cho trắc nghiệm cũ): muốn tắt chuông phải làm xong **3 phần**. Mỗi phần là một bài đọc ngắn kèm **2 câu phải gõ đáp án**, giống TryHackMe. Đáp án luôn nằm trong bài. Không có snooze.
2. **Radar Cyber**: tin tuyển dụng, tin tức, săn tài năng, khoá học, sự kiện an ninh mạng ở VN và quốc tế. Có thông báo tin gấp và bản tin sáng sau khi tắt chuông.
3. **Widget kiểu Locket** trên màn hình chính: chồng thẻ vuốt lật, trộn tin Radar có ảnh, bài học hôm nay và giờ báo thức.

Những gì người dùng đã chốt:
- 3 phần, mỗi phần 2 câu gõ đáp án, không snooze.
- Chủ đề quan tâm: pentest/red team, SOC/blue team/DFIR, CTF, malware/reverse.
- Lọc việc làm: thực tập, fresher, junior; Hà Nội/miền Bắc hoặc remote/nước ngoài.
- Nội dung mới do tác vụ Claude trên cloud soạn (không dùng API key riêng).
- **Bỏ Telegram**: tin gấp báo bằng thông báo ngay trong app (kênh "Radar gấp"), không cần bot, repo riêng hay secrets.
- Không quét Facebook (phải đăng nhập, cào FB vi phạm điều khoản). X thì chỉ tìm qua WebSearch (`allowed_domains: ["x.com"]`), không dùng API trả tiền. Mastodon và Bluesky đọc qua RSS và API công khai trong `tools/fetch_sources.py`.
- Widget: trộn cả 3 loại thẻ, co giãn 4x4 tới 4x2, nền đổi sắc theo giờ, dùng ảnh từ bài gốc.
- Giao diện không dùng emoji, nhãn VIẾT HOA hay mũi tên "→" (người dùng chê "phèn").
- **Giao diện học theo app allin** (app đọc kiến thức của Việt Nam): mở app là feed toàn màn hình, ảnh hoặc nền tranh tràn màn hình, tiêu đề chữ đậm lớn, nút tròn kính mờ xếp dọc bên phải; báo thức nằm trong bảng trượt lên; đọc bài từng đoạn (đoạn đang đọc sáng, đoạn khác mờ). Người dùng chê bản trước "dở" nên đừng quay về kiểu danh sách khối.
- **Hướng hình ảnh đã chọn (22/12)**: tranh phong cảnh đêm và hoàng hôn do app tự vẽ, có nét Hà Nội (hồ có tháp, cầu dây văng). Nền dải màu và chữ mờ từng bị chê "kém quá". Đổi giao diện lớn thì dựng hình cho người dùng chọn trước.

## Trạng thái (22/12/2026)

- Repo public `wtd-vg/cyber-alarm`. Mỗi lần push code vào main, Actions build và đăng Release `v1.0.N`.
  - Link cố định: `https://github.com/wtd-vg/cyber-alarm/releases/latest/download/CyberAlarm.apk`
  - Workflow bỏ qua `**.md`, `questions/**`, `radar/**`, nên push dữ liệu không build lại. Cần build tay thì chạy `gh workflow run build.yml`.
- **v1.0.8 mở lên bị đen màn hình** (feed cao 1 pixel) và xoay máy lúc chuông reo thì mất tiến độ. Đã sửa ở bản sau đó, kiểm bằng máy ảo.
- **Tin và bài học đến từ đâu** (từ 22/12):
  - `sources.yml` (GitHub Actions) gom RSS, Mastodon, Bluesky và CTFtime vào `radar/sources.json`, chạy trước mỗi lượt khoảng 40 phút.
  - Tác vụ cloud `trig_01HYzL5wqYXbaCABVin43h3j` (https://claude.ai/code/routines/trig_01HYzL5wqYXbaCABVin43h3j) chạy 5:30, 12:30, 21:30, đọc `radar/AGENT_PROMPT.md`, nộp lên nhánh `claude/radar-*`. Lượt 21:30 soạn bài học. Môi trường của nó chặn mạng hầu hết trang tin, nên phải có `sources.json`.
  - `data.yml` kiểm tra rồi chỉ nhận `radar/feed.json` và `questions/lessons.json` vào `main` (`tools/merge_data.py`, trộn theo id).
  - Lịch `radar-quet-viec-lam` trên máy người dùng (7:30 và 20:30) thêm tin việc làm từ ITviec, TopCV.
- **v1.0.11**: tranh phong cảnh, phông Be Vietnam Pro, màn bình minh sau khi tắt chuông. 28 bước thử trên máy ảo đều qua. Chưa thử trên điện thoại thật; widget mới chỉ kiểm được phần lấy tranh.
- Kho bài cài sẵn: 102 bài (50 bài cuối do Claude Duet soạn, đã soát lại).

## Trước khi ra bản mới: thử trên máy ảo

Đừng giao bản nào chưa nhìn tận mắt. Đẩy code lên nhánh `cai-tien` (hoặc chạy tay workflow `screens.yml`): GitHub dựng APK, chạy 4 kịch bản trên máy Android ảo (`tools/ui_test.py`), lưu ảnh từng màn vào artifact `shots-*`.

- `feed`: mở app, lướt feed, mở rộng tin, quay lại đúng chỗ, đọc bài học, đặt báo thức, bỏ qua một lần.
- `chuong`: chuông reo, thử thoát bằng Back và Home, gõ sai, xoay máy, giải trọn 3 phần, bản tin sáng.
- `chiase`: chia sẻ bài từ app khác vào, đọc hạn, lưu, xem trong Đã lưu, nhắc lúc 8h, bỏ lưu.
- `cuuho`: giết app rồi khởi động lại máy giữa lúc reo, chuông phải reo lại.

Tải ảnh: `gh run download <id> -n shots-feed -D <thư mục>`. Bốn kịch bản qua hết rồi mới gộp vào `main`.

## Việc còn lại

1. Hỏi người dùng có xoá kho trắc nghiệm cũ không: `QuestionBank` (chỉ còn dùng `readAll`), `assets/questions.json`, `tools/bank_*.py`, `build_questions.py`, `validate.py`, `questions/daily.json`. Xoá file phải hỏi trước.
2. Bảo mật keystore (tuỳ chọn): `app/cyberalarm.keystore` (mật khẩu `cyberalarm`) nằm trong repo public, ai cũng ký được bản "cập nhật" giả. Có thể base64 vào GitHub Secret rồi giải mã trong workflow. **Không bao giờ đổi hay tạo lại keystore**: đổi khoá là không cài đè được bản cũ.

## Thử trên điện thoại

- Máy: Redmi K80 Ultra, HyperOS, Android SDK 37. Máy tính chỉ có adb: `%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe`. Không có Android SDK để build tại chỗ, và MuMu đã gỡ.
- `adb install` cần bật "Cài đặt qua USB" (`getprop persist.security.adbinstall` phải là 1).
- **Riêng tư:** trước khi mở app hay chụp màn hình, kiểm tra máy có đang được dùng không (`dumpsys activity activities | grep topResumedActivity`). Người dùng đang dùng app khác thì hỏi trước, không bấm mù. Ảnh chụp lỡ dính nội dung riêng thì xoá ngay.
- Python trên Windows cần `PYTHONUTF8=1` (không dùng cùng `-I`, vì `-I` bỏ qua biến môi trường).

## Dữ liệu

### `questions/lessons.json` (bài học mới, giữ 7 ngày)

```json
{
  "version": 1,
  "updated": "2026-12-15T22:00:00+07:00",
  "lessons": [{
    "id": "d20261215-01",
    "date": "2026-12-15",
    "topic": "web|network|pentest|soc|dfir|ctf|crypto|reverse|malware|linux|news|cloud",
    "title": "5–90 ký tự",
    "body": "300–1800 ký tự, code đặt giữa hai dấu `",
    "source": "https://... hoặc null",
    "questions": [{"q": "10–220 ký tự", "answers": ["đáp án chuẩn", "cách viết khác"], "hint": "không chứa đáp án hoặc null", "explain": "≥ 20 ký tự"}]
  }]
}
```

Kiểm tra: `python3 tools/validate_lessons.py questions/lessons.json --daily`. Đáp án đầu tiên phải có trong body sau khi chuẩn hoá. Hàm `norm()` trong script phải giống hệt `LessonBank.normalize()` trong app. Kho bài cài sẵn: sửa `tools/lessons_bank.py` rồi chạy `tools/build_lessons.py`.

### `radar/feed.json` (tối đa 300 tin, giữ 30 ngày)

Schema và cách ghi từng trường nằm trong `radar/AGENT_PROMPT.md`. Kiểm tra và tự sửa bằng `python3 tools/validate_radar.py radar/feed.json --fix`. `id` là 12 ký tự hex đầu của sha1(URL chuẩn hoá). Trường `image` không bắt buộc: ảnh ngang, rộng từ khoảng 600px, chỉ jpg/png/webp. App bỏ ảnh hẹp hơn 480px.

Công cụ phụ: `tools/radar_new.py` in tin mới kể từ lần tóm tắt trước (cho email 7h/21h). `tools/kev_recent.py` lấy lỗ hổng KEV mới từ bản sao trên GitHub, vì cisa.gov chặn truy cập tự động.

## Kiến trúc app (`app/src/main/java/vn/wtd/cyberalarm/`)

Java thuần, không thư viện ngoài, giao diện dựng bằng code (trừ widget phải dùng layout XML). AGP 8.7.3, compileSdk 35, minSdk 26.

| File | Vai trò |
|---|---|
| `Ui` | Bảng màu (gần đen, hổ phách), hàm dựng view, `page()` xử lý thanh hệ thống và bàn phím, `rich()` tô code; kiểu allin: `headline()`, `glass()`, `bubble()`, `roundButton()`, `scrimBottom()`; phông Be Vietnam Pro qua `face(context, độ đậm)` |
| `Scene`, `SceneArt` | Tranh phong cảnh cho tin không có ảnh: mỗi loại tin một nhóm cảnh, mỗi tin (seed từ id) một bức riêng. `Scene` là Java thuần, vẽ thử trên máy tính bằng `tools/preview/ScenePreview.java` (lệnh ở đầu file); `SceneArt` vẽ lên Android ở luồng nền, có cache, và ghi file cho widget |
| `MainActivity` | Feed toàn màn hình (tin Radar xen bài học, thẻ đặt báo thức đầu tiên, thẻ cuối), tab lọc, nút giờ báo thức, dòng cảnh báo thiếu quyền; bảng trượt lên chứa danh sách báo thức, checklist quyền (có mục riêng cho HyperOS), cài đặt Radar, bài học, thành tích |
| `FeedPager` | ScrollView dọc bắt dính từng trang cao bằng màn hình, vuốt một lần sang đúng một trang. Chiều cao trang đặt trong `onMeasure` (đặt ở `onSizeChanged` là đen màn hình); chỉ dựng 5 trang quanh trang đang xem |
| `LessonReader` | Đọc bài từng đoạn rồi hiện câu hỏi gõ đáp án, tô xanh đáp án đúng trong bài; dùng chung cho báo thức và `LessonActivity` |
| `LessonActivity` | Đọc bài học mở từ feed, không tính điểm |
| `AlarmScheduler`, `BootReceiver` | `setAlarmClock`; đặt lại sau khởi động; `scheduleAll` cũng lên lịch job tải, nhắc 8h và làm mới widget |
| `AlarmReceiver` → `AlarmService` | Chuông to dần trong foreground service, rung, mở lại `AlarmActivity` nếu bị thoát. Lần reo đang dở ghi trong prefs `ring`; "chuông cứu hộ" đặt trước 75 giây và liên tục đẩy lùi, app bị giết hay máy khởi động lại thì nó nổ và reo tiếp |
| `AlarmActivity` | 3 phần, mỗi phần một `LessonReader`; chặn Back và phím âm lượng; màn tổng kết có **bản tin sáng** dạng thẻ ảnh |
| `Lesson`, `LessonBank` | Bài học: kho cài sẵn + bài mới; chọn bài (ôn lại ~30%, bài mới chưa gặp, kho chưa gặp, cũ nhất) |
| `DailyFetcher` | Tải `questions/lessons.json` |
| `FetchJobService` | Job mỗi giờ khi có mạng: tải bài học và Radar, làm mới widget (job id 4243; job 4 giờ cũ id 4242 bị huỷ) |
| `RadarItem`, `RadarStore` | Model tin; bản feed đã lưu, đã đọc, đã lưu, đã báo, lần đầu thấy, cài đặt; chọn tin cho bản tin sáng |
| `ShareActivity`, `ShareParser` | Nhận bài từ nút Chia sẻ (Facebook, X, trình duyệt), đoán tên, loại, hạn nộp để điền sẵn, lưu vào Đã lưu. `ShareParser` là Java thuần, thử bằng `tools/preview/ShareParserTest.java`. Không tự mở hay tải trang nào |
| `RadarFetcher` | Tải feed (ghi file tạm rồi đổi tên, lỗi thì giữ bản cũ), tải ảnh của 40 tin đầu vào `files/radar_img/` |
| `RadarNotifier`, `RadarReceiver` | Kênh "Radar gấp" (gộp 1 thông báo mỗi lần tải, mỗi tin báo 1 lần, im lặng 23h–7h) và "Nhắc hạn chót" (8h sáng) |
| `RadarActivity` | Lối vào cũ (thông báo, widget trỏ tới): chỉ chuyển sang feed ở `MainActivity`, kèm id tin cần mở. Giữ hàm `decode()` ảnh |
| `CyberWidget`, `CyberWidgetService`, `WidgetCards` | Widget StackView; chọn bố cục theo chiều cao (4x2, 4x3, 4x4); nền theo giờ trong `res/drawable/wbg_*`, hoạ tiết `wp_*` |
| `WidgetImageProvider` | Cho launcher đọc ảnh tin (chỉ đọc, tên file đúng 12 ký tự hex) |
| `WidgetOpenActivity` | Trung chuyển khi chạm thẻ: mở bài gốc hoặc màn hình chính |
| `StatsStore` | Chuỗi buổi dậy đúng giờ (ngày không đặt báo thức và ngày chủ động bỏ qua không làm đứt chuỗi), tỉ lệ đúng ngay lần đầu |

Giới hạn đã biết: không chặn được Buộc dừng, gỡ app hay tắt nguồn. Chuông tự dừng sau 60 phút để an toàn. Mở activity từ nền trên HyperOS cần quyền "Hiện trên ứng dụng khác" và "Mở cửa sổ mới khi chạy trong nền".

Xếp feed: tin gấp thật (`RadarItem.isHot`) lên đầu, rồi theo `rank()` = điểm trừ dần theo tuổi tin (tin tức nguội nhanh, việc làm nguội chậm). Tab "Cho bạn" trộn để không quá 2 tin cùng loại liền nhau. Tin hết hạn, sự kiện đã qua chỉ còn trong mục Đã lưu. Tin đã lưu có bản riêng trong `files/radar_kept.json`, nên không mất khi tin rời feed; bài tự chia sẻ vào có cờ `mine`, bỏ lưu là xoá khỏi máy. Thứ tự đứng yên trong lúc xem (`readSnapshot`), chỉ xếp lại khi đổi tab, bấm Làm mới hoặc rời app quá 30 phút.

## Nguồn tin của Radar

Danh sách đầy đủ và trạng thái từng nguồn nằm trong `radar/AGENT_PROMPT.md`. Kiểm tra ngày 15/12/2026:
- Đọc tốt: RSS The Hacker News, SecurityWeek, The Record, bản sao KEV trên GitHub, VietNamNet và VnExpress mục công nghệ, CTFtime, JobOKO, VietnamWorks (một phần), trang tuyển dụng Bkav, CyStack, VSEC, WhiteHub, blog TryHackMe, SANS, BSides, We Work Remotely, RemoteOK.
- Trang dựng bằng JS, đọc ra rỗng: VNCERT, antoanthongtin.vn, tuyển dụng Viettel, Viettel Cyber Security, NCA, sự kiện HTB và OWASP. Tìm qua WebSearch thay thế.
- Chặn truy cập tự động nhưng mở được trong trình duyệt thật: ITviec, TopCV, VinCSS. Tác vụ cloud tìm tin của ITviec/TopCV qua WebSearch; phiên trên máy tính có thể "chạy Radar thủ công" bằng trình duyệt trong app (mục "Lượt thủ công" trong AGENT_PROMPT).
- Có trang xác minh chống bot: BleepingComputer, JobsGO. **Không vượt xác minh.** BleepingComputer đọc qua Google News RSS (`site:bleepingcomputer.com`) rồi WebSearch lấy URL thật.
- Không còn dùng được: cisa.gov (403, đã thay bằng bản sao KEV trên GitHub và API NVD), khonggianmang.vn và ais.gov.vn (tên miền không còn), ncsc.gov.vn (không kết nối được), topdev.vn (đóng kết nối), securitybootcamp.vn (lỗi TLS), Glints (kết quả không liên quan). Tin của cơ quan nhà nước lấy qua Google News RSS tiếng Việt.
