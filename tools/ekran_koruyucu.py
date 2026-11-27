#!/usr/bin/env python3
"""Ekran koruyucu: tarihten önemli fotoğraflar (savaşlar, olaylar, insanlar, şehirler) → ekran-koruyucu.json

Kaynak: Wikimedia Commons "Seçkin resimler / Tarihî" galerileri (Commons:Featured pictures/Historical/...).
Bunlar topluluğun seçtiği, yüksek çözünürlüklü taramalardır. Haritalar, belgeler, nesneler ve tablolar
atlanır; yatay ve yeterince büyük olanlar alınır. GitHub Actions bunu haftada bir çalıştırır.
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
# Bu galeriler fotoğraf değil: harita, belge, nesne, tablo vb.
SKIP = re.compile(r"map|document|object|coin|stamp|poster|art|painting|drawing|illustration|banknote|manuscript|flag|seal|chart|diagram", re.I)
SKIP_FILE = re.compile(r"\bmap\b|karte|carte|\bplan\b|chart|poster|painting|gemälde|engraving|lithograph|\.svg$|\.tiff?$|\.png$", re.I)
MIN_WIDTH = 1600
MIN_RATIO = 1.2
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


def photos_in(page: str) -> list:
    found, cont = [], {}
    while True:
        d = api(dict(action="query", generator="images", titles=page, gimlimit=50,
                     prop="imageinfo", iiprop="url|size|extmetadata",
                     iiextmetadatafilter="ObjectName|Artist|LicenseShortName|DateTimeOriginal|DateTime", **cont))
        for p in d.get("query", {}).get("pages", []):
            if SKIP_FILE.search(p.get("title", "")):
                continue
            ii = (p.get("imageinfo") or [{}])[0]
            w, h = ii.get("width", 0), ii.get("height", 1)
            if w < MIN_WIDTH or w / h < MIN_RATIO or "url" not in ii:
                continue
            m = ii.get("extmetadata", {})
            found.append({
                "u": ii["url"].split("?")[0],  # Wikimedia'nın eklediği takip parametreleri olmadan
                "w": w,
                "t": (text(m, "ObjectName") or title_from_file(p["title"]))[:120],
                "y": year(m),
                "a": text(m, "Artist")[:80],
                "l": text(m, "LicenseShortName")[:30],
            })
        time.sleep(PAUSE)
        if "continue" not in d:
            return found
        cont = d["continue"]


def main() -> None:
    pages = galleries()
    print(f"{len(pages)} galeri", file=sys.stderr, flush=True)
    seen, photos = set(), []
    for page in pages:
        sub = page.split(PREFIX, 1)[-1]
        if SKIP.search(sub):
            print(f"  atlandı: {sub}", file=sys.stderr)
            continue
        got = [p for p in photos_in(page) if p["u"] not in seen]
        seen.update(p["u"] for p in got)
        photos += got
        print(f"  {sub or '/'}: {len(got)}", file=sys.stderr, flush=True)
    random.shuffle(photos)
    if len(photos) < 100:
        sys.exit(f"Çok az fotoğraf ({len(photos)}); Wikimedia erişilemiyor olabilir.")
    out = {"updated": datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ"),
           "source": "Wikimedia Commons — Featured pictures / Historical",
           "categories": {"tarih": {"label": "Tarihten kareler", "photos": photos}}}
    with open(sys.argv[1], "w", encoding="utf-8") as f:
        json.dump(out, f, ensure_ascii=False, separators=(",", ":"))
    print(f"Toplam: {len(photos)}", file=sys.stderr)


if __name__ == "__main__":
    main()
