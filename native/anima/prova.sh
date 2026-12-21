#!/usr/bin/env bash
# Prova automatica di Anima sul telefono virtuale (senza avatar: il file del viso non sta su GitHub)
set -u
mkdir -p shots
ESITO=shots/esito-anima.txt; : > $ESITO
PKG=com.massi.anima
adb install -r out/Anima.apk >> $ESITO 2>&1
adb shell pm grant $PKG android.permission.RECORD_AUDIO 2>/dev/null
read W H < <(adb shell wm size | grep -o '[0-9]*x[0-9]*' | tail -1 | tr x ' ')
adb logcat -c
shot(){ sleep "${2:-2}"; adb exec-out screencap -p > "shots/anima-$1.png"; echo "foto $1" >> $ESITO; }
dump(){ adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb pull /sdcard/u.xml /tmp/u.xml >/dev/null 2>&1; }
trova(){ python3 - "$1" <<'P'
import re,sys
t=sys.argv[1];x=open('/tmp/u.xml',encoding='utf-8').read()
ms=[]
for n in re.findall(r'<node [^>]*>',x):
    bb=re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',n)
    if not bb: continue
    for k in ('text','content-desc','hint'):
        v=re.search(k+r'="([^"]*)"',n)
        if v and v.group(1).strip(): ms.append((v.group(1).strip(),tuple(map(int,bb.groups()))))
hit=[m for m in ms if m[0]==t] or [m for m in ms if t in m[0]]
if hit:
    a,b,c,d=hit[0][1];print((a+c)//2,(b+d)//2)
P
}
tap(){ dump; b=$(trova "$1"); if [ -n "$b" ]; then adb shell input tap $b; echo "toccato: $1 ($b)" >> $ESITO; return 0; fi; echo "NON TROVATO: $1" >> $ESITO; return 1; }
testi(){ dump; grep -o 'text="[^"]*"' /tmp/u.xml | grep -v 'text=""' | tail -${1:-12} >> $ESITO; }
adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null
shot 00-avvio 15; testi 8
tap "Più tardi"; shot 01-senza-avatar 2
scrivi(){ tap "Scrivi ad Anima" || adb shell input tap $((W*35/100)) $((H*94/100)); sleep 1; adb shell input text "$1"; sleep 1; adb shell input keyevent KEYCODE_ENTER; }
echo "--- 3 domande di fila: ognuna deve avere risposta e voce (mai voce Android)" >> $ESITO
for q in "Ciao%sAnima,%scome%sstai" "Dimmi%sun%sproverbio" "Qual%se%sla%scapitale%sdella%sFrancia"; do
  T0=$(date +%s); scrivi "$q"
  for i in $(seq 1 30); do sleep 2; adb logcat -d | grep -q "VOCE:" && break; done
  echo "risposta+voce in $(( $(date +%s) - T0 )) s" >> $ESITO
  adb logcat -d | grep -E "VOCE:" | tail -1 >> $ESITO; adb logcat -c
  sleep 8
done
shot 02-dopo-domande 1; testi 10
tap "Impostazioni"; shot 03-impostazioni 2
tap "Prova la voce"; for i in $(seq 1 20); do sleep 2; adb logcat -d | grep -q "VOCE:" && break; done; adb logcat -d | grep "VOCE:" | tail -1 >> $ESITO
tap "Conversazione"; shot 04-storico 2; adb shell input keyevent KEYCODE_BACK
echo "--- crash buffer" >> $ESITO; adb logcat -b crash -d | head -60 >> $ESITO
adb logcat -d | grep -E " W Anima " | head -40 >> $ESITO
if adb logcat -b crash -d | grep -q "FATAL EXCEPTION"; then echo "CRASH" >> $ESITO; else echo "NESSUN CRASH" >> $ESITO; fi
adb shell pidof $PKG >> $ESITO || echo "APP NON IN ESECUZIONE" >> $ESITO
cat $ESITO
