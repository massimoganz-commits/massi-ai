// Ponte tra il sito Massi AI (e le app Soraya/Melodia/Agente Massi) e Gemini.
// La chiave sta nelle Proprietà dello script (GEMINI_API_KEY), mai nel sito e mai nell'app.
//
// CORREZIONI 22/12/2026:
// - gemini-2.5-flash dal 1/12/2026 viene girato da Google a gemini-3.5-flash-lite e i vecchi
//   parametri (thinkingBudget, temperature) sui modelli nuovi possono dare errore 400:
//   qui non si mandano più e i modelli sono quelli attuali, con riserva su più modelli
//   (ogni modello ha la sua quota gratuita separata).
// - Il vero errore di Gemini non viene più buttato via: la risposta contiene codice HTTP,
//   stato, messaggio, se è quota giornaliera e tra quanto riprovare.
// - Meno chiamate: niente riprove a cascata sullo stesso modello; la ricerca Google si
//   prova solo sui primi modelli e senza ricerca si riprova solo se l'errore può dipendere
//   dalla ricerca. I messaggi consecutivi dello stesso ruolo vengono uniti (prima l'app
//   mandava lo schermo a pezzi come tanti messaggi "user" di fila).
// - I nomi dei modelli si possono cambiare senza toccare il codice, dalle Proprietà dello
//   script: GEMINI_MODELS (chat) e GEMINI_MODELS_VELOCI (app, risposte JSON), nomi separati
//   da virgola. Se le proprietà non ci sono valgono gli elenchi qui sotto.
//
// DOPO AVER INCOLLATO QUESTO FILE: Distribuisci > Gestisci distribuzioni > modifica >
// Versione: Nuova versione. Senza questo passaggio l'indirizzo /exec continua a eseguire
// il codice vecchio.
// prima i veloci (2-3 s): Hydrogen ce ne mette 5-8 e per la voce di Soraya è troppo
const MODELS_CHAT = ['gemini-3.5-flash-lite', 'gemini-3.1-flash-lite', 'gemini-4-hydrogen', 'gemini-3.8-flash', 'gemini-2.5-flash-lite'];
const MODELS_VELOCI = ['gemini-3.5-flash-lite', 'gemini-3.1-flash-lite', 'gemini-4-hydrogen', 'gemini-3.8-flash', 'gemini-2.5-flash-lite'];
const SYSTEM = "Sei l'assistente del sito Massi AI, il canale YouTube di Massi con tutorial di intelligenza artificiale in italiano. " +
  "Rispondi sempre in italiano, in modo semplice, cordiale e breve (massimo 6-8 righe), come a un principiante. " +
  "Puoi parlare di qualsiasi argomento. Se la domanda riguarda l'AI, Claude, Claude Code o la programmazione, dai passaggi pratici, uno alla volta. " +
  "Se non sai una cosa o è un fatto recente, dillo invece di inventare. Non chiedere dati personali. " +
  "Se qualcuno vuole parlare con Massi in persona, digli di usare il modulo 'Manda un messaggio' nella sezione Contatti del sito.";

function modelli_(veloce) {
  const p = PropertiesService.getScriptProperties();
  const s = p.getProperty(veloce ? 'GEMINI_MODELS_VELOCI' : 'GEMINI_MODELS') || '';
  const l = s.split(',').map(x => x.trim()).filter(x => /^[a-z0-9.\-]+$/.test(x));
  return l.length ? l : (veloce ? MODELS_VELOCI : MODELS_CHAT);
}

