#!/usr/bin/env python3
"""Netflix Türkiye Top 10 (Tudum) sayfasından haftalık listeyi çıkarır → veri/netflix-tr.json

TV'nin 2 MB'lık sayfayı ya da 33 MB'lık TSV'yi indirmesine gerek kalmasın diye
GitHub Actions bunu haftada bir çalıştırıp küçük bir JSON üretir.
Kullanım: python3 tools/netflix_top10.py veri/netflix-tr.json
"""
import html
import subprocess
import time
import json
import re
import sys
from datetime import datetime, timezone

BASE = "https://www.netflix.com/tudum/top10/turkey"
UA = "Mozilla/5.0"  # tam tarayıcı kimliğiyle Netflix kartları istemci tarafında çiziyor; kısa kimlikle HTML içinde geliyor


def fetch(url: str) -> str:
    # curl, büyük ve parça parça gelen sayfaları urllib'den daha sağlam indiriyor
    for attempt in range(3):
        r = subprocess.run(["curl", "-fsSL", "--max-time", "90", "-A", UA, url], capture_output=True)
        if r.returncode == 0 and b"top10-card" in r.stdout:
            return r.stdout.decode("utf-8", "replace")
        time.sleep(5 * (attempt + 1))
    sys.exit(f"İndirilemedi: {url}")


CARD = re.compile(
    r'<li data-entity-id="top10-[^"]*?-(?P<id>\d+)">.*?'
    r'background-image:url\((?P<art>https://[^)]+)\).*?'
    r'data-uia="top10-card-logo"[^>]*>\s*<img src="(?P<logo>[^"]+)" alt="(?P<title>[^"]*)"',
    re.S,
)


def parse(page: str) -> list:
    out = []
    for m in CARD.finditer(page):
        if len(out) >= 10 or any(x["id"] == m.group("id") for x in out):
            continue
        out.append({
            "rank": len(out) + 1,
            "id": m.group("id"),
            "title": html.unescape(m.group("title")),
            "image": html.unescape(m.group("art")),
            "logo": html.unescape(m.group("logo")),
        })
    return out


def main() -> None:
    data = {"films": parse(fetch(BASE)), "tv": parse(fetch(BASE + "/tv"))}
    if len(data["films"]) < 5 or len(data["tv"]) < 5:
        sys.exit(f"Beklenen kartlar bulunamadı (film {len(data['films'])}, dizi {len(data['tv'])}); sayfa yapısı değişmiş olabilir.")
    data["updated"] = datetime.now(timezone.utc).strftime("%Y-%m-%d")
    with open(sys.argv[1], "w", encoding="utf-8") as f:
        json.dump(data, f, ensure_ascii=False, indent=1)
    print(f"film {len(data['films'])}, dizi {len(data['tv'])}")


if __name__ == "__main__":
    main()
