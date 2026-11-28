import json, subprocess, time
def get(u, head=False):
    time.sleep(5)
    cmd = ["curl", "-sS", "-L", "--max-time", "90", "-A", "SalonTV/1.0 (open-source Android TV app)", "-w", "\n%{http_code} %{content_type} %{size_download}", u]
    r = subprocess.run(cmd, capture_output=True, text=True, errors="replace")
    body, _, code = r.stdout.rpartition("\n")
    return body, code
base = "https://tile.loc.gov/image-services/iiif/"
for sid in ["service:pnp:fsac:1a33000:1a33800:1a33849v", "service:pnp:fsac:1a33000:1a33849v", "service:pnp:fsac:1a33000:1a33800:1a33849u",
            "service:pnp:fsac:1a33000:1a33849u", "service:pnp:cph:3c00000:3c05000:3c05300:3c05306u"]:
    b, c = get(base + sid + "/info.json"); print(sid, c, b[:200].replace("\n", " "))
b, c = get("https://www.loc.gov/item/fsa1998022160/PP/?fo=json")
print("item", c)
try:
    j = json.loads(b); print(json.dumps(j.get("resources"), indent=0)[:1500])
except Exception as e:
    print(b[:300])
b, c = get("https://www.loc.gov/collections/fsa-owi-color-photographs/?fo=json&c=1&fa=online-format:image")
j = json.loads(b); r = j["results"][0]
print(json.dumps({k: r.get(k) for k in ["id", "url", "image_url", "resources", "date", "title"]}, indent=0)[:1500])
