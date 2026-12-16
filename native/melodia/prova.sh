#!/usr/bin/env bash
# Prova automatica di Melodia sul telefono virtuale: genere, lingua, testo con Gemini, canzone con ACE-Step, lettore, scarica, riapertura.
set -u
mkdir -p shots
ESITO=shots/esito-melodia.txt; : > $ESITO
PKG=com.massi.melodia
adb install -r out/Melodia.apk >> $ESITO 2>&1
read W H < <(adb shell wm size | grep -o '[0-9]*x[0-9]*' | tail -1 | tr x ' ')
adb logcat -c
shot(){ sleep "${2:-2}"; adb exec-out screencap -p > "shots/m-$1.png"; echo "foto $1" >> $ESITO; }
dump0(){ rm -f /tmp/u.xml; adb shell rm -f /sdcard/u.xml; adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb pull /sdcard/u.xml /tmp/u.xml >/dev/null 2>&1; }
trova(){ python3 - "$1" <<'P'
import re,sys,html
t=sys.argv[1]
try: x=open('/tmp/u.xml',encoding='utf-8').read()
except Exception: sys.exit()
nodi=[]
for m in re.finditer(r'<node ([^>]*)>',x):
    a=m.group(1)
    tx=html.unescape((re.search(r' text="([^"]*)"',' '+a) or [None,''])[1])
    cd=html.unescape((re.search(r'content-desc="([^"]*)"',a) or [None,''])[1])
    b=re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',a)
    if b: nodi.append(([tx.strip(),cd.strip()],tuple(map(int,b.groups()))))
hit=[n for n in nodi if t in n[0]] or [n for n in nodi if any(t in s for s in n[0] if s)]
if hit:
    a,b,c,d=hit[0][1];print((a+c)//2,(b+d)//2)
P
}
# il telefono virtuale a volte mostra "non risponde": premo Wait e vado avanti
dump(){ dump0; if grep -q "isn't responding\|non risponde" /tmp/u.xml 2>/dev/null; then w=$(trova "Wait"); [ -n "$w" ] && adb shell input tap $w; echo "chiuso avviso di sistema" >> $ESITO; sleep 2; dump0; fi; }
giu(){ adb shell input swipe $((W/2)) $((H*70/100)) $((W/2)) $((H*35/100)) 350; sleep 1; }
tap(){ for i in 1 2 3 4 5 6; do dump; b=$(trova "$1"); if [ -n "$b" ]; then adb shell input tap $b; echo "toccato: $1 ($b)" >> $ESITO; sleep 1; return 0; fi; if [ "${2:-}" = fisso ]; then [ $i -ge 4 ] && break; sleep 2; else giu; fi; done; echo "NON TROVATO: $1" >> $ESITO; return 1; }
tastiera(){ adb shell dumpsys input_method | grep -q "mInputShown=true" && adb shell input keyevent 4; sleep 1; }
scrivi(){ tap "$1" fisso && sleep 1 && adb shell input text "$2"; sleep 1; tastiera; }
su(){ for i in 1 2 3; do adb shell input swipe $((W/2)) $((H*30/100)) $((W/2)) $((H*80/100)) 250; done; sleep 1; }
aspetta(){ # aspetta che compaia un testo (max $2 secondi)
  for i in $(seq 1 $(( ${2:-60} / 5 ))); do dump; grep -q "$1" /tmp/u.xml && return 0; sleep 4; done; return 1; }
log(){ adb logcat -d -s Melodia:W | tail -40 >> $ESITO; adb logcat -b crash -d | tail -40 >> $ESITO; }

adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null
sleep 4; dump; p=$(trova "Allow"); [ -n "$p" ] && adb shell input tap $p && echo "permesso notifiche" >> $ESITO
shot 00-inizio 3
tap "Compleanno" fisso; shot 00b-idea 1
tap "Sorprendimi" fisso; shot 00c-sorprendimi 1
tap "Altri generi" fisso; shot 01-generi 2
tap "Cerca: thailandese" fisso; sleep 1; adb shell input text "napol"; sleep 1; tastiera; shot 02-cerca-genere 1
tap "Napoletana" fisso; shot 03-genere-scelto 2
tap "Altre opzioni"; shot 03b-opzioni 1; tap "Italiano"; sleep 1; tap "Napoletano" fisso; shot 04-lingua 2
tap "Uomo"; tap "30 s"
su; tap "Es. una canzone allegra" fisso; sleep 1; adb shell input keyevent KEYCODE_MOVE_END $(printf "KEYCODE_DEL %.0s" $(seq 1 160)); sleep 1; adb shell input text "una%scanzone%sallegra%ssul%smio%sgatto%sPandoro%sche%sruba%sla%spizza"; sleep 1; tastiera
shot 05-modulo 1
tap "Scrivi solo il testo"
if aspetta "verse\|Strofa\|chorus" 90; then echo "TESTO GEMINI: OK" >> $ESITO; else echo "TESTO GEMINI: NON ARRIVATO" >> $ESITO; fi
shot 06-testo-scritto 2
tap "Crea la canzone"
shot 07-creazione 8
ok=0
for i in $(seq 1 100); do dump
  if grep -q 'Play o pausa' /tmp/u.xml; then ok=1; break; fi
  if ! grep -q 'Sto creando' /tmp/u.xml; then break; fi
  [ $i = 20 ] && shot 08-in-corso 0
  sleep 5; done
echo "CANZONE: $([ $ok = 1 ] && echo CREATA || echo NON CREATA)" >> $ESITO
shot 09-risultato 3
if [ $ok = 1 ]; then
  sleep 6; shot 10-suona 0
  adb shell input keyevent 4 2>/dev/null; sleep 1; adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null; sleep 2
  giu; giu; shot 11-lista 2
  tap "Altro" fisso; shot 11b-menu 2
  tap "Rinomina" fisso && { shot 12-rinomina 2; tap "Salva" fisso; }
  tap "Scarica" fisso; shot 13-scarica 2
  tap "Solo audio" fisso; shot 14-scaricato 2
  adb shell ls -la /sdcard/Download/Melodia >> $ESITO 2>&1
  tap "Ripeti" fisso; tap "Successiva" fisso; tap "Play o pausa" fisso; shot 15-pausa 2
fi
adb shell cmd statusbar collapse
su; tap "Impostazioni" fisso; shot 16-impostazioni 2; tap "Chiudi" fisso
tap "Pro · qualità alta"; shot 17-pro 2; tap "Chiudi" fisso; tap "Gratis"
adb shell am force-stop $PKG; sleep 1
adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null; sleep 5; giu; giu; shot 18-riaperta 2
log
echo "" >> $ESITO
if adb logcat -b crash -d | grep -q "com.massi.melodia"; then echo "CRASH!" >> $ESITO; else echo "NESSUN CRASH" >> $ESITO; fi
