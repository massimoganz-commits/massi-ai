# Istruzioni per le altre AI (Codex, Gemini CLI, OpenCode, Ollama) — canali YouTube di Massi

Quando il limite di Claude è finito, sei tu a mandare avanti i canali. Parla in italiano, risposte brevi.

## Canali (mai toccare il canale personale "massimo m")
Ottavio e Peppino, Massi AI, Fuori Servizio, Pensieri di Massi, Ricette a 5 Euro, Pandoro e Ultimo, AI Smontata, Il Signore dei Draghi.
Obiettivo: un video al giorno per canale, programmato in anticipo.

## Come si fa un nuovo Short
1. Scrivi i testi con la scorta (usa l'AI che hai):
   - con Ollama sul PC:  `OLLAMA=1 OLLAMA_MODEL=qwen2.5:7b python3 studio/scorta/scrivi.py 1`
   - con Gemini:         `GEMINI_API_KEY=... python3 studio/scorta/scrivi.py 1`
   Oppure scrivi tu a mano un file `studio/jobs/NOME.json` copiando il formato di uno dei file che ci sono già.
2. Monta i video: `python3 studio/render/render.py $(cat studio/render/coda-scorta.txt)` (serve ffmpeg, `pip install edge-tts pillow`).
   In alternativa fai commit e push dei job e aggiungili a `studio/render/coda.txt`: GitHub li monta da solo (workflow "Video Short", video nella release video-N).
3. Guarda i fotogrammi prima di caricare: niente persone riconoscibili, niente foto sbagliate.
4. Il foglio con titoli e descrizioni è `out/da-programmare-scorta.md`.

In più, ogni domenica alle 7 GitHub fa da solo 1 Short per canale (workflow "Scorta canali", release scorta-N).

## Regole dei video
- Fatti veri e verificabili; se non sei sicuro, non scriverlo.
- Nessuna richiesta di iscriversi all'inizio o durante; alla fine solo una domanda sincera o una riga discreta.
- Su YouTube: "non per bambini", contenuti alterati "Sì", in descrizione: "Dichiarazione: questo video usa l'intelligenza artificiale (voce sintetica)."
- Short alle ore: Ottavio 17:30, Massi AI / Fuori Servizio / AI Smontata / Pandoro 18:00, Ricette 18:30, Pensieri 19:00, Draghi 20:00.
- Caricamento: YouTube Studio dal Chrome del PC di Massi (youtube.com/channel_switcher → scegli il canale → Carica video → Programmazione).

## App native (cartella native/)
Regola fissa: quando Massi chiede di aggiungere qualcosa, aggiungi e basta, non togliere niente. Prima di ogni modifica fai un backup in backup/.
