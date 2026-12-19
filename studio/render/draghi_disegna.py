#!/usr/bin/env python3
"""Disegna le immagini originali del canale "Il Signore dei Draghi" (niente foto altrui).
Uso: python3 draghi_disegna.py  -> studio/foto/draghi/*.jpg + profilo.png + copertina.png"""
import math, os, random
from PIL import Image, ImageDraw, ImageFilter, ImageChops, ImageFont

RAD = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(RAD, "foto", "draghi")
os.makedirs(OUT, exist_ok=True)
FB = "/usr/share/fonts/truetype/dejavu/DejaVuSerif-Bold.ttf"


def hexc(h): h = h.lstrip("#"); return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def mix(a, b, t): return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))


def cielo(w, h, alto, basso, medio=None):
    im = Image.new("RGB", (w, h)); d = ImageDraw.Draw(im)
    for y in range(h):
        t = y / h
        if medio:
            c = mix(alto, medio, t * 2) if t < .5 else mix(medio, basso, (t - .5) * 2)
        else:
            c = mix(alto, basso, t)
        d.line([(0, y), (w, y)], fill=c)
    return im


def bagliore(im, xy, r, col, forza=1.0):
    g = Image.new("RGB", im.size, (0, 0, 0)); d = ImageDraw.Draw(g)
    for k in range(12, 0, -1):
        rr = r * k / 4; c = tuple(int(v * forza * (13 - k) / 12 * .35) for v in col)
        d.ellipse([xy[0] - rr, xy[1] - rr, xy[0] + rr, xy[1] + rr], fill=c)
    g = g.filter(ImageFilter.GaussianBlur(r / 2))
    return ImageChops.add(im, g)


def stelle(im, n, rnd, fino=0.6):
    d = ImageDraw.Draw(im); w, h = im.size
    for _ in range(n):
        x, y = rnd.random() * w, rnd.random() * h * fino; s = rnd.choice([1, 1, 1, 2, 2, 3])
        b = rnd.randint(150, 255); d.ellipse([x, y, x + s, y + s], fill=(b, b, min(255, b + 20)))


def luna(im, xy, r, col=(255, 244, 214)):
    im = bagliore(im, xy, r * 1.4, col, .9)
    d = ImageDraw.Draw(im); d.ellipse([xy[0] - r, xy[1] - r, xy[0] + r, xy[1] + r], fill=col)
    for k in range(5):
        a = k * 1.3; cx = xy[0] + math.cos(a) * r * .45; cy = xy[1] + math.sin(a) * r * .4; rr = r * (.08 + .04 * (k % 3))
        d.ellipse([cx - rr, cy - rr, cx + rr, cy + rr], fill=mix(col, (200, 190, 170), .5))
    return im


def montagne(im, base, alt, col, rnd, punte=7, nebbia=None):
    w, h = im.size; d = ImageDraw.Draw(im)
    pts = [(0, h)]; x = -50
    while x < w + 100:
        pts.append((x, base - rnd.uniform(.3, 1) * alt)); x += rnd.uniform(w / punte * .5, w / punte * 1.2)
        pts.append((x, base - rnd.uniform(0, .25) * alt)); x += rnd.uniform(w / punte * .3, w / punte * .7)
    pts.append((w + 100, h)); d.polygon(pts, fill=col)
    if nebbia:
        n = Image.new("L", im.size, 0); dn = ImageDraw.Draw(n)
        dn.rectangle([0, base - alt * .15, w, base + alt * .4], fill=110)
        n = n.filter(ImageFilter.GaussianBlur(alt * .25))
        im.paste(Image.new("RGB", im.size, nebbia), (0, 0), n)
    return im


def bez(p0, p1, p2, p3, n=40):
    out = []
    for i in range(n + 1):
        t = i / n; u = 1 - t
        out.append((u ** 3 * p0[0] + 3 * u * u * t * p1[0] + 3 * u * t * t * p2[0] + t ** 3 * p3[0],
                    u ** 3 * p0[1] + 3 * u * u * t * p1[1] + 3 * u * t * t * p2[1] + t ** 3 * p3[1]))
    return out