/** L'errore vero di Gemini, in forma leggibile: codice, stato, quota, attesa consigliata. */
function erroreGemini_(model, code, testo) {
  const e = { modello: model, http: code, stato: '', messaggio: '', quotaGiornaliera: false, riprovaTraSecondi: 0 };
  try {
    const j = JSON.parse(testo || '{}');
    const err = j.error || {};
    e.stato = String(err.status || '');
    e.messaggio = String(err.message || '').slice(0, 300);
    (err.details || []).forEach(d => {
      const tipo = String(d['@type'] || '');
      if (tipo.indexOf('QuotaFailure') >= 0) (d.violations || []).forEach(v => {
        if (/PerDay/i.test(String(v.quotaId || ''))) e.quotaGiornaliera = true;
        if (v.quotaId) e.quota = String(v.quotaId).slice(0, 120);
      });
      if (tipo.indexOf('RetryInfo') >= 0) {
        const m = String(d.retryDelay || '').match(/([\d.]+)s/);
        if (m) e.riprovaTraSecondi = Math.ceil(Number(m[1]));
      }
    });
    if (!e.riprovaTraSecondi) {
      const m = e.messaggio.match(/retry in ([\d.]+)s/i);
      if (m) e.riprovaTraSecondi = Math.ceil(Number(m[1]));
    }
    if (/per day|daily|quota.*exceed/i.test(e.messaggio) && code === 429 && /PerDay/i.test(e.quota || '')) e.quotaGiornaliera = true;
  } catch (_) {
    e.messaggio = String(testo || '').replace(/<[^>]*>/g, ' ').replace(/\s+/g, ' ').trim().slice(0, 200);
  }
  return e;
}

