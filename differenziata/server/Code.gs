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
  try {
    const h = UrlFetchApp.fetch('https://search.brave.com/search?source=web&q=' + encodeURIComponent(q), { muteHttpExceptions: true, headers: ua }).getContentText();
    h.split('data-type="web"').slice(1).forEach(b => {
      if (web.length >= 6) return;
      const a = b.match(/<a[^>]+href="(https?:\/\/[^"]+)"/); if (!a || /brave\.com/.test(a[1])) return;
      const t = b.match(/search-snippet-title[^"]*"[^>]*title="([^"]+)"/) || b.match(/search-snippet-title[^>]*>([\s\S]*?)<\/div>/);
      const s = b.match(/class="content[^"]*"[^>]*>([\s\S]*?)<\/div>/);
      web.push({ t: strip_(t ? t[1] : a[1]), u: a[1].replace(/&amp;/g, '&'), s: strip_(s ? s[1] : '').replace(/<!--[\s\S]*?-->/g, '').slice(0, 400) });
    });
  } catch (err) {}
  if (web.length < 3) try {
    const h = UrlFetchApp.fetch('https://html.duckduckgo.com/html/?kl=it-it&q=' + encodeURIComponent(q), { muteHttpExceptions: true, headers: ua }).getContentText();
    const re = /<a[^>]+class="result__a"[^>]+href="([^"]+)"[^>]*>([\s\S]*?)<\/a>[\s\S]*?class="result__snippet"[^>]*>([\s\S]*?)<\/a>/g; let m;
    while ((m = re.exec(h)) && web.length < 6) {
      let u = m[1]; const g = u.match(/uddg=([^&]+)/); if (g) u = decodeURIComponent(g[1]); if (u.indexOf('//') === 0) u = 'https:' + u;
      if (/duckduckgo\.com\/y\.js/.test(u)) continue;
      web.push({ t: strip_(m[2]), u: u, s: strip_(m[3]) });
    }
  } catch (err) {}
  if (web.length < 3) try {
    const h = UrlFetchApp.fetch('https://www.bing.com/search?setlang=it&cc=IT&q=' + encodeURIComponent(q), { muteHttpExceptions: true, headers: ua }).getContentText();
    const blocks = h.split('<li class="b_algo"').slice(1);
    blocks.forEach(b => { if (web.length >= 6) return;
      const a = b.match(/<h2[^>]*>\s*<a[^>]+href="([^"]+)"[^>]*>([\s\S]*?)<\/a>/); if (!a) return;
      const p = b.match(/<p[^>]*>([\s\S]*?)<\/p>/) || b.match(/class="b_caption"[^>]*>([\s\S]*?)<\/div>/);
      let u = a[1].replace(/&amp;/g, '&'); const g = u.match(/[?&]u=a1([^&]+)/); if (g) { try { u = Utilities.newBlob(Utilities.base64DecodeWebSafe(g[1] + '==='.slice((g[1].length + 3) % 4))).getDataAsString(); } catch (err) {} }
      web.push({ t: strip_(a[2]), u: u, s: strip_(p ? p[1] : '') });
    });
  } catch (err) {}
  if (web.length < 3) try {
    const h = UrlFetchApp.fetch('https://www.mojeek.com/search?lb=it&q=' + encodeURIComponent(q), { muteHttpExceptions: true, headers: ua }).getContentText();
    const re = /<a class="ob" href="([^"]+)"[^>]*>[\s\S]*?<h2><a[^>]*>([\s\S]*?)<\/a><\/h2>[\s\S]*?<p class="s">([\s\S]*?)<\/p>/g; let m;
    while ((m = re.exec(h)) && web.length < 6) web.push({ t: strip_(m[2]), u: m[1], s: strip_(m[3]) });
  } catch (err) {}
  try {
    const x = UrlFetchApp.fetch('https://news.google.com/rss/search?hl=it&gl=IT&ceid=IT:it&q=' + encodeURIComponent(q), { muteHttpExceptions: true, headers: ua }).getContentText();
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

function doPost(e) {
  const lock = LockService.getScriptLock(); lock.waitLock(20000);
  try {
    const b = JSON.parse(e.postData.contents || '{}'); const c = cfg_();
    if (b.action === 'add') {
      const id = Utilities.getUuid().slice(0, 8);
      const foto = [];
      (b.foto || []).slice(0, 4).forEach((d, i) => {
        const m = String(d).match(/^data:(image\/(jpeg|png|webp));base64,(.+)$/); if (!m) return;
        const blob = Utilities.newBlob(Utilities.base64Decode(m[3]), m[1], id + '-' + (i + 1) + '.jpg');
        if (blob.getBytes().length > 3000000) return;
        const f = c.folder.createFile(blob); foto.push(f.getId());
      });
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
      const t = clean_(b.testo, 1000); if (!t) return out_({ ok: false, error: 'Commento vuoto' });
      let com = []; try { com = JSON.parse(o.commenti || '[]'); } catch (err) {}
      com.push({ nome: clean_(b.nome, 40) || 'Anonimo', testo: t, data: new Date().toISOString() });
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
