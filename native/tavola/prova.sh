#!/usr/bin/env bash
# Prova automatica di Tavola sul telefono virtuale: apre un tavolo, ordina, manda in cucina, segna pronto, chiude il conto.
set -u
mkdir -p shots
ESITO=shots/esito-tavola.txt; : > $ESITO
PKG=com.massi.ristorante
adb install -r out/Tavola.apk >> $ESITO 2>&1
read W H < <(adb shell wm size | grep -o '[0-9]*x[0-9]*' | tail -1 | tr x ' ')
adb logcat -c
shot(){ sleep "${2:-2}"; adb exec-out screencap -p > "shots/t-$1.png"; echo "foto $1" >> $ESITO; }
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

adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null
shot 00-sala 7
tap "Tavolo 1" fisso; shot 01-apri 3
tap "3 persone" fisso; tap "Apri tavolo" fisso; shot 02-tavolo 3
tap "Pizze" fisso; tap "Margherita" fisso; tap "Margherita" fisso; tap "Diavola" fisso
tap "Primi" fisso; tap "Carbonara" fisso
tap "Cerca piatto" fisso; sleep 1; adb shell input text "Coca"; sleep 1; tastiera; tap "Coca-Cola" fisso
shot 03-ordine 2
tap "Nota"; sleep 1; adb shell input text "senza%sbasilico"; tap "OK" fisso; shot 04-nota 2
tap "Manda in cucina"; shot 05-inviato 3
tap "Indietro" fisso; shot 06-sala-occupata 3
tap "Cucina" fisso; shot 07-cucina 3
tap "In preparazione" fisso; shot 08-preparazione 2
tap "Pronto" fisso; shot 09-pronto 2
tap "Sala" fisso; shot 10-sala-campanella 2
tap "Tavolo 1" fisso; sleep 2; su
tap "Conto" fisso; shot 11-conto 3
tap "Parti uguali"; shot 12-romana 2
tap "Per persona"; sleep 1
tap "P1"; tap "P2"; shot 13-per-persona 2
tap "💶 Contanti"; shot 13b-pagata-persona1 3
su; tap "Unico" fisso || tap "Unico"
tap "💶 Contanti"; shot 14-chiuso 3
tap "Cassa" fisso; shot 15-cassa 3
tap "Menu" fisso; shot 16-menu 3
tap "Nuovo piatto" fisso; sleep 2; scrivi "Nome" "Pasta%se%sfagioli"; scrivi "Prezzo" "9"; tap "Salva"; shot 17-piatto-salvato 3
tap "Prenota" fisso; tap "Nuova prenotazione" fisso; sleep 2; scrivi "Nome" "Rossi"; scrivi "Telefono" "3331234567"; tap "Salva"; shot 18-prenotazioni 3
tap "Sala" fisso; tap "Asporto" fisso; scrivi "Nome" "Bianchi"; tap "Apri ordine"; shot 19-asporto 3
tap "Pizze" fisso; tap "Capricciosa" fisso; tap "Manda in cucina"; tap "Indietro" fisso; tap "Indietro" fisso
tap "+ Tavolo" fisso; tap "OK" fisso; tap "Sala" fisso; tap "OK" fisso; shot 19b-tavolo-aggiunto 3
tap "Impostazioni" fisso; shot 20-impostazioni 3; giu; giu; shot 20b-cassa-vera 2; tap "Prova collegamento"; shot 20c-prova 2
adb shell input keyevent 4; sleep 1
adb shell am force-stop $PKG; sleep 1
adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null
shot 21-riaperta 6
adb shell "run-as $PKG cat files/tavola.json" 2>/dev/null | head -c 400 >> $ESITO; echo >> $ESITO
adb logcat -b crash -d >> $ESITO
adb logcat -d | grep -i "Tavola" | tail -20 >> $ESITO
if adb logcat -d | grep -q "FATAL EXCEPTION"; then echo "CRASH" >> $ESITO; adb logcat -d | grep -A40 "FATAL EXCEPTION" >> $ESITO; else echo "NESSUN CRASH" >> $ESITO; fi
adb shell pidof $PKG >> $ESITO || echo "APP NON IN ESECUZIONE" >> $ESITO
cat $ESITO
