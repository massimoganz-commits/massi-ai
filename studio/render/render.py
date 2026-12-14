#!/usr/bin/env python3
"""Monta uno Short verticale da un file jobs/*.json (gira su GitHub Actions).
Voce: edge-tts. Foto: Wikimedia Commons (campo "file" o ricerca "q"). Montaggio: ffmpeg."""
import asyncio, json, os, subprocess, sys, textwrap, urllib.parse, urllib.request
from PIL import Image, ImageDraw, ImageFont, ImageFilter

W, H = 1080, 1920
UA = {"User-Agent": "MassiAI-Studio/1.0 (https://massimoganz-commits.github.io/massi-ai/)"}
VOCI = {"Ottavio": ("it-IT-DiegoNeural", "-6%", "-4Hz"), "Peppino": ("it-IT-GiuseppeMultilingualNeural", "+4%", "+6Hz"),
        "default": ("it-IT-IsabellaNeural", "+0%", "+0Hz")}
USATE = set()
FONT = "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"


def get(url):
    return urllib.request.urlopen(urllib.request.Request(url, headers=UA), timeout=40).read()


def commons(s, out):
    f = s.get("file")
    prove = [s["q"], " ".join(s["q"].split()[:2]), s["q"].split()[0]] if not f else []
    for qq in prove:
        if f: break
        q = urllib.parse.quote(qq)
        j = {}
        for k in range(3):
            try:
                j = json.loads(get(f"https://commons.wikimedia.org/w/api.php?action=query&format=json&generator=search&gsrnamespace=6&gsrlimit=20&gsrsearch={q}&prop=imageinfo&iiprop=url|size|mime"))
                if j.get("query"): break
                print("commons vuoto:", qq, str(j)[:200])
            except Exception as e:
                print("commons errore:", qq, e)
            import time; time.sleep(3 + k * 4)
        pages = sorted(j.get("query", {}).get("pages", {}).values(), key=lambda p: p.get("index", 99))
        for p in pages:
            ii = (p.get("imageinfo") or [{}])[0]
            if ii.get("mime") in ("image/jpeg", "image/png") and ii.get("width", 0) >= 800 and p["title"].removeprefix("File:") not in USATE:
                f = p["title"].removeprefix("File:"); break
    if not f:
        print("nessuna foto per", s["q"], "- uso uno sfondo")
        Image.new("RGB", (1400, 2400), (30, 40, 90)).save(out); return "(sfondo)"
    USATE.add(f)
    t = urllib.parse.quote(f.replace(" ", "_"))
    data = get(f"https://commons.wikimedia.org/w/index.php?title=Special:Redirect/file/{t}&width=1400")
    open(out, "wb").write(data)
    return f


def cover(img):
    img = img.convert("RGB"); r = max(W * 1.15 / img.width, H * 1.15 / img.height)
    img = img.resize((int(img.width * r), int(img.height * r)), Image.LANCZOS)
    x, y = (img.width - int(W * 1.15)) // 2, (img.height - int(H * 1.15)) // 2
    return img.crop((x, y, x + int(W * 1.15), y + int(H * 1.15)))


