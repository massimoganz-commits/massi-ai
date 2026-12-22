#!/usr/bin/env bash
# Prova automatica di Codice Massi sul telefono virtuale.
set -u
mkdir -p shots
ESITO=shots/esito-codice.txt; : > $ESITO
PKG=com.massi.codice
adb install -r out/Codice.apk >> $ESITO 2>&1
read W H < <(adb shell wm size | grep -o '[0-9]*x[0-9]*' | tail -1 | tr x ' ')
adb logcat -c
adb shell settings put global hide_error_dialogs 1   # avvisi di altre app (es. Pixel Launcher) non coprono i tasti
shot(){ sleep "${2:-2}"; adb exec-out screencap -p > "shots/c-$1.png"; echo "foto $1" >> $ESITO; dump0; cp /tmp/u.xml "shots/x-$1.txt"; }
# niente xml vecchio: se il dump fallisce lo scrivo nell'esito invece di toccare punti sbagliati
dump0(){ rm -f /tmp/u.xml; adb shell rm -f /sdcard/u.xml; r=$(adb shell uiautomator dump /sdcard/u.xml 2>&1); adb pull /sdcard/u.xml /tmp/u.xml >/dev/null 2>&1; [ -s /tmp/u.xml ] || { echo "DUMP FALLITO: $r" >> $ESITO; : > /tmp/u.xml; }; }
dump(){ dump0; if grep -q 'package="android"' /tmp/u.xml 2>/dev/null && grep -q "isn't responding\|non risponde" /tmp/u.xml; then w=$(trova "Wait"); [ -z "$w" ] && w=$(trova "Attendi"); [ -n "$w" ] && adb shell input tap $w; echo "chiuso avviso di sistema" >> $ESITO; sleep 2; dump0; fi; }
trova(){ python3 - "$1" <<'P'
import re,sys,html
t=sys.argv[1];x=open('/tmp/u.xml',encoding='utf-8').read()
# guardo sia text sia content-desc (prima trovava solo il text, e i tasti con descrizione non li vedeva mai)
ms=[]
for n in re.finditer(r'<node [^>]*>',x):
    a=n.group(0); b=re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',a)
    if not b: continue
    for k in ('text','content-desc'):
        v=re.search(k+r'="([^"]*)"',a)
        if v and v.group(1): ms.append((html.unescape(v.group(1)).strip(),b))
hit=[b for v,b in ms if v==t] or [b for v,b in ms if t in v]
if hit:
    a,b,c,d=map(int,hit[0].groups());print((a+c)//2,(b+d)//2)
P
}
giu(){ adb shell input swipe $((W/2)) $((H*70/100)) $((W/2)) $((H*30/100)) 350; sleep 1; }
tap(){ for i in 1 2 3 4; do dump; b=$(trova "$1"); if [ -n "$b" ]; then adb shell input tap $b; echo "toccato: $1 ($b)" >> $ESITO; return 0; fi; [ "${2:-}" = fisso ] && break; giu; done; echo "NON TROVATO: $1" >> $ESITO; return 1; }
# aspetta che una scritta sparisca (o compaia), con un tempo massimo
finche(){ for i in $(seq 1 $3); do dump; if [ "$1" = via ]; then grep -q "$2" /tmp/u.xml || return 0; else grep -q "$2" /tmp/u.xml && return 0; fi; sleep 3; done; echo "TEMPO SCADUTO: $1 $2" >> $ESITO; }
tastiera_via(){ adb shell dumpsys input_method | grep -q mInputShown=true && adb shell input keyevent 111; sleep 1; }
adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null
shot 00-avvio 8
tap "Crea una calcolatrice" fisso; sleep 3
finche via "sta scrivendo\|decide cosa\|Scrivo \|Provo l\|Correggo\|Ricontrollo\|non risponde:" 100; shot 01-agente 2
dump; grep -o 'text="✎ [^"]*"' /tmp/u.xml >> $ESITO
tap "Anteprima" fisso; shot 02-anteprima 5
# la calcolatrice creata deve funzionare davvero: 7 + 8 = 15, premendo i suoi tasti nell'anteprima
esatto(){ python3 - "$@" <<'P'
import re,sys,html
x=open('/tmp/u.xml',encoding='utf-8').read()
for n in re.finditer(r'<node [^>]*>',x):
    a=n.group(0); b=re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',a); v=re.search(r' text="([^"]*)"',a); k=re.search(r'content-desc="([^"]*)"',a)
    if b and 'Button' in a and any(html.unescape(m.group(1)).strip() in sys.argv[1:] for m in (v,k) if m):
        p,q,r,s=map(int,b.groups()); print((p+r)//2,(q+s)//2); break
P
}
for n in 7 + 8 =; do for z in 1 2 3 4; do dump; [ -n "$(esatto $n)" ] && break; sleep 2; done; case $n in +) b=$(esatto + ＋ Più);; =) b=$(esatto = Uguale);; *) b=$(esatto $n);; esac
  if [ -n "$b" ]; then adb shell input tap $b; else echo "CALCOLATRICE: tasto $n non trovato" >> $ESITO; fi; sleep 1; done
