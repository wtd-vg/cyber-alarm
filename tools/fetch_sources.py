#!/usr/bin/env python3
"""Gom tin thô từ RSS và API công khai vào radar/sources.json cho tác vụ soạn tin đọc.

Tác vụ Claude trên cloud bị chặn hầu hết trang tin, nên GitHub Actions gom giúp trước mỗi lượt.
Chỉ đọc RSS và API công khai, xưng đúng là trình đọc RSS. Trang nào từ chối thì bỏ qua, không tìm cách lách.
"""
import datetime as dt
import email.utils
import html
import json
import re
import sys
import urllib.request
import xml.etree.ElementTree as ET
from concurrent.futures import ThreadPoolExecutor

NOW = dt.datetime.now(dt.timezone.utc)
VN = dt.timezone(dt.timedelta(hours=7))
KEEP_HOURS = 60
FEEDS = [
    ("The Hacker News", "https://feeds.feedburner.com/TheHackersNews"),
    ("SecurityWeek", "https://www.securityweek.com/feed/"),
    ("The Record", "https://therecord.media/feed"),
    ("Help Net Security", "https://www.helpnetsecurity.com/feed/"),
    ("Krebs on Security", "https://krebsonsecurity.com/feed/"),
    ("SANS ISC", "https://isc.sans.edu/rssfeed_full.xml"),
    ("Unit 42", "https://unit42.paloaltonetworks.com/feed/"),
    ("VnExpress Công nghệ", "https://vnexpress.net/rss/khoa-hoc-cong-nghe.rss"),
    ("VietNamNet Công nghệ", "https://vietnamnet.vn/cong-nghe.rss"),
    ("BleepingComputer (Google News)", "https://news.google.com/rss/search?q=site:bleepingcomputer.com+when:2d&hl=en-US&gl=US&ceid=US:en"),
    ("Báo Việt Nam (Google News)", "https://news.google.com/rss/search?q=%22an+ninh+m%E1%BA%A1ng%22+when:2d&hl=vi&gl=VN&ceid=VN:vi"),
    ("We Work Remotely", "https://weworkremotely.com/categories/remote-devops-sysadmin-jobs.rss"),
]
SECURITY = re.compile(r"security|bảo mật|an ninh mạng|an toàn thông tin|hacker|mã độc|lừa đảo|lỗ hổng|tấn công mạng|dữ liệu cá nhân|\bSOC\b|pentest", re.I)
FILTER = {"VnExpress Công nghệ", "VietNamNet Công nghệ", "We Work Remotely"}
UA = {"User-Agent": "rss-reader/1.0", "Accept": "application/rss+xml, application/xml, text/html;q=0.8, */*;q=0.5"}


def get(url, limit=3_000_000):
    with urllib.request.urlopen(urllib.request.Request(url, headers=UA), timeout=20) as r:
        return r.read(limit)


def text(s, n):
    s = re.sub(r"<[^>]+>", " ", html.unescape(s or ""))
    return re.sub(r"\s+", " ", html.unescape(s)).strip()[:n]


def feed(src):
    name, url = src
    out = []
    for it in ET.fromstring(get(url)).iter("item"):
        title, link = text(it.findtext("title"), 200), (it.findtext("link") or "").strip()
        try:
            when = email.utils.parsedate_to_datetime(it.findtext("pubDate"))
            when = when if when.tzinfo else when.replace(tzinfo=dt.timezone.utc)
        except (TypeError, ValueError):
            continue
        if not title or NOW - when > dt.timedelta(hours=KEEP_HOURS):
            continue
        raw = it.findtext("description") or ""
        if name in FILTER and not SECURITY.search(title + " " + raw):
            continue
        img = None
        for e in it.iter():
            u = e.get("url")
            if u and re.search(r"\.(jpe?g|png|webp)(\?|$)", u, re.I):
                img = u
                break
        if not img:
            m = re.search(r'<img[^>]+src="(https://[^"]+)"', html.unescape(raw))
            img = m.group(1) if m else None
        out.append({"source": name, "title": title, "url": link, "published": when.astimezone(VN).isoformat(timespec="minutes"),
                    "text": "" if "Google News" in name else text(raw, 700), "image": img})
    return out


def og_image(it):
    """Bài chưa có ảnh trong RSS: xem thẻ og:image của trang bài, trang từ chối thì thôi."""
    if it["image"] or "news.google.com" in it["url"] or not it["url"].startswith("https://"):
        return
    try:
        page = get(it["url"], 200_000).decode("utf-8", "replace")
        m = re.search(r'<meta[^>]+property="og:image"[^>]+content="(https://[^"]+)"', page) or \
            re.search(r'<meta[^>]+content="(https://[^"]+)"[^>]+property="og:image"', page)
        it["image"] = html.unescape(m.group(1)) if m else None
    except Exception:
        pass


def ctf():
    a, b = int(NOW.timestamp()), int((NOW + dt.timedelta(days=40)).timestamp())
    evs = json.loads(get(f"https://ctftime.org/api/v1/events/?limit=30&start={a}&finish={b}"))
    vn = lambda s: dt.datetime.fromisoformat(s).astimezone(VN).isoformat(timespec="minutes")
    return [{"title": e["title"], "url": e["ctftime_url"], "start": vn(e["start"]), "finish": vn(e["finish"]), "format": e["format"],
             "weight": e["weight"], "onsite": e["onsite"], "restrictions": e["restrictions"], "text": text(e["description"], 300)} for e in evs]


items, status = [], {}
with ThreadPoolExecutor(8) as ex:
    jobs = {s[0]: ex.submit(feed, s) for s in FEEDS}
    jobs["CTFtime"] = ex.submit(ctf)
    events = []
    for name, j in jobs.items():
        try:
            got = j.result()
            status[name] = len(got)
            if name == "CTFtime":
                events = got
            else:
                items += got
        except Exception as e:
            status[name] = "lỗi: " + str(e)[:80]
    items.sort(key=lambda i: i["published"], reverse=True)
    items = items[:160]
    list(ex.map(og_image, items))

out = {"updated": NOW.astimezone(VN).isoformat(timespec="seconds"), "status": status, "ctf": events, "items": items}
with open(sys.argv[1] if len(sys.argv) > 1 else "radar/sources.json", "w", encoding="utf-8", newline="\n") as f:
    json.dump(out, f, ensure_ascii=False, indent=1)
    f.write("\n")
for k, v in status.items():
    print(f"{k}: {v}")
print("có ảnh:", sum(1 for i in items if i["image"]), "trên", len(items))
