#!/usr/bin/env bash
# Prova automatica di Miao sul telefono virtuale (24/12: pagina di massi-ai/miao dentro l'APK, con giochi e diario a voce).
set -u
mkdir -p shots
ESITO=shots/esito-miao.txt; : > $ESITO
PKG=com.massi.miao
adb install -r out/Miao.apk >> $ESITO 2>&1
adb shell pm disable-user --user 0 com.google.android.apps.nexuslauncher >/dev/null 2>&1 || true; adb shell settings put global anr_show_background 0 >/dev/null 2>&1 || true
for p in POST_NOTIFICATIONS RECORD_AUDIO; do adb shell pm grant $PKG android.permission.$p; done
read W H < <(adb shell wm size | grep -o '[0-9]*x[0-9]*' | tail -1 | tr x ' ')
adb logcat -c
shot(){ sleep "${2:-2}"; adb exec-out screencap -p > "shots/m-$1.png"; echo "foto $1" >> $ESITO; }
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
tap(){ for i in 1 2 3 4; do dump; b=$(trova "$1"); if [ -n "$b" ]; then adb shell input tap $b; echo "toccato: $1 ($b)" >> $ESITO; return 0; fi; [ "${2:-}" = fisso ] && break; giu; done; echo "NON TROVATO: $1" >> $ESITO; return 1; }
cerca(){ dump; grep -q "$1" /tmp/u.xml && echo "OK: $2" >> $ESITO || echo "ERRORE: $2" >> $ESITO; }
# dati della versione di prima: devono restare dopo l'aggiornamento
adb root >/dev/null 2>&1; sleep 3; adb wait-for-device
U=$(adb shell stat -c %u /data/data/$PKG | tr -d '\r'); T=$(( $(date +%s) * 1000 - 7200000 ))
echo "{\"gatti\":[\"Pandoro\",\"Ultimo\",\"Briciola\"],\"sel\":\"Briciola\",\"diario\":[{\"g\":\"Briciola\",\"k\":\"a\",\"e\":\"X\",\"t\":\"Cerco attenzione\",\"f\":\"Frase vecchia da tenere\",\"ts\":$T}],\"schede\":{\"Briciola\":{\"peso\":\"3,3\",\"ultLet\":$T}},\"migrato\":true,\"avvisi\":true}" > /tmp/miao.json
adb shell mkdir -p /data/data/$PKG/files; adb push /tmp/miao.json /data/data/$PKG/files/miao.json >/dev/null 2>&1; adb shell chown -R $U:$U /data/data/$PKG/files; adb shell restorecon -R /data/data/$PKG/files
adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null
shot 00-avvio 8
# la pagina si anima di continuo e uiautomator non la legge: si guida con gli strumenti di Chrome (WebView)
pip install -q --break-system-packages websocket-client >/dev/null 2>&1 || pip install -q websocket-client >/dev/null 2>&1
python3 - >> $ESITO 2>&1 <<'P'
import json,subprocess as sp,time,urllib.request,websocket
def sh(*a): return sp.run(['adb','shell',*a],capture_output=True,text=True).stdout.strip()
n=0
def entra():
    global ws
    pid=sh('pidof','com.massi.miao'); sp.run(['adb','forward','tcp:9333','localabstract:webview_devtools_remote_'+pid])
    for _ in range(20):
        try: u=[x for x in json.load(urllib.request.urlopen('http://localhost:9333/json')) if x['type']=='page'][0]['webSocketDebuggerUrl']; break
        except Exception: time.sleep(1)
    ws=websocket.create_connection(u,suppress_origin=True,timeout=40)
def js(e):
    for g in range(4):
        try: return js0(e)
        except Exception as x: print('   mi ricollego:',str(x)[:60]); time.sleep(3); entra()
    return ''
def js0(e):
    global n; n+=1; ws.send(json.dumps({'id':n,'method':'Runtime.evaluate','params':{'expression':e,'awaitPromise':True,'returnByValue':True,'userGesture':True}}))
    while True:
        r=json.loads(ws.recv())
        if r.get('id')==n: return r['result'].get('result',{}).get('value',r['result'].get('exceptionDetails',{}).get('exception',{}).get('description'))
