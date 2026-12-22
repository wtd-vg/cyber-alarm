#!/usr/bin/env python3
"""Tự bấm qua các màn của Cyber Alarm trên máy Android ảo, chụp ảnh và giải trọn một lần báo thức thử.

Dùng: python3 tools/ui_test.py <file.apk> <thư mục ảnh> <feed|chuong|cuuho>
  feed:   mở app, lướt feed, mở rộng tin, đọc bài học, đặt báo thức, bỏ qua một lần
  chuong: để chuông reo, thử thoát, xoay máy, giải trọn 3 phần, xem bản tin sáng
  chiase: chia sẻ bài từ app khác vào, đọc hạn, lưu, xem trong Đã lưu, nhắc trước hạn
  cuuho:  giết app rồi khởi động lại máy giữa lúc reo, chuông phải tự reo lại
Chạy trong .github/workflows/screens.yml. CHỈ dùng cho máy ảo: script từ chối chạy trên điện thoại thật.
"""
import json
import os
import re
import shlex
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

PKG = "vn.wtd.cyberalarm"
apk, out, mode = sys.argv[1], sys.argv[2], sys.argv[3]
os.makedirs(out, exist_ok=True)
report = []
step = 0


def gone(why):
    """Máy ảo tự sập thì nói rõ là máy ảo, đừng đổ cho app."""
    print("\nMÁY ẢO ĐÃ SẬP, lượt này không tính:", why, flush=True)
    os._exit(75)


def adb(*a, binary=False, timeout=90):
    try:
        r = subprocess.run(["adb", *a], capture_output=True, timeout=timeout)
    except subprocess.TimeoutExpired:
        gone("adb không trả lời")
    if re.search(rb"device offline|no devices|device '[^']*' not found", r.stderr) and "reboot" not in a and a[0] != "root":
        gone(r.stderr.decode("utf-8", "replace").strip())
    return r.stdout if binary else (r.stdout + r.stderr).decode("utf-8", "replace")


def sh(cmd, **k):
    return adb("shell", cmd, **k)


def log(ok, msg):
    report.append(("ĐẠT  " if ok else "HỎNG ") + msg)
    print(report[-1], flush=True)


def shot(name):
    global step
    step += 1
    path = os.path.join(out, f"{step:02d}-{name}.png")
    with open(path, "wb") as f:
        f.write(adb("exec-out", "screencap", "-p", binary=True))
    print("ảnh", path, flush=True)


def nodes():
    """Mọi ô chữ trên màn hình: (chữ, mô tả, lớp, khung)."""
    for _ in range(4):
        sh("rm -f /sdcard/ui.xml; uiautomator dump /sdcard/ui.xml")
        raw = adb("exec-out", "cat", "/sdcard/ui.xml", binary=True).decode("utf-8", "replace")
        if "<hierarchy" in raw:
            break
        time.sleep(1)
    else:
        return []
    if "isn't responding" in raw or "keeps stopping" in raw and PKG not in raw:
        # Hộp thoại của hệ thống trên máy ảo chậm che mất app: bấm Wait cho qua
        m = re.search(r'text="Wait"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', raw)
        if m and not getattr(nodes, "busy", False):
            nodes.busy = True
            x1, y1, x2, y2 = map(int, m.groups())
            sh(f"input tap {(x1 + x2) // 2} {(y1 + y2) // 2}")
            time.sleep(2)
            again = nodes()
            nodes.busy = False
            return again
    res = []
    for n in ET.fromstring(raw[raw.index("<?xml"):]).iter("node"):
        b = [int(x) for x in re.findall(r"-?\d+", n.get("bounds", "[0,0][0,0]"))]
        res.append((n.get("text", ""), n.get("content-desc", ""), n.get("class", ""), b))
    return res


def find(pat, ns=None):
    for t, d, c, b in ns or nodes():
        if re.search(pat, t) or re.search(pat, d):
            return b
    return None


