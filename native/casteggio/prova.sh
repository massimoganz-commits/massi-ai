#!/usr/bin/env bash
# Prova automatica di Casteggio Pulita sul telefono virtuale.
set -u
mkdir -p shots
ESITO=shots/esito-casteggio.txt; : > $ESITO
PKG=com.massi.differenziata
adb install -r out/Casteggio.apk >> $ESITO 2>&1
read W H < <(adb shell wm size | grep -o '[0-9]*x[0-9]*' | tail -1 | tr x ' ')
adb logcat -c
shot(){ sleep "${2:-2}"; adb exec-out screencap -p > "shots/c-$1.png"; echo "foto $1" >> $ESITO; }
dump0(){ adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb pull /sdcard/u.xml /tmp/u.xml >/dev/null 2>&1; }
dump(){ dump0; if grep -q "isn't responding\|non risponde" /tmp/u.xml 2>/dev/null; then w=$(trova "Wait"); [ -z "$w" ] && w=$(trova "Attendi"); [ -n "$w" ] && adb shell input tap $w; echo "chiuso avviso di sistema" >> $ESITO; sleep 2; dump0; fi; }
trova(){ python3 - "$1" <<'P'
import re,sys,html
t=sys.argv[1];x=open('/tmp/u.xml',encoding='utf-8').read()
nodi=[]
for m in re.finditer(r'<node [^>]*>',x):
    n=m.group(0); b=re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',n)
    if not b: continue
    for a in ('text','content-desc'):
        v=re.search(a+r'="([^"]*)"',n)
        if v and v.group(1): nodi.append((html.unescape(v.group(1)).strip(),b))
hit=[b for v,b in nodi if v==t] or [b for v,b in nodi if t in v]
if hit:
    a,b2,c,d=map(int,hit[0].groups());print((a+c)//2,(b2+d)//2)
P
}
giu(){ adb shell input swipe $((W/2)) $((H*70/100)) $((W/2)) $((H*30/100)) 350; sleep 1; }
tap(){ for i in 1 2 3 4; do dump; b=$(trova "$1"); if [ -n "$b" ]; then adb shell input tap $b; echo "toccato: $1 ($b)" >> $ESITO; return 0; fi; [ "${2:-}" = fisso ] && break; giu; done; echo "NON TROVATO: $1" >> $ESITO; return 1; }
adb shell pm grant $PKG android.permission.ACCESS_FINE_LOCATION
adb shell pm grant $PKG android.permission.ACCESS_COARSE_LOCATION
adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS
adb emu geo fix 9.1253 45.0128
adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null
shot 01-mappa 12
adb shell cmd statusbar collapse
tap "Cassonetti" fisso; shot 02-cassonetti 25
tap "Dove sono" fisso; shot 03-dove-sono 5
adb shell input tap $((W/2)) $((H*55/100)); shot 04-tocco-mappa 6
dump; grep -q "Segnala un problema qui" /tmp/u.xml && echo "tocco mappa ok" >> $ESITO || echo "ERRORE: tocco mappa senza scheda" >> $ESITO
tap "Chiudi" fisso; sleep 1
tap "Cerca" fisso; shot 05-cerca 3
adb shell input text "farmacia"; shot 06-cerca-farmacia 6
tap "Cerca su internet" fisso; shot 07-cerca-online 25
adb shell input keyevent KEYCODE_BACK; sleep 1
tap "Indietro" fisso; sleep 2
tap "💊 Farmacie" fisso; shot 08-farmacie 25
tap "⏺ Registra" fisso; sleep 3
for i in 1 2 3 4 5 6 7 8; do adb emu geo fix $(python3 -c "print(9.1253+$i*0.0006, 45.0128+$i*0.0004)"); sleep 3; done
shot 09-registrazione 2
tap "■ Ferma e salva" fisso; shot 10-giro-salvato 3
tap "Archivio" fisso; shot 11-archivio 8
dump; b=$(python3 - <<'Q'
import re
x=open('/tmp/u.xml',encoding='utf-8').read()
m=re.findall(r'text="✋ (\d+)',x)
print(len(m))
Q
); echo "righe archivio visibili: $b" >> $ESITO
adb shell input tap $((W/2)) $((H*55/100)); shot 12-dettaglio 8
giu; shot 13-dettaglio-giu 2
tap "Indietro" fisso; sleep 2
tap "Segnala" fisso; shot 14-segnala 3
tap "Cassonetto pieno" fisso; tap "Sono qui" fisso; sleep 5; giu; shot 15-segnala-dove 3
tap "Giri" fisso; shot 16-giri 4
tap "🗺️ Vedi" fisso; shot 17-giro-mappa 5
tap "Guida" fisso; shot 18-guida 3
tap "Cosa devi buttare?" fisso; adb shell input text "pizza"; sleep 2
dumpsys_kb(){ adb shell dumpsys input_method | grep -q "mInputShown=true"; }
dumpsys_kb && adb shell input keyevent KEYCODE_BACK; shot 19-dove-lo-butto 2
giu; giu; shot 20-guida-giu 2
# 26/12: gestione col PIN (uno sbagliato va rifiutato dal server) e cassonetto con due tocchi, senza pubblicare niente
adb shell am force-stop $PKG; sleep 1; adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null; sleep 9
adb shell input tap $((W/2)) $((H*45/100)); sleep 4; tap "Qui c'è un cassonetto" fisso; sleep 1; tap "Umido" fisso; tap "Vetro e lattine" fisso; shot 24-cassonetto 1; tap "Annulla" fisso; sleep 1
tap "Archivio" fisso; sleep 2; tap "Cassonetti (" fisso; sleep 2; shot 26-cassonetti 1; adb shell input tap $((W/2)) $((H*52/100)); shot 27-dettaglio 5; giu; shot 28-dettaglio-giu 1; dump; [ -n "$(trova "Scatta")" ] && echo "COMMENTO: fotocamera e galleria, OK" >> $ESITO; tap "Indietro" fisso; sleep 1
tap "Guida" fisso; sleep 2; for i in 1 2 3 4 5 6 7 8 9; do dump; [ -n "$(trova "Entra col PIN")" ] && break; giu; done; tap "Entra col PIN" fisso; sleep 1; tap "PIN" fisso; adb shell input text "000000"; sleep 1; tap "Ok" fisso; sleep 2; shot 25-pin 4; for i in 1 2 3; do dump; grep -q "PIN sbagliato" /tmp/u.xml && { echo "PIN SBAGLIATO: rifiutato, OK" >> $ESITO; break; }; tap "Ok" fisso; sleep 4; done; tap "Annulla" fisso
# i tasti dei centri di raccolta devono aprire la pagina di Google Maps, come li vuole Massi (25/12/2026)
apre(){ adb logcat -c; tap "$1"; shot "$2" 12; adb logcat -d | grep "START u0" | grep -q "google.com.maps\|apps.maps\|maps.google" && echo "$1: OK, apre Google Maps" >> $ESITO || echo "$1: ERRORE, non apre Google Maps" >> $ESITO; adb shell am start -n $(adb shell cmd package resolve-activity --brief $PKG | tail -1 | tr -d '\r') >/dev/null 2>&1; sleep 3; }
adb shell am force-stop $PKG; sleep 1; adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null; sleep 8
tap "Guida" fisso; sleep 2; for i in 1 2 3 4 5 6; do dump; [ -n "$(trova "🧭 Portami lì")" ] && break; giu; done
apre "🧭 Portami lì" 22-portami; apre "🗺️ Mappa" 23-mappa-centro
adb shell am force-stop $PKG; sleep 1
adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null
shot 21-riaperta 8
adb logcat -d -s Casteggio >> $ESITO
adb logcat -b crash -d >> $ESITO
if adb logcat -d | grep -q "FATAL EXCEPTION"; then echo "CRASH" >> $ESITO; adb logcat -d | grep -A40 "FATAL EXCEPTION" >> $ESITO; else echo "NESSUN CRASH" >> $ESITO; fi
adb shell pidof $PKG >> $ESITO || echo "APP NON IN ESECUZIONE" >> $ESITO
cat $ESITO
