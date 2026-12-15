#!/usr/bin/env bash
# Prova automatica di Erika sul telefono virtuale.
set -u
mkdir -p shots
ESITO=shots/esito-erika.txt; : > $ESITO
PKG=com.massi.erika
adb install -r out/Erika.apk >> $ESITO 2>&1
for p in CAMERA RECORD_AUDIO; do adb shell pm grant $PKG android.permission.$p; done
read W H < <(adb shell wm size | grep -o '[0-9]*x[0-9]*' | tail -1 | tr x ' ')
adb logcat -c
shot(){ sleep "${2:-2}"; adb exec-out screencap -p > "shots/k-$1.png"; echo "foto $1" >> $ESITO; }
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
adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null
shot 00-avvio 25
tap "Messaggio" fisso; sleep 1; adb shell input text "Ciao%samore%scome%sstai"; sleep 1
dump; b=$(trova "➤"); [ -n "$b" ] && adb shell input tap $b && echo "inviato" >> $ESITO
shot 01-inviato 3
sleep 30; shot 02-risposta 1
dump; grep -o 'text="[^"]*"' /tmp/u.xml | head -40 >> $ESITO
dump; b=$(trova "▶ Ascolta"); [ -n "$b" ] && adb shell input tap $b && echo "ascolta messaggio scritto" >> $ESITO && shot 02b-ascolta 4
for i in 1 2 3 4 5 6 7 8 9 10; do dump; grep -q "Preparo" /tmp/u.xml || break; sleep 3; done
dump; b=$(trova "⬇ Scarica"); [ -n "$b" ] && adb shell input tap $b && echo "scarica messaggio scritto" >> $ESITO && shot 02c-scaricato 6
adb shell ls /sdcard/Download/Erika >> $ESITO 2>&1
tap "Messaggio" fisso; sleep 1; adb shell input text "mandami%sun%svocale"; sleep 1
dump; b=$(trova "➤"); [ -n "$b" ] && adb shell input tap $b && echo "chiesto vocale" >> $ESITO
for i in $(seq 1 20); do sleep 3; dump; grep -q "Ascolta vocale" /tmp/u.xml && break; done
shot 03a-vocale-arrivato 1
adb shell dumpsys input_method | grep -q "mInputShown=true" && adb shell input keyevent KEYCODE_BACK; sleep 1
dump; b=$(trova "Ascolta vocale"); [ -n "$b" ] && adb shell input tap $b && echo "ascolto vocale ($b)" >> $ESITO && sleep 3 && shot 03-vocale 1
for i in 1 2 3 4 5 6 7 8 9 10; do dump; grep -q "⏳" /tmp/u.xml || break; sleep 3; done
dump; b=$(grep -o 'text="⬇ Scarica"[^>]*bounds="[^"]*"' /tmp/u.xml | tail -1 | grep -o 'bounds="[^"]*"' | grep -o '[0-9]*' | paste -sd' ' | awk '{print int(($1+$3)/2)" "int(($2+$4)/2)}')
[ -n "$b" ] && adb shell input tap $b && echo "scarica vocale ($b)" >> $ESITO && sleep 5 && shot 03b-vocale-scaricato 1
adb shell ls /sdcard/Download/Erika >> $ESITO 2>&1
dump; b=$(grep -o 'text="↗ Condividi"[^>]*bounds="[^"]*"' /tmp/u.xml | tail -1 | grep -o 'bounds="[^"]*"' | grep -o '[0-9]*' | paste -sd' ' | awk '{print int(($1+$3)/2)" "int(($2+$4)/2)}')
[ -n "$b" ] && adb shell input tap $b && echo "condividi vocale ($b)" >> $ESITO && sleep 4 && shot 03c-condividi 1
adb shell dumpsys window | grep -m1 -i "mCurrentFocus" >> $ESITO
adb shell input keyevent KEYCODE_BACK; sleep 2; dump; grep -q "Messaggio" /tmp/u.xml || { adb shell am start -n com.massi.erika/.MainActivity >/dev/null; sleep 3; }
adb shell dumpsys input_method | grep -q "mInputShown=true" && adb shell input keyevent KEYCODE_BACK; sleep 1
dump; b=$(trova "Chiamata"); [ -n "$b" ] && adb shell input tap $b && echo "chiamata" >> $ESITO
shot 04-chiamata 15
dump; b=$(trova "Riaggancia"); [ -n "$b" ] && adb shell input tap $b && echo "chiusa" >> $ESITO
shot 05-dopo-chiamata 3
sleep 3; for i in 1 2 3 4; do dump; b=$(trova "Videochiamata"); [ -n "$b" ] && break; sleep 3; done; [ -n "$b" ] && adb shell input tap $b && echo "videochiamata ($b)" >> $ESITO; [ -z "$b" ] && grep -o "content-desc=\"[^\"]*\"" /tmp/u.xml | sort -u | head -20 >> $ESITO
shot 06-videochiamata 15
dump; b=$(trova "Riaggancia"); [ -n "$b" ] && adb shell input tap $b
sleep 2
dump; b=$(trova "Impostazioni"); [ -n "$b" ] && adb shell input tap $b
shot 07-impostazioni 3
giu; shot 08-impostazioni-giu 2
tap "← Chat" fisso; sleep 2
adb shell am force-stop $PKG; sleep 1
adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null
shot 09-riaperta 5
adb shell dumpsys activity activities | grep -E "topResumedActivity|mResumedActivity" | head -3 >> $ESITO
echo "--- crash buffer" >> $ESITO; adb logcat -b crash -d | head -80 >> $ESITO; echo "--- log app" >> $ESITO; adb logcat -d | grep -E " W (Scatto|Erika) |lowmemorykiller|has died|Killing .*massi" | head -60 >> $ESITO
if adb logcat -d | grep -q "FATAL EXCEPTION"; then echo "CRASH" >> $ESITO; adb logcat -d | grep -A40 "FATAL EXCEPTION" >> $ESITO; else echo "NESSUN CRASH" >> $ESITO; fi
adb shell pidof $PKG >> $ESITO || echo "APP NON IN ESECUZIONE" >> $ESITO
cat $ESITO
