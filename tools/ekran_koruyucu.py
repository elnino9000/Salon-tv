#!/usr/bin/env python3
"""Ekran koruyucu: tarihten önemli fotoğraflar (savaşlar, olaylar, insanlar, şehirler) → ekran-koruyucu.json

Kaynak: Wikimedia Commons. Önce topluluğun seçtiği "Seçkin tarihî resimler"in hepsi, sonra büyük tarihî
arşivlerden (dünya savaşları, Gelibolu, Kurtuluş Savaşı, Atatürk, eski İstanbul, Prokudin-Gorski renkli
fotoğrafları, Apollo, büyük fotoğrafçılar…) rastgele, yatay ve yüksek çözünürlüklü kareler. Haritalar,
tablolar, belgeler ve ağır sahneler atlanır. GitHub Actions bunu haftada bir çalıştırır; seçki her hafta değişir.
Wikimedia API kurallarına uyulur: sıralı istekler, açıklayıcı User-Agent, 429/maxlag durumunda bekleme.

Kullanım: python3 tools/ekran_koruyucu.py veri/ekran-koruyucu.json
"""
import html
import json
import random
import re
import subprocess
import sys
import time
import urllib.parse
from datetime import datetime, timezone

API = "https://commons.wikimedia.org/w/api.php"
UA = "SalonTV/1.0 (open-source Android TV app; weekly screensaver list)"
PREFIX = "Featured pictures/Historical"
# Seçkin (küratörlü) kategoriler: hepsi alınır
FEATURED = [
    "Featured historical images", "Featured pictures of history",
    "Featured pictures of World War I", "Featured pictures of World War II",
    "Featured pictures of military history", "Featured pictures of historical events",
]
# Büyük tarihî arşivler: (kategori, derinlik, en fazla alt kategori, en fazla fotoğraf)
# Yalnızca yatay ve büyük kareler alınır. Vahşet/ceset içeren kategoriler bilerek yok (aile ekranı).
ARCHIVES = [
    ("Photographs by Sergey Prokudin-Gorsky", 2, 40, 600),      # 1905-1915 renkli fotoğraflar
    ("Prokudin-Gorskii Collection (LOC)", 2, 40, 400),
    ("Photographs of World War I", 3, 120, 500),
    ("Photographs of World War II", 3, 120, 600),
    ("World War II", 3, 250, 900),
    ("United States Army Signal Corps photographs of World War II", 2, 60, 300),
    ("Imperial War Museums - Second World War official collection", 2, 60, 400),
    ("Gallipoli campaign", 2, 60, 250),
    ("Turkish War of Independence", 2, 60, 250),
    ("Photographs of Mustafa Kemal Atatürk", 1, 20, 200),
    ("Mustafa Kemal Atatürk in photography", 1, 20, 200),
    ("Mustafa Kemal Atatürk", 2, 40, 200),
    ("Abdullah Frères", 1, 20, 200),
    ("Photographs by Sébah & Joaillier", 1, 20, 200),
    ("Photographs by Abdullah Frères", 1, 20, 200),
    ("Istanbul in the 1900s", 2, 40, 150),
    ("Istanbul in the 19th century", 2, 40, 150),
    ("Apollo 11", 2, 40, 200),
    ("Apollo program", 2, 60, 250),
    ("Photographs by Dorothea Lange", 1, 20, 200),
    ("Photographs by Lewis Hine", 1, 20, 200),
    ("Photographs by Mathew Brady", 1, 20, 200),
    ("Photographs by Ansel Adams", 1, 20, 150),
    ("Photographs by Frank Hurley", 1, 20, 150),
    ("RMS Titanic (ship, 1912)", 2, 30, 100),
    ("Wright brothers", 2, 30, 100),
    ("1906 San Francisco earthquake and fire", 2, 30, 100),
    ("Hindenburg disaster", 1, 10, 40),
    ("Dust Bowl", 1, 20, 100),
    ("Great Depression in the United States", 2, 40, 150),
    ("March on Washington for Jobs and Freedom", 1, 10, 60),
    ("Women's suffrage in the United States", 2, 30, 100),
    ("Ellis Island", 2, 30, 100),
    ("Fall of the Berlin Wall (1989)", 1, 20, 100),
    ("Istanbul in the 1910s", 1, 30, 60), ("Istanbul in the 1920s", 1, 30, 60), ("Istanbul in the 1930s", 1, 30, 60),
    ("Ankara in the 1920s", 1, 30, 60), ("Ankara in the 1930s", 1, 30, 60), ("Izmir in the 1920s", 1, 20, 40),
    ("Paris in the 1900s", 1, 30, 50), ("Paris in the 1920s", 1, 30, 50), ("Paris in the 1940s", 1, 30, 50),
    ("London in the 1900s", 1, 30, 50), ("London in the 1940s", 1, 30, 50),
    ("New York City in the 1900s", 1, 30, 50), ("New York City in the 1930s", 1, 30, 50),
    ("Berlin in the 1920s", 1, 30, 50), ("Berlin in the 1940s", 1, 30, 50),
    ("Tokyo in the 1920s", 1, 30, 40), ("Moscow in the 1900s", 1, 30, 40), ("Cairo in the 1900s", 1, 30, 40),
    ("Jerusalem in the 1900s", 1, 30, 40), ("Rome in the 1900s", 1, 30, 40), ("Vienna in the 1900s", 1, 30, 40),
    ("Moon landing", 2, 30, 100),
    ("Construction of the Empire State Building", 1, 10, 60),
    ("Russian Revolution of 1917", 2, 30, 100),
    ("Klondike Gold Rush", 2, 30, 80),
    ("Antarctic expeditions", 2, 40, 150),
]
GRAPHIC = re.compile(r"corpse|dead bod|bodies|execution|massacre|atrocit|holocaust|concentration camp|lynch|hanging|wounded|casualt|mass grave|buchenwald|auschwitz|dachau|bergen-belsen|treblinka", re.I)
# Bu galeriler/kategoriler/dosyalar fotoğraf değil: harita, belge, nesne, tablo vb.
SKIP = re.compile(r"\bmaps?\b|document|object|coin|stamp|poster|\bart\b|painting|drawing|illustration|banknote|manuscript|flag|seal|chart|diagram|sculpture|icon", re.I)
SKIP_FILE = re.compile(r"\bmap\b|karte|carte|\bplan\b|chart|poster|painting|gemälde|engraving|lithograph|\.svg$|\.tiff?$|\.png$|\.gif$|\.pdf$|\.djvu$|\.webm$|\.ogv$", re.I)
# Dosyanın kendi kategorilerinde bunlar geçiyorsa fotoğraf değildir
NOT_PHOTO = re.compile(r"painting|drawing|engraving|lithograph|etching|woodcut|illustration|maps? of|cartograph|manuscript|watercolou?r|sculpture|posters", re.I)
MIN_SIDE = 1100   # kısa kenar en az; dik fotoğraflar da alınır, ekranda bütün olarak gösterilir
MIN_RATIO = 0.6
PAUSE = 0.3