def ok(c,t,x=''): print(('OK: ' if c else 'ERRORE: ')+t,x)
def foto(f,s=1): time.sleep(s); open('shots/m-'+f+'.png','wb').write(sp.run(['adb','exec-out','screencap','-p'],capture_output=True).stdout)
time.sleep(6); entra(); foto('00-avvio',3)
ok(js("S.gatti.join()")=='Pandoro,Ultimo,Briciola','gatti della versione di prima'); ok(js("S.schede.Briciola.peso")=='3,3','scheda di prima'); ok('Frase vecchia' in js("document.querySelector('#diario').textContent"),'frasi di prima'); ok('2 ore fa' in js("document.querySelector('#sLet').textContent"),'lettiera di prima')
ok(js("location.href").startswith('https://massimoganz-commits.github.io/massi-ai/miao/'),'indirizzo giusto'); ok(js("[...document.images].filter(i=>i.getAttribute('src')).every(i=>!i.complete||i.naturalWidth>0)"),'foto tutte presenti')
js("document.querySelectorAll('.av')[0].click()"); js("document.querySelector('#dvBtn').click()"); time.sleep(4); ok('Ti ascolto' in js("document.querySelector('#dvStato').textContent"),'il microfono registra'); foto('02-registra'); js("document.querySelector('#dvBtn').click()"); time.sleep(5); print('   dopo la registrazione:',js("document.querySelector('#dvStato').textContent"))
print('   trascrizione del telefono:',js("(async()=>{const t=Date.now();const x=await new Promise(k=>{window.miaoTesto=v=>k('['+v+']');Nativo.trascrivi(btoa('\\0'.repeat(32000)));setTimeout(()=>k('muta'),32000)});return x+' in '+(Date.now()-t)+' ms'})()"))
js("document.querySelector('#sGiochi').scrollIntoView()"); foto('04-giochi')
no=[]
for g in js("Giochi.tutti.map(g=>g.id)"):
    js("Giochi.apri('%s')"%g); time.sleep(.7)
    if g in('laser','torre','memory','salta','topo'): foto('g-'+g,1.2)
    if not js("!!document.querySelector('#gioco')"): no.append(g+' non si apre')
    js("document.querySelector('#g-via').click()"); time.sleep(.35)
    if js("!!document.querySelector('#gioco')"): no.append(g+' non si chiude')
ok(not no,'tutti i giochi si aprono e si chiudono con la X',no)
js("Giochi.apri('laser')"); time.sleep(1); sh('input','keyevent','KEYCODE_BACK'); time.sleep(1.5); ok(sh('pidof','com.massi.miao') and not js("!!document.querySelector('#gioco')"),'indietro chiude il gioco e resta in Miao')
js("document.querySelector('#qPap').click()"); time.sleep(1); ok('ultPap' in sh('cat','/data/data/com.massi.miao/files/miao.json'),'dati copiati per gli avvisi')
js("SK('Pandoro').pulci=new Date(Date.now()+864e5).toISOString().slice(0,10);save();gatti()"); js("document.querySelector('#scheda').scrollIntoView()"); foto('09-scheda'); ok('Antipulci' in js("document.querySelector('#avv').textContent"),'avviso antipulci')
js("document.querySelector('#dz').scrollIntoView()"); foto('11-guida'); ok(js("document.querySelectorAll('#dz div').length")==40,'40 segnali',js("document.querySelectorAll('#dz div').length"))
sh('am','broadcast','-a','CONTROLLA','-n','com.massi.miao/.AvvisiReceiver'); time.sleep(2); ok('antipulci' in sh('dumpsys','notification','--noredact'),'notifica antipulci')
sh('svc','wifi','disable'); sh('svc','data','disable'); sh('am','force-stop','com.massi.miao'); sh('monkey','-p','com.massi.miao','-c','android.intent.category.LAUNCHER','1'); time.sleep(5); entra(); ok(js("Giochi.tutti.length")==47 and js("S.schede.Pandoro.ultPap>0"),'senza internet si apre e ricorda tutto'); foto('12-senza-internet')
P
adb logcat -d | grep -E " Miao *:" | tail -20 >> $ESITO
if adb logcat -d | grep -A2 "FATAL EXCEPTION" | grep -q "$PKG"; then echo "CRASH" >> $ESITO; adb logcat -d | grep -A40 "FATAL EXCEPTION" >> $ESITO; else echo "NESSUN CRASH" >> $ESITO; fi
adb shell pidof $PKG >> $ESITO || echo "APP NON IN ESECUZIONE" >> $ESITO
cat $ESITO
