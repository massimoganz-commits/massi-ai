#!/usr/bin/env bash
# Prova automatica di Codice Massi sul telefono virtuale.
set -u
adb(){ timeout 60 "$(type -P adb)" "$@"; }   # se il telefono virtuale si blocca, la prova non resta appesa
mkdir -p shots
ESITO=shots/esito-codice.txt; : > $ESITO
PKG=com.massi.codice
adb install -r out/Codice.apk >> $ESITO 2>&1
read W H < <(adb shell wm size | grep -o '[0-9]*x[0-9]*' | tail -1 | tr x ' ')
adb logcat -c
adb shell settings put global hide_error_dialogs 1   # avvisi di altre app (es. Pixel Launcher) non coprono i tasti
shot(){ sleep "${2:-2}"; adb exec-out screencap -p > "shots/c-$1.png"; echo "foto $1" >> $ESITO; dump0; cp /tmp/u.xml "shots/x-$1.txt"; }
# niente xml vecchio: se il dump fallisce lo scrivo nell'esito invece di toccare punti sbagliati
dump0(){ rm -f /tmp/u.xml; adb shell rm -f /sdcard/u.xml; r=$(adb shell uiautomator dump /sdcard/u.xml 2>&1); adb pull /sdcard/u.xml /tmp/u.xml >/dev/null 2>&1; [ -s /tmp/u.xml ] || { echo "DUMP FALLITO: $r" >> $ESITO; : > /tmp/u.xml; }; }
dump(){ dump0; if grep -q 'package="android"' /tmp/u.xml 2>/dev/null && grep -q "isn't responding\|non risponde" /tmp/u.xml; then w=$(trova "Wait"); [ -z "$w" ] && w=$(trova "Attendi"); [ -n "$w" ] && adb shell input tap $w; echo "chiuso avviso di sistema" >> $ESITO; sleep 2; dump0; fi; }
trova(){ python3 - "$1" <<'P'
import re,sys,html
t=sys.argv[1];x=open('/tmp/u.xml',encoding='utf-8').read()
# guardo sia text sia content-desc (prima trovava solo il text, e i tasti con descrizione non li vedeva mai)
ms=[]
for n in re.finditer(r'<node [^>]*>',x):
    a=n.group(0); b=re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',a)
    if not b: continue
    for k in ('text','content-desc'):
        v=re.search(k+r'="([^"]*)"',a)
        if v and v.group(1): ms.append((html.unescape(v.group(1)).strip(),b))
hit=[b for v,b in ms if v==t] or [b for v,b in ms if t in v]
if hit:
    a,b,c,d=map(int,hit[0].groups());print((a+c)//2,(b+d)//2)
P
}
giu(){ adb shell input swipe $((W/2)) $((H*70/100)) $((W/2)) $((H*30/100)) 350; sleep 1; }
tap(){ for i in 1 2 3 4; do dump; b=$(trova "$1"); if [ -n "$b" ]; then adb shell input tap $b; echo "toccato: $1 ($b)" >> $ESITO; return 0; fi; if [ "${2:-}" = fisso ]; then [ $i -ge 3 ] && break; sleep 2; else giu; fi; done; echo "NON TROVATO: $1" >> $ESITO; return 1; }
# aspetta che una scritta sparisca (o compaia), con un tempo massimo
finche(){ for i in $(seq 1 $3); do dump; if [ "$1" = via ]; then grep -q "$2" /tmp/u.xml || return 0; else grep -q "$2" /tmp/u.xml && return 0; fi; sleep 3; done; echo "TEMPO SCADUTO: $1 $2" >> $ESITO; }
tastiera_via(){ for k in 111 4; do adb shell dumpsys input_method | grep -q mInputShown=true && { adb shell input keyevent $k; sleep 1; }; done; }
adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null
shot 00-avvio 8
tap "Crea una calcolatrice" fisso; sleep 3; tap "File" fisso; sleep 2; tap "Agente" fisso; dump; grep -q "Fermato" /tmp/u.xml && echo "NON FUNZIONA: cambiando scheda l'agente si ferma" >> $ESITO || echo "OK cambio scheda mentre lavora" >> $ESITO
finche via "Ferma l'agente" 150; shot 01-agente 2
dump; grep -o 'text="✎ [^"]*"' /tmp/u.xml >> $ESITO
tap "Anteprima" fisso; shot 02-anteprima 5
# la calcolatrice creata deve funzionare davvero: 7 + 8 = 15, premendo i suoi tasti nell'anteprima
esatto(){ python3 - "$@" <<'P'
import re,sys,html
x=open('/tmp/u.xml',encoding='utf-8').read()
for n in re.finditer(r'<node [^>]*>',x):
    a=n.group(0); b=re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',a); v=re.search(r' text="([^"]*)"',a); k=re.search(r'content-desc="([^"]*)"',a)
    if b and 'Button' in a and any(html.unescape(m.group(1)).strip() in sys.argv[1:] for m in (v,k) if m):
        p,q,r,s=map(int,b.groups()); print((p+r)//2,(q+s)//2); break
P
}
for n in 7 + 8 =; do for z in 1 2 3 4; do dump; [ -n "$(esatto $n)" ] && break; sleep 2; done; case $n in +) b=$(esatto + ＋ Più);; =) b=$(esatto = Uguale);; *) b=$(esatto $n);; esac
  if [ -n "$b" ]; then adb shell input tap $b; else echo "CALCOLATRICE: tasto $n non trovato" >> $ESITO; fi; sleep 1; done
