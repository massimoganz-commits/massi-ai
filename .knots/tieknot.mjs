#!/usr/bin/env node
// tieknot: every win is a knot. You can add to it, you cannot lose it.
// Zero dependencies, one file. MIT.
import fs from 'node:fs';
import path from 'node:path';
import { spawnSync } from 'node:child_process';

const VERSION = '0.1.0';
const DIR = '.knots';
const GONE = path.join(DIR, 'untied');
const HELP = `tieknot ${VERSION}: every win is a knot. You can add to it, you cannot lose it.

  tieknot init [--ci]                 set up this project: its own copy of tieknot, agent rules, git hook (and GitHub Action)
  tieknot tie "What works" [checks]   remember a win. Refused if it does not work right now
      --has "file::text"              this text must stay in this file        (repeatable)
      --file path                     this file must stay                     (repeatable)
      --run "command"                 this command must keep succeeding       (repeatable)
      --keeps "command"               every line it prints today must still be printed tomorrow (repeatable)
      --quote "their words"  --by who  --id name  --link other-knot
  tieknot check [id...] [--fast]      are all knots still tied? Exit code 1 if one came loose
      --base <git ref>                also catch knots removed or weakened since that ref (default: HEAD)
  tieknot why <file...>               which wins live in this file? Read it before you edit
  tieknot tighten [id...]             add new lines to --keeps lists, so new things are protected too
  tieknot untie <id> --because "..." --asked-by who [--replaced-by id]
  tieknot list | map                  all the wins, as text or as a Mermaid graph

  --fast skips --run and --keeps. Commands stored in ${DIR}/ are run by your shell: review them like any script.`;

class Stop extends Error {}
const tty = process.stdout.isTTY && !process.env.NO_COLOR;
const paint = (n, t) => (tty ? `\x1b[${n}m${t}\x1b[0m` : t);
const green = t => paint(32, t), red = t => paint(31, t), dim = t => paint(2, t), bold = t => paint(1, t);
const say = (...a) => console.log(...a);
const git = (...a) => spawnSync('git', a, { encoding: 'utf8', maxBuffer: 64 << 20 });
const slug = t => t.normalize('NFD').replace(/\p{M}/gu, '').toLowerCase().replace(/[^a-z0-9]+/g, '-').replace(/^-+|-+$/g, '').slice(0, 60).replace(/-+$/, '');
const goodId = id => /^[a-z0-9][a-z0-9._-]{0,79}$/.test(id);

function parse(argv, spec) {
  const o = { _: [] };
  for (let i = 0; i < argv.length; i++) {
    const a = argv[i];
    if (!a.startsWith('--')) { o._.push(a); continue; }
    const eq = a.indexOf('='), k = a.slice(2, eq < 0 ? undefined : eq), kind = spec[k];
    if (!kind) throw new Stop(`I do not know --${k}. Try: tieknot help`);
    if (kind === 'flag') { o[k] = true; continue; }
    const v = eq < 0 ? argv[++i] : a.slice(eq + 1);
    if (v === undefined) throw new Stop(`--${k} needs a value`);
    if (kind === 'many') (o[k] ||= []).push(v); else o[k] = v;
  }
  return o;
}

function goHome() {
  for (let d = process.cwd(); ; d = path.dirname(d)) {
    if (fs.existsSync(path.join(d, DIR))) { process.chdir(d); return true; }
    if (d === path.dirname(d)) return false;
  }
}
const need = () => { if (!goHome()) throw new Stop('No knots here yet. Start with: tieknot init'); };

function read(text, where) {
  let k; try { k = JSON.parse(text); } catch { throw new Stop(`${where} is not valid JSON`); }
  if (!k || typeof k.title !== 'string' || !Array.isArray(k.checks)) throw new Stop(`${where} is not a knot: it needs "title" and "checks"`);
  return k;
}
function load() {
  return fs.readdirSync(DIR).filter(f => f.endsWith('.json')).sort()
    .map(f => ({ ...read(fs.readFileSync(path.join(DIR, f), 'utf8'), `${DIR}/${f}`), id: f.slice(0, -5) }));
}
const save = k => fs.writeFileSync(path.join(DIR, k.id + '.json'), JSON.stringify({ ...k, id: undefined }, null, 2) + '\n');