def tap(b):
    sh(f"input tap {(b[0] + b[2]) // 2} {(b[1] + b[3]) // 2}")
    time.sleep(0.9)


def tap_text(pat, scrolls=0):
    for i in range(scrolls + 1):
        b = find(pat)
        if b and b[3] > b[1]:
            tap(b)
            return True
        if i < scrolls:
            sh(f"input swipe {W//2} {int(H*.72)} {W//2} {int(H*.42)} 400")
            time.sleep(0.8)
    return False


def swipe_up():
    sh(f"input swipe {W//2} {int(H*.72)} {W//2} {int(H*.28)} 180")
    time.sleep(1.1)


def texts():
    return [t for t, _, _, _ in nodes() if t]


def crashed():
    crash = adb("logcat", "-d", "-b", "crash")
    return "FATAL EXCEPTION" in crash and PKG in crash or f"ANR in {PKG}" in adb("logcat", "-d")


# ---------- Chuẩn bị ----------
if "1" not in sh("getprop ro.kernel.qemu") + sh("getprop ro.boot.qemu"):
    sys.exit("Đây không phải máy ảo, dừng lại.")
W, H = (int(x) for x in re.search(r"(\d+)x(\d+)", sh("wm size")).groups())
print(adb("install", "-r", apk, timeout=240))
sh("settings put system screen_off_timeout 1800000")
sh("svc power stayon true")
# Launcher của máy ảo hay bị treo, hộp thoại báo lỗi của nó che mất app. Lỗi của chính app thì soát trong logcat.
sh("settings put global hide_error_dialogs 1")
adb("logcat", "-c")

# ---------- Mở app ----------
if mode == "feed":
    sh(f"am start -W -n {PKG}/.MainActivity")
    time.sleep(4)
    shot("mo-lan-dau")
sh(f"pm grant {PKG} android.permission.POST_NOTIFICATIONS")
sh(f"appops set {PKG} SYSTEM_ALERT_WINDOW allow; appops set {PKG} USE_FULL_SCREEN_INTENT allow; dumpsys deviceidle whitelist +{PKG}")
sh(f"am force-stop {PKG}")
m = re.search(r"TotalTime: (\d+)", sh(f"am start -W -n {PKG}/.MainActivity"))
report.append(f"      Mở app mất {m.group(1) if m else '?'} ms")
time.sleep(8)


def page_title():
    """Dòng chữ to nhất ở nửa dưới màn hình: tiêu đề của trang đang xem."""
    best = max((n for n in nodes() if n[0] and n[3][1] > H * 0.3 and len(n[0]) > 12), key=lambda n: n[3][3] - n[3][1], default=None)
    return best[0] if best else ""


def finish():
    log(not crashed(), "không sập, không treo lần nào trong cả lượt thử")
    with open(os.path.join(out, "logcat.txt"), "w", encoding="utf-8") as f:
        f.write(adb("logcat", "-d", "-b", "crash") + "\n=====\n" + "\n".join(
            l for l in adb("logcat", "-d").splitlines() if PKG in l or "AndroidRuntime" in l)[-200000:])
    with open(os.path.join(out, "ket-qua.txt"), "w", encoding="utf-8") as f:
        f.write("\n".join(report) + "\n")
    print("\n".join(["", "KẾT QUẢ " + mode] + report))
    sys.exit(1 if any(r.startswith("HỎNG") for r in report) else 0)


def start_ring():
    if not tap_text(r"^Thử báo thức sau 10 giây$", scrolls=3):
        log(False, "không thấy nút thử báo thức")
        shot("khong-thay-nut")
        finish()
    for _ in range(12):
        time.sleep(2)
        if find(r"^Phần 1 trên 3$"):
            return True
    return False


