import json, subprocess, time
def get(u):
    time.sleep(6)
    r = subprocess.run(["curl", "-sS", "-L", "--max-time", "90", "-A", "SalonTV/1.0 (open-source Android TV app)", "-w", "\n%{http_code}", u], capture_output=True, text=True)
    body, _, code = r.stdout.rpartition("\n")
    return body, code
time.sleep(30)
for u in ["https://tile.loc.gov/image-services/iiif/service:pnp:cph:3b20000:3b24000:3b24200:3b24216/info.json",
          "https://tile.loc.gov/image-services/iiif/service:pnp:cph:3b20000:3b24000:3b24200:3b24216/full/!3840,2160/0/default.jpg",
          "https://tile.loc.gov/image-services/iiif/service:pnp:prok:01800:01886u/info.json"]:
    b, c = get(u); print(u[-70:], c, len(b), b[:250] if "info" in u else "")
for slug in ["fsa-owi-color-photographs", "civil-war-glass-negatives", "harris-ewing", "national-photo-company",
             "detroit-publishing-company", "george-grantham-bain-collection", "fsa-owi-black-and-white-negatives"]:
    b, c = get(f"https://www.loc.gov/collections/{slug}/?fo=json&c=2&fa=online-format:image")
    try:
        d = json.loads(b); r = d.get("results") or [{}]
        print(slug, c, d.get("pagination", {}).get("of"), [(x.get("title"), x.get("image_url", [])[-1:]) for x in r])
    except Exception:
        print(slug, c, "json değil", b[:100])
b, c = get("https://www.loc.gov/photos/?q=titanic&fo=json&c=2&fa=online-format:image")
d = json.loads(b); print("search titanic", d.get("pagination", {}).get("of"), [(x.get("title"), x.get("image_url")) for x in d["results"]])
