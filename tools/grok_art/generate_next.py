#!/usr/bin/env python3
"""Generate one queued Hokm Irani art asset per run using the xAI image API."""
import argparse, json, os, pathlib, sys, urllib.request
ROOT = pathlib.Path(__file__).resolve().parents[2]
BASE = ROOT / "unity/Assets/Art/GrokGenerated"
MANIFEST = BASE / "manifest.json"
MODEL = os.getenv("XAI_IMAGE_MODEL", "grok-imagine-image-2.0")
API_KEY = os.environ.get("XAI_API_KEY")
ROOMS = [
("room_01_qajar","A historically grounded Qajar Persian reception hall, carved wooden doors, plasterwork, mirrored details, rich rugs, low traditional seating, cinematic realistic architectural visualization, PBR materials, warm daylight, no people, no text, wide 16:9."),
("room_02_courtyard","Traditional central Iranian courtyard house, turquoise pool and fountain, symmetrical rooms, wooden lattice windows, potted plants, sunlit plaster walls, realistic architecture, no people, no text, wide 16:9."),
("room_03_teahouse","Authentic old Iranian teahouse interior, dark carved timber beams, Persian rugs, copper tea vessels, low seating, warm lantern lighting, cinematic realistic architecture, no people, no text, wide 16:9."),
("room_04_yazd","Traditional Yazd adobe house interior, earthen walls, domed ceiling, deep alcoves, handcrafted details and Persian carpets, realistic PBR architecture, no people, no text, wide 16:9."),
("room_05_mirror_hall","Refined Persian royal mirror hall, intricate mirror mosaics, slender columns, ornate ceiling, rich carpet, realistic lighting and materials, no people, no text, wide 16:9."),
("room_06_garden_veranda","Persian garden veranda opening to lush courtyard, carved timber posts, flowering plants, patterned tile, water channel and traditional carpet, photoreal architecture, no people, no text, wide 16:9."),
("room_07_bazaar_house","Old Iranian merchant house interior, deep display alcoves, wooden shelves, brick and plaster details, woven rugs, warm daylight, realistic historic architecture, no people, no text, wide 16:9."),
("room_08_caravanserai","Historic Persian caravanserai courtyard arcade, stone and brick pillars, deep arches, weathered plaster and patterned rugs, golden-hour light, realistic architecture, no people, no text, wide 16:9."),
("room_09_north_timber","Traditional northern Iranian wooden house interior, exposed timber framing, carved wood, woven textiles, garden greenery beyond windows, soft natural light, realistic architecture, no people, no text, wide 16:9."),
("room_10_grand_salon","Grand Persian salon, ornate coffered ceiling, elegant columns, detailed plaster ornament, luxurious Persian carpet and warm indirect lighting, photoreal architecture, no people, no text, wide 16:9."),
]
QUEUE = [(n,p,"Rooms/"+n+".jpg","16:9") for n,p in ROOMS]
QUEUE.append(("card_back","Premium playing-card back for Iranian Hokm: perfectly symmetrical intricate Persian geometric arabesque, turquoise and deep navy enamel-inspired ornament, fine gold filigree border, central medallion, crisp print design, flat straight-on view, full bleed, no lettering, no numbers, no watermark, square composition.","Cards/card_back.jpg","1:1"))
def validate_queue():
    ids = [item[0] for item in QUEUE]
    paths = [item[2] for item in QUEUE]
    if len(ids) != len(set(ids)) or len(paths) != len(set(paths)):
        raise SystemExit("Queue contains duplicate asset IDs or output paths.")
    for _, _, relative_path, _ in QUEUE:
        target = pathlib.PurePosixPath(relative_path)
        if target.is_absolute() or ".." in target.parts:
            raise SystemExit("Unsafe output path in queue: " + relative_path)
    print("Queue valid: " + str(len(QUEUE)) + " unique assets.")
    print("Queued IDs: " + ", ".join(ids))

parser = argparse.ArgumentParser()
parser.add_argument("--check", action="store_true", help="Validate the queue without calling the image API.")
args = parser.parse_args()
validate_queue()
if args.check:
    sys.exit(0)
if not API_KEY:
    raise SystemExit("Missing XAI_API_KEY secret.")
BASE.mkdir(parents=True,exist_ok=True)
manifest=json.loads(MANIFEST.read_text(encoding="utf-8")) if MANIFEST.exists() else {"model":MODEL,"completed":[],"assets":[]}
done=set(manifest.get("completed",[]))
item=next((x for x in QUEUE if x[0] not in done),None)
if item is None:
    print("Queue complete."); sys.exit(0)
name,prompt,relative_path,ratio=item
payload={"model":MODEL,"prompt":prompt,"n":1,"aspect_ratio":ratio,"resolution":"2k","response_format":"url"}
req=urllib.request.Request("https://api.x.ai/v1/images/generations",data=json.dumps(payload).encode(),headers={"Authorization":"Bearer "+API_KEY,"Content-Type":"application/json"},method="POST")
with urllib.request.urlopen(req,timeout=240) as response: result=json.loads(response.read().decode())
data=result.get("data") or []
if not data or not data[0].get("url"): raise RuntimeError("xAI returned no image URL: "+json.dumps(result)[:1000])
path=BASE/relative_path
path.parent.mkdir(parents=True,exist_ok=True)
download=urllib.request.Request(data[0]["url"],headers={"User-Agent":"HokmIraniAssetPipeline/1.0"})
with urllib.request.urlopen(download,timeout=180) as response: content=response.read()
if len(content)<10000: raise RuntimeError("Downloaded image unexpectedly small.")
if not (content.startswith(bytes([255, 216, 255])) or content.startswith(bytes([137, 80, 78, 71, 13, 10, 26, 10])) or
        (len(content) >= 12 and content[:4] == b"RIFF" and content[8:12] == b"WEBP")):
    raise RuntimeError("Downloaded response is not a recognized JPEG, PNG, or WebP image.")
temporary = path.with_suffix(path.suffix + ".tmp")
temporary.write_bytes(content)
temporary.replace(path)
manifest.setdefault("completed",[]).append(name)
manifest.setdefault("assets",[]).append({"id":name,"path":str(path.relative_to(ROOT)).replace("\\","/"),"model":MODEL,"bytes":len(content),"mime_type":data[0].get("mime_type","image/jpeg"),"revised_prompt":data[0].get("revised_prompt","")})
manifest["model"]=MODEL
MANIFEST.write_text(json.dumps(manifest,ensure_ascii=False,indent=2)+"\n",encoding="utf-8")
print("Generated "+name+" ("+str(len(content))+" bytes)")
print("API usage: "+json.dumps(result.get("usage",{})))
