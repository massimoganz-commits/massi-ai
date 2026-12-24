"""Mette tutto in un solo file, mestieri-vivi.js, da infilare in qualsiasi sito (Vetrina, Codice Massi, Vincent).
Uso nella pagina: <script>window.MESTIERI_VIVI={mestiere:"idraulico"}</script><script src="mestieri-vivi.js"></script>
Opzioni: mestiere (testo o elenco di testi, vince il primo che riconosce), sfondo (true = foto/disegni sfocati dietro), scene (selettore del pezzo dopo cui mettere i riquadri animati)."""
import base64, os, re, subprocess
os.chdir(os.path.dirname(os.path.abspath(__file__)))
b = lambda f: "data:image/webp;base64," + base64.b64encode(open(f, "rb").read()).decode()
def uno(s, a, c):
    assert s.count(a) == 1, (a, s.count(a)); return s.replace(a, c)
from PIL import Image
Image.open("img/pizza.webp").convert("RGBA").resize((300, 300)).save("/tmp/pizza.webp", quality=72)
css = open("index.html", encoding="utf8").read().split("/* atmosfera */")[1].split("</style>")[0].replace("var(--acc)", "var(--mv-acc)").replace("var(--fondo)", "var(--mv-fondo)")
css = css.replace("@media(prefers-reduced-motion:reduce){*{animation:none!important}.atm-foto{opacity:1}}", "@media(prefers-reduced-motion:reduce){.atm-osp{display:none}.atm-foto,.atm-foto i{animation:none!important;opacity:1}}")
# nomi corti (passa, sale...) solo dentro gli ospiti, così non toccano la pagina che li riceve
css = re.sub(r"(^|[}\s,])\.(phon|vento|forbici|bolla|pizza|cade|fuoco|passa|rimb|guid|rotola|sale|scint|lampo)(?=[\s{.,:])", r"\1.atm-osp.\2", css)
css = re.sub(r"@keyframes (?!atm-)([\w-]+)", r"@keyframes mv-\1", css)
nomi = set(re.findall(r"@keyframes mv-([\w-]+)", css))
css = re.sub(r"(animation(?:-name)?:)([\w-]+)", lambda m: m[1] + ("mv-" if m[2] in nomi else "") + m[2], css)
css += ".mv-scene{display:grid;grid-template-columns:repeat(auto-fit,minmax(min(230px,100%),1fr));gap:16px}.mv-scene figure{margin:0;border-radius:18px;overflow:hidden;background:#0000000f}.mv-scene canvas{display:block;width:100%;height:210px}.mv-scene figcaption{padding:12px 16px;font-weight:700}"
atm = open("atmosfera.js", encoding="utf8").read()
atm = uno(atm, "acc='#fff'})", "acc='#fff',sfondo=true,sez0=null})")
atm = uno(atm, "document.body.prepend(sf);", "if(sfondo)document.body.prepend(sf);")
atm = uno(atm, "};avanti();", "};if(sfondo)avanti();")
atm = uno(atm, "sez=[...document.querySelectorAll('[data-ospite]')]", "sez=sez0||[...document.querySelectorAll('[data-ospite]')]")
atm = atm.replace("`<img src=\"${img}phon.webp\" alt=\"\">`", "`<img src=\"${IMG.phon}\" alt=\"\">`").replace("`<img src=\"${img}pizza.webp\" alt=\"\">`", "`<img src=\"${IMG.pizza}\" alt=\"\">`")
atm = uno(atm, "im[n].src=img+n+'.webp'", "im[n].src=IMG[n]")
assert "${img}" not in atm
avvio = r"""
 function parti(){if(window.__mv)return;window.__mv=1;const o=window.MESTIERI_VIVI||{},T=[].concat(o.mestiere||[document.title,(document.querySelector('h1')||{}).textContent||'']);let m=null;for(const t of T){if(t&&(m=trovaMestiere(t)))break}m=m||MESTIERI.find(x=>x.k==='altro');
  const st=document.createElement('style');st.textContent=CSS;document.head.append(st);const r=document.documentElement.style;r.setProperty('--mv-acc',o.colore||m.acc);r.setProperty('--mv-fondo',m.fondo);
  if(o.scene){const d=document.querySelector(o.scene);if(d){const s=document.createElement('section');s.className=o.classe||'';s.id='come-lavoriamo';s.innerHTML=`<h2>Come lavoriamo</h2><div class="mv-scene">${m.s.map(([k,e,t])=>`<figure><canvas data-scena="${k}" data-faccine="${e}" role="img" aria-label="${t}"></canvas><figcaption>${t}</figcaption></figure>`).join('')}</div>`;d.after(s)}}
  let sez=[...document.querySelectorAll('[data-ospite]')];if(!sez.length){sez=[...document.querySelectorAll(o.sezioni||'header,main>*,body>section')].filter(e=>e.offsetHeight>120&&!/SCRIPT|STYLE/.test(e.tagName))}const V=sez.map((e,i)=>{if(!e.dataset.ospite)e.dataset.ospite=m.o[i%m.o.length];return e});
  const fac=[...new Set((m.emo+' '+m.s.map(s=>s[1]).join(' ')+' '+m.o.map(x=>x.split(':')[1]||'').join(' ')).split(' ').filter(e=>e&&e[0]!=='#'))];window.mestiereVivo=m.k;Atmosfera({mestiere:m.k,foto:o.foto||[],faccine:fac,acc:o.colore||m.acc,sfondo:!!o.sfondo,sez0:V})}
 document.readyState==='loading'?addEventListener('DOMContentLoaded',parti):parti();"""
js = "/* Mestieri vivi: fatto da servizi/atmosfera/unico.py, non modificarlo a mano */\n(()=>{const IMG={phon:" + repr(b("img/phon.webp")) + ",pizza:" + repr(b("/tmp/pizza.webp")) + "},CSS=" + __import__("json").dumps(css, ensure_ascii=False) + ";\n" + open("attrezzi.js", encoding="utf8").read() + "\n" + open("mestieri.js", encoding="utf8").read() + "\n" + atm + avvio + "\n})();\n"
js = js.replace("</script", "<\\/script")
open("mestieri-vivi.js", "w", encoding="utf8").write(js); subprocess.run(["node", "--check", "mestieri-vivi.js"], check=True); print(len(js.encode()) // 1024, "KB")
