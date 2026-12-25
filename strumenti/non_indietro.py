#!/usr/bin/env python3
"""NON SI TORNA INDIETRO (regola di Massi, 25/12/2026). Confronta due versioni e si ferma se una app ha perso file, funzioni o tasti.
Uso, prima di ogni push:  python3 strumenti/non_indietro.py            (quello che sto per salvare contro origin/main)
     o fra due versioni:  python3 strumenti/non_indietro.py <prima> <dopo>
Se Massi ha chiesto di togliere qualcosa, o e' una miglioria che lo sostituisce, nel messaggio del commit ci va una riga "TOLGO: cosa e perche'"."""
import re, subprocess, sys
g = lambda *a: subprocess.run(['git', *a], capture_output=True, text=True, errors='replace')
ESCLUSI = re.compile(r'^(backup|studio|video)/|/(prove|materiale|build)/|\.min\.js$|/viso/|\.(png|jpg|txt|md)$|(^|/)native/[^/]+/[^/]+\.(cjs|sh|py)$')
CODICE = re.compile(r'\.(js|html|kt|java)$')
NOMI = [('funzione', re.compile(r'\bfunction\s+([A-Za-z_$][\w$]*)|\bfun\s+(?:[\w<>?.]+\.)?([a-zA-Z_]\w*)\s*\(')), ('tasto', re.compile(r'data-(?:b|m|a|az|vis)=\\?["\']?([\w-]+)'))]
def app(p):
    q = p.split('/')
    return '/'.join(q[:2]) if q[0] == 'native' and len(q) > 2 else q[0] if len(q) > 1 else '(sito)'
def elenco(v):
    if v == 'ADESSO': f = g('ls-files').stdout.split('\n')
    else: f = g('ls-tree', '-r', '--name-only', v).stdout.split('\n')
    return {p for p in f if p and not ESCLUSI.search(p)}
def testo(v, p):
    if v == 'ADESSO':
        try: return open(p, encoding='utf8', errors='replace').read()
        except OSError: return ''
    return g('show', f'{v}:{p}').stdout
def nomi(v, files):
    s = {}
    for p in files:
        t = testo(v, p)
        for che, r in NOMI:
            for m in r.finditer(t): s.setdefault((che, next(x for x in m.groups() if x)), p)
    return s
def nodi(prima, dopo):
    """I successi di Massi, legati con tieknot (.knots/). "TOLGO" qui non basta: un nodo si scioglie solo con untie, scrivendo chi l'ha chiesto e perche'."""
    import os, shutil
    os.chdir(g('rev-parse', '--show-toplevel').stdout.strip() or '.')
    if not os.path.exists('.knots/tieknot.mjs') or dopo not in ('ADESSO', 'HEAD'): return
    if not shutil.which('node'): sys.exit('FERMO: per controllare i nodi serve node.')
    q = subprocess.run(['node', '.knots/tieknot.mjs', 'check', '--base', prima], capture_output=True, text=True); r = q.stdout + q.stderr
    print('\n'.join(l for l in r.split('\n') if l.strip() and not l.startswith('tied ')))
    if q.returncode: sys.exit('FERMO: un successo di Massi si e\' perso. Rimettilo. Se l\'ha chiesto lui: node .knots/tieknot.mjs untie <nodo> --because "..." --asked-by Massi')
def main():
    a = sys.argv[1:]; msg = ''
    if len(a) == 2: prima, dopo = a; msg = g('log', '--format=%B', f'{prima}..{dopo}').stdout
    else:
        g('fetch', '-q', 'origin', 'main'); prima, dopo = 'origin/main', 'ADESSO'
        if int(g('rev-list', '--count', 'HEAD..origin/main').stdout or 0): sys.exit('FERMO: online c\'e\' una versione piu\' nuova della tua. Prima fai git pull --rebase, poi riprova.')
        msg = g('log', '--format=%B', 'origin/main..HEAD').stdout
    diff = g('diff', '--name-status', '--no-renames', prima, *([] if dopo == 'ADESSO' else [dopo])).stdout.split('\n')
    cambiati = [r.split('\t')[1] for r in diff if '\t' in r]; cambiati = [p for p in cambiati if not ESCLUSI.search(p)]
    A, B = elenco(prima), elenco(dopo); male = []
    for x in sorted({app(p) for p in cambiati}):
        fa, fb = {p for p in A if app(p) == x}, {p for p in B if app(p) == x}
        base = {p.split('/')[-1] for p in fb}
        male += [f'{x}: manca il file {p}' for p in sorted(fa - fb) if p.split('/')[-1] not in base]
        # si leggono solo i file cambiati; un nome spostato in un altro file della stessa app va bene
        toccati = [p for p in cambiati if app(p) == x and CODICE.search(p)]
        persi = {k: p for k, p in nomi(prima, [p for p in toccati if p in A]).items()}
        for k in nomi(dopo, [p for p in toccati if p in B]): persi.pop(k, None)
        if persi:
            for k in nomi(dopo, [p for p in fb if CODICE.search(p) and p not in toccati]): persi.pop(k, None)
        male += [f'{x}: sparisce {che} "{n}" (era in {p})' for (che, n), p in sorted(persi.items())]
    nodi(prima, dopo)
    if not male: print('OK: non si e\' perso niente.'); return
    print('\n'.join(male))
    if re.search(r'^TOLGO: \S.{8,}', msg, re.M): print('Tolto di proposito, scritto nel messaggio.'); return
    sys.exit(f'FERMO: {len(male)} cose in meno di prima. Rimettile, oppure, se l\'ha chiesto Massi o e\' una miglioria che le sostituisce, scrivi nel commit "TOLGO: cosa e perche\'".')
main()
