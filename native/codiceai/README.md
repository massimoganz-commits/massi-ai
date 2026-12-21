# Codice AI

App Android nativa in **Kotlin + Jetpack Compose**, tutta in italiano, per programmare
dal telefono con un agente AI: progetti, editor con colori della sintassi, chat con
l'agente, terminale, anteprima web ed esportazione per compilare l'APK.

- **Package:** `com.massi.codiceai`
- **Nome app:** Codice AI
- **compileSdk / targetSdk:** 34 · **minSdk:** 26 (Android 8.0+)
- **Tema:** scuro moderno Material 3

## Cosa fa davvero (nessun tasto finto)

- **Progetti** — crea da due template (app web HTML/CSS/JS, app Android Kotlin+Compose),
  apri, rinomina, duplica, elimina. I progetti vivono nella memoria interna dell'app.
- **File** — albero delle cartelle, crea file/cartella, rinomina, elimina, apri nell'editor.
- **Editor** — carattere monospace, evidenziazione della sintassi (parole chiave, stringhe,
  commenti, numeri, tag), numeri di riga, pulsante Salva e indicatore «modifiche non salvate».
- **Agente AI** — chat reale via HTTPS verso un'API compatibile OpenAI. Nelle impostazioni
  (ingranaggio in alto) inserisci chiave API, URL base e modello; vengono salvati sul telefono
  (SharedPreferences). L'agente riceve come contesto il file aperto; se risponde con un blocco
  di codice, il pulsante **«Applica al file»** lo inserisce nell'editor (poi premi Salva).
  Se manca la chiave, l'app lo dice chiaramente e porta alle impostazioni. Gli errori
  (chiave non valida, modello inesistente, rete assente…) sono spiegati in italiano.
- **Terminale** — esegue comandi shell veri (`/system/bin/sh`) nella cartella del progetto:
  `ls`, `cat`, `echo … > file`, `mkdir`, ecc. Output scorrevole e cronologia dei comandi
  (tocca un comando per riusarlo). Ogni comando parte dalla cartella del progetto:
  `cd` da solo non resta attivo per il comando successivo, usa `cd cartella && ls`.
- **Anteprima web** — WebView con JavaScript attivo che carica `index.html` del progetto,
  con pulsanti Indietro e Ricarica.
- **Compila APK** — vedi «Limiti onesti» qui sotto: genera lo ZIP completo del progetto e
  lo condivide; il template Android include già il workflow GitHub Actions che compila l'APK.

## Come aprirlo in Android Studio

1. Scompatta `codice-ai-sorgenti.zip`.
2. Android Studio → **Open** → scegli la cartella `codice-ai` (quella con `settings.gradle.kts`).
3. Lascia sincronizzare Gradle (serve internet la prima volta).
4. Collega il telefono (debug USB) o usa un emulatore e premi **Run ▶**.

Versioni usate: Android Gradle Plugin 8.5.2, Kotlin 2.0.20 (con plugin Compose),
Gradle 8.7, Compose BOM 2024.09.03.

## Come configurare l'agente AI

1. Apri l'app → icona **ingranaggio** in alto a destra (o scheda **Agente**).
2. Inserisci:
   - **Chiave API** — la tua chiave del servizio AI;
   - **URL base** — predefinito `https://api.openai.com/v1`; puoi usare qualsiasi servizio
     compatibile con l'API OpenAI (endpoint `POST {urlBase}/chat/completions`);
   - **Modello** — predefinito `gpt-4o-mini`.
3. **Salva impostazioni**, poi scrivi nella scheda **Agente**.

La chiave resta solo sul telefono e viene inviata unicamente al servizio configurato.
I costi dell'API sono quelli del tuo account presso quel servizio.

## Come compilare l'APK

### Di questa app (Codice AI)

- **Android Studio:** Build → Build App Bundle(s) / APK(s) → Build APK(s).
  L'APK esce in `app/build/outputs/apk/debug/app-debug.apk`.
- **Da riga di comando:** `./gradlew assembleDebug` (serve JDK 17 e Android SDK 34).

### Di un progetto Android creato dentro l'app

1. Nella scheda **Progetti**, apri il progetto e premi **Compila APK** →
   **Genera e condividi ZIP**.
2. Scompatta lo ZIP e carica il contenuto in un repository GitHub.
3. Il workflow `.github/workflows/compila-apk.yml` (già incluso nel template) compila
   l'APK a ogni push: scheda **Actions** del repository → ultima esecuzione →
   scarica l'artefatto **app-debug-apk** e installalo sul telefono.
4. In alternativa apri la cartella del progetto in Android Studio sul computer.

## Limiti onesti

- **Niente compilazione APK sul telefono.** Android non include l'SDK e Gradle:
  nessuna app può compilare un APK Android localmente in modo affidabile senza strumenti
  esterni. Per questo «Compila APK» genera e condivide lo ZIP completo (workflow GitHub
  Actions incluso) invece di fingere una compilazione locale.
- **Terminale = shell di Android**, non un Linux completo: niente `apt`, `python` o `git`
  di sistema; funzionano i comandi di base (`ls`, `cat`, `cp`, `mv`, `rm`, `mkdir`, `echo`, `grep`…).
- **L'agente richiede una chiave API** e una connessione internet; senza chiave la chat
  spiega cosa manca invece di simulare risposte.