def api(params: dict) -> dict:
    url = API + "?" + urllib.parse.urlencode(dict(params, format="json", formatversion=2, maxlag=5))
    for attempt in range(6):
        r = subprocess.run(["curl", "-sS", "--max-time", "90", "-A", UA, "-w", "\n%{http_code}", url], capture_output=True, text=True)
        body, _, code = r.stdout.rpartition("\n")
        if code == "200":
            try:
                d = json.loads(body)
                if d.get("error", {}).get("code") != "maxlag":
                    return d
            except json.JSONDecodeError:
                pass
        wait = 30 * (attempt + 1) if code == "429" else 5 * (attempt + 1)
        print(f"  bekleniyor ({code}), {wait} sn", file=sys.stderr)
        time.sleep(wait)
    return {}


def text(meta: dict, key: str) -> str:
    v = meta.get(key, {}).get("value", "")
    v = re.sub(r"<[^>]+>", " ", str(v))
    return re.sub(r"\s+", " ", html.unescape(v)).strip()


def title_from_file(t: str) -> str:
    t = re.sub(r"^File:", "", t)
    t = re.sub(r"\.(jpe?g|png|tiff?|webp)$", "", t, flags=re.I)
    t = re.sub(r"\s*\((LOC|NARA|cropped|restored|retouched|[0-9a-z-]{8,})[^)]*\)", "", t, flags=re.I)
    return re.sub(r"[_]+", " ", t).strip()


def year(meta: dict) -> str:
    m = re.search(r"\b(1[5-9]\d\d|20[0-2]\d)\b", text(meta, "DateTimeOriginal") or text(meta, "DateTime"))
    return m.group(1) if m else ""


def galleries() -> list:
    out, cont = [], {}
    while True:
        d = api(dict(action="query", list="allpages", apnamespace=4, apprefix=PREFIX, aplimit=500, **cont))
        out += [p["title"] for p in d.get("query", {}).get("allpages", [])]
        if "continue" not in d:
            return out
        cont = d["continue"]
        time.sleep(PAUSE)


