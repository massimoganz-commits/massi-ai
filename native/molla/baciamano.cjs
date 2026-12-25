// Prova del baciamano: CENTRALE=ws://... node baciamano.cjs <pagina di lei> <pagina di lui> <cartella foto>
const {chromium}=require('playwright'),http=require('http'),fs=require('fs'),path=require('path');const[LEI,LUI,O]=process.argv.slice(2),C=process.env.CENTRALE;fs.mkdirSync(O,{recursive:true});
const T={html:'text/html',js:'text/javascript',webp:'image/webp',json:'application/json',woff2:'font/woff2'};
const srv=Q=>'http://localhost:'+http.createServer((q,r)=>{const f=path.join(Q,q.url.split(/[?#]/)[0].replace(/\/$/,'/index.html'));fs.readFile(f,(e,b)=>{r.writeHead(e?404:200,{'content-type':T[f.split('.').pop()]||'application/octet-stream'});r.end(b)})}).listen(0).address().port+'/';
(async()=>{const b=await chromium.launch({args:['--use-gl=swiftshader','--enable-unsafe-swiftshader']}),er=[],v={};
const ap=async(Q,n)=>{const p=await(await b.newContext({viewport:{width:360,height:780},hasTouch:true,isMobile:true})).newPage();p.on('pageerror',e=>er.push(n+': '+e.message));if(C)await p.addInitScript(c=>{window.CENTRALINI=[c]},C);await p.goto(srv(Q));await p.waitForTimeout(2500);await p.evaluate("chiudiFoglio();P.passeggia=P.chiacchiera=P.voce=false;cam=0;window.DD=[];{const d=di;di=t=>{DD.push(t);d(t)}}");return p};
const lei=await ap(LEI,'lei'),lui=await ap(LUI,'lui'),al=(p,s)=>p.waitForFunction(s=>!az||T-az.t>=s,s,{timeout:60000}),menu=p=>p.evaluate("$('[data-b=azioni]').click();const l=['baciamano','inchino'].filter(k=>foglio.querySelector('[data-az='+k+']'));chiudiFoglio();l.join()");
v.menuLei=await menu(lei);v.menuLui=await menu(lui);
// da sola: la tocco sulla mano
await lei.evaluate("azione('baciamano')");await al(lei,1.8);await lei.screenshot({path:O+'/1-offre.png'});const[x,y]=await lei.evaluate('puntoMano()');v.dentro=x<350;await lei.touchscreen.tap(x,y);await lei.waitForTimeout(500);await lei.screenshot({path:O+'/2-baciata.png'});v.tocco=await lei.evaluate("!!(az&&az.baciata)&&DD.some(t=>FRASI.b_grazie.includes(t))");await lei.waitForFunction('!az',null,{timeout:60000});
// da solo: l'inchino
await lui.evaluate("azione('inchino')");await al(lui,1.7);await lui.screenshot({path:O+'/3-arriva.png'});await al(lui,3.2);await lui.screenshot({path:O+'/4-inchino.png'});await lui.waitForFunction('!az',null,{timeout:60000});v.siRialza=await lui.evaluate('Math.abs(ty)<45');
// collegati
for(const p of[lei,lui])await p.evaluate("Amici.entra('AAAABBBBCCCC')");await lei.waitForFunction('Amici.scelto',null,{timeout:30000});await lui.waitForFunction('Amici.scelto',null,{timeout:30000});await lei.waitForTimeout(2500);
await lei.evaluate("ferma();$('[data-b=azioni]').click();foglio.querySelector('[data-az=baciamano]').click()");await lui.waitForFunction("az&&az.k==='inchino'",null,{timeout:30000});v.luiSiInchina=true;await lei.waitForFunction("az&&az.baciata",null,{timeout:40000});await lei.screenshot({path:O+'/5-insieme.png'});v.leiSente=true;
await lei.waitForFunction('!az',null,{timeout:60000});await lui.waitForFunction('!az',null,{timeout:60000});await lui.waitForTimeout(3000);
await lui.evaluate("$('[data-b=amici]').click();foglio.querySelector('[data-v=galante]').click()");await lei.waitForFunction("az&&az.k==='baciamano'",null,{timeout:30000});await lei.waitForFunction("az&&az.baciata",null,{timeout:40000});v.luiOffre=true;
console.log(JSON.stringify(v),'errori:',er);process.exit(er.length||Object.values(v).includes(false)?1:0)})().catch(e=>{console.log('NON VA',e.message.slice(0,300));process.exit(1)})