def drago(im, cx, cy, s, col, flip=False, ali=1.0, fuoco=None, occhio=(255, 190, 60)):
    """Sagoma di drago in volo, centrata in (cx,cy), grandezza s (pixel per unità)."""
    d = ImageDraw.Draw(im)
    f = -1 if flip else 1
    P = lambda x, y: (cx + f * x * s, cy + y * s)
    # coda
    coda = bez((-.2, .1), (-1.0, .5), (-1.6, -.2), (-2.3, .25), 30)
    for i, (x, y) in enumerate(coda):
        r = .14 * (1 - i / len(coda)) + .02
        d.ellipse([P(x, y)[0] - r * s, P(x, y)[1] - r * s, P(x, y)[0] + r * s, P(x, y)[1] + r * s], fill=col)
    x, y = coda[-1]; d.polygon([P(x, y - .12), P(x - .3, y), P(x, y + .12)], fill=col)
    # corpo
    corpo = bez((-.3, .1), (.2, -.1), (.6, -.05), (.9, -.35), 30)
    for i, (x, y) in enumerate(corpo):
        r = .22 - .1 * (i / len(corpo))
        d.ellipse([P(x, y)[0] - r * s, P(x, y)[1] - r * s, P(x, y)[0] + r * s, P(x, y)[1] + r * s], fill=col)
    # testa
    d.polygon([P(.85, -.48), P(1.35, -.42), P(1.45, -.33), P(1.1, -.22), P(.85, -.22)], fill=col)
    d.polygon([P(.9, -.46), P(.7, -.72), P(1.0, -.5)], fill=col)
    d.polygon([P(1.0, -.47), P(.88, -.78), P(1.1, -.48)], fill=col)
    ex, ey = P(1.12, -.39); r = .035 * s
    d.ellipse([ex - r, ey - r, ex + r, ey + r], fill=occhio)
    # zampe
    for zx in (-.05, .45):
        d.line([P(zx, .1), P(zx + .1, .35), P(zx + .25, .4)], fill=col, width=max(2, int(.07 * s)))
    # ali (due, con membrana a festoni)
    for k, (ox, alt, sc) in enumerate([(.15, -1, 1.0), (.35, -1, .8)]):
        a = ali * sc
        spalla = P(ox, -.1)
        dita = [P(ox - .9 * a, -1.6 * a), P(ox - .2 * a, -1.9 * a), P(ox + .5 * a, -1.7 * a), P(ox + 1.0 * a, -1.2 * a)]
        bordo = [spalla]
        prev = P(ox - .5, .05)
        punti = [prev] + dita[::-1]
        pol = [spalla, dita[3]]
        for i in range(3, 0, -1):
            a1, a2 = dita[i], dita[i - 1]
            mx, my = (a1[0] + a2[0]) / 2, (a1[1] + a2[1]) / 2
            pol += [((a1[0] + mx * 2) / 3, (a1[1] + my * 2) / 3 + .25 * s * sc), a2]
        pol += [P(ox - .6, .05)]
        tinta = col if k == 0 else mix(col, (0, 0, 0), .25)
        d.polygon(pol, fill=tinta)
        for dt in dita:
            d.line([spalla, dt], fill=mix(tinta, (0, 0, 0), .4), width=max(2, int(.025 * s)))
    if fuoco:
        bx, by = P(1.45, -.35)
        for i in range(60):
            t = i / 60; x = bx + f * t * 3.2 * s; y = by + math.sin(t * 9) * .05 * s + t * .5 * s
            r = (.05 + t * .35) * s
            im = bagliore(im, (x, y), r * .6, fuoco, .25)
        d = ImageDraw.Draw(im)
    return im