function doPost(e) {
  try {
    // contatore a ore piene: prima la scadenza si allungava a ogni richiesta e il conteggio
    // poteva restare sopra il limite per molto più di un'ora
    const cache = CacheService.getScriptCache();
    const ora = 'n_' + Math.floor(Date.now() / 3600000);
    const n = Number(cache.get(ora) || 0);
    if (n > 600) return out({ ok: false, error: 'troppe richieste', http: 429, stato: 'LIMITE_SERVER', quotaGiornaliera: false, riprovaTraSecondi: 3600 - Math.floor((Date.now() % 3600000) / 1000) });
    cache.put(ora, String(n + 1), 3700);

    let body;
    try { body = JSON.parse((e && e.postData && e.postData.contents) || '{}'); }
    catch (_) { return out({ ok: false, error: 'richiesta non valida', http: 400, stato: 'JSON_NON_VALIDO' }); }
    const key = PropertiesService.getScriptProperties().getProperty('GEMINI_API_KEY');
    if (body.action === 'tts') return out(typeof tts === 'function' ? tts(key, body) : { ok: false, error: 'funzione tts non presente nel progetto Apps Script', http: 501, stato: 'MANCA_TTS' });
    if (body.action) return out(typeof pro === 'function' ? pro(body) : { ok: false, error: 'funzione pro non presente nel progetto Apps Script', http: 501, stato: 'MANCA_PRO' });
    if (!key) return out({ ok: false, error: 'chiave mancante nelle Proprietà dello script', http: 500, stato: 'CHIAVE_MANCANTE' });

    const veloce = !!(body.veloce || body.json);
    const tettoMessaggio = veloce ? 9500 : 4000;
    // unisco i messaggi consecutivi dello stesso ruolo: Gemini vuole ruoli alternati
    const msgs = [];
    (Array.isArray(body.messages) ? body.messages : []).slice(-10).forEach(m => {
      const ruolo = m.role === 'user' ? 'user' : 'model';
      const parti = [];
      if (m.img && String(m.img).length < 4000000) parti.push({ inline_data: { mime_type: 'image/jpeg', data: String(m.img) } });
      // vocali (diario di Miao): solo formati audio, massimo circa 90 secondi in wav 16 kHz
      if (m.audio && String(m.audio).length < 4200000 && /^audio\/(wav|mp3|mpeg|ogg|aac|flac|mp4)$/.test(String(m.mime || ''))) parti.push({ inline_data: { mime_type: String(m.mime), data: String(m.audio) } });
      const t = String(m.text || '').slice(0, tettoMessaggio);
      if (t) parti.push({ text: t });
      if (!parti.length) return;
      const ultimo = msgs[msgs.length - 1];
      if (ultimo && ultimo.role === ruolo) ultimo.parts = ultimo.parts.concat(parti);
      else msgs.push({ role: ruolo, parts: parti });
    });
    if (!msgs.length || msgs[msgs.length - 1].role !== 'user') return out({ ok: false, error: 'nessuna domanda', http: 400, stato: 'NESSUNA_DOMANDA' });

    const sys = (typeof body.system === 'string' && body.system.trim()) ? body.system.slice(0, 6000) : SYSTEM;
    // niente temperature/thinkingConfig: sui modelli nuovi sono rimossi o cambiati e
    // possono far fallire la richiesta con 400; i Flash-Lite di suo ragionano al minimo
    const gen = { maxOutputTokens: body.passo ? 600 : (body.json ? 2000 : 900) };
    if (body.json) gen.responseMimeType = 'application/json';
    const payload = { systemInstruction: { parts: [{ text: sys }] }, contents: msgs, generationConfig: gen };

    const modelli = modelli_(veloce);
    const tentativi = [];
    // search: cerca su Google per notizie e fatti di oggi (mai con JSON).
    // La ricerca si prova solo sui primi due modelli: se fallisce per quota o modello
    // inesistente, riprovare senza ricerca sullo stesso modello sprecherebbe solo quota.
    const conRicerca = !!(body.search && !body.json);
    let serr = '';
    const prova = (model, useSearch) => {
      if (useSearch) payload.tools = [{ google_search: {} }]; else delete payload.tools;
      let r;
      try {
        r = UrlFetchApp.fetch('https://generativelanguage.googleapis.com/v1beta/models/' + model + ':generateContent', {
          method: 'post', contentType: 'application/json', muteHttpExceptions: true,
          headers: { 'x-goog-api-key': key }, payload: JSON.stringify(payload)
        });
      } catch (err) {
        tentativi.push({ modello: model, http: 0, stato: 'RETE', messaggio: String(err && err.message || err).slice(0, 200) });
        return null;
      }
      const code = r.getResponseCode();
      const testo = r.getContentText();
      if (code === 200) {
        let j;
        try { j = JSON.parse(testo); } catch (_) { tentativi.push({ modello: model, http: 200, stato: 'RISPOSTA_NON_JSON', messaggio: testo.slice(0, 160) }); return null; }
        const c = (j.candidates || [])[0] || {};
        const text = ((c.content || {}).parts || []).filter(p => !p.thought).map(p => p.text || '').join('').trim();
        if (text) {
          const src = ((c.groundingMetadata || {}).groundingChunks || []).map(g => g.web && { t: g.web.title, u: g.web.uri }).filter(Boolean).slice(0, 4);
          return src.length ? { ok: true, text: text, sources: src, model: model } : { ok: true, text: text, model: model, serr: serr || undefined };
        }
        const motivo = c.finishReason || (j.promptFeedback && j.promptFeedback.blockReason) || 'VUOTA';
        tentativi.push({ modello: model, http: 200, stato: String(motivo), messaggio: 'risposta vuota (' + motivo + ')' });
        return null;
      }
      const err = erroreGemini_(model, code, testo);
      tentativi.push(err);
      if (useSearch) serr = model + ' ' + code + ' ' + (err.stato || err.messaggio).slice(0, 120);
      return null;
    };

    if (conRicerca) {
      for (const model of modelli.slice(0, 2)) {
        const r = prova(model, true);
        if (r) return out(r);
        const ultimo = tentativi[tentativi.length - 1];
        // 400 con la ricerca può essere lo strumento non supportato: vale la pena
        // riprovare lo stesso modello senza ricerca, una volta sola
        if (ultimo && ultimo.http === 400) { const r2 = prova(model, false); if (r2) return out(r2); }
      }
      // senza ricerca: salto i modelli già falliti per quota/modello/permessi
      const bruciati = {};
      tentativi.forEach(t => { if (t.http === 429 || t.http === 403 || t.http === 404) bruciati[t.modello] = true; });
      for (const model of modelli) {
        if (bruciati[model]) continue;
        if (tentativi.some(t => t.modello === model && t.http === 200)) continue;
        const r = prova(model, false);
        if (r) return out(r);
      }
    } else {
      for (const model of modelli) {
        const r = prova(model, false);
        if (r) return out(r);
      }
    }

    const ultimo = tentativi[tentativi.length - 1] || { http: 0, stato: '', messaggio: '' };
    const giornaliera = tentativi.length > 0 && tentativi.every(t => t.quotaGiornaliera);
    return out({
      ok: false,
      error: 'gemini non risponde',
      http: ultimo.http,
      stato: ultimo.stato,
      dettaglio: ultimo.messaggio,
      quotaGiornaliera: giornaliera,
      riprovaTraSecondi: giornaliera ? 0 : Math.max.apply(null, tentativi.map(t => t.riprovaTraSecondi || 0).concat([0])),
      tentativi: tentativi
    });
  } catch (err) {
    return out({ ok: false, error: 'errore del server', http: 500, stato: 'ERRORE_SERVER', dettaglio: String(err && err.message || err).slice(0, 200) });
  }
}

