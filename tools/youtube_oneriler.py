#!/usr/bin/env python3
"""YouTube'da Türkiye için güncel, çok izlenen videoları kategorilere göre toplar → youtube-tr.json

GitHub Actions bunu ~20 dakikada bir çalıştırır ve sonucu `veri` dalına koyar; TV yalnızca bu
küçük dosyayı indirir. API anahtarı gerekmez: YouTube aramasının "yükleme tarihi" ve
"izlenme sayısına göre" filtreleri kullanılır. Kısa videolar, canlı yayın kayıtları ve
eski videolar elenir.

Kullanım: python3 tools/youtube_oneriler.py youtube-tr.json
"""
import json
import re
import subprocess
import sys
import time
import urllib.parse
from datetime import datetime, timezone

TODAY = "CAMSBAgCEAE"  # bugün yüklenen + izlenmeye göre
WEEK = "CAMSBAgDEAE"   # bu hafta yüklenen + izlenmeye göre

# kategori: (görünen ad, aramalar, filtre). "Dünya" dışındakiler yalnızca Türkçe başlıklar.
CATEGORIES = {
    "gundem": ("Gündem", ["son dakika", "gündem haber"], TODAY),
    "futbol": ("Futbol", ["maç özeti", "süper lig", "futbol gündem"], TODAY),
    "finans": ("Finans", ["borsa altın dolar", "ekonomi yorum"], TODAY),
    "dunya": ("Dünya", ["dünya gündemi", "world news today"], TODAY),
    "gezi": ("Gezi", ["gezi vlog", "seyahat vlog"], WEEK),
    "yemek": ("Yemek", ["yemek tarifi", "sokak lezzetleri"], WEEK),
    "teknoloji": ("Teknoloji", ["teknoloji inceleme", "yapay zeka"], WEEK),
}
# "Türkiye'de bugün çok izlenen" havuzunu genişleten genel aramalar
GENERAL = ["türkiye", "haber", "maç", "dizi", "klip"]

UA = "Mozilla/5.0"
MIN_SEC, MAX_SEC = 120, 75 * 60  # 2 dk – 75 dk


def fetch(query: str, sp: str) -> list:
    url = ("https://www.youtube.com/results?search_query=" + urllib.parse.quote(query)
           + f"&sp={sp}&gl=TR&hl=tr")
    for attempt in range(3):
        r = subprocess.run(["curl", "-fsSL", "--max-time", "40", "-A", UA, "-H", "Accept-Language: tr-TR",
                            "-b", "SOCS=CAI; CONSENT=YES+", url], capture_output=True)
        html = r.stdout.decode("utf-8", "replace")
        i = html.find("var ytInitialData = ")
        if i >= 0:
            try:
                data = json.loads(html[i + len("var ytInitialData = "):html.index(";</script>", i)])
                return list(walk(data))
            except (ValueError, json.JSONDecodeError):
                pass
        time.sleep(3 * (attempt + 1))
    return []


def walk(o):
    if isinstance(o, dict):
        if "videoRenderer" in o:
            yield o["videoRenderer"]
        for v in o.values():
            yield from walk(v)
    elif isinstance(o, list):
        for v in o:
            yield from walk(v)


def seconds(text: str) -> int:
    n = 0
    for part in text.split(":"):
        n = n * 60 + int(part)
    return n


AGE = [("dakika", 1 / 60), ("dk", 1 / 60), ("saat", 1), ("sa.", 1), ("gün", 24), ("hafta", 168), ("ay", 720), ("yıl", 8760)]


def hours_ago(text: str):
    m = re.search(r"(\d+)\s*(\S+)", text)
    if not m:
        return None
    n, unit = int(m.group(1)), m.group(2)
    for key, h in AGE:
        if unit.startswith(key):
            return n * h
    return None


TR_CHARS = set("çğıöşüÇĞİÖŞÜ")
TR_WORDS = re.compile(r"\b(ve|bir|bu|ile|için|maç|özet|haber|son|dakika|nasıl|neden|nedir|en|çok|yeni|gün|türkiye|tarif)\b", re.I)


def turkish(title: str) -> bool:
    """Başlık Türkçe mi? (Türkçe harf ya da sık kelime)"""
    return any(c in TR_CHARS for c in title) or len(TR_WORDS.findall(title)) >= 2


def views(text: str) -> int:
    d = re.sub(r"[^\d]", "", text or "")
    return int(d) if d else 0


def clean(v: dict):
    """Arama sonucundan uygun videoyu çıkarır; uygun değilse None."""
    try:
        length = v.get("lengthText", {}).get("simpleText")
        pub = v.get("publishedTimeText", {}).get("simpleText", "")
        if not length or "yayınlandı" in pub or "Streamed" in pub:
            return None  # canlı yayın ya da yayın kaydı
        sec = seconds(length)
        if not (MIN_SEC <= sec <= MAX_SEC):
            return None
        h = hours_ago(pub)
        if h is None:
            return None
        title = "".join(r.get("text", "") for r in v["title"]["runs"])
        if "#shorts" in title.lower():
            return None
        return {
            "id": v["videoId"],
            "title": title,
            "ch": v["ownerText"]["runs"][0]["text"],
            "views": views(v.get("viewCountText", {}).get("simpleText", "")),
            "hours": round(h, 1),
            "len": length,
        }
    except (KeyError, IndexError, ValueError):
        return None


def main() -> None:
    out = {"updated": datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ"), "categories": {}, "trending": []}
    today_pool = {}
    for key, (label, queries, sp) in CATEGORIES.items():
        seen = {}
        for q in queries:
            for raw in fetch(q, sp):
                v = clean(raw)
                if v and key != "dunya" and not turkish(v["title"]):
                    continue
                if v and v["id"] not in seen:
                    seen[v["id"]] = v
            time.sleep(1.5)
        vids = sorted(seen.values(), key=lambda x: -x["views"])[:15]
        out["categories"][key] = {"label": label, "videos": vids}
        if sp == TODAY and key != "dunya":
            for v in vids:
                today_pool[v["id"]] = dict(v, cat=label)
        print(f"{label}: {len(vids)}", file=sys.stderr)
    for q in GENERAL:
        for raw in fetch(q, TODAY):
            v = clean(raw)
            if v and turkish(v["title"]):
                today_pool.setdefault(v["id"], dict(v, cat=""))
        time.sleep(1.5)
    # Aynı kanaldan (ör. bir dizinin üç bölümü) yalnızca en çok izlenen video
    by_channel = {}
    for v in sorted(today_pool.values(), key=lambda x: -x["views"]):
        by_channel.setdefault(v["ch"], v)
    out["trending"] = list(by_channel.values())[:20]
    total = sum(len(c["videos"]) for c in out["categories"].values())
    if total < 15:
        sys.exit(f"Çok az video bulundu ({total}); YouTube sayfa yapısı değişmiş olabilir.")
    with open(sys.argv[1], "w", encoding="utf-8") as f:
        json.dump(out, f, ensure_ascii=False, separators=(",", ":"))
    print(f"toplam {total}, trend {len(out['trending'])}", file=sys.stderr)


if __name__ == "__main__":
    main()
