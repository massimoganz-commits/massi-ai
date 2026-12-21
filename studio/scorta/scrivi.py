#!/usr/bin/env python3
"""SCORTA DEI CANALI — scrive i testi dei nuovi Short con un'altra intelligenza artificiale (non Claude),
così i canali vanno avanti anche quando il limite di Claude è finito.

Quale AI usa (la prima disponibile):
  1. GEMINI_API_KEY  -> Gemini (gratis)
  2. OLLAMA=1        -> Ollama sul PC di Massi (http://localhost:11434, modello in OLLAMA_MODEL)
  3. GITHUB_TOKEN    -> GitHub Models (gratis dentro GitHub Actions, nessuna chiave da dare)

Uso:  python3 studio/scorta/scrivi.py [quanti_per_canale]
Crea studio/jobs/scorta-AAAAMMGG-canale-N.json e scrive la lista in studio/render/coda-scorta.txt.
Poi i video si montano con:  python3 studio/render/render.py $(cat studio/render/coda-scorta.txt)
"""
import datetime, glob, json, os, re, sys, urllib.request

RADICE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
JOBS = os.path.join(RADICE, "jobs")

CANALI = {
    "Ottavio e Peppino": ("ottavio", "Curiosità scientifiche spiegate in modo semplice: Peppino non ci crede, Ottavio spiega con dati veri. Tono simpatico, per adulti curiosi. Usa speaker 'Ottavio' e 'Peppino' alternati."),
    "Massi AI": ("massiai", "Trucchi pratici e gratis con l'intelligenza artificiale per la vita di tutti i giorni (spesa, casa, lavoro, telefono). Concreto, passo per passo."),
    "Fuori Servizio": ("fuoriservizio", "Truffe vere e attuali in Italia (SMS, telefonate, email, social, siti falsi): come riconoscerle e cosa fare. Solo cose reali e verificabili, consigli ufficiali (Polizia Postale)."),
    "Pensieri di Massi": ("pensieri", "Riflessioni brevi e sincere sulla vita quotidiana, gentilezza, gratitudine, piccole abitudini; se citi uno studio deve essere vero e famoso. Tono caldo, mai predica."),
    "Ricette a 5 Euro": ("ricette", "Ricette italiane economiche, ingredienti con prezzo indicativo e totale sotto 5 euro per 4 persone, passaggi chiari. Aggiungi 'card' con la spesa nella seconda scena."),
    "Pandoro e Ultimo": ("pandoro", "Curiosità vere sui gatti raccontate dai due gatti Pandoro e Ultimo. Simpatico. Usa SOLO foto locali gatti/g00.jpg ... gatti/g15.jpg nel campo 'local' (niente 'q')."),
    "AI Smontata": ("smontata", "Smonta con calma le promesse esagerate sull'intelligenza artificiale (guadagni facili, 'fa tutto da sola', app miracolose): cosa è vero, cosa no, come verificare."),
}

REGOLE = """Scrivi UN solo video Short in italiano (35-50 secondi parlati) per il canale YouTube indicato.
Rispondi SOLO con un oggetto JSON valido, senza testo prima o dopo, con questi campi:
{"title": "...max 90 caratteri, chiaro, niente clickbait falso...",
 "hook": "2-4 parole forti per l'apertura",
 "outroText": "una domanda sincera o una riga discreta per la fine (nessuna richiesta di iscriversi)",
 "description": "2-3 righe di descrizione onesta + 3-5 hashtag",
 "scenes": [ {"say": "frase parlata (max 30 parole)", "q": "2-4 parole in INGLESE per cercare una foto su Wikimedia Commons (oggetti o luoghi, MAI persone riconoscibili)", "pan": 1}, ... ]}
Da 4 a 6 scene, "pan" alterna 1 e -1. Fatti solo veri e verificabili: se non sei sicuro di un numero non scriverlo.
Niente argomenti già fatti (lista sotto)."""


