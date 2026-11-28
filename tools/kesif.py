import json, subprocess, time
def get(u):
    time.sleep(5)
    r = subprocess.run(["curl", "-sS", "-L", "--max-time", "120", "-A", "SalonTV/1.0 (open-source Android TV app)", "-o", "/tmp/x", "-w", "%{http_code} %{content_type} %{size_download}", u], capture_output=True, text=True)
    return open("/tmp/x", "rb").read(), r.stdout
B = "https://tile.loc.gov/image-services/iiif/"
for sid in ["service:pnp:fsac:1a33000:1a33800:1a33849v", "service:pnp:cph:3c00000:3c05000:3c05300:3c05306v", "service:pnp:det:4a20000:4a28000:4a28600:4a28645v"]:
    b, s = get(B + sid + "/info.json")
    try:
        j = json.loads(b); print(sid, s, j.get("width"), j.get("height"))
    except Exception:
        print(sid, s)
    b, s = get(B + sid + "/full/!3840,2160/0/default.jpg"); print("  3840:", s)
b, s = get("https://www.loc.gov/collections/prokudin-gorskii/?fo=json&c=3&fa=online-format:image")
for r in json.loads(b)["results"]:
    print("prok", r.get("title"), r.get("image_url", [])[-1:])
for q in ["world war", "civil war battlefield", "great depression", "titanic", "wright brothers", "earthquake"]:
    b, s = get("https://www.loc.gov/photos/?q=" + q.replace(" ", "+") + "&fo=json&c=1&fa=online-format:image|original-format:photo,+print,+drawing")
    try:
        print(q, json.loads(b)["pagination"]["of"])
    except Exception:
        print(q, s)
