"""Testa a molla nel browser (cartella testa/): stessa pagina dell'APK, con i cambi letti da app/build.gradle.kts, così non si sbaglia. Le voci restano dove sono. Uso: python3 native/testa/web.py"""
import re, os, shutil, json, hashlib
R = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..'); M, Q, D = f'{R}/molla', f'{R}/native/testa/pagina', f'{R}/testa'
shutil.rmtree(D, ignore_errors=True); shutil.copytree(M, D, ignore=shutil.ignore_patterns('voce', 'viso')); shutil.copytree(Q, D, dirs_exist_ok=True, ignore=shutil.ignore_patterns('voce-*'))
def f(n, c):
    t = open(f'{D}/{n}', encoding='utf8').read()
    for a, b in c:
        assert a in t, f'{n}: è cambiato {a}'; t = t.replace(a, b)
    open(f'{D}/{n}', 'w', encoding='utf8').write(t)
ST = r'"((?:[^"\\]|\\.)*)"'; via = lambda s: re.sub(r'\\(.)', r'\1', s)
g = [l.strip() for l in open(f'{R}/native/testa/app/build.gradle.kts', encoding='utf8') if re.match(r'\s+f\("', l)]; assert len(g) >= 4
for l in g: f(re.match(r'f\(' + ST, l)[1], [(via(a), via(b)) for a, b in re.findall(ST + r' to ' + ST, l)])
f('testa.js', [("'voce-donna/'", "'../native/testa/pagina/voce-donna/'"), ("'voce-uomo/'", "'../native/testa/pagina/voce-uomo/'"), (":'voce/')", ":'../molla/voce/')"), ("prendi('voce-uomo/", "prendi('../native/testa/pagina/voce-uomo/"), ("prendi('voce-donna/", "prendi('../native/testa/pagina/voce-donna/"), ("prendi('voce/", "prendi('../molla/voce/")])
f('extra.js', [("fetch('voce/indice.json')", "fetch('../molla/voce/indice.json')")]); f('viso.js', [("'viso/", "'../molla/viso/")])
# stesso indirizzo di Massi a molla: ricordi separati, se no nome, foto e chiavi si mescolano
import glob
for p in glob.glob(f'{D}/*.js'):
    t = open(p, encoding='utf8').read(); u = re.sub(r"(localStorage\.[gs]etItem\()'molla", r"\1'testa", t); u = re.sub(r"(indexedDB\.open\()'([^']+)'", r"\1'testa-\2'", u)
    u = u.replace("CHAT='molla_chat'", "CHAT='testa_chat'")
    if u != t: open(p, 'w', encoding='utf8').write(u)
from PIL import Image
ic = Image.open(f'{Q}/../app/src/main/res/drawable-nodpi/icona.png').convert('RGBA'); fo = Image.new('RGBA', ic.size, '#f7b733'); fo.alpha_composite(ic)
for n, nome in ((192, 'icon-192.png'), (512, 'icon-512.png'), (512, 'icon-512-maskable.png')): fo.convert('RGB').resize((n, n), 3).save(f'{D}/{nome}')
m = json.load(open(f'{D}/manifest.webmanifest', encoding='utf8'))
m['name'] = 'Testa a molla'; m['short_name'] = 'Testa a molla'
for k in ('description',): m[k] = 'La tua faccia su una testa a molla: toccala, falla ballare, collegala con gli amici.'
for k in ('id', 'start_url', 'scope'):
    if k in m: m[k] = './'
json.dump(m, open(f'{D}/manifest.webmanifest', 'w', encoding='utf8'), ensure_ascii=False)
h = hashlib.sha256()
for d, _, l in sorted(os.walk(D)):
    for n in sorted(l):
        if n != 'sw.js': h.update(open(f'{d}/{n}', 'rb').read())
t = open(f'{D}/sw.js', encoding='utf8').read(); t = re.sub(r"'molla-v\d+'", "'testa-" + h.hexdigest()[:10] + "'", t); assert "'testa-" in t
t = t.replace("'viso.js',", "'viso.js','testa.js',").replace("startsWith('molla-')", "startsWith('testa-')"); assert "startsWith('testa-')" in t
open(f'{D}/sw.js', 'w', encoding='utf8').write(t)
print('testa/ pronta')
