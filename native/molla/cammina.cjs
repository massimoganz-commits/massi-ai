// Prova della camminata sul palco (24/12): node cammina.cjs <cartella> <nome>:p, con la pagina in <cartella>/v_<nome>/p. Deve camminare da fermo e con l ombrello (arrivato: true)
const {chromium}=require('playwright'),http=require('http'),fs=require('fs'),path=require('path');const S=process.argv[2];
const srv=Q=>http.createServer((q,r)=>fs.readFile(path.join(Q,q.url.split('?')[0].replace(/\/$/,'/index.html')),(e,d)=>{const x=q.url.split('?')[0];r.writeHead(e?404:200,{'content-type':/js$/.test(x)?'text/javascript':/\/$|html$/.test(x)?'text/html':/webp$/.test(x)?'image/webp':'application/octet-stream'});r.end(d)})).listen(0);
(async()=>{const b=await chromium.launch({args:['--use-gl=swiftshader','--enable-unsafe-swiftshader']});await Promise.all(process.argv.slice(3).map(async a=>{const[v,app]=a.split(':');const s=srv(S+'/v_'+v+'/'+app);const p=await(await b.newContext({viewport:{width:412,height:915},hasTouch:true,isMobile:true})).newPage();const er=[];p.on('pageerror',e=>er.push(e.message));await p.goto('http://localhost:'+s.address().port+'/');await p.waitForTimeout(3000);
// tempo finto: si fanno girare i fotogrammi a mano, molto più in fretta
const r=await p.evaluate(()=>{chiudiFoglio();P.voce=false;let ms=1e6;const raf=window.requestAnimationFrame;window.requestAnimationFrame=()=>0;testa=()=>{};corpo=()=>{};sopra=()=>{};
 const gira=sec=>{let m=0,n=0,d0=null;for(let i=0;i<sec*30;i++){ms+=33;giro(ms);m=Math.max(m,Math.abs(cam));if(meta!=null)n++}return{max:Math.round(m),camminaSec:Math.round(n/30)}};const o={largo:Math.round(largo())};giro(ms);
 for(let i=0;i<3;i++){dorme=false;ultimo=T;noia=18;o['fermo65s_'+i]=gira(65)}
 dorme=false;ferma();vaiA(60);o.comando=gira(10);meta=null;
 if(window.azione){ferma();cam=0;azione('ombrello');gira(3);vaiA(60);o.conOmbrello=gira(10);o.arrivato=meta===null}return o});console.log(a,JSON.stringify(r),er);s.close()}));await b.close()})()
