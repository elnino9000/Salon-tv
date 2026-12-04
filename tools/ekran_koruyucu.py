#!/usr/bin/env python3
"""Ekran koruyucu: eski sinemadan unutulmaz kareler ve film afişleri → ekran-koruyucu.json

Kaynak: Wikimedia Commons. Commons yalnızca özgür ya da telif süresi dolmuş (kamu malı) görselleri barındırır:
1910–1970'lerin film afişleri, lobi kartları, tanıtım fotoğrafları, sessiz film kareleri ve kamu malı fragmanlardan
alınmış kareler. Her kaynaktan rastgele, ekrana yetecek çözünürlükte görseller seçilir. GitHub Actions bunu
haftada iki kez çalıştırır; seçki her seferinde değişir.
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
UA = "SalonTV/1.1 (open-source Android TV app; weekly screensaver list)"

# (kategori, derinlik, en fazla alt kategori, en fazla görsel, tür)
# tür "afis": dik ya da yatay, kırpılmadan gösterilir. tür "kare": yalnızca yatay film kareleri.
# Commons'ta olmayan bir kategori adı sorun çıkarmaz, boş döner.
POSTERS = [
    ("Film posters", 3, 400, 1500, "afis"),
    ("Film posters of the United States", 2, 200, 800, "afis"),
    ("Lobby cards", 2, 120, 500, "afis"),
    ("Featured pictures of film posters", 1, 10, 200, "afis"),
    ("Film posters of Turkey", 2, 60, 300, "afis"),
    ("Film posters of Italy", 2, 60, 200, "afis"),
    ("Film posters of France", 2, 60, 200, "afis"),
    ("Film posters of Germany", 2, 60, 200, "afis"),
    ("Film posters of Poland", 2, 60, 150, "afis"),
    ("Film posters of the Soviet Union", 2, 60, 150, "afis"),
    ("Film posters of Japan", 2, 60, 150, "afis"),
    ("Yeşilçam", 2, 60, 200, "afis"),
] + [(f"{y} film posters of the United States", 1, 20, 40, "afis") for y in range(1910, 1978)] \
  + [(f"{y} film posters", 1, 20, 25, "afis") for y in range(1910, 1978)]

STILLS = [
    ("Film stills", 2, 200, 1200, "kare"),
    ("Silent film stills", 2, 40, 300, "kare"),
    ("Film trailer screenshots", 2, 800, 1800, "kare"),
    ("Warner Bros. publicity photos", 1, 20, 150, "kare"),
    ("Publicity photographs", 2, 80, 300, "kare"),
    ("Film scenes", 2, 80, 300, "kare"),
    ("Silent films", 2, 300, 800, "kare"),
    ("Charlie Chaplin", 2, 60, 200, "kare"),
    ("Buster Keaton", 2, 40, 150, "kare"),
    ("Harold Lloyd", 2, 30, 100, "kare"),
    ("Laurel and Hardy", 2, 30, 100, "kare"),
    ("Metropolis (1927 film)", 1, 20, 60, "kare"),
    ("Nosferatu (1922 film)", 1, 20, 60, "kare"),
    ("A Trip to the Moon", 1, 20, 40, "kare"),
    ("The Cabinet of Dr. Caligari", 1, 20, 40, "kare"),
    ("The General (1926 film)", 1, 20, 40, "kare"),
    ("Casablanca (film)", 2, 20, 60, "kare"),
    ("Gone with the Wind (film)", 2, 20, 60, "kare"),
    ("The Wizard of Oz (1939 film)", 2, 20, 60, "kare"),
    ("Night of the Living Dead (1968 film)", 1, 10, 30, "kare"),
    ("Charade (screenshots)", 1, 10, 40, "kare"),
    ("Hollywood in the 1920s", 1, 20, 60, "kare"),
    ("Hollywood in the 1930s", 1, 20, 60, "kare"),
    ("Hollywood in the 1940s", 1, 20, 60, "kare"),
]

# Aile ekranı: vahşet, kan ve çıplaklık içerenler alınmaz
GRAPHIC = re.compile(r"corpse|dead bod|execution|massacre|atrocit|lynch|gore\b|nud(e|ity)|naked|topless|erotic|sexploitation|exploitation film|nazi propaganda|swastika", re.I)
# Bu alt kategoriler film görseli değil: logolar, belgeler, binalar, mezarlar, heykeller…
SKIP = re.compile(r"logo|signature|autograph|\bgrave|tomb|statue|sculpture|\bstar on|walk of fame|document|letter|\bmaps?\b|building|theat(er|re)s? in|cinemas? in|stamp|coin|banknote|caricature|cartoon|comic|text|audio|video|sound", re.I)
SKIP_FILE = re.compile(r"\blogo\b|signature|autograph|\.svg$|\.tiff?$|\.gif$|\.pdf$|\.djvu$|\.webm$|\.ogv$|\.ogg$|\.mp3$|\.wav$|\.flac$", re.I)
# Film karelerinde (tür "kare") çizim/tablo istemiyoruz; afişler zaten çizimdir, onlara uygulanmaz
NOT_PHOTO = re.compile(r"painting|drawing|engraving|etching|woodcut|maps? of|cartograph|manuscript|watercolou?r|sculpture|caricature", re.I)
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


def film_title(t: str) -> str:
    """'Casablanca, trailer screenshot (12)' → 'Casablanca'; afiş/fragman/lobi kartı gibi ekler atılır."""
    t = re.sub(r"\s*\((LOC|NARA|cropped|restored|retouched|[0-9a-z-]{8,})[^)]*\)", "", t, flags=re.I)
    t = re.sub(r"\b(theatrical )?(release )?(one[- ]sheet |half[- ]sheet |insert |window card |re-?release )*"
               r"(film |movie |theatrical )?(poster|lobby card|trailer screenshot|trailer|screenshot|screen ?cap(ture)?|"
               r"publicity (photo(graph)?|still)|promotional (photo(graph)?|still)|film still|still)s?\b", "", t, flags=re.I)
    t = re.sub(r"\s*\(\s*\d*\s*\)\s*$", "", t)
    t = re.sub(r"^\s*(for|of|from)\s+", "", t, flags=re.I)
    t = re.sub(r"\s{2,}", " ", t).strip(" -–,.;:")
    return t


def year(meta: dict) -> str:
    m = re.search(r"\b(18[89]\d|19\d\d|20[0-2]\d)\b", text(meta, "DateTimeOriginal") or text(meta, "DateTime"))
    return m.group(1) if m else ""


def members(cat: str, typ: str) -> list:
    out, cont = [], {}
    while True:
        d = api(dict(action="query", list="categorymembers", cmtitle="Category:" + cat, cmtype=typ, cmlimit=500, **cont))
        out += [m["title"] for m in d.get("query", {}).get("categorymembers", [])]
        time.sleep(PAUSE)
        if "continue" not in d:
            return out
        cont = d["continue"]


def category_files(root: str, depth: int, max_cats: int) -> list:
    files, seen, queue = [], set(), [(root, 0)]
    while queue and len(seen) < max_cats:
        cat, d = queue.pop(0)
        if cat in seen or (d > 0 and SKIP.search(cat)) or GRAPHIC.search(cat):
            continue
        seen.add(cat)
        files += members(cat, "file")
        if d < depth:
            subs = [c.split(":", 1)[1] for c in members(cat, "subcat")]
            random.shuffle(subs)  # her hafta başka alt kategoriler
            queue += [(c, d + 1) for c in subs]
    return files


def describe(titles: list, kind: str, cap: int, group: str) -> list:
    found = []
    for i in range(0, len(titles), 50):
        if len(found) >= cap:
            break
        d = api(dict(action="query", titles="|".join(titles[i:i + 50]), prop="imageinfo", iiprop="url|size|extmetadata",
                     iiextmetadatafilter="ObjectName|Artist|LicenseShortName|DateTimeOriginal|DateTime|Categories"))
        for p in d.get("query", {}).get("pages", []):
            ii = (p.get("imageinfo") or [{}])[0]
            w, h = ii.get("width", 0), ii.get("height", 1)
            if "url" not in ii:
                continue
            if kind == "afis":
                # Afiş ve lobi kartı: TV yüksekliğini dolduracak kadar büyük olsun
                if h < 1100 or not 0.45 <= w / h <= 1.8 or (w > h and w < 1400):
                    continue
            else:
                # Film karesi: yatay ve en az 1200 px geniş
                if w < 1200 or w / h < 1.2:
                    continue
            m = ii.get("extmetadata", {})
            cats = text(m, "Categories")
            if GRAPHIC.search(cats + " " + p["title"]) or (kind == "kare" and NOT_PHOTO.search(cats)):
                continue
            t = film_title(text(m, "ObjectName") or title_from_file(p["title"])) or title_from_file(p["title"])
            found.append({
                "u": ii["url"].split("?")[0],  # Wikimedia'nın eklediği takip parametreleri olmadan
                "w": w,
                "h": h,
                "t": t[:120],
                "y": year(m),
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

    photos = []
    for cat, depth, max_cats, cap, kind in POSTERS + STILLS:
        cand = fresh(category_files(cat, depth, max_cats))
        random.shuffle(cand)
        got = describe(cand[: cap * 4], kind, cap, cat)
        photos += got
        if cand:
            print(f"{cat}: {len(cand)} aday → {len(got)}", file=sys.stderr, flush=True)

    uniq = list({p["u"]: p for p in photos}.values())
    random.shuffle(uniq)
    afis = sum(1 for p in uniq if p["w"] / p["h"] < 1.2)
    print(f"Toplam: {len(uniq)} (afiş/dik: {afis}, yatay kare: {len(uniq) - afis})", file=sys.stderr)
    if len(uniq) < 100:
        sys.exit(f"Çok az görsel ({len(uniq)}); Wikimedia erişilemiyor olabilir.")
    out = {"updated": datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ"),
           "source": "Wikimedia Commons",
           "categories": {"sinema": {"label": "Sinemadan kareler", "photos": uniq}}}
    with open(sys.argv[1], "w", encoding="utf-8") as f:
        json.dump(out, f, ensure_ascii=False, separators=(",", ":"))


if __name__ == "__main__":
    main()