def chiedi(prompt):
    if os.environ.get("GEMINI_API_KEY"):
        u = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=" + os.environ["GEMINI_API_KEY"]
        b = {"contents": [{"parts": [{"text": prompt}]}], "generationConfig": {"responseMimeType": "application/json", "temperature": 0.9}}
        r = json.loads(urllib.request.urlopen(urllib.request.Request(u, json.dumps(b).encode(), {"Content-Type": "application/json"}), timeout=120).read())
        return r["candidates"][0]["content"]["parts"][0]["text"], "Gemini"
    if os.environ.get("OLLAMA"):
        m = os.environ.get("OLLAMA_MODEL", "qwen2.5:7b")
        b = {"model": m, "prompt": prompt, "stream": False, "format": "json"}
        r = json.loads(urllib.request.urlopen(urllib.request.Request("http://localhost:11434/api/generate", json.dumps(b).encode(), {"Content-Type": "application/json"}), timeout=600).read())
        return r["response"], "Ollama " + m
    if os.environ.get("GITHUB_TOKEN"):
        m = os.environ.get("MODELLO", "openai/gpt-4.1-mini")
        b = {"model": m, "messages": [{"role": "user", "content": prompt}], "temperature": 0.9, "response_format": {"type": "json_object"}}
        h = {"Content-Type": "application/json", "Accept": "application/vnd.github+json", "X-GitHub-Api-Version": "2022-11-28",
             "User-Agent": "massi-ai-scorta", "Authorization": "Bearer " + os.environ["GITHUB_TOKEN"]}
        r, raw = None, b""
        for url, mod in (("https://models.github.ai/inference/chat/completions", m), ("https://models.inference.ai.azure.com/chat/completions", m.split("/")[-1])):
            b["model"] = mod
            raw = urllib.request.urlopen(urllib.request.Request(url, json.dumps(b).encode(), h), timeout=120).read()
            try: r = json.loads(raw); break
            except Exception: print("non JSON da", url, raw[:120])
        if r is None: raise RuntimeError("GitHub Models non risponde: " + raw[:200].decode("utf-8", "replace"))
        return r["choices"][0]["message"]["content"], "GitHub Models " + m
    sys.exit("Nessuna AI disponibile: imposta GEMINI_API_KEY, oppure OLLAMA=1, oppure GITHUB_TOKEN")


def pulito(t):
    t = t.strip()
    t = re.sub(r"^```(json)?|```$", "", t, flags=re.M).strip()
    return json.loads(t[t.find("{"): t.rfind("}") + 1])


def main():
    n_per = int(sys.argv[1]) if len(sys.argv) > 1 else 1
    oggi = datetime.date.today().strftime("%Y%m%d")
    coda, foglio = [], []
    for canale, (pref, stile) in CANALI.items():
        vecchi = sorted(glob.glob(os.path.join(JOBS, pref + "-*.json")) + glob.glob(os.path.join(JOBS, "scorta-*-" + pref + "-*.json")), key=os.path.getmtime)
        if not vecchi:
            print("salto", canale, "(nessun esempio)"); continue
        base = json.load(open(vecchi[-1]))
        fatti = []
        for f in vecchi:
            try: fatti.append(json.load(open(f)).get("title", ""))
            except Exception: pass
        for k in range(n_per):
            prompt = f"{REGOLE}\n\nCANALE: {canale}\nSTILE: {stile}\n\nGIÀ FATTI:\n- " + "\n- ".join(fatti[-40:]) + \
                     "\n\nESEMPIO DI SCENE DEL CANALE (stesso formato):\n" + json.dumps(base["scenes"][:2], ensure_ascii=False)
            for tentativo in range(3):
                testo = ""
                try:
                    testo, ai = chiedi(prompt); j = pulito(testo)
                    sc = [s for s in j.get("scenes", []) if s.get("say")]
                    assert 4 <= len(sc) <= 7 and j.get("title")
                    break
                except Exception as e:
                    print("riprovo", canale, repr(e)[:300], "| risposta:", str(testo)[:300]); j = None
                    if hasattr(e, "read"): print("HTTP:", e.read()[:500])
            if not j:
                print("NON FATTO", canale); continue
            for i, s in enumerate(sc):
                s["pan"] = 1 if i % 2 == 0 else -1
                if pref == "pandoro" and not s.get("local"): s["local"] = f"gatti/g{(i * 3 + k) % 16:02d}.jpg"
                if not s.get("local") and not s.get("q"): s["q"] = "abstract background"
                for x in ("file", "prompt"): s.pop(x, None)
            slug = re.sub(r"[^a-z0-9]+", "-", j["title"].lower())[:40].strip("-")
            nome = f"scorta-{oggi}-{pref}-{k + 1}-{slug}"
            job = {kk: base[kk] for kk in ("channel", "accent", "voice", "tts", "words", "outro") if kk in base}
            job.update({"file": nome, "title": j["title"][:95], "hook": j.get("hook", ""), "outroText": j.get("outroText", ""), "scenes": sc})
            if not job["hook"]: job.pop("hook")
            p = os.path.join(JOBS, nome + ".json")
            json.dump(job, open(p, "w"), ensure_ascii=False, indent=1)
            coda.append("studio/jobs/" + nome + ".json")
            foglio.append(f"## {canale}\n**Titolo:** {job['title']}\n\n**Descrizione:**\n{j.get('description', '')}\n\n"
                          "Dichiarazione: questo video usa l'intelligenza artificiale (voce sintetica).\n\n"
                          f"File: {nome}.mp4 — non per bambini, contenuti alterati Sì. Testo scritto da {ai}: dare un'occhiata ai fatti prima di programmare.\n")
            print("SCRITTO", canale, "->", job["title"], "(" + ai + ")")
    open(os.path.join(RADICE, "render", "coda-scorta.txt"), "w").write("\n".join(coda) + "\n")
    os.makedirs("out", exist_ok=True)
    open("out/da-programmare-scorta.md", "w").write("# Scorta dei canali — " + oggi + "\n\n" + "\n---\n".join(foglio))


if __name__ == "__main__":
    main()
