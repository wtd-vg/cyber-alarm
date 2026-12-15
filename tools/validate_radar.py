#!/usr/bin/env python3
"""Kiểm tra (và dọn) radar/feed.json cho Radar Cyber.

Dùng:
  python3 tools/validate_radar.py radar/feed.json          # chỉ kiểm tra, có lỗi thì thoát mã 1
  python3 tools/validate_radar.py radar/feed.json --fix    # dọn rồi mới kiểm tra (xem bên dưới)
  Thêm --today YYYY-MM-DD để giả lập ngày (mặc định: hôm nay theo giờ Việt Nam).

--fix làm theo thứ tự:
  1. Tính lại id = 12 ký tự hex đầu của sha1(URL chuẩn hoá) cho mọi tin.
  2. Bỏ tin trùng id (giữ tin điểm cao hơn).
  3. Bỏ tin cũ: đăng quá 30 ngày VÀ không còn hạn chót / sự kiện chưa diễn ra.
  4. Hạ cờ urgent của tin đã nguội: chỉ giữ urgent nếu đăng trong 2 ngày gần nhất
     hoặc hạn chót còn 0–3 ngày.
  5. Sắp xếp urgent → score → mới nhất, cắt còn tối đa 300 tin.
  6. Đặt "updated" = bây giờ (+07:00) rồi ghi đè file.
"""
import datetime as dt
import hashlib
import json
import re
import sys
import urllib.parse

MAX_ITEMS = 300
KEEP_DAYS = 30
CATS = {"job", "news", "talent", "course", "event"}
REGIONS = {"vn", "intl"}
LEVELS = {"intern", "fresher", "junior"}
FIELDS = ["id", "cat", "region", "title", "summary", "org", "url", "source", "published",
          "deadline", "event_date", "location", "level", "tags", "urgent", "score"]
OPTIONAL = ["image"]
VN = dt.timezone(dt.timedelta(hours=7))
TRACKING = re.compile(r"^(utm_.*|fbclid|gclid|mc_cid|mc_eid|ref|ref_src)$")
TAG = re.compile(r"^[a-z0-9][a-z0-9-]{0,24}$")
UPDATED = re.compile(r"^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}(:\d{2})?\+07:00$")


def norm_url(url):
    """URL chuẩn hoá để tính id: https, host chữ thường bỏ www., bỏ #, bỏ tham số theo dõi,
    sắp xếp tham số còn lại, bỏ / cuối đường dẫn."""
    p = urllib.parse.urlsplit(url.strip())
    host = (p.hostname or "").lower()
    if host.startswith("www."):
        host = host[4:]
    port = f":{p.port}" if p.port and p.port not in (80, 443) else ""
    path = p.path or "/"
    if len(path) > 1:
        path = path.rstrip("/")
    q = sorted((k, v) for k, v in urllib.parse.parse_qsl(p.query, keep_blank_values=True)
               if not TRACKING.match(k.lower()))
    query = urllib.parse.urlencode(q)
    return f"https://{host}{port}{path}" + (f"?{query}" if query else "")


def item_id(url):
    return hashlib.sha1(norm_url(url).encode("utf-8")).hexdigest()[:12]


def parse_date(s):
    if not isinstance(s, str) or not re.fullmatch(r"\d{4}-\d{2}-\d{2}", s):
        return None
    try:
        return dt.date.fromisoformat(s)
    except ValueError:
        return None


def is_https(u):
    if not isinstance(u, str) or not u.startswith("https://") or len(u) > 600:
        return False
    return bool(urllib.parse.urlsplit(u).hostname)


def still_open(it, today):
    """Còn đáng giữ dù đã cũ: hạn chót chưa qua hoặc sự kiện chưa diễn ra."""
    for key in ("deadline", "event_date"):
        d = parse_date(it.get(key))
        if d and d >= today:
            return True
    return False


