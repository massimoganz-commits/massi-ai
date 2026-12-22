# Agente Massi — correzioni del 22 dicembre 2026

Pacchetto invariato: `com.massi.agente`. Nessuna funzione tolta, conferme di
`Regole.kt` intatte, nessuna chiave nel codice, nessun servizio a pagamento.

## Da fare tu, in ordine

1. **Server**: incolla `SERVER_Code.gs.txt` nel progetto Apps Script, poi
   *Distribuisci → Gestisci distribuzioni → modifica → Versione: Nuova versione*.
   Senza la nuova versione, l'indirizzo `/exec` continua a eseguire il codice vecchio.
   Nel file ricevuto mancavano le funzioni `tts`, `pro` e `out`: se `tts`/`pro` stanno
   in un altro file del progetto restano quelle; se non ci sono, ora il server lo dice
   chiaramente invece di dare un errore generico.
2. **App**: compila e firma come sempre (la firma non è nello ZIP, come hai detto tu).
3. **Riserva gratuita facoltativa**: in *Impostazioni → Intelligenza artificiale* puoi
   mettere una chiave Groq gratuita (console.groq.com, senza carta). Viene usata solo
   se Gemini non risponde. Senza chiave, Groq non viene mai contattato.

## 1. L'AI non rispondeva spesso

| File | Errore trovato | Correzione |
|---|---|---|
| `SERVER_Code.gs.txt` | `gemini-2.5-flash` dal 1/12/2026 viene girato da Google a `gemini-3.5-flash-lite`; i vecchi parametri `thinkingBudget: 0` e `temperature` sui modelli nuovi possono dare **400**. Era la prima chiamata di ogni richiesta. | Modelli attuali con quota gratuita separata: `gemini-3.5-flash-lite → gemini-4-hydrogen → gemini-3.8-flash → gemini-2.5-flash-lite` (per la chat l'ordine parte da Hydrogen). Niente `temperature`/`thinkingConfig`. Nomi cambiabili dalle Proprietà dello script (`GEMINI_MODELS`, `GEMINI_MODELS_VELOCI`). |
| `SERVER_Code.gs.txt` | Il vero errore di Gemini veniva buttato via: tornava solo `gemini non risponde`. | La risposta contiene `http`, `stato` (es. `RESOURCE_EXHAUSTED`), `dettaglio`, `quotaGiornaliera`, `riprovaTraSecondi` e l'elenco dei `tentativi` per modello. |
| `SERVER_Code.gs.txt` + `Cervello.kt` | Riprove a cascata: app (fino a 4) × server (fino a 3 modelli, 6 con la ricerca) × Guida (4) = decine di chiamate per passo, minuti di attesa e quota bruciata anche quando era già finita. | Una chiamata sola per strada: chiave Gemini tua → server → riserva Groq. Ogni strada prova già i suoi modelli. Si riprova solo la pagina HTML/errore Google (una volta). Quota giornaliera finita o chiave sbagliata: stop subito, con il motivo detto a voce. |
| `Cervello.kt` | Lo schermo lungo veniva mandato a pezzi come tanti messaggi `user` di fila (Gemini vuole ruoli alternati) e fino a 15.000 caratteri a passo, con elenco app e storia lunghi a ogni chiamata. | Un messaggio solo; schermo max 9.000 caratteri, elenco app e storia accorciati, contatti/app nel comando ridotti. Meno token, risposte più veloci, meno quota. |
| `Cervello.kt` | Con la tua chiave Gemini usava solo quella; senza, solo il server. Nessuna riserva. | Catena con riserva: chiave tua (più modelli) → server (più modelli) → Groq gratuito con tua chiave facoltativa. Una strada con quota di oggi finita viene saltata per un po' invece di riprovarla a ogni passo. |
| `SERVER_Code.gs.txt` | Contatore richieste: la scadenza si allungava a ogni richiesta, poteva restare bloccato oltre l'ora. Ricerca Google provata su tutti i modelli, poi di nuovo senza: fino a 6 chiamate. | Contatore a ore piene. Ricerca solo sui primi due modelli; senza ricerca si saltano i modelli già falliti per quota/permessi. |
| `Guida.kt` | Se l'AI non rispondeva riprovava 4 volte con attese fisse, anche a quota finita. | Max 3 tentativi, attesa secondo `riprovaTraSecondi`, stop immediato se non è riprovabile, errore vero nel messaggio finale. Ferma interrompe anche tra una chiamata e l'altra. |

## 2. "Scatta una foto" non scattava

| File | Errore trovato | Correzione |
|---|---|---|
| `Guida.kt` (`scatto`, `premiScatto`) | La schermata iniziale con **NEXT** non veniva gestita: 9 secondi buttati, poi passava all'AI che chiedeva conferma. | Prima dello scatto preme NEXT/Avanti/Continua/Inizia (max 3, solo dentro la fotocamera, solo finché non c'è lo scatto). Mai tasti di permesso (Consenti/Allow): quelli li decidi tu. |
| `Guida.kt` | Lo scatto doveva essere `isClickable`: su Google Camera/emulatore può essere un'immagine non cliccabile, quindi non lo trovava. Primo nodo trovato a caso, anche `shutter_cancel_button`. | Candidati con punteggio (id `shutter_button`/`capture_button`, descrizione scatta/otturatore/shutter, dimensione, cliccabile), esclusi cancel/speed/mode/switch, tocco sul centro se non cliccabile. |
| `Guida.kt` | Selfie e video fidati solo degli extra dell'intent, spesso ignorati: poteva scattare una foto invece del video e dire "fatto". | Tocca il tasto che gira la fotocamera per il selfie e la modalità Foto/Video se la striscia c'è e quella giusta non è scelta. Se già a posto, non tocca niente. |
| `Guida.kt` | Se stava già lavorando, apriva comunque la fotocamera e poi diceva di fermare il lavoro. | Controllo prima di aprire. Tempo totale 16 secondi invece di 2,5 + 9 fissi. |