// Voce naturale di Gemini senza chiave nel telefono: restituisce audio PCM in base64
// 25/12/2026: i modelli 2.5 li ha spenti Google; nei 3.8 il testo si legge alla lettera, il modo di parlare va a parte
const TTS = ['gemini-3.8-flash-tts', 'gemini-3.8-flash-lite-tts'];
function dividi(t) {
  let i = t.indexOf('#### TRASCRIZIONE\n');
  if (i >= 0) return [t.slice(i + 18), t.slice(0, i).replace(/#+ NOTE DI REGIA\s*/, '').trim()];
  const m = /^Leggi ([^:]{3,300}): ([\s\S]+)$/.exec(t);
  return m ? [m[2], m[1]] : [t, 'in italiano, naturale'];
}
function tts(key, b) {
  if (!key) return { error: 'chiave mancante' };
  const text = String(b.text || '').slice(0, 2500);
  if (!text) return { error: 'niente da dire' };
  const voice = /^[A-Za-z]{3,20}$/.test(b.voice || '') ? b.voice : 'Aoede';
  const d = dividi(text);
  let last = '';
  for (const model of TTS) {
    const r = UrlFetchApp.fetch('https://generativelanguage.googleapis.com/v1beta/models/' + model + ':generateContent', {
      method: 'post', contentType: 'application/json', muteHttpExceptions: true, headers: { 'x-goog-api-key': key },
      payload: JSON.stringify({ contents: [{ role: 'user', parts: [{ text: d[0], speech_metadata: { style: d[1] } }] }], generationConfig: { responseModalities: ['AUDIO'], speechConfig: { voiceConfig: { voice: voice } } } })
    });
    last = String(r.getResponseCode());
    if (r.getResponseCode() !== 200) continue;
    const f = findAudio(JSON.parse(r.getContentText()));
    if (f) return { audio: f.data, mime: f.mime || 'audio/L16;rate=24000' };
  }
  return { error: 'voce non disponibile ' + last };
}

function doGet() { return out({ ok: true }); }

function out(o) {
  return ContentService.createTextOutput(JSON.stringify(o)).setMimeType(ContentService.MimeType.JSON);
}

// ================= MELODIA PRO =================
// Crediti per codice (1 credito = 1 canzone Lyria). Proprietà dello script usate:
//   GEMINI_API_KEY  — chiave Gemini con fatturazione attiva (Lyria è a pagamento: circa 0,08 $ a canzone)
//   STRIPE_SECRET   — chiave segreta Stripe (sk_live_... o sk_test_...) per verificare i pagamenti
// I codici stanno nelle proprietà come  PRO_<codice> = crediti rimasti.
const PACKS = { 199: 10, 499: 40, 999: 100 }; // centesimi pagati -> canzoni
const LYRIA = ['lyria-3-pro-preview', 'lyria-3.5'];

function pro(b) {
  const P = PropertiesService.getScriptProperties();
  const code = String(b.code || '').toUpperCase().replace(/[^A-Z0-9]/g, '').slice(0, 16);
  if (b.action === 'credits') {
    const c = code && P.getProperty('PRO_' + code);
    return c == null ? { error: 'codice non valido' } : { credits: Number(c) };
  }
  if (b.action === 'redeem') return redeem(P, String(b.session || ''));
  if (b.action === 'lyria') {
    const lock = LockService.getScriptLock(); lock.waitLock(10000);
    let c;
    try {
      c = code ? Number(P.getProperty('PRO_' + code)) : NaN;
      if (!(c > 0)) return { error: code && !isNaN(c) ? 'crediti finiti' : 'codice non valido' };
      P.setProperty('PRO_' + code, String(c - 1));
    } finally { lock.releaseLock(); }
    const r = lyria(P.getProperty('GEMINI_API_KEY'), String(b.prompt || '').slice(0, 4000));
    if (r.error) { P.setProperty('PRO_' + code, String(Number(P.getProperty('PRO_' + code)) + 1)); return r; } // credito restituito
    r.credits = c - 1; return r;
  }
  return { error: 'azione sconosciuta' };
}

function lyria(key, prompt) {
  if (!key) return { error: 'chiave mancante' };
  let last = '';
  for (const model of LYRIA) {
    const r = UrlFetchApp.fetch('https://generativelanguage.googleapis.com/v1beta/interactions', {
      method: 'post', contentType: 'application/json', muteHttpExceptions: true,
      headers: { 'x-goog-api-key': key }, payload: JSON.stringify({ model: model, input: prompt })
    });
    last = r.getResponseCode() + ' ' + r.getContentText().slice(0, 200);
    if (r.getResponseCode() !== 200) continue;
    const found = findAudio(JSON.parse(r.getContentText()));
    if (found) return { audio: found.data, mime: found.mime || 'audio/mpeg', model: model };
  }
  return { error: 'Lyria non risponde: ' + last };
}

function findAudio(o) {
  if (!o || typeof o !== 'object') return null;
  if (o.type === 'audio' && typeof o.data === 'string') return { data: o.data, mime: o.mime_type || o.mimeType };
  if (o.inlineData && /audio/.test(o.inlineData.mimeType || '')) return { data: o.inlineData.data, mime: o.inlineData.mimeType };
  for (const k in o) { const f = findAudio(o[k]); if (f) return f; }
  return null;
}

function redeem(P, session) {
  if (!/^cs_[A-Za-z0-9_]+$/.test(session)) return { error: 'pagamento non trovato' };
  const done = P.getProperty('SES_' + session);
  if (done) return { code: done, credits: Number(P.getProperty('PRO_' + done)) };
  const sk = P.getProperty('STRIPE_SECRET'); if (!sk) return { error: 'pagamenti non ancora attivi' };
  const r = UrlFetchApp.fetch('https://api.stripe.com/v1/checkout/sessions/' + session, { headers: { Authorization: 'Bearer ' + sk }, muteHttpExceptions: true });
  if (r.getResponseCode() !== 200) return { error: 'pagamento non trovato' };
  const s = JSON.parse(r.getContentText());
  if (s.payment_status !== 'paid') return { error: 'pagamento non completato' };
  const n = PACKS[s.amount_total] || Math.floor(s.amount_total / 10);
  const code = newCode(P);
  P.setProperty('PRO_' + code, String(n)); P.setProperty('SES_' + session, code);
  return { code: code, credits: n };
}

function newCode(P) {
  const A = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789'; let c;
  do { c = ''; for (let i = 0; i < 8; i++) c += A[Math.floor(Math.random() * A.length)]; } while (P.getProperty('PRO_' + c));
  return c;
}

// Da lanciare a mano dall'editor per regalare canzoni (es. a Massi stesso): scrive il codice nel registro.
function creaCodiceRegalo() { const P = PropertiesService.getScriptProperties(); const c = newCode(P); P.setProperty('PRO_' + c, '20'); Logger.log('Codice Melodia Pro: ' + c + ' (20 canzoni)'); }
