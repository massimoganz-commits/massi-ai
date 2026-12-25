// Elenco di tasti e funzioni di una pagina, per i nodi: node strumenti/elenco.mjs <cartella o file...>. Una riga per cosa: se una riga sparisce, tieknot si ferma.
import fs from 'node:fs'; import path from 'node:path';
const out = new Set();
for (const d of process.argv.slice(2)) for (const f of fs.statSync(d).isDirectory() ? fs.readdirSync(d).filter(f => /\.(js|html)$/.test(f)).map(f => path.join(d, f)) : [d]) {
  const t = fs.readFileSync(f, 'utf8'); out.add('file ' + path.basename(f));
  for (const m of t.matchAll(/data-(?:b|v|vi|am|w)="([\w:-]+)"/g)) out.add('tasto ' + m[1]);
  for (const m of t.matchAll(/\btq\('([\w:-]+)'/g)) out.add('tasto ' + m[1]);
  for (const m of t.matchAll(/\bfunction\s+([A-Za-z_$][\w$]*)/g)) out.add('funzione ' + m[1]);
}
console.log([...out].sort().join('\n'));
