#!/usr/bin/env python3
"""Ekran koruyucu açıklamalarını sadeleştirir ve Türkçeye çevirir.

veri/ekran-koruyucu.json'daki her fotoğrafın başlığı katalog numaralarından, dosya eklerinden ve
çok dilli etiketlerden temizlenir, Türkçeye çevrilir ve "tr" alanına yazılır. Çeviriler
veri/ceviri.json'da saklanır: aynı başlık bir daha çevrilmez.

Kullanım: python3 tools/cevir.py veri/ekran-koruyucu.json veri/ceviri.json
"""
import json
import os
import re
import subprocess
import sys
import time
import urllib.parse

ENDPOINTS = [
    "https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=tr&dt=t&q=",
    "https://clients5.google.com/translate_a/t?client=dict-chrome-ex&sl=auto&tl=tr&q=",
]
SEP = "\n"
BATCH = 1400  # URL'ye sığacak kadar karakter


def clean(t: str) -> str:
    t = t.strip()
    m = re.search(r"English:\s*(.+?)(?:\s+[A-Z][a-zçğıöşü]+:\s|$)", t)
    if m:
        t = m.group(1)
    t = re.sub(r"title QS:\S+", "", t)
    t = re.sub(r"^\s*(?:[A-Z][a-z]+):\s+", "", t)                        # "Français: …"
    t = re.sub(r"\((?=[^)]*\d)[^)]*\)", "", t)                          # (S64-31465), (LOC), (6276081582)
    t = re.sub(r"\b(LCCN\s*\d+|NARA\s*-?\s*\d+|\d{6,})\b", "", t)
    t = re.sub(r"\s*[-–]\s*(Restoration|restored|crop(ped)?|edit(ed)?|retouched|colou?ri[sz]ed)\b.*$", "", t, flags=re.I)
    t = re.sub(r"\b(restoration|restored|cropped|retouched)\b", "", t, flags=re.I)
    t = re.sub(r"[_]+", " ", t)
    if " " not in t:
        t = t.replace("-", " ")
    t = re.sub(r"\s+([,.;:])", r"\1", t)
    t = re.sub(r"\s{2,}", " ", t).strip(" -–,.;:")
    # Uzun açıklamalarda yalnızca ilk cümle
    parts = re.split(r"(?<=[a-z\)])\.\s+(?=[A-Z])", t)
    first = parts[0]
    if len(first) < 40 and len(parts) > 1:
        first = first + ". " + parts[1]
    return first[:160].strip()


def tidy(tr: str) -> str:
    """Çeviriden kalan kodları ve anlamsız kalıntıları ayıklar; boş dönerse açıklama gösterilmez."""
    tr = re.split(r"\s*(?:etiketi|label)\s+QS:", tr)[0]
    tr = re.sub(r"\bQS:\S+", "", tr)
    tr = re.sub(r"\b[A-Za-z]*\d+[A-Za-z]*\b(?<!\b1\d{3})(?<!\b20\d{2})", lambda m: m.group(0) if re.fullmatch(r"\d{1,2}|1\d{3}|20\d{2}|\d{1,2}\.", m.group(0)) else "", tr)
    tr = re.sub(r"\s+-\s+(\S.*?)\s+-\s+\1$", r" - \1", tr)  # "Yale - Yale" tekrarı
    tr = re.sub(r"^\W*(?:[A-Z]{1,3}-\s*)+-?\s*", "", tr)          # "SC- - …"
    tr = re.sub(r"\s{2,}", " ", tr).strip(" -–,.;:|")
    head = re.sub(r"[\W\d_]", "", tr.split(".")[0])
    if len(head) >= 6 and head.isupper():                          # "KADININ OY HAKKI. Tutuklamalar"
        tr = tr.lower().capitalize()
    letters = re.sub(r"[\W\d_]", "", tr)
    if len(letters) < 6 or len(tr.split()) < 2:
        return ""
    if letters.isupper():
        tr = tr.lower().capitalize()
    return tr[:150]


