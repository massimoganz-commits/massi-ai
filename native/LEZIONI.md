# Errori già fatti con le app native — da non ripetere

Leggere PRIMA di scrivere o provare una nuova app in `native/`.

## Codice (Kotlin / Compose)
1. **Liste che non si aggiornano.** I dati sono liste modificate "sul posto" (stesso oggetto). In una `LazyColumn`/`LazyVerticalGrid` Compose non ridisegna le righe se riceve la stessa lista o lo stesso oggetto.
   - Passare sempre una copia: `Store.d.foto.toList()`.
   - Leggere `Store.ver.intValue` dentro ogni `items { … }` e dentro i composable delle righe (es. `Fumetto`), altrimenti spunte, preferiti e "Mostra testo" non cambiano.
2. **Aggiornare la UI a ogni elemento**, non ogni N: con una foto alla volta `n % 6 == 5` non scatta mai.
3. **Lavori in background**: aggiungere alla lista dati solo sul thread principale (`withContext(Dispatchers.Main)`).
4. **ML Kit `Tasks.await` senza tempo massimo può bloccarsi**: usare sempre `Tasks.await(task, 6, TimeUnit.SECONDS)` dentro try/catch.
5. **Callback di TextToSpeech** (`onDone`) arrivano su un altro thread: riportarle sul main (`Handler(Looper.getMainLooper()).post`) prima di toccare `SpeechRecognizer` o la UI.
6. **Etichette sotto i tasti tondi** devono essere toccabili: rendere cliccabile tutta la colonna (icona + testo), non solo l'icona.
7. **Tasti fatti solo di emoji** (📞 📹 ⋮ 📵): aggiungere sempre `Modifier.semantics { contentDescription = "…" }` (accessibilità e prove automatiche).
8. **Nomi uguali**: non chiamare un composable come una data class (es. `Ruota`): rinominare (`RuotaColore`).
9. **Gson e numeri**: i campi che Gemini può mandare con decimali vanno dichiarati `Double`, non `Int`.
10. **Ritagli bitmap**: limitare x/y/larghezza/altezza ai bordi (arrotondamenti → crash `createBitmap`).
11. **CameraX**: usare `setSurfaceProvider(...)`, e per `imageProxy.image` mettere `@androidx.annotation.OptIn(ExperimentalGetImage::class)`.
12. **Foto di base**: se un'app ha un avatar/foto predefinita sul web (es. Erika = amiche/foto/erika.jpg), metterla negli `assets` e usarla quando manca, anche dopo il recupero dei dati vecchi.
13. **Recupero dati della vecchia app web**: stesso pacchetto (`com.massi.<cartella>`), WebView con `loadDataWithBaseURL("https://massimoganz-commits.github.io/massi-ai/<app>/")` e lettura del localStorage.
14. **Funzioni chieste da Massi sul web vanno tutte riportate** (es. provenienza in Etichetta Chiara): controllare la memoria/le richieste prima di dire "fatto".

## Prove automatiche (`native/<app>/prova.sh`)
1. Copiando l'inizio di un altro `prova.sh` con `head -N`, controllare che ci siano **tutte** le funzioni (`trova`, `dump`, `giu`, `tap`): una volta mancavano `giu` e `tap` e nessun tasto veniva toccato.
2. `trova` deve leggere **sia `text` sia `content-desc`** di ogni nodo (la vecchia regex prendeva solo il primo attributo, sempre `text=""`).
3. Mai premere BACK "alla cieca" per chiudere la tastiera: se la tastiera non c'è, BACK chiude l'app. Prima: `dumpsys input_method | grep mInputShown=true`.
4. Dopo schermate sovrapposte (risultato → confronto) tornare indietro in un ciclo finché ricompare la barra in basso, non con un numero fisso di BACK.
5. Foto di prova: aspettare che il MediaStore le indicizzi (ciclo su `content query`) prima di mandarle all'app.
6. L'analisi sul telefono virtuale è lenta: aspettare la scritta attesa ("foto controllate") con un ciclo, non un `sleep` fisso.
7. Salvare sempre nel resoconto: `adb logcat -b crash -d` e le righe di log dell'app (`Log.w("<App>", …)`): "NESSUN CRASH" da solo non basta a capire cosa è successo.
8. Il telefono virtuale a volte mostra "… isn't responding" (Pixel Launcher): la `dump()` preme "Wait" da sola.
9. Il workflow prova solo le app cambiate nell'ultimo commit: se si cambia solo lo script di prova di un'app, quella viene riprovata; se serve riprovare un'altra app, toccarne un file.
10. Annullare le esecuzioni superate (`gh api -X POST …/actions/runs/<id>/cancel`) per non far aspettare.
11. Scaricare i risultati con l'API REST (`gh api repos/…/releases/tags/native-N`), non con `gh release download` (GraphQL bloccato).