# ---------- Kịch bản feed ----------
if mode == "feed":
    shot("feed-trang-dau")
    log(len([b for t, d, c, b in nodes() if t and b[1] > H * 0.3]) >= 2, "mở app là thấy nội dung ngay, không đen màn hình")
    for i in range(6):
        swipe_up()
        time.sleep(1.8)
        shot(f"feed-{i + 2}")
    before = page_title()
    sh(f"input tap {W // 2} {int(H * .35)}")
    time.sleep(1)
    shot("mo-rong-tin")
    sh("input keyevent KEYCODE_HOME")
    time.sleep(1)
    sh(f"am start -n {PKG}/.MainActivity")
    time.sleep(2)
    after = page_title()
    log(before == after and before != "", f"quay lại app vẫn đứng đúng tin đang đọc ({before[:40]!r} / {after[:40]!r})")
    tab = min((b for t, d, c, b in nodes() if t == "Việc làm"), key=lambda b: b[1], default=None)
    if tab:
        tap(tab)
        time.sleep(1.5)
        shot("tab-viec-lam")
        log(find(r"câu hỏi gõ đáp án|Đặt giờ dậy đầu tiên") is None and find(r"^Đọc$") is not None, "tab Việc làm chỉ còn việc làm")
        swipe_up()
        time.sleep(0.6)
        shot("tab-viec-lam-2")
    tap_text(r"^Cho bạn")
    time.sleep(1)
    for _ in range(14):
        if find(r"câu hỏi gõ đáp án"):
            shot("the-bai-hoc")
            tap_text(r"^Đọc$")
            time.sleep(1.2)
            shot("doc-bai")
            log(find(r"^Đoạn 1 trên") is not None, "mở bài học từ feed, thấy ngay nút đọc tiếp")
            sh("input keyevent KEYCODE_BACK")
            time.sleep(1)
            break
        swipe_up()
    else:
        log(False, "không thấy bài học nào trong feed")
    tap_text(r"mở danh sách báo thức|mở để đặt|^Đặt giờ$|^\d\d:\d\d$")
    time.sleep(1)
    shot("bang-bao-thuc")
    log(find(r"^Báo thức$") is not None, "mở bảng báo thức")
    if tap_text(r"^Thêm$"):
        shot("chon-gio")
        tap_text(r"^OK$|^Ok$|^Đồng ý$")
        shot("chon-ngay")
        tap_text(r"^Lưu$|^LƯU$")
        time.sleep(1)
        shot("bang-co-bao-thuc")
        log(find(r"^06:30$") is not None, "đặt báo thức 06:30")
        first = next((t for t in texts() if t.startswith("Reo ")), "")
        tap_text(r"^Bỏ qua lần này$")
        shot("bo-qua-mot-lan")
        second = next((t for t in texts() if t.startswith("Reo ") and "còn" in t), "")
        log(find(r"^Đang bỏ qua lần reo 06:30") is not None and first != second, f"bỏ qua một lần: {first!r} thành {second!r}")
        tap_text(r"^Reo lại$")
        log(find(r"^Đang bỏ qua") is None, "đổi ý thì đặt lại được")
    # Tranh cho widget: launcher đọc qua content provider, thử đọc y như vậy
    for kind in ("job", "news", "lesson"):
        jpg = adb("exec-out", "content", "read", "--uri", f"content://{PKG}.images/scene/{kind}/2a", binary=True)
        with open(os.path.join(out, f"widget-{kind}.jpg"), "wb") as f:
            f.write(jpg)
        log(jpg[:3] == b"\xff\xd8\xff" and len(jpg) > 15000, f"widget lấy được tranh {kind} ({len(jpg) // 1024} KB)")
    bad = adb("exec-out", "content", "read", "--uri", f"content://{PKG}.images/scene/../radar_feed.json", binary=True)
    log(b'"items"' not in bad, "provider ảnh không cho đọc file khác")
    finish()

# ---------- Kịch bản chia sẻ ----------
def wait_for(pat, secs=20, gone=False):
    """Chờ chữ hiện ra (hoặc biến mất). Máy ảo vẽ chậm nên không đoán bằng sleep."""
    end = time.time() + secs
    while time.time() < end:
        if (find(pat) is None) == gone:
            return True
        time.sleep(0.4)
    return False