def castello(im, x, base, s, col, luci=None):
    d = ImageDraw.Draw(im)
    torri = [(-1.2, 2.2, .35), (-.5, 3.2, .45), (.3, 2.6, .4), (1.0, 1.8, .3)]
    d.rectangle([x - 1.3 * s, base - 1.3 * s, x + 1.2 * s, base + 2 * s], fill=col)
    for tx, th, tw in torri:
        d.rectangle([x + (tx - tw / 2) * s, base - th * s, x + (tx + tw / 2) * s, base + 2 * s], fill=col)
        d.polygon([(x + (tx - tw * .7) * s, base - th * s), (x + tx * s, base - (th + .9) * s), (x + (tx + tw * .7) * s, base - th * s)], fill=col)
        if luci:
            for k in range(2):
                wy = base - th * s * (.4 + .25 * k)
                d.rectangle([x + (tx - .04) * s, wy, x + (tx + .04) * s, wy + .12 * s], fill=luci)
    return im


def persona(im, x, base, s, col, bastone=False, mantello=True, bimba=False):
    d = ImageDraw.Draw(im)
    h = 1.0 if not bimba else .7
    d.ellipse([x - .12 * s, base - (h + .25) * s, x + .12 * s, base - (h + .01) * s], fill=col)
    d.polygon([(x - .15 * s, base - h * s), (x + .15 * s, base - h * s), (x + (.32 if mantello else .2) * s, base), (x - (.32 if mantello else .2) * s, base)], fill=col)
    if bimba:
        d.polygon([(x - .12 * s, base - (h + .2) * s), (x - .25 * s, base - (h - .2) * s), (x - .08 * s, base - (h + .02) * s)], fill=col)
    if bastone:
        d.line([(x + .3 * s, base), (x + .45 * s, base - 1.6 * s)], fill=col, width=max(3, int(.05 * s)))
        im = bagliore(im, (x + .45 * s, base - 1.62 * s), .12 * s, bastone, 1.0)
    return im


def braci(im, n, rnd, col=(255, 150, 60)):
    d = ImageDraw.Draw(im); w, h = im.size
    for _ in range(n):
        x, y = rnd.random() * w, rnd.random() * h; r = rnd.uniform(1.5, 5)
        d.ellipse([x - r, y - r, x + r, y + r], fill=mix(col, (255, 240, 200), rnd.random() * .5))
    return im


def neve(im, n, rnd):
    d = ImageDraw.Draw(im); w, h = im.size
    for _ in range(n):
        x, y = rnd.random() * w, rnd.random() * h; r = rnd.uniform(1.5, 4.5)
        d.ellipse([x - r, y - r, x + r, y + r], fill=(235, 240, 255))
    return im


def uovo(im, x, y, s, col, vena):
    im = bagliore(im, (x, y), s * .9, vena, .9)
    d = ImageDraw.Draw(im)
    d.ellipse([x - .55 * s, y - .8 * s, x + .55 * s, y + .65 * s], fill=col)
    for k in range(6):
        a = k / 6 * math.pi * 2
        d.arc([x - .5 * s + k * 4, y - .7 * s, x + .4 * s, y + .55 * s], 200 + k * 25, 250 + k * 25, fill=vena, width=4)
    return im


def lanterne(im, n, rnd, base):
    w, h = im.size
    for _ in range(n):
        x, y = rnd.random() * w, base - rnd.random() * h * .35
        im = bagliore(im, (x, y), rnd.uniform(8, 16), (255, 180, 80), .9)
        d = ImageDraw.Draw(im); d.rectangle([x - 6, y - 8, x + 6, y + 8], fill=(255, 210, 120))
    return im


def finitura(im):
    w, h = im.size
    v = Image.new("L", (w, h), 0); d = ImageDraw.Draw(v)
    d.ellipse([-w * .3, -h * .15, w * 1.3, h * 1.15], fill=255)
    v = v.filter(ImageFilter.GaussianBlur(w * .15))
    scuro = Image.new("RGB", (w, h), (0, 0, 0))
    return Image.composite(im, scuro, v)


W, H = 1080, 1920


def scena(nome, seme, fn):
    rnd = random.Random(seme)
    im = fn(rnd)
    finitura(im).convert("RGB").save(os.path.join(OUT, nome + ".jpg"), quality=92)


NOTTE = (hexc("#070b1e"), hexc("#2a1840"), hexc("#13193a"))
TRAMONTO = (hexc("#1b1035"), hexc("#ff8a3d"), hexc("#a23b4a"))
NEVE = (hexc("#0d1a33"), hexc("#7f9cc7"), hexc("#3b5683"))
ORO = (hexc("#120805"), hexc("#4a2a0c"), hexc("#2a1608"))