shot 02b-conto 1
if grep -oE '(text|content-desc)="15"' /tmp/u.xml >/dev/null; then echo "CALCOLATRICE OK: 7+8=15" >> $ESITO; else echo "CALCOLATRICE NON FUNZIONA" >> $ESITO; fi
tap "Editor" fisso; tap "Apri index.html" fisso; shot 03-editor 3
tastiera_via; tap "Terminale" fisso; tap "Comando" fisso; adb shell input text "ls%s-la"; adb shell input keyevent 66; shot 04-terminale 3
dump; grep -c 'index.html' /tmp/u.xml >> $ESITO
tastiera_via
tap "File" fisso; shot 05-file 2
tap "Cambia progetto" fisso; shot 06-progetti 2
# il progetto nella lista (non il titolo in alto, che riapre i progetti)
dump; b=$(python3 - <<'P'
import re
x=open('/tmp/u.xml',encoding='utf-8').read()
m=list(re.finditer(r'<node [^>]*?text="Benvenuto"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',x))
if m:
    a,b,c,d=map(int,m[-1].groups()); print((a+c)//2,(b+d)//2)
P
); [ -n "$b" ] && adb shell input tap $b && echo "toccato progetto Benvenuto ($b)" >> $ESITO; sleep 1
tap "Crea APK" fisso; shot 07-dialogo-apk 2
dump; grep -o 'Pacchetto: [^"]*' /tmp/u.xml >> $ESITO
b=$(python3 - <<'P'
import re
x=open('/tmp/u.xml',encoding='utf-8').read()
m=[g for g in re.finditer(r'<node [^>]*?text="Crea APK"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',x)]
if m:
    a,b,c,d=map(int,m[-1].groups()); print((a+c)//2,(b+d)//2)
P
)
[ -n "$b" ] && adb shell input tap $b
finche su "App pronta" 20; shot 08-apk-pronto 1
dump; grep -o 'App pronta[^"]*\|Non è riuscito[^"]*' /tmp/u.xml >> $ESITO
tap "Chiudi" fisso
# l'app creata: si installa davvero, si apre e ha la sua icona tra le app del telefono
adb root >/dev/null 2>&1; sleep 4; adb wait-for-device
A=$(adb shell ls /data/data/$PKG/cache/apk/ | tr -d '\r' | grep '\.apk$' | head -1); adb pull "/data/data/$PKG/cache/apk/$A" /tmp/creata.apk >/dev/null 2>&1
N=$(unzip -Z1 /tmp/creata.apk | grep '^res/.*png$'); unzip -p /tmp/creata.apk "$N" > shots/c-08b-icona.png
echo "app creata: $A, icona $N, installazione: $(adb install -r /tmp/creata.apk 2>&1 | tail -1)" >> $ESITO
adb shell am force-stop com.google.android.apps.nexuslauncher; adb shell input keyevent 3; sleep 4
adb shell input swipe $((W/2)) $((H*85/100)) $((W/2)) $((H*20/100)) 300; shot 08c-tra-le-app 4
adb shell monkey -p com.massi.benvenuto -c android.intent.category.LAUNCHER 1 >/dev/null; shot 08d-app-creata 5
adb shell am force-stop $PKG; sleep 1
adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null
shot 09-riaperta 5
adb logcat -d -s Codice >> $ESITO
adb logcat -d > shots/logcat-codice.txt   # tutto il registro: per capire perché a volte l'app si chiude dopo l'agente
if adb logcat -d | grep -q "FATAL EXCEPTION"; then echo "CRASH" >> $ESITO; adb logcat -d | grep -A40 "FATAL EXCEPTION" >> $ESITO; else echo "NESSUN CRASH" >> $ESITO; fi
adb shell pidof $PKG >> $ESITO || echo "APP NON IN ESECUZIONE" >> $ESITO
cat $ESITO
