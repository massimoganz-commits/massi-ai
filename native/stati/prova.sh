#!/usr/bin/env bash
# Prova di Stati sul telefono virtuale: stati finti nella cartella vera, permesso dato dalla schermata di Android, salva foto e video, guarda, elimina.
set -u
mkdir -p shots
ESITO=shots/esito-stati.txt; : > $ESITO
PKG=com.massi.stati; S=/sdcard/Android/media/com.whatsapp/WhatsApp/Media/.Statuses
adb install -r out/Stati.apk >> $ESITO 2>&1
read W H < <(adb shell wm size | grep -o '[0-9]*x[0-9]*' | tail -1 | tr x ' ')
adb logcat -c
shot(){ sleep "${2:-2}"; adb exec-out screencap -p > "shots/st-$1.png"; echo "foto $1" >> $ESITO; }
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

conta(){ adb shell "ls '/sdcard/$1/Stati salvati' 2>/dev/null" | grep -c "$2"; }
vale(){ [ "$1" = "$2" ] && echo "OK $3" >> $ESITO || echo "NON FUNZIONA $3 (trovato $1, atteso $2)" >> $ESITO; }
adb shell mkdir -p $S; adb shell touch $S/.nomedia
adb shell input keyevent 3; sleep 2; adb exec-out screencap -p > /tmp/uno.png
python3 -c "
from PIL import Image
im=Image.open('/tmp/uno.png').convert('RGB'); im.save('/tmp/a1.jpg'); im.rotate(180).save('/tmp/a2.jpg')" 2>/dev/null || { convert /tmp/uno.png /tmp/a1.jpg; convert /tmp/uno.png -rotate 180 /tmp/a2.jpg; }
adb push /tmp/a1.jpg $S/a1.jpg >> $ESITO 2>&1; adb push /tmp/a2.jpg $S/a2.jpg >/dev/null 2>&1
adb shell screenrecord --time-limit 5 --size 540x1200 /sdcard/v1.mp4 & sleep 1; for i in 1 2 3; do adb shell input swipe 300 1500 300 500 300; sleep 1; done; wait $!
adb shell cp /sdcard/v1.mp4 $S/v1.mp4; adb shell ls -la $S >> $ESITO
adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null
shot 00-permesso 6
tap "Dai il permesso" fisso; sleep 4; shot 01-cartella 2
dump; for t in "USE THIS FOLDER" "Use this folder" "Usa questa cartella"; do b=$(trova "$t"); [ -n "$b" ] && { adb shell input tap $b; echo "toccato: $t" >> $ESITO; break; }; done
sleep 3; dump; for t in "ALLOW" "Allow" "CONSENTI"; do b=$(python3 - "$t" <<'P'
import re,sys
for m in re.finditer(r'<node [^>]*?text="([^"]*)"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',open('/tmp/u.xml',encoding='utf-8').read()):
    if m.group(1)==sys.argv[1]: a,b,c,d=map(int,m.groups()[1:]); print((a+c)//2,(b+d)//2); break
P
); [ -n "$b" ] && { adb shell input tap $b; echo "toccato: $t" >> $ESITO; break; }; done
shot 02-foto 5
adb logcat -d -s Stati:V | tail -5 >> $ESITO
tap "Salva foto 1" fisso; sleep 3; vale "$(conta Pictures jpg)" 1 "una foto salvata"; shot 03-salvata 1
tap "Salva tutti" fisso; sleep 3; vale "$(conta Pictures jpg)" 2 "tutte le foto, senza doppioni"
tap "Foto 1" fisso; shot 04-grande 3; tap "Indietro" fisso; sleep 1
tap "Video" fisso; shot 05-video 3
tap "Video 1" fisso; shot 06-video-parte 3
tap "Salva" fisso; sleep 4; vale "$(conta Movies mp4)" 1 "video salvato"
adb shell "cmp $S/v1.mp4 '/sdcard/Movies/Stati salvati/Stato_v1.mp4'" && echo "OK video identico" >> $ESITO || echo "NON FUNZIONA video diverso" >> $ESITO
tap "Condividi" fisso; shot 07-condividi 3; adb shell input keyevent 4; sleep 2
tap "Indietro" fisso; sleep 1
tap "Business" fisso; shot 08-business 2
tap "Salvati" fisso; tap "Foto" fisso; shot 09-salvati 3
tap "Foto 1" fisso; sleep 2; tap "Elimina" fisso; sleep 2; shot 10-chiede 1
dump; b=$(python3 - <<'P'
import re
r=[tuple(map(int,m.groups())) for m in re.finditer(r'<node [^>]*?text="Elimina"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',open('/tmp/u.xml',encoding='utf-8').read())]
if r: a,b,c,d=min(r,key=lambda x:x[1]); print((a+c)//2,(b+d)//2)
P
); [ -n "$b" ] && adb shell input tap $b; sleep 3; vale "$(conta Pictures jpg)" 1 "eliminata solo una foto"
tap "WhatsApp" fisso; tap "Menu" fisso; sleep 1; shot 11-menu 1; tap "Salva da solo" fisso; sleep 4; vale "$(conta Pictures jpg)" 2 "salva da solo"
adb shell am force-stop $PKG; sleep 1; adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null
shot 12-riaperta 5; dump; [ -n "$(trova 'Dai il permesso')" ] && echo "NON FUNZIONA permesso perso" >> $ESITO || echo "OK permesso ricordato" >> $ESITO
adb shell cmd uimode night yes; shot 13-scuro 4
adb logcat -b crash -d >> $ESITO; adb logcat -d -s Stati:V | tail -30 >> $ESITO
if adb logcat -d | grep -q "FATAL EXCEPTION"; then echo "CRASH" >> $ESITO; adb logcat -d | grep -A40 "FATAL EXCEPTION" >> $ESITO; else echo "NESSUN CRASH" >> $ESITO; fi
adb shell pidof $PKG >> $ESITO || echo "APP NON IN ESECUZIONE" >> $ESITO
cat $ESITO
