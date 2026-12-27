#!/usr/bin/env python3
"""Build an offline technical catalog from public CC0 data; no personal prices."""
import json
import pathlib
import re
import time
import urllib.request
from collections import Counter

ROOT = pathlib.Path(__file__).resolve().parents[1]
TARGET = ROOT / "app/src/main/assets/catalog_seed.json"
BRANDS = {b.casefold(): b for b in ("Dahua", "Hikvision", "HiLook", "Uniview")}
TYPES = {"bullet": "Bullet kamera", "dome": "Dome kamera", "turret": "Turret kamera",
         "ptz": "PTZ kamera", "box": "Box kamera", "fisheye": "Balıkgözü kamera",
         "panoramic": "Panoramik kamera", "dual-lens": "Çift lensli kamera",
         "nvr": "NVR", "dvr": "DVR", "xvr": "XVR", "hybrid": "Hibrit kayıt cihazı"}


def scalar(v):
    if isinstance(v, bool):
        return "Var" if v else "Yok"
    return str(v).strip()[:512] if isinstance(v, (int, float, str)) else ""


def normalize(row, recorder):
    brand = BRANDS.get(scalar(row.get("brand")).casefold())
    model = scalar(row.get("model"))
    if not brand or not model:
        return None
    category = "Kayıt Cihazı" if recorder else "Kamera"
    kind = scalar(row.get("kind" if recorder else "type"))
    connectivity = [scalar(v).casefold() for v in row.get("connectivity", []) or []] if not recorder else []
    features = " ".join(scalar(v).casefold() for v in row.get("features", []) or []) if not recorder else ""
    if recorder:
        sub_category = ""
    elif any(v in {"coax", "analog"} for v in connectivity):
        formats = []
        if "ahd" in features: formats.append("AHD kamera")
        if re.search(r"\b(?:hd[- ]?)?tvi\b", features): formats.append("HD-TVI kamera")
        if re.search(r"\b(?:hd[- ]?)?cvi\b", features): formats.append("HD-CVI kamera")
        if re.search(r"\b(?:cvbs|pal|ntsc)\b", features): formats.append("Analog kamera")
        sub_category = "|" + "|".join(formats or ["Analog kamera"]) + "|"
    else:
        sub_category = "|Wi-Fi kamera|" if any(v in {"wifi", "wi-fi"} for v in connectivity) else "|IP kamera|"
    details = [TYPES.get(kind.lower(), kind)] if kind else []
    if connectivity:
        details.append("Bağlantı: " + (", ".join(connectivity) if connectivity else ""))
    if not recorder and sub_category and "coax" in connectivity:
        details.append("Video formatı: " + ", ".join(x.replace(" kamera","") for x in sub_category.strip("|").split("|")))
    fields = [("resolution", "label", "Çözünürlük"),
              ("resolution", "megapixels", "MP"), ("lens", "focal_length_mm", "Lens (mm)"),
              ("night_vision", "range_m", "Gece görüşü (m)"), ("channels", "ip", "IP kanal"),
              ("channels", "analog", "Analog kanal"), ("poe", "ports", "PoE port"),
              ("audio", "microphone", "Mikrofon"), ("audio", "two_way", "Çift yönlü ses")]
    if recorder:
        fields += [("storage", "bays", "Disk yuvası"), ("storage", "max_capacity_per_bay_tb", "Disk başına TB")]
    for field, key, name in fields:
        entry = row.get(field)
        value = scalar(entry.get(key)) if isinstance(entry, dict) else ""
        if value:
            details.append(f"{name}: {value}")
    if scalar(row.get("ip_rating")):
        details.append("Koruma: " + scalar(row["ip_rating"]))
    source = next((s[:512] for s in row.get("sources", []) or [] if isinstance(s, str) and s.startswith("https://")), "")
    turkey = any(scalar(s).casefold() in {"tr", "turkey", "türkiye"} for s in row.get("markets", []) or [])
    return dict(brand=brand, model=model, category=category, spec=" • ".join(details), source=source, turkey=turkey, subCategory=sub_category)


def fetch(file):
    urls = [f"https://www.cctv-database.com/{file}",
            f"https://raw.githubusercontent.com/ch-bas/cctv-camera-database/main/data/{file}"]
    for url in urls:
        try:
            req = urllib.request.Request(url, headers={"User-Agent": "ANKA-Catalog/1.0", "Accept": "application/json"})
            with urllib.request.urlopen(req, timeout=90) as response:
                if not response.geturl().startswith("https://"):
                    raise ValueError("HTTPS required")
                raw = response.read(160 * 1024 * 1024 + 1)
            if len(raw) > 160 * 1024 * 1024:
                raise ValueError("Data too large")
            rows = json.loads(raw)
            if not isinstance(rows, list) or not rows:
                raise ValueError("Invalid data")
            print(f"{file}: {len(rows)} rows from {url}", flush=True)
            return rows
        except Exception as exc:
            print(f"{url}: {exc}", flush=True)
    raise RuntimeError("Open catalog download failed: " + file)


def build():
    products = {}
    for file, recorder in (("cameras.json", False), ("nvrs.json", True)):
        for row in fetch(file):
            if not isinstance(row, dict):
                continue
            item = normalize(row, recorder)
            if item:
                products.setdefault((item["category"], item["brand"].upper(), item["model"].upper()), item)
    counts = Counter((i["brand"], i["category"]) for i in products.values())
    for brand in BRANDS.values():
        for cat in ("Kamera", "Kayıt Cihazı"):
            assert counts[brand, cat] > 0, (brand, cat)
    assert len(products) >= 5000, "Incomplete dataset"
    items = sorted(products.values(), key=lambda i: (not i["turkey"], i["brand"], i["model"]))
    TARGET.parent.mkdir(parents=True, exist_ok=True)
    TARGET.write_text(json.dumps({"updated": int(time.time() * 1000), "items": items}, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
    print(f"CC0 offline catalog: {len(items)} records; {dict(counts)}", flush=True)


if __name__ == "__main__":
    build()
