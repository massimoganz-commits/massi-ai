#!/usr/bin/env bash
# Prova automatica di Soraya sul telefono virtuale.
set -u
mkdir -p shots
ESITO=shots/esito-soraya.txt; : > $ESITO
PKG=com.massi.soraya
adb install -r out/Soraya.apk >> $ESITO 2>&1
for p in RECORD_AUDIO POST_NOTIFICATIONS ACCESS_COARSE_LOCATION ACCESS_FINE_LOCATION READ_CONTACTS; do adb shell pm grant $PKG android.permission.$p 2>/dev/null; done
read W H < <(adb shell wm size | grep -o '[0-9]*x[0-9]*' | tail -1 | tr x ' ')
adb logcat -c
shot(){ sleep "${2:-2}"; adb exec-out screencap -p > "shots/s-$1.png"; echo "foto $1" >> $ESITO; }
dump0(){ adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb pull /sdcard/u.xml /tmp/u.xml >/dev/null 2>&1; }
dump(){ dump0; if grep -q "isn't responding\|non risponde" /tmp/u.xml 2>/dev/null; then w=$(trova "Wait"); [ -z "$w" ] && w=$(trova "Attendi"); [ -n "$w" ] && adb shell input tap $w; echo "chiuso avviso di sistema" >> $ESITO; sleep 2; dump0; fi; }
trova(){ python3 - "$1" <<'P'
import re,sys
t=sys.argv[1];x=open('/tmp/u.xml',encoding='utf-8').read()
ms=[]
for n in re.findall(r'<node [^>]*>',x):
    bb=re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',n)
    if not bb: continue
    for k in ('text','content-desc'):
        v=re.search(k+r'="([^"]*)"',n)
        if v and v.group(1).strip(): ms.append((v.group(1).strip(),tuple(map(int,bb.groups()))))
hit=[m for m in ms if m[0]==t] or [m for m in ms if t in m[0]]
if hit:
    a,b,c,d=hit[0][1];print((a+c)//2,(b+d)//2)
P
}
giu(){ adb shell input swipe $((W/2)) $((H*70/100)) $((W/2)) $((H*30/100)) 350; sleep 1; }
tap(){ for i in 1 2 3 4; do dump; b=$(trova "$1"); if [ -n "$b" ]; then adb shell input tap $b; echo "toccato: $1 ($b)" >> $ESITO; return 0; fi; [ "${2:-}" = fisso ] && break; giu; done; echo "NON TROVATO: $1" >> $ESITO; return 1; }
chiudiTastiera(){ adb shell dumpsys input_method | grep -q "mInputShown=true" && adb shell input keyevent KEYCODE_BACK; sleep 1; }
scrivi(){ tap "Scrivi a Soraya" fisso; sleep 1; adb shell input text "$1"; sleep 1; tap "Invia" fisso; }
testi(){ dump; grep -o 'text="[^"]*"' /tmp/u.xml | grep -v 'text=""' | tail -${1:-12} >> $ESITO; }

adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null
shot 00-avvio 20
scrivi "Che%sore%ssono"; shot 01-ore 3; testi 6
scrivi "Quanto%sfa%s18%sper%s23"; shot 02-calcolo 3; testi 6
scrivi "Timer%s2%sminuti"; shot 03-timer 3; testi 6
scrivi "Che%stempo%sfa%sa%sPavia"; sleep 10; chiudiTastiera; shot 04-meteo 1; testi 8
scrivi "nota:%scomprare%sil%slatte"; chiudiTastiera; shot 05-nota 2
scrivi "Raccontami%suna%sbarzelletta%sbreve"; sleep 25; chiudiTastiera; shot 06-gemini 1; testi 8
# prova blocco: 4 domande di fila a Gemini, ognuna deve avere risposta
for q in "Come%sti%schiami" "Dimmi%sun%sproverbio" "Qual%se%sla%scapitale%sdella%sFrancia" "Grazie%samore"; do
  scrivi "$q"; for i in $(seq 1 20); do sleep 3; dump; grep -q 'Sto pensando' /tmp/u.xml || break; done; chiudiTastiera
done
shot 06b-quattro-di-fila 1; testi 14
echo "--- 20/12: prova voce (mai voce Android, partenza entro 10 s)" >> $ESITO
T0=$(date +%s); tap "▶ Ascolta" fisso
for i in $(seq 1 30); do sleep 1; dump; grep -q 'Sta parlando' /tmp/u.xml && break; done
echo "VOCE PARTITA DOPO $(( $(date +%s) - T0 )) s" >> $ESITO; shot 07-ascolta 1
sleep 8; adb logcat -d | grep -E "VOCE pezzo|voce Microsoft|tts " | tail -8 >> $ESITO
dump; grep -o 'text="Sta[^"]*"' /tmp/u.xml >> $ESITO
tap "■ Ferma" fisso
tap "⬇ Scarica" fisso
# 18/12 sera: il vocale ora è SOLO voce Gemini (a pezzi): può servire più di 40 s
for i in $(seq 1 40); do sleep 4; adb shell ls /sdcard/Download/Soraya 2>/dev/null | grep -q wav && break; done
shot 07b-scarica 1; adb shell ls -l /sdcard/Download/Soraya >> $ESITO 2>&1 || echo "NESSUN VOCALE SCARICATO" >> $ESITO
tap "Buongiorno" fisso; sleep 20; shot 08-buongiorno 1; testi 6
scrivi "Podcast%sdel%smattino"; for i in $(seq 1 15); do sleep 3; dump; grep -q "🎙" /tmp/u.xml && break; done; chiudiTastiera; shot 08b-podcast 1; testi 8
sleep 8; adb shell cmd statusbar collapse; sleep 2
tap "Menu: chat, note, compiti, memoria, impostazioni" fisso; shot 09-pannello 2
tap "Note" fisso; shot 10-note 2
tap "Compiti" fisso; shot 11-compiti 2
tap "⚙" fisso; shot 12-impostazioni 2
tap "Soft e sussurrata"; shot 12b-stile-voce 4
tap "Dolce e fluida"; sleep 2
giu; shot 13-impostazioni-giu 2
adb shell input keyevent KEYCODE_BACK; sleep 2
tap "Allegati: foto, selfie, posizione, vocale" fisso; shot 13b-allegati 2; tap "Allegati: foto, selfie, posizione, vocale" fisso
echo "--- 18/12: selfie di Soraya con tasti foto separati" >> $ESITO
adb shell rm -rf /sdcard/Download/Soraya
scrivi "Mandami%sun%stuo%sselfie"; chiudiTastiera
for i in $(seq 1 30); do sleep 4; dump; grep -q 'Scarica foto' /tmp/u.xml && break; done
shot 13c-selfie 1; testi 10
tap "Scarica foto" fisso; sleep 3
tap "Scarica vocale" fisso; for i in $(seq 1 25); do sleep 4; dump; grep -q 'Attendi' /tmp/u.xml || break; done
shot 13d-selfie-scaricato 1
echo "file in Download/Soraya:" >> $ESITO; adb shell ls -la /sdcard/Download/Soraya >> $ESITO 2>&1
adb shell ls /sdcard/Download/Soraya 2>/dev/null | grep -q jpg && echo "FOTO SELFIE SCARICATA OK" >> $ESITO || echo "FOTO SELFIE NON SCARICATA" >> $ESITO
echo "--- 18/12: PDF condiviso a Soraya" >> $ESITO
python3 - <<'P'
# PDF valido (con tabella xref giusta): quello di prima era rovinato e il telefono non lo apriva
txt=b"BT /F1 18 Tf 20 150 Td (Bolletta luce: 48 euro) Tj 0 -30 Td (Scadenza 15 gennaio) Tj ET"
objs=[b"<</Type/Catalog/Pages 2 0 R>>", b"<</Type/Pages/Kids[3 0 R]/Count 1>>",
      b"<</Type/Page/Parent 2 0 R/MediaBox[0 0 400 250]/Contents 4 0 R/Resources<</Font<</F1 5 0 R>>>>>>",
      b"<</Length %d>>stream\n" % len(txt) + txt + b"\nendstream", b"<</Type/Font/Subtype/Type1/BaseFont/Helvetica>>"]
out=b"%PDF-1.4\n"; off=[]
for n,o in enumerate(objs,1): off.append(len(out)); out+=b"%d 0 obj\n" % n + o + b"\nendobj\n"
x=len(out); out+=b"xref\n0 %d\n0000000000 65535 f \n" % (len(objs)+1) + b"".join(b"%010d 00000 n \n" % v for v in off)
out+=b"trailer<</Size %d/Root 1 0 R>>\nstartxref\n%d\n%%%%EOF\n" % (len(objs)+1, x)
open('/tmp/prova.pdf','wb').write(out)
P
adb push /tmp/prova.pdf /sdcard/Download/prova.pdf >/dev/null 2>&1
adb shell am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file:///sdcard/Download/prova.pdf >/dev/null 2>&1; sleep 4
ID=$(adb shell content query --uri content://media/external/file --projection _id --where "_display_name=\'prova.pdf\'" | grep -o '_id=[0-9]*' | head -1 | cut -d= -f2)
echo "id pdf: $ID" >> $ESITO
# come farebbe Massi: + → PDF/File → sceglie il file
tap "Allegati: foto, selfie, posizione, vocale" fisso; tap "PDF/File" fisso; sleep 4; shot 13e0-scelta-file 1
if ! tap "prova.pdf" fisso; then dump; r=$(trova "Show roots"); [ -n "$r" ] && adb shell input tap $r; sleep 2; tap "Downloads" fisso; sleep 2; tap "prova.pdf" fisso; fi
for i in $(seq 1 20); do sleep 4; dump; grep -q 'Sto leggendo\|Apro il file' /tmp/u.xml || break; done
shot 13e-pdf 1; testi 8
echo "--- 18/12: link YouTube condiviso" >> $ESITO
adb shell am start -a android.intent.action.SEND -t text/plain --es android.intent.extra.TEXT "https://youtu.be/dQw4w9WgXcQ" -n $PKG/.MainActivity >> $ESITO 2>&1
for i in $(seq 1 20); do sleep 4; dump; grep -q 'Sto guardando' /tmp/u.xml || break; done
shot 13f-youtube 1; testi 8
tap "Live: parla con Soraya" fisso; shot 14-live 8
echo "--- Live in background" >> $ESITO
adb shell input keyevent KEYCODE_HOME; sleep 15
adb shell dumpsys activity services $PKG | grep -E "LiveServizio|isForeground|foregroundServiceType" | head -5 >> $ESITO
adb shell pidof $PKG >/dev/null && echo "LIVE VIVA IN BACKGROUND" >> $ESITO || echo "LIVE MORTA IN BACKGROUND" >> $ESITO
adb shell cmd statusbar expand-notifications; shot 14b-notifica-live 3; adb shell cmd statusbar collapse
adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null; shot 14c-live-ritorno 4
tap "Chiudi Live" fisso; shot 15-dopo-live 2
adb shell dumpsys activity services $PKG | grep -q LiveServizio && echo "SERVIZIO LIVE ANCORA ACCESO (errore)" >> $ESITO || echo "servizio Live chiuso bene" >> $ESITO
adb shell am force-stop $PKG; sleep 1
adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null
shot 16-riaperta 6
adb shell dumpsys alarm | grep -A3 "com.massi.soraya" | head -12 >> $ESITO
adb shell dumpsys activity activities | grep -E "topResumedActivity|mResumedActivity" | head -3 >> $ESITO
echo "--- crash buffer" >> $ESITO; adb logcat -b crash -d | head -80 >> $ESITO; echo "--- log app" >> $ESITO; adb logcat -d | grep -E " W Soraya |has died|Killing .*massi" | head -60 >> $ESITO
if adb logcat -d | grep -q "FATAL EXCEPTION"; then echo "CRASH" >> $ESITO; adb logcat -d | grep -A40 "FATAL EXCEPTION" >> $ESITO; else echo "NESSUN CRASH" >> $ESITO; fi
adb shell pidof $PKG >> $ESITO || echo "APP NON IN ESECUZIONE" >> $ESITO
cat $ESITO