def share(text, expect):
    r = sh("am start -W -a android.intent.action.SEND -t text/plain -n " + f"{PKG}/.ShareActivity --es android.intent.extra.TEXT " + shlex.quote(text))
    m = re.search(r"TotalTime: (\d+)", r)
    report.append(f"      Màn lưu mở mất {m.group(1) if m else '?'} ms")
    ok = wait_for(expect)
    time.sleep(1.5)
    return ok


def save_post():
    tap_text(r"^Lưu vào Cyber Alarm$", scrolls=2)
    return wait_for(r"^Lưu bài này$", gone=True)


def saved_tab():
    sh(f"am start -W -n {PKG}/.MainActivity")
    time.sleep(2)
    b = min((b for t, d, c, b in nodes() if t == "Đã lưu"), key=lambda b: b[1], default=None)
    if not b or b[1] > H * 0.2:
        return False
    tap(b)
    time.sleep(2)
    return True


if mode == "chiase":
    import datetime
    today = datetime.date.fromisoformat(sh("date +%F").strip())
    far, soon = today + datetime.timedelta(days=9), today + datetime.timedelta(days=1)
    kept = lambda: sh(f"cat /data/data/{PKG}/files/radar_kept.json").count('"mine":true')

    # Như ngoài đời: đang ở Facebook, Cyber Alarm chưa chạy
    sh(f"am force-stop {PKG}")
    share(f"🔥 [HN] TUYỂN DỤNG THỰC TẬP SINH SOC TẠI VNPT 🔥\n\nMô tả công việc: giám sát SIEM, phân tích log.\n"
          f"Hạn nộp hồ sơ: {far:%d/%m/%Y}\nGửi CV về hr@example.com https://www.facebook.com/share/p/1AbCdEf/?mibextid=wwXIfr", r"^Lưu bài này$")
    shot("chia-se-du-chu")
    ns = nodes()
    log(find(r"^Tuyển dụng thực tập sinh SOC tại VNPT$", ns) is not None, "tự điền tên bài")
    log(find(rf"^{far:%d/%m}, đọc từ bài$", ns) is not None, "đọc ra hạn nộp từ nội dung")
    log(find(r"^Từ Facebook$", ns) is not None, "nhận ra bài từ Facebook")
    log(save_post(), "lưu xong thì màn lưu tự đóng")

    log(share("https://www.facebook.com/share/p/9ZyXwV/?mibextid=abc", r"^Dán nội dung đã chép$"), "chỉ có link thì gợi ý dán nội dung")
    shot("chia-se-chi-link")
    tap_text(r"^Lưu vào Cyber Alarm$", scrolls=2)
    log(wait_for(r"^Đặt cho bài một cái tên", 8), "chưa đặt tên thì nhắc, không lưu bừa")
    shot("thieu-ten")
    b = next((b for t, d, c, b in nodes() if c.endswith("EditText")), None)
    if b:
        tap(b)
        # Bàn phím máy ảo đưa chữ vào chậm: chờ đủ chữ rồi mới bấm Back, và xem Back có làm mất chữ không
        sh("input text Hoi%sthao%sDFIR")
        log(wait_for(r"^Hoi thao DFIR$", 10), "gõ tên bài, ô tên nhận đủ chữ")
        shot("go-ten")
        sh("input keyevent KEYCODE_BACK")
        time.sleep(1.5)
        log(find(r"^Hoi thao DFIR$") is not None, "ẩn bàn phím thì tên bài vẫn còn nguyên")
    log(wait_for(r"^Đặt cho bài một cái tên", 8, gone=True), "gõ tên xong thì dòng nhắc biến mất")
    tap_text(r"^Sự kiện$")
    tap_text(r"^Chọn ngày$", scrolls=1)
    wait_for(r"^OK$")
    time.sleep(1.5)
    shot("chon-han")
    tap_text(r"^OK$")
    log(wait_for(rf"^App nhắc lúc 8h ngày {today + datetime.timedelta(days=6):%d/%m}", 8), "tự chọn được ngày hết hạn")
    save_post()

    log(share(f"Cuộc thi CTF sinh viên mở đăng ký, hạn chót {soon:%d/%m/%Y}", r"^Không kèm link$"), "bài không có link vẫn lưu được")
    save_post()

    log(saved_tab(), "mở mục Đã lưu")
    seen = ""
    for i in (1, 2, 3):
        shot(f"da-luu-{i}")
        seen += " / ".join(texts()) + "\n"
        swipe_up()
        time.sleep(1.2)
    log(all(k in seen for k in ("SOC tại VNPT", "Hoi thao DFIR", "Cuộc thi CTF")), "cả 3 bài nằm trong Đã lưu")

    # Giả làm 8h sáng: bài hết hạn vào ngày mai phải được nhắc
    adb("root")
    time.sleep(3)
    sh(f"am broadcast -a {PKG}.RADAR_MORNING -n {PKG}/.RadarReceiver")
    time.sleep(3)
    log("Mai hết hạn: Cuộc thi CTF" in sh("dumpsys notification --noredact"), "8h sáng nhắc bài hết hạn vào ngày mai")

    # Bài đã lưu phải còn nguyên sau khi app bị tắt và feed tải lại
    sh(f"am force-stop {PKG}")
    sh(f"am start -W -n {PKG}/.MainActivity")
    time.sleep(6)
    log(kept() == 3, "tắt app mở lại vẫn còn đủ 3 bài")
    saved_tab()
    b = max((b for t, d, c, b in nodes() if d == "Đã lưu"), key=lambda b: b[1], default=None)
    if b:
        tap(b)
        time.sleep(1.5)
    log(kept() == 2, "bỏ lưu thì bài tự thêm được xoá khỏi máy")
    shot("bo-luu")
    finish()