def s_notte_drago(rnd, flip=False, fuoco=None, col="#0a0a14"):
    im = cielo(W, H, NOTTE[0], NOTTE[1], NOTTE[2]); stelle(im, 300, rnd)
    im = luna(im, (W * .7, H * .2), 120)
    im = montagne(im, H * .72, 500, hexc("#1a1530"), rnd, 5, hexc("#3a3460"))
    im = montagne(im, H * .85, 380, hexc("#0c0a18"), rnd, 6)
    im = drago(im, W * .45, H * .42, 210, hexc(col), flip, 1.0, fuoco)
    return braci(im, 40, rnd) if fuoco else im


def s_tramonto(rnd, piccolo=False, flip=False):
    im = cielo(W, H, TRAMONTO[0], TRAMONTO[1], TRAMONTO[2])
    im = bagliore(im, (W * .5, H * .58), 260, (255, 170, 80), 1.2)
    im = montagne(im, H * .7, 420, hexc("#4a1f33"), rnd, 5, hexc("#a35a5a"))
    im = montagne(im, H * .86, 300, hexc("#1c0d18"), rnd, 7)
    im = drago(im, W * .5, H * .4, 120 if piccolo else 230, hexc("#1a0c14"), flip, 1.0)
    return im


def s_villaggio(rnd, drago_su=True, piccolo=True):
    im = cielo(W, H, NOTTE[0], NOTTE[1], NOTTE[2]); stelle(im, 220, rnd)
    im = montagne(im, H * .66, 380, hexc("#1d1836"), rnd, 4, hexc("#2f2b52"))
    d = ImageDraw.Draw(im)
    for i in range(9):
        x = i * W / 8 - 40 + rnd.randint(-20, 20); b = H * .82; w = rnd.randint(110, 170); hh = rnd.randint(110, 180)
        d.rectangle([x, b - hh, x + w, b + 400], fill=hexc("#0b0912"))
        d.polygon([(x - 20, b - hh), (x + w / 2, b - hh - 90), (x + w + 20, b - hh)], fill=hexc("#0b0912"))
        im = bagliore(im, (x + w / 2, b - hh * .5), 26, (255, 170, 70), .9); d = ImageDraw.Draw(im)
        d.rectangle([x + w / 2 - 16, b - hh * .6, x + w / 2 + 16, b - hh * .4], fill=hexc("#ffcf7a"))
    im = lanterne(im, 14, rnd, H * .6)
    if drago_su:
        im = drago(im, W * .5, H * .32, 110 if piccolo else 200, hexc("#0a0a14"), False, 1.0)
    return im


def s_grotta_oro(rnd, drago_dorme=True):
    im = cielo(W, H, ORO[0], ORO[1], ORO[2])
    d = ImageDraw.Draw(im)
    for i in range(900):
        x = rnd.gauss(W / 2, W * .35); y = H * .72 + abs(rnd.gauss(0, 160)) - 80 * math.cos((x - W / 2) / W * 3)
        r = rnd.uniform(6, 16); d.ellipse([x - r, y - r * .6, x + r, y + r * .6], fill=mix(hexc("#b8860b"), hexc("#ffe28a"), rnd.random()))
    im = bagliore(im, (W * .5, H * .7), 300, (255, 190, 80), 1.0)
    if drago_dorme:
        d = ImageDraw.Draw(im); c = hexc("#2a120a")
        for i, (x, y) in enumerate(bez((W * .15, H * .66), (W * .3, H * .5), (W * .75, H * .5), (W * .85, H * .64), 60)):
            r = 70 - 30 * abs(i - 30) / 30
            d.ellipse([x - r, y - r * .8, x + r, y + r * .8], fill=c)
        d.polygon([(W * .78, H * .62), (W * .98, H * .64), (W * .8, H * .7)], fill=c)
        im = bagliore(im, (W * .86, H * .645), 10, (255, 120, 40), .6)
    d = ImageDraw.Draw(im)
    for i in range(14):
        x = i * W / 13; hh = rnd.randint(150, 420)
        d.polygon([(x - 60, 0), (x + 60, 0), (x, hh)], fill=hexc("#0a0503"))
    return im


