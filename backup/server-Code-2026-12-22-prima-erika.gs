// Ponte tra il sito Massi AI (e le app Soraya/Melodia) e Gemini. Risposte veloci: niente 'ragionamento' lungo. La chiave sta nelle Proprietà dello script (GEMINI_API_KEY), mai nel sito.
const MODELS = ['gemini-2.5-flash', 'gemini-flash-lite-latest', 'gemini-flash-latest'];
const SYSTEM = "Sei l'assistente del sito Massi AI, il canale YouTube di Massi con tutorial di intelligenza artificiale in italiano. " +
  "Rispondi sempre in italiano, in modo semplice, cordiale e breve (massimo 6-8 righe), come a un principiante. " +
  "Puoi parlare di qualsiasi argomento. Se la domanda riguarda l'AI, Claude, Claude Code o la programmazione, dai passaggi pratici, uno alla volta. " +
  "Se non sai una cosa o è un fatto recente, dillo invece di inventare. Non chiedere dati personali. " +
  "Se qualcuno vuole parlare con Massi in persona, digli di usare il modulo 'Manda un messaggio' nella sezione Contatti del sito.";

function doPost(e) {
  try {
    const cache = CacheService.getScriptCache();
    const n = Number(cache.get('n') || 0);
    if (n > 600) return out({ error: 'troppe richieste' });
    cache.put('n', String(n + 1), 3600);

    const body = JSON.parse((e && e.postData && e.postData.contents) || '{}');
    const key = PropertiesService.getScriptProperties().getProperty('GEMINI_API_KEY');
    if (body.action === 'tts') return out(tts(key, body));
    if (body.action) return out(pro(body));
    // img: foto in base64 (jpeg) da analizzare, per Scatto e Soraya
    const msgs = (body.messages || []).slice(-10).map(m => {
      const parts = [{ text: String(m.text || '').slice(0, 4000) }];
      if (m.img && String(m.img).length < 4000000) parts.unshift({ inline_data: { mime_type: 'image/jpeg', data: String(m.img) } });
      return { role: m.role === 'user' ? 'user' : 'model', parts: parts };
    });
    if (!msgs.length || msgs[msgs.length - 1].role !== 'user') return out({ error: 'nessuna domanda' });
    if (!key) return out({ error: 'chiave mancante' });

    const sys = (typeof body.system === 'string' && body.system.trim()) ? body.system.slice(0, 6000) : SYSTEM;
    const gen = { maxOutputTokens: body.json ? 2000 : 900, temperature: 0.7, thinkingConfig: { thinkingBudget: 0 } };
    if (body.json) gen.responseMimeType = 'application/json';
    const payload = { systemInstruction: { parts: [{ text: sys }] }, contents: msgs, generationConfig: gen };
    // search: cerca su Google per notizie e fatti di oggi
    const tries = body.search && !body.json ? [true, false] : [false];
    let serr = '';
    for (const useSearch of tries) {
      if (useSearch) payload.tools = [{ google_search: {} }]; else delete payload.tools;
      for (const model of MODELS) {
        const r = UrlFetchApp.fetch('https://generativelanguage.googleapis.com/v1beta/models/' + model + ':generateContent', {
          method: 'post', contentType: 'application/json', muteHttpExceptions: true,
          headers: { 'x-goog-api-key': key }, payload: JSON.stringify(payload)
        });
        if (r.getResponseCode() !== 200 && useSearch) serr = model + ' ' + r.getResponseCode() + ' ' + r.getContentText().slice(0, 160);
        if (r.getResponseCode() === 200) {
          const j = JSON.parse(r.getContentText());
          const c = (j.candidates || [])[0] || {};
          const text = ((c.content || {}).parts || []).map(p => p.text || '').join('').trim();
          if (text) {
            const src = ((c.groundingMetadata || {}).groundingChunks || []).map(g => g.web && { t: g.web.title, u: g.web.uri }).filter(Boolean).slice(0, 4);
            return out(src.length ? { text: text, sources: src, model: model } : { text: text, model: model, serr: serr || undefined });
          }
        }
      }
    }
    return out({ error: 'gemini non risponde' });
  } catch (err) {
    return out({ error: 'errore' });
  }
}

// Voce naturale di Gemini senza chiave nel telefono: restituisce audio PCM in base64
const TTS = ['gemini-2.5-flash-preview-tts', 'gemini-2.5-pro-preview-tts'];
function tts(key, b) {
  if (!key) return { error: 'chiave mancante' };
  const text = String(b.text || '').slice(0, 2500);
  if (!text) return { error: 'niente da dire' };
  const voice = /^[A-Za-z]{3,20}$/.test(b.voice || '') ? b.voice : 'Aoede';
  let last = '';
  for (const model of TTS) {
    const r = UrlFetchApp.fetch('https://generativelanguage.googleapis.com/v1beta/models/' + model + ':generateContent', {
      method: 'post', contentType: 'application/json', muteHttpExceptions: true, headers: { 'x-goog-api-key': key },
      payload: JSON.stringify({ contents: [{ parts: [{ text: text }] }], generationConfig: { responseModalities: ['AUDIO'], speechConfig: { voiceConfig: { prebuiltVoiceConfig: { voiceName: voice } } } } })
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
