#!/usr/bin/env bash
# 20/12: prova delle categorie (Bar, Alimentari, Mangiare, Bancomat)
# Prova automatica sul telefono virtuale: installa, apre, tocca i tasti, fa le foto dello schermo.
set -u
mkdir -p shots
ESITO=shots/esito.txt; : > $ESITO
PKG=com.massi.nav
adb install -r out/Nav.apk >> $ESITO 2>&1
for p in ACCESS_FINE_LOCATION ACCESS_COARSE_LOCATION POST_NOTIFICATIONS; do adb shell pm grant $PKG android.permission.$p; done
read W H < <(adb shell wm size | grep -o '[0-9]*x[0-9]*' | tail -1 | tr x ' ')
echo "schermo ${W}x${H}" >> $ESITO
gps(){ adb emu geo fix "$1" "$2" >/dev/null 2>&1 || true; }
gps 9.1230 45.0120
adb logcat -c
shot(){ sleep "${2:-2}"; adb exec-out screencap -p > "shots/$1.png"; echo "foto $1" >> $ESITO; }
dump(){ adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb pull /sdcard/u.xml /tmp/u.xml >/dev/null 2>&1; }
trova(){ python3 - "$1" <<'P'
import re,sys
t=sys.argv[1];x=open('/tmp/u.xml',encoding='utf-8').read()
ns=[]
for n in re.finditer(r'<node ([^>]*)>',x):
    a=n.group(1); b=re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',a)
    if not b: continue
    for k in ('text','content-desc'):
        m=re.search(k+r'="([^"]*)"',a)
        if m and m.group(1).strip(): ns.append((m.group(1).strip(),b))
hit=[b for v,b in ns if v==t] or [b for v,b in ns if t in v]
if hit:
    a,b,c,d=map(int,hit[0].groups());print((a+c)//2,(b+d)//2)
P
}
# scorre in basso dal bordo sinistro (fuori dalla mappa)
giu(){ adb shell input swipe 12 $((H*70/100)) 12 $((H*25/100)) 350; sleep 1; }
su(){ adb shell input swipe 12 $((H*25/100)) 12 $((H*75/100)) 300; sleep 1; }
tap(){ for i in 1 2 3 4 5 6 7 8; do dump; b=$(trova "$1"); if [ -n "$b" ]; then adb shell input tap $b; echo "toccato: $1 ($b)" >> $ESITO; return 0; fi; [ "${2:-}" = fisso ] && break; giu; done; echo "NON TROVATO: $1" >> $ESITO; return 1; }
premi(){ for i in 1 2 3 4 5 6; do dump; b=$(trova "$1"); if [ -n "$b" ]; then adb shell input swipe $b $b 1200; echo "premuto a lungo: $1" >> $ESITO; return 0; fi; giu; done; echo "NON TROVATO: $1" >> $ESITO; }
adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null
sleep 4; dump; b=$(trova "Consenti"); [ -n "$b" ] && adb shell input tap $b
gps 9.1253 45.0128; sleep 2; gps 9.1254 45.0129
shot 01-mappa 8
tap "Cerca un posto" fisso; shot 02-cerca 3
tap "Farmacie" fisso; shot 03-farmacie 15
echo "--- 20/12: tutte le categorie devono trovare posti" >> $ESITO
for c in "Bar" "Alimentari" "Mangiare" "Bancomat"; do
  adb shell input keyevent KEYCODE_BACK; sleep 1; tap "Cerca un posto" fisso; sleep 1
  tap "$c" fisso; sleep 14; dump
  grep -q "non risponde" /tmp/u.xml && echo "CATEGORIA $c: ERRORE non risponde" >> $ESITO || echo "CATEGORIA $c: ok" >> $ESITO
  grep -o 'text="[^"]*qui vicino[^"]*"\|text="[^"]*posti[^"]*"' /tmp/u.xml | head -2 >> $ESITO
  shot "03-$c" 1
done
adb logcat -d | grep -E " W Nav " | tail -10 >> $ESITO
tap "La mia posizione" fisso; sleep 2
# tocco su un punto della mappa
adb shell input tap $((W/2+W/6)) $((H/2-H/8)); shot 04-punto 6
tap "Portami qui" fisso; shot 05-percorso 12
tap "Avvia la navigazione" fisso; shot 06-guida 5
gps 9.1258 45.0131; sleep 3; gps 9.1262 45.0133; shot 07-guida-gps 5
tap "Fine navigazione" fisso; sleep 2
tap "Cerca un posto" fisso; sleep 1
dump; b=$(trova "Indirizzo o nome del posto"); [ -n "$b" ] && adb shell input tap $b
adb shell input text "Piazza%sCavour%sCasteggio"; adb shell input keyevent 66; shot 08-cerca-indirizzo 10
dump; b=$(python3 - <<'P'
import re
x=open('/tmp/u.xml',encoding='utf-8').read()
m=[g for g in re.finditer(r'text="([^"]*Cavour[^"]*)"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',x)]
m=[g for g in m if int(g.group(3))>400]
if m: a,b,c,d=map(int,m[0].groups()[1:]); print((a+c)//2,(b+d)//2)
P
); [ -n "$b" ] && adb shell input tap $b && echo "toccato risultato ($b)" >> $ESITO
shot 09-posto 4
tap "Salva nei preferiti" fisso; shot 10-salva 2; tap "Salva" fisso; sleep 1
tap "Chiudi" fisso; sleep 1
tap "Registra il percorso" fisso; sleep 2
for i in 1 2 3 4 5 6; do gps 9.12$((53+i)) 45.01$((28+i)); sleep 2; done
shot 11-registra 2
tap "Ferma la registrazione" fisso; shot 12-salvato 4
tap "Percorsi registrati" fisso; shot 13-percorsi 3
tap "Indietro" fisso; sleep 1
tap "Preferiti" fisso; shot 14-preferiti 3
tap "Indietro" fisso; sleep 1
tap "Strati e impostazioni" fisso; shot 15-impostazioni 3
tap "Sentieri e rilievi" fisso; shot 16-topo 8
adb logcat -d | grep -E " Nav *:" | tail -60 >> $ESITO
adb logcat -b crash -d >> $ESITO
if adb logcat -d | grep -q "FATAL EXCEPTION"; then echo "CRASH" >> $ESITO; adb logcat -d | grep -A40 "FATAL EXCEPTION" >> $ESITO; else echo "NESSUN CRASH" >> $ESITO; fi
adb shell pidof $PKG >> $ESITO || echo "APP NON IN ESECUZIONE" >> $ESITO
cat $ESITO
