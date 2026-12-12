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
    if (n > 400) return out({ error: 'troppe richieste' });
    cache.put('n', String(n + 1), 3600);

    const body = JSON.parse((e && e.postData && e.postData.contents) || '{}');
    const msgs = (body.messages || []).slice(-10).map(m => ({
      role: m.role === 'user' ? 'user' : 'model',
      parts: [{ text: String(m.text || '').slice(0, 1500) }]
    }));
    if (!msgs.length || msgs[msgs.length - 1].role !== 'user') return out({ error: 'nessuna domanda' });

    const key = PropertiesService.getScriptProperties().getProperty('GEMINI_API_KEY');
    if (!key) return out({ error: 'chiave mancante' });

    const sys = (typeof body.system === 'string' && body.system.trim()) ? body.system.slice(0, 3000) : SYSTEM;
    const payload = { systemInstruction: { parts: [{ text: sys }] }, contents: msgs, generationConfig: { maxOutputTokens: 700, temperature: 0.7, thinkingConfig: { thinkingBudget: 0 } } };
    for (const model of MODELS) {
      const r = UrlFetchApp.fetch('https://generativelanguage.googleapis.com/v1beta/models/' + model + ':generateContent', {
        method: 'post', contentType: 'application/json', muteHttpExceptions: true,
        headers: { 'x-goog-api-key': key }, payload: JSON.stringify(payload)
      });
      if (r.getResponseCode() === 200) {
        const j = JSON.parse(r.getContentText());
        const t = (((j.candidates || [])[0] || {}).content || {}).parts || [];
        const text = t.map(p => p.text || '').join('').trim();
        if (text) return out({ text: text });
      }
    }
    return out({ error: 'gemini non risponde' });
  } catch (err) {
    return out({ error: 'errore' });
  }
}

function doGet() { return out({ ok: true }); }

function out(o) {
  return ContentService.createTextOutput(JSON.stringify(o)).setMimeType(ContentService.MimeType.JSON);
}
