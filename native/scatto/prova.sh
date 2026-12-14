#!/usr/bin/env bash
# Prova automatica di Scatto sul telefono virtuale.
set -u
mkdir -p shots
ESITO=shots/esito-scatto.txt; : > $ESITO
PKG=com.massi.scatto
adb install -r out/Scatto.apk >> $ESITO 2>&1
for p in READ_MEDIA_IMAGES; do adb shell pm grant $PKG android.permission.$p; done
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
adb shell mkdir -p /sdcard/Pictures/ProvaScatto
for f in native/scatto/prova/*.jpg; do adb push "$f" /sdcard/Pictures/ProvaScatto/ >/dev/null; done
for i in $(seq 1 20); do adb shell content query --uri content://media/external/images/media --projection _id:_display_name > /tmp/media.txt 2>&1; [ "$(grep -cE "nitida|sfocata|scura|doppione" /tmp/media.txt)" -ge 4 ] && break; adb shell am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file:///sdcard/Pictures/ProvaScatto/nitida.jpg >/dev/null 2>&1; sleep 3; done
cat /tmp/media.txt >> $ESITO
adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null
shot 00-avvio 6
for id in $(grep -E "nitida|sfocata|scura|doppione" /tmp/media.txt | grep -o '_id=[0-9]*' | cut -d= -f2); do
  adb shell am start -n $PKG/.MainActivity -a android.intent.action.SEND -t image/jpeg --eu android.intent.extra.STREAM content://media/external/images/media/$id --grant-read-uri-permission >> $ESITO 2>&1
  sleep 3
done
for i in $(seq 1 30); do dump; grep -q "foto controllate" /tmp/u.xml && break; sleep 4; done; sleep 20; shot 01-galleria 1
tap "Da scartare" fisso; shot 02-scartare 2
tap "Tutte" fisso; sleep 1
dump; b=$(python3 - <<'P'
import re
x=open('/tmp/u.xml',encoding='utf-8').read()
ms=re.findall(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',x)
c=[tuple(map(int,m)) for m in ms if 200<int(m[3])-int(m[1])<500 and 200<int(m[2])-int(m[0])<500 and int(m[1])>900]
if c: a,b,cc,d=c[0];print((a+cc)//2,(b+d)//2)
P
); [ -n "$b" ] && adb shell input tap $b && echo "aperta foto ($b)" >> $ESITO
shot 03-valuta 4
giu; shot 04-valuta-giu 2
tap "Colore" fisso; shot 05-colore 5
tap "Auto" fisso; shot 06-auto 6
tap "Cinema"; shot 07-cinema 5
giu; giu; shot 08-regolazioni 2
tap "Prepara i ritagli"; sleep 10; shot 09-ritagli 1
tap "Social" fisso; shot 10-social 2
tap "Scrivi titolo, testi e hashtag" fisso; sleep 30; shot 11-testi 1
adb shell input keyevent KEYCODE_BACK; sleep 2
tap "Migliori" fisso; shot 12-migliori 3
tap "Opzioni" fisso; shot 13-opzioni 3
adb shell am force-stop $PKG; sleep 1
adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null
shot 14-riaperta 5
echo "--- crash buffer" >> $ESITO; adb logcat -b crash -d | head -80 >> $ESITO; echo "--- log app" >> $ESITO; adb logcat -d | grep -E " W (Scatto|Erika) |lowmemorykiller|has died|Killing .*massi" | head -60 >> $ESITO
if adb logcat -d | grep -q "FATAL EXCEPTION"; then echo "CRASH" >> $ESITO; adb logcat -d | grep -A40 "FATAL EXCEPTION" >> $ESITO; else echo "NESSUN CRASH" >> $ESITO; fi
adb shell pidof $PKG >> $ESITO || echo "APP NON IN ESECUZIONE" >> $ESITO
cat $ESITO
