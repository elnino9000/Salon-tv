import json, subprocess
def get(u):
    r = subprocess.run(["curl", "-sS", "-L", "--max-time", "60", "-A", "SalonTV/1.0 (open-source Android TV app)", u], capture_output=True, text=True)
    return r.stdout
d = json.loads(get("https://www.loc.gov/photos/?q=world+war+II&fo=json&c=3&fa=online-format:image"))
print("pagination", json.dumps(d.get("pagination"), indent=0)[:400])
for it in d["results"][:3]:
    print(json.dumps({k: it.get(k) for k in ["id", "title", "date", "image_url", "rights", "online_format", "original_format", "partof"]}, indent=0)[:1500])
    print("----")
it = d["results"][0]
j = json.loads(get(it["id"] + "?fo=json"))
print(json.dumps(j.get("resources"), indent=0)[:2500])
print(json.dumps(j.get("item", {}).get("rights_advisory"))[:300])