## 3. Calcolatrice, anche sullo schermo nascosto

| File | Errore trovato | Correzione |
|---|---|---|
| `Guida.kt` (`premiConto`) | Il conto a mano veniva provato **solo prima** che l'AI aprisse la calcolatrice: se la apriva l'AI (o sullo schermo nascosto) non veniva più provato. | Provato a ogni giro appena la calcolatrice è davanti, schermo vero o nascosto: zero chiamate AI per il conto. |
| `Veloce.kt` (`tasto`) | Solo nome esatto: i nomi Vivo/Google in italiano ("moltiplicazione", "uguale", "sei", "6 · tasto") e gli id tecnici (`digit7`, `op_mul`, `eq`, `clr`) non venivano riconosciuti. | Sinonimi italiani/inglesi, cifre a parola, nomi composti, id tecnici. Esclusi falsi amici: "per cento" non è ×, "più o meno" non è +, "10" non è il tasto 1. |
| `Guida.kt` | Se mancava l'AC si premeva lo stesso (cifre appiccicate al vecchio conto) e dichiarava successo anche se un tocco andava a vuoto. | Azzera prima; display pieno senza AC = lascia all'AI. Alla fine controlla che il risultato atteso si veda sul display, altrimenti lascia all'AI senza dire "fatto". |
| `Veloce.kt` (`conto`) | **"7 più 8" non veniva riconosciuto**: in Kotlin `\b` è ASCII e dopo la `ù` non c'è confine di parola. Numeri a parola ("sei per otto") non capiti. | Confini di parola Unicode; numeri detti a parola convertiti quando c'è un'operazione. Aggiunto `risultato()` per la verifica. |
| `Guida.kt`, `Veloce.kt` | "Apri la calcolatrice" con l'app chiamata *Calculator* (o *Settings*, *Camera*) non veniva capita subito. Pacchetti Vivo `com.vivo.calculator`/`com.android.bbkcalculator` non previsti. | Alias italiano/inglese e pacchetti di riserva Vivo/Google/AOSP, anche in `trovaApp` e nell'apertura immediata. |

## 4. Altri errori trovati e corretti

