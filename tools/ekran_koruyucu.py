#!/usr/bin/env python3
"""Ekran koruyucu için Wikimedia Commons "Seçkin resimler"den binlerce fotoğraf seçer → ekran-koruyucu.json

Her kategorinin ağacı (alt kategorilerle) listelenir, rastgele karıştırılır ve yatay, yüksek
çözünürlüklü JPEG'ler seçilir. GitHub Actions bunu haftada
bir çalıştırır; böylece seçki her hafta yenilenir. Wikimedia API kurallarına uyulur: yavaş, sıralı
istekler, açıklayıcı User-Agent, 429/maxlag durumunda bekleme.

Kullanım: python3 tools/ekran_koruyucu.py veri/ekran-koruyucu.json [kategori başına hedef, varsayılan 500]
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
UA = "SalonTV/1.0 (open-source Android TV launcher; weekly screensaver list)"

# anahtar: (görünen ad, kök kategoriler, tarama derinliği, en fazla alt kategori, en düşük en/boy oranı)
CATEGORIES = {
    "manzara": ("Manzaralar", ["Featured pictures of landscapes"], 2, 40, 1.25),
    "sanat": ("Sanat eserleri", ["Featured pictures of paintings", "Featured pictures of art"], 4, 300, 1.15),
    "tarih": ("Tarihten kareler", ["Featured pictures of history", "Featured historical images"], 4, 300, 1.2),
    "uzay": ("Uzay", ["Featured pictures of astronomy", "Featured pictures of space"], 4, 200, 1.2),
    "hayvan": ("Hayvanlar", ["Featured pictures of animals"], 2, 40, 1.25),
    "mimari": ("Mimari", ["Featured pictures of architecture"], 2, 40, 1.25),
    "turkiye": ("Türkiye", ["Featured pictures of Turkey", "Featured pictures of Istanbul"], 4, 200, 1.2),
}
MIN_WIDTH = 2400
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
    return re.sub(r"[_]+", " ", t).strip()


def members(cat: str, typ: str) -> list:
    out, cont = [], {}
    while True:
        d = api(dict(action="query", list="categorymembers", cmtitle="Category:" + cat, cmtype=typ, cmlimit=500, **cont))
        out += [m["title"] for m in d.get("query", {}).get("categorymembers", [])]
        time.sleep(PAUSE)
        if "continue" in d:
            cont = d["continue"]
        else:
            return out


def files_under(root: str, depth: int = 2, max_cats: int = 40) -> list:
    """Kategori ağacındaki dosya adları (genişlik öncelikli, derinlik ve kategori sayısı sınırlı)."""
    files, seen, queue = set(), set(), [(root, 0)]
    while queue and len(seen) < max_cats:
        cat, d = queue.pop(0)
        if cat in seen:
            continue
        seen.add(cat)
        files.update(members(cat, "file"))
        if d < depth:
            queue += [(c.split(":", 1)[1], d + 1) for c in members(cat, "subcat")]
    return [f for f in files if re.search(r"\.jpe?g$", f, re.I)]


def collect(cats: list, target: int, depth: int, max_cats: int, ratio: float) -> list:
    pool = []
    for c in cats:
        pool += files_under(c, depth, max_cats)
    pool = list(dict.fromkeys(pool))
    random.shuffle(pool)
    print(f"  {len(pool)} aday", file=sys.stderr, flush=True)
    found = []
    for i in range(0, len(pool), 50):
        if len(found) >= target:
            break
        d = api({
            "action": "query", "titles": "|".join(pool[i:i + 50]),
            "prop": "imageinfo", "iiprop": "url|size|extmetadata",
            "iiextmetadatafilter": "ObjectName|Artist|LicenseShortName",
        })
        for p in d.get("query", {}).get("pages", []):
            ii = (p.get("imageinfo") or [{}])[0]
            w, h = ii.get("width", 0), ii.get("height", 1)
            if w < MIN_WIDTH or w / h < ratio:
                continue
            m = ii.get("extmetadata", {})
            found.append({
                "u": ii["url"].split("?")[0],  # Wikimedia'nın eklediği takip parametreleri olmadan
                "w": w,
                "t": (text(m, "ObjectName") or title_from_file(p["title"]))[:120],
                "a": text(m, "Artist")[:80],
                "l": text(m, "LicenseShortName")[:30],
            })
        time.sleep(PAUSE)
    return found[:target]


def main() -> None:
    target = int(sys.argv[2]) if len(sys.argv) > 2 else 500
    out = {"updated": datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ"),
           "source": "Wikimedia Commons — Featured pictures", "categories": {}}
    total = 0
    for key, (label, cats, depth, max_cats, ratio) in CATEGORIES.items():
        photos = collect(cats, target, depth, max_cats, ratio)
        out["categories"][key] = {"label": label, "photos": photos}
        total += len(photos)
        print(f"{label}: {len(photos)}", file=sys.stderr, flush=True)
    if total < 200:
        sys.exit(f"Çok az fotoğraf ({total}); Wikimedia erişilemiyor olabilir.")
    with open(sys.argv[1], "w", encoding="utf-8") as f:
        json.dump(out, f, ensure_ascii=False, separators=(",", ":"))
    print(f"toplam {total}", file=sys.stderr)


if __name__ == "__main__":
    main()
