#!/usr/bin/env bash
# Prova automatica di Amiche sul telefono virtuale.
set -u
mkdir -p shots
ESITO=shots/esito-amiche.txt; : > $ESITO
PKG=com.massi.amiche
adb install -r out/Amiche.apk >> $ESITO 2>&1
for p in CAMERA RECORD_AUDIO; do adb shell pm grant $PKG android.permission.$p; done
read W H < <(adb shell wm size | grep -o '[0-9]*x[0-9]*' | tail -1 | tr x ' ')
adb logcat -c
shot(){ sleep "${2:-2}"; adb exec-out screencap -p > "shots/a-$1.png"; echo "foto $1" >> $ESITO; }
dump0(){ adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb pull /sdcard/u.xml /tmp/u.xml >/dev/null 2>&1; }
dump(){ dump0; if grep -q "isn't responding\|non risponde" /tmp/u.xml 2>/dev/null; then w=$(trova "Wait"); [ -z "$w" ] && w=$(trova "Attendi"); [ -n "$w" ] && adb shell input tap $w; echo "chiuso avviso di sistema" >> $ESITO; sleep 2; dump0; fi; }
trova(){ python3 - "$1" <<'P'
import re,sys,html
t=sys.argv[1];x=open('/tmp/u.xml',encoding='utf-8').read()
ms=[m for k in ('text','content-desc') for m in re.finditer(r'<node [^>]*? '+k+r'="([^"]+)"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',x)]
hit=[m for m in ms if html.unescape(m.group(1)).strip()==t] or [m for m in ms if t in html.unescape(m.group(1))]
if hit:
    a,b,c,d=map(int,hit[0].groups()[1:]);print((a+c)//2,(b+d)//2)
P
}
giu(){ adb shell input swipe $((W/2)) $((H*70/100)) $((W/2)) $((H*30/100)) 350; sleep 1; }
tap(){ for i in 1 2 3 4; do dump; b=$(trova "$1"); if [ -n "$b" ]; then adb shell input tap $b; echo "toccato: $1 ($b)" >> $ESITO; return 0; fi; [ "${2:-}" = fisso ] && break; giu; done; echo "NON TROVATO: $1" >> $ESITO; return 1; }
adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null
shot 00-elenco 20
tap "Storia di Erika" fisso; for i in 1 2 3 4 5; do shot 00b-storia-$i 1; done
tap "Chiudi la storia" fisso; sleep 1
dump; grep -q 'content-desc="online"' /tmp/u.xml && echo "pallino online: c'è" >> $ESITO || echo "ERRORE: manca il pallino online" >> $ESITO
tap "Erika" fisso; shot 01-chat-erika 20
adb shell pidof $PKG > /dev/null && echo "in chat: app viva" >> $ESITO || { echo "ERRORE: app chiusa aprendo la chat" >> $ESITO; adb logcat -b crash -d | head -60 >> $ESITO; }
dump; for k in "🔊 Leggi" "⬇ Scarica" "↗ Condividi"; do [ -n "$(trova "$k")" ] && echo "tasto $k: c'è" >> $ESITO || echo "ERRORE: manca il tasto $k" >> $ESITO; done
tap "⬇ Scarica" fisso; shot 01b-scaricato 1
tap "Messaggio" fisso; sleep 1; adb shell input text "Ciao%samore%scome%sstai"; sleep 1
dump; b=$(trova "➤"); [ -n "$b" ] && adb shell input tap $b && echo "inviato" >> $ESITO
shot 02-inviato 3
sleep 35; shot 03-risposta 1
dump; grep -o 'text="[^"]*"' /tmp/u.xml | grep -v 'text=""' | head -30 >> $ESITO
tap "＋" fisso; shot 04-allegati 2
tap "Canzone" fisso; shot 05-canzone 40
tap "📞" fisso; shot 06-chiamata 15
dump; b=$(trova "📵"); [ -n "$b" ] && adb shell input tap $b && echo "chiusa" >> $ESITO
shot 07-dopo-chiamata 3
tap "Erika" fisso; shot 08-scheda 3
giu; shot 09-scheda-giu 2
tap "← Chat" fisso; sleep 2
tap "←" fisso; shot 10-elenco-dopo 3
tap "Rubrica" fisso; shot 11-rubrica 8
tap "← Chat" fisso; sleep 2
tap "Cerca o crea un contatto" fisso; sleep 1; adb shell input text "Monica%sbionda%s40%sanni"; shot 12-cerca 3
tap "Crea" fisso; shot 13-creata 40
adb shell input keyevent KEYCODE_BACK; sleep 2
dump; b=$(trova "👤"); [ -z "$b" ] && b=$(trova "Profilo"); [ -n "$b" ] && adb shell input tap $b
shot 14-profilo 3
adb shell am force-stop $PKG; sleep 1
adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null
shot 15-riaperta 6
adb logcat -b crash -d | grep -v "^---" | head -60 >> $ESITO   # il registro normale si riempie e l'errore si perde
if [ -n "$(adb logcat -b crash -d | grep "FATAL EXCEPTION")" ] || adb logcat -d | grep -q "FATAL EXCEPTION"; then echo "CRASH" >> $ESITO; adb logcat -d | grep -A40 "FATAL EXCEPTION" >> $ESITO; else echo "NESSUN CRASH" >> $ESITO; fi
adb shell pidof $PKG >> $ESITO || echo "APP NON IN ESECUZIONE" >> $ESITO
cat $ESITO
