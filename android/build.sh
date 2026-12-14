#!/usr/bin/env bash
# Costruisce un APK per ogni app web del sito Massi AI.
# Uso: android/build.sh  (serve ANDROID_HOME con build-tools e platforms)
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
OUT="$ROOT/android/out"; rm -rf "$OUT"; mkdir -p "$OUT"
SITE="https://massimoganz-commits.github.io/massi-ai/"
BT="$(ls -d "$ANDROID_HOME"/build-tools/* | grep -E '/[0-9.]+$' | sort -V | tail -1)"
PLAT="$(ls -d "$ANDROID_HOME"/platforms/android-* | grep -E 'android-[0-9]+$' | sort -V | tail -1)"
JAR="$PLAT/android.jar"
API="${PLAT##*-}"
KS="$ROOT/android/massi.keystore"
VERSION="${VERSION:-1}"
echo "build-tools: $BT  platform: $PLAT"

# cartella | nome sul telefono
APPS="
.|Massi AI
amiche|Amiche
differenziata|Casteggio Pulita
erika|Erika
filosofo|Il Filosofo
fleet|Fleet Ambiente
ganz|Ganz
giro|Giro
melodia|Melodia
miao|Miao
moviola|Moviola
ristorante|Tavola
scadenze|Scadenze
scanner|Etichetta Chiara
scatto|Scatto
soraya|Soraya
turni|Turni
"

echo "$APPS" | while IFS='|' read -r dir name; do
  [ -z "$dir" ] && continue
  if [ "$dir" = "." ]; then id="massiai"; url="$SITE"; icondir="$ROOT"; file="MassiAI"
  else id="$dir"; url="$SITE$dir/"; icondir="$ROOT/$dir"; file="${name// /}"; fi
  pkg="com.massi.$id"
  icon="$icondir/icon-512.png"; [ -f "$icon" ] || icon="$ROOT/icon-512.png"
  W="$(mktemp -d)"
  mkdir -p "$W/res/drawable-nodpi" "$W/src" "$W/gen" "$W/classes" "$W/dex" "$W/assets/www"
  # tutto il codice dell'app va dentro l'APK
  if [ "$dir" = "." ]; then find "$ROOT" -maxdepth 1 -type f ! -name '.*' -exec cp {} "$W/assets/www/" \;
  else mkdir -p "$W/assets/www/$dir" && cp -r "$ROOT/$dir/." "$W/assets/www/$dir/"; fi
  cp "$icon" "$W/res/drawable-nodpi/ic_launcher.png"
  sed -e "s#__PKG__#$pkg#g" -e "s#__NAME__#$name#g" -e "s#__VER__#$VERSION#g" -e "s#__API__#$API#g" \
      "$ROOT/android/AndroidManifest.xml" > "$W/AndroidManifest.xml"
  mkdir -p "$W/src/${pkg//.//}"
  sed -e "s#__PKG__#$pkg#g" -e "s#__URL__#$url#g" "$ROOT/android/MainActivity.java" > "$W/src/${pkg//.//}/MainActivity.java"

  "$BT/aapt2" compile --dir "$W/res" -o "$W/res.zip"
  "$BT/aapt2" link -I "$JAR" --manifest "$W/AndroidManifest.xml" -o "$W/base.apk" \
      --java "$W/gen" --min-sdk-version 24 --target-sdk-version "$API" -A "$W/assets" "$W/res.zip"
  javac -source 8 -target 8 -nowarn -bootclasspath "$JAR" -classpath "$JAR" -d "$W/classes" \
      $(find "$W/src" "$W/gen" -name '*.java')
  "$BT/d8" --min-api 24 --lib "$JAR" --output "$W/dex" $(find "$W/classes" -name '*.class')
  (cd "$W/dex" && zip -q -j "$W/base.apk" classes.dex)
  "$BT/zipalign" -f 4 "$W/base.apk" "$W/aligned.apk"
  "$BT/apksigner" sign --ks "$KS" --ks-pass pass:massi123 --key-pass pass:massi123 \
      --out "$OUT/$file.apk" "$W/aligned.apk"
  "$BT/apksigner" verify "$OUT/$file.apk"
  echo "OK  $file.apk  ->  $url"
  rm -rf "$W"
done
ls -la "$OUT"
