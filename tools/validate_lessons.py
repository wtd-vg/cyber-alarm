#!/usr/bin/env python3
"""Kiểm tra file bài học (app/src/main/assets/lessons.json hoặc questions/lessons.json).

Dùng: python3 tools/validate_lessons.py <file.json> [--daily]
Thoát mã 0 nếu hợp lệ, 1 nếu có lỗi (in ra từng lỗi).

Quy tắc quan trọng nhất: đáp án đầu tiên của mỗi câu phải xuất hiện trong body
(sau khi chuẩn hoá), để người đang ngái ngủ luôn tìm được đáp án bằng cách đọc bài.
Hàm norm() phải giống hệt LessonBank.normalize() trong app.
"""
import json
import re
import sys
import unicodedata

TOPICS = {"web", "network", "pentest", "soc", "dfir", "ctf", "crypto",
          "reverse", "malware", "linux", "news", "cloud"}


def norm(s):
    """Chuẩn hoá để so đáp án: bỏ dấu tiếng Việt, chữ thường, bỏ nháy, gạch nối thành dấu cách."""
    s = s.replace("đ", "d").replace("Đ", "D")
    s = unicodedata.normalize("NFD", s)
    s = "".join(c for c in s if unicodedata.category(c) != "Mn")
    s = s.lower()
    s = re.sub(r"[`\"'“”‘’]", "", s)
    s = re.sub(r"[-_]", " ", s)
    s = re.sub(r"\s+", " ", s).strip()
    s = s.rstrip(".").strip()
    return s


def validate(path, daily):
    errors = []
    try:
        with open(path, encoding="utf-8") as f:
            data = json.load(f)
    except Exception as e:  # noqa: BLE001
        return [f"Không đọc được JSON: {e}"]
    lessons = data.get("lessons")
    if not isinstance(lessons, list) or not lessons:
        return ["Thiếu mảng 'lessons' hoặc mảng rỗng"]
    ids = set()
    for i, ls in enumerate(lessons):
        where = f"bài #{i} ({ls.get('id', '?')})"
        lid = ls.get("id")
        if not isinstance(lid, str) or not lid:
            errors.append(f"{where}: thiếu id")
        elif lid in ids:
            errors.append(f"{where}: trùng id")
        else:
            ids.add(lid)
        if ls.get("topic") not in TOPICS:
            errors.append(f"{where}: topic '{ls.get('topic')}' không hợp lệ")
        title = ls.get("title", "")
        if not isinstance(title, str) or not 5 <= len(title) <= 90:
            errors.append(f"{where}: title phải dài 5–90 ký tự")
        body = ls.get("body", "")
        if not isinstance(body, str) or not 300 <= len(body) <= 1800:
            errors.append(f"{where}: body phải dài 300–1800 ký tự (hiện {len(body) if isinstance(body, str) else '?'})")
            body = body if isinstance(body, str) else ""
        if body.count("`") % 2:
            errors.append(f"{where}: số dấu ` trong body bị lẻ")
        nbody = norm(body)
        items = ls.get("questions")
        if not isinstance(items, list) or not 1 <= len(items) <= 3:
            errors.append(f"{where}: cần 1–3 câu hỏi")
            continue
        for k, it in enumerate(items):
            w = f"{where} câu {k + 1}"
            q = it.get("q", "")
            if not isinstance(q, str) or not 10 <= len(q) <= 220:
                errors.append(f"{w}: câu hỏi phải dài 10–220 ký tự")
            ans = it.get("answers")
            if not isinstance(ans, list) or not ans or any(not isinstance(a, str) or not norm(a) for a in ans):
                errors.append(f"{w}: answers phải là danh sách chuỗi không rỗng")
                continue
            if any(len(a) > 40 for a in ans):
                errors.append(f"{w}: đáp án dài quá 40 ký tự, khó gõ trên điện thoại")
            if len({norm(a) for a in ans}) != len(ans):
                errors.append(f"{w}: có hai cách viết đáp án trùng nhau sau khi chuẩn hoá")
            if norm(ans[0]) not in nbody:
                errors.append(f"{w}: đáp án '{ans[0]}' không có trong body, người dùng không tìm được")
            exp = it.get("explain", "")
            if not isinstance(exp, str) or len(exp) < 20:
                errors.append(f"{w}: thiếu giải thích")
            hint = it.get("hint")
            if hint is not None and (not isinstance(hint, str) or norm(ans[0]) in norm(hint)):
                errors.append(f"{w}: hint phải là chuỗi và không được chứa đáp án")
        if daily:
            if not re.fullmatch(r"\d{4}-\d{2}-\d{2}", str(ls.get("date", ""))):
                errors.append(f"{where}: date phải dạng YYYY-MM-DD")
            src = ls.get("source")
            if src is not None and not (isinstance(src, str) and src.startswith("https://")):
                errors.append(f"{where}: source phải là link https hoặc null")
    return errors


def main():
    if len(sys.argv) < 2:
        print(__doc__)
        sys.exit(2)
    path = sys.argv[1]
    errors = validate(path, "--daily" in sys.argv)
    if errors:
        print(f"❌ {path}: {len(errors)} lỗi")
        for e in errors:
            print("  -", e)
        sys.exit(1)
    with open(path, encoding="utf-8") as f:
        n = len(json.load(f)["lessons"])
    print(f"✅ {path}: {n} bài hợp lệ")


if __name__ == "__main__":
    main()