def didascalia(testo, chi, accent, out):
    im = Image.new("RGBA", (W, H), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    f = ImageFont.truetype(FONT, 58); fc = ImageFont.truetype(FONT, 44)
    righe = textwrap.wrap(testo, 26)
    lh = 74; h = lh * len(righe) + 60; y0 = H - 430 - h
    d.rounded_rectangle((60, y0, W - 60, y0 + h), 36, fill=(10, 14, 40, 200))
    for i, r in enumerate(righe):
        tw = d.textlength(r, font=f); d.text(((W - tw) / 2, y0 + 30 + i * lh), r, font=f, fill="white")
    if chi:
        tw = d.textlength(chi, font=fc) + 50
        d.rounded_rectangle((90, y0 - 70, 90 + tw, y0 - 6), 26, fill=accent)
        d.text((115, y0 - 64), chi, font=fc, fill=(10, 14, 40))
    im.save(out)


async def voce(testo, chi, out):
    import edge_tts
    v, rate, pitch = VOCI.get(chi or "default", VOCI["default"])
    try:
        await edge_tts.Communicate(testo, v, rate=rate, pitch=pitch).save(out)
    except Exception:
        await edge_tts.Communicate(testo, "it-IT-DiegoNeural", rate=rate, pitch=pitch).save(out)


def durata(f):
    return float(subprocess.check_output(["ffprobe", "-v", "error", "-show_entries", "format=duration", "-of", "csv=p=0", f]).strip())


def main(job):
    j = json.load(open(job)); nome = j["file"]; acc = j.get("accent", "#f7e463")
    tmp = f"/tmp/{nome}"; os.makedirs(tmp, exist_ok=True); os.makedirs("out", exist_ok=True)
    parti, crediti = [], []
    for i, s in enumerate(j["scenes"]):
        foto = f"{tmp}/f{i}.jpg"; crediti.append(commons(s, foto))
        cover(Image.open(foto)).save(f"{tmp}/b{i}.jpg", quality=92)
        didascalia(s["say"], s.get("speaker"), acc, f"{tmp}/t{i}.png")
        asyncio.run(voce(s["say"], s.get("speaker"), f"{tmp}/v{i}.mp3"))
        dur = durata(f"{tmp}/v{i}.mp3") + 0.45; fr = int(dur * 30)
        pan = s.get("pan", 1)
        x = f"(iw-ow)/2+{pan}*(iw-ow)/2*(on/{fr})*0.6"
        vf = (f"[0:v]scale={int(W*1.15)}:{int(H*1.15)},zoompan=z='1.0+0.12*on/{fr}':x='{x}':y='(ih-oh)/2':d={fr}:s={W}x{H}:fps=30[bg];"
              f"[bg][1:v]overlay=0:0,format=yuv420p[v]")
        subprocess.check_call(["ffmpeg", "-y", "-loglevel", "error", "-loop", "1", "-i", f"{tmp}/b{i}.jpg", "-i", f"{tmp}/t{i}.png", "-i", f"{tmp}/v{i}.mp3",
                               "-filter_complex", vf, "-map", "[v]", "-map", "2:a", "-af", "apad", "-t", f"{dur:.2f}",
                               "-c:v", "libx264", "-preset", "veryfast", "-crf", "21", "-c:a", "aac", "-ar", "44100", "-ac", "2", f"{tmp}/p{i}.mp4"])
        parti.append(f"{tmp}/p{i}.mp4")
    # chiusura
    im = Image.new("RGB", (W, H), (11, 20, 51)); d = ImageDraw.Draw(im)
    f1 = ImageFont.truetype(FONT, 76); f2 = ImageFont.truetype(FONT, 50)
    for k, (t, ff, c, y) in enumerate([(j["channel"], f1, acc, 820), (j.get("outroText", ""), f2, "white", 940)]):
        tw = d.textlength(t, font=ff); d.text(((W - tw) / 2, y), t, font=ff, fill=c)
    im.save(f"{tmp}/outro.png")
    od = j.get("outro", 2.5)
    subprocess.check_call(["ffmpeg", "-y", "-loglevel", "error", "-loop", "1", "-i", f"{tmp}/outro.png", "-f", "lavfi", "-i", "anullsrc=r=44100:cl=stereo",
                           "-t", str(od), "-vf", "format=yuv420p,fps=30", "-c:v", "libx264", "-preset", "veryfast", "-c:a", "aac", "-shortest", f"{tmp}/outro.mp4"])
    parti.append(f"{tmp}/outro.mp4")
    open(f"{tmp}/lista.txt", "w").write("".join(f"file '{p}'\n" for p in parti))
    subprocess.check_call(["ffmpeg", "-y", "-loglevel", "error", "-f", "concat", "-safe", "0", "-i", f"{tmp}/lista.txt", "-c:v", "libx264", "-preset", "veryfast",
                           "-crf", "21", "-c:a", "aac", "-movflags", "+faststart", f"out/{nome}.mp4"])
    open(f"out/{nome}-crediti.txt", "w").write("Foto da Wikimedia Commons:\n" + "\n".join("- " + c for c in crediti) + "\n")
    print("FATTO", nome, round(durata(f"out/{nome}.mp4"), 1), "s")


if __name__ == "__main__":
    for a in sys.argv[1:]:
        main(a)
