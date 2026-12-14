#!/usr/bin/env bash
# Prova automatica sul telefono virtuale: installa, apre, tocca i tasti, fa le foto dello schermo.
set -u
mkdir -p shots
ESITO=shots/esito.txt; : > $ESITO
PKG=com.massi.giro
adb install -r out/Giro.apk >> $ESITO 2>&1
for p in ACCESS_FINE_LOCATION ACCESS_COARSE_LOCATION POST_NOTIFICATIONS; do adb shell pm grant $PKG android.permission.$p; done
adb emu geo fix 9.1230 45.0120 || true
adb logcat -c
shot(){ sleep "${2:-2}"; adb exec-out screencap -p > "shots/$1.png"; echo "foto $1" >> $ESITO; }
# tocca il primo elemento che contiene il testo
tap(){
  adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1
  adb pull /sdcard/u.xml /tmp/u.xml >/dev/null 2>&1
  b=$(python3 - "$1" <<'P'
import re,sys
t=sys.argv[1];x=open('/tmp/u.xml',encoding='utf-8').read()
for m in re.finditer(r'<node [^>]*?text="([^"]*)"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',x):
    if t in m.group(1):
        a,b,c,d=map(int,m.groups()[1:]);print((a+c)//2,(b+d)//2);break
P
)
  if [ -z "$b" ]; then echo "NON TROVATO: $1" >> $ESITO; return 1; fi
  adb shell input tap $b; echo "toccato: $1 ($b)" >> $ESITO
}
crash(){ if adb logcat -d | grep -q "FATAL EXCEPTION"; then echo "CRASH dopo $1" >> $ESITO; adb logcat -d | grep -A30 "FATAL EXCEPTION" >> $ESITO; return 0; fi; return 1; }
adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null
shot 01-avvio 6
tap "Inizia il giro"; shot 02-giro-iniziato 5
adb emu geo fix 9.1235 45.0124 || true; sleep 2; adb emu geo fix 9.1241 45.0128 || true
shot 03-giro-gps 4
tap "Sacco non conforme"; shot 04-scheda 4
tap "Salva" ; shot 05-segnato 3
adb shell input swipe 540 1800 540 600 400; shot 06-giu 2
tap "Mappa"; shot 07-mappa 6
tap "Numeri"; shot 08-numeri 3
tap "Giro"; sleep 2
adb shell input swipe 540 1800 540 300 300; adb shell input swipe 540 1800 540 300 300; sleep 1
tap "Fine giro"; sleep 2; tap "Sì"; shot 09-resoconto 3
crash finale || echo "NESSUN CRASH" >> $ESITO
adb shell pidof $PKG >> $ESITO || echo "APP NON IN ESECUZIONE" >> $ESITO
cat $ESITO
