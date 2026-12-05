#!/usr/bin/env python3
"""Ekran koruyucu: efsane ve kült filmlerin unutulmaz sahneleri ve afişleri → ekran-koruyucu.json

Film listesi elle seçilmiştir: veri/filmler.txt (Yeşilçam ve yerli klasikler, dünya sinemasının kült filmleri).
Film eklemek ya da çıkarmak için o dosyayı düzenlemek yeter.

Kaynak: TMDB (The Movie Database) API. Görseller ve bilgiler TMDB'den olduğu gibi alınır;
ekranda her görselin altında "TMDB" yazar. Her film için:
- sahneler: üzerinde yazı olmayan, en az 1920 px geniş karelerden TMDB'de en beğenilen 10 tanesi arasından 5'i
  (her seçkide başka 5'i; en beğenilenler en iyi bilinen sahnelerdir)
- afiş: en fazla 2 (önce Türkçe, sonra İngilizce ya da filmin kendi dilinde); en az 1500 px yüksek
- bilgi notu: Türkçe ad, yıl, yönetmen, iki başrol oyuncusu ve filmin sloganı

Kullanım: TMDB_ANAHTAR=... python3 tools/ekran_koruyucu.py veri/ekran-koruyucu.json
"""
import json
import os
import random
import re
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
from datetime import datetime, timezone

API = "https://api.themoviedb.org/3"
IMG = "https://image.tmdb.org/t/p/original"
KEY = os.environ.get("TMDB_ANAHTAR", "").strip()
LISTE = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "veri", "filmler.txt")


def api(path: str, **params) -> dict:
    params = dict(params, api_key=KEY)
    url = f"{API}{path}?{urllib.parse.urlencode(params)}"
    for attempt in range(5):
        try:
            req = urllib.request.Request(url, headers={"User-Agent": "SalonTV/2.0 (personal Android TV screensaver)"})
            with urllib.request.urlopen(req, timeout=30) as r:
                return json.load(r)
        except urllib.error.HTTPError as e:
            if e.code == 401:
                sys.exit("TMDB anahtarı geçersiz (401). GitHub'daki TMDB_ANAHTAR sırrını kontrol et.")
            if e.code == 404:
                return {}
            wait = 10 if e.code == 429 else 3 * (attempt + 1)
        except Exception:
            wait = 3 * (attempt + 1)
        time.sleep(wait)
    return {}


def pages(path: str, n: int, **params) -> list:
    out = []
    for p in range(1, n + 1):
        d = api(path, page=p, **params)
        out += d.get("results", [])
        if p >= d.get("total_pages", 0):
            break
        time.sleep(0.05)
    return out


def read_list(path: str) -> list:
    films, turkish = [], False
    for line in open(path, encoding="utf-8"):
        line = line.strip()
        if line.startswith("##"):
            turkish = "TÜRK" in line.upper()
        if not line or line.startswith("#"):
            continue
        m = re.match(r"^(.*?)\s*\((\d{4})\)\s*$", line)
        if m:
            films.append((m.group(1), int(m.group(2)), turkish))
    return films


def norm(t: str) -> str:
    t = t.lower().translate(str.maketrans("çğıöşüâîûéèáàíóúñäë", "cgiosuaiueeaaiounae"))
    return re.sub(r"[^a-z0-9]+", "", t)


def find(title: str, year: int) -> dict:
    """Listedeki adı ve yılı TMDB'de bulur. Adı tutmayan (yalnızca benzeyen) sonuçlar alınmaz."""
    q = norm(title)
    for params in ({"year": year, "language": "tr-TR"}, {"year": year, "language": "en-US"}, {"language": "tr-TR"}, {"language": "en-US"}):
        res = api("/search/movie", query=title, include_adult="false", **params).get("results", [])
        ok = []
        for r in res:
            y = r.get("release_date", "")[:4]
            if not y.isdigit() or abs(int(y) - year) > 1:
                continue
            names = [norm(r.get("title", "")), norm(r.get("original_title", ""))]
            if any(n and (n == q or (len(q) >= 6 and (q in n or n in q))) for n in names):
                ok.append(r)
        if ok:
            return max(ok, key=lambda r: r.get("vote_count", 0))
    return {}


def best(images: list, n: int) -> list:
    return sorted(images, key=lambda i: (i.get("vote_average", 0), i.get("vote_count", 0), i.get("width", 0)), reverse=True)[:n]


