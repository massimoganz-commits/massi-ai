#!/usr/bin/env python3
"""Monta uno Short verticale da un file jobs/*.json (gira su GitHub Actions).
Voce: edge-tts con i tempi di ogni parola. Foto: cartella studio/foto/ (campo "local") o Wikimedia Commons
("file" o ricerca "q"). Sottotitoli parola per parola, titolo d'apertura, effetti, dissolvenze. Montaggio: ffmpeg."""
import asyncio, json, os, subprocess, sys, textwrap, time, urllib.parse, urllib.request
from PIL import Image, ImageDraw, ImageFont, ImageFilter, ImageOps

W, H, FPS = 1080, 1920, 30
UA = {"User-Agent": "MassiAI-Studio/1.0 (https://massimoganz-commits.github.io/massi-ai/)"}
VOCI = {"Ottavio": ("it-IT-DiegoNeural", "+4%", "-6Hz"), "Peppino": ("it-IT-GiuseppeMultilingualNeural", "+10%", "+8Hz"), "Pandoro": ("it-IT-GiuseppeMultilingualNeural", "+8%", "+10Hz"),
        "Ultimo": ("it-IT-DiegoNeural", "+12%", "+14Hz"),
        "default": ("it-IT-IsabellaNeural", "+6%", "+0Hz")}
COLORI = {"Ottavio": "#8fd18a", "Peppino": "#f7a8c8", "Pandoro": "#ffb36b", "Ultimo": "#e8893a"}
USATE = set()
FB = "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"
RADICE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))


def get(url):
    return urllib.request.urlopen(urllib.request.Request(url, headers=UA), timeout=40).read()


def sh(*a):
    subprocess.check_call(["ffmpeg", "-y", "-loglevel", "error", *a])


def durata(f):
    return float(subprocess.check_output(["ffprobe", "-v", "error", "-show_entries", "format=duration", "-of", "csv=p=0", f]).strip())


def foto(s, out):
    if s.get("local"):
        p = os.path.join(RADICE, "foto", s["local"])
        Image.open(p).save(out, quality=95); return "foto di Massi"
    f = s.get("file")
    prove = [s["q"], " ".join(s["q"].split()[:2]), s["q"].split()[0]] if not f else []
    for qq in prove:
        if f: break
        j = {}
        for k in range(4):
            try:
                j = json.loads(get("https://commons.wikimedia.org/w/api.php?action=query&format=json&generator=search&gsrnamespace=6&gsrlimit=20&gsrsearch="
                                   + urllib.parse.quote(qq) + "&prop=imageinfo&iiprop=url|size|mime"))
                if j.get("query"): break
                print("commons vuoto:", qq, str(j)[:120])
            except Exception as e:
                print("commons errore:", qq, e)
            time.sleep(4 + k * 6)
        for p in sorted(j.get("query", {}).get("pages", {}).values(), key=lambda p: p.get("index", 99)):
            ii = (p.get("imageinfo") or [{}])[0]; t = p["title"].removeprefix("File:")
            if ii.get("mime") in ("image/jpeg", "image/png") and ii.get("width", 0) >= 800 and t not in USATE:
                f = t; break
    if not f:
        print("nessuna foto per", s.get("q"), "- uso la foto precedente"); 
        prev = sorted(x for x in os.listdir(os.path.dirname(out)) if x.startswith("f") and x.endswith(".jpg"))
        if prev: Image.open(os.path.join(os.path.dirname(out), prev[-1])).save(out); return "(ripetuta)"
        Image.new("RGB", (1400, 2400), (30, 40, 90)).save(out); return "(sfondo)"
    USATE.add(f)
    open(out, "wb").write(get("https://commons.wikimedia.org/w/index.php?title=Special:Redirect/file/" + urllib.parse.quote(f.replace(" ", "_")) + "&width=1600"))
    return f


