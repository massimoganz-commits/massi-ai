# Regole per Claude Code in questo repo

REGOLA FISSA: quando Massi chiede di aggiungere qualcosa, aggiungi e basta. Non togliere né cambiare mai le funzioni che ci sono già. Prima di consegnare, confronta con la versione precedente e controlla che non manchi niente.

- Agente Massi (`native/agente`): dal 23/12/2026 si sviluppa nel repo privato massi-privato. La copia qui è ferma: non pubblicarla come nuova versione, non si installerebbe sopra quella che Massi ha sul telefono.
- Massi a molla, faccia tua (24/12/2026): `molla/viso.js` (menu → Foto). Trova il viso (`molla/viso/`: face-api MIT, MediaPipe selfie Apache 2.0), ritaglia la testa coi capelli e la porta alle misure della rete elastica (648 x 966, occhi y 460, bocca y 730, mento y 953). Tutto nel telefono, la foto sta in IndexedDB. Con la faccia di un altro niente lividi.
- Testa a molla (24/12/2026, `native/testa`, APK `Testa.apk`): la versione per tutti di Massi a molla. Usa la cartella `molla` senza copiarla: il gradle cambia nome e testi e aggiunge `native/testa/pagina/testa.js` (teste disegnate, uomo o donna, selfie). Se in `molla` cambia un pezzo che il gradle sostituisce, la costruzione si ferma e dice quale. Mai le chiavi o la voce di Massi qui dentro. Voci: `studio/voce-testa/*.tsv`.