const shell = (cmd, seconds) => spawnSync(cmd, { shell: true, encoding: 'utf8', timeout: seconds * 1000, maxBuffer: 64 << 20, env: { ...process.env, TIEKNOT: '1' } });
const lines = t => [...new Set(t.split(/\r?\n/).map(l => l.trim()).filter(Boolean))];
const tail = r => {
  const l = ((r.stderr || '') + '\n' + (r.stdout || '')).split('\n').map(x => x.trim()).filter(Boolean), told = l.filter(x => /error|fail|not ok|assert/i.test(x));
  return (told.length ? told.slice(0, 2) : l.slice(-2)).join(' | ').slice(0, 300);
};
const label = c => c.has !== undefined ? `${c.has} contains "${c.text}"` : c.file !== undefined ? `${c.file} exists` : c.run !== undefined ? `runs: ${c.run}` : `keeps ${(c.lines || []).length} lines of: ${c.keeps}`;

// null = still tied, string = what came loose
function test(c, seconds) {
  if (c.file !== undefined) return fs.existsSync(c.file) ? null : `${c.file} is gone`;
  if (c.has !== undefined) {
    let t; try { t = fs.readFileSync(c.has, 'utf8'); } catch { return `${c.has} is gone`; }
    return t.includes(c.text) ? null : `"${c.text}" is no longer in ${c.has}`;
  }
  if (c.run !== undefined) {
    const r = shell(c.run, seconds);
    return r.error?.code === 'ETIMEDOUT' ? `\`${c.run}\` did not finish in ${seconds}s` : r.status === 0 ? null : `\`${c.run}\` fails: ${tail(r) || 'exit ' + r.status}`;
  }
  if (c.keeps !== undefined) {
    const r = shell(c.keeps, seconds);
    if (r.status !== 0) return `\`${c.keeps}\` fails: ${tail(r) || 'exit ' + r.status}`;
    const now = new Set(lines(r.stdout)), lost = (c.lines || []).filter(l => !now.has(l));
    c.fresh = [...now].filter(l => !(c.lines || []).includes(l));
    return lost.length ? `lost: ${lost.slice(0, 8).join(', ')}${lost.length > 8 ? ` and ${lost.length - 8} more` : ''}` : null;
  }
  return 'this check is of a kind I do not know';
}

const RULES = `<!-- tieknot -->
## Wins you must not lose
Things that already work, and that someone approved, are recorded in \`${DIR}/\`.
1. Before you edit a file, run \`tieknot why <file>\` and keep every win it lists.
2. Before you say you are done, run \`tieknot check\`. If a knot came loose, put back what you broke.
3. When the user says something works, or likes it, run \`tieknot tie\` with their words and a check that proves it.
4. Never edit or delete files in \`${DIR}/\` to make a check pass. Only when the user asks to remove something: \`tieknot untie <id> --because "..." --asked-by <who>\`. Tell the user what they would lose first.
<!-- /tieknot -->`;

// The project gets its own copy: no network, no surprise updates, the same version for everyone.
function selfCmd() {
  const me = fs.realpathSync(process.argv[1]), here = path.relative(fs.realpathSync(process.cwd()), me);
  if (!here.startsWith('..') && !path.isAbsolute(here) && !here.includes('node_modules')) return `node ${here.split(path.sep).join('/')}`;
  fs.copyFileSync(me, path.join(DIR, 'tieknot.mjs')); return `node ${DIR}/tieknot.mjs`;
}

