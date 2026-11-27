#!/usr/bin/env python3
"""Netflix önerileri → veri/netflix-tr.json

- Türkiye Top 10 ve Dünya Top 10 (diziler ve filmler), Netflix Tudum sayfalarından
- Her yapımın Türkçe adı, açıklaması, türü, yılı, sezon sayısı ve yaş sınırı (netflix.com/tr/title sayfası)
- IMDb puanı (IMDb arama servisi ile eşleştirme + IMDb'nin açık puan dosyası)
- "Senin için": Top 10 yapımlarının "Bunları da beğenebilirsin" listelerinden rastgele seçki

GitHub Actions bunu her gün çalıştırır; TV yalnızca küçük JSON'u indirir.
Kullanım: python3 tools/netflix_top10.py veri/netflix-tr.json
"""
import gzip
import html
import io
import json
import random
import re
import subprocess
import sys
import time
import urllib.parse
from datetime import datetime, timezone

UA = "Mozilla/5.0"  # tam tarayıcı kimliğiyle Netflix kartları istemci tarafında çiziyor; kısa kimlikle HTML'de geliyor
TUDUM = "https://www.netflix.com/tudum/top10"
RECS = 24


def get(url: str, binary: bool = False, lang: str = "tr-TR"):
    for attempt in range(3):
        r = subprocess.run(["curl", "-fsSL", "--max-time", "90", "-A", UA, "-H", f"Accept-Language: {lang}", url], capture_output=True)
        if r.returncode == 0 and r.stdout:
            return r.stdout if binary else r.stdout.decode("utf-8", "replace")
        time.sleep(4 * (attempt + 1))
    return b"" if binary else ""


# ---------------------------------------------------------------- Top 10 sayfaları

CARD = re.compile(
    r'<li data-entity-id="top10-[^"]*?-(?P<id>\d+)">.*?'
    r'background-image:url\((?P<art>https://[^)]+)\).*?'
    r'data-uia="top10-card-logo"[^>]*>\s*<img src="(?P<logo>[^"]+)" alt="(?P<title>[^"]*)"',
    re.S,
)


def top10(url: str, kind: str) -> list:
    out = []
    for m in CARD.finditer(get(url)):
        if len(out) >= 10 or any(x["id"] == m.group("id") for x in out):
            continue
        out.append({
            "id": m.group("id"), "rank": len(out) + 1, "kind": kind,
            "en": html.unescape(m.group("title")),
            "art": html.unescape(m.group("art")), "logo": html.unescape(m.group("logo")),
        })
    return out


# ---------------------------------------------------------------- Yapım ayrıntıları

def details(nid: str) -> dict:
    s = get(f"https://www.netflix.com/tr/title/{nid}")
    if not s:
        return {}
    out = {}
    i = s.find('"@context":"http://schema.org"')
    if i >= 0:
        st = s.rfind("<script", 0, i)
        try:
            ld = json.loads(s[s.find(">", st) + 1:s.find("</script>", i)])
            out = {
                "name": ld.get("name", ""),
                "desc": ld.get("description", ""),
                "genre": ld.get("genre", ""),
                "age": ld.get("contentRating", ""),
                "year": (ld.get("dateCreated") or "")[:4],
                "seasons": ld.get("numberOfSeasons") or 0,
                "type": "tv" if ld.get("@type") == "TVSeries" else "film",
            }
        except (ValueError, json.JSONDecodeError):
            pass
    # Sayfanın üstündeki büyük yatay görsel (960/1280/1920 px)
    m = re.search(r'<link rel="preload" as="image" imageSrcSet="([^"]+)"', s)
    if m:
        sizes = {p.strip().rsplit(" ", 1)[1]: p.strip().rsplit(" ", 1)[0] for p in html.unescape(m.group(1)).split(",") if " " in p.strip()}
        out["art"] = sizes.get("1280w") or sizes.get("1920w") or next(iter(sizes.values()), "")
    j = s.find('data-uia="more-like-this')
    out["similar"] = list(dict.fromkeys(re.findall(r'href="https://www\.netflix\.com/title/(\d+)"', s[j:j + 80000]))) if j >= 0 else []
    return out


