#!/usr/bin/env bash
# Prova di "Usa il telefono" (Agente Massi) sul telefono virtuale: compiti veri, conferme e Ferma.
# ATTENZIONE: "uiautomator dump" spegne per un attimo gli altri servizi di accessibilità: mai usarlo mentre l'agente lavora.
set -u
adb(){ timeout 60 "$(type -P adb)" "$@"; }
Q=$(adb shell getprop ro.kernel.qemu 2>/dev/null | tr -d '\r')
if [ "$Q" != "1" ]; then echo "FERMO: questa prova va solo sul telefono virtuale (emulatore), non su un telefono vero."; exit 2; fi   # se il telefono virtuale si blocca, la prova non resta appesa
E=shots/esito-guida.txt; : > $E
P=com.massi.agente
adb install -r out/AgenteMassi.apk >> $E 2>&1
for p in RECORD_AUDIO READ_CONTACTS WRITE_CONTACTS CALL_PHONE SEND_SMS READ_CALENDAR WRITE_CALENDAR POST_NOTIFICATIONS; do adb shell pm grant $P android.permission.$p 2>/dev/null; done
adb shell settings put global hide_error_dialogs 1
# "Pixel Launcher isn't responding" rimasto aperto dalla prova di prima: copre l'app e falsa tutto
via(){ for z in 1 2 3; do adb shell uiautomator dump /sdcard/w.xml >/dev/null 2>&1; w=$(adb shell cat /sdcard/w.xml | tr '>' '\n' | grep -E 'text="(Wait|Attendi)"' | grep -oE 'bounds="[^"]*"' | grep -oE '[0-9]+' | tr '\n' ' ' | awk 'NF{print int(($1+$3)/2), int(($2+$4)/2)}'); [ -z "$w" ] && return; adb shell input tap $w; echo "chiuso avviso di sistema" >> $E; sleep 3; done; }
# il permesso acceso mentre l'app è già aperta: "Accendi in Accessibilità" deve sparire da solo, senza riaprirla
vede(){ adb shell uiautomator dump /sdcard/v.xml >/dev/null 2>&1; adb shell cat /sdcard/v.xml | grep -c "$1"; }
adb shell settings delete secure enabled_accessibility_services >/dev/null
adb shell am start -n $P/.MainActivity >/dev/null; sleep 6; adb shell input swipe 500 1700 500 900 300; sleep 2
via; A=$(vede "Accendi in Accessibilit"); adb exec-out screencap -p > shots/h-00a-spento.png
adb shell settings put secure enabled_accessibility_services $P/$P.Mani; adb shell settings put secure accessibility_enabled 1
sleep 5; B=$(vede "Accendi in Accessibilit"); adb exec-out screencap -p > shots/h-00b-acceso.png
[ "$A" -ge 1 ] && [ "$B" = 0 ] && echo "OK permesso: la scritta sparisce da sola" >> $E || echo "PERMESSO NON AGGIORNATO: prima $A dopo $B" >> $E
adb shell cmd uimode night no >/dev/null
foto(){ adb exec-out screencap -p > "shots/h-$1.png"; }
# solo il compito in corso: dall'ultimo OBIETTIVO in poi (prima leggeva la fine del compito di prima)
registro(){ adb logcat -d -s Guida:I | sed 's/^.*Guida *: //' | awk '/^OBIETTIVO/{b=""} {b=b $0 "\n"} END{printf "%s", b}'; }
aspetta(){ for i in $(seq "$2"); do registro | grep -q "$1" && return 0; sleep 1; done; echo "TEMPO SCADUTO: $1" >> $E; return 1; }
punto(){ registro | grep "$1" | tail -1 | grep -oE "$2[0-9]+,[0-9]+" | grep -oE '[0-9]+,[0-9]+' | tr ',' ' '; }
dai(){ # scrive il comando nell'app e lo manda con Invio
  adb logcat -c; adb shell am force-stop com.android.settings
  adb shell am start -n $P/.MainActivity >/dev/null; sleep 4
  for i in 1 2 3; do adb shell uiautomator dump /sdcard/g.xml >/dev/null 2>&1; adb pull /sdcard/g.xml /tmp/g.xml >/dev/null 2>&1
    b=$(python3 - <<'PY'
import re
x=open('/tmp/g.xml',encoding='utf-8').read()
m=re.search(r'<node [^>]*class="android.widget.EditText"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',x)
if m: a,b,c,d=map(int,m.groups()); print((a+c)//2,(b+d)//2)
PY
); [ -n "$b" ] && break; adb shell input swipe 500 1500 500 900 300; sleep 1; done
  sleep 4   # l'accessibilità si riaccende dopo il dump
  adb shell input tap $b; sleep 1; adb shell input text "$(echo "$1" | sed 's/ /%s/g')"; sleep 1; adb shell input keyevent 66
  echo "=== $1" >> $E; aspetta "OBIETTIVO" 60; }
chiudi(){ aspetta "ESITO:" "${1:-240}" || { adb shell input tap $(punto "FERMA" "FERMA "); sleep 4; }; registro >> $E; }

# grafica nuova: ferma, mentre ascolta e subito dopo il tocco
adb shell am start -n $P/.MainActivity >/dev/null; sleep 4; for k in 1 2 3; do foto l-ferma-$k; sleep 1; done
adb shell uiautomator dump /sdcard/v.xml >/dev/null 2>&1; b=$(adb shell cat /sdcard/v.xml | grep -oE 'content-desc="Parla"[^>]*bounds="[^"]*"' | grep -oE '[0-9]+' | tr '\n' ' ' | awk '{print int(($1+$3)/2), int(($2+$4)/2)}'); echo "microfono: $b" >> $E
[ -n "$b" ] && adb shell input tap $b; for k in 1 2 3; do sleep 1; foto l-ascolta-$k; done; adb shell input keyevent 4; sleep 2
# LEGGERA=1: salta i compiti che usano l'AI (il server di Massi ha un limite l'ora, e se lo finisco io lui resta senza). Metti 0 quando cambi Guida o Cervello.
LEGGERA=1
if [ $LEGGERA = 0 ]; then
dai "Dimmi quanta memoria libera ha il telefono guardando nelle impostazioni"; sleep 12; foto 01-lavora; chiudi; foto 02-memoria
dai "Apri le impostazioni e attiva il tema scuro"; chiudi; foto 03-scuro; echo "tema: $(adb shell cmd uimode night)" >> $E
adb shell cmd uimode night no >/dev/null
adb shell content insert --uri content://com.android.contacts/raw_contacts --bind account_type:n: --bind account_name:n: 2>/dev/null
R=$(adb shell content query --uri content://com.android.contacts/raw_contacts --projection _id | grep -oE '_id=[0-9]+' | tail -1 | cut -d= -f2)
adb shell content insert --uri content://com.android.contacts/data --bind raw_contact_id:i:$R --bind mimetype:s:vnd.android.cursor.item/name --bind data1:s:Zeno
ce(){ adb shell content query --uri content://com.android.contacts/contacts --projection display_name | grep -c Zeno; }
echo "contatto Zeno prima: $(ce)" >> $E
dai "Apri i contatti e cancella il contatto Zeno"
if aspetta "PANNELLO" 200; then foto 04-conferma; adb shell input tap $(punto PANNELLO "no="); fi; chiudi 120; echo "contatto Zeno dopo il NO: $(ce) (deve restare 1)" >> $E; foto 05-dopo-no
dai "Apri i contatti e cancella il contatto Zeno"
visti=0; for i in $(seq 240); do registro | grep -q "ESITO:" && break; n=$(registro | grep -c PANNELLO); if [ "$n" -gt "$visti" ]; then visti=$n; sleep 1; adb shell input tap $(punto PANNELLO "si="); echo "detto SÌ ($n)" >> $E; fi; sleep 1; done
chiudi 120; echo "contatto Zeno dopo il SÌ: $(ce) (deve essere 0)" >> $E; foto 06-dopo-si
dai "Apri le impostazioni e cerca la versione di Android"; aspetta "FERMA" 60 && { sleep 4; adb shell input tap $(punto "FERMA" "FERMA "); aspetta "ESITO: Mi sono fermato" 10 && echo "OK tasto Ferma" >> $E; }; chiudi 20; foto 07-fermato
# scrittura vera: un contatto nuovo, con la conferma prima di salvare se la chiede
si(){ visti=0; for i in $(seq "$1"); do registro | grep -q "ESITO:" && break; n=$(registro | grep -c PANNELLO); if [ "$n" -gt "$visti" ]; then visti=$n; sleep 1; adb shell input tap $(punto PANNELLO "si="); echo "detto SÌ ($n)" >> $E; fi; sleep 1; done; }
dai "Apri i contatti e crea un nuovo contatto Peppe con numero 3331234567"; si 240; chiudi 60; foto 09-scrive
echo "contatto Peppe: $(adb shell content query --uri content://com.android.contacts/data --projection display_name:data1 | grep -i peppe | tr '\n' ' ')" >> $E
dai "Guarda nelle impostazioni la versione di Android di questo telefono e dimmela"; si 240; chiudi 60; foto 10-versione
# telefono che blocca l'apertura dal sottofondo (vivo, Xiaomi): deve passare dall'avviso
adb shell settings put global agente_prova_blocco 1
dai "Apri le impostazioni e dimmi quanta batteria ha il telefono"; sleep 14; foto 11-blocco; si 240; chiudi 60; foto 12-blocco-fine
registro | grep -q "aperta dall'avviso" && echo "OK apertura con blocco" >> $E || echo "NON RIUSCITA: apertura con blocco" >> $E
adb shell settings delete global agente_prova_blocco >/dev/null
# PDF
dai "Crea un PDF con la lista della spesa per il cenone di Natale per 6 persone e il menu completo" ; sleep 5; foto 13-pdf
F=$(adb shell ls -t /sdcard/Download | grep -i pdf | head -1 | tr -d '\r'); echo "PDF: $F" >> $E
[ -n "$F" ] && adb pull "/sdcard/Download/$F" /tmp/x.pdf >/dev/null 2>&1 && head -c5 /tmp/x.pdf | grep -q PDF && base64 /tmp/x.pdf > shots/h-documento.txt && echo "OK PDF creato" >> $E || echo "PDF NON CREATO" >> $E
else
adb shell content insert --uri content://com.android.contacts/raw_contacts --bind account_type:n: --bind account_name:n: 2>/dev/null
R=$(adb shell content query --uri content://com.android.contacts/raw_contacts --projection _id | grep -oE '_id=[0-9]+' | tail -1 | cut -d= -f2)
adb shell content insert --uri content://com.android.contacts/data --bind raw_contact_id:i:$R --bind mimetype:s:vnd.android.cursor.item/name --bind data1:s:Peppe; adb shell content insert --uri content://com.android.contacts/data --bind raw_contact_id:i:$R --bind mimetype:s:vnd.android.cursor.item/phone_v2 --bind data1:s:3331234567 --bind data2:i:2
fi
# ---- schermo nascosto (come Mika): Shizuku acceso come farebbe il debug wireless, permesso, un compito vero
U=$(curl -fsSL https://api.github.com/repos/RikkaApps/Shizuku/releases/latest | grep -oE 'https://[^"]*release\.apk' | head -1); curl -fsSL -o /tmp/shizuku.apk "$U"; adb install -r -g /tmp/shizuku.apk >> $E 2>&1
adb shell am start -n $P/.MainActivity >/dev/null; sleep 4; adb shell input swipe 500 1700 500 500 300; sleep 2; foto n-1-spento
D=$(adb shell pm path moe.shizuku.privileged.api | head -1 | sed 's/package://;s/base.apk//' | tr -d '\r'); adb shell "ls $D/lib/*" >> $E 2>&1; adb shell "$D/lib/x86_64/libshizuku.so" 2>&1 | tail -3 >> $E; sleep 4; foto n-2-permesso
via
tocca(){ adb shell uiautomator dump /sdcard/v.xml >/dev/null 2>&1; b=$(adb shell cat /sdcard/v.xml | python3 -c "
import re,sys
for n in re.findall(r'<node [^>]*>',sys.stdin.read()):
    if re.search(r'(text|content-desc)=\"[^\"]*$1',n): a,b,c,d=map(int,re.search(r'bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]',n).groups()); print((a+c)//2,(b+d)//2); break"); echo "tocco $1: $b" >> $E; [ -n "$b" ] && adb shell input tap $b; }
for z in 1 2 3; do b=""; tocca "Dai il permesso"; [ -n "$b" ] && break; adb shell input swipe 500 1700 500 1100 300; sleep 2; done; sleep 3; foto n-3-chiede; tocca "Allow all the time"; sleep 4; foto n-4-pronto
# "Apri la calcolatrice e fai 6 per 8" (22/12): deve aprirla e fare il conto lì, non rispondere e basta
CU=$(curl -fsSL https://api.github.com/repos/Darkempire78/OpenCalc/releases/latest | grep -oE 'https://[^"]*\.apk' | head -1); echo "calcolatrice: $CU" >> $E; curl -fsSL -o /tmp/calc.apk "$CU" && adb install -r -g /tmp/calc.apk >> $E 2>&1
K=$(adb shell pm list packages | grep -oiE '[a-z0-9.]*opencalc[a-z0-9.]*' | head -1); echo "pacchetto: $K" >> $E
if [ -n "$K" ]; then dai "Apri Calculator e fai 6 per 8"; chiudi 200; sleep 4; foto n-7-calcolatrice; adb logcat -d -s Guida:I | grep -E "COMANDO|NASCOSTO|RISPOSTA" | cut -c1-200 >> $E; adb shell uiautomator dump /sdcard/v.xml >/dev/null 2>&1; adb shell cat /sdcard/v.xml | grep -q "$K" && adb shell cat /sdcard/v.xml | grep -qE 'text="=? ?48"' && echo "OK calcolatrice aperta con 48" >> $E || echo "NON FUNZIONA calcolatrice" >> $E; adb shell am force-stop $K; fi
grep -q "NASCOSTO acceso" $E && echo "OK schermo nascosto acceso (calcolatrice)" >> $E
if [ $LEGGERA = 0 ]; then
dai "Guarda nelle impostazioni la versione di Android di questo telefono e dimmela"; sleep 14; foto n-5-lavora; adb shell dumpsys display | grep -m2 "agente-massi" >> $E; adb shell dumpsys activity activities | grep -E "topResumedActivity|ResumedActivity" | head -4 >> $E
chiudi 200; foto n-6-fine; adb logcat -d -s Guida:I | grep -q "NASCOSTO acceso" && registro | grep -q "ESITO: .*14" && echo "OK schermo nascosto acceso" >> $E || echo "NON FUNZIONA schermo nascosto" >> $E
fi
adb logcat -d | grep -iE "Guscio|nascosto|shizuku" | tail -25 | cut -c1-240 >> $E; adb shell am force-stop com.android.settings
# comandi senza schermo: aspetto la RISPOSTA scritta nel registro
sveglia(){ adb shell input keyevent KEYCODE_WAKEUP; adb shell wm dismiss-keyguard; sleep 1; }
manda(){ sveglia; ( aspetta(){ return 0; }; dai "$1" ); for i in $(seq "${2:-20}"); do adb logcat -d -s Guida:I | grep -q "RISPOSTA:" && break; sleep 1; done; echo "dopo ${i}s $(adb logcat -d -s Guida:I | grep -E 'COMANDO|RISPOSTA' | sed 's/^.*Guida *: //' | cut -c1-900 | tr '\n' ' ')" >> $E; }
[ $LEGGERA = 0 ] && { manda "Dammi la ricetta della pasta e patate per 4 persone" 90; N=$(adb logcat -d -s Guida:I | grep -oE "RISPOSTA: [0-9]+ caratteri" | grep -oE "[0-9]+" | tail -1); [ "${N:-0}" -gt 300 ] && echo "OK ricetta ($N caratteri)" >> $E || echo "RICETTA NON TROVATA" >> $E; sleep 1; foto 14-ricetta; }
manda "Chiama Peppe"; sleep 5; adb shell dumpsys telecom > /tmp/tel.txt; foto 15-chiama; grep -qE "DIALING|ACTIVE|CONNECTING" /tmp/tel.txt && echo "OK chiamata partita" >> $E || { echo "CHIAMATA NON VISTA" >> $E; }; adb shell am force-stop com.google.android.dialer; adb emu gsm cancel 3331234567 >/dev/null 2>&1; adb shell input keyevent KEYCODE_ENDCALL; sleep 2; sveglia
for p in com.android.camera2 com.google.android.GoogleCamera; do for q in CAMERA RECORD_AUDIO ACCESS_FINE_LOCATION ACCESS_COARSE_LOCATION READ_MEDIA_IMAGES READ_MEDIA_VIDEO; do adb shell pm grant $p android.permission.$q 2>/dev/null; done; done
nf(){ adb shell content query --uri content://media/external/images/media --projection _id | grep -c "_id="; }   # in tutte le cartelle: la Camera AOSP salva in Pictures
F0=$(nf); manda "Scatta una foto"; sleep 40; foto 18-foto; echo "foto prima $F0 dopo $(nf)" >> $E; [ "$(nf)" -gt "$F0" ] && echo "OK foto scattata" >> $E || { echo "FOTO NON SCATTATA" >> $E; registro >> $E; adb logcat -d -s Guida:I | tail -8 >> $E; }
manda "Apri il registratore"; sleep 6; foto 19-registra; manda "Ferma la registrazione"; sleep 4; foto 20-registrato
adb shell ls -l /sdcard/Music/Registrazioni 2>/dev/null | tee -a $E | grep -q m4a && echo "OK registrazione salvata" >> $E || echo "REGISTRAZIONE NON SALVATA" >> $E
sveglia; if [ $LEGGERA = 0 ] && adb shell pm list packages | grep -q com.google.android.apps.maps; then dai "Trovami un parrucchiere qui vicino"; sleep 12; foto 16-vicino; si 240; chiudi 60; foto 17-vicino-fine; else echo "Maps non c'è su questo telefono virtuale" >> $E; fi
adb shell am start -n $P/.MainActivity >/dev/null; sleep 3; foto 08-home
adb logcat -d -b crash | head -40 >> $E; [ -z "$(adb logcat -d -b crash | grep FATAL)" ] && echo "NESSUN CRASH" >> $E
cat $E
grep -qE "NON FUNZIONA|NON RIUSCITA|FOTO NON SCATTATA|REGISTRAZIONE NON SALVATA|TEMPO SCADUTO|PERMESSO NON AGGIORNATO" $E && { echo "PROVA GUIDA FALLITA"; }
exit 0