def s_neve(rnd, bimba=True, uovo_c=True, drago_c=False):
    im = cielo(W, H, NEVE[0], NEVE[1], NEVE[2]); stelle(im, 120, rnd, .4)
    im = montagne(im, H * .66, 460, hexc("#c9d6ee"), rnd, 4, hexc("#e4ecfa"))
    d = ImageDraw.Draw(im); d.rectangle([0, H * .78, W, H], fill=hexc("#e9eef8"))
    im = montagne(im, H * .8, 120, hexc("#dfe7f5"), rnd, 8)
    if uovo_c:
        im = uovo(im, W * .58, H * .8, 95, hexc("#3a5a8a"), (120, 220, 255))
    if bimba:
        im = persona(im, W * .36, H * .86, 300, hexc("#1a2238"), False, True, True)
    if drago_c:
        im = drago(im, W * .62, H * .78, 70, hexc("#3a5a8a"), True, .7, None, (120, 220, 255))
    return neve(im, 260, rnd)


def s_mago(rnd, draghi=3, castello_c=True):
    im = cielo(W, H, NOTTE[0], hexc("#5b2a5e"), hexc("#26163e")); stelle(im, 260, rnd)
    im = luna(im, (W * .3, H * .17), 90, (230, 235, 255))
    im = montagne(im, H * .72, 420, hexc("#20163a"), rnd, 5, hexc("#3d2c66"))
    if castello_c:
        im = castello(im, W * .72, H * .66, 85, hexc("#0e0a1c"), hexc("#ffcc66"))
    d = ImageDraw.Draw(im); d.rectangle([0, H * .84, W, H], fill=hexc("#07050e"))
    im = montagne(im, H * .86, 160, hexc("#07050e"), rnd, 6)
    pos = [(W * .25, H * .34, 95, False), (W * .7, H * .28, 70, True), (W * .5, H * .46, 130, False)][:draghi]
    for x, y, s, fl in pos:
        im = drago(im, x, y, s, hexc("#0b0814"), fl, 1.0, None, (140, 220, 255))
    im = persona(im, W * .45, H * .86, 330, hexc("#05030a"), (140, 220, 255))
    return im


def s_uovo_vicino(rnd, crepa=False):
    im = cielo(W, H, hexc("#0a0d1a"), hexc("#1d2747"), hexc("#141a30"))
    im = bagliore(im, (W * .5, H * .7), 220, (255, 150, 60), 1.0)
    d = ImageDraw.Draw(im)
    for i in range(10):
        x = W * .5 + (i - 5) * 60; d.line([(x, H * .9), (W * .5 + (i - 5) * 20, H * .78)], fill=hexc("#3a1a0a"), width=16)
    im = uovo(im, W * .5, H * .58, 230, hexc("#3a5a8a"), (120, 220, 255))
    if crepa:
        d = ImageDraw.Draw(im)
        d.line([(W * .42, H * .52), (W * .47, H * .56), (W * .44, H * .6), (W * .52, H * .63), (W * .5, H * .67)], fill=(220, 255, 255), width=8)
        im = bagliore(im, (W * .47, H * .59), 40, (180, 255, 255), 1.0)
    return braci(im, 50, rnd)


