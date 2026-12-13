// Casteggio Pulita - archivio pubblico segnalazioni raccolta differenziata
// Dati in un Foglio Google, foto in una cartella Drive pubblica.
const COLS = ['id','data','categoria','titolo','testo','luogo','lat','lng','nome','foto','stato','voti','commenti','nascosta','risposta'];

function cfg_() {
  const P = PropertiesService.getScriptProperties();
  let sid = P.getProperty('SHEET_ID'), fid = P.getProperty('FOLDER_ID');
  if (!sid) {
    const ss = SpreadsheetApp.create('Casteggio Pulita - Segnalazioni');
    const sh = ss.getSheets()[0]; sh.setName('Segnalazioni'); sh.appendRow(COLS); sh.setFrozenRows(1);
    sid = ss.getId(); P.setProperty('SHEET_ID', sid);
  }
  if (!fid) {
    const f = DriveApp.createFolder('Casteggio Pulita - Foto');
    f.setSharing(DriveApp.Access.ANYONE_WITH_LINK, DriveApp.Permission.VIEW);
    fid = f.getId(); P.setProperty('FOLDER_ID', fid);
  }
  if (!P.getProperty('ADMIN_PIN')) P.setProperty('ADMIN_PIN', String(Math.floor(100000 + Math.random() * 900000)));
  return { sh: SpreadsheetApp.openById(sid).getSheetByName('Segnalazioni'), folder: DriveApp.getFolderById(fid), pin: P.getProperty('ADMIN_PIN') };
}

function setup() { const c = cfg_(); Logger.log('Foglio: ' + c.sh.getParent().getUrl() + '  PIN admin: ' + c.pin); }

function out_(o) { return ContentService.createTextOutput(JSON.stringify(o)).setMimeType(ContentService.MimeType.JSON); }
function clean_(s, n) { return String(s == null ? '' : s).replace(/[<>]/g, '').trim().slice(0, n); }

function rows_(sh) {
  const v = sh.getDataRange().getValues(); const h = v.shift();
  return v.map((r, i) => { const o = { _row: i + 2 }; h.forEach((k, j) => o[k] = r[j]); return o; });
}
function pub_(o) {
  let com = []; try { com = JSON.parse(o.commenti || '[]'); } catch (e) {}
  return { id: o.id, data: o.data instanceof Date ? o.data.toISOString() : String(o.data), categoria: o.categoria, titolo: o.titolo, testo: o.testo,
    luogo: o.luogo, lat: Number(o.lat) || null, lng: Number(o.lng) || null, nome: o.nome, foto: o.foto ? String(o.foto).split(' ').filter(String) : [],
    stato: o.stato || 'aperta', voti: Number(o.voti) || 0, commenti: com, risposta: o.risposta || '' };
}

