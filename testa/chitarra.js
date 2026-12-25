/* Massi a molla: la chitarra. Prende la chitarra, suona e canta. Le canzoni suonate da lui sono libere da diritti e vanno senza internet;
   le altre arrivano da YouTube col suo lettore ufficiale, sempre visibile. Si carica per ultimo. */
Object.assign(FRASI,{a_chitarra:['Grazie, grazie! Troppo buoni!','Un\'altra? Dai, un\'altra!','Che voce, eh?']});
/* nota e durata in battiti; accordi: battito d'inizio e nome */
const CANZONI={
 jingle:{n:'Jingle Bells',e:'🔔',bpm:176,m:'E5 1 E5 1 E5 2 E5 1 E5 1 E5 2 E5 1 G5 1 C5 1.5 D5 .5 E5 4 F5 1 F5 1 F5 1.5 F5 .5 F5 1 E5 1 E5 1 E5 .5 E5 .5 E5 1 D5 1 D5 1 E5 1 D5 2 G5 2 E5 1 E5 1 E5 2 E5 1 E5 1 E5 2 E5 1 G5 1 C5 1.5 D5 .5 E5 4 F5 1 F5 1 F5 1.5 F5 .5 F5 1 E5 1 E5 1 E5 .5 E5 .5 G5 1 G5 1 F5 1 D5 1 C5 4',a:'0 C 16 F 20 C 24 D 28 G 32 C 48 F 52 C 56 G 60 C',v:2},
 notte:{n:'Astro del ciel',e:'🌟',bpm:100,tre:1,m:'G4 1.5 A4 .5 G4 1 E4 3 G4 1.5 A4 .5 G4 1 E4 3 D5 2 D5 1 B4 3 C5 2 C5 1 G4 3 A4 2 A4 1 C5 1.5 B4 .5 A4 1 G4 1.5 A4 .5 G4 1 E4 3 A4 2 A4 1 C5 1.5 B4 .5 A4 1 G4 1.5 A4 .5 G4 1 E4 3 D5 2 D5 1 F5 1.5 D5 .5 B4 1 C5 3 E5 3 C5 1 G4 1 E4 1 G4 1.5 F4 .5 D4 1 C4 6',a:'0 C 12 G 18 C 24 F 30 C 36 F 42 C 48 G 54 C 63 G 66 C',v:1},
 auguri:{n:'Tanti auguri',e:'🎂',bpm:112,tre:1,lev:1,m:'C4 .75 C4 .25 D4 1 C4 1 F4 1 E4 2 C4 .75 C4 .25 D4 1 C4 1 G4 1 F4 2 C4 .75 C4 .25 C5 1 A4 1 F4 1 E4 1 D4 1 A#4 .75 A#4 .25 A4 1 F4 1 G4 1 F4 3',a:'1 F 4 C 10 F 16 A# 19 F 21 C 22 F',v:2},
 saints:{n:'When the Saints',e:'🎺',bpm:172,lev:3,m:'C4 1 E4 1 F4 1 G4 5 C4 1 E4 1 F4 1 G4 5 C4 1 E4 1 F4 1 G4 2 E4 2 C4 2 E4 2 D4 5 E4 1 E4 1 D4 1 C4 3 C4 1 E4 2 G4 1 G4 1 F4 6 E4 1 F4 1 G4 2 E4 2 C4 2 D4 2 C4 5',a:'3 C 27 G 35 C 43 F 51 C 55 G 59 C',v:2},
 tarantella:{n:'Tarantella',e:'💃',bpm:350,sei:1,m:'A4 2 A4 1 C5 2 B4 1 A4 2 E4 1 E4 3 A4 1 B4 1 C5 1 D5 2 C5 1 B4 3 E4 3 D5 2 D5 1 F5 2 E5 1 D5 2 C5 1 C5 3 B4 1 C5 1 B4 1 A4 1 G#4 1 B4 1 A4 6 E5 2 E5 1 A5 2 G5 1 F5 2 E5 1 E5 3 D5 1 E5 1 F5 1 E5 2 D5 1 C5 3 A4 3 D5 2 D5 1 F5 2 E5 1 D5 2 C5 1 C5 3 B4 1 C5 1 B4 1 A4 1 G#4 1 B4 1 A4 6',a:'0 Am 18 E 24 Dm 30 Am 36 E 42 Am 54 Dm 60 Dm 66 Am 72 Dm 78 Am 84 E 90 Am',v:2},
 gioia:{n:'Inno alla gioia',e:'🎼',bpm:138,m:'E4 1 E4 1 F4 1 G4 1 G4 1 F4 1 E4 1 D4 1 C4 1 C4 1 D4 1 E4 1 E4 1.5 D4 .5 D4 2 E4 1 E4 1 F4 1 G4 1 G4 1 F4 1 E4 1 D4 1 C4 1 C4 1 D4 1 E4 1 D4 1.5 C4 .5 C4 2',a:'0 C 4 G 8 C 12 G 16 C 20 G 24 C 28 G 30 C',v:2}};
