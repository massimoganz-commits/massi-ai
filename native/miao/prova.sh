#!/usr/bin/env bash
# Prova automatica di Miao sul telefono virtuale.
set -u
mkdir -p shots
ESITO=shots/esito-miao.txt; : > $ESITO
PKG=com.massi.miao
adb install -r out/Miao.apk >> $ESITO 2>&1
for p in POST_NOTIFICATIONS RECORD_AUDIO; do adb shell pm grant $PKG android.permission.$p; done
read W H < <(adb shell wm size | grep -o '[0-9]*x[0-9]*' | tail -1 | tr x ' ')
adb logcat -c
shot(){ sleep "${2:-2}"; adb exec-out screencap -p > "shots/m-$1.png"; echo "foto $1" >> $ESITO; }
dump0(){ adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb pull /sdcard/u.xml /tmp/u.xml >/dev/null 2>&1; }
# il telefono virtuale a volte mostra "non risponde" (di Android, non dell'app): premo Wait e vado avanti
dump(){ dump0; if grep -q "isn't responding\|non risponde" /tmp/u.xml 2>/dev/null; then w=$(trova "Wait"); [ -z "$w" ] && w=$(trova "Attendi"); [ -n "$w" ] && adb shell input tap $w; echo "chiuso avviso di sistema" >> $ESITO; sleep 2; dump0; fi; }
trova(){ python3 - "$1" <<'P'
import re,sys
t=sys.argv[1];x=open('/tmp/u.xml',encoding='utf-8').read()
ms=list(re.finditer(r'<node [^>]*?(?:text|content-desc)="([^"]*)"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',x))
hit=[m for m in ms if m.group(1).strip()==t] or [m for m in ms if t in m.group(1)]
if hit:
    a,b,c,d=map(int,hit[0].groups()[1:]);print((a+c)//2,(b+d)//2)
P
}
giu(){ adb shell input swipe $((W/2)) $((H*70/100)) $((W/2)) $((H*30/100)) 350; sleep 1; }
tap(){ for i in 1 2 3 4; do dump; b=$(trova "$1"); if [ -n "$b" ]; then adb shell input tap $b; echo "toccato: $1 ($b)" >> $ESITO; return 0; fi; [ "${2:-}" = fisso ] && break; giu; done; echo "NON TROVATO: $1" >> $ESITO; return 1; }
adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null
shot 00-avvio 6
dump; b=$(trova "Tocca il muso"); if [ -n "$b" ]; then set -- $b; adb shell input tap $1 $(( $2 - 350 )); echo "toccato muso" >> $ESITO; fi
shot 01-ascolto 2
sleep 6; shot 02-risultato 2
tap "Diario" fisso; shot 03-diario 3
tap "Scheda" fisso; shot 04-scheda 3
tap "Ho pulito la lettiera" fisso; shot 05-lettiera 2
tap "Agglomerante (argilla)"; sleep 1; giu; shot 06-scheda-giu 2
tap "Guida" fisso; shot 07-guida 3
tap "Aggiungi" fisso; sleep 2; adb shell input text "Briciola"; sleep 1; tap "Aggiungi" fisso; shot 08-nuovo-gatto 3
tap "Ascolta" fisso; shot 09-ascolta-briciola 3
adb shell am force-stop $PKG; sleep 1
adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null
shot 10-riaperta 5
if adb logcat -d | grep -q "FATAL EXCEPTION"; then echo "CRASH" >> $ESITO; adb logcat -d | grep -A40 "FATAL EXCEPTION" >> $ESITO; else echo "NESSUN CRASH" >> $ESITO; fi
adb shell pidof $PKG >> $ESITO || echo "APP NON IN ESECUZIONE" >> $ESITO
cat $ESITO