# ---------------------------------------------------------------- IMDb

def imdb_ratings() -> dict:
    raw = get("https://datasets.imdbws.com/title.ratings.tsv.gz", binary=True)
    if not raw:
        return {}
    out = {}
    with gzip.open(io.BytesIO(raw), "rt", encoding="utf-8") as f:
        next(f)
        for line in f:
            tid, avg, votes = line.rstrip("\n").split("\t")
            if int(votes) >= 200:
                out[tid] = float(avg)
    return out


def imdb_id(name: str, year: str, kind: str):
    q = urllib.parse.quote(name.lower()[:60])
    s = get(f"https://v3.sg.media-imdb.com/suggestion/x/{q}.json")
    try:
        hits = json.loads(s).get("d", [])
    except (ValueError, json.JSONDecodeError):
        return None
    want = ("tvSeries", "tvMiniSeries") if kind == "tv" else ("movie", "tvMovie")
    for h in hits:
        if h.get("qid") in want and (not year or not h.get("y") or abs(int(h["y"]) - int(year)) <= 1):
            return h.get("id")
    return None


# ---------------------------------------------------------------- Birleştir

def enrich(item: dict, ratings: dict) -> dict:
    d = details(item["id"])
    time.sleep(0.5)
    kind = d.get("type") or item.get("kind", "film")
    name = d.get("name") or item.get("en", "")
    rating = None
    for q in [item.get("en"), name]:
        if q:
            tid = imdb_id(q, d.get("year", ""), kind)
            if tid and tid in ratings:
                rating = ratings[tid]
                break
    return {
        "id": item["id"],
        "rank": item.get("rank", 0),
        "kind": kind,
        "name": name,
        "desc": d.get("desc", ""),
        "genre": d.get("genre", ""),
        "age": d.get("age", ""),
        "year": d.get("year", ""),
        "seasons": d.get("seasons", 0),
        "imdb": rating,
        "art": item.get("art") or d.get("art", ""),
        "logo": item.get("logo", ""),
        "_similar": d.get("similar", []),
    }


def main() -> None:
    ratings = imdb_ratings()
    print(f"IMDb puanları: {len(ratings)}", file=sys.stderr)
    lists = {
        "tr_tv": top10(f"{TUDUM}/turkey/tv", "tv"),
        "tr_film": top10(f"{TUDUM}/turkey", "film"),
        "world_tv": top10(f"{TUDUM}/tv", "tv"),
        "world_film": top10(TUDUM, "film"),
    }
    if sum(len(v) for v in lists.values()) < 20:
        sys.exit("Top 10 kartları bulunamadı; sayfa yapısı değişmiş olabilir.")
    out = {"updated": datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")}
    seen, similar = set(), []
    for key, items in lists.items():
        out[key] = []
        for it in items:
            e = enrich(it, ratings)
            similar += e.pop("_similar")
            seen.add(e["id"])
            out[key].append(e)
        print(f"{key}: {len(out[key])}", file=sys.stderr)
    pool = [s for s in dict.fromkeys(similar) if s not in seen]
    random.shuffle(pool)
    out["picks"] = []
    for nid in pool:
        if len(out["picks"]) >= RECS:
            break
        e = enrich({"id": nid}, ratings)
        e.pop("_similar")
        if e["name"] and e["art"] and e["desc"]:
            out["picks"].append(e)
    print(f"öneriler: {len(out['picks'])}", file=sys.stderr)
    with open(sys.argv[1], "w", encoding="utf-8") as f:
        json.dump(out, f, ensure_ascii=False, separators=(",", ":"))


if __name__ == "__main__":
    main()
