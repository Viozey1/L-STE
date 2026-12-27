#!/usr/bin/env python3
"""Generate the intentionally empty ANKA catalog shell until the user supplies products."""
import json
import pathlib
import time

ROOT = pathlib.Path(__file__).resolve().parents[1]
TARGET = ROOT / "app/src/main/assets/catalog_seed.json"


def build():
    TARGET.parent.mkdir(parents=True, exist_ok=True)
    TARGET.write_text(
        json.dumps({"updated": int(time.time() * 1000), "items": []}, ensure_ascii=False, separators=(",", ":")),
        encoding="utf-8",
    )
    print("ANKA category-only catalog: 0 products; categories remain in Store.CATEGORIES", flush=True)


if __name__ == "__main__":
    build()
