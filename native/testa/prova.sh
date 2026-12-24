#!/usr/bin/env bash
# Prova automatica di Testa a molla sul telefono virtuale (24/12).
set -u
mkdir -p shots
ESITO=shots/esito-testa.txt; : > $ESITO
PKG=com.massi.testamolla
adb install -r out/Testa.apk >> $ESITO 2>&1
for p in RECORD_AUDIO; do adb shell pm grant $PKG android.permission.$p; done
read W H < <(adb shell wm size | grep -o '[0-9]*x[0-9]*' | tail -1 | tr x ' ')
adb logcat -c; adb shell settings put global hide_error_dialogs 1
shot(){ sleep "${2:-2}"; adb exec-out screencap -p > "shots/te-$1.png"; echo "foto $1" >> $ESITO; }
dump0(){ rm -f /tmp/u.xml; adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb pull /sdcard/u.xml /tmp/u.xml >/dev/null 2>&1; }
# il telefono virtuale a volte mostra "non risponde" (di Android, non dell'app): premo Wait e vado avanti
dump(){ dump0; if grep -q "isn't responding\|non risponde" /tmp/u.xml 2>/dev/null; then w=$(trova "Wait"); [ -z "$w" ] && w=$(trova "Attendi"); [ -n "$w" ] && adb shell input tap $w; echo "chiuso avviso di sistema" >> $ESITO; sleep 2; dump0; fi; }
trova(){ python3 - "$1" <<'P'
import re,sys
t=sys.argv[1]
try: x=open('/tmp/u.xml',encoding='utf-8').read()
except OSError: sys.exit()
ms=list(re.finditer(r'<node [^>]*?(?:text|content-desc)="([^"]*)"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',x))
hit=[m for m in ms if m.group(1).strip()==t] or [m for m in ms if t in m.group(1)]
if hit:
    a,b,c,d=map(int,hit[0].groups()[1:]);print((a+c)//2,(b+d)//2)
P
}
giu(){ adb shell input swipe $((W/2)) $((H*70/100)) $((W/2)) $((H*30/100)) 350; sleep 1; }
tap(){ for i in 1 2 3 4; do dump; b=$(trova "$1"); if [ -n "$b" ]; then adb shell input tap $b; echo "toccato: $1 ($b)" >> $ESITO; return 0; fi; [ "${2:-}" = fisso ] && break; giu; done; echo "NON TROVATO: $1" >> $ESITO; return 1; }
cerca(){ dump; grep -q "$1" /tmp/u.xml && echo "OK: $2" >> $ESITO || echo "ERRORE: $2" >> $ESITO; }
# registra (24/12): balla e parla, poi Scarica e Condividi; il video si apre sul computer e se ne guardano i fotogrammi e l'audio
command -v ffprobe >/dev/null || sudo apt-get install -y -qq ffmpeg >/dev/null 2>&1
adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null; sleep 12; adb shell input keyevent KEYCODE_BACK; sleep 2
# il tasto si tocca a posizione fissa: mentre balla l'elenco dei tasti non si riesce a leggere
REGX=$((W*84/100)); REGY=$((H*756/1000))
for i in 1 2 3 4 5 6; do dump; [ -n "$(trova Registra)" ] && break; sleep 3; done; cerca "Registra" "tasto Registra"
tap "Menu" fisso; sleep 1; tap "Fai" fisso; sleep 1; dump; BALLA=$(trova "Balla"); adb shell input keyevent KEYCODE_BACK; sleep 2
adb shell input tap $REGX $REGY; sleep 2; tap "Menu" fisso; sleep 1; tap "Fai" fisso; sleep 1; adb shell input tap $BALLA; shot 30-registra 4; sleep 10
adb shell input tap $((W/2)) $((H*36/100)); sleep 4; adb shell input tap $REGX $REGY; shot 31-video 6; tap "Scarica" fisso; sleep 6; dump; grep -q "Scaricato: lo trovi" /tmp/u.xml && echo "OK: video in Galleria" >> $ESITO || echo "ERRORE: video in Galleria" >> $ESITO; shot 32-scaricato 1
adb pull "/sdcard/Movies/Testa a molla" /tmp/video >/dev/null 2>&1; for v in /tmp/video/*; do [ -f "$v" ] || continue; echo "video $(basename "$v")" >> $ESITO; ffprobe -v error -show_entries format=duration,size:stream=codec_name,width,height,nb_frames -of compact "$v" >> $ESITO 2>&1; ffmpeg -v info -i "$v" -af volumedetect -vn -f null - 2>&1 | grep max_volume >> $ESITO; ffmpeg -v error -y -ss 5 -i "$v" -frames:v 1 shots/te-33-fotogramma.png; done
tap "Condividi" fisso; shot 34-condividi 4; adb shell input keyevent KEYCODE_BACK; sleep 1
adb logcat -d | grep -E " Testa *:" | grep -iE "REGISTRATO|registra|video|film|mp4" | head -8 >> $ESITO
adb shell am force-stop $PKG
# live con internet: la frase arriva da fuori al posto del microfono
adb shell am start -n $PKG/.MainActivity --es prova "Che\\ cosa\\ ti\\ piace\\ di\\ piu\\ del\\ Natale" >/dev/null; sleep 9
shot 00-primo 3; adb shell input keyevent KEYCODE_BACK; sleep 1
for i in 1 2 3 4 5 6 7 8; do dump; b=$(trova "Live"); [ -n "$b" ] && break; sleep 3; done; [ -n "$b" ] && adb shell input tap $b && echo "live toccata" >> $ESITO; for i in 1 2 3 4 5 6; do shot 10-live-$i 3; done
adb logcat -d | grep -E " Testa *:" | grep -iE "live|sentito" | head -5 >> $ESITO
# chitarra: una canzone condivisa da YouTube (con internet), poi una suonata da lui
adb shell am force-stop $PKG; adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null; sleep 9; adb shell input keyevent KEYCODE_BACK; sleep 1; dump; [ -z "$(trova Menu)" ] && { adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null; sleep 6; }
tap "Menu" fisso; sleep 1; tap "Azioni" fisso; sleep 1; tap "Musica" fisso; shot 21-canzoni 1; tap "Jingle Bells" fisso; shot 21-suona 4
for k in Mandolino Pianoforte Fisarmonica Tamburello Batteria; do tap "Menu" fisso; sleep 1; tap "Azioni" fisso; sleep 1; tap "$k" fisso; shot 22-$k 4; done
# voci da scegliere (Microsoft, con internet)
for k in "Isabella sensuale" "Ava calda"; do tap "Menu" fisso; sleep 1; tap "Voci"; sleep 1; tap "Donna" fisso; sleep 5; tap "$k"; shot "23-voce" 7; adb shell input keyevent KEYCODE_BACK; sleep 1; done
tap "Menu" fisso; sleep 1; tap "Voci"; sleep 1; tap "Uomo" fisso; sleep 5; tap "Diego profondo"; shot 23-voce-uomo 7; tap "La voce di sempre"; sleep 3; adb shell input keyevent KEYCODE_BACK; sleep 1
adb logcat -d | grep -o "voce da internet.*" | head -8 >> $ESITO
adb shell am force-stop $PKG
adb shell svc wifi disable; adb shell svc data disable
adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null
shot 00-avvio 9
for i in 1 2 3 4 5; do dump; [ -n "$(trova Menu)" ] && break; sleep 3; done; cerca "Menu" "i tasti ci sono, senza internet"
adb shell input tap $((W/2)) $((H*36/100)); shot 01-tocco 1
tap "Faccine" fisso; sleep 1; tap "Linguaccia" fisso; shot 01-lingua 0; sleep 3; tap "Bacio" fisso; shot 01-bacio 0; sleep 3; tap "Ok con la mano" fisso; shot 01-ok 0; sleep 3; tap "Faccine" fisso
tap "Menu" fisso; sleep 1; tap "Capelli" fisso; sleep 1; tap "Cresta" fisso; sleep 7; tap "Menu" fisso; sleep 1; tap "Capelli" fisso; sleep 1; tap "Verdi" fisso; shot 02-capelli 1
adb shell input keyevent KEYCODE_BACK; sleep 1; cerca "Menu" "indietro chiude il foglio e resta nell'app"; shot 03-cresta 1
tap "Menu" fisso; sleep 1; tap "Vestiti" fisso; sleep 1; tap "Giacca" fisso; shot 04-vestiti 1; adb shell input keyevent KEYCODE_BACK; sleep 1
tap "Menu" fisso; sleep 1; tap "Fai" fisso; sleep 1; tap "Ripeti la mia voce" fisso; sleep 3; tap "Ho finito" fisso; shot 05-ripete 1
tap "Menu" fisso; sleep 1; tap "Fai" fisso; sleep 1; tap "Gioco: svelto!" fisso; shot 06-gioco 2; adb shell input keyevent KEYCODE_BACK; sleep 1
tap "Menu" fisso; sleep 1; tap "Fai" fisso; sleep 1; tap "Balla" fisso; shot 07-balla 3; adb shell input keyevent KEYCODE_BACK; sleep 1
tap "Menu" fisso; sleep 1; tap "Azioni" fisso; sleep 1; tap "Caffè" fisso; shot 07-caffe 2; sleep 7
tap "Menu" fisso; sleep 1; tap "Azioni" fisso; sleep 1; tap "Piove!" fisso; shot 07-piove 3; tap "Menu" fisso; sleep 1; tap "Azioni" fisso; sleep 1; tap "Chiudi ombrello" fisso; sleep 3
tap "Menu" fisso; sleep 1; tap "Corpo" fisso; sleep 1; tap "Gatto" fisso; shot 07-gatto 2; adb shell input keyevent KEYCODE_BACK; sleep 1; shot 07-gatto2 1
tap "Frasi" fisso; shot 08-frasi 2; tap "Condividi" fisso; shot 08-condividi 3; adb shell input keyevent KEYCODE_BACK; sleep 1; adb shell input keyevent KEYCODE_BACK; sleep 1
tap "Menu" fisso; sleep 1; tap "Opzioni" fisso; sleep 1; shot 08-opzioni 1; tap "Cambia voce" fisso; sleep 2; dump; grep -oE 'text="(Voce del telefono|Su questo)[^"]*"' /tmp/u.xml | head -1 >> $ESITO
adb shell input keyevent KEYCODE_BACK; sleep 1
tap "Menu" fisso; sleep 1; tap "Posto" fisso; sleep 1; tap "Plasma" fisso; shot 08-plasma 2
adb shell am force-stop $PKG; adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null; shot 09-riaperta 8
# la faccia di un altro: riconoscimento e ritaglio dentro l'app, senza internet
adb shell am force-stop $PKG; adb shell am start -n $PKG/.MainActivity --ez provafoto true >/dev/null
for i in $(seq 40); do adb logcat -d | grep -q "PROVA FOTO\|testa 3D" && break; sleep 3; done; adb logcat -d | grep -o "PROVA FOTO.*\|testa 3D.*" | head -2 >> $ESITO; shot 11-fototua 9; adb shell am force-stop $PKG; adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null; shot 11b-riaperta 9
tap "Menu" fisso; sleep 1; tap "Foto" fisso; shot 12-foglio-foto 2; tap "Togli la foto" fisso; shot 13-massi 2
tap "Menu" fisso; sleep 1; tap "Foto" fisso; sleep 1; giu; tap "Donna"; shot 14-donna 2; adb shell input keyevent KEYCODE_BACK; sleep 1; shot 15-donna 2
tap "Menu" fisso; sleep 1; tap "Foto" fisso; sleep 1; tap "Fatti un selfie" fisso; shot 16-selfie 5; adb shell dumpsys activity activities | grep -m1 -i "topResumed" >> $ESITO; adb shell input keyevent KEYCODE_BACK; sleep 2
adb logcat -d | grep -E " Testa *:" | tail -20 >> $ESITO
if adb logcat -d | grep -A1 "FATAL EXCEPTION" | grep -q "Process: $PKG"; then echo "CRASH" >> $ESITO; adb logcat -d | grep -A40 "FATAL EXCEPTION" >> $ESITO; else echo "NESSUN CRASH" >> $ESITO; fi
adb shell pidof $PKG >> $ESITO || echo "APP NON IN ESECUZIONE" >> $ESITO
adb get-state >/dev/null 2>&1 && echo "TUTTO IL RESTO PROVATO, adesso YouTube" >> $ESITO
# YouTube per ultimo: sul telefono virtuale può spegnere tutto, e prima si perdevano le altre prove
adb shell svc wifi enable; adb shell svc data enable; sleep 12
adb shell am force-stop $PKG; adb shell "am start -n $PKG/.MainActivity -a android.intent.action.SEND -t text/plain --es android.intent.extra.TEXT 'Senti https://youtu.be/aqz-KE-bpKQ'" >/dev/null; shot 20-youtube-1 14; shot 20-youtube-2 6; adb logcat -d | grep -iE "youtube" | tail -5 | cut -c1-200 >> $ESITO
adb get-state >/dev/null 2>&1 || echo "TELEFONO VIRTUALE SPENTO: prova non valida" >> $ESITO
find shots -type f -empty -delete   # le foto vuote bloccano il caricamento
cat $ESITO
