#!/usr/bin/env bash
# Prova automatica di Miao sul telefono virtuale (24/12: pagina di massi-ai/miao dentro l'APK, con giochi e diario a voce).
set -u
mkdir -p shots
ESITO=shots/esito-miao.txt; : > $ESITO
PKG=com.massi.miao
adb install -r out/Miao.apk >> $ESITO 2>&1
adb shell pm disable-user --user 0 com.google.android.apps.nexuslauncher >/dev/null 2>&1 || true; adb shell settings put global anr_show_background 0 >/dev/null 2>&1 || true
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
cerca(){ dump; grep -q "$1" /tmp/u.xml && echo "OK: $2" >> $ESITO || echo "ERRORE: $2" >> $ESITO; }
# dati della versione di prima: devono restare dopo l'aggiornamento
adb root >/dev/null 2>&1; sleep 3; adb wait-for-device
U=$(adb shell stat -c %u /data/data/$PKG | tr -d '\r'); T=$(( $(date +%s) * 1000 - 7200000 ))
echo "{\"gatti\":[\"Pandoro\",\"Ultimo\",\"Briciola\"],\"sel\":\"Briciola\",\"diario\":[{\"g\":\"Briciola\",\"k\":\"a\",\"e\":\"X\",\"t\":\"Cerco attenzione\",\"f\":\"Frase vecchia da tenere\",\"ts\":$T}],\"schede\":{\"Briciola\":{\"peso\":\"3,3\",\"ultLet\":$T}},\"migrato\":true,\"avvisi\":true}" > /tmp/miao.json
adb shell mkdir -p /data/data/$PKG/files; adb push /tmp/miao.json /data/data/$PKG/files/miao.json >/dev/null 2>&1; adb shell chown -R $U:$U /data/data/$PKG/files; adb shell restorecon -R /data/data/$PKG/files
adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null
shot 00-avvio 8
cerca "Briciola" "i gatti della versione di prima ci sono"
tap "Pandoro" fisso; shot 01-pandoro 2
tap "Racconta" fisso; shot 02-registra 4
dump; grep -o 'text="Ti ascolto[^"]*"' /tmp/u.xml | head -1 >> $ESITO
tap "Registra una nota nel diario" fisso; shot 03-registrato 6
dump; grep -oE 'text="(Salvato|Vocale salvato|Non ho sentito|Troppo corto|Mi serve il microfono)[^"]*"' /tmp/u.xml | head -1 >> $ESITO
adb shell input keyevent 122; for i in 1 2 3; do adb shell input swipe $((W/2)) $((H/3)) $((W/2)) $((H*9/10)) 200; done; sleep 1
tap "Giochi" fisso; sleep 2; tap "Mostra tutti" fisso; shot 04-giochi 2
tap "Per i gatti" fisso; sleep 1; tap "Il laser" fisso; shot 05-laser 3
dump; b=$(trova "Esci dal gioco"); [ -n "$b" ] && adb shell input tap $b; sleep 2; dump; [ -z "$(trova 'Esci dal gioco')" ] && echo "OK: la X chiude il gioco" >> $ESITO || echo "ERRORE: la X non chiude" >> $ESITO
tap "Il topolino" fisso; sleep 2; shot 06-topo 1; adb shell input keyevent KEYCODE_BACK; sleep 2; dump; [ -z "$(trova 'Esci dal gioco')" ] && adb shell pidof $PKG >/dev/null && cerca "Il topolino" "indietro chiude il gioco e resta in Miao"
tap "Azione" fisso; sleep 1; tap "Torre di cuscini" fisso; shot 07-torre 3; adb shell input keyevent KEYCODE_BACK; sleep 1
tap "Con la testa" fisso; sleep 1; tap "Memory dei gatti" fisso; shot 08-memory 2; adb shell input keyevent KEYCODE_BACK; sleep 1
for i in 1 2 3 4 5 6 7 8; do adb shell input swipe $((W/2)) $((H/3)) $((W/2)) $((H*9/10)) 150; done; sleep 1
tap "Briciola" fisso; sleep 1
for i in 1 2 3 4 5 6 7 8 9 10; do dump; [ -n "$(trova 'Ho pulito la lettiera')" ] && break; giu; done; shot 09-scheda 1
cerca "Pulita 2 ore fa" "la lettiera segnata prima e' rimasta"
tap "Ha mangiato" fisso; sleep 1; cerca "Ultima pappa adesso" "pappa segnata"
for i in 1 2 3 4 5 6; do dump; [ -n "$(trova 'Frase vecchia')" ] && break; giu; done; cerca "Frase vecchia da tenere" "le frasi di prima ci sono"; shot 10-frasi 1
giu; giu; shot 11-guida 1
adb shell cat /data/data/$PKG/files/miao.json | grep -q ultPap && echo "OK: dati copiati per gli avvisi" >> $ESITO || echo "ERRORE: dati per gli avvisi" >> $ESITO
adb shell svc wifi disable; adb shell svc data disable; sleep 2; adb shell am force-stop $PKG; adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null; shot 12-senza-internet 6; cerca "Briciola" "si apre senza internet"
adb logcat -d | grep -E " Miao *:" | tail -20 >> $ESITO
if adb logcat -d | grep -q "FATAL EXCEPTION"; then echo "CRASH" >> $ESITO; adb logcat -d | grep -A40 "FATAL EXCEPTION" >> $ESITO; else echo "NESSUN CRASH" >> $ESITO; fi
adb shell pidof $PKG >> $ESITO || echo "APP NON IN ESECUZIONE" >> $ESITO
cat $ESITO
