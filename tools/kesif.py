import json, subprocess
def get(u):
    r = subprocess.run(["curl", "-sS", "-L", "--max-time", "60", "-A", "SalonTV/1.0 (open-source Android TV app)", "-w", "\n%{http_code}", u], capture_output=True, text=True)
    body, _, code = r.stdout.rpartition("\n")
    return body, code
for slug in ["prokudin-gorskii", "fsa-owi-color-photographs", "fsa-owi-black-and-white-negatives", "civil-war-glass-negatives",
             "harris-ewing", "national-photo-company", "detroit-publishing-company", "george-grantham-bain-collection",
             "free-to-use", "world-war-i-rotogravures", "american-revolution-and-its-era", "gottlieb-jazz-photographs"]:
    b, c = get(f"https://www.loc.gov/collections/{slug}/?fo=json&c=1&fa=online-format:image")
    try:
        d = json.loads(b); print(slug, c, d.get("pagination", {}).get("of"), (d.get("results") or [{}])[0].get("title"))
    except Exception:
        print(slug, c, "json değil")
b, c = get("https://www.loc.gov/item/2002699194/?fo=json")
j = json.loads(b)
print(json.dumps(j.get("resources"), indent=0)[:1500])
print(json.dumps({k: j["item"].get(k) for k in ["genre", "subject_headings", "format", "notes"]}, indent=0)[:800])
for u in ["https://tile.loc.gov/image-services/iiif/service:pnp:cph:3b20000:3b24000:3b24200:3b24216/full/pct:100/0/default.jpg",
          "https://tile.loc.gov/image-services/iiif/service:pnp:cph:3b20000:3b24000:3b24200:3b24216/info.json",
          "https://tile.loc.gov/storage-services/service/pnp/cph/3b20000/3b24000/3b24200/3b24216v.jpg"]:
    b, c = get(u); print(u[-60:], c, len(b), b[:300] if "info" in u else "")