def is_stale(it, today):
    pub = parse_date(it.get("published"))
    return pub is not None and pub < today - dt.timedelta(days=KEEP_DAYS) and not still_open(it, today)


def keeps_urgent(it, today):
    pub = parse_date(it.get("published"))
    if pub and pub >= today - dt.timedelta(days=2):
        return True
    dl = parse_date(it.get("deadline"))
    return bool(dl and today <= dl <= today + dt.timedelta(days=3))


def sort_key(it):
    return (not it.get("urgent"), -int(it.get("score") or 0), it.get("published") or "")


def check_item(it, today, where):
    errs = []
    if not isinstance(it, dict):
        return [f"{where}: không phải object"]
    for k in FIELDS:
        if k not in it:
            errs.append(f"{where}: thiếu trường '{k}' (dùng null nếu không có)")
    for k in it:
        if k not in FIELDS and k not in OPTIONAL:
            errs.append(f"{where}: trường lạ '{k}'")
    url = it.get("url")
    if not is_https(url):
        errs.append(f"{where}: url phải là https:// hợp lệ")
    elif it.get("id") != item_id(url):
        errs.append(f"{where}: id phải là {item_id(url)} (sha1 của URL chuẩn hoá), chạy --fix")
    if it.get("cat") not in CATS:
        errs.append(f"{where}: cat phải thuộc {sorted(CATS)}")
    if it.get("region") not in REGIONS:
        errs.append(f"{where}: region phải là vn hoặc intl")
    for key, lo, hi in (("title", 8, 160), ("summary", 20, 360), ("source", 2, 60)):
        v = it.get(key)
        if not isinstance(v, str) or not lo <= len(v.strip()) <= hi:
            errs.append(f"{where}: {key} phải là chuỗi dài {lo}–{hi} ký tự")
    for key, hi in (("org", 80), ("location", 60)):
        v = it.get(key)
        if v is not None and (not isinstance(v, str) or not 1 <= len(v.strip()) <= hi):
            errs.append(f"{where}: {key} phải là null hoặc chuỗi ≤ {hi} ký tự")
    pub = parse_date(it.get("published"))
    if pub is None:
        errs.append(f"{where}: published phải là ngày YYYY-MM-DD hợp lệ")
    elif pub > today + dt.timedelta(days=1):
        errs.append(f"{where}: published {pub} nằm ở tương lai")
    for key in ("deadline", "event_date"):
        v = it.get(key)
        if v is not None and parse_date(v) is None:
            errs.append(f"{where}: {key} phải là null hoặc ngày YYYY-MM-DD hợp lệ")
    lv = it.get("level")
    if lv is not None and lv not in LEVELS:
        errs.append(f"{where}: level phải là intern, fresher, junior hoặc null")
    if lv is not None and it.get("cat") != "job":
        errs.append(f"{where}: chỉ tin tuyển dụng (cat=job) mới có level")
    tags = it.get("tags")
    if not isinstance(tags, list) or not 1 <= len(tags) <= 8 or not all(isinstance(t, str) and TAG.match(t) for t in tags):
        errs.append(f"{where}: tags phải là 1–8 nhãn chữ thường, số, gạch nối")
    if not isinstance(it.get("urgent"), bool):
        errs.append(f"{where}: urgent phải là true/false")
    sc = it.get("score")
    if isinstance(sc, bool) or not isinstance(sc, int) or not 0 <= sc <= 100:
        errs.append(f"{where}: score phải là số nguyên 0–100")
    img = it.get("image")
    if img is not None and not is_https(img):
        errs.append(f"{where}: image phải là null hoặc link https")
    if pub is not None and is_stale(it, today):
        errs.append(f"{where}: tin đăng {pub} đã quá {KEEP_DAYS} ngày và không còn hạn, chạy --fix để dọn")
    return errs


