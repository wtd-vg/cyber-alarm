#!/usr/bin/env python3
"""Ghép các file bank_*.py thành app/src/main/assets/questions.json rồi kiểm tra."""
import json
import os
import subprocess
import sys
from collections import Counter

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)

from bank_web_net import WEB, NETWORK  # noqa: E402
from bank_offense_defense import PENTEST, SOC, DFIR  # noqa: E402
from bank_tech import CRYPTO, CTF, REVERSE, MALWARE, LINUX  # noqa: E402

ALL = WEB + NETWORK + PENTEST + SOC + DFIR + CRYPTO + CTF + REVERSE + MALWARE + LINUX

out = []
for i, (topic, q, options, explain) in enumerate(ALL, start=1):
    out.append({
        "id": f"b{i:03d}",
        "topic": topic,
        "q": q,
        "options": options,
        "answer": 0,  # đáp án đúng luôn ở đầu, app tự đảo
        "explain": explain,
    })

dst = os.path.join(HERE, "..", "app", "src", "main", "assets", "questions.json")
with open(dst, "w", encoding="utf-8") as f:
    json.dump({"version": 1, "questions": out}, f, ensure_ascii=False, indent=1)

print("Theo chủ đề:", dict(Counter(q["topic"] for q in out)))
sys.exit(subprocess.call([sys.executable, os.path.join(HERE, "validate.py"), dst]))
