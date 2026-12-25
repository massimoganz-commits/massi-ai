#!/bin/bash
# Usato da controllo.yml: la prova dell'app, poi 2500 tocchi a caso per cercare chiusure improvvise e blocchi.
A=$1; mkdir -p /tmp/bin shots; printf '#!/bin/sh\nexec timeout 90 %s "$@"\n' "$(command -v adb)" > /tmp/bin/adb; chmod +x /tmp/bin/adb; ADB=$(command -v adb); export PATH=/tmp/bin:$PATH
adb shell settings put global hide_error_dialogs 1   # il Pixel Launcher del telefono virtuale a volte si pianta e copriva le app
# come il Vivo X200 Pro di Massi: schermo 1260x2800, caratteri grandi, barra dei gesti, GPS a Casteggio (25/12)
adb shell wm size 1260x2800; adb shell wm density 480; adb shell settings put system font_scale 1.3; adb shell cmd overlay enable-exclusive com.android.internal.systemui.navbar.gestural >/dev/null 2>&1; adb emu geo fix 9.1240 45.0120 >/dev/null 2>&1; sleep 3
timeout 1300 bash native/$A/prova.sh > shots/uscita-$A.txt 2>&1; echo "prova.sh finita con $?" >> shots/uscita-$A.txt
R=shots/scimmia-$A.txt; : > $R
for f in out/*.apk; do
  P=$(aapt dump badging "$f" 2>/dev/null | sed -n "s/^package: name='\([^']*\)'.*/\1/p"); V=$(aapt dump badging "$f" 2>/dev/null | sed -n "s/.*versionCode='\([^']*\)'.*/\1/p" | head -1)
  echo "== $f $P versione $V" >> $R; adb install -r -g "$f" >> $R 2>&1
  for s in ${GIRI:-11 57}; do
    adb logcat -c; timeout 300 $ADB shell monkey -p $P -s $s --throttle 120 --pct-syskeys 0 --pct-appswitch 2 --pct-rotation 2 --ignore-security-exceptions 1250 > /tmp/m.txt 2>&1
    echo "-- giro $s: $(grep -E 'Events injected|aborted|CRASH|NOT RESPONDING' /tmp/m.txt | tr '\n' ' ' | cut -c1-300)" >> $R
    grep -A25 -E '^// (CRASH|Long Msg)|ANR in' /tmp/m.txt | head -45 >> $R; adb root >/dev/null 2>&1; sleep 2; f=$(adb shell "ls -t /data/anr 2>/dev/null | head -1" | tr -d "\r"); grep -q "NOT RESPONDING" /tmp/m.txt && adb shell "cat /data/anr/$f" | grep -A45 "^\"main\"" | head -60 >> $R; adb logcat -b crash -d | grep -v '^---' | head -40 >> $R
    adb logcat -d | grep -E 'ANR in|chromium.*(Uncaught|TypeError|ReferenceError)' | cut -c1-300 | sort -u | head -12 >> $R
    adb shell screencap -p /sdcard/s.png; adb pull /sdcard/s.png shots/scimmia-$A-$s.png > /dev/null 2>&1; adb shell am force-stop $P
  done
done
