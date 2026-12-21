# La mia app Android

Progetto Android nativo (Kotlin + Jetpack Compose) creato con Codice AI.

## Come ottenere l'APK

Android non include l'SDK e Gradle sul telefono, quindi l'APK si compila in uno di questi modi:

1. **GitHub Actions (gratis, consigliato):** carica questa cartella in un repository GitHub.
   Il workflow `.github/workflows/compila-apk.yml` compila l'APK a ogni push:
   vai nella scheda **Actions** del repository, apri l'ultima esecuzione e scarica
   l'artefatto **app-debug-apk**.
2. **Android Studio sul computer:** apri la cartella del progetto e premi
   **Build > Build App Bundle(s) / APK(s) > Build APK(s)**.

## Struttura

- `app/src/main/java/com/esempio/app/MainActivity.kt` — la schermata principale
- `app/build.gradle.kts` — configurazione e dipendenze
- `.github/workflows/compila-apk.yml` — compilazione automatica su GitHub
