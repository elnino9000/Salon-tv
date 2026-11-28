#!/usr/bin/env python3
"""Google Fotoğraflar albümü için tarihî fotoğraf paketi (zip).

veri/ekran-koruyucu.json'dan yatay, olay/savaş ağırlıklı kareleri seçer, 1920 px boyutunda indirir.
Dosya adı yıl ve başlıktan oluşur. Kullanım: python3 tools/fotograf_paketi.py <çıkış klasörü> [adet]
"""
import json
import os
import re
import subprocess
import sys
import time

UA = "SalonTV/1.0 (open-source Android TV app; photo pack)"
# Portre ağırlıklı başlıkları geride bırak: olay/savaş fotoğrafları öne
PORTRAIT = re.compile(r"portrait|portret|portrett|by napoleon sarony|by harris|by herbert|studio", re.I)


def thumb(u: str, w: int) -> str:
    if w <= 1920:
        return u
    i = u.index("/commons/")
    return u[:i] + "/commons/thumb/" + u[i + 9:] + "/1920px-" + u.rsplit("/", 1)[1]


def main() -> None:
    out, n = sys.argv[1], int(sys.argv[2]) if len(sys.argv) > 2 else 200
    os.makedirs(out, exist_ok=True)
    photos = json.load(open("veri/ekran-koruyucu.json"))["categories"]["tarih"]["photos"]
    wide = [p for p in photos if p.get("h") and p["w"] / p["h"] >= 1.2 and not PORTRAIT.search(p["t"])]
    wide.sort(key=lambda p: p.get("y") or "9999")
    print(f"{len(wide)} uygun kare", file=sys.stderr)
    step = max(1, len(wide) // n)
    pick = wide[::step][:n]  # yıllara yayılmış seçki
    for k, p in enumerate(pick, 1):
        name = re.sub(r"[^\w\s-]", "", f"{p.get('y') or ''} {p['t']}", flags=re.U).strip()[:80]
        f = os.path.join(out, f"{k:03d} {name}.jpg")
        for attempt in range(4):
            r = subprocess.run(["curl", "-fsSL", "--max-time", "120", "-A", UA, "-o", f, thumb(p["u"], p["w"])])
            if r.returncode == 0:
                break
            time.sleep(10 * (attempt + 1))
        time.sleep(0.5)
    print(f"{len(os.listdir(out))} dosya", file=sys.stderr)


if __name__ == "__main__":
    main()