def validate(data, today):
    if not isinstance(data, dict):
        return ["File phải là một object JSON"]
    errs = []
    if data.get("version") != 1:
        errs.append("version phải là 1")
    if not isinstance(data.get("updated"), str) or not UPDATED.match(data["updated"]):
        errs.append("updated phải dạng 2026-12-15T22:00:00+07:00")
    items = data.get("items")
    if not isinstance(items, list):
        return errs + ["Thiếu mảng 'items'"]
    if len(items) > MAX_ITEMS:
        errs.append(f"Có {len(items)} tin, tối đa {MAX_ITEMS}, chạy --fix")
    seen = {}
    for i, it in enumerate(items):
        where = f"tin #{i} ({(it.get('title') or '?')[:40] if isinstance(it, dict) else '?'})"
        errs += check_item(it, today, where)
        if isinstance(it, dict):
            iid = it.get("id")
            if iid in seen:
                errs.append(f"{where}: trùng id với tin #{seen[iid]}")
            else:
                seen[iid] = i
    return errs


def fix(data, today):
    notes = []
    items = [it for it in data.get("items", []) if isinstance(it, dict)]
    for it in items:
        if is_https(it.get("url")):
            it["id"] = item_id(it["url"])
        for k in FIELDS:
            it.setdefault(k, None)
    best = {}
    for it in items:
        old = best.get(it["id"])
        if old is None or (it.get("score") or 0) > (old.get("score") or 0):
            if old is not None:
                notes.append(f"bỏ tin trùng: {old.get('title')}")
            best[it["id"]] = it
        else:
            notes.append(f"bỏ tin trùng: {it.get('title')}")
    items = list(best.values())
    kept = []
    for it in items:
        if is_stale(it, today):
            notes.append(f"bỏ tin cũ: {it.get('title')}")
        else:
            kept.append(it)
    for it in kept:
        if it.get("urgent") is True and not keeps_urgent(it, today):
            it["urgent"] = False
            notes.append(f"hết gấp: {it.get('title')}")
    kept.sort(key=lambda it: it.get("published") or "", reverse=True)
    kept.sort(key=lambda it: (not it.get("urgent"), -int(it.get("score") or 0)))
    if len(kept) > MAX_ITEMS:
        notes.append(f"cắt bớt {len(kept) - MAX_ITEMS} tin điểm thấp")
        kept = kept[:MAX_ITEMS]
    ordered = [{k: it.get(k) for k in FIELDS + [o for o in OPTIONAL if it.get(o) is not None]} for it in kept]
    now = dt.datetime.now(VN).replace(microsecond=0).isoformat()
    return {"version": 1, "updated": now, "items": ordered}, notes


def main():
    args = sys.argv[1:]
    if not args or args[0].startswith("-"):
        print(__doc__)
        sys.exit(2)
    path = args[0]
    today = dt.datetime.now(VN).date()
    if "--today" in args:
        today = dt.date.fromisoformat(args[args.index("--today") + 1])
    try:
        with open(path, encoding="utf-8") as f:
            data = json.load(f)
    except Exception as e:  # noqa: BLE001
        print(f"❌ Không đọc được JSON: {e}")
        sys.exit(1)
    if "--fix" in args:
        data, notes = fix(data, today)
        with open(path, "w", encoding="utf-8", newline="\n") as f:
            json.dump(data, f, ensure_ascii=False, indent=1)
            f.write("\n")
        for n in notes:
            print("  ~", n)
    errs = validate(data, today)
    if errs:
        print(f"❌ {path}: {len(errs)} lỗi")
        for e in errs:
            print("  -", e)
        sys.exit(1)
    items = data["items"]
    by_cat = {c: sum(1 for it in items if it["cat"] == c) for c in sorted(CATS)}
    urgent = sum(1 for it in items if it["urgent"])
    print(f"✅ {path}: {len(items)} tin hợp lệ, {urgent} tin gấp, theo mục {by_cat}")


if __name__ == "__main__":
    main()