shot 02b-conto 1
if grep -oE '(text|content-desc)="15"' /tmp/u.xml >/dev/null; then echo "CALCOLATRICE OK: 7+8=15" >> $ESITO; else echo "CALCOLATRICE NON FUNZIONA" >> $ESITO; fi
tap "Editor" fisso; tap "Apri index.html" fisso; shot 03-editor 3
tastiera_via; tap "Terminale" fisso; tap "Comando" fisso; adb shell input text "ls%s-la"; adb shell input keyevent 66; shot 04-terminale 3
dump; grep -c 'index.html' /tmp/u.xml >> $ESITO
tastiera_via
tap "File" fisso; shot 05-file 2
tap "Cambia progetto" fisso; shot 06-progetti 2
# il progetto nella lista (non il titolo in alto, che riapre i progetti)
dump; b=$(python3 - <<'P'
import re
x=open('/tmp/u.xml',encoding='utf-8').read()
m=list(re.finditer(r'<node [^>]*?text="Benvenuto"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',x))
if m:
    a,b,c,d=map(int,m[-1].groups()); print((a+c)//2,(b+d)//2)
P
); [ -n "$b" ] && adb shell input tap $b && echo "toccato progetto Benvenuto ($b)" >> $ESITO; sleep 1
tap "Crea APK" fisso; shot 07-dialogo-apk 2
dump; grep -o 'Pacchetto: [^"]*' /tmp/u.xml >> $ESITO; grep -oE '(Fotocamera|Microfono|Posizione): (sì|no)' /tmp/u.xml | sort -u >> $ESITO
b=$(python3 - <<'P'
import re
x=open('/tmp/u.xml',encoding='utf-8').read()
m=[g for g in re.finditer(r'<node [^>]*?text="Crea APK"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',x)]
if m:
    a,b,c,d=map(int,m[-1].groups()); print((a+c)//2,(b+d)//2)
P
)
[ -n "$b" ] && adb shell input tap $b
finche su "App pronta" 20; shot 08-apk-pronto 1
dump; grep -o 'App pronta[^"]*\|Non è riuscito[^"]*' /tmp/u.xml >> $ESITO
tap "Chiudi" fisso
# l'app creata: si installa davvero, si apre e ha la sua icona tra le app del telefono
adb root >/dev/null 2>&1; sleep 4; adb wait-for-device
A=$(adb shell ls /data/data/$PKG/cache/apk/ | tr -d '\r' | grep '\.apk$' | head -1); adb pull "/data/data/$PKG/cache/apk/$A" /tmp/creata.apk >/dev/null 2>&1
N=$(unzip -Z1 /tmp/creata.apk | grep '^res/.*png$'); unzip -p /tmp/creata.apk "$N" > shots/c-08b-icona.png
echo "app creata: $A, icona $N, installazione: $(adb install -r /tmp/creata.apk 2>&1 | tail -1)" >> $ESITO
adb shell am force-stop com.google.android.apps.nexuslauncher; adb shell input keyevent 3; sleep 4
adb shell input swipe $((W/2)) $((H*85/100)) $((W/2)) $((H*20/100)) 300; shot 08c-tra-le-app 4
adb shell monkey -p com.massi.benvenuto -c android.intent.category.LAUNCHER 1 >/dev/null; shot 08d-app-creata 5
adb shell am force-stop $PKG; sleep 1
adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null
shot 09-riaperta 5

# ---------- fotocamera, microfono, posizione e file: progetto "Strumenti del telefono", prima in anteprima e poi come app vera ----------
esito(){ if finche su "$1" "${3:-8}" && dump && grep -q "$1" /tmp/u.xml; then echo "OK $2" >> $ESITO; else echo "NON FUNZIONA: $2" >> $ESITO; fi; }
consenti(){ for i in 1 2 3 4 5; do dump; b=$(trova "While using the app"); if [ -n "$b" ]; then adb shell input tap $b; echo "permesso dato" >> $ESITO; sleep 1; return 0; fi; sleep 1; done; echo "nessuna domanda di permesso" >> $ESITO; }
( while true; do adb emu geo fix 9.13 45.01 >/dev/null 2>&1; sleep 2; done ) & GPS=$!
adb shell settings put secure location_mode 3
echo "ciao Massi" > /tmp/prova-massi.txt; adb push /tmp/prova-massi.txt /sdcard/Download/ >/dev/null 2>&1
adb shell content call --method scan_volume --uri content://media --arg external_primary >/dev/null 2>&1
tap "Cambia progetto" fisso; tap "Nuovo progetto" fisso; sleep 1; tap "Nome del progetto" fisso; adb shell input text "Attrezzi"; sleep 1
tap "Strumenti del telefono" fisso; shot 10-nuovo 1; tap "OK" fisso; sleep 1
tap "Anteprima" fisso; sleep 4; tap "Accendi la fotocamera" fisso; sleep 2; shot 11-permesso 1; consenti
esito "Fotocamera accesa" "anteprima: fotocamera"; sleep 2; tap "Scatta" fisso; esito "Foto scattata" "anteprima: scatto"; shot 12-anteprima-foto 1
tap "Crea APK" fisso; sleep 1; shot 13-dialogo 1; dump; grep -oE '(Fotocamera|Microfono|Posizione): (sì|no)' /tmp/u.xml | sort -u >> $ESITO
b=$(python3 - <<'P'
import re
x=open('/tmp/u.xml',encoding='utf-8').read()
m=[g for g in re.finditer(r'<node [^>]*?text="Crea APK"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',x)]
if m:
    a,b,c,d=map(int,m[-1].groups()); print((a+c)//2,(b+d)//2)
P
); [ -n "$b" ] && adb shell input tap $b
finche su "App pronta" 20; tap "Chiudi" fisso
adb pull /data/data/$PKG/cache/apk/Attrezzi.apk /tmp/attrezzi.apk >/dev/null 2>&1; true
echo "Attrezzi: $(adb install -r /tmp/attrezzi.apk 2>&1 | tail -1)" >> $ESITO
for q in benvenuto attrezzi; do echo "permessi di $q: $(adb shell dumpsys package com.massi.$q | sed -n '/requested permissions/,/install permissions/p' | grep -oE '[a-zA-Z.]+\.[A-Z_]{4,}' | sort -u | tr '\n' ' ')" >> $ESITO; done
adb shell am force-stop $PKG   # libera la fotocamera
adb shell monkey -p com.massi.attrezzi -c android.intent.category.LAUNCHER 1 >/dev/null; sleep 5
tap "Accendi la fotocamera" fisso; sleep 1; consenti; esito "Fotocamera accesa" "app: fotocamera"; sleep 2; tap "Scatta" fisso; esito "Foto scattata" "app: scatto"; shot 14-app-foto 1
giu; giu; tap "Salva" fisso; sleep 1; shot 15-app-foto-salvata 1
tap "Voce" fisso; tap "Registra" fisso; sleep 1; consenti; sleep 4; shot 16-app-registra 0; tap "Ferma" fisso; esito "Registrazione pronta" "app: microfono"; tap "Salva" fisso; sleep 2; shot 17-app-voce 1
tap "Luogo" fisso; tap "Trova dove sono" fisso; sleep 1; shot 18-permesso-posizione 0; consenti; esito "Posizione trovata" "app: posizione" 12; shot 19-app-luogo 1
tap "File" fisso; tap "Scegli dei file" fisso; sleep 4; shot 20-scelta 0; tap "prova-massi.txt"; sleep 1; dump; b=$(trova "Open"); [ -z "$b" ] && b=$(trova "SELECT"); [ -n "$b" ] && ! grep -q "Scegli dei file" /tmp/u.xml && adb shell input tap $b
esito "ciao Massi" "app: file aperto"
dump; b=$(python3 - <<'P'
import re
m=re.search(r'<node [^>]*class="android.widget.EditText"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',open('/tmp/u.xml',encoding='utf-8').read())
if m: a,b,c,d=map(int,m.groups()); print((a+c)//2,(b+d)//2)
P
); adb shell input tap $b; sleep 1; adb shell input text "notadiprova"; tastiera_via; tap "Salva la nota"; esito "Nota salvata" "app: nota salvata"; shot 21-app-file 1
sleep 2; echo "file sul telefono:" >> $ESITO; adb shell 'find /sdcard/Pictures /sdcard/Download /sdcard/Movies -type f | xargs ls -la' >> $ESITO 2>&1
kill $GPS

# ---------- richieste vere all'agente: deve uscire un'app che funziona ----------
aperta_in_codice(){ adb shell am force-stop com.massi.attrezzi; adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null; sleep 6; }
chiedi_app(){ # nome del progetto, richiesta, foto
  tap "Cambia progetto" fisso; tap "Nuovo progetto" fisso; sleep 1; tap "Nome del progetto" fisso; adb shell input text "$1"; sleep 1; tap "OK" fisso; sleep 1
  tap "Agente" fisso; tap "Scrivi all'agente" fisso; sleep 1; for w in $2; do adb shell input text "$w%s"; done; sleep 1; tap "Invia" fisso; sleep 5
  finche via "Ferma l'agente" 150; tastiera_via; shot "$3-agente" 1
  dump; echo "--- $2" >> $ESITO; grep -oE 'text="[^"]{30,}"' /tmp/u.xml | tail -2 | cut -c1-900 >> $ESITO
  grep -q "Non sono riuscito" /tmp/u.xml && echo "NON FINITA: $1" >> $ESITO
  tap "Anteprima" fisso; shot "$3-anteprima" 5; grep -q "Toccami" /tmp/u.xml && echo "NON FUNZIONA: $1 è rimasta la pagina di esempio" >> $ESITO || echo "OK $1 creata" >> $ESITO; dump; grep -oE '(text|content-desc)="[^"]{2,}"' /tmp/u.xml | sort -u | head -30 | tr '\n' ' ' >> $ESITO; echo >> $ESITO; }
# tocca il primo elemento DENTRO l'anteprima che corrisponde (tipo di nodo, parole)
cerca(){ python3 - "$1" "$2" <<'P'
import re,sys,html
x=open('/tmp/u.xml',encoding='utf-8').read()
for n in re.finditer(r'<node [^>]*>',x):
    a=n.group(0); t=' '.join(html.unescape(v) for v in re.findall(r'(?:text|content-desc|hint)="([^"]*)"',a)); b=re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',a)
    if not b: continue
    p,q,r,s=map(int,b.groups()); c=re.search(r'class="([^"]*)"',a).group(1)
    if q>400 and s-q>10 and re.search(sys.argv[1],c) and re.search(sys.argv[2],t,re.I): print((p+r)//2,(q+s)//2); break
P
}
premi(){ for i in 1 2 3; do dump; b=$(cerca "$1" "$2"); if [ -n "$b" ]; then adb shell input tap $b; echo "toccato: $2 ($b)" >> $ESITO; sleep 1; return 0; fi; giu; done; echo "NON TROVATO: $2" >> $ESITO; return 1; }
aperta_in_codice
chiedi_app Scatti "Crea una app per scattare foto con la fotocamera e salvarle nella galleria" 22-foto
premi Button "fotocamera|avvia|accendi|apri|attiva|inizia"; sleep 3; dump; [ -n "$(trova "While using the app")" ] && consenti; shot 23-foto-accesa 3
premi Button "scatta|cattura|foto$|📸|📷"; sleep 3; shot 23b-scattata 1; giu; shot 23c-galleria 1
premi "Button|View" "salva|scarica"; sleep 2; echo "foto salvate dall'app dell'agente:" >> $ESITO; adb shell 'find /sdcard/Pictures /sdcard/Download -newer /sdcard/Download/prova-massi.txt -type f | grep -iE "jpg|png|webp"' >> $ESITO 2>&1
chiedi_app Spese "Crea una app per le spese di casa con importo, categoria, totale del mese, grafico per categoria e salvataggio" 24-spese
premi EditText "importo|€|euro|0[.,]00" && adb shell input text "12.50"; tastiera_via
# i campi rimasti vuoti (descrizione, note: l'agente li mette in ordine diverso ogni volta)
for z in 1 2 3; do dump; b=$(cerca EditText '^\s*$'); [ -z "$b" ] && break; adb shell input tap $b; sleep 1; adb shell input text "12.50"; echo "riempito campo vuoto ($b)" >> $ESITO; tastiera_via; sleep 1; done
premi "Spinner" "^[^0-9]*[a-z][^0-9]*$" && { sleep 1; dump; shot 24a-categoria 0; b=$(python3 - <<'P'
import re
x=open('/tmp/u.xml',encoding='utf-8').read(); v=re.findall(r'<node [^>]*class="android.widget.CheckedTextView"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',x)
if v: a,b,c,d=map(int,v[min(1,len(v)-1)]); print((a+c)//2,(b+d)//2)
P
); [ -n "$b" ] && adb shell input tap $b; sleep 1; }
premi Button "aggiungi|salva|registra"; sleep 1; adb shell input swipe $((W/2)) $((H*35/100)) $((W/2)) $((H*75/100)) 300; shot 24b-aggiunta 1; giu; shot 24c-grafico 1
tap "Ricarica" fisso; sleep 3; dump; grep -qE '12[.,]50' /tmp/u.xml && echo "OK spese: 12,50 resta dopo il ricarico" >> $ESITO || echo "NON FUNZIONA: spese dopo il ricarico" >> $ESITO; shot 24d-ricaricata 1
chiedi_app Diario "Crea un diario vocale: registro la voce, vedo la lista delle registrazioni con data e le riascolto" 25-voce
premi Button "registra|avvia|inizia|parla"; sleep 2; dump; [ -n "$(trova "While using the app")" ] && consenti; sleep 3; dump; [ -n "$(cerca Button "ferma|stop|termina")" ] || premi Button "registra|avvia|inizia"; sleep 4; shot 25a-registro 0
premi Button "ferma|stop|termina|registra"; sleep 3; shot 25b-elenco 1; tap "Ricarica" fisso; sleep 3; shot 25c-ricaricata 1
adb logcat -d -s Ponte >> $ESITO
adb logcat -d -s Codice >> $ESITO
adb logcat -d > shots/logcat-codice.txt   # tutto il registro: per capire perché a volte l'app si chiude dopo l'agente
if adb logcat -d | grep -q "FATAL EXCEPTION"; then echo "CRASH" >> $ESITO; adb logcat -d | grep -A40 "FATAL EXCEPTION" >> $ESITO; else echo "NESSUN CRASH" >> $ESITO; fi
adb shell pidof $PKG >> $ESITO || echo "APP NON IN ESECUZIONE" >> $ESITO
cat $ESITO
