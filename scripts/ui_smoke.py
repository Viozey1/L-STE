#!/usr/bin/env python3
"""Render actual Android screens with a disposable fixture on a CI emulator only."""
import calendar
import datetime as dt
import json
import pathlib
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

PKG = "com.anka.teklif"
OUT = pathlib.Path("ui-screens")
OUT.mkdir(exist_ok=True)

def adb(*args, **kwargs):
    return subprocess.run(["adb", *args], check=True, capture_output=True, **kwargs).stdout

def shell(command, **kwargs):
    return adb("shell", command, **kwargs)

def launch():
    shell(f"am force-stop {PKG}")
    shell(f"am start -W -n {PKG}/.MainActivity")
    time.sleep(1.5)

def nodes():
    shell("uiautomator dump /sdcard/anka-ui.xml")
    return ET.fromstring(shell("cat /sdcard/anka-ui.xml")).iter("node")

def norm(s):
    return (s or "").strip().lower().replace("ı", "i").replace("i\u0307","i")

def find(label, attempt=5):
    for _ in range(attempt):
        found=[n for n in nodes() if norm(n.get("text"))==norm(label) or norm(n.get("content-desc"))==norm(label)]
        if found:
            return found
        time.sleep(.6)
    raise AssertionError(f"Screen element not found: {label}")

def find_contains(fragment, attempt=5):
    for _ in range(attempt):
        found=[n for n in nodes() if norm(fragment) in norm(n.get("text")) or norm(fragment) in norm(n.get("content-desc"))]
        if found:
            return found
        time.sleep(.6)
    raise AssertionError(f"Screen element containing {fragment!r} not found")

def tap_node(n):
    x1,y1,x2,y2=map(int,re.findall(r"\d+",n.get("bounds","")))
    shell(f"input tap {(x1+x2)//2} {(y1+y2)//2}")
    time.sleep(.5)

def tap(label, index=0):
    tap_node(find(label)[index])

def shot(name):
    time.sleep(.5)
    data=adb("exec-out","screencap","-p")
    assert data.startswith(b"\x89PNG"), "Screenshot missing"
    (OUT/name).write_bytes(data)
    print("Captured",name,flush=True)

