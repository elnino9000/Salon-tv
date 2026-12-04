#!/usr/bin/env python3
"""Ekran koruyucu: kült ve unutulmaz filmlerin afişleri ve sahneleri → ekran-koruyucu.json

Kaynak: TMDB (The Movie Database) API. Görseller ve bilgiler TMDB'den olduğu gibi alınır;
ekranda her görselin altında "TMDB" yazar.

Film havuzu (her çalışmada yeniden toplanır, böylece yeni klasikler de girer):
- TMDB'de en yüksek puanlı filmler
- En çok oy alan (en bilinen) filmler
- "cult film" anahtar kelimeli filmler
- 2000 öncesinin en sevilen filmleri
- Türk sineması: Yeşilçam ve Türk klasikleri (orijinal dili Türkçe olan en çok oy alanlar)

Her çalışmada havuzdan rastgele bir seçki yapılır. Her film için:
- en beğenilen 3 sahne (backdrop): üzerinde yazı olmayan, en az 1920 px geniş
- en beğenilen 1 afiş: önce Türkçe afiş, yoksa İngilizce, yoksa filmin kendi dilinde; en az 1500 px yüksek

Kullanım: TMDB_ANAHTAR=... python3 tools/ekran_koruyucu.py veri/ekran-koruyucu.json
"""
import json
import os
import random
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
from datetime import datetime, timezone

API = "https://api.themoviedb.org/3"
IMG = "https://image.tmdb.org/t/p/original"
KEY = os.environ.get("TMDB_ANAHTAR", "").strip()
SECIM = 830          # her çalışmada seçilecek film sayısı (yaklaşık 3.000 görsel)
TURK_EN_AZ = 140     # seçkide en az bu kadar Türk filmi (havuzda varsa)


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


def pool() -> tuple:
    films, turk = {}, {}

    def add(lst, target):
        for m in lst:
            if not m.get("adult"):
                target[m["id"]] = m

    add(pages("/movie/top_rated", 50), films)
    print(f"en yüksek puanlılar: {len(films)}", file=sys.stderr, flush=True)
    add(pages("/discover/movie", 50, sort_by="vote_count.desc", include_adult="false"), films)
    print(f"+ en bilinenler: {len(films)}", file=sys.stderr, flush=True)
    add(pages("/discover/movie", 15, sort_by="vote_average.desc", include_adult="false",
              **{"vote_count.gte": 1500, "primary_release_date.lte": "1999-12-31"}), films)
    print(f"+ 2000 öncesi klasikler: {len(films)}", file=sys.stderr, flush=True)
    kws = [k["id"] for k in api("/search/keyword", query="cult film").get("results", [])
           if k.get("name", "").lower() in ("cult film", "cult classic", "cult movie")]
    if kws:
        add(pages("/discover/movie", 15, sort_by="vote_count.desc", include_adult="false",
                  with_keywords="|".join(map(str, kws))), films)
    print(f"+ kült filmler: {len(films)}", file=sys.stderr, flush=True)
    add(pages("/discover/movie", 15, sort_by="vote_count.desc", include_adult="false",
              with_original_language="tr", **{"vote_count.gte": 30}), turk)
    print(f"Türk filmleri: {len(turk)}", file=sys.stderr, flush=True)
    for k in turk:
        films.pop(k, None)
    return list(films.values()), list(turk.values())


def best(images: list, n: int) -> list:
    return sorted(images, key=lambda i: (i.get("vote_average", 0), i.get("vote_count", 0), i.get("width", 0)), reverse=True)[:n]


def film_images(m: dict, turkish: bool) -> list:
    d = api(f"/movie/{m['id']}", language="tr-TR", append_to_response="images",
            include_image_language=f"tr,en,{m.get('original_language', 'en')},null")
    if not d:
        return []
    imgs = d.get("images", {})
    tr_title = d.get("title") or m.get("title") or ""
    orig = d.get("original_title") or ""
    year = (d.get("release_date") or "")[:4]
    base = {"t": orig, "tr": tr_title, "y": year, "a": "TMDB", "l": "TMDB"}
    out = []
    # Sahneler: yazısız (dil yok), geniş
    scenes = [b for b in imgs.get("backdrops", []) if b.get("iso_639_1") is None and b.get("width", 0) >= 1920]
    for b in best(scenes, 3):
        out.append(dict(base, u=IMG + b["file_path"], w=b["width"], h=b["height"], g="sahne"))
    # Afiş: Türkçe > İngilizce > filmin kendi dili
    posters = [p for p in imgs.get("posters", []) if p.get("height", 0) >= 1500]
    for lang in ("tr", "en", d.get("original_language")):
        pick = best([p for p in posters if p.get("iso_639_1") == lang], 1)
        if pick:
            p = pick[0]
            out.append(dict(base, u=IMG + p["file_path"], w=p["width"], h=p["height"], g="turk-afis" if turkish else "afis"))
            break
    return out


def main() -> None:
    if not KEY:
        sys.exit("TMDB_ANAHTAR yok. GitHub > Settings > Secrets and variables > Actions'a ekle.")
    films, turk = pool()
    random.shuffle(films)
    random.shuffle(turk)
    nt = min(len(turk), max(TURK_EN_AZ, SECIM // 6))
    chosen = [(m, True) for m in turk[:nt]] + [(m, False) for m in films[: SECIM - nt]]
    print(f"Bu seçki: {len(chosen)} film ({nt} Türk)", file=sys.stderr, flush=True)

    items = []
    for i, (m, t) in enumerate(chosen, 1):
        items += film_images(m, t)
        if i % 100 == 0:
            print(f"  {i}/{len(chosen)} film, {len(items)} görsel", file=sys.stderr, flush=True)
        time.sleep(0.05)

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
