#!/usr/bin/env python3
"""YouTube'da Türkiye'nin son 1–2 günlük gündemi: en çok izlenen yeni videolar → youtube-tr.json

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

# kategori: (görünen ad, aramalar, filtre). Yalnızca Türkçe başlıklar.
CATEGORIES = {
    "gundem": ("Gündem", ["son dakika", "gündem haber"], TODAY),
    "futbol": ("Futbol", ["maç özeti", "süper lig", "futbol gündem"], TODAY),
    "finans": ("Finans", ["borsa altın dolar", "ekonomi yorum"], TODAY),
    "dunya": ("Dünya", ["dünya gündemi", "dünyadan haberler"], TODAY),
    "gezi": ("Gezi", ["gezi vlog", "seyahat vlog"], TODAY),
    "yemek": ("Yemek", ["yemek tarifi", "sokak lezzetleri"], TODAY),
    "teknoloji": ("Teknoloji", ["teknoloji", "yapay zeka"], TODAY),
    "eglence": ("Eğlence", ["dizi fragman", "müzik klip"], TODAY),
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
        owner = v["ownerText"]["runs"][0]
        return {
            "id": v["videoId"],
            "title": title,
            "ch": owner["text"],
            "chId": owner.get("navigationEndpoint", {}).get("browseEndpoint", {}).get("browseId", ""),
            "views": views(v.get("viewCountText", {}).get("simpleText", "")),
            "hours": round(h, 1),
            "len": length,
        }
    except (KeyError, IndexError, ValueError):
        return None


def main() -> None:
    pool = {}
    for key, (label, queries, sp) in CATEGORIES.items():
        for q in queries:
            for raw in fetch(q, sp):
                v = clean(raw)
                if not v or v["hours"] > 48 or not turkish(v["title"]):
                    continue
                pool.setdefault(v["id"], dict(v, cat=label))
            time.sleep(1.0)
        print(f"{label}: {sum(1 for v in pool.values() if v['cat'] == label)}", file=sys.stderr)
    for q in GENERAL:
        for raw in fetch(q, TODAY):
            v = clean(raw)
            if v and v["hours"] <= 48 and turkish(v["title"]):
                pool.setdefault(v["id"], dict(v, cat="Gündem"))
        time.sleep(1.0)
    # En çok izlenenden aza; her kanaldan tek video, her kategoriden en fazla 8 (çeşitlilik)
    out, by_channel, per_cat = [], set(), {}
    for v in sorted(pool.values(), key=lambda x: -x["views"]):
        if v["ch"] in by_channel or per_cat.get(v["cat"], 0) >= 8:
            continue
        by_channel.add(v["ch"])
        per_cat[v["cat"]] = per_cat.get(v["cat"], 0) + 1
        out.append(v)
        if len(out) >= 40:
            break
    if len(out) < 10:
        sys.exit(f"Çok az video bulundu ({len(out)}); YouTube sayfa yapısı değişmiş olabilir.")
    with open(sys.argv[1], "w", encoding="utf-8") as f:
        json.dump({"updated": datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ"), "trending": out},
                  f, ensure_ascii=False, separators=(",", ":"))
    print(f"gündem: {len(out)} video", file=sys.stderr)


if __name__ == "__main__":
    main()
