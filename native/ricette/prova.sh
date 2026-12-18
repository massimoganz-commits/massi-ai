#!/usr/bin/env bash
# Prova automatica di Ricette sul telefono virtuale.
set -u
mkdir -p shots
ESITO=shots/esito-ricette.txt; : > $ESITO
PKG=com.massi.ricette
adb install -r out/Ricette.apk >> $ESITO 2>&1
read W H < <(adb shell wm size | grep -o '[0-9]*x[0-9]*' | tail -1 | tr x ' ')
adb logcat -c
shot(){ sleep "${2:-2}"; adb exec-out screencap -p > "shots/r-$1.png"; echo "foto $1" >> $ESITO; }
dump0(){ adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb pull /sdcard/u.xml /tmp/u.xml >/dev/null 2>&1; }
dump(){ dump0; if grep -q "isn't responding\|non risponde" /tmp/u.xml 2>/dev/null; then w=$(trova "Wait"); [ -z "$w" ] && w=$(trova "Attendi"); [ -n "$w" ] && adb shell input tap $w; echo "chiuso avviso di sistema" >> $ESITO; sleep 2; dump0; fi; }
trova(){ python3 - "$1" <<'P'
import re,sys,html
t=sys.argv[1];x=open('/tmp/u.xml',encoding='utf-8').read()
ms=list(re.finditer(r'<node [^>]*?(?:text|content-desc)="([^"]*)"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',x))
hit=[m for m in ms if html.unescape(m.group(1)).strip()==t] or [m for m in ms if t in html.unescape(m.group(1))]
if hit:
    a,b,c,d=map(int,hit[0].groups()[1:]);print((a+c)//2,(b+d)//2)
P
}
giu(){ adb shell input swipe $((W/2)) $((H*70/100)) $((W/2)) $((H*30/100)) 350; sleep 1; }
tap(){ for i in 1 2 3 4; do dump; b=$(trova "$1"); if [ -n "$b" ]; then adb shell input tap $b; echo "toccato: $1 ($b)" >> $ESITO; return 0; fi; [ "${2:-}" = fisso ] && break; giu; done; echo "NON TROVATO: $1" >> $ESITO; return 1; }
adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null
shot 00-home 6
tap "🌙" fisso; shot 00b-scuro 3
tap "⚙️" fisso; shot 00c-impostazioni 3
adb shell input keyevent KEYCODE_BACK; sleep 2
giu; shot 01-home-giu 2
tap "Pasta e patate"; shot 02-ricetta 2
tap "+" fisso; tap "+" fisso; shot 03-porzioni 2
giu; shot 04-ricetta-giu 2
giu; shot 04b-costi 2
tap "Raccontamelo"; sleep 25; giu; shot 04c-scopri 1
for k in 1 2 3; do adb shell input swipe $((W/2)) $((H*30/100)) $((W/2)) $((H*80/100)) 300; done; sleep 1; tap "←" fisso; shot 04d-tasto-indietro 2; dump; grep -q "Cuciniamo" /tmp/u.xml && echo "ERRORE: il tasto ← non torna indietro" >> $ESITO || echo "tasto ← ok" >> $ESITO
tap "Pasta e patate"; sleep 2
tap "Cuciniamo" fisso; shot 05-cucina 3
tap "Avanti →" fisso; shot 06-cucina-2 2
tap "✕" fisso; sleep 1
tap "🛒 Spesa"; shot 07-spesa 3
tap "Estere" fisso; shot 08-estere 3
tap "Africa" fisso; shot 08b-africa 2
tap "Algeria" fisso; shot 08c-algeria 2
tap "Un'altra ricetta" fisso; sleep 45; shot 08d-altra-ricetta 1
dump; if grep -q "Limite gratuito" /tmp/u.xml; then echo "Un'altra ricetta: limite gratuito, messaggio chiaro ok" >> $ESITO; elif grep -q "Non riesco a collegarmi" /tmp/u.xml; then echo "ERRORE: Un'altra ricetta non risponde" >> $ESITO; else echo "Un'altra ricetta: ok, ricetta creata" >> $ESITO; fi
tap "←" fisso; sleep 2
adb shell input keyevent KEYCODE_BACK; sleep 1
tap "Cerca piatto o ingrediente" fisso; sleep 1; adb shell input text "Senegal"; sleep 1
if adb shell dumpsys input_method | grep -q "mInputShown=true"; then adb shell input keyevent KEYCODE_BACK; sleep 1; fi
shot 08e-senegal 2
tap "Thiéboudienne"; sleep 2; giu; giu; giu; giu; shot 08f-varianti 2
dump; grep -q "Varianti" /tmp/u.xml && echo "varianti presenti" >> $ESITO || echo "ERRORE: varianti non viste" >> $ESITO
tap "←" fisso; sleep 2
tap "Cosa ho" fisso; sleep 1
tap "es. uova, patate, cipolla" fisso; sleep 1; adb shell input text "uova,%spatate,%scipolla"; sleep 1
adb shell input keyevent KEYCODE_BACK; sleep 1
tap "Cerca tra le ricette" fisso; shot 09-cosa-ho 3
tap "Inventa" fisso; shot 10-inventata 45
adb shell input keyevent KEYCODE_BACK; sleep 2
tap "Settimana" fisso; shot 11-settimana 3
adb shell am force-stop $PKG; sleep 1
adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null
shot 12-riaperta 5
if adb logcat -d | grep -q "FATAL EXCEPTION"; then echo "CRASH" >> $ESITO; adb logcat -d | grep -A40 "FATAL EXCEPTION" >> $ESITO; else echo "NESSUN CRASH" >> $ESITO; fi
adb shell pidof $PKG >> $ESITO || echo "APP NON IN ESECUZIONE" >> $ESITO
cat $ESITO
