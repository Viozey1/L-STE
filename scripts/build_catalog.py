#!/usr/bin/env python3
"""Build ANKA's offline, brand-free generic CCTV product catalog."""
import json
import pathlib
import time

ROOT = pathlib.Path(__file__).resolve().parents[1]
TARGET = ROOT / "app/src/main/assets/catalog_seed.json"


def photo(category, model, kind):
    if category == "Kamera":
        filename = {
            "Kamera": "camera", "Dome kamera": "dome-camera",
            "IP kamera": "ip-camera", "Wi-Fi kamera": "wifi-camera",
        }[kind]
    elif category == "Kayıt Cihazı":
        filename = "recorder"
    elif category == "HDD / SD":
        filename = "hdd" if model.startswith("HDD ") else "sd-card"
    elif category == "Aksesuar":
        if model.startswith("Kare buat "):
            filename = "square-junction-box"
        elif model.startswith("Yuvarlak buat "):
            filename = "round-junction-box"
        else:
            filename = {"BNC": "bnc", "Power jak": "power-jack",
                        "BNC + Power jak set": "bnc-power-jack-set"}[model]
    elif category == "PoE Switch":
        filename = "poe-switch"
    elif category == "Adaptör":
        filename = "adapter"
    elif category == "Kablo":
        filename = {"Kamera kablosu": "camera-cable", "CAT6 kablo": "cat6-cable"}[model]
    else:
        return ""
    return f"product_images/{filename}.webp"


def item(category, model, spec="", kind="", subcategory="", megapixels=""):
    return {
        "brand": "",
        "model": model,
        "category": category,
        "spec": spec,
        "source": "",
        "turkey": False,
        "subCategory": f"|{subcategory}|" if subcategory else "",
        "type": kind,
        "megapixels": megapixels,
        "photoModel": "",
        "photoBrand": "",
        "imageAsset": photo(category, model, kind),
    }


def build():
    rows = []
    for kind in ("Kamera", "Dome kamera", "IP kamera", "Wi-Fi kamera"):
        for mp in range(1, 11):
            rows.append(item("Kamera", f"{kind} {mp} MP", f"{mp} MP", kind, kind, str(mp)))

    for channels in (4, 8, 16, 32):
        rows.append(item("Kayıt Cihazı", f"Kayıt cihazı {channels} Kanal", f"{channels} Kanal"))

    for capacity in ("256 GB", "512 GB", "1 TB", "2 TB", "3 TB", "4 TB", "5 TB"):
        rows.append(item("HDD / SD", f"HDD {capacity}", capacity))
    for capacity in ("8 GB", "16 GB", "32 GB", "64 GB", "128 GB", "256 GB", "512 GB", "1 TB"):
        rows.append(item("HDD / SD", f"SD kart {capacity}", capacity))

    for size in ("10 × 10 cm", "15 × 15 cm", "20 × 20 cm"):
        rows.append(item("Aksesuar", f"Kare buat {size}", size))
    for size in ("10 cm", "12 cm", "15 cm"):
        rows.append(item("Aksesuar", f"Yuvarlak buat {size}", size))
    for name in ("BNC", "Power jak", "BNC + Power jak set"):
        rows.append(item("Aksesuar", name))

    for ports in (4, 8, 16, 24, 48):
        rows.append(item("PoE Switch", f"PoE Switch {ports} Kanal", f"{ports} Kanal"))

    for amps in (2, 3, 5, 10, 16):
        rows.append(item("Adaptör", f"Adaptör {amps}A", f"{amps}A"))

    rows.append(item("Kablo", "Kamera kablosu"))
    rows.append(item("Kablo", "CAT6 kablo"))

    assert len(rows) == len({(r["category"], r["model"]) for r in rows})
    assert all(not r["brand"] and not r["photoBrand"] for r in rows)
    photos = {r["imageAsset"] for r in rows if r["imageAsset"]}
    assert len(photos) == 16 and all(r["imageAsset"] for r in rows)
    assert all((TARGET.parent / path).is_file() for path in photos)
    TARGET.parent.mkdir(parents=True, exist_ok=True)
    TARGET.write_text(
        json.dumps({"updated": int(time.time() * 1000), "items": rows}, ensure_ascii=False, separators=(",", ":")),
        encoding="utf-8",
    )
    print(f"ANKA offline catalog: {len(rows)} brand-free generic product options", flush=True)


if __name__ == "__main__":
    build()
