#!/usr/bin/env bash
# Prova automatica di Scadenze sul telefono virtuale: installa, aggiunge scadenze, paga, guarda tutte le schede.
set -u
mkdir -p shots
ESITO=shots/esito-scadenze.txt; : > $ESITO
PKG=com.massi.scadenze
adb install -r out/Scadenze.apk >> $ESITO 2>&1
adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS
read W H < <(adb shell wm size | grep -o '[0-9]*x[0-9]*' | tail -1 | tr x ' ')
adb logcat -c
shot(){ sleep "${2:-2}"; adb exec-out screencap -p > "shots/s-$1.png"; echo "foto $1" >> $ESITO; }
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
tap(){ for i in 1 2 3 4 5 6; do dump; b=$(trova "$1"); if [ -n "$b" ]; then adb shell input tap $b; echo "toccato: $1 ($b)" >> $ESITO; return 0; fi; [ "${2:-}" = fisso ] && break; giu; done; echo "NON TROVATO: $1" >> $ESITO; return 1; }
scrivi(){ tap "$1" fisso && sleep 1 && adb shell input text "$2"; sleep 1; }
nuova(){ tap "Nuova scadenza" fisso; sleep 2; tap "$1"; sleep 1; scrivi "Importo" "$2"; tap "Salva" fisso; sleep 2; }

adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null
shot 00-vuota 6
tap "Nuova scadenza" fisso; shot 01-scheda 3
tap "Bollo auto"; scrivi "Importo" "180"; shot 02-compilata 2
tap "Salva" fisso; shot 03-salvata 3
nuova "Affitto" "450"
nuova "Netflix" "13,99"
nuova "Luce" "85"
shot 04-lista 2
tap "✓ Pagato" fisso; shot 05-pagato 3
tap "Affitto" fisso; shot 06-modifica 3
adb shell input keyevent 4; sleep 2
tap "Calendario" fisso; shot 07-calendario 3
tap "Spese" fisso; shot 08-spese 3
giu; shot 09-spese-giu 2
tap "Altro" fisso; shot 10-altro 3
tap "Manda gli avvisi adesso"; sleep 2
adb shell cmd statusbar expand-notifications; shot 11-notifiche 3
adb shell cmd statusbar collapse; sleep 1
adb shell am force-stop $PKG; sleep 1
adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null
shot 12-riaperta 5
if adb logcat -d | grep -q "FATAL EXCEPTION"; then echo "CRASH" >> $ESITO; adb logcat -d | grep -A40 "FATAL EXCEPTION" >> $ESITO; else echo "NESSUN CRASH" >> $ESITO; fi
adb shell pidof $PKG >> $ESITO || echo "APP NON IN ESECUZIONE" >> $ESITO
cat $ESITO
