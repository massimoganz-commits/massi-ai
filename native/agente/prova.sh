#!/usr/bin/env bash
# Prova automatica di Agente sul telefono virtuale. SOLO emulatore: concede permessi,
# accende listener e batteria libera e cambia il modo di risposta.
set -u
adb(){ timeout 60 "$(type -P adb)" "$@"; }   # se il telefono virtuale si blocca, la prova non resta appesa
Q=$(adb shell getprop ro.kernel.qemu 2>/dev/null | tr -d '\r')
if [ "$Q" != "1" ]; then echo "FERMO: questa prova va solo sul telefono virtuale (emulatore), non su un telefono vero."; exit 2; fi
mkdir -p shots
ESITO=shots/esito-agente.txt; : > $ESITO
PKG=com.massi.agente.francy
adb install -r out/AgenteFrancy.apk >> $ESITO 2>&1
for p in RECORD_AUDIO READ_CONTACTS CALL_PHONE SEND_SMS READ_CALENDAR WRITE_CALENDAR POST_NOTIFICATIONS; do adb shell pm grant $PKG android.permission.$p; done
read W H < <(adb shell wm size | grep -o '[0-9]*x[0-9]*' | tail -1 | tr x ' ')
adb logcat -c
shot(){ sleep "${2:-2}"; adb exec-out screencap -p > "shots/g-$1.png"; echo "foto $1" >> $ESITO; }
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
adb shell cmd notification allow_listener $PKG/com.massi.agente.Ascolto >> $ESITO 2>&1
adb shell dumpsys deviceidle whitelist +$PKG >/dev/null 2>&1
# un contatto in rubrica per le prove
adb shell content insert --uri content://com.android.contacts/raw_contacts --bind account_type:s: --bind account_name:s: >/dev/null 2>&1
R=$(adb shell content query --uri content://com.android.contacts/raw_contacts --projection _id | grep -oE '_id=[0-9]+' | tail -1 | cut -d= -f2)
adb shell content insert --uri content://com.android.contacts/data --bind raw_contact_id:i:$R --bind mimetype:s:vnd.android.cursor.item/name --bind data1:s:Francesco >/dev/null 2>&1
adb shell content insert --uri content://com.android.contacts/data --bind raw_contact_id:i:$R --bind mimetype:s:vnd.android.cursor.item/phone_v2 --bind data1:s:3331234567 >/dev/null 2>&1
adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null
shot 00-home 8
giu; shot 01-home-giu 2; giu; shot 01b-home-fondo 2; tap "Cosa puoi chiedermi" fisso; giu; shot 01c-esempi 2
tap "Scrivi un comando" fisso; sleep 1; adb shell input text "Cosa%sho%sin%sagenda%sdomani"; sleep 1
adb shell input keyevent 66; shot 02-agenda 25
dump; grep -o 'text="[^"]*"' /tmp/u.xml | grep -v 'text=""' | head -20 >> $ESITO
tap "Scrivi un comando" fisso; sleep 1; adb shell input text "Imposta%sun%stimer%sdi%s5%sminuti"; sleep 1
adb shell input keyevent 66; shot 03-timer 25
adb shell input keyevent KEYCODE_BACK; sleep 2
adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null; sleep 3
# messaggio finto da un cliente del fotografo
adb shell am force-stop $PKG; sleep 1; adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null; sleep 4
tap "Da solo" fisso; sleep 1
adb shell "cmd notification post -S messaging --conversation 'Lucia Rossi' --message 'Lucia Rossi:Buongiorno, quanto costa un servizio foto per una comunione il 10 maggio?' prova1 x" >> $ESITO 2>&1
sleep 30
tap "Registro" fisso; shot 04-registro 3
dump; grep -o 'text="[^"]*"' /tmp/u.xml | grep -v 'text=""' | head -30 >> $ESITO
adb shell "cmd notification post -S messaging --conversation 'Marco' --message 'Marco:Massi è urgente, mia mamma è in ospedale, chiamami appena puoi' prova2 y" >> $ESITO 2>&1
sleep 30; tap "Registro" fisso; shot 05-registro-passa 3
adb shell "cmd notification post -S messaging --conversation 'Giada' --message 'Giada:Ciao! Ci sei stasera alla pizzata? 🍕' prova3 z" >> $ESITO 2>&1
sleep 30; tap "Registro" fisso; shot 05b-registro-amica 3
dump; grep -o 'text="[^"]*"' /tmp/u.xml | grep -v 'text=""' | head -30 >> $ESITO
tap "Persone" fisso; shot 05c-persone 3
dump; grep -o 'text="[^"]*"' /tmp/u.xml | grep -v 'text=""' | head -40 >> $ESITO
tap "Da solo" ; shot 05d-persona-da-solo 2
adb shell cmd statusbar expand-notifications; shot 06-notifiche 3
adb shell cmd statusbar collapse; sleep 1
tap "Profili" fisso; shot 07-profili 3
tap "Messaggio di prova" ; sleep 1; adb shell input text "Fate%sanche%svideo%sper%smatrimoni?"; sleep 1
adb shell input keyevent KEYCODE_BACK; sleep 1
tap "Prova"; shot 08-prova-profilo 30
tap "Impostazioni" fisso; shot 09-impostazioni 3
giu; shot 10-impostazioni-giu 2
adb shell am force-stop $PKG; sleep 1
adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null
shot 11-riaperta 6
adb shell dumpsys notification | grep -o "channel=conferma\|Confermi la risposta[^,]*" | sort | uniq -c >> $ESITO
if adb logcat -d | grep -q "FATAL EXCEPTION"; then echo "CRASH" >> $ESITO; adb logcat -d | grep -A40 "FATAL EXCEPTION" >> $ESITO; else echo "NESSUN CRASH" >> $ESITO; fi
adb shell pidof $PKG >> $ESITO || echo "APP NON IN ESECUZIONE" >> $ESITO
cat $ESITO
grep -qE "^CRASH|NON TROVATO|APP NON IN ESECUZIONE" $ESITO && { echo "PROVA FALLITA" >> $ESITO; }

# "Usa il telefono" di Agente Massi
adb shell am force-stop com.google.android.deskclock
bash "$(dirname "$0")/prova-guida.sh"
