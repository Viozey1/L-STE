#!/usr/bin/env python3
"""Bundle representative product photos from each catalog item source.
HTML product pages use their declared primary product image; multi-product PDFs retain
exact model matching to avoid assigning unrelated photos. Missing images stay blank.
"""
import hashlib, html, json, pathlib, re, urllib.parse, urllib.request, time
from html.parser import HTMLParser

ROOT=pathlib.Path(__file__).resolve().parents[1]
ASSETS=ROOT/"app/src/main/assets"
OUT=ASSETS/"product_images"
MANIFEST=ASSETS/"product_images.json"
UA="ANKA-ProductImages/1.0 (+offline catalog asset builder)"
MAX_BYTES=12*1024*1024

def norm(s): return re.sub(r"[^A-Z0-9]", "", str(s).upper())
def token_present(text, model):
    m=norm(model); t=norm(text)
    return len(m)>=4 and m in t

class Images(HTMLParser):
    def __init__(self):
        super().__init__(); self.candidates=[]; self.og=[]
    def handle_starttag(self,tag,attrs):
        a=dict(attrs)
        if tag=="meta" and (a.get("property") in ("og:image","og:image:secure_url") or a.get("name")=="twitter:image"):
            v=a.get("content","")
            if v:self.candidates.append(v); self.og.append(v)
        if tag=="img":
            v=a.get("src") or a.get("data-src") or a.get("data-original")
            if v:self.candidates.append(v)

def get(url):
    req=urllib.request.Request(url,headers={"User-Agent":UA,"Accept":"text/html,application/pdf,image/*,*/*;q=0.8"})
    with urllib.request.urlopen(req,timeout=18) as r:
        final=r.geturl()
        if not final.startswith("https://"): raise ValueError("non-HTTPS redirect")
        data=r.read(MAX_BYTES+1); ctype=r.headers.get("Content-Type","").lower()
    if len(data)>MAX_BYTES: raise ValueError("source too large")
    return data,ctype,final

def image_bytes(data,ctype):
    if not data:return False
    if ctype.startswith("image/"):return data.startswith((b"\xff\xd8\xff",b"\x89PNG\r\n\x1a\n",b"RIFF"))
    return data.startswith((b"\xff\xd8\xff",b"\x89PNG\r\n\x1a\n",b"RIFF"))

def convert(data, dest):
    try:
        from PIL import Image
        import io
        im=Image.open(io.BytesIO(data)).convert("RGB")
        if im.width<100 or im.height<70:return False
        im.thumbnail((640,480))
        dest.parent.mkdir(parents=True,exist_ok=True)
        im.save(dest,"WEBP",quality=82,method=5)
        return True
    except Exception:return False

def main():
    rows=[]
    for p in (ASSETS/"catalog_seed.json",ASSETS/"catalog_accessories.json"):
        if p.exists():
            obj=json.loads(p.read_text(encoding="utf-8"))
            rows.extend(obj["items"] if isinstance(obj,dict) else obj)
    OUT.mkdir(parents=True,exist_ok=True)
    manifest={}; used=set(); source_cache={}
    ok=0; missing=0
    for n,item in enumerate(rows,1):
        category=item.get("category","")
        camera = category == "Kamera"
        brand = item.get("brand","")
        model = item.get("model","") if camera else (item.get("photoModel") or item.get("model",""))
        key=f"{category}|{str(item.get('brand','')).upper()}|{str(item.get('model','')).upper()}"
        source=item.get("source","")
        local_image=item.get("imageAsset","")
        if local_image and (ASSETS/local_image).is_file():
            manifest[key]=local_image; ok+=1; continue
        if not source.startswith("https://") or (not model and not camera):
            missing+=1; continue
        try:
            cache_key=source+'|'+("CAMERA-GROUP" if camera else norm(model))
            if cache_key not in source_cache:
                data,ctype,final=get(source)
                page_text=""; candidates=[]
                is_pdf = "pdf" in ctype or data.startswith(b"%PDF")
                if is_pdf:
                    import fitz
                    doc=fitz.open(stream=data,filetype="pdf")
                    page_text=" ".join(page.get_text() for page in doc)
                    for page in doc:
                        # Camera groups use one representative photo; no model-code matching.
                        if not camera and not token_present(page.get_text(),model): continue
                        for info in page.get_images(full=True):
                            xref=info[0]
                            try:
                                raw=doc.extract_image(xref)["image"]
                                candidates.append((raw,"image/embedded"))
                            except Exception:pass
                elif "html" in ctype or b"<html" in data[:2048].lower() or b"<!doctype" in data[:2048].lower():
                    decoded=data.decode("utf-8","ignore")
                    page_text=re.sub(r"<[^>]+>"," ",decoded)
                    parser=Images(); parser.feed(decoded)
                    # Prefer the page's declared primary image. If absent, accept a lone image only.
                    selected=parser.og[:1] if parser.og else (parser.candidates[:1] if len(parser.candidates)==1 else [])
                    candidates=[(urllib.request.urljoin(final,html.unescape(u)),"url") for u in selected]
                source_cache[cache_key]=(page_text,candidates)
            page_text,candidates=source_cache[cache_key]
            # HTML sources are item-specific product pages; use their declared primary image.
            # PDFs can contain many products, so keep exact model matching for those.
            if is_pdf and not camera and not token_present(page_text,model):
                raise ValueError("model not verified in source PDF")
            accepted=False
            for candidate,kind in candidates:
                if kind=="url":
                    if not candidate.startswith("https://"):continue
                    raw,ct,_=get(candidate)
                    if not image_bytes(raw,ct):continue
                else: raw=candidate
                digest=hashlib.sha256(raw).hexdigest()
                if digest in used:continue
                filename=hashlib.sha256(key.encode()).hexdigest()[:24]+".webp"
                dest=OUT/filename
                if convert(raw,dest):
                    used.add(digest);manifest[key]="product_images/"+filename;ok+=1;accepted=True;break
            if not accepted:missing+=1
        except Exception as exc:
            missing+=1
            label = model if not camera else model
            print(f"NO IMAGE {brand} {label}: {str(exc)[:120]}",flush=True)
        if n%100==0: print(f"Checked {n}/{len(rows)}; unique verified photos={ok}; missing={missing}",flush=True)
    MANIFEST.write_text(json.dumps({"schema":1,"images":manifest,"verified":ok,"missing":missing},ensure_ascii=False,separators=(",",":")),encoding="utf-8")
    print(f"Verified unique photos: {ok}; no verified photo: {missing}; manifest entries: {len(manifest)}",flush=True)

if __name__=="__main__":main()
