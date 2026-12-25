// Prova delle stanze (25/12): node stanze.cjs <cartella foto> con CENTRALE=ws://... Tre pupazzi: chi c'è, tutti, privato, gesti a uno solo, più stanze. SORAYA=<cartella pagina> per provare anche lei.
const {chromium}=require('playwright'),http=require('http'),fs=require('fs'),path=require('path');const M=path.join(__dirname,'../../molla'),O=process.argv[2],C=process.env.CENTRALE;
const T={html:'text/html',js:'text/javascript',webp:'image/webp',json:'application/json',woff2:'font/woff2'};
const srv=Q=>'http://localhost:'+http.createServer((q,r)=>{const f=path.join(Q,q.url.split('?')[0].replace(/\/$/,'/index.html'));fs.readFile(f,(e,b)=>{r.writeHead(e?404:200,{'content-type':T[f.split('.').pop()]||'application/octet-stream'});r.end(b)})}).listen(0).address().port+'/';
(async()=>{const b=await chromium.launch({args:['--use-gl=swiftshader','--enable-unsafe-swiftshader','--autoplay-policy=no-user-gesture-required']}),er=[],v={};
const ap=async(Q,n,h='')=>{const p=await(await b.newContext({viewport:{width:360,height:780},hasTouch:true,isMobile:true})).newPage();p.on('pageerror',e=>er.push(n+': '+e.message));if(C)await p.addInitScript(c=>{window.CENTRALINI=[c]},C);await p.goto(srv(Q)+h);await p.waitForTimeout(2500);await p.evaluate(n=>{chiudiFoglio();P.passeggia=P.chiacchiera=P.voce=false;P.nomeA=n;window.FF=[];const f=fai;fai=k=>{FF.push(k);f(k)};window.DD=[];const d=di;di=t=>{DD.push(t);d(t)};Amici.manda('ciao')},n);return p};
const a=await ap(M,'Massi');await a.evaluate("Amici.entra('AAAABBBBCCCC','Famiglia')");const s=await ap(process.env.SORAYA||M,'Soraya','#amici=AAAABBBBCCCC&stanza=Famiglia'),g=await ap(M,'Gina','#amici=AAAABBBBCCCC');
await a.waitForTimeout(9000);const chat=p=>p.evaluate('Amici.stanza.chat.map(m=>(m.priv?"P|":"T|")+m.chi+"|"+m.x)'),apri=p=>p.evaluate("ferma();document.querySelector('[data-b=amici]').click()");
v.chi=await a.evaluate('Object.values(Amici.stanza.chi).sort().join()')==='Gina,Soraya';v.nomeStanza=await s.evaluate("P.stanze[0].n")==='Famiglia';
await apri(a);await a.waitForTimeout(400);const scrivi=async t=>{await a.fill('#amT',t);await a.click('#amD button');await a.waitForTimeout(1500)};
await scrivi('Ciao a tutti');v.tutti=(await chat(s)).includes('T|Massi|Ciao a tutti')&&(await chat(g)).includes('T|Massi|Ciao a tutti');
await a.click('[data-am=bacio]');await a.waitForTimeout(3500);v.gestoChiedeAChi=!(await s.evaluate('FF.length'))&&!(await g.evaluate('FF.length'))&&(await a.evaluate("$('#amCh').textContent.includes('bacio')"))===false;
await a.click('[data-a]:has-text("Soraya")');await scrivi('Solo per te');await s.waitForTimeout(3500);v.privato=(await chat(s)).includes('P|Massi|Solo per te')&&!(await chat(g)).join().includes('Solo per te');
await a.click('[data-am=bacio]');let cu=0;for(let i=0;i<40;i++){await s.waitForTimeout(200);cu=Math.max(cu,await s.evaluate('cuori.length'))}v.bacioAUna=(await s.evaluate("FF.join()"))==='bacio'&&!(await g.evaluate('FF.length'));v.cuori=cu>3;
v.nienteScappa=!(await g.evaluate('DD.join()')).match(/Solo per te|bacio/);await a.evaluate('foglio.scrollTop=0');if(O)await a.screenshot({path:O+'/stanza.png'});
await a.evaluate("foglio.scrollTop=9999");await a.waitForTimeout(300);if(O)await a.screenshot({path:O+'/stanza2.png'});v.largo=await a.evaluate('foglio.scrollWidth<=foglio.clientWidth');
// chi era scelto esce: il messaggio privato non deve finire a tutti
await s.evaluate('Amici.esci()');await a.waitForTimeout(1500);await scrivi('Segreto');v.uscitaSicura=!(await chat(g)).join().includes('Segreto')&&await a.evaluate("$('#amT').value")==='Segreto';
await a.click('#amN2');await a.waitForTimeout(2500);v.altraStanza=await a.evaluate("P.stanze.length===2&&Amici.stanza.cod!=='AAAABBBBCCCC'&&!Amici.stanza.amici.length");await a.click('[data-s=AAAABBBBCCCC]');await a.waitForTimeout(5000);v.ritorno=await a.evaluate("Amici.stanza.amici.join()")==='Gina';
console.log(JSON.stringify(v),'errori:',er);process.exit(er.length||Object.values(v).includes(false)?1:0)})()
