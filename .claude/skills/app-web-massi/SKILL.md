---
name: "app-web-massi"
description: "Crea o aggiorna un'app web installabile di Massi (tipo Soraya, Melodia, Etichetta Chiara) sul sito massi-ai, testata e pubblicata online."
---

# App web installabili di Massi

Massi vuole app finite, funzionanti e già provate. Non gli si lasciano passaggi da fare né scelte inutili. Risposte brevi, in italiano.

## Dove vanno
- Repo GitHub: `massimoganz-commits/massi-ai`, ramo `main`, pubblicato su GitHub Pages: `https://massimoganz-commits.github.io/massi-ai/`.
- Ogni app sta in una sua cartella: `soraya/`, `melodia/`, `scanner/` (Etichetta Chiara). Il sito principale è `index.html` alla radice, con chatbot Gemini tramite Apps Script (`server/Code.gs`).
- Accesso: `add_repo` con `access: push`, clone `--depth 1` in `/home/claude/massi-ai`, poi `register_repo_root`.

## Struttura di ogni app
1. `index.html` con stile e script dentro, tema chiaro e scuro, adatto al telefono (larghezza 390 px, niente scorrimento orizzontale).
2. `manifest.webmanifest` con `start_url` e `scope` uguali a `./`, `display: standalone`, `lang: it` e icone 192, 512 e 512 maskable.
3. `sw.js` con un nome di cache proprio (es. `nomeapp-v1`), rete prima e cache se offline. Alzare la versione a ogni modifica importante.
4. Icone create con Pillow.
5. Librerie esterne copiate dentro la cartella `lib/` (scaricate da npm con `npm pack`), non prese da CDN: funzionano offline e senza blocchi.
6. Pulsante "Installa" con l'evento `beforeinstallprompt`.

## Prova prima di consegnare (obbligatoria)
- Server locale: `python3 -m http.server 8765` nella radice del repo.
- Playwright (già installato) a 390x844. Le API esterne vanno simulate con `context.route` e dati realistici.
- Per la fotocamera: video finto `.y4m` creato con ffmpeg, avviato con `--use-fake-device-for-media-stream --use-fake-ui-for-media-stream --use-file-for-fake-video-capture=FILE`.
- Controllare: nessun errore in console, service worker registrato, `scrollWidth` uguale a 390, schermate guardate una per una.

## Pubblicazione
```
git add CARTELLA
git -c user.name="Massi AI" -c user.email="massimoganz-commits@users.noreply.github.com" commit -m "..."
git -c push.negotiate=true push origin HEAD:main
```
GitHub Pages si aggiorna in circa un minuto. Poi dare a Massi solo il link e una riga su cosa fa l'app.

## Limiti da dire subito
- In una sessione cloud non si possono fare APK (i server Android di Google sono bloccati). L'APK si fa con Claude Code sul suo PC o sul telefono (Termux), testato con adb.
- Le chiavi API e i consensi degli account li dà solo Massi, una volta sola.