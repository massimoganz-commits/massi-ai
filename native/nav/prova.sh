#!/usr/bin/env bash
# 20/12 sera: categorie (Bar, Alimentari devono trovare posti), OpenTopo, menu, impostazioni, icona di guida, segnalazioni
# Prova automatica sul telefono virtuale: installa, apre, tocca i tasti, fa le foto dello schermo.
set -u
mkdir -p shots
ESITO=shots/esito.txt; : > $ESITO
PKG=com.massi.nav
adb install -r out/Nav.apk >> $ESITO 2>&1
# 20/12: "Pixel Launcher isn't responding" copriva lo schermo a ogni passo: spengo il launcher del telefono virtuale (non serve alla prova)
adb shell pm disable-user --user 0 com.google.android.apps.nexuslauncher >/dev/null 2>&1 || true
adb shell settings put global anr_show_background 0 >/dev/null 2>&1 || true
for p in ACCESS_FINE_LOCATION ACCESS_COARSE_LOCATION POST_NOTIFICATIONS; do adb shell pm grant $PKG android.permission.$p; done
read W H < <(adb shell wm size | grep -o '[0-9]*x[0-9]*' | tail -1 | tr x ' ')
echo "schermo ${W}x${H}" >> $ESITO
gps(){ adb emu geo fix "$1" "$2" >/dev/null 2>&1 || true; }
gps 9.1230 45.0120
adb logcat -c
shot(){ sleep "${2:-2}"; adb exec-out screencap -p > "shots/$1.png"; echo "foto $1" >> $ESITO; }
dump(){ adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb pull /sdcard/u.xml /tmp/u.xml >/dev/null 2>&1
  # "… isn't responding" del telefono virtuale: premo Wait e rileggo (LEZIONI, prove n. 8)
  if grep -q "isn't responding" /tmp/u.xml; then w=$(python3 -c "
import re;x=open('/tmp/u.xml',encoding='utf-8').read();m=re.search(r'text=\"Wait\"[^>]*bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]',x)
print((int(m[1])+int(m[3]))//2,(int(m[2])+int(m[4]))//2) if m else None"); [ -n "$w" ] && [ "$w" != None ] && adb shell input tap $w && echo "premuto Wait (non risponde)" >> $ESITO; sleep 1
    adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb pull /sdcard/u.xml /tmp/u.xml >/dev/null 2>&1; fi; }
trova(){ python3 - "$1" <<'P'
import re,sys
t=sys.argv[1];x=open('/tmp/u.xml',encoding='utf-8').read()
ns=[]
for n in re.finditer(r'<node ([^>]*)>',x):
    a=n.group(1); b=re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',a)
    if not b: continue
    for k in ('text','content-desc'):
        m=re.search(k+r'="([^"]*)"',a)
        if m and m.group(1).strip(): ns.append((m.group(1).strip(),b))
hit=[b for v,b in ns if v==t] or [b for v,b in ns if t in v]
if hit:
    a,b,c,d=map(int,hit[0].groups());print((a+c)//2,(b+d)//2)
P
}
# scorre in basso dal bordo sinistro (fuori dalla mappa)
giu(){ adb shell input swipe 12 $((H*70/100)) 12 $((H*25/100)) 350; sleep 1; }
su(){ adb shell input swipe 12 $((H*25/100)) 12 $((H*75/100)) 300; sleep 1; }
tap(){ for i in 1 2 3 4 5 6 7 8; do dump; b=$(trova "$1"); if [ -n "$b" ]; then adb shell input tap $b; echo "toccato: $1 ($b)" >> $ESITO; return 0; fi; [ "${2:-}" = fisso ] && break; giu; done; echo "NON TROVATO: $1" >> $ESITO; return 1; }
premi(){ for i in 1 2 3 4 5 6; do dump; b=$(trova "$1"); if [ -n "$b" ]; then adb shell input swipe $b $b 1200; echo "premuto a lungo: $1" >> $ESITO; return 0; fi; giu; done; echo "NON TROVATO: $1" >> $ESITO; }
adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null
sleep 4; dump; b=$(trova "Consenti"); [ -n "$b" ] && adb shell input tap $b
gps 9.1253 45.0128; sleep 2; gps 9.1254 45.0129
shot 01-mappa 8
# aspetta nel log la riga "overpass <cat>: N posti" o "riserva ... N posti" (max 70 s)
# 20/12: Rete.vicino scrive "posti <cat>: N posti in X ms" (gara Photon + Nominatim + Overpass, max ~16 s) o "N dalla cache"
posti(){ for i in $(seq 1 35); do l=$(adb logcat -d | grep -E "posti $1: [0-9]+ posti in [0-9]+ ms|posti $1: [0-9]+ dalla cache" | tail -1); [ -n "$l" ] && { echo "$l"; return; }; sleep 2; done; echo "NESSUNA RISPOSTA"; }
echo "--- 24/12: schermata nuova e ricerca con i civici" >> $ESITO
shot 01b-casa 6
cercav(){ # testo, pezzo di nome che deve uscire per primo
  adb logcat -c; tap "Cerca un posto" fisso; sleep 1; dump; b=$(trova "Indirizzo o nome del posto"); [ -n "$b" ] && adb shell input tap $b
  adb shell input text "$1"; [ -n "${3:-}" ] && shot "02-$3-suggerimenti" 5; adb shell input keyevent 66
  for i in $(seq 1 15); do l=$(adb logcat -d | grep "cerca finita" | tail -1); [ -n "$l" ] && break; sleep 2; done
  adb logcat -d | grep -E " Nav *: cerca" | tail -8 >> $ESITO
  if echo "$l" | grep -qi "$2"; then echo "RICERCA $1: OK" >> $ESITO; else echo "RICERCA $1: ERRORE" >> $ESITO; fi
  shot "02-${3:-altro}" 2; }
gps 9.0120 44.9895; sleep 3
cercav "corso%srepubblica%s2%sVoghera" "primo «Viale[^»]*Repubblica, 2» (27058 Voghera" corso
tap "Indietro" fisso; sleep 1
cercav "viale%sdella%srepubblica%s2%sVoghera" "primo «Viale[^»]*Repubblica, 2» (27058 Voghera" viale
dump; b=$(python3 - <<'P2'
import re
x=open('/tmp/u.xml',encoding='utf-8').read()
m=[g for g in re.finditer(r'text="([^"]*Repubblica[^"]*)"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',x) if int(g.group(3))>400]
if m: a,b,c,d=map(int,m[0].groups()[1:]); print((a+c)//2,(b+d)//2)
P2
); [ -n "$b" ] && adb shell input tap $b
shot 02c-scheda-posto 6
adb shell input keyevent KEYCODE_BACK; sleep 1; dump; grep -q "Togli i" /tmp/u.xml && echo "INDIETRO: chiude la scheda" >> $ESITO; b=$(trova "Togli i"); [ -n "$b" ] && adb shell input tap $b; sleep 1
cercav "via%s4%snovembre%s15%sCasteggio" "Casteggio.*civico 15 su 15" novembre
tap "Indietro" fisso; sleep 1
cercav "stazione%sVoghera" "primo «\(Stazione\|Voghera»\)" stazione
tap "Indietro" fisso; sleep 1
tap "Che tempo fa" fisso; shot 02d-meteo 5; adb shell input keyevent KEYCODE_BACK; sleep 1
tap "Imposta Casa" fisso; sleep 1; dump; b=$(trova "Indirizzo o nome del posto"); [ -n "$b" ] && adb shell input tap $b; adb shell input text "piazza%sduomo%sVoghera"; adb shell input keyevent 66; sleep 12
dump; b=$(python3 - <<'P2'
import re
x=open('/tmp/u.xml',encoding='utf-8').read()
m=[g for g in re.finditer(r'text="([^"]*Duomo[^"]*)"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',x) if int(g.group(3))>400]
if m: a,b,c,d=map(int,m[0].groups()[1:]); print((a+c)//2,(b+d)//2)
P2
); [ -n "$b" ] && adb shell input tap $b; sleep 3; tap "Chiudi" fisso; sleep 1; shot 02e-casa-impostata 1
dump; grep -q "Portami a Casa" /tmp/u.xml && echo "CASA: impostata" >> $ESITO || echo "CASA: ERRORE" >> $ESITO
gps 9.1254 45.0129; sleep 4
tap "La mia posizione" fisso; sleep 2
echo "--- 20/12: le categorie devono trovare posti" >> $ESITO
for c in "Farmacie" "Bar" "Alimentari"; do
  tap "$c" fisso
  r=$(posti "$c"); n=$(echo "$r" | grep -o '[0-9]* posti' | grep -o '[0-9]*')
  if [ -n "$n" ] && [ "$n" -gt 0 ]; then echo "CATEGORIA $c: OK $n posti ($r)" >> $ESITO; else echo "CATEGORIA $c: ERRORE ($r)" >> $ESITO; fi
  adb logcat -d | grep -E "posti $c:|overpass|nominatim|photon" | tail -8 >> $ESITO
  shot "03-$c" 3
  dump; b=$(trova "Togli i"); [ -z "$b" ] && b=$(trova "Togli il"); [ -n "$b" ] && adb shell input tap $b; sleep 1
done
echo "--- 20/12: categorie nuove (si scorre la fila con la freccia ›)" >> $ESITO
for c in "Benzina" "Ricarica auto" "Comune" "Polizia" "Carabinieri" "Vigili del fuoco" "Officine" "Gommisti" "Parrucchieri"; do
  ok=""; for i in 1 2 3 4 5 6 7 8; do dump; b=$(trova "$c"); [ -n "$b" ] && { adb shell input tap $b; ok=1; echo "toccato: $c" >> $ESITO; break; }; f=$(trova "Altre categorie"); [ -z "$f" ] && break; adb shell input tap $f; sleep 1; done
  [ -z "$ok" ] && { echo "CATEGORIA $c: ERRORE (pulsante non trovato)" >> $ESITO; continue; }
  r=$(posti "$c"); n=$(echo "$r" | grep -o '[0-9]* posti' | grep -o '[0-9]*')
  if [ -n "$n" ] && [ "$n" -gt 0 ]; then echo "CATEGORIA $c: OK $n posti ($r)" >> $ESITO; else echo "CATEGORIA $c: ERRORE ($r)" >> $ESITO; fi
  adb logcat -d | grep -E "posti $c:" | tail -4 >> $ESITO
  shot "03b-$c" 3
  dump; b=$(trova "Togli i"); [ -z "$b" ] && b=$(trova "Togli il"); [ -n "$b" ] && adb shell input tap $b; sleep 1
done
echo "--- menu laterale e impostazioni" >> $ESITO
tap "Menu" fisso; shot 04-menu 2
tap "Impostazioni"; shot 05-impostazioni 2
tap "Chiaro" fisso; shot 06-tema-chiaro 2
# nei pannelli il bordo sinistro non scorre (margine): scorro dal centro
for i in 1 2 3; do adb shell input swipe $((W/2)) $((H*75/100)) $((W/2)) $((H*25/100)) 400; sleep 1; done
tap "Gatto" fisso; shot 07-icone 2
tap "Indietro" fisso; shot 08-mappa-chiara 3
echo "--- segnalazioni" >> $ESITO
tap "Segnala" fisso; shot 09-segnala 2
tap "Segnala Lavori" fisso; sleep 6
adb logcat -d | grep -E "segnalazion" | tail -4 >> $ESITO
shot 10-segnalato 1
tap "Menu" fisso; sleep 1; tap "Segnalazioni"; shot 11-lista-segnalazioni 4
tap "Indietro" fisso; sleep 1
echo "--- 24/12: foto del punto e foto nella segnalazione" >> $ESITO
scatta(){ # passa le schermate iniziali della fotocamera, scatta e conferma
  for i in $(seq 1 14); do sleep 2; dump; adb shell dumpsys window 2>/dev/null | grep mCurrentFocus | grep -q "$PKG" && [ $i -gt 2 ] && return 0
    ok=""; for k in "Done" "NEXT" "Next" "While using the app" "Only this time" "Got it" "Deny" "Don" "Shutter"; do b=$(trova "$k"); [ -n "$b" ] && { adb shell input tap $b; echo "fotocamera: $k" >> $ESITO; ok=1; break; }; done
    [ -z "$ok" ] && adb shell input keyevent 27; done; echo "FOTOCAMERA: ERRORE, non torna" >> $ESITO; adb exec-out screencap -p > shots/37x-fotocamera.png; adb shell input keyevent KEYCODE_BACK; }
adb logcat -c; tap "Scatta una foto" fisso; shot 37a-fotocamera 5; scatta; shot 37-foto-scattata 6
adb logcat -d | grep -E "Nav *: foto" | tail -4 >> $ESITO
dump; grep -q "Manda la foto" /tmp/u.xml && adb logcat -d | grep -q "foto salvata" && echo "FOTO: OK" >> $ESITO || echo "FOTO: ERRORE" >> $ESITO
tap "Manda la foto" fisso; shot 38-manda-foto 4; adb shell input keyevent KEYCODE_BACK; sleep 2
tap "Chiudi" fisso; shot 39-foto-su-mappa 3
adb logcat -c; tap "Segnala" fisso; sleep 1; tap "Scatta anche la foto" fisso; shot 40-segnala-con-foto 1; tap "Segnala Traffico" fisso; scatta; sleep 5
adb logcat -d | grep -E "Nav *: foto" | tail -4 >> $ESITO
adb logcat -d | grep "foto salvata" | grep -q "coda" && echo "FOTO SEGNALAZIONE: OK" >> $ESITO || echo "FOTO SEGNALAZIONE: ERRORE" >> $ESITO
shot 41-foto-segnalazione 1; tap "Chiudi" fisso; sleep 1
tap "Menu" fisso; sleep 1; tap "Segnalazioni"; shot 42-lista-con-foto 4; tap "Indietro" fisso; sleep 1
tap "Menu" fisso; sleep 1; tap "Le mie foto"; shot 43-le-mie-foto 3; tap "Indietro" fisso; sleep 1
tap "La mia posizione" fisso; sleep 1
echo "--- guida con l'icona del gatto" >> $ESITO
tap "Cerca un posto" fisso; sleep 1
dump; b=$(trova "Indirizzo o nome del posto"); [ -n "$b" ] && adb shell input tap $b
adb shell input text "Piazza%sCavour%sCasteggio"; adb shell input keyevent 66; shot 12-cerca-indirizzo 10
dump; b=$(python3 - <<'P2'
import re
x=open('/tmp/u.xml',encoding='utf-8').read()
m=[g for g in re.finditer(r'text="([^"]*Cavour[^"]*)"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',x)]
m=[g for g in m if int(g.group(3))>400]
if m: a,b,c,d=map(int,m[0].groups()[1:]); print((a+c)//2,(b+d)//2)
P2
); [ -n "$b" ] && adb shell input tap $b && echo "toccato risultato ($b)" >> $ESITO
shot 13-posto 4
tap "Portami qui" fisso; shot 14-percorso 12
tap "Avvia la navigazione" fisso; sleep 3
# cammino verso est e poi verso nord: il gatto deve girarsi
for i in 1 2 3 4 5; do gps 9.12$((54+i)) 45.0129; sleep 2; done
shot 15-guida-est 1
for i in 1 2 3 4; do gps 9.1259 45.01$((29+i)); sleep 2; done
shot 16-guida-nord 1
dump; grep -o 'content-desc="Velocità"' /tmp/u.xml | head -1 >> $ESITO
tap "Fine navigazione" fisso; sleep 2
echo "--- 20/12: DEMO del percorso (si muove da sola, senza GPS)" >> $ESITO
gps 9.1230 45.0120; sleep 2
tap "Cerca un posto" fisso; sleep 1
dump; b=$(trova "Indirizzo o nome del posto"); [ -n "$b" ] && adb shell input tap $b
adb shell input text "Piazza%sCavour%sCasteggio"; adb shell input keyevent 66; shot 23-cerca-demo 10; adb shell input keyevent 111
dump; b=$(python3 - <<'P2'
import re
x=open('/tmp/u.xml',encoding='utf-8').read()
m=[g for g in re.finditer(r'text="([^"]*Cavour[^"]*)"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',x)]
m=[g for g in m if int(g.group(3))>400]
if m: a,b,c,d=map(int,m[0].groups()[1:]); print((a+c)//2,(b+d)//2)
P2
); [ -n "$b" ] && adb shell input tap $b && echo "toccato risultato ($b)" >> $ESITO
shot 24-posto-demo 4
tap "Portami qui" fisso; shot 25-percorso-demo 12
dump; grep -q 'Avvia una demo del percorso' /tmp/u.xml && echo "TASTO DEMO: presente" >> $ESITO || echo "TASTO DEMO: NON presente" >> $ESITO
adb logcat -c
tap "Avvia una demo del percorso" fisso; shot 26-demo-partita 6
shot 27-demo-dopo 12
n=$(adb logcat -d | grep -c "guida: passo"); echo "DEMO: $n aggiornamenti di guida in 18 s" >> $ESITO
adb logcat -d | grep "guida: passo" | sed -n '1p;$p' >> $ESITO
tap "Mappa che gira con te" fisso; shot 30-gira 3; tap "Tutte le svolte" fisso; shot 31-svolte 2; tap "Indietro" fisso; sleep 1
tap "Fine navigazione" fisso; sleep 2
echo "--- 24/12: strade alternative, tappe, autostrada, notte, misura, parcheggio" >> $ESITO
gps 9.1230 45.0120; sleep 2
cercav "castello%sVoghera" "Voghera" castello
dump; b=$(python3 - <<'P2'
import re
x=open('/tmp/u.xml',encoding='utf-8').read()
m=[g for g in re.finditer(r'text="([^"]*Castello[^"]*)"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',x) if int(g.group(3))>400]
if m: a,b,c,d=map(int,m[0].groups()[1:]); print((a+c)//2,(b+d)//2)
P2
); [ -n "$b" ] && adb shell input tap $b; sleep 2
tap "Portami qui" fisso; sleep 6; tap "Auto" fisso; shot 32-alternative 8
adb logcat -d | grep "percorsi:" | tail -1 >> $ESITO
tap "Aggiungi una tappa" fisso; sleep 1; dump; b=$(trova "Indirizzo o nome del posto"); [ -n "$b" ] && adb shell input tap $b; adb shell input text "Montebello%sdella%sBattaglia"; adb shell input keyevent 66; sleep 12
dump; b=$(python3 - <<'P2'
import re
x=open('/tmp/u.xml',encoding='utf-8').read()
m=[g for g in re.finditer(r'text="(Montebello[^"]*)"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',x) if int(g.group(3))>400]
if m: a,b,c,d=map(int,m[0].groups()[1:]); print((a+c)//2,(b+d)//2)
P2
); [ -n "$b" ] && adb shell input tap $b; shot 33-tappa 9
adb logcat -d | grep "percorsi:" | tail -1 >> $ESITO; adb logcat -d | grep -q "percorsi: [0-9]* strade, 1 tappe" && echo "TAPPA: OK" >> $ESITO || echo "TAPPA: ERRORE" >> $ESITO
tap "Avvia una demo del percorso" fisso; shot 34-guida-auto 12; adb logcat -d | grep "limite:" | tail -2 >> $ESITO; tap "Fine navigazione" fisso; sleep 1
tap "Menu" fisso; sleep 1; tap "Ricorda il parcheggio" fisso; sleep 2; dump; grep -q "Torna al parcheggio" /tmp/u.xml && echo "PARCHEGGIO: OK" >> $ESITO || echo "PARCHEGGIO: ERRORE" >> $ESITO
tap "Menu" fisso; sleep 1; tap "Misura una distanza" fisso; sleep 1; adb shell input tap $((W/3)) $((H*45/100)); sleep 1; adb shell input tap $((W/2)) $((H*55/100)); shot 35-misura 2; tap "Fine misura" fisso; sleep 1
tap "Cambia mappa" fisso; tap "Cambia mappa" fisso; tap "Cambia mappa" fisso; shot 36-notte 8; tap "Cambia mappa" fisso; sleep 1
tap "La mia posizione" fisso; sleep 1
echo "--- preferiti: salva la mia posizione, manda la posizione" >> $ESITO
tap "Menu" fisso; sleep 1; tap "Salva la mia posizione" fisso; shot 17-salva-posizione 2
tap "Salva" fisso; sleep 1
tap "Menu" fisso; sleep 1; tap "Manda la mia posizione" fisso; shot 18-manda-posizione 3
dump; if grep -q "Sharing text\|Condivisione\|Sono qui" /tmp/u.xml; then echo "CONDIVISIONE: finestra aperta" >> $ESITO; adb shell input keyevent KEYCODE_BACK; sleep 2; else echo "CONDIVISIONE: finestra NON vista" >> $ESITO; fi
echo "--- registrazione percorso" >> $ESITO
tap "Registra il percorso" fisso; sleep 2
for i in 1 2 3 4 5 6; do gps 9.12$((53+i)) 45.01$((28+i)); sleep 2; done
shot 19-registra 2
tap "Metti in pausa la registrazione" fisso; sleep 1
for i in 1 2 3; do gps 9.12$((60+i)) 45.0135; sleep 2; done
shot 19b-pausa 1
dump; grep -o 'text="In pausa: non registro"' /tmp/u.xml | head -1 >> $ESITO
tap "Riprendi la registrazione" fisso; sleep 1; gps 9.1264 45.0136; sleep 2
tap "Ferma la registrazione" fisso; shot 20-salvato 4
tap "Menu" fisso; sleep 1; dump; grep -q 'text="1 percorsi"' /tmp/u.xml && echo "REGISTRAZIONE: percorso salvato" >> $ESITO || echo "REGISTRAZIONE: ERRORE" >> $ESITO; adb shell input keyevent KEYCODE_BACK; sleep 1
echo "--- radio" >> $ESITO
tap "Radio" fisso; shot 20b-radio 8
dump; echo "radio in lista: $(grep -o 'alle preferite' /tmp/u.xml | wc -l)" >> $ESITO
tap "Indietro" fisso; sleep 1
echo "--- youtube" >> $ESITO
tap "YouTube" fisso; sleep 2
adb shell input text "bocelli"; adb shell input keyevent 66; shot 20c-youtube 10
adb logcat -d | grep -E "youtube" | tail -2 >> $ESITO
tap "Indietro" fisso; sleep 1
echo "--- 20/12: zoom extra (oltre il massimo)" >> $ESITO
for i in $(seq 1 12); do tap "Ingrandisci" fisso; sleep 0.5; done
shot 28-zoom-extra 5
adb logcat -d | grep "zoom extra" | tail -1 >> $ESITO
for i in 1 2 3 4 5; do tap "Rimpicciolisci" fisso; sleep 0.5; done
shot 29-zoom-tolto 4
echo "--- OpenTopo (zoom 18 prima: deve fermarsi a 17 e mostrare la mappa)" >> $ESITO
tap "Ingrandisci" fisso; tap "Ingrandisci" fisso; sleep 1
tap "Menu" fisso; sleep 1; tap "Tipo di mappa"; sleep 1
tap "Sentieri e rilievi" fisso; shot 21-topo 15
adb logcat -d | grep -E "opentopo" | tail -2 >> $ESITO
tap "Menu" fisso; sleep 1; tap "Impostazioni"; sleep 1; tap "Scuro" fisso; tap "Indietro" fisso; shot 22-topo-scuro 4
adb logcat -d | grep -E " Nav *:" | tail -60 >> $ESITO
adb logcat -b crash -d >> $ESITO
if adb logcat -d | grep -A2 "FATAL EXCEPTION" | grep -q "$PKG"; then echo "CRASH" >> $ESITO; adb logcat -d | grep -A40 "FATAL EXCEPTION" >> $ESITO; else echo "NESSUN CRASH" >> $ESITO; fi
adb shell pidof $PKG >> $ESITO || echo "APP NON IN ESECUZIONE" >> $ESITO
cat $ESITO
