# Dotazione di serie (24/12/2026)

REGOLA FISSA di Massi: ogni app e ogni sito si consegna COMPLETO, senza che lo dica lui. Prima di farne uno nuovo, o di ritoccarne uno, si legge questo elenco, si mette tutto quello che ci sta bene e si riusa il codice già provato. Se poi qualcuno vuole togliere qualcosa, si toglie dopo. Ogni chicca nuova si aggiunge qui, con il file da cui copiarla.
Le strade che cominciano con `pub:` sono nel repo massi-ai, le altre nel repo massi-privato.

## Sito o app di un'attività
- Dove siamo, con "Portami qui" (navigatore), WhatsApp, telefono che chiama, Facebook, Instagram: `native/vetrina/.../html/HtmlGenerator.kt` e `Social.kt`, `native/pulcinella`, `native/vincent`.
- Orari con aperto/chiuso adesso, menu o listino, foto che scorrono e si fermano sotto il dito (`native/vincent`), eventi con calendario, prenotazione, codice QR e locandina (`Poster.kt`), pulsante per condividere.
- Ogni tasto e ogni scritta fa quello che dice. Mai numeri, orari o recensioni inventati: se un dato manca, si chiede.

## Ogni app con l'AI
- Più chiavi gratis con passaggio automatico: `Riserve.kt`. Sotto ogni campo "Prendi la chiave".
- Mai chiavi scritte nel codice. Dire sempre a Massi se l'app si può dare agli amici.

## Ogni app che parla
- Comandi a voce e mani libere, voce Gemini con riserva Microsoft (`native/anima/.../Cervello.kt`, `VoceEdge.kt`).
- Dialetti, napoletano per primo, sempre facoltativi: `native/anima/.../Dialetti.kt` (con AI), `pub:molla/dialetti.js` (pagina web), `native/gatti` (frasi registrate).

## Ogni app
- Tema chiaro e scuro (`pub:native/scadenze/.../Ui.kt`), ricerca, dati salvati, salvataggio ed esportazione in un file, condividi, PDF dove serve (`native/lavori/.../QuotePdfGenerator.kt`), guida breve dentro l'app.
- Dove servono: avvisi all'ora giusta (`pub:native/scadenze/.../Avvisi.kt`), widget (`Widget.kt`), meteo senza chiave (`pub:molla/meteo.js`, `pub:native/nav/.../Meteo.kt`), lettore di codici (`pub:native/etichetta/.../Scanner.kt`), foto e galleria, diario con ora e posto (`pub:native/giro/.../Scatola.kt`).
- Aggiungere solo, mai togliere. Permessi chiesti solo quando servono. Prova prima di consegnare.