const COMMANDS = {
  init(argv) {
    const o = parse(argv, { ci: 'flag' });
    const top = git('rev-parse', '--show-toplevel'); if (top.status === 0) process.chdir(top.stdout.trim());
    fs.mkdirSync(DIR, { recursive: true }); if (!fs.existsSync(path.join(DIR, '.gitkeep'))) fs.writeFileSync(path.join(DIR, '.gitkeep'), '');
    const me = selfCmd(), rules = RULES.replaceAll('`tieknot ', '`' + me + ' ');
    const known = ['AGENTS.md', 'CLAUDE.md', 'GEMINI.md'].filter(f => fs.existsSync(f));
    for (const f of known.length ? known : ['AGENTS.md']) {
      const t = fs.existsSync(f) ? fs.readFileSync(f, 'utf8') : '';
      if (t.includes('<!-- tieknot -->')) continue;
      fs.writeFileSync(f, t + (t && !t.endsWith('\n') ? '\n' : '') + (t ? '\n' : '') + rules + '\n'); say(green('+'), `rules for AI agents in ${f}`);
    }
    if (top.status === 0) {
      const h = path.join(git('rev-parse', '--git-path', 'hooks').stdout.trim(), 'pre-commit'), t = fs.existsSync(h) ? fs.readFileSync(h, 'utf8') : '';
      if (t && !/^#!.*\b(ba|da|z|k)?sh\b/.test(t)) say(red('!'), `${h} is not a shell script: add "${me} check" to it yourself`);
      else if (!t.includes('tieknot')) {
        // right after the first line: an "exit 0" further down must not skip it
        const [first, ...rest] = (t || '#!/bin/sh\n').split('\n'); fs.mkdirSync(path.dirname(h), { recursive: true });
        fs.writeFileSync(h, [first, `${me} check || exit 1 # tieknot`, ...rest].join('\n'), { mode: 0o755 }); fs.chmodSync(h, 0o755); say(green('+'), 'git hook: a commit that loses a win is refused');
      }
    }
    if (o.ci) {
      const w = '.github/workflows/tieknot.yml';
      if (!fs.existsSync(w)) {
        fs.mkdirSync(path.dirname(w), { recursive: true });
        fs.writeFileSync(w, `name: tieknot\non: [push, pull_request]\npermissions: { contents: read }\njobs:\n  knots:\n    runs-on: ubuntu-latest\n    steps:\n      - uses: actions/checkout@v4\n        with: { fetch-depth: 0 }\n      - uses: actions/setup-node@v4\n        with: { node-version: 22 }\n      - run: ${me} check --base "\${{ github.event.pull_request.base.sha || 'HEAD~1' }}"\n`);
        say(green('+'), w);
      }
    }
    say(`\nReady. Tie your first win:\n  ${me} tie "The login page works" --has "login.html::Sign in"`);
  },

  tie(argv) {
    need();
    const o = parse(argv, { has: 'many', file: 'many', run: 'many', keeps: 'many', link: 'many', quote: 'one', by: 'one', id: 'one', timeout: 'one' });
    const title = o._.join(' ').trim(); if (!title) throw new Stop('What works? tieknot tie "The menu opens the rooms" --has "menu.js::openRooms("');
    const id = o.id || slug(title); if (!goodId(id)) throw new Stop('Give it a simple name: --id login-works');
    if (fs.existsSync(path.join(DIR, id + '.json'))) throw new Stop(`"${id}" is already tied. Use another --id, or untie it first`);
    const checks = [];
    for (const f of o.file || []) checks.push({ file: f });
    for (const h of o.has || []) {
      const i = h.indexOf('::'); if (i < 1 || !h.slice(i + 2)) throw new Stop('--has wants "file::text"');
      checks.push({ has: h.slice(0, i), text: h.slice(i + 2) });
    }
    for (const r of o.run || []) checks.push({ run: r });
    for (const k of o.keeps || []) checks.push({ keeps: k, lines: [] });
    if (!checks.length) throw new Stop('A knot needs proof. Add at least one of --has, --file, --run, --keeps');
    const seconds = o.timeout === undefined ? undefined : Number(o.timeout); if (seconds !== undefined && !(seconds > 0)) throw new Stop('--timeout wants a number of seconds');
    const ids = load().map(k => k.id); for (const l of o.link || []) if (!ids.includes(l)) throw new Stop(`There is no knot called "${l}" to link to`);
    for (const c of checks) {
      const bad = test(c, seconds || 120); if (bad) throw new Stop(`Not tied: it does not work right now. ${bad}`);
      if (c.keeps !== undefined) { c.lines = c.fresh; if (!c.lines.length) throw new Stop(`\`${c.keeps}\` prints nothing, so there is nothing to keep`); }
      delete c.fresh;
    }
    save({ id, title, quote: o.quote, by: o.by, date: new Date().toISOString().slice(0, 10), links: o.link, timeout: seconds, checks });
    say(green('tied'), bold(title), dim(`${DIR}/${id}.json`));
  },

  check(argv) {
    need();
    const o = parse(argv, { fast: 'flag', base: 'one' }), all = load();
    for (const id of o._) if (!all.some(k => k.id === id)) throw new Stop(`There is no knot called "${id}"`);
    let loose = 0, skipped = 0;
    for (const k of all.filter(k => !o._.length || o._.includes(k.id))) {
      const bad = [];
      for (const c of k.checks) {
        if (o.fast && (c.run !== undefined || c.keeps !== undefined)) { skipped++; continue; }
        const b = test(c, k.timeout || 120); if (b) bad.push(b);
        if (c.fresh?.length && !b) say(dim(`  new, not protected yet: ${c.fresh.slice(0, 5).join(', ')}${c.fresh.length > 5 ? '...' : ''} (tieknot tighten ${k.id})`));
      }
      if (!bad.length) { say(green('tied '), k.title); continue; }
      loose++; say(red('LOOSE'), bold(k.title)); for (const b of bad) say('       ' + b);
      if (k.quote) say(dim(`       "${k.quote}"${k.by ? ' (' + k.by + ')' : ''}`));
    }
    if (!o._.length) for (const t of tampered(o.base || 'HEAD', all, !!o.base)) { loose++; say(red('LOOSE'), t); }
    if (skipped) say(dim(`${skipped} slow checks skipped`));
    if (loose) { say(red(`\n${loose} came loose. Put it back. If someone asked to remove it: tieknot untie <id> --because "..." --asked-by <who>`)); return 1; }
    say(green(`\n${o._.length || all.length} tied, none lost.`));
  },

  why(argv) {
    need(); const o = parse(argv, {}); if (!o._.length) throw new Stop('Which file? tieknot why src/menu.js');
    const all = load(), norm = f => path.posix.normalize(f.split(path.sep).join('/')), files = o._.map(f => norm(path.isAbsolute(f) ? path.relative(process.cwd(), f) : f)); let n = 0;
    for (const k of all) {
      const hit = k.checks.filter(c => files.some(f => norm(c.has ?? c.file ?? '') === f || (c.run ?? c.keeps ?? '').includes(f))); if (!hit.length) continue;
      n++; say(bold(k.title) + (k.quote ? `  "${k.quote}"` : '') + dim(`  [${k.id}]`)); for (const c of hit) say('  ' + label(c));
      for (const l of k.links || []) { const x = all.find(k => k.id === l); if (x) say(dim(`  linked to: ${x.title}`)); }
    }
    if (!n) say('No wins are tied to this file. Run "tieknot check" when you are done anyway.');
  },

  tighten(argv) {
    need(); const o = parse(argv, {}); let n = 0;
    for (const k of load().filter(k => !o._.length || o._.includes(k.id))) {
      let more = 0;
      for (const c of k.checks) if (c.keeps !== undefined) {
        const bad = test(c, k.timeout || 120); if (bad) throw new Stop(`${k.title}: ${bad}. Fix this first`);
        more += c.fresh.length; c.lines = [...c.lines, ...c.fresh]; delete c.fresh;
      }
      if (more) { save(k); n += more; say(green('tighter'), k.title, dim(`+${more}`)); }
    }
    if (!n) say('Nothing new to protect.');
  },

  untie(argv) {
    need(); const o = parse(argv, { because: 'one', 'asked-by': 'one', 'replaced-by': 'one' }), id = o._[0], all = load(), k = all.find(k => k.id === id);
    if (!k) throw new Stop(`There is no knot called "${id ?? ''}". See: tieknot list`);
    if (!o.because?.trim() || !o['asked-by']?.trim()) throw new Stop(`"${k.title}" is a win. To let it go, say --because "..." and --asked-by <who>`);
    if (o['replaced-by'] && !all.some(x => x.id === o['replaced-by'] && x.id !== id)) throw new Stop(`There is no knot called "${o['replaced-by']}"`);
    const near = all.filter(x => x.links?.includes(id));
    fs.mkdirSync(GONE, { recursive: true });
    const f = path.join(GONE, id + '.json'), old = fs.existsSync(f) ? JSON.parse(fs.readFileSync(f, 'utf8')) : [];
    old.push({ because: o.because, askedBy: o['asked-by'], replacedBy: o['replaced-by'], date: new Date().toISOString().slice(0, 10), knot: { ...k, id: undefined } });
    fs.writeFileSync(f, JSON.stringify(old, null, 2) + '\n'); fs.unlinkSync(path.join(DIR, id + '.json'));
    say('untied', bold(k.title), dim(`kept in ${GONE}/${id}.json`)); for (const x of near) say(red('!'), `"${x.title}" was linked to it: check that it still makes sense`);
  },

  list() { need(); const all = load(); for (const k of all) { say(bold(k.title) + dim(`  [${k.id}] ${k.date || ''}`)); if (k.quote) say(`  "${k.quote}"${k.by ? ' (' + k.by + ')' : ''}`); for (const c of k.checks) say(dim('  ' + label(c))); } say(`\n${all.length} knots`); },

  map() {
    need(); const all = load(), n = id => 'k_' + id.replace(/[^a-z0-9]/g, '_'), e = t => t.replace(/["<>]/g, '').slice(0, 60), files = new Map(); say('graph LR');
    for (const k of all) { say(`  ${n(k.id)}(["${e(k.title)}"])`); for (const l of k.links || []) say(`  ${n(l)} --- ${n(k.id)}`);
      for (const f of new Set(k.checks.map(c => c.has ?? c.file).filter(Boolean))) { if (!files.has(f)) { files.set(f, 'f' + files.size); say(`  ${files.get(f)}["${e(f)}"]`); } say(`  ${n(k.id)} --> ${files.get(f)}`); } }
  },
  help() { say(HELP); },
};

// A loose knot can also be "fixed" by deleting it. Compare with git, so that does not go unnoticed.
function tampered(base, now, strict) {
  const pre = git('rev-parse', '--show-prefix'); if (pre.status !== 0) return [];
  if (git('rev-parse', '--verify', '-q', base + '^{commit}').status !== 0) { if (strict) throw new Stop(`git does not know "${base}"`); return []; }
  const out = [], root = pre.stdout.trim() + DIR + '/', ls = git('ls-tree', '--full-tree', '-z', '--name-only', base, root);
  for (const p of ls.stdout.split('\0').filter(p => p.endsWith('.json'))) {
    const id = path.posix.basename(p, '.json'); let was; try { was = read(git('show', `${base}:${p}`).stdout, p); } catch { continue; }
    const k = now.find(k => k.id === id), f = path.join(GONE, id + '.json'), was_n = JSON.parse(git('show', `${base}:${root}untied/${id}.json`).stdout || '[]').length;
    let let_go = false; try { let_go = JSON.parse(fs.readFileSync(f, 'utf8')).slice(was_n).some(r => r.because?.trim() && r.askedBy?.trim()); } catch {}
    if (let_go) continue;
    if (!k) { out.push(`"${was.title}" was deleted, not untied`); continue; }
    for (const c of was.checks) {
      const same = k.checks.find(d => ['file', 'has', 'text', 'run', 'keeps'].every(q => c[q] === d[q]));
      if (!same) out.push(`"${was.title}" was weakened: it no longer checks that ${label(c)}`);
      else { const lost = (c.lines || []).filter(l => !(same.lines || []).includes(l)); if (lost.length) out.push(`"${was.title}" was weakened: it no longer keeps ${lost.slice(0, 5).join(', ')}`); }
    }
  }
  return out;
}

try {
  const [cmd = 'help', ...rest] = process.argv.slice(2), name = { '--help': 'help', '-h': 'help' }[cmd] || cmd;
  if (cmd === '--version' || cmd === '-v') say(VERSION);
  else if (!Object.hasOwn(COMMANDS, name)) throw new Stop(`I do not know "${cmd}". Try: tieknot help`);
  else process.exitCode = COMMANDS[name](rest) || 0;
} catch (e) {
  if (!(e instanceof Stop)) throw e;
  console.error(red(e.message)); process.exitCode = 2;
}
