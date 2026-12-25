#!/bin/bash
# Usato da prova-firma.yml. Uso: prova_firma.sh <Apk> <api>
A=$1; R=shots/firma-$A-api$2.txt; : > $R; KO=0
P=$(aapt dump badging vecchia/$A.apk 2>/dev/null | sed -n "s/^package: name='\([^']*\)'.*/\1/p")
dice(){ echo "$1" | tee -a $R; }
adb root >/dev/null 2>&1; sleep 4; adb wait-for-device; adb shell settings put global hide_error_dialogs 1
apri(){ adb logcat -c; adb shell monkey -p $P -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1; sleep 12; if [ -n "$(adb shell pidof $P)" ] && ! adb logcat -b crash -d | grep -q "Process: $P"; then dice "OK $1: si apre"; else dice "KO $1: non si apre"; KO=1; fi; adb exec-out screencap -p > shots/firma-$A-api$2-$3.png; }
o=$(adb install -r -g vecchia/$A.apk 2>&1); dice "vecchia: $(echo $o | tail -c 200)"; apri "vecchia" $2 1
adb shell "mkdir -p /data/data/$P/files && echo ricordo-di-massi > /data/data/$P/files/prova-firma.txt"; adb shell am force-stop $P
o=$(adb install -r nuova/$A.apk 2>&1); if echo "$o" | grep -q Success; then dice "OK la nuova si installa sopra"; else dice "KO nuova sopra: $o"; KO=1; fi
if [ "$(adb shell cat /data/data/$P/files/prova-firma.txt | tr -d '\r')" = ricordo-di-massi ]; then dice "OK i dati sono rimasti"; else dice "KO dati persi"; KO=1; fi
apri "nuova sopra la vecchia" $2 2
o=$(adb install -r -d vecchia/$A.apk 2>&1); if echo "$o" | grep -q Success; then dice "KO la firma vecchia riesce ancora a coprire la nuova"; KO=1; else dice "OK la firma vecchia viene rifiutata: $(echo $o | grep -o 'INSTALL_[A-Z_]*' | head -1)"; fi
o=$(adb install -r nuova/$A.apk 2>&1); echo "$o" | grep -q Success && dice "OK aggiornamento con la firma nuova" || { dice "KO aggiornamento: $o"; KO=1; }
adb uninstall $P >/dev/null; o=$(adb install nuova/$A.apk 2>&1); echo "$o" | grep -q Success && dice "OK installazione da zero" || { dice "KO da zero: $o"; KO=1; }
apri "da zero" $2 3; dice "FINE KO=$KO"; exit $KO