def fixture():
    items=[
        ("p1","Dahua 5 MP Bullet Kamera","Kamera",110000,150000,4),
        ("p2","Dahua 8 Kanal XVR Kayıt Cihazı","Kayıt Cihazı",240000,320000,1),
        ("p3","1 TB Güvenlik Diski (HDD)","Disk",130000,180000,1),
        ("p4","Kablo ve Aksesuar","Aksesuar",70000,100000,1),
        ("p5","Montaj ve İşçilik","İşçilik",50000,200000,1),
    ]
    products=[dict(id=i,name=n,category=c,cost=k,price=p) for i,n,c,k,p,_ in items]
    products.insert(3,dict(id="p6",name="Cat6 UTP Kablo (305 m)",category="Aksesuar",cost=220000,price=280000))
    lines=[dict(productId=i,name=n,category=c,cost=k,price=p,qty=q) for i,n,c,k,p,q in items]
    now=dt.datetime.now()
    def stamp(months):
        n=now.year*12+now.month-1-months
        return int(dt.datetime(n//12,n%12+1,min(now.day,calendar.monthrange(n//12,n%12+1)[1])).timestamp()*1000)
    quote=dict(id="quote1",number="TKL-0001",customer="Örnek Müşteri",phone="+90 500 000 00 00",address="",notes="",status="Onaylandı",created=stamp(0),discount=100000,vat=20,validity=7,lines=lines)
    quotes=[quote]
    for j in range(2,25):
        state="Onaylandı" if j<=12 else "Bekliyor" if j<=19 else "Reddedildi"
        qty=3+j
        other=dict(quote,id=f"quote{j}",number=f"TKL-{j:04}",status=state,created=stamp((j-2)%6),discount=0,lines=[dict(lines[0],qty=qty)])
        quotes.append(other)
    data=dict(products=products,customers=[dict(id="c1",name="Örnek Müşteri",phone="+90 500 000 00 00",address="")],quotes=quotes,nextNumber=25,phone="+90 500 000 00 00",email="ornek@example.com",address="Türkiye")
    root=ET.Element("map");ET.SubElement(root,"string",name="data").text=json.dumps(data,ensure_ascii=False)
    ET.SubElement(root,"boolean",name="category_only_catalog_v1",value="true")
    payload=ET.tostring(root,encoding="utf-8",xml_declaration=True)
    shell(f"am force-stop {PKG}")
    # Release APK is deliberately not debuggable. Use the disposable AOSP CI
    # emulator's root adb only, and restore ownership and SELinux labels.
    assert shell("id -u").strip() == b"0", "Fixture needs a root-enabled CI emulator"
    appdir=f"/data/user/0/{PKG}"
    owner=shell(f"stat -c '%u:%g' {appdir}").decode().strip()
    assert re.fullmatch(r"\d+:\d+",owner), "Unexpected app data ownership"
    prefs=f"{appdir}/shared_prefs"
    target=f"{prefs}/anka_data_v1.xml"
    shell(f"mkdir -p {prefs}")
    shell(f"cat > {target}",input=payload)
    shell(f"chown {owner} {prefs} {target} && chmod 770 {prefs} && chmod 660 {target} && restorecon -RF {prefs}")

def main():
    apk=sys.argv[1]
    adb("root");adb("wait-for-device")
    shell("wm size 720x1280");shell("wm density 320")
    adb("install","-r",apk)
    # Confirm the app starts with category tabs only and no preloaded products.
    launch();tap("Ürünler")
    for category in ["Kamera","Kayıt Cihazı","Disk / HDD","Aksesuar","Kablo","PoE Switch","Adaptör","İşçilik"]:
        find(category)
    find_contains("Bu kategoride henüz ürün yok")
    shot("13-category-only.png")
    fixture()
    launch();find("Yeni Teklif Oluştur");shot("01-home.png")
    # Reinstall the published APK over a populated install, then verify data.
    adb("install","-r",apk)
    launch();tap("Ürünler");find("Dahua 5 MP Bullet Kamera")
    launch()
    tap("Ürünler");find("Dahua 5 MP Bullet Kamera");shot("02-products.png")
    tap("Ürün işlemleri",0);find("Düzenle");shot("08-product-menu.png");tap("Düzenle");tap("Kategori seç");find("Kategori");shot("09-category-picker.png");tap("Vazgeç")
    launch();tap("Yeni Teklif Oluştur");tap("Kayıtlı Müşteri Seç");find("Müşteri Seç");shot("10-customer-picker.png");tap("Örnek Müşteri");tap("Devam Et");find("Adedi artır")
    for _ in range(4):tap("Adedi artır",0)
    tap("Adedi artır",1);tap("Adedi artır",2);shot("03-new-quote.png")
    launch();tap("Teklifler");tap("TKL-0001");find("Genel Toplam");shot("04-quote-detail.png");tap("Onaylandı");find("Teklif Durumu");shot("11-status-dialog.png");tap("Vazgeç")
    tap("PDF");find("Teklif PDF Önizleme");shot("05-pdf.png")
    assert not any("PDF oluşturulamadı" in (n.get("text") or "") for n in nodes())
    launch();tap("Raporlar");find("Aylık Ciro");shot("06-reports.png");tap("Özel");tap("Tarih aralığı seç");find("Başlangıç Tarihi");shot("12-date-picker.png");tap("Vazgeç")
    shell("wm size 1080x2400");shell("wm density 440");launch();find("Yeni Teklif Oluştur");shot("07-home-tall.png")
    assert len(list(OUT.glob("*.png")))==13
    print("ANKA emulator smoke test passed",flush=True)

if __name__=="__main__":
    try:main()
    except Exception:
        try:shot("failure.png");(OUT/"logcat.txt").write_bytes(adb("logcat","-d","-t","350"))
        except Exception:pass
        raise

