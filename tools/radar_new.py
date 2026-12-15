#!/usr/bin/env python3
"""In các tin mới trong radar/feed.json so với một commit trước, dạng Markdown, để soạn bản tóm tắt.

Dùng:
  python3 tools/radar_new.py              # so với lần tóm tắt trước (commit có "[tóm tắt]"),
                                          # chưa có thì so với bản feed của 12 giờ trước
  python3 tools/radar_new.py <git-rev>    # so với bản feed ở commit <git-rev>
"""
import json
import subprocess
import sys

FEED = "radar/feed.json"
CAT_NAMES = {"job": "Tuyển dụng", "talent": "Săn tài năng", "event": "Hội thảo, sự kiện",
             "course": "Khoá học", "news": "Tin tức"}


def git(*args):
    return subprocess.run(["git", *args], capture_output=True, text=True, encoding="utf-8").stdout.strip()


def base_rev():
    rev = git("log", "-1", "--format=%H", "--grep=\\[tóm tắt\\]", "--", FEED)
    if rev:
        return rev, "lần tóm tắt trước"
    rev = git("rev-list", "-1", "--before=12 hours ago", "HEAD", "--", FEED)
    return rev, "12 giờ trước"


def main():
    if len(sys.argv) > 1:
        rev, label = sys.argv[1], sys.argv[1]
    else:
        rev, label = base_rev()
    old_ids = set()
    if rev:
        blob = git("show", f"{rev}:{FEED}")
        if blob:
            old_ids = {it["id"] for it in json.loads(blob).get("items", [])}
    with open(FEED, encoding="utf-8") as f:
        items = json.load(f)["items"]
    new = [it for it in items if it["id"] not in old_ids]
    print(f"{len(new)} tin mới so với {label}" + (f" ({rev[:7]})" if rev else " (chưa có bản cũ)"))
    for cat in ("job", "talent", "event", "course", "news"):
        group = [it for it in new if it["cat"] == cat]
        if not group:
            continue
        print(f"\n## {CAT_NAMES[cat]}")
        for it in group:
            flag = "[GẤP] " if it["urgent"] else ""
            extra = []
            if it.get("deadline"):
                extra.append(f"hạn {it['deadline']}")
            if it.get("event_date"):
                extra.append(f"ngày {it['event_date']}")
            if it.get("location"):
                extra.append(it["location"])
            tail = f" ({', '.join(extra)})" if extra else ""
            print(f"- {flag}{it['title']}{tail}: {it['summary']} {it['url']}")


if __name__ == "__main__":
    main()