def gallery_files(page: str) -> list:
    out, cont = [], {}
    while True:
        d = api(dict(action="query", titles=page, prop="images", imlimit=500, **cont))
        for p in d.get("query", {}).get("pages", []):
            out += [i["title"] for i in p.get("images", [])]
        time.sleep(PAUSE)
        if "continue" not in d:
            return out
        cont = d["continue"]


def members(cat: str, typ: str) -> list:
    out, cont = [], {}
    while True:
        d = api(dict(action="query", list="categorymembers", cmtitle="Category:" + cat, cmtype=typ, cmlimit=500, **cont))
        out += [m["title"] for m in d.get("query", {}).get("categorymembers", [])]
        time.sleep(PAUSE)
        if "continue" not in d:
            return out
        cont = d["continue"]


def category_files(root: str, depth: int = 3, max_cats: int = 150) -> list:
    files, seen, queue = [], set(), [(root, 0)]
    while queue and len(seen) < max_cats:
        cat, d = queue.pop(0)
        if cat in seen or (d > 0 and SKIP.search(cat)):
            continue
        seen.add(cat)
        files += members(cat, "file")
        if d < depth:
            queue += [(c.split(":", 1)[1], d + 1) for c in members(cat, "subcat")]
    return files


def describe(titles: list, strict: bool = False, cap: int = 10**9, group: str = "seçkin") -> list:
    """strict: büyük arşivler için yalnızca yatay (≥1,25) ve kısa kenarı ≥1500 px kareler, 2000 sonrası yok."""
    found = []
    for i in range(0, len(titles), 50):
        if len(found) >= cap:
            break
        d = api(dict(action="query", titles="|".join(titles[i:i + 50]), prop="imageinfo", iiprop="url|size|extmetadata",
                     iiextmetadatafilter="ObjectName|Artist|LicenseShortName|DateTimeOriginal|DateTime|Categories"))
        for p in d.get("query", {}).get("pages", []):
            ii = (p.get("imageinfo") or [{}])[0]
            w, h = ii.get("width", 0), ii.get("height", 1)
            if min(w, h) < (1500 if strict else MIN_SIDE) or w / h < (1.25 if strict else MIN_RATIO) or "url" not in ii:
                continue
            m = ii.get("extmetadata", {})
            cats = text(m, "Categories")
            if NOT_PHOTO.search(cats) or GRAPHIC.search(cats + " " + p["title"]):
                continue
            y = year(m)
            if strict and y and int(y) > 2000:
                continue
            found.append({
                "u": ii["url"].split("?")[0],  # Wikimedia'nın eklediği takip parametreleri olmadan
                "w": w,
                "h": h,
                "t": (text(m, "ObjectName") or title_from_file(p["title"]))[:120],
                "y": y,
                "g": group,
                "a": text(m, "Artist")[:80],
                "l": text(m, "LicenseShortName")[:30],
            })
        time.sleep(PAUSE)
    return found


def main() -> None:
    seen = set()

    def fresh(titles: list) -> list:
        out = [t for t in dict.fromkeys(titles) if t not in seen and not SKIP_FILE.search(t)]
        seen.update(out)
        return out

    # 1) Seçkin tarihî fotoğraflar: hepsi
    titles = []
    for page in galleries():
        sub = page.split(PREFIX, 1)[-1]
        if not SKIP.search(sub):
            titles += gallery_files(page)
    for c in FEATURED:
        titles += category_files(c)
    photos = describe(fresh(titles))
    print(f"seçkin: {len(photos)}", file=sys.stderr, flush=True)

    # 2) Büyük arşivler: her birinden rastgele, sınırlı sayıda
    for cat, depth, max_cats, cap in ARCHIVES:
        cand = fresh(category_files(cat, depth, max_cats))
        random.shuffle(cand)
        got = describe(cand[: cap * 4], strict=True, cap=cap, group=cat)
        photos += got
        print(f"{cat}: {len(cand)} aday → {len(got)}", file=sys.stderr, flush=True)

    uniq = list({p["u"]: p for p in photos}.values())
    random.shuffle(uniq)
    if len(uniq) < 100:
        sys.exit(f"Çok az fotoğraf ({len(uniq)}); Wikimedia erişilemiyor olabilir.")
    out = {"updated": datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ"),
           "source": "Wikimedia Commons",
           "categories": {"tarih": {"label": "Tarihten kareler", "photos": uniq}}}
    with open(sys.argv[1], "w", encoding="utf-8") as f:
        json.dump(out, f, ensure_ascii=False, separators=(",", ":"))
    print(f"Toplam: {len(uniq)}", file=sys.stderr)


if __name__ == "__main__":
    main()