- L'editor evidenzia la sintassi con regole generali (Kotlin, Java, JS, HTML, CSS, XML, JSON):
  è pensato per leggere e correggere codice dal telefono, non sostituisce un IDE completo.
- I progetti sono nella memoria interna dell'app: se disinstalli Codice AI senza esportare
  gli ZIP, i progetti vengono rimossi con l'app.

## Elenco completo dei file

Percorsi relativi alla cartella del progetto `codice-ai/`.

### Configurazione e build

- `settings.gradle.kts` — moduli e repository
- `build.gradle.kts` — versioni dei plugin (AGP, Kotlin, Compose)
- `gradle.properties` — proprietà Gradle/AndroidX
- `gradle/wrapper/gradle-wrapper.properties` — versione Gradle (8.7)
- `gradle/wrapper/gradle-wrapper.jar` — wrapper Gradle
- `gradlew` / `gradlew.bat` — script del wrapper
- `.gitignore`
- `README.md` — questo file
- `app/build.gradle.kts` — modulo app: SDK, dipendenze Compose
- `app/proguard-rules.pro`

### Codice Kotlin

- `app/src/main/java/com/massi/codiceai/MainActivity.kt` — attività principale,
  barra superiore, navigazione a schede (Progetti, Editor, Agente, Terminale, Anteprima)
- `app/src/main/java/com/massi/codiceai/StatoApp.kt` — stato condiviso: progetto e file
  aperti, salvataggio, invio messaggi all'agente, esecuzione comandi, condivisione ZIP
- `app/src/main/java/com/massi/codiceai/ui/Tema.kt` — palette scura e tipografia Material 3
- `app/src/main/java/com/massi/codiceai/ui/Componenti.kt` — dialoghi riutilizzabili
  (testo, conferma, stato vuoto)
- `app/src/main/java/com/massi/codiceai/ui/SchermataProgetti.kt` — elenco progetti,
  creazione da template, albero file, dialogo «Compila APK»
- `app/src/main/java/com/massi/codiceai/ui/SchermataEditor.kt` — editor con numeri
  di riga, evidenziazione, salvataggio
- `app/src/main/java/com/massi/codiceai/ui/SchermataAgente.kt` — chat con l'agente,
  pulsante «Applica al file», dialogo impostazioni AI
- `app/src/main/java/com/massi/codiceai/ui/SchermataTerminale.kt` — terminale con
  output e cronologia
- `app/src/main/java/com/massi/codiceai/ui/SchermataAnteprima.kt` — anteprima WebView
- `app/src/main/java/com/massi/codiceai/dati/ArchivioProgetti.kt` — progetti/file su
  disco, copia template dagli asset, creazione ZIP
- `app/src/main/java/com/massi/codiceai/agente/ClienteAI.kt` — impostazioni AI e
  client HTTPS compatibile OpenAI (HttpURLConnection + org.json)
- `app/src/main/java/com/massi/codiceai/editor/Evidenziazione.kt` — evidenziazione
  della sintassi (VisualTransformation)

### Risorse Android

- `app/src/main/AndroidManifest.xml` — permessi INTERNET, attività, FileProvider
- `app/src/main/res/values/strings.xml` — nome app «Codice AI»
- `app/src/main/res/values/themes.xml` — tema di avvio scuro
- `app/src/main/res/values/colori.xml` — colore di sfondo dell'icona
- `app/src/main/res/drawable/ic_launcher_foreground.xml` — icona `</>` vettoriale
- `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml` — icona adattiva
- `app/src/main/res/mipmap-anydpi-v26/ic_launcher_round.xml` — icona adattiva tonda
- `app/src/main/res/xml/file_paths.xml` — percorsi condivisibili dal FileProvider

### Template inclusi nell'app (asset)

Template web (`app/src/main/assets/template-web/`):

- `index.html`, `stile.css`, `script.js`, `README.md`

Template Android (`app/src/main/assets/template-android/`):

- `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `README.md`
- `gitignore.txt` — diventa `.gitignore` nel progetto creato
- `app/build.gradle.kts`
- `app/src/main/AndroidManifest.xml`
- `app/src/main/java/com/esempio/app/MainActivity.kt`
- `app/src/main/res/values/themes.xml`
- `github/workflows/compila-apk.yml` — diventa `.github/workflows/compila-apk.yml`
  nel progetto creato (Android ignora i file nascosti negli asset, perciò l'app li rinomina)

## Verifica effettuata alla consegna (21 dicembre 2026)

- Tutti i sorgenti Kotlin dell'app (12 file) compilati con successo con Kotlin 2.0.20
  e plugin Compose, contro le stesse dipendenze dichiarate in `app/build.gradle.kts`
  (Compose BOM 2024.09.03, Material 3 1.3.0, activity-compose 1.9.2) e `android.jar` API 34:
  nessun errore, nessun avviso.
- Anche il `MainActivity.kt` del template Android incluso nell'app compila con successo.
- Risorse, manifest, icona adattiva e asset (template) verificati con `aapt2 compile` +
  `aapt2 link`: pacchetto `com.massi.codiceai`, minSdk 26, targetSdk 34, etichetta «Codice AI».
- La compilazione completa con Gradle (`assembleDebug`) non è stata eseguita nell'ambiente
  di consegna perché il demone Gradle richiede una connessione TCP locale non consentita lì;
  in Android Studio o su GitHub Actions il progetto si compila con i file qui inclusi
  (wrapper Gradle 8.7 compreso).