const TONI='C C# D D# E F F# G G# A A# B'.split(' '),HZ=n=>{const m=/^([A-G]#?)(\d)$/.exec(n);return 440*2**((TONI.indexOf(m[1])-9)/12+(+m[2]-4))};
const VOCI_ACC={C:['C3','E3','G3','C4','E4'],F:['F2','C3','F3','A3','C4'],G:['G2','D3','G3','B3','G4'],D:['D3','A3','D4','F#4'],Am:['A2','E3','A3','C4','E4'],Dm:['D3','A3','D4','F4'],E:['E2','B2','E3','G#3','B3'],'A#':['A#2','F3','A#3','D4','F4']};
function spartito(c){const z=c.m.split(' '),N=[];let b=0;for(let i=0;i<z.length;i+=2){N.push([b,+z[i+1],HZ(z[i])]);b+=+z[i+1]}const q=c.a.split(' '),A=[];for(let i=0;i<q.length;i+=2)A.push([+q[i],q[i+1]]);return{N,A,L:Math.ceil(b)}}
/* ---------- corda pizzicata (Karplus-Strong) e voce "la la" ---------- */
const corde={};function corda(f){const k=f.toFixed(1);if(corde[k])return corde[k];const r=ac.sampleRate,L=Math.round(r*1.7),b=ac.createBuffer(1,L,r),d=b.getChannelData(0),n=Math.max(2,Math.round(r/f-.5)),q=new Float32Array(n);let u=0;for(let i=0;i<n;i++){u=.45*u+.55*(Math.random()*2-1);q[i]=u}for(let i=0,j=0;i<L;i++){const w=(j+1)%n;d[i]=q[j]*Math.min(1,(L-i)/4000);q[j]=.4982*(q[j]+q[w]);j=w}return corde[k]=b}
function pizzica(f,t,v,su){const o=ac.createBufferSource(),g=ac.createGain();o.buffer=corda(f);g.gain.value=v;o.connect(g).connect(su);o.start(t)}
function vocalizza(f,t,d,su){const o=ac.createOscillator(),l=ac.createOscillator(),lg=ac.createGain(),g=ac.createGain();o.type='sawtooth';o.frequency.setValueAtTime(f*.97,t);o.frequency.linearRampToValueAtTime(f,t+.06);l.frequency.value=5.4;lg.gain.setValueAtTime(0,t);lg.gain.linearRampToValueAtTime(f*.012,t+Math.min(d,.35));l.connect(lg).connect(o.frequency);
 for(const[F,Q,V]of[[730,6,1],[1150,8,.6],[2600,9,.22]]){const b=ac.createBiquadFilter(),w=ac.createGain();b.type='bandpass';b.frequency.value=F;b.Q.value=Q;w.gain.value=V;o.connect(b).connect(w).connect(g)}
 g.gain.setValueAtTime(.0001,t);g.gain.linearRampToValueAtTime(.42,t+.05);g.gain.setValueAtTime(.36,t+Math.max(.06,d-.07));g.gain.linearRampToValueAtTime(.0001,t+d);g.connect(su);o.start(t);l.start(t);o.stop(t+d+.02);l.stop(t+d+.02)}
/* ---------- concerto: quello che sta suonando ---------- */
/* str: che strumento ha in mano; gli altri stanno in strumenti.js */
let show=null,str='chitarra';let manoUno=()=>manico(134-tasto);const inConcerto=()=>!!(az&&az.k==='chitarra');
const SPALLA=[176,YC+206],INCL=-.36,manico=q=>{const[x,y]=[SPALLA[0],corpoY(SPALLA[1])];return[x+Math.cos(INCL)*q,y+Math.sin(INCL)*q]};
function imbraccia(){azione('chitarra')}
const tasti=()=>show&&show.acc?{C:0,F:26,G:-14,D:12,'A#':34}[show.acc]||0:show&&show.yt?[0,26,-14,12][Math.floor(T/1.9)%4]:0;let tasto=0;
const inquadra=()=>({p:[[0,TASCA],[.35,TASCA,0,()=>{az.tk=T;suono(150,320,.18,'triangle',.12)}],[1,()=>manoUno()],[1e9,()=>manoUno()]],zitto:true});
const azioneSua=azione;azione=window.azione=function(k,c){if(k==='chitarra'){AZIONI.chitarra={...AZIONI.chitarra,...inquadra()}}azioneSua(k,c)};
AZIONI.chitarra={n:'Chitarra',e:'🎸',p:[[0,TASCA],[1,TASCA]],zitto:true};
AZIONI.posa={n:'',e:'',p:[[0,()=>manoUno()],[.3,()=>manoUno()],[.9,TASCA]],zitto:true};
function basta(applausi){const c=show;show=null;if(c){clearTimeout(c.tm);if(c.g)try{c.g.gain.setTargetAtTime(0,ac.currentTime,.05);setTimeout(()=>c.g.disconnect(),400)}catch(_){}if(c.yt)chiudiYT()}if(applausi&&inConcerto()){azione('posa');AZIONI.posa.dopo=()=>di(pesca('a_chitarra'));for(let i=0;i<9;i++)lancia('👏',R(30,W-30),H*.55+R(-60,60),30)}}
const fermaCh=ferma;ferma=function(){const c=inConcerto();fermaCh();if(c&&!inConcerto())basta()};
function suonaDaSe(k,strumento){const c=CANZONI[k];chiudiFoglio();if(inConcerto())ferma();str=strumento||P.str||'chitarra';imbraccia();const sp=spartito(c),bt=60/c.bpm;show={k,c,sp,bt,t0:T+1.5,fine:T+1.5+sp.L*bt*c.v+.8,titolo:c.n};const mio=show;scrivi(simbolo()+' '+c.n);
 if(!P.voce||P.vol<.01||!audio())return;const g=ac.createGain(),k0=ac.createDynamicsCompressor();g.gain.value=.55*P.vol;g.connect(k0).connect(ac.destination);show.g=g;const t0=ac.currentTime+1.5,ott=(P.genere==='donna'?1:.5)*(c.m[1]==='5'?.5:1)*(P.genere==='donna'&&c.m[1]==='5'?2:1);
 /* un giro alla volta, così se si ferma non resta niente in coda */
 const giro=v=>{if(show!==mio||v>=c.v)return;const G=t0+v*sp.L*bt;for(const[b,d,f]of sp.N){melodia(f,G+b*bt,d*bt,g);if(siCanta())vocalizza(f*ott,G+b*bt,d*bt*.94,g)}
  for(let b=c.lev||0;b<sp.L;b++){let A=null;for(const[q,n]of sp.A)if(q<=b)A=n;if(A)accompagna(VOCI_ACC[A],(b-(c.lev||0))%(c.sei?6:c.tre?3:4),c,G+b*bt,g)}
  mio.tm=setTimeout(()=>giro(v+1),Math.max(0,(G+sp.L*bt-ac.currentTime-1)*1000))};giro(0)}
let simbolo=()=>'🎸',siCanta=()=>true,melodia=(f,t,d,g)=>pizzica(f,t,.34,g);
let accompagna=(n,h,c,t,g)=>{if(c.sei){if(h===0)n.forEach((x,i)=>pizzica(HZ(x),t+i*.012,.3,g));else if(h===3)n.slice(2).forEach((x,i)=>pizzica(HZ(x),t+i*.01,.2,g))}else if(c.tre?h===0:h%2===0)n.forEach((x,i)=>pizzica(HZ(x),t+i*.013,.3,g));else n.slice(2).forEach((x,i)=>pizzica(HZ(x),t+i*.01,.19,g))};
function scrivi(t){const f=$('#frase');f.textContent=t;f.classList.add('su');setTimeout(()=>{if(f.textContent===t)f.classList.remove('su')},3500)}
/* ---------- YouTube e YouTube Music ---------- */
P.canzoni=Array.isArray(P.canzoni)?P.canzoni:[];
const idYT=t=>{t=String(t||'');const m=/(?:youtu\.be\/|[?&]v=|\/(?:shorts|embed|live)\/)([\w-]{11})(?![\w-])/.exec(t);return m?m[1]:null};
document.head.insertAdjacentHTML('beforeend','<style>#yt{position:absolute;left:12px;bottom:calc(72px + env(safe-area-inset-bottom));width:min(260px,calc(100% - 140px));min-width:204px;z-index:7;display:none;background:#111;border-radius:16px;overflow:hidden;box-shadow:0 8px 24px #0006}#yt.su{display:block}#yt .q{height:200px}#yt iframe{display:block;width:100%;height:200px;border:0}#ytx{display:block;width:100%;min-height:44px;background:#111;color:#fff;font-weight:800;font-size:15px;border:0}#lnk{width:100%}.avv2{margin:8px 0 0;font-size:15px;line-height:1.35;font-weight:500}</style>');
$('#foglio').insertAdjacentHTML('beforebegin','<div id="yt"><div class="q"></div><button id="ytx">✕ Basta così</button></div>');$('#ytx').onclick=()=>{if(inConcerto())basta(true);else{show=null;chiudiYT()}};
/* col lettore aperto il pupazzo si rimpicciolisce e sale, così la chitarra si vede tutta */
let ytSu=false;const misuraCh=misura;misura=function(){misuraCh();if(!ytSu)return;const giu=H-330;if(giu<260)return;const q=giu/(H-26);s*=q;ox=(W-LW*s)/2;oy=giu-HH*s};
const mostraYT=si=>{if(ytSu===si)return;ytSu=si;$('#yt').classList.toggle('su',si);misura()};
let lettore=null,apiYT=null;const caricaYT=()=>apiYT||(apiYT=new Promise((ok,no)=>{if(window.YT&&YT.Player)return ok();window.onYouTubeIframeAPIReady=ok;const q=document.createElement('script');q.src='https://www.youtube.com/iframe_api';q.onerror=()=>no(new Error('rete'));document.head.append(q);setTimeout(()=>no(new Error('tempo')),15000)}).catch(e=>{apiYT=null;throw e}));
function chiudiYT(){const l=lettore;lettore=null;if(l)try{l.destroy()}catch(_){}mostraYT(false);$('#yt .q').innerHTML=''}
async function daYouTube(id){chiudiFoglio();str=P.str||'chitarra';if(live)spegniLive(true);chiudiYT();imbraccia();show={yt:id,bt:.55,t0:T+1.2,fine:1e12,attesa:true};const mio=show;scrivi(simbolo()+' Un attimo, mi preparo…');
 try{await caricaYT();if(show!==mio)return;mostraYT(true);const q=document.createElement('div');$('#yt .q').append(q);
  lettore=new YT.Player(q,{width:'100%',height:'200',videoId:id,playerVars:{autoplay:1,playsinline:1,rel:0,hl:'it',origin:location.origin},events:{onReady:e=>{try{e.target.setVolume(Math.round(100*Math.max(.05,P.vol)));e.target.playVideo()}catch(_){}},
   onStateChange:e=>{if(show!==mio)return;mio.attesa=e.data!==1;if(e.data===1){let n='';try{n=e.target.getVideoData().title||''}catch(_){}if(n){ricorda(id,n);if(!mio.titolo){mio.titolo=n;scrivi(simbolo()+' '+n)}}}if(e.data===0)basta(true)},
   onError:e=>{if(show!==mio)return;console.error('YouTube: '+e.data);basta();ferma();di([101,150].includes(e.data)?'Questa canzone YouTube non me la lascia suonare qui. Provane un\'altra.':'Questa canzone non si apre. Provane un\'altra.')}}})}
 catch(e){if(show!==mio)return;basta();ferma();di('Per YouTube mi serve internet.')}}
function ricorda(id,n){P.canzoni=[{id,n:n.slice(0,80)},...P.canzoni.filter(c=>c.id!==id)].slice(0,30);salva()}
/* un link condiviso da YouTube: "Condividi" e poi questa app */
window.mollaCanzone=t=>{const id=idYT(t);if(id){audio();sveglialo();daYouTube(id)}else di('In questo messaggio non trovo una canzone di YouTube.')};
/* ---------- foglio delle canzoni ---------- */
function foglioChitarra(){audio();quale='chitarra';foglio.classList.add('su');foglio.scrollTop=0;
 foglio.innerHTML=conChe()+'<h2>Che cosa suono?</h2><div class="gr">'+Object.entries(CANZONI).map(([k,c])=>`<button data-ch="${k}"><span style="font-size:28px">${c.e}</span>${c.n}</button>`).join('')+'</div><h2>Da YouTube o YouTube Music</h2><form id="fyt"><input id="lnk" autocomplete="off" enterkeyhint="go" aria-label="Titolo o link della canzone" placeholder="Titolo o link"><button>Vai</button></form><p class="avv2">Se scrivi il titolo ti apro YouTube: scegli la canzone, tocca <b>Condividi</b> e '+(window.Nativo?`poi <b>${window.TESTA?'Testa a molla':'Massi a molla'}</b>. Parte da sola.`:'<b>Copia link</b>, torna qui e incollalo.')+'</p><div id="lecanzoni"></div>';
 foglio.querySelectorAll('[data-st]').forEach(b=>b.onclick=()=>{P.str=b.dataset.st;salva();foglio.querySelectorAll('[data-st]').forEach(o=>o.setAttribute('aria-pressed',o===b))});foglio.querySelectorAll('[data-ch]').forEach(b=>b.onclick=()=>suonaDaSe(b.dataset.ch));
 $('#fyt').onsubmit=e=>{e.preventDefault();const t=$('#lnk').value.trim();if(!t)return;const id=idYT(t);$('#lnk').blur();if(id)daYouTube(id);else window.open('https://www.youtube.com/results?search_query='+encodeURIComponent(t),'_blank')};
 const el=()=>{$('#lecanzoni').innerHTML=P.canzoni.length?'<h2>Le tue canzoni</h2>'+P.canzoni.map((c,i)=>`<div class="fr"><p>${sicuro(c.n)}</p><div class="due"><button data-su="${i}">▶ Suona</button><button data-vi="${i}">Togli</button></div></div>`).join(''):'';foglio.querySelectorAll('[data-su]').forEach(b=>b.onclick=()=>daYouTube(P.canzoni[+b.dataset.su].id));foglio.querySelectorAll('[data-vi]').forEach(b=>b.onclick=()=>{P.canzoni.splice(+b.dataset.vi,1);salva();el()})};el()}
/* ---------- canta: bocca, testa e note ---------- */
const note=[];let ultNota=0,ritmo=0;
const giroCh=giroGesti;giroGesti=function(d){giroCh(d);if(!inConcerto()){ritmo=0;return}ultimo=T;tasto+=(tasti()-tasto)*Math.min(1,d*9);const c=show;if(!c)return;const e=T-c.t0;if(e<0||c.attesa){ritmo*=.9;bocca*=.8;return}
 let apre=0,b=e/c.bt;if(c.sp){b%=c.sp.L;if(e<c.sp.L*c.bt*c.c.v){for(const[q,l]of c.sp.N)if(b>=q&&b<q+l*.94){apre=Math.sin(Math.PI*lim((b-q)/(l*.94),0,1))**.5;break}for(const[q,n]of c.sp.A)if(q<=b)c.acc=n}}else{/* YouTube non fa sentire l'audio alla pagina: canta a tempo, a frasi */const f=(e%7.2);apre=f<5.9?Math.max(0,.55+.45*Math.sin(e*8.3)*Math.sin(e*3.1+1)):0}
 bocca+=((siCanta()||c.yt?17:3)*apre-bocca)*Math.min(1,d*20);ritmo=e/c.bt;va+=(Math.sin(ritmo*Math.PI/2)*7-a)*16*d;piacere=Math.max(piacere||0,apre>.6?.05:0);
 if(T-ultNota>.55){ultNota=T;const[X,Y]=[ox+manico(-10)[0]*s,oy+manico(-10)[1]*s];note.push({x:X+R(-20,20),y:Y-20,vx:R(-50,50),vy:R(-85,-55),t:0,g:['♪','♫','♩'][RIN(3)],c:['#fff','#ffe36b','#ffb3c7'][RIN(3)]})}
 if(e>c.fine-c.t0)basta(true)};
const RIN=n=>Math.floor(Math.random()*n);
/* ---------- disegno ---------- */
function disegnaChitarra(x,q){x.save();const[gx,gy]=manico(0);x.translate(gx,gy+(1-q)*150);x.rotate(INCL-(1-q)*.5);x.globalAlpha=liscio(0,.25,q);
 /* tracolla */x.strokeStyle='#3b2416';x.lineWidth=9;x.lineCap='round';x.beginPath();x.moveTo(-74,8);x.quadraticCurveTo(-66,-88,-4,-152);x.stroke();x.strokeStyle='#8a5a34';x.lineWidth=3;x.stroke();
 /* manico e paletta */x.fillStyle=grad(x,0,-9,0,9,'#7a4a28','#4b2b17','#2c180c');x.fillRect(30,-8.5,150,17);x.fillStyle='#24140b';x.fillRect(34,-7,146,14);for(let i=0;i<9;i++){const X=64+i*(15-i*.55);x.fillStyle='#d9d4c4';x.fillRect(X,-7,1.8,14)}for(const X of[86,112,134])ov(x,'#efe8d6',X,0,2.2,2.2);
 x.fillStyle=grad(x,180,-12,180,12,'#8a5530','#4b2b17');x.beginPath();x.moveTo(178,-8);x.lineTo(214,-13);x.quadraticCurveTo(222,0,214,13);x.lineTo(178,8);x.fill();for(const X of[188,199,210])for(const v of[-1,1])ov(x,'#e9e3cf',X,v*16,4,3);
 /* cassa */const cassa=()=>{x.beginPath();x.moveTo(46,0);x.bezierCurveTo(46,-46,8,-50,-4,-38);x.bezierCurveTo(-16,-30,-24,-42,-44,-54);x.bezierCurveTo(-84,-66,-104,-30,-104,0);x.bezierCurveTo(-104,30,-84,66,-44,54);x.bezierCurveTo(-24,42,-16,30,-4,38);x.bezierCurveTo(8,50,46,46,46,0);x.closePath()};
 x.save();x.translate(3,7);cassa();x.fillStyle='#4a2412';x.fill();x.restore();cassa();const g=x.createRadialGradient(-40,-14,8,-34,0,90);g.addColorStop(0,'#ffd58a');g.addColorStop(.55,'#e39a3c');g.addColorStop(1,'#a04a15');x.fillStyle=g;x.fill();x.strokeStyle='#5a2a10';x.lineWidth=5;x.stroke();x.strokeStyle='#ffe9bd';x.lineWidth=1.6;x.stroke();
 ov(x,'#5a2a10',2,0,20,20);ov(x,'#f3d9a3',2,0,18,18);ov(x,'#1c0f08',2,0,15,15);x.fillStyle='#3a1d0e';x.beginPath();x.roundRect(-72,-17,9,34,3);x.fill();
 for(let i=0;i<6;i++){const Y=-5.6+i*2.25,v=ritmo?Math.sin(T*70+i*2)*.7:0;x.strokeStyle=i<3?'#e8c98a':'#fff';x.lineWidth=.9;x.beginPath();x.moveTo(-67,Y);x.quadraticCurveTo(50,Y+v,184,Y);x.stroke()}
 x.fillStyle='#fff2';x.beginPath();x.ellipse(-62,-30,24,8,-.5,0,7);x.fill();x.restore()}
/* l'altra mano: esce da dietro la cassa e batte le corde */
function manoCorde(x,q){const g=ritmo?Math.sin(ritmo*Math.PI*2)*13:0,[X,Y]=manico(-22),sp=[corpoX(92,YC+150),corpoY(YC+150)],m=[X-6,Y-6+g+(1-q)*150],n=Math.atan2(m[1]-sp[1],m[0]-sp[0]);x.save();x.globalAlpha=liscio(.5,.9,q);const pl=[m[0]-Math.cos(n)*20,m[1]-Math.sin(n)*20];tubo(x,sp,pl,21,15);x.translate(...pl);x.rotate(n+Math.PI/2);x.scale(1.15,1.15);dita(x,[[24,1,-4,0,-15],[9,-8,-16,-4,-30],[9,-1,-18,2,-34],[9,6,-17,8,-31],[9,12,-12,14,-24],[9,-11,-8,-14,-20]]);x.restore()}
const quantaCh=()=>!az?0:az.k==='chitarra'?liscio(.35,1,T-az.t):az.k==='posa'?1-liscio(0,.55,T-az.t):0;
const braccioCh=disegnaBraccio;disegnaBraccio=function(x){const q=quantaCh();if(!q)return braccioCh(x);const dentro=f=>{x.save();x.translate(ox+bx*.4*s,oy);x.scale(s,s);f();x.restore()};dentro(()=>disegnaChitarra(x,q));braccioCh(x);dentro(()=>manoCorde(x,q))};
const gestiCh=disegnaGesti;disegnaGesti=function(x){gestiCh(x);for(let i=note.length-1;i>=0;i--){const n=note[i],dd=Math.min(.05,window.dFotogramma||.017);n.t+=dd;if(n.t>2){note.splice(i,1);continue}n.x+=(n.vx+Math.sin(n.t*5)*30)*dd;n.y+=n.vy*dd;x.save();x.globalAlpha=1-n.t/2;x.font='800 30px sans-serif';x.fillStyle=n.c;x.strokeStyle='#2b1a10';x.lineWidth=4;x.lineJoin='round';x.strokeText(n.g,n.x,n.y);x.fillText(n.g,n.x,n.y);x.restore()}};
/* sito installato: il link condiviso arriva nell'indirizzo */
{const q=new URLSearchParams(location.search),t=['url','text','title'].map(k=>q.get(k)||'').join(' ');if(idYT(t)){history.replaceState(null,'',location.pathname);setTimeout(()=>mollaCanzone(t),1500)}}