# ---------- Kịch bản cứu hộ: giết app, khởi động lại máy ----------
if mode == "cuuho":
    adb("root")
    time.sleep(3)
    log(start_ring(), "chuông reo")
    pid = sh(f"pidof {PKG}").strip()
    sh(f"kill -9 {pid}")
    t0 = time.time()
    back = False
    while time.time() - t0 < 110 and not back:
        time.sleep(4)
        back = "AlarmService" in sh(f"dumpsys activity services {PKG}") and find(r"^Phần \d trên 3$") is not None
    log(back, f"app bị giết giữa lúc reo thì tự reo lại (sau {int(time.time() - t0)} giây)")
    shot("reo-lai-sau-khi-bi-giet")
    adb("reboot")
    adb("wait-for-device", timeout=240)
    t0 = time.time()
    while time.time() - t0 < 200 and sh("getprop sys.boot_completed").strip() != "1":
        time.sleep(3)
    time.sleep(5)
    sh("wm dismiss-keyguard")
    t0 = time.time()
    back = False
    while time.time() - t0 < 100 and not back:
        time.sleep(4)
        back = find(r"^Phần \d trên 3$") is not None
    log(back, f"khởi động lại máy giữa lúc reo thì chuông reo tiếp (sau {int(time.time() - t0)} giây)")
    shot("reo-lai-sau-khoi-dong")
    finish()

# ---------- Kịch bản chuông: giải trọn 3 phần ----------
lessons = {}
for p in ("app/src/main/assets/lessons.json", "questions/lessons.json"):
    with open(p, encoding="utf-8") as f:
        for l in json.load(f)["lessons"]:
            lessons[l["title"]] = l

log(start_ring(), "chuông reo, hiện phần 1")
time.sleep(2)
shot("chuong-reo")