// Ricerca sul web per Soraya e le altre app: ?cerca=domanda
function strip_(s) { return String(s || '').replace(/<[^>]+>/g, '').replace(/&amp;/g, '&').replace(/&quot;/g, '"').replace(/&#x27;|&#39;/g, "'").replace(/&lt;/g, '<').replace(/&gt;/g, '>').replace(/&nbsp;/g, ' ').replace(/\s+/g, ' ').trim(); }
function cerca_(q) {
  const ua = { 'User-Agent': 'Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/131 Mobile Safari/537.36', 'Accept-Language': 'it-IT,it;q=0.9' };
  const web = [], news = [];
  const reqs = [
    { url: 'https://search.brave.com/search?source=web&q=' + encodeURIComponent(q), muteHttpExceptions: true, headers: ua },
    { url: 'https://news.google.com/rss/search?hl=it&gl=IT&ceid=IT:it&q=' + encodeURIComponent(q), muteHttpExceptions: true, headers: ua }
  ];
  let res = [];
  try { res = UrlFetchApp.fetchAll(reqs); } catch (err) {}
  try {
    const h = res[0] ? res[0].getContentText() : '';
    const parts = h.split('data-type="web"');
    for (let i = 1; i < parts.length && web.length < 6; i++) {
      const b = parts[i].slice(0, 6000);
      const ia = b.indexOf('href="http'); if (ia < 0) continue;
      const u = b.slice(ia + 6, b.indexOf('"', ia + 6)).replace(/&amp;/g, '&'); if (/brave\.com/.test(u)) continue;
      let t = ''; const it = b.indexOf('search-snippet-title');
      if (it >= 0) { const tt = b.indexOf('title="', it); if (tt >= 0 && tt - it < 300) t = b.slice(tt + 7, b.indexOf('"', tt + 7)); }
      let sn = ''; const ic = b.indexOf('class="content');
      if (ic >= 0) { const st = b.indexOf('>', ic) + 1; sn = b.slice(st, b.indexOf('</div>', st)); }
      web.push({ t: strip_(t || u), u: u, s: strip_(sn).slice(0, 400) });
    }
  } catch (err) {}
  try {
    const x = res[1] ? res[1].getContentText() : '';
    const items = XmlService.parse(x).getRootElement().getChild('channel').getChildren('item').slice(0, 6);
    items.forEach(it => news.push({ t: strip_(it.getChildText('title')), u: it.getChildText('link'), d: it.getChildText('pubDate'), f: it.getChildText('source') }));
  } catch (err) {}
  return { ok: true, q: q, web: web, news: news };
}

function doGet(e) {
  if (e && e.parameter && e.parameter.cerca) return out_(cerca_(String(e.parameter.cerca).slice(0, 300)));
  try {
    const c = cfg_();
    const list = rows_(c.sh).filter(o => o.id && String(o.nascosta) !== 'si').map(pub_).reverse();
    return out_({ ok: true, items: list });
  } catch (err) { return out_({ ok: false, error: String(err) }); }
}

function salvaFoto_(c, list, base, max) {
  const foto = [];
  (list || []).slice(0, max).forEach((d, i) => {
    const m = String(d).match(/^data:(image\/(jpeg|png|webp));base64,(.+)$/); if (!m) return;
    const blob = Utilities.newBlob(Utilities.base64Decode(m[3]), m[1], base + '-' + (i + 1) + '.jpg');
    if (blob.getBytes().length > 3000000) return;
    foto.push(c.folder.createFile(blob).getId());
  });
  return foto;
}

function doPost(e) {
  const lock = LockService.getScriptLock(); lock.waitLock(20000);
  try {
    const b = JSON.parse(e.postData.contents || '{}'); const c = cfg_();
    if (b.action === 'add') {
      const id = Utilities.getUuid().slice(0, 8);
      const foto = salvaFoto_(c, b.foto, id, 4);
      const r = { id: id, data: new Date(), categoria: clean_(b.categoria, 40), titolo: clean_(b.titolo, 120), testo: clean_(b.testo, 2000),
        luogo: clean_(b.luogo, 200), lat: Number(b.lat) || '', lng: Number(b.lng) || '', nome: clean_(b.nome, 40) || 'Anonimo',
        foto: foto.join(' '), stato: 'aperta', voti: 0, commenti: '[]', nascosta: '', risposta: '' };
      if (!r.testo && !foto.length) return out_({ ok: false, error: 'Scrivi qualcosa o metti una foto' });
      c.sh.appendRow(COLS.map(k => r[k]));
      return out_({ ok: true, item: pub_(r) });
    }
    const all = rows_(c.sh); const o = all.find(x => x.id === b.id);
    if (!o) return out_({ ok: false, error: 'Segnalazione non trovata' });
    const col = k => COLS.indexOf(k) + 1;
    if (b.action === 'vote') {
      o.voti = (Number(o.voti) || 0) + 1; c.sh.getRange(o._row, col('voti')).setValue(o.voti);
    } else if (b.action === 'comment') {
      const t = clean_(b.testo, 1000); const ff = salvaFoto_(c, b.foto, o.id + '-c' + Date.now(), 2);
      if (!t && !ff.length) return out_({ ok: false, error: 'Commento vuoto' });
      let com = []; try { com = JSON.parse(o.commenti || '[]'); } catch (err) {}
      com.push({ nome: clean_(b.nome, 40) || 'Anonimo', testo: t, foto: ff, data: new Date().toISOString() });
      if (b.risolto && o.stato !== 'risolta') { o.stato = 'segnalata risolta'; c.sh.getRange(o._row, col('stato')).setValue(o.stato); }
      o.commenti = JSON.stringify(com.slice(-200)); c.sh.getRange(o._row, col('commenti')).setValue(o.commenti);
    } else if (b.action === 'admin') {
      if (String(b.pin) !== c.pin) return out_({ ok: false, error: 'PIN sbagliato' });
      if (b.stato) { o.stato = clean_(b.stato, 20); c.sh.getRange(o._row, col('stato')).setValue(o.stato); }
      if (b.risposta != null) { o.risposta = clean_(b.risposta, 1000); c.sh.getRange(o._row, col('risposta')).setValue(o.risposta); }
      if (b.nascondi) { c.sh.getRange(o._row, col('nascosta')).setValue('si'); return out_({ ok: true, hidden: true }); }
    } else return out_({ ok: false, error: 'Azione sconosciuta' });
    return out_({ ok: true, item: pub_(o) });
  } catch (err) { return out_({ ok: false, error: String(err) }); }
  finally { lock.releaseLock(); }
}

function testCerca() { const r = cerca_('prezzo benzina oggi'); Logger.log('web ' + r.web.length + ' ' + JSON.stringify(r.web.slice(0, 2)) + ' news ' + r.news.length); }
