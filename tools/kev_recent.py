#!/usr/bin/env python3
"""In các lỗ hổng mới được CISA thêm vào danh mục KEV (đang bị khai thác thực tế).

Dùng:
  python3 tools/kev_recent.py [số ngày, mặc định 3] [file.json]
Không đưa file thì tải bản sao chính thức của CISA trên GitHub (cisagov/kev-data),
vì trang cisa.gov thường chặn trình tải tự động.
"""
import datetime as dt
import json
import sys
import urllib.request

URL = "https://raw.githubusercontent.com/cisagov/kev-data/develop/known_exploited_vulnerabilities.json"


def main():
    days = int(sys.argv[1]) if len(sys.argv) > 1 else 3
    if len(sys.argv) > 2:
        with open(sys.argv[2], encoding="utf-8") as f:
            data = json.load(f)
    else:
        with urllib.request.urlopen(URL, timeout=60) as r:
            data = json.loads(r.read().decode("utf-8"))
    since = (dt.date.today() - dt.timedelta(days=days)).isoformat()
    vulns = sorted((v for v in data["vulnerabilities"] if v["dateAdded"] >= since),
                   key=lambda v: v["dateAdded"], reverse=True)
    print(f"KEV {data.get('catalogVersion')}: {len(vulns)} lỗ hổng thêm từ {since}")
    for v in vulns:
        print(f"- {v['dateAdded']} {v['cveID']} | {v['vendorProject']} {v['product']} | {v['vulnerabilityName']}"
              f" | ransomware: {v['knownRansomwareCampaignUse']} | hạn vá: {v['dueDate']}")
        print(f"  {v['shortDescription']}")


if __name__ == "__main__":
    main()
