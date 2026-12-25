#!/bin/bash
# Mette la firma nuova e segreta (col passaggio dalla vecchia, così si installa sopra) su una o più APK già costruite.
# Uso: strumenti/firma.sh app.apk [altra.apk ...]   La firma sta in firma/ di massi-privato, oppure in $FIRMA_DIR.
set -euo pipefail
F="${FIRMA_DIR:-$(cd "$(dirname "$0")/.." && pwd)/firma}"
for x in vecchia.keystore vecchia-password.txt nuova.p12 nuova-password.txt passaggio.lineage; do [ -s "$F/$x" ] || { echo "FERMO: manca $x, non firmo"; exit 1; }; done
A=$(ls -d "${ANDROID_HOME:-/nessuno}"/build-tools/*/apksigner 2>/dev/null | sort -V | tail -1 || true); [ -n "$A" ] || A=$(command -v apksigner) || { echo "FERMO: manca apksigner"; exit 1; }
# da Android 9 in poi vale la firma nuova; gli attrezzi recenti di loro partirebbero solo da Android 13
R=""; "$A" sign --help 2>/dev/null | grep -q -- --rotation-min-sdk-version && R="--rotation-min-sdk-version 28"
IMPRONTA=567e78935ff703eee606a408d7c782a12db0a6022ef18e1d0de0b91b99c271e4
for f in "$@"; do
  t="$f.nuova"
  "$A" sign $R --lineage "$F/passaggio.lineage" --out "$t" --ks "$F/vecchia.keystore" --ks-pass "file:$F/vecchia-password.txt" --next-signer --ks "$F/nuova.p12" --ks-pass "file:$F/nuova-password.txt" "$f"
  "$A" verify --min-sdk-version 28 --print-certs "$t" 2>/dev/null | grep -q "$IMPRONTA" || { rm -f "$t"; echo "FERMO: $f non ha preso la firma nuova"; exit 1; }
  mv "$t" "$f"; rm -f "$t.idsig" "$f.idsig"; echo "firma nuova: $f"
done
