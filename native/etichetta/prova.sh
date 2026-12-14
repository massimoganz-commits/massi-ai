#!/usr/bin/env bash
# Prova automatica di Etichetta Chiara sul telefono virtuale.
set -u
mkdir -p shots
ESITO=shots/esito-etichetta.txt; : > $ESITO
PKG=com.massi.scanner
adb install -r out/Etichetta.apk >> $ESITO 2>&1
for p in POST_NOTIFICATIONS CAMERA RECORD_AUDIO; do adb shell pm grant $PKG android.permission.$p; done
read W H < <(adb shell wm size | grep -o '[0-9]*x[0-9]*' | tail -1 | tr x ' ')
adb logcat -c
shot(){ sleep "${2:-2}"; adb exec-out screencap -p > "shots/e-$1.png"; echo "foto $1" >> $ESITO; }
dump0(){ adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb pull /sdcard/u.xml /tmp/u.xml >/dev/null 2>&1; }
dump(){ dump0; if grep -q "isn't responding\|non risponde" /tmp/u.xml 2>/dev/null; then w=$(trova "Wait"); [ -z "$w" ] && w=$(trova "Attendi"); [ -n "$w" ] && adb shell input tap $w; echo "chiuso avviso di sistema" >> $ESITO; sleep 2; dump0; fi; }
trova(){ python3 - "$1" <<'P'
import re,sys
t=sys.argv[1];x=open('/tmp/u.xml',encoding='utf-8').read()
ms=[]
for n in re.findall(r'<node [^>]*>',x):
    bb=re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',n)
    if not bb: continue
    for k in ('text','content-desc'):
        v=re.search(k+r'="([^"]*)"',n)
        if v and v.group(1).strip(): ms.append((v.group(1).strip(),tuple(map(int,bb.groups()))))
hit=[m for m in ms if m[0]==t] or [m for m in ms if t in m[0]]
if hit:
    a,b,c,d=hit[0][1];print((a+c)//2,(b+d)//2)
P
}
giu(){ adb shell input swipe $((W/2)) $((H*70/100)) $((W/2)) $((H*30/100)) 350; sleep 1; }
tap(){ for i in 1 2 3 4; do dump; b=$(trova "$1"); if [ -n "$b" ]; then adb shell input tap $b; echo "toccato: $1 ($b)" >> $ESITO; return 0; fi; [ "${2:-}" = fisso ] && break; giu; done; echo "NON TROVATO: $1" >> $ESITO; return 1; }
codice(){ tap "Scrivi il codice" fisso || tap "Scrivi" fisso; sleep 2; adb shell input text "$1"; sleep 1; tap "Cerca" fisso; sleep 12; }
adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null
shot 00-avvio 6
tap "Scansiona un prodotto" fisso; shot 01-fotocamera 5
tap "✕" fisso; sleep 2
codice 3017620422003
shot 02-risultato 1
dump; grep -q "Nutella\|nutella\|Prodotto non trovato\|Nessuna connessione" /tmp/u.xml && echo "RISULTATO OK" >> $ESITO || echo "RISULTATO ASSENTE" >> $ESITO
giu; shot 03-risultato-giu 2
dump; grep -q "Provenienza" /tmp/u.xml && echo "PROVENIENZA OK" >> $ESITO; grep -o "text=\"[^\"]*Prodotto a[^\"]*\"\|text=\"[^\"]*registrato in[^\"]*\"" /tmp/u.xml >> $ESITO
giu; giu; shot 04-additivi 2
adb shell input keyevent KEYCODE_BACK; sleep 2
codice 8076809513753
shot 05-secondo 1
tap "In lista"; sleep 1
tap "Confronta"; sleep 3
tap "Scrivi" fisso; sleep 2; adb shell input text "3017620422003"; sleep 1; tap "Cerca" fisso; sleep 12
shot 06-confronto 1
for i in 1 2 3 4 5; do dump; [ -n "$(trova Cronologia)" ] && break; adb shell input keyevent KEYCODE_BACK; sleep 2; done
tap "Cronologia" fisso; shot 07-cronologia 3
tap "Spesa" fisso; shot 08-lista 3
tap "Dispensa" fisso; shot 09-dispensa 2
tap "Assistente" fisso; shot 10-assistente 3
tap "Quali additivi evitare?" fisso; sleep 25; shot 11-risposta 1
tap "Opzioni" fisso; shot 12-opzioni 3
adb shell am force-stop $PKG; sleep 1
adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null
shot 13-riaperta 5
adb logcat -b crash -d | head -60 >> $ESITO
if adb logcat -d | grep -q "FATAL EXCEPTION"; then echo "CRASH" >> $ESITO; adb logcat -d | grep -A40 "FATAL EXCEPTION" >> $ESITO; else echo "NESSUN CRASH" >> $ESITO; fi
adb shell pidof $PKG >> $ESITO || echo "APP NON IN ESECUZIONE" >> $ESITO
cat $ESITO