def sfondo(src, out):
    """foto a tutto schermo; se è orizzontale, sotto c'è la stessa foto sfocata"""
    im = ImageOps.exif_transpose(Image.open(src)).convert("RGB")
    Wb, Hb = int(W * 1.18), int(H * 1.18)
    r = max(Wb / im.width, Hb / im.height)
    bg = im.resize((int(im.width * r), int(im.height * r)), Image.LANCZOS)
    bg = bg.crop(((bg.width - Wb) // 2, (bg.height - Hb) // 2, (bg.width - Wb) // 2 + Wb, (bg.height - Hb) // 2 + Hb))
    if im.width > im.height * 0.8:
        bg = bg.filter(ImageFilter.GaussianBlur(40)).point(lambda v: int(v * 0.55))
        r2 = Wb / im.width; fg = im.resize((Wb, int(im.height * r2)), Image.LANCZOS)
        bg.paste(fg, (0, (Hb - fg.height) // 2 - 120))
    # sfumatura in basso per leggere le scritte
    g = Image.new("L", (1, Hb)); [g.putpixel((0, y), int(max(0, (y - Hb * 0.5) / (Hb * 0.5)) * 190)) for y in range(Hb)]
    bg.paste(Image.new("RGB", (Wb, Hb), (0, 0, 0)), (0, 0), g.resize((Wb, Hb)))
    bg.save(out, quality=93)


def testo_bordo(d, xy, t, f, fill, bordo=7):
    d.text(xy, t, font=f, fill=fill, stroke_width=bordo, stroke_fill=(0, 0, 0))


def gruppi(parole, n=3):
    g, cur = [], []
    for w in parole:
        cur.append(w)
        if len(cur) == n or w["t"].rstrip().endswith((".", "?", "!", ",")):
            g.append(cur); cur = []
    if cur: g.append(cur)
    return g


def sottotitoli(parole, chi, dur, tmp, i):
    """una immagine trasparente per ogni parola detta: gruppo di 3 parole, parola attuale gialla"""
    f0 = ImageFont.truetype(FB, 86); col = COLORI.get(chi, "#f7e463")
    voci, k = [], 0
    vuota = f"{tmp}/s{i}_vuota.png"; Image.new("RGBA", (W, H), (0, 0, 0, 0)).save(vuota)
    if parole and parole[0]["a"] > 0.05: voci.append((vuota, parole[0]["a"]))
    for g in gruppi(parole):
        for wi, w in enumerate(g):
            im = Image.new("RGBA", (W, H), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
            # parole lunghe mai spezzate: se una riga non ci sta, si rimpicciolisce la scritta
            righe = textwrap.wrap(" ".join(x["t"] for x in g).upper(), 16, break_long_words=False, break_on_hyphens=False)
            largo = max(d.textlength(r, font=f0) for r in righe); f = f0 if largo <= W - 80 else ImageFont.truetype(FB, int(86 * (W - 80) / largo))
            y = 1180 - (len(righe) - 1) * 50; idx = 0
            for r in righe:
                ws = r.split(" "); tot = d.textlength(r, font=f); x = (W - tot) / 2
                for ww in ws:
                    testo_bordo(d, (x, y), ww, f, col if idx == wi else "white")
                    x += d.textlength(ww + " ", font=f); idx += 1
                y += 104
            p = f"{tmp}/s{i}_{k}.png"; im.save(p); k += 1
            fine = g[wi + 1]["a"] if wi + 1 < len(g) else (w["a"] + w["d"] + 0.25)
            voci.append((p, max(0.05, fine - w["a"])))
    usato = sum(v[1] for v in voci)
    if dur > usato: voci.append((vuota, dur - usato))
    lst = f"{tmp}/s{i}.txt"
    with open(lst, "w") as o:
        for p, dd in voci: o.write(f"file '{p}'\nduration {dd:.3f}\n")
        o.write(f"file '{voci[-1][0]}'\n")
    sh("-f", "concat", "-safe", "0", "-i", lst, "-vf", f"fps={FPS},format=rgba", "-c:v", "qtrle", "-t", f"{dur:.3f}", f"{tmp}/s{i}.mov")


def targhetta(chi, out, titolo=None, card=None, acc="#f7e463"):
    im = Image.new("RGBA", (W, H), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    if card:  # riquadro con elenco (ingredienti, costo): prima riga = titolo colorato
        f3 = ImageFont.truetype(FB, 54); f4 = ImageFont.truetype(FB, 62); righe = []
        for k, r in enumerate(card):
            for w in textwrap.wrap(r, 26 if k else 22): righe.append((k, w))
        h = 60 + len(righe) * 74; y0 = 300
        d.rounded_rectangle((60, y0, W - 60, y0 + h), 36, fill=(10, 14, 30, 215))
        y = y0 + 32
        for k, r in righe:
            d.text((105, y), r, font=f4 if k == 0 else f3, fill=acc if k == 0 else "white"); y += 74
    if chi:
        f = ImageFont.truetype(FB, 46); tw = d.textlength(chi, font=f)
        d.rounded_rectangle((60, 170, 60 + tw + 110, 250), 40, fill=COLORI.get(chi, "#f7e463"))
        d.ellipse((80, 188, 124, 232), fill=(20, 20, 30)); d.text((140, 182), chi, font=f, fill=(15, 15, 30))
    if titolo:
        f2 = ImageFont.truetype(FB, 92); y = 420
        for r in textwrap.wrap(titolo.upper(), 15):
            tw = d.textlength(r, font=f2)
            d.rounded_rectangle(((W - tw) / 2 - 30, y - 10, (W + tw) / 2 + 30, y + 112), 22, fill="#f7e463")
            d.text(((W - tw) / 2, y), r, font=f2, fill=(15, 15, 30)); y += 132
    im.save(out)


async def voce(testo, chi, out, tts=None):
    import edge_tts
    v, rate, pitch = tts if (tts and not chi) else VOCI.get(chi or "default", VOCI["default"])
    for voice in (v, "it-IT-DiegoNeural"):
        try:
            try: c = edge_tts.Communicate(testo, voice, rate=rate, pitch=pitch, boundary="WordBoundary")
            except TypeError: c = edge_tts.Communicate(testo, voice, rate=rate, pitch=pitch)
            parole = []
            with open(out, "wb") as o:
                async for ch in c.stream():
                    if ch["type"] == "audio": o.write(ch["data"])
                    elif ch["type"] == "WordBoundary":
                        parole.append({"t": ch["text"], "a": ch["offset"] / 1e7, "d": ch["duration"] / 1e7})
            if os.path.getsize(out) > 1000: return parole
        except Exception as e:
            print("voce errore", voice, e)
    raise SystemExit("voce non riuscita")


def sveglia(out):
    sh("-f", "lavfi", "-i", "aevalsrc='0.35*sin(2*PI*1760*t)*lt(mod(t\\,0.24)\\,0.12)*lt(mod(t\\,1)\\,0.6)':s=44100:d=1.6", "-ac", "2", out)


def main(job):
    j = json.load(open(job)); nome = j["file"]; acc = j.get("accent", "#f7e463")
    tmp = f"/tmp/{nome}"; os.makedirs(tmp, exist_ok=True); os.makedirs("out", exist_ok=True)
    parti, crediti = [], []
    for i, s in enumerate(j["scenes"]):
        chi = s.get("speaker")
        crediti.append(foto(s, f"{tmp}/f{i}.jpg")); sfondo(f"{tmp}/f{i}.jpg", f"{tmp}/b{i}.jpg")
        parole = asyncio.run(voce(s["say"], chi, f"{tmp}/v{i}.mp3", j.get("tts")))
        audio = f"{tmp}/v{i}.mp3"; ritardo = 0.0
        if s.get("sfx") == "sveglia":
            sveglia(f"{tmp}/sv.wav"); ritardo = 1.6
            sh("-i", f"{tmp}/sv.wav", "-i", audio, "-filter_complex", "[0:a][1:a]concat=n=2:v=0:a=1", "-ar", "44100", f"{tmp}/va{i}.wav"); audio = f"{tmp}/va{i}.wav"
            for w in parole: w["a"] += ritardo
        dur = durata(audio) + 0.35; fr = int(dur * FPS)
        sottotitoli(parole, chi, dur, tmp, i)
        targhetta(chi, f"{tmp}/n{i}.png", j.get("hook") if i == 0 else None, s.get("card"), acc)
        pan = s.get("pan", 1)
        z = "1.0+0.10*on/%d" % fr if i % 2 == 0 else "1.10-0.10*on/%d" % fr
        x = f"(iw-iw/zoom)/2+{pan}*(iw-iw/zoom)/2*(on/{fr})*0.7"
        vf = (f"[0:v]zoompan=z='{z}':x='{x}':y='(ih-ih/zoom)/2':d={fr}:s={W}x{H}:fps={FPS}[bg];"
              f"[bg][1:v]overlay=0:0:enable='{'lt(t,2.6)' if i == 0 and j.get('hook') else '1'}'[a];"
              + (f"[a][4:v]overlay=0:0:enable='gte(t,2.6)'[a2];[a2]" if i == 0 and j.get("hook") else "[a]")
              + f"[2:v]overlay=0:0,fade=in:0:5,fade=out:{fr-5}:5,format=yuv420p[v]")
        inp = ["-loop", "1", "-i", f"{tmp}/b{i}.jpg", "-loop", "1", "-i", f"{tmp}/n{i}.png", "-i", f"{tmp}/s{i}.mov", "-i", audio]
        if i == 0 and j.get("hook"):
            targhetta(chi, f"{tmp}/n0b.png"); inp += ["-loop", "1", "-i", f"{tmp}/n0b.png"]
        sh(*inp, "-filter_complex", vf, "-map", "[v]", "-map", "3:a", "-af", f"apad,afade=in:d=0.08,afade=out:st={dur-0.15:.2f}:d=0.15",
           "-t", f"{dur:.2f}", "-c:v", "libx264", "-preset", "veryfast", "-crf", "20", "-c:a", "aac", "-ar", "44100", "-ac", "2", f"{tmp}/p{i}.mp4")
        parti.append(f"{tmp}/p{i}.mp4")
    # chiusura
    im = Image.new("RGB", (W, H), (11, 20, 51)); d = ImageDraw.Draw(im)
    f1 = ImageFont.truetype(FB, 84); f2 = ImageFont.truetype(FB, 52)
    tw = d.textlength(j["channel"], font=f1); d.text(((W - tw) / 2, 760), j["channel"], font=f1, fill=acc)
    righe = []
    for par in j.get("outroText", "").split("\n"):
        cur = ""
        for w in par.split():
            prova = (cur + " " + w).strip()
            if d.textlength(prova, font=f2) > W - 140 and cur: righe.append(cur); cur = w
            else: cur = prova
        if cur: righe.append(cur)
    for k, t in enumerate(righe):
        tw = d.textlength(t, font=f2); d.text(((W - tw) / 2, 900 + k * 70), t, font=f2, fill="white")
    im.save(f"{tmp}/outro.png"); od = j.get("outro", 2.5)
    sh("-loop", "1", "-i", f"{tmp}/outro.png", "-f", "lavfi", "-i", "anullsrc=r=44100:cl=stereo", "-t", str(od),
       "-vf", f"fps={FPS},fade=in:0:8,format=yuv420p", "-c:v", "libx264", "-preset", "veryfast", "-c:a", "aac", "-shortest", f"{tmp}/outro.mp4")
    parti.append(f"{tmp}/outro.mp4")
    open(f"{tmp}/lista.txt", "w").write("".join(f"file '{p}'\n" for p in parti))
    sh("-f", "concat", "-safe", "0", "-i", f"{tmp}/lista.txt", "-c:v", "libx264", "-preset", "veryfast", "-crf", "20",
       "-c:a", "aac", "-af", "loudnorm=I=-14:TP=-1.5", "-ar", "44100", "-movflags", "+faststart", f"out/{nome}.mp4")
    open(f"out/{nome}-crediti.txt", "w").write("Foto:\n" + "\n".join("- " + c for c in crediti) + "\n")
    print("FATTO", nome, round(durata(f"out/{nome}.mp4"), 1), "s")


def cerca(lista):
    """per ogni riga del file: cerca foto su Commons e fa un provino numerato (out/NOME-N.jpg + out/NOME.txt)"""
    os.makedirs("out", exist_ok=True); nome = os.path.basename(lista).split(".")[0]; testo = []
    for n, q in enumerate(l.strip() for l in open(lista) if l.strip() and not l.startswith("#")):
        try:
            if q.startswith("Category:"):  # elenco categoria: non usa la ricerca (a volte "too busy")
                j = json.loads(get("https://commons.wikimedia.org/w/api.php?action=query&format=json&generator=categorymembers&gcmtype=file&gcmlimit=30&gcmtitle="
                                   + urllib.parse.quote(q) + "&prop=imageinfo&iiprop=url|size|mime&iiurlwidth=300"))
            else:
                j = json.loads(get("https://commons.wikimedia.org/w/api.php?action=query&format=json&generator=search&gsrnamespace=6&gsrlimit=12&gsrsearch="
                               + urllib.parse.quote(q) + "&prop=imageinfo&iiprop=url|size|mime&iiurlwidth=300"))
        except Exception as e:
            testo.append(f"## {n} {q}: errore {e}"); continue
        if not j.get("query") and not q.startswith("Category:"):
            print("commons vuoto:", q, str(j)[:300]); time.sleep(8)
            try: j = json.loads(get("https://commons.wikimedia.org/w/api.php?action=query&format=json&generator=search&gsrnamespace=6&gsrlimit=12&gsrsearch="
                               + urllib.parse.quote(q) + "&prop=imageinfo&iiprop=url|size|mime&iiurlwidth=300"))
            except Exception as e: print("errore", e)
        pp = [p for p in sorted(j.get("query", {}).get("pages", {}).values(), key=lambda p: p.get("index", 99))
              if (p.get("imageinfo") or [{}])[0].get("mime") in ("image/jpeg", "image/png") and p["imageinfo"][0].get("width", 0) >= 800][:8]
        testo.append(f"## {n} {q}"); sheet = Image.new("RGB", (4 * 300, 2 * 340), "white"); d = ImageDraw.Draw(sheet)
        for k, p in enumerate(pp):
            t = p["title"].removeprefix("File:"); testo.append(f"{k}: {t}")
            try:
                a = Image.open(__import__("io").BytesIO(get(p["imageinfo"][0]["thumburl"]))).convert("RGB"); a.thumbnail((300, 300))
                sheet.paste(a, ((k % 4) * 300, (k // 4) * 340)); d.text(((k % 4) * 300 + 5, (k // 4) * 340 + 305), f"{k} {t[:40]}", fill="red")
            except Exception as e: print("thumb", t, e)
            time.sleep(0.5)
        sheet.save(f"out/{nome}-{n}.jpg", quality=80); time.sleep(1)
    open(f"out/{nome}.txt", "w").write("\n".join(testo) + "\n"); print("CERCA FATTO", nome)


def voci(lista):
    """solo le voci, per i video montati a mano: out/NOME-N.mp3 e out/NOME-N.json con i tempi delle parole"""
    os.makedirs("out", exist_ok=True); nome = os.path.basename(lista).split(".")[0]
    for n, (chi, t) in enumerate(json.load(open(lista))):
        json.dump(asyncio.run(voce(t, chi, f"out/{nome}-{n}.mp3")), open(f"out/{nome}-{n}.json", "w"), ensure_ascii=False)


if __name__ == "__main__":
    for a in sys.argv[1:]:
        cerca(a) if a.endswith(".cerca") else voci(a) if a.endswith(".voci") else main(a)