def film_images(m: dict, turkish: bool) -> list:
    d = api(f"/movie/{m['id']}", language="tr-TR", append_to_response="images,credits",
            include_image_language=f"tr,en,{m.get('original_language', 'en')},null")
    if not d:
        return []
    # Animasyon / çizgi film alınmaz (TMDB tür kodu 16)
    if any(g.get("id") == 16 for g in d.get("genres", [])):
        return []
    imgs = d.get("images", {})
    tr_title = d.get("title") or m.get("title") or ""
    orig = d.get("original_title") or ""
    year = (d.get("release_date") or "")[:4]
    director = ", ".join(c["name"] for c in d.get("credits", {}).get("crew", []) if c.get("job") == "Director")[:60]
    stars = ", ".join(c["name"] for c in d.get("credits", {}).get("cast", [])[:2])
    # Bilgi notu: TMDB'deki Türkçe slogan (yoksa Türkçe özetin ilk cümlesi). Kareye özel açıklama TMDB'de yok; uydurulmaz.
    tagline = (d.get("tagline") or "").strip()
    if not tagline:  # Türkçe slogan yoksa Türkçe özetin ilk cümlesi
        ov = (d.get("overview") or "").strip()
        tagline = re.split(r"(?<=[.!?…])\s", ov, 1)[0] if ov else ""
        if len(tagline) > 140:
            tagline = tagline[:137].rsplit(" ", 1)[0] + "…"
    base = {"t": orig, "tr": tr_title, "y": year, "a": "TMDB", "l": "TMDB", "d": director, "o": stars, "s": tagline}
    out = []
    # Sahneler: yazısız (dil yok), geniş
    # Önce yüksek çözünürlüklü (en az 2560 px, çoğu 4K) sahneler; filmde az varsa en az 1920 px olanlar
    allsc = [b for b in imgs.get("backdrops", []) if b.get("iso_639_1") is None]
    scenes = [b for b in allsc if b.get("width", 0) >= 2560]
    if len(scenes) < 3:
        scenes = [b for b in allsc if b.get("width", 0) >= 1920]
    top = best(scenes, 10)
    for b in random.sample(top, min(5, len(top))):
        out.append(dict(base, u=IMG + b["file_path"], w=b["width"], h=b["height"], g="sahne"))
    # Afişler: en fazla 2 (farklı dillerden); öncelik Türkçe > İngilizce > filmin kendi dili
    posters = [p for p in imgs.get("posters", []) if p.get("height", 0) >= 2000] or \
              [p for p in imgs.get("posters", []) if p.get("height", 0) >= 1500]
    n = 0
    for lang in dict.fromkeys(("tr", "en", d.get("original_language"))):
        pick = best([p for p in posters if p.get("iso_639_1") == lang], 3)
        if pick and n < 2:
            p = random.choice(pick)
            out.append(dict(base, u=IMG + p["file_path"], w=p["width"], h=p["height"], g="turk-afis" if turkish else "afis"))
            n += 1
    return out


def main() -> None:
    if not KEY:
        sys.exit("TMDB_ANAHTAR yok. GitHub > Settings > Secrets and variables > Actions'a ekle.")
    films = read_list(LISTE)
    print(f"Listede {len(films)} film", file=sys.stderr, flush=True)
    items, missing, seen = [], [], set()
    for i, (title, year, turkish) in enumerate(films, 1):
        m = find(title, year)
        if not m:
            missing.append(f"{title} ({year})")
            continue
        if m["id"] in seen:  # listede iki kez geçen film
            continue
        seen.add(m["id"])
        items += film_images(m, turkish)
        if i % 50 == 0:
            print(f"  {i}/{len(films)} film, {len(items)} görsel", file=sys.stderr, flush=True)
        time.sleep(0.05)
    print(f"Bulunan film: {len(seen)}", file=sys.stderr)
    if missing:
        print(f"TMDB'de bulunamayan {len(missing)} film: " + "; ".join(missing), file=sys.stderr)

    uniq = list({p["u"]: p for p in items}.values())
    random.shuffle(uniq)
    sahne = sum(1 for p in uniq if p["g"] == "sahne")
    print(f"Toplam: {len(uniq)} görsel (sahne: {sahne}, afiş: {len(uniq) - sahne})", file=sys.stderr)
    if len(uniq) < 100:
        sys.exit(f"Çok az görsel ({len(uniq)}); TMDB'ye erişilemiyor olabilir.")
    out = {"updated": datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ"),
           "source": "TMDB",
           "categories": {"sinema": {"label": "Sinemadan kareler", "photos": uniq}}}
    with open(sys.argv[1], "w", encoding="utf-8") as f:
        json.dump(out, f, ensure_ascii=False, separators=(",", ":"))


if __name__ == "__main__":
    main()
