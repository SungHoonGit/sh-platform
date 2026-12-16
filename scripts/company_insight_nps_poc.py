#!/usr/bin/env python3
"""NPS monthly CSV POC validator (no DB write, no secret output).

Usage:
  python scripts/company_insight_nps_poc.py --csv ./sample.csv
"""
from __future__ import annotations

import argparse
import csv
import hashlib
from pathlib import Path

REQUIRED_HINTS = {
    "yyyymm": ["자료생성년월", "생성년월", "년월"],
    "name": ["사업장명", "사업장"],
    "biz_no": ["사업자등록번호", "사업자번호"],
    "addr": ["주소", "소재지"],
    "subscribers": ["가입자수", "가입자 수"],
    "acquired": ["신규취득자수", "신규취득", "취득자수"],
    "lost": ["상실가입자수", "상실", "상실자수"],
}


def sha256(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as f:
        for chunk in iter(lambda: f.read(1024 * 1024), b""):
            h.update(chunk)
    return h.hexdigest()


def detect_encoding(path: Path) -> str:
    for enc in ("utf-8-sig", "cp949", "euc-kr", "utf-8"):
        try:
            path.read_text(encoding=enc)[:4096]
            return enc
        except Exception:
            continue
    return "utf-8"


def find_col(headers: list[str], hints: list[str]) -> str | None:
    for h in headers:
        nh = h.replace(" ", "")
        for hint in hints:
            if hint.replace(" ", "") in nh:
                return h
    return None


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--csv", required=True)
    ap.add_argument("--rows", type=int, default=5)
    args = ap.parse_args()

    path = Path(args.csv)
    if not path.exists():
        print(f"[FAIL] file not found: {path}")
        return 2

    enc = detect_encoding(path)
    digest = sha256(path)
    print(f"file={path.name}")
    print(f"sha256={digest}")
    print(f"encoding={enc}")

    with path.open("r", encoding=enc, newline="") as f:
        sample = f.read(8192)
        f.seek(0)
        try:
            dialect = csv.Sniffer().sniff(sample, delimiters=",\t|;")
            delim = dialect.delimiter
        except Exception:
            delim = ","
        reader = csv.DictReader(f, delimiter=delim)
        headers = reader.fieldnames or []
        print(f"delimiter={repr(delim)}")
        print(f"columns={len(headers)}")
        for h in headers:
            print(f"header\t{h}")

        mapping = {k: find_col(headers, v) for k, v in REQUIRED_HINTS.items()}
        for k, v in mapping.items():
            print(f"map\t{k}\t{v or 'MISSING'}")

        biz_col = mapping["biz_no"]
        checked = 0
        full10 = 0
        masked = 0
        for row in reader:
            if checked >= args.rows:
                break
            checked += 1
            biz = (row.get(biz_col, "") if biz_col else "").strip()
            digits = "".join(ch for ch in biz if ch.isdigit())
            if len(digits) == 10:
                full10 += 1
            if "*" in biz or "X" in biz.upper():
                masked += 1
            print(f"sample\t#{checked}\tbiz_digits={len(digits)}\tmasked={'yes' if ('*' in biz or 'X' in biz.upper()) else 'no'}")

        print(f"sample_checked={checked}")
        print(f"biz_full_10={full10}")
        print(f"biz_masked={masked}")
        if biz_col is None:
            print("[WARN] business number column not detected")
            return 1
        if checked > 0 and full10 == 0:
            print("[WARN] no full 10-digit business numbers in sample")
            return 1
        print("[OK] basic CSV checks passed")
        return 0


if __name__ == "__main__":
    raise SystemExit(main())
