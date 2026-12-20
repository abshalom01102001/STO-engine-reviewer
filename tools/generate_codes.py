#!/usr/bin/env python3
"""Generate random activation codes and optionally seed them into the database.

Examples:
    python tools/generate_codes.py --count 500
    python tools/generate_codes.py --count 500 --seed-db

The plaintext list is written to a local, gitignored file. The database stores
only hashes, so the file is the only copy of the usable codes.
"""
import argparse
import secrets
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT))

import app as backend  # noqa: E402

# Ambiguous characters (I, O, 0, 1) are omitted to reduce typing mistakes.
ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"


def generate_code():
    groups = ["".join(secrets.choice(ALPHABET) for _ in range(4)) for _ in range(3)]
    return "-".join(groups)


def generate_unique_codes(count):
    codes = set()
    while len(codes) < count:
        codes.add(generate_code())
    return sorted(codes)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--count", type=int, default=500, help="number of codes to generate")
    parser.add_argument(
        "--out",
        default="activation_codes.local.txt",
        help="output file (default: activation_codes.local.txt)",
    )
    parser.add_argument(
        "--seed-db",
        action="store_true",
        help="insert the generated code hashes into the configured database",
    )
    args = parser.parse_args()

    if args.count < 1:
        parser.error("--count must be at least 1")

    codes = generate_unique_codes(args.count)
    out_path = Path(args.out)
    if not out_path.is_absolute():
        out_path = ROOT / out_path
    out_path.write_text("\n".join(codes) + "\n", encoding="utf-8")
    print(f"Wrote {len(codes)} codes to {out_path}")

    if args.seed_db:
        conn = None
        try:
            conn = backend.get_db()
            backend.init_db(conn)
            inserted = backend.insert_codes(conn, codes)
            print(f"Inserted {inserted} new code hashes into the database")
        except RuntimeError as exc:
            print(f"Could not seed database: {exc}", file=sys.stderr)
            return 1
        finally:
            if conn is not None:
                conn.close()

    return 0


if __name__ == "__main__":
    raise SystemExit(main())