| File | Errore | Correzione |
|---|---|---|
| `Azioni.kt`, `Mani` | "Premi Invia" WhatsApp: finestra di 25 s che cliccava il primo Invia in qualsiasi chat, armata anche se WhatsApp non si apriva. Una bozza in un'altra chat poteva partire. | Armato solo dopo apertura riuscita, legato a pacchetto **e testo**: clicca solo se il campo contiene proprio quel messaggio. |
| `Azioni.kt` (`numero`) | Nome vuoto o ambiguo → primo contatto in rubrica. "Marco" poteva chiamare/scrivere al Marco sbagliato, senza conferma. | Solo match unico (esatto, poi inizio nome, poi contenuto): ambiguo = null e l'app chiede nome e cognome. Tutti i numeri tenuti, non uno per nome. |
| `Azioni.kt` (`esegui`) | JSON dell'AI eseguito senza controlli: app con nome vuoto apriva la prima alfabetica, timer/evento con minuti enormi potevano far crashare, torcia con testo qualsiasi, "Fatto" anche se nulla si apriva, email con indirizzo non ripulito. | Validazione per azione, minuti limitati, esiti onesti ("Non riesco ad aprire…"), indirizzo email estratto e codificato. |
| `Ascolto.kt` | Limite 6 risposte/ora aggirabile con messaggi a raffica; esclusi/silenzio non ricontrollati dopo l'attesa AI. Chiamate perse senza nessuna protezione (SMS automatico anche a sconosciuti/esclusi/in silenzio). | Coda per chat, ricontrolli prima dell'AI e subito prima dell'invio automatico; stesse protezioni per le chiamate perse. |
| `Ascolto.kt` | Invio non idempotente: doppio tocco = due SMS; vecchia notifica poteva inviare una voce già lasciata; testo vuoto inviabile. Id notifica a modulo 100.000: collisioni. | `manda` una volta sola, mai testo vuoto, mai dopo lasciato/ignorato/inviato; id e PendingIntent distinti per voce. |
| `Ascolto.kt`, `Store.kt` | Messaggi raggruppati: letto solo l'ultimo (se mio, perso tutto). Stesso "ok" ripetuto deduplicato per sempre. Storia di esclusi/silenzio finiva nel contesto AI. Escludere "Anna" escludeva "Giovanna". App di prova `com.android.shell` accesa di suo e invisibile nelle impostazioni. | Ultimo messaggio altrui; dedupe con orario notifica; storia solo dopo i controlli; esclusi per nome intero; prova spenta per le nuove installazioni e visibile/spegnibile in Impostazioni. |
| `Velo.kt` | Pannello di conferma non modale (sotto si poteva toccare Invia e poi "Sì") e testo lungo con tasti fuori schermo, bloccati 2 minuti. | Pannello a tutto schermo che consuma i tocchi, testo scorrevole, tasti sempre visibili. Conferme invariate nel contenuto. |
| `MainActivity.kt` | Un'eccezione nel comando lasciava `pensa` bloccato per sempre; rubrica+app ricaricate a ogni comando sul thread UI; risposta intera nei log. | try/finally, cache di un minuto fuori dal thread UI, log senza contenuti, comando durante l'attesa segnalato invece di perso in silenzio. |
| `Nascosto.kt`, `Guscio.kt` | Comando shell senza timeout poteva bloccare tutto; collegamento Shizuku in timeout restava appeso; bitmap della vista nascosta non liberate; apertura nascosta senza componente falliva. | Timeout 15 s con chiusura forzata, scollegamento pulito, bitmap liberate, apertura per pacchetto di riserva, errori shell riconosciuti. |
| `Registratore.kt`, `Documento.kt` | Secondo avvio registrazione rischioso, nessuna durata massima, "salvato" detto prima dell'esito; PDF vuoto lasciato nei Download se la scrittura falliva. | Avvio idempotente, tetto 2 ore, `IS_PENDING`, PDF parziale cancellato, testo PDF limitato. |
| `AndroidManifest.xml`, `Ui.kt`, `Store.kt` | Backup attivo con chiavi e messaggi, chiave visibile in chiaro, `QUERY_ALL_PACKAGES` eccessivo, dati di versioni vecchie con campi null potevano far crashare. | `allowBackup=false`, chiavi mascherate, permessi pacchetti mirati, campi null sistemati all'avvio. |
| `app/build.gradle.kts` | Test di sicurezza solo per `assembleRelease`, saltati dalle altre varianti; `VCODE` non numerico = crash di configurazione. | Test per tutte le varianti release, `VCODE` robusto. |
| `prova.sh`, `prova-guida.sh` | Nessun controllo emulatore (pericolosi su telefono vero), verde falso anche con crash, percorso `native/agente/` sbagliato, contatto con id assunto 1. | Solo emulatore, uscita in errore se qualcosa fallisce, percorso relativo, id contatto vero. |

## Cosa ho provato e cosa no

Provato qui (senza telefono e senza Java/Android SDK in questo ambiente):

- **Server**: eseguito con Node e risposte Gemini finte — successo, quota giornaliera
  con passaggio al modello di riserva, errore vero esposto, ricerca con 400, risposta
  vuota, `tts`/`pro` assenti. Tutti i casi passati.
- **Logica conto/tasti**: casi dei nuovi test unitari in `VeloceTest.kt` verificati
  sulla logica (incluso il bug "7 più 8"); i test vanno fatti girare da Gradle
  (`testMassiReleaseUnitTest`, già agganciato alle build release).
- **Sintassi**: bilanciamento di parentesi/graffe di tutti i file Kotlin, manifest XML
  valido, script di prova con `bash -n`, nessun segreto nello ZIP.

**Non provato**: compilazione APK (qui non c'è Java/Android SDK), telefono vero Vivo
X200 Pro, schermo nascosto con Shizuku acceso dal PC, fotocamera Vivo e calcolatrice
Vivo con i loro nomi tasti reali, server Apps Script vero con la tua chiave e quota.
I nomi/id dei tasti Vivo non sono documentati in modo affidabile: il codice ora li
riconosce in più modi, ma la conferma è solo sul telefono. Se una cosa non va, il log
`Guida` ora dice l'errore vero (modello, codice, tasti mancanti): mandami quelle righe
e correggo sul dato, senza indovinare.

Nota: la persona imparata (tipo, auto/mai) è ancora legata al nome e non alla singola
app: "Mario" su WhatsApp e Telegram è la stessa persona per l'agente. Non l'ho
cambiata per non rischiare di perdere le tue impostazioni già salvate; se vuoi, la
separiamo per app con migrazione dei dati esistenti.
