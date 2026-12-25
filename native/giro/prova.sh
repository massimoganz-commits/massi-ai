#!/usr/bin/env bash
# Prova automatica sul telefono virtuale: installa, apre, tocca i tasti, fa le foto dello schermo.
set -u
mkdir -p shots
ESITO=shots/esito.txt; : > $ESITO
PKG=com.massi.giro
adb install -r out/Giro.apk >> $ESITO 2>&1
for p in ACCESS_FINE_LOCATION ACCESS_COARSE_LOCATION POST_NOTIFICATIONS RECORD_AUDIO; do adb shell pm grant $PKG android.permission.$p; done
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
ms=[m for k in ('text','content-desc') for m in re.finditer(r'<node [^>]*? '+k+r'="([^"]*)"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',x)]
hit=[m for m in ms if m.group(1).strip()==t] or [m for m in ms if t in m.group(1)]
if hit:
    a,b,c,d=map(int,hit[0].groups()[1:]);print((a+c)//2,(b+d)//2)
P
}
# scorre in basso dal bordo sinistro (fuori dalla mappa)
giu(){ adb shell input swipe 12 $((H*70/100)) 12 $((H*25/100)) 350; sleep 1; }
su(){ adb shell input swipe 12 $((H*25/100)) 12 $((H*75/100)) 300; sleep 1; }
tap(){ for i in 1 2 3 4 5 6 7 8; do dump; b=$(trova "$1"); if [ -n "$b" ]; then adb shell input tap $b; echo "toccato: $1 ($b)" >> $ESITO; return 0; fi; [ "${2:-}" = fisso ] && break; giu; done; echo "NON TROVATO: $1" >> $ESITO; return 1; }
premi(){ for i in 1 2 3 4 5 6; do dump; b=$(trova "$1"); if [ -n "$b" ]; then adb shell input swipe $b $b 1200; echo "premuto a lungo: $1" >> $ESITO; return 0; fi; giu; done; echo "NON TROVATO: $1" >> $ESITO; }
adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null
# il telefono virtuale appena acceso ci mette anche un minuto: si parte solo quando l'app si vede
for i in $(seq 25); do dump; [ -n "$(trova "Inizia il turno")" ] && break; sleep 3; [ $((i%8)) = 0 ] && adb shell am start -n $PKG/.MainActivity >/dev/null; done
shot 00-oggi 2
# 26/12: foto, segnalazioni e navigatore anche senza un giro in corso
fuoco(){ adb shell dumpsys window 2>/dev/null | grep -E "mCurrentFocus|mFocusedApp" | head -2 | tr '\n' ' '; }
tap "Foto" fisso; sleep 6; fuoco | grep -qi "camera" && echo "FOTOCAMERA: OK, si apre" >> $ESITO || echo "FOTOCAMERA: ERRORE $(fuoco)" >> $ESITO; shot 00c-fotocamera 1
for i in 1 2 3 4 5 6 7 8; do dump; ok=""; for k in "NEXT" "Next" "While using the app" "Only this time" "Got it" "Deny" "Done" "Shutter"; do b=$(trova "$k"); [ -n "$b" ] && { adb shell input tap $b; ok=1; break; }; done; [ -z "$ok" ] && adb shell input keyevent 27; sleep 3; fuoco | grep -q "$PKG" && break; done
fuoco | grep -q "$PKG" || adb shell am start -n $PKG/.MainActivity >/dev/null; shot 00d-dopo-foto 3
tap "Portami" fisso; sleep 1; tap "Via, negozio, paese" fisso; adb shell input text "Voghera"; sleep 1; shot 00e-portami 1; adb logcat -c; dump; b=$(python3 -c "import re;x=open('/tmp/u.xml',encoding='utf-8').read();m=re.findall(r'text=\"Portami\"[^>]*?bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]',x);a=list(map(int,m[-1])) if m else [0]*4;print((a[0]+a[2])//2,(a[1]+a[3])//2)"); adb shell input tap $b; sleep 6
adb logcat -d | grep "START u0" | grep -qi "maps" && echo "PORTAMI: OK, apre Google Maps" >> $ESITO || echo "PORTAMI: ERRORE" >> $ESITO; shot 00f-maps 1; adb shell am start -n $PKG/.MainActivity >/dev/null; sleep 3
tap "Mappa" fisso; sleep 5; tap "Segnala qui" fisso; shot 00g-segnala 3; tap "Non esposto" fisso; shot 00h-scheda 4; tap "Salva" fisso; shot 00i-segnata 3
dump; [ -n "$(trova "1 segnalazioni sulla mappa")" ] && echo "SEGNALA SENZA GIRO: OK" >> $ESITO || echo "SEGNALA SENZA GIRO: ERRORE" >> $ESITO
tap "Giro" fisso; sleep 1; tap "Album" fisso; shot 00l-album 3; tap "Chiudi" fisso; sleep 1; shot 00m-giro 1; tap "Oggi" fisso; sleep 1
tap "Inizia il turno" fisso; shot 00b-timer 3
tap "Giro" fisso; shot 01-avvio 3
tap "Inizia il giro"; shot 02-giro-iniziato 5
gps 9.1235 45.0124; sleep 3; gps 9.1241 45.0128; sleep 3; gps 9.1248 45.0133
shot 03-giro-gps 4
tap "Sacco non conforme"; shot 04-scheda 5
tap "+" fisso; tap "Salva" fisso; shot 05-segnato 3
tap "Sacco non conforme ×2" ; shot 05b-modifica 4; tap "Annulla" fisso; sleep 1
premi "Contenitore rotto"; shot 06-segnato-al-volo 2
tap "Segnati oggi"; giu; shot 07-lista 2
tap "Mappa" fisso; shot 08-mappa 6
tap "Numeri" fisso; shot 09-numeri 3
tap "Turni" fisso; shot 09b-turni 3
tap "Giro" fisso; sleep 2
tap "Nota"; sleep 2; tap "Cosa vuoi ricordare" fisso; adb shell input text "prova"; sleep 1; tap "Salva" fisso; shot 09c-nota 2
tap "Voce"; sleep 4; tap "Registro"; shot 09d-voce 2
tap "Parcheggio qui"; shot 09e-parcheggio 2
su; su; su; su; tap "Diario" fisso; shot 09f-diario 3; dump; for q in "Nota: prova" "Nota a voce" "Parcheggio"; do [ -n "$(trova "$q")" ] && echo "DIARIO OK: $q" >> $ESITO || echo "DIARIO MANCA: $q" >> $ESITO; done
tap "Chiudi" fisso; sleep 1; tap "Album" fisso; shot 09g-album 3; tap "Chiudi" fisso; sleep 1
tap "Fine giro"; sleep 2; tap "Sì" fisso; shot 10-resoconto 3
giu; shot 11-resoconto-giu 2
tap "Percorso nel navigatore"; shot 12-navigatore 2; adb shell input keyevent 4; sleep 1
tap "Turni" fisso; shot 13-turni-dopo-giro 3
tap "Oggi" fisso; shot 14-oggi-dopo 3
tap "Fine turno"; sleep 2; tap "Sì" fisso; shot 15-turno-chiuso 3
tap "Turni" fisso; sleep 2; dump; b=$(trova "14"); [ -n "$b" ] && adb shell input tap $b; shot 16-giorno 3
if adb logcat -d | grep -q "FATAL EXCEPTION"; then echo "CRASH" >> $ESITO; adb logcat -d | grep -A40 "FATAL EXCEPTION" >> $ESITO; else echo "NESSUN CRASH" >> $ESITO; fi
adb shell pidof $PKG >> $ESITO || echo "APP NON IN ESECUZIONE" >> $ESITO
cat $ESITO
