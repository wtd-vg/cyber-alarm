#!/usr/bin/env python3
"""Ghép tools/lessons_bank.py thành app/src/main/assets/lessons.json rồi kiểm tra."""
import json
import os
import subprocess
import sys
from collections import Counter

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)

from lessons_bank import LESSONS  # noqa: E402

out = []
for i, (topic, title, body, items) in enumerate(LESSONS, start=1):
    out.append({
        "id": f"L{i:03d}",
        "topic": topic,
        "title": title,
        "body": body,
        "questions": [{"q": q, "answers": answers, "explain": explain} for q, answers, explain in items],
    })

dst = os.path.join(HERE, "..", "app", "src", "main", "assets", "lessons.json")
with open(dst, "w", encoding="utf-8", newline="\n") as f:
    json.dump({"version": 1, "lessons": out}, f, ensure_ascii=False, indent=1)
    f.write("\n")

print("Theo chủ đề:", dict(Counter(ls["topic"] for ls in out)))
sys.exit(subprocess.call([sys.executable, os.path.join(HERE, "validate_lessons.py"), dst]))
