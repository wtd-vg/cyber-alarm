#!/usr/bin/env python3
"""Kiểm tra file câu hỏi (assets/questions.json hoặc questions/daily.json).

Dùng: python3 tools/validate.py <file.json> [--daily]
Thoát mã 0 nếu hợp lệ, 1 nếu có lỗi (in ra từng lỗi).
"""
import json
import re
import sys

TOPICS = {"web", "network", "pentest", "soc", "dfir", "ctf", "crypto",
          "reverse", "malware", "linux", "news"}
# App đảo thứ tự đáp án, nên cấm các đáp án tham chiếu tới vị trí/đáp án khác
BANNED = re.compile(r"(tất cả|cả hai|cả 3|cả ba|không có đáp án|các đáp án trên|đáp án [abcd]\b|phương án [abcd]\b)", re.I)


def validate(path, daily):
    errors = []
    try:
        with open(path, encoding="utf-8") as f:
            data = json.load(f)
    except Exception as e:  # noqa: BLE001
        return [f"Không đọc được JSON: {e}"]
    qs = data.get("questions")
    if not isinstance(qs, list) or not qs:
        return ["Thiếu mảng 'questions' hoặc mảng rỗng"]
    ids = set()
    for i, q in enumerate(qs):
        where = f"câu #{i} ({q.get('id', '?')})"
        qid = q.get("id")
        if not isinstance(qid, str) or not qid:
            errors.append(f"{where}: thiếu id")
        elif qid in ids:
            errors.append(f"{where}: trùng id")
        else:
            ids.add(qid)
        if q.get("topic") not in TOPICS:
            errors.append(f"{where}: topic '{q.get('topic')}' không hợp lệ")
        text = q.get("q", "")
        if not isinstance(text, str) or len(text) < 10 or len(text) > 320:
            errors.append(f"{where}: câu hỏi rỗng hoặc dài quá 320 ký tự")
        opts = q.get("options")
        if not isinstance(opts, list) or not 2 <= len(opts) <= 6:
            errors.append(f"{where}: cần 2–6 đáp án")
            continue
        if any(not isinstance(o, str) or not o.strip() for o in opts):
            errors.append(f"{where}: có đáp án rỗng")
        if len({o.strip().lower() for o in opts}) != len(opts):
            errors.append(f"{where}: có đáp án trùng nhau")
        if any(len(o) > 140 for o in opts if isinstance(o, str)):
            errors.append(f"{where}: có đáp án dài quá 140 ký tự")
        for o in opts:
            if isinstance(o, str) and BANNED.search(o):
                errors.append(f"{where}: đáp án '{o}' phụ thuộc vị trí, không dùng được khi đảo thứ tự")
        ans = q.get("answer")
        if not isinstance(ans, int) or not 0 <= ans < len(opts):
            errors.append(f"{where}: answer ngoài phạm vi")
        exp = q.get("explain", "")
        if not isinstance(exp, str) or len(exp) < 20:
            errors.append(f"{where}: thiếu giải thích")
        elif re.search(r"\b(đáp án|phương án|option) [ABCD]\b", exp):
            errors.append(f"{where}: giải thích nhắc tới chữ cái đáp án (app đảo thứ tự)")
        if daily:
            if not re.fullmatch(r"\d{4}-\d{2}-\d{2}", str(q.get("date", ""))):
                errors.append(f"{where}: date phải dạng YYYY-MM-DD")
            src = q.get("source")
            if src is not None and not (isinstance(src, str) and src.startswith("https://")):
                errors.append(f"{where}: source phải là link https")
    return errors


def main():
    if len(sys.argv) < 2:
        print(__doc__)
        sys.exit(2)
    path = sys.argv[1]
    daily = "--daily" in sys.argv
    errors = validate(path, daily)
    if errors:
        print(f"❌ {path}: {len(errors)} lỗi")
        for e in errors:
            print("  -", e)
        sys.exit(1)
    with open(path, encoding="utf-8") as f:
        n = len(json.load(f)["questions"])
    print(f"✅ {path}: {n} câu hợp lệ")


if __name__ == "__main__":
    main()