def call_many(texts: list) -> list:
    """Birden çok başlığı tek istekte çevirir (her biri ayrı q=). Olmazsa boş döner."""
    url = "https://translate.googleapis.com/translate_a/t?client=gtx&sl=auto&tl=tr&" + "&".join("q=" + urllib.parse.quote(t) for t in texts)
    r = subprocess.run(["curl", "-sS", "--max-time", "30", "-A", "Mozilla/5.0", "-w", "\n%{http_code}", url], capture_output=True, text=True)
    body, _, code = r.stdout.rpartition("\n")
    if code != "200":
        return []
    try:
        d = json.loads(body)
        out = [x if isinstance(x, str) else x[0] for x in d]
        return out if len(out) == len(texts) else []
    except Exception:
        return []


def call(text: str) -> list:
    for base in ENDPOINTS:
        for attempt in range(3):
            r = subprocess.run(["curl", "-sS", "--max-time", "30", "-A", "Mozilla/5.0", "-w", "\n%{http_code}",
                                base + urllib.parse.quote(text)], capture_output=True, text=True)
            body, _, code = r.stdout.rpartition("\n")
            if code == "200":
                try:
                    d = json.loads(body)
                    if base.startswith("https://translate.googleapis"):
                        out = "".join(seg[0] for seg in d[0] if seg and seg[0])
                    else:
                        out = d[0] if isinstance(d[0], str) else d[0][0]
                    return out.split(SEP)
                except Exception:
                    pass
            time.sleep(5 * (attempt + 1))
    return []


def main() -> None:
    src, cache_path = sys.argv[1], sys.argv[2]
    data = json.load(open(src, encoding="utf-8"))
    cache = json.load(open(cache_path, encoding="utf-8")) if os.path.exists(cache_path) else {}
    photos = [p for c in data["categories"].values() for p in c["photos"]]
    for p in photos:
        p["c"] = clean(p.get("t", ""))
    todo = list(dict.fromkeys(p["c"] for p in photos if p["c"] and p["c"] not in cache))
    print(f"{len(todo)} yeni başlık çevrilecek", file=sys.stderr, flush=True)
    deadline = time.time() + float(os.environ.get("CEVIRI_DAKIKA", "40")) * 60
    i = 0
    while i < len(todo) and time.time() < deadline:
        batch, size = [], 0
        while i < len(todo) and size + len(todo[i]) + 1 < BATCH:
            batch.append(todo[i]); size += len(todo[i]) + 1; i += 1
        if not batch:
            batch = [todo[i][:BATCH]]; i += 1
        out = call_many(batch) or call(SEP.join(batch))
        if len(out) == len(batch):
            for a, b in zip(batch, out):
                cache[a] = b.strip()
        else:  # satırlar karıştıysa tek tek
            for a in batch:
                o = call(a)
                if o:
                    cache[a] = " ".join(o).strip()
                time.sleep(0.5)
        time.sleep(1)
        if i % 200 < len(batch):
            print(f"  {i}/{len(todo)}", file=sys.stderr, flush=True)
            json.dump(cache, open(cache_path, "w", encoding="utf-8"), ensure_ascii=False, separators=(",", ":"))
    if i < len(todo):
        print(f"Süre doldu; kalan {len(todo) - i} başlık bir sonraki çalışmada çevrilecek", file=sys.stderr)
    done = 0
    for p in photos:
        tr = tidy(cache.get(p.pop("c"), ""))
        p.pop("tr", None)
        if tr:
            p["tr"] = tr; done += 1
    json.dump(cache, open(cache_path, "w", encoding="utf-8"), ensure_ascii=False, separators=(",", ":"))
    json.dump(data, open(src, "w", encoding="utf-8"), ensure_ascii=False, separators=(",", ":"))
    print(f"Türkçe açıklama: {done}/{len(photos)}", file=sys.stderr)


if __name__ == "__main__":
    main()
