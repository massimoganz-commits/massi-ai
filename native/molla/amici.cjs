// Prova di parole.js e amici.js (25/12): node amici.cjs <cartella foto>. Con CENTRALE=ws://... prova gli amici su quel centralino, senza variabile usa quelli veri. Serve la cartella testa/ (python3 native/testa/web.py)
const {chromium}=require('playwright'),http=require('http'),fs=require('fs'),path=require('path');const R=path.join(__dirname,'../..'),O=process.argv[2],C=process.env.CENTRALE;
const T={html:'text/html',js:'text/javascript',webp:'image/webp',json:'application/json',woff2:'font/woff2',png:'image/png',mp3:'audio/mpeg'};
const S=http.createServer((q,r)=>{const f=path.join(R,decodeURIComponent(q.url.split(/[?#]/)[0]).replace(/\/$/,'/index.html'));fs.readFile(f,(e,b)=>{r.writeHead(e?404:200,{'content-type':T[f.split('.').pop()]||'application/octet-stream'});r.end(b)})}).listen(0);
(async()=>{const b=await chromium.launch({args:['--use-gl=swiftshader','--enable-unsafe-swiftshader','--autoplay-policy=no-user-gesture-required']}),er=[],u='http://localhost:'+S.address().port,v={};let male=0;const ok=(n,x)=>{v[n]=x;if(!x)male++};
const apri=async(n,h='')=>{const p=await(await b.newContext({viewport:{width:412,height:915},hasTouch:true,isMobile:true})).newPage();p.on('pageerror',e=>{er.push(n+': '+e.message);console.log(n,e.message)});if(C)await p.addInitScript(c=>{window.CENTRALINI=[c]},C);await p.goto(`${u}/${n}/${h}`);await p.waitForTimeout(3000);await p.evaluate('chiudiFoglio();P.voce=false');return p};
const p=await apri('molla'),foto=async(q,n)=>q.screenshot({path:`${O}/${n}.png`});
ok('fraseMaiDueVolte',await p.evaluate(()=>{const k=[...new Set([...FRASI.fermo,...FRASI.noia,...FRASI.teatro,...adattaOra()])].length,l=Array.from({length:k},()=>pesca('noia')),m=Array.from({length:k*3},()=>pesca('noia'));return k>80&&new Set(l).size===k&&m.every((t,i)=>!i||t!==m[i-1])}));
v.quante=await p.evaluate(()=>new Set([...FRASI.fermo,...FRASI.noia,...FRASI.teatro,...adattaOra()]).size);
await p.evaluate("document.querySelector('[data-b=azioni]').click()");await p.waitForTimeout(500);
ok('menuIntero',await p.evaluate(()=>{const f=foglio.getBoundingClientRect();return foglio.scrollWidth<=foglio.clientWidth&&[...foglio.querySelectorAll('.gr button')].every(b=>b.getBoundingClientRect().right<=f.right-8&&b.scrollWidth<=b.clientWidth+1)}));await foto(p,'1menu');
await p.evaluate('chiudiFoglio();P.passeggia=false;ferma();cam=0;meta=null');await p.waitForTimeout(400);ok('registraVisibile',await p.evaluate(()=>{colonna(true);const r=$('#reg').getBoundingClientRect();return $('#reg').contains(document.elementFromPoint(r.x+r.width/2,r.y+r.height/2))}));await p.evaluate('colonna(false)');
const Y=await p.evaluate('oy+(YC+90)*s'),X=await p.evaluate('ox+176*s');await p.mouse.move(X-40,Y);
await p.evaluate("window.L=[];{const l=cuori.push.bind(cuori);cuori.push=c=>{L.push(c.e);return l(c)}}");
await p.mouse.down();for(let i=0;i<40;i++){await p.mouse.move(X-40+80*Math.abs((i%20)/10-1),Y+i);await p.waitForTimeout(35)}await foto(p,'2cuori');ok('cuoricini',await p.evaluate("L.filter(e=>/[❤💕💗]/u.test(e)).length>3"));await p.mouse.up();
await p.evaluate('L.length=0');await p.waitForTimeout(300);await p.evaluate("ferma();cam=0;meta=null");await p.touchscreen.tap(await p.evaluate('ox+176*s'),Y);await p.waitForTimeout(200);ok('panciaRide',await p.evaluate("L.some(e=>/[😂🤣]/u.test(e))"));
// amici: Massi a molla crea la stanza, Testa a molla entra dal link
const cod=await p.evaluate('Amici.nuovoCodice()');await p.evaluate(c=>{chiudiFoglio();return Amici.entra(c)},cod);const q=await apri('testa','#amici='+cod);
let c=false;for(let i=0;i<40&&!c;i++){await p.waitForTimeout(500);c=await p.evaluate('Amici.stanza.amici.length===1')&&await q.evaluate('Amici.stanza.amici.length===1')}ok('collegati',c);v.cuori=await p.evaluate("L.join()+ox");v.linee=await p.evaluate('Amici.stanza.su');
await q.waitForTimeout(3500);await p.evaluate("Amici.manda('frase','Ciao, sono io')");await q.waitForTimeout(1500);ok('fraseArriva',await q.evaluate("$('#frase').textContent.includes('dice: Ciao, sono io')"));
await q.waitForTimeout(3500);await q.evaluate("Amici.manda('fai','balla')");await p.waitForTimeout(3000);ok('ballaArriva',await p.evaluate('ballo>T'));
await p.evaluate("ferma();document.querySelector('[data-b=amici]').click()");await p.waitForTimeout(400);await foto(p,'6amici');await foto(q,'7testa');
const z=await apri('testa','#amici='+await p.evaluate('Amici.nuovoCodice()'));await z.waitForTimeout(3000);ok('altraStanzaSeparata',await z.evaluate('Amici.stanza.amici.length===0')&&await p.evaluate('Amici.stanza.amici.length===1'));
ok('ricordiSeparati',await q.evaluate("!localStorage.getItem('molla')"));
console.log(JSON.stringify(v),'errori:',er);await b.close();S.close();process.exit(male||er.length?1:0)})()
