#!/usr/bin/env python3
"""Nhận dữ liệu do tác vụ cloud nộp lên, trộn vào bản đang có trên main.

Dùng: python3 tools/merge_data.py <thư mục chứa feed.json và lessons.json của tác vụ>
Tin trộn theo id nên không mất tin mà lịch quét việc làm trên máy vừa thêm. Bài học lấy bản mới hơn.
Dữ liệu sai schema thì dừng, main giữ nguyên.
"""
import json
import os
import subprocess
import sys

src = sys.argv[1]
FEED, LESSONS = "radar/feed.json", "questions/lessons.json"


def read(p):
    with open(p, encoding="utf-8") as f:
        return json.load(f)


def write(p, d):
    with open(p, "w", encoding="utf-8", newline="\n") as f:
        json.dump(d, f, ensure_ascii=False, indent=1)
        f.write("\n")


def check(*cmd):
    if subprocess.call([sys.executable, *cmd]) != 0:
        sys.exit("Dữ liệu không qua kiểm tra, không nhận: " + " ".join(cmd))


new = os.path.join(src, "feed.json")
if os.path.exists(new):
    cur, inc = read(FEED), read(new)
    items = {i["id"]: i for i in cur["items"]}
    before = set(items)
    for it in inc["items"]:
        items[it["id"]] = it
    cur["items"] = list(items.values())
    cur["updated"] = max(cur["updated"], inc["updated"])
    write(FEED, cur)
    check("tools/validate_radar.py", FEED, "--fix")
    check("tools/validate_radar.py", FEED)
    print("tin mới:", len(set(items) - before))

new = os.path.join(src, "lessons.json")
if os.path.exists(new):
    cur, inc = read(LESSONS), read(new)
    if inc.get("updated", "") > cur.get("updated", ""):
        write(LESSONS, inc)
        check("tools/validate_lessons.py", LESSONS, "--daily")
        print("bài học:", len(inc["lessons"]))