## Consegna a Massi
- Dire "pronta" solo dopo aver **guardato le schermate** della prova, non solo "NESSUN CRASH".
- Link: `https://github.com/massimoganz-commits/massi-ai/releases/tag/native-N` (file `<App>.apk` sotto "Assets"; i `.png` sono le schermate delle prove).
- Notifica sul telefono quando un'app è pronta.
15. **Composable senza parametri** (es. `Riepilogo()`) dentro una lista non si ridisegnano mai da soli: leggere `Store.ver.intValue` anche dentro di loro (Scatto mostrava "1 foto controllate" con 4 foto).

## Aggiunte del 14/12 (Soraya, Ricette)
- **Android 15 (targetSdk 35) disegna sotto la barra di stato**: i tasti in alto fuori da uno Scaffold (es. ← su un'immagine) vanno con `Modifier.statusBarsPadding()`, altrimenti non si toccano. Nelle prove toccare il tasto ← vero, non KEYCODE_BACK.
- **Voce Gemini lenta o finita**: mettere sempre `withTimeoutOrNull(20000)` e ripiegare sulla voce del telefono (anche per i vocali da scaricare).
- **Notifiche nelle prove**: una notifica che scende in alto copre i tasti; prima di toccare la barra in alto `adb shell cmd statusbar collapse`.
- **Tema scuro**: ogni Text senza `color` prende un colore che può essere scuro su scuro: dare sempre il colore del tema.
- **Voce del telefono che resta muta** (Soraya, 14/12): mai scegliere una voce con `KEY_FEATURE_NOT_INSTALLED`; dopo `speak` controllare che arrivi `onStart` entro 5 s, altrimenti tornare a `defaultVoice` e riprovare; `synthesizeToFile` sempre dentro `withTimeoutOrNull` (senza, la clessidra di Scarica resta per sempre). Avvisare se il volume multimediale è a zero.

## Aggiunte del 14/12 sera (Melodia)
- **Chip che non si accendono (Melodia)**: dentro `FlowRow { }` (e ogni composable con contenuto a lambda) Compose salta il ridisegno se la lambda non cattura valori che cambiano. Leggere il valore PRIMA (`val vi = Store.vi`) e usarlo nella lambda; leggere `Store.ver.intValue` anche all'inizio di ogni `item { }`.
- **Gemini e JSON sbagliato**: a volte risponde con `"]}` o altro in fondo. Mai solo `JSONObject(...)`: se fallisce, prendere i campi con una regex (`leggiTesto` in melodia/Dati.kt).
- **Campi di testo vuoti** non si trovano nelle prove (il segnaposto non è un testo): dare a ogni campo `semantics { contentDescription = segnaposto }`.
- **Prova "tap … fisso"** non scorre: per tasti che possono essere sotto la tastiera o fuori schermo usare `tap` senza `fisso`.

## Aggiunte del 15/12 (Soraya si bloccava dopo 2-3 messaggi)
- **Flag "occupata"**: ogni `lifecycleScope.launch` che lo mette a true deve liberarlo in `finally`, altrimenti un solo errore blocca l'app per sempre.
- **withTimeoutOrNull non ferma una HttpURLConnection**: il tempo vero lo decidono `readTimeout`/`connectTimeout`. Tenerli corti (≤25 s) e niente secondo tentativo se il primo ha già aspettato molto.
- **SpeechRecognizer**: crearne uno nuovo a ogni ascolto (`destroy()` del vecchio), riusarlo dà "occupato" dopo 2-3 frasi.
- Nella prova: sempre almeno 4 domande di fila all'AI.

## Aggiunte del 18/12 sera (Soraya: Scarica, PDF, quota voce)
- **Il vocale scaricato deve essere solo voce Gemini**: mai ripiegare sulla voce del telefono in `Vocale.file`; se Gemini non risponde, messaggio chiaro e nessun file.
- **La quota della voce Gemini del server è al minuto (429)**: poche richieste per vocale (riusare i pezzi già detti in cache, blocchi grandi ~1800 caratteri), aspettare 20 s e riprovare; `ttsFermoFino` di 1 minuto, non 20 (con 20 la voce del telefono restava per 20 minuti).
- **Senza chiave Gemini il server legge solo foto**: i PDF si mandano come foto delle pagine (`PdfRenderer`, max 6 pagine) con attesa lunga (45 s).
- **Conta solo l'allegato più recente**: un vecchio link YouTube nella conversazione faceva rispondere "serve la chiave" anche al PDF nuovo.
- **PDF di prova scritto a mano**: deve avere la tabella xref giusta (controllare con `qpdf --check`), altrimenti il telefono non lo apre e la prova inganna.
- **Prova sul telefono vero**: controllare `dumpsys telephony.registry | grep mCallState` (2 = in chiamata) e non toccare lo schermo mentre Massi telefona.

## Aggiunte del 20/12 sera (Massi Nav)
- **Overpass**: un server può rispondere 200 con una pagina HTML d'errore o con `"remark"` e 0 elementi: non vale come risposta. mail.ru ci mette 7-11 s con più etichette: tempo massimo ≥ 24 s. Riserva: Nominatim con `q=[amenity=bar]` + `viewbox` + `bounded=1` (1 richiesta al secondo).
- **OpenTopoMap arriva solo allo zoom 17**: a 17,5-18 osmdroid non scarica niente e la mappa resta una griglia. Dopo `setTileSource` mettere `maxZoomLevel` e riportare lo zoom dentro (`mettiStrato` in nav/Mappa.kt).
- **Prove: BACK sulla mappa chiude l'app**: per togliere i risultati toccare il tasto "Togli…", non BACK. Non usare `logcat -c` a metà prova (si perdono i crash).

## Aggiunte del 21/12 (Codice Massi)
- **SwiftKey corregge anche il codice** (`grep -c` → `grep - C`, `index.html` → `index. html`): `autoCorrect = false` non basta. Per editor, terminale e nomi di file usare `keyboardType = KeyboardType.Uri`. NON Password: su Vivo blocca screenshot e registrazione dello schermo.
- **Tornare da una schermata delle Impostazioni** (es. "Installa app sconosciute") può ricreare l'Activity: lo stato dei dialoghi va in `rememberSaveable`, non `remember`.
- **Prove sul telefono vero**: mai `keyevent 4` per chiudere la tastiera (se è già chiusa esce dall'app): usare `keyevent 111` (ESC). E `adb shell input text` con `<` o `!` rompe la shell del telefono: nelle prove scrivere solo lettere, numeri e punti.
- **Notifica "Chiamata in corso" di Claude** può restare anche a chiamata finita: chiedere a Massi prima di aspettare.
- **APK creati sul telefono (Codice)**: nome e pacchetto si cambiano riscrivendo la tabella delle stringhe del manifest binario (`Manifesto.kt`, provato con `aapt2 dump`). Firma con apksig e una chiave RSA dell'`AndroidKeyStore`: funziona, e nessuna chiave finisce nel repo.
- **Password nel repo**: per le app nuove la password del keystore si legge da `massiKsPass` (~/.gradle/gradle.properties) o dal segreto GitHub `MASSI_KS_PASS`, mai scritta nel build.gradle.kts.
- **App che si chiude da sola senza errore**: nel logcat "Killing …: depends on provider com.google.android.gms/.fonts.provider.FontsProvider": Compose carica gli emoji da Google Play Services e, quando questi si riavviano, Android chiude anche l`app. Nel manifest va tolto `EmojiCompatInitializer` (blocco `InitializationProvider` con tools:node="remove").

## Aggiunte del 24/12 (Massi Nav, Miao)
- **Indirizzi**: Nominatim e Photon hanno pochi civici in Italia; il `Geocoder` di Android (telefoni con Google) li trova. Usarli insieme, e distinguere "non c'è" da "il servizio non risponde".
- **Pagina dentro l'APK (WebView)**: per il microfono serve anche `MODIFY_AUDIO_SETTINGS`; `speechSynthesis` e `SpeechRecognition` non esistono, vanno passati dal ponte `Nativo`. Niente service worker dentro l'APK.
- **Vocale e scrittura insieme** si contendono il microfono: registrare, poi passare il file a `SpeechRecognizer` con `EXTRA_AUDIO_SOURCE` (Android 13+).
- **Prove**: spegnere sempre il launcher del telefono virtuale (`pm disable-user com.google.android.apps.nexuslauncher`), altrimenti "Pixel Launcher isn't responding" copre tutto.
## Aggiunte del 25/12 (controllo di tutte le app)
- **Con Kotlin 2.0.20+ Compose salta i ridisegni molto di più**: ogni composable che legge `Store.d...` deve leggere anche `Store.ver.intValue` nella prima riga, pure se riceve parametri (Casteggio: il tasto restava "Registra" mentre registrava).
- **Prova con BACK alla cieca** in Ricette: usciva dall'app e i passi dopo sembravano guasti.
- **osmdroid `zoomToBoundingBox`** non finisce mai se la mappa è più piccola di due volte il bordo (tastiera aperta) : prima controllare il lato e ridurre il bordo (`inquadra` in Casteggio, Nav, Giro).
- **`PickMultipleVisualMedia(n)` con n sopra 100 non apre niente** (il limite di Android è 100): Scatto chiedeva 200 e diceva "Galleria non disponibile". Mai più di 100, e provare sempre che la galleria si apra davvero.
- **Da web ad app**: quando si riscrive un'app si fa prima l'elenco di tutto quello che c'è nella pagina web e si spunta. In Amiche il 14/12 erano rimasti fuori il pallino online e le storie.