# --- scene dei 4 Short ---
SCENE = {
    # 1: Il drago che aveva paura del buio
    "d1-01": (11, lambda r: s_villaggio(r, True, True)),
    "d1-02": (12, lambda r: s_notte_drago(r, False, None, "#101020")),
    "d1-03": (13, lambda r: s_tramonto(r, True, True)),
    "d1-04": (14, lambda r: s_villaggio(r, False)),
    "d1-05": (15, lambda r: s_notte_drago(r, True, (255, 150, 50))),
    "d1-06": (16, lambda r: s_villaggio(r, True, False)),
    # 2: Perché i draghi dormono sull'oro (leggenda)
    "d2-01": (21, lambda r: s_grotta_oro(r, True)),
    "d2-02": (22, lambda r: s_notte_drago(r, False, (255, 120, 40), "#140808")),
    "d2-03": (23, lambda r: s_grotta_oro(r, False)),
    "d2-04": (24, lambda r: s_neve(r, False, False, False)),
    "d2-05": (25, lambda r: s_grotta_oro(r, True)),
    "d2-06": (26, lambda r: s_tramonto(r, False, False)),
    # 3: La bambina e l'uovo nella neve
    "d3-01": (31, lambda r: s_neve(r, True, True)),
    "d3-02": (32, lambda r: s_uovo_vicino(r, False)),
    "d3-03": (33, lambda r: s_villaggio(r, False)),
    "d3-04": (34, lambda r: s_uovo_vicino(r, True)),
    "d3-05": (35, lambda r: s_neve(r, True, False, True)),
    "d3-06": (36, lambda r: s_tramonto(r, False, True)),
    # 4: Il Signore dei Draghi
    "d4-01": (41, lambda r: s_mago(r, 3)),
    "d4-02": (42, lambda r: s_notte_drago(r, False, (255, 120, 40), "#0a0a14")),
    "d4-03": (43, lambda r: s_mago(r, 1, False)),
    "d4-04": (44, lambda r: s_tramonto(r, False, False)),
    "d4-05": (45, lambda r: s_mago(r, 2)),
    "d4-06": (46, lambda r: s_mago(r, 3, True)),
}


def profilo():
    rnd = random.Random(7); s = 800
    im = cielo(s, s, hexc("#0a0716"), hexc("#3a1236"), hexc("#20103a")); stelle(im, 80, rnd)
    im = luna(im, (s * .5, s * .45), 200, (255, 214, 150))
    im = drago(im, s * .42, s * .55, 150, hexc("#0a0510"), False, 1.0, None, (255, 120, 40))
    d = ImageDraw.Draw(im)
    for r in range(6):
        d.ellipse([12 + r, 12 + r, s - 12 - r, s - 12 - r], outline=hexc("#d4a84a"))
    im.save(os.path.join(OUT, "profilo.png"))


def copertina():
    rnd = random.Random(9); w, h = 2560, 1440
    im = cielo(w, h, hexc("#090b1e"), hexc("#ff8a3d"), hexc("#5a2147")); stelle(im, 300, rnd, .4)
    im = bagliore(im, (w * .5, h * .62), 380, (255, 170, 80), 1.0)
    im = montagne(im, h * .74, 420, hexc("#3a1a33"), rnd, 9, hexc("#8a4a5a"))
    im = castello(im, w * .82, h * .62, 70, hexc("#140a18"), hexc("#ffcc66"))
    im = montagne(im, h * .88, 260, hexc("#140a14"), rnd, 12)
    im = drago(im, w * .25, h * .42, 170, hexc("#120810"), False, 1.0, (255, 140, 50))
    im = drago(im, w * .66, h * .3, 80, hexc("#1a0c16"), True, 1.0)
    d = ImageDraw.Draw(im)
    f = ImageFont.truetype(FB, 150); t = "IL SIGNORE DEI DRAGHI"
    tw = d.textlength(t, font=f); x = (w - tw) / 2; y = h * .40
    for o in range(8, 0, -2):
        d.text((x, y), t, font=f, fill=(0, 0, 0), stroke_width=o, stroke_fill=(20, 8, 4))
    d.text((x, y), t, font=f, fill=hexc("#ffd27a"))
    f2 = ImageFont.truetype(FB, 60); t2 = "Leggende e storie di draghi"
    tw = d.textlength(t2, font=f2); d.text(((w - tw) / 2, y + 190), t2, font=f2, fill=hexc("#f4e6c8"), stroke_width=3, stroke_fill=(0, 0, 0))
    im.save(os.path.join(OUT, "copertina.png"))


if __name__ == "__main__":
    for nome, (seme, fn) in SCENE.items():
        scena(nome, seme, fn)
    profilo(); copertina()
    print("fatto:", len(SCENE), "scene + profilo + copertina in", OUT)