# Back và Home không thoát được
sh("input keyevent KEYCODE_BACK")
time.sleep(1)
log(find(r"^Phần 1 trên 3$") is not None, "nút Back không tắt được chuông")
sh("input keyevent KEYCODE_HOME")
time.sleep(5)
log(find(r"^Phần 1 trên 3$") is not None, "bấm Home thì màn báo thức tự mở lại")


def solve_part(n):
    title, lesson = None, None
    for t in texts():
        if t in lessons:
            title, lesson = t, lessons[t]
    if not lesson:
        log(False, f"phần {n}: không nhận ra bài đang hiện: {texts()[:8]}")
        return False
    print(f"phần {n}: {title}", flush=True)
    for k in range(14):
        b = find(r"^Trả lời \d+ câu hỏi$")
        if b:
            if n == 1:
                shot("doc-doan-cuoi")
            tap(b)
            break
        b = find(r"^Đọc đoạn tiếp theo$")
        if not b:
            swipe_up()
            continue
        tap(b)
        if n == 1 and k == 1:
            shot("doc-doan-3")
    time.sleep(1.2)
    shot(f"cau-hoi-phan-{n}")
    for qi, q in enumerate(lesson["questions"]):
        ans = next((a for a in q["answers"] if a.isascii()), None)
        if ans is None:
            ans = q["answers"][0].encode("ascii", "ignore").decode()
        fields = [b for t, d, c, b in nodes() if c.endswith("EditText")]
        if not fields:
            swipe_up()
            fields = [b for t, d, c, b in nodes() if c.endswith("EditText")]
        if len(fields) <= min(qi, len(fields) - 1) or not fields:
            log(False, f"phần {n}: không thấy ô gõ đáp án")
            return False
        tap(fields[min(qi, len(fields) - 1)])
        time.sleep(0.8)
        if n == 1 and qi == 0:
            sh("input text saibet; input keyevent KEYCODE_ENTER")
            time.sleep(1.2)
            shot("go-sai")
            log(find(r"^Chưa đúng \(lần 1\)") is not None, "gõ sai một lần thì tính đúng một lần, và thấy dòng báo sai phía trên bàn phím")
            sh("input keyevent KEYCODE_MOVE_END; " + "input keyevent KEYCODE_DEL; " * 8)
        sh("input text " + shlex.quote(ans.replace(" ", "%s")))
        sh("input keyevent KEYCODE_ENTER")
        time.sleep(1.2)
        if n == 1 and qi == 0:
            shot("go-dung")
    return True


for n in (1, 2, 3):
    if not solve_part(n):
        shot(f"ket-o-phan-{n}")
        break
    time.sleep(1.5)
    if n < 3:
        shot(f"xong-phan-{n}")
        if not tap_text(rf"^Sang phần {n + 1}$", scrolls=2):
            log(False, f"không thấy nút sang phần {n + 1}")
            shot("ket")
            break
        time.sleep(1.5)
        log(find(rf"^Phần {n + 1} trên 3$") is not None, f"sang được phần {n + 1}")
        if n == 1:
            # Xoay ngang rồi xoay lại: không được mất tiến độ
            sh("settings put system accelerometer_rotation 0; settings put system user_rotation 1")
            time.sleep(3)
            shot("xoay-ngang")
            sh("settings put system user_rotation 0")
            time.sleep(3)
            log(find(r"^Phần 2 trên 3$") is not None, "xoay máy lúc chuông reo không mất tiến độ")
            if find(r"^Phần 1 trên 3$"):
                break
    else:
        time.sleep(3)
        shot("tong-ket")
        log(find(r"Chào buổi sáng") is not None, "giải xong 3 phần, hiện bản tin sáng")
        swipe_up()
        shot("tong-ket-cuon")
        sh("input keyevent KEYCODE_BACK")
        time.sleep(1.5)
        log(find(r"Chào buổi sáng|Ôn lại sáng nay|Bản tin sáng") is None, "tắt chuông xong thì bấm Back thoát được")

log("AlarmService" not in sh(f"dumpsys activity services {PKG}"), "chuông đã tắt hẳn")
finish()
