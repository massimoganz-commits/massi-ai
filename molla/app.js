/* Massi a molla: misure in punti della statuina (377 x 1080), testa 377x562, corpo da y 558 */
const $=s=>document.querySelector(s),LW=377,HT=562,YC=558,HH=1080,PX=176,PY=566;
let P={voce:true,cap:null,posto:0};try{P=Object.assign(P,JSON.parse(localStorage.getItem('molla')))}catch(_){}const salva=()=>{try{localStorage.setItem('molla',JSON.stringify(P))}catch(_){}};
const R=(a,b)=>a+Math.random()*(b-a),liscio=(a,b,x)=>{const t=Math.max(0,Math.min(1,(x-a)/(b-a)));return t*t*(3-2*t)},lim=(v,a,b)=>Math.max(a,Math.min(b,v));
/* ---------- cosa dice, zona per zona ---------- */
const FRASI={
 capelli:['Piano, che mi spettini!','Li ho sistemati adesso.','Sale e pepe, il colore più bello.','Cerchi i pidocchi?','Occhio, costa cara questa piega.','Che fai, conti i capelli?','Un po\' più a destra. Ecco, lì.'],
 fronte:['Toc toc! C\'è nessuno?','Qui dentro lavorano.','Sto pensando, non bussare.','Ho una fronte spaziosa: ci stanno tante idee.','Hai suonato?','Se bussi ancora, mi viene un\'idea.'],
 occhi:['Ahia, l\'occhio!','Così non ci vedo!','Occhiolino.','E poi chi guida?','Guarda che ti ho visto.','Con questo ti tengo d\'occhio.','Metti giù quel dito!'],
 naso:['Peeep! Contento?','Il naso no!','Ho il naso chiuso adesso.','Non è un campanello.','Mi fai starnutire. Et, et, etciù!','Pinocchio, spostati.'],
 guance:['Come le zie a Natale!','Sono di gomma, hai visto?','Tira, tira, tanto torna a posto.','Basta coi pizzicotti!','Che morbidezza, eh?','Così divento largo.'],
 bocca:['Mm, che buono questo dito.','Ti mordo!','I denti li ho lavati.','Dimmi cheese!','Aaaaah, come dal dottore.','Più sorrido e più mi tocchi.'],
 barba:['Punge, vero?','Domani la faccio. Forse.','È barba di tre giorni, è di moda.','Gratta gratta, che bello.','Carta vetrata originale.'],
 orecchie:['Eh? Non ho sentito.','Parla più forte!','L\'orecchio no, mi fischia.','Chi parla male di me?','Tira pure, tanto non ascolto.','Pronto? Chi è?'],
 molla:['Boing!','Boing boing boing!','Attento, ho il collo delicato.','Questa molla è garantita a vita.','Mi gira la testa!'],
 maglione:['Ah ah ah, il solletico no!','Fermo, fermo, che rido!','La pancia è tutta salute.','Ho appena mangiato!','È il maglione buono, non tirarlo.','Dai, smettila!'],
 mani:['Le mani restano in tasca, fa freddo.','In tasca ho solo le chiavi.','Cerchi spiccioli?','Se le tiro fuori, sono guai.'],
 jeans:['Le ginocchia, che male!','Questi jeans hanno una storia.','Mi hai fatto ballare la gamba.','Un passo e casco.'],
 scarpe:['Mi hai pestato il piede!','Le ho appena lucidate.','Numero quarantadue, se vuoi regalarmele.','Hai visto che scarpe?','Non mi muovo di qui, sono incollato.'],
 base:['Attento che mi ribalto!','Terremoto!','Sto in piedi per miracolo.','Balla tutto quassù!','Questa è la mia pista.'],
 carezza:['È bello essere accarezzato.','Mmm, continua.','Ancora un po\', dai.','Così mi addormento.','Adesso faccio le fusa come Pandoro.','Un po\' più su. Ecco, lì.','Che pace.'],
 tiro:['Sono di gomma!','Eeeehi, mollami!','Lascia, lascia!','Torno sempre a posto.'],
 testa:['Uooo, la testa!','Così mi si stacca!','Che giostra!','Molla, molla! Anzi, no.'],
 scossa:['Ferma tutto, sono sbronzo!','Che terremoto!','Mi si svita la testa!','Basta, ho il mal di mare!'],
 sveglia:['Eh? Chi è? Non dormivo.','Stavo solo riposando gli occhi.','Buongiorno! Che ore sono?','Un attimo, arrivo.'],
 noia:['Oh, ci sei?','Io sono sempre qui.','Un caffè lo prenderei.','Dai, toccami il naso.','Pandoro e Ultimo sono più vivaci di te.','Ho una molla e non ho paura di usarla.'],
 troppo:['Oh, ma quante mani hai?','Una cosa alla volta!','Piano, piano!','Mi hai preso per un tamburo?'],
 cappello:['Come sto?','Mi dona, vero?','Elegantissimo.'],natale:['Buon Natale a tutti!','Oh oh oh!','Babbo Natale sono io.'],corona:['Inchinatevi al re.','Finalmente mi avete capito.'],cuoco:['Stasera cucino io.','Pizza per tutti!'],nudo:['Ah, aria fresca.','Così sono più bello.'],
};
const ultime={};function pesca(k){const l=FRASI[k];let f;do f=l[Math.floor(Math.random()*l.length)];while(l.length>1&&(ultime[k]||[]).includes(f));ultime[k]=[f,...(ultime[k]||[])].slice(0,Math.min(3,l.length-1));return f}
/* ---------- voce del telefono e suoni ---------- */
let voceIt=null;const scegliVoce=()=>{try{const v=speechSynthesis.getVoices().filter(v=>/^it/i.test(v.lang));voceIt=v.find(x=>/male|uomo|diego|luca|cosimo|itc|itd/i.test(x.name)&&!/female/i.test(x.name))||v[0]||null}catch(_){}};scegliVoce();try{speechSynthesis.onvoiceschanged=scegliVoce}catch(_){}
let ac;const audio=()=>{try{ac=ac||new (window.AudioContext||window.webkitAudioContext)();if(ac.state==='suspended')ac.resume()}catch(_){}return ac};
function suono(f1,f2,d,tipo='sine',v=.14,onda=0){if(!P.voce||!audio())return;const o=ac.createOscillator(),g=ac.createGain(),t=ac.currentTime;o.type=tipo;o.frequency.setValueAtTime(f1,t);o.frequency.exponentialRampToValueAtTime(f2,t+d);if(onda){const l=ac.createOscillator(),lg=ac.createGain();l.frequency.value=onda;lg.gain.value=f1*.25;l.connect(lg).connect(o.frequency);l.start(t);l.stop(t+d)}g.gain.setValueAtTime(v,t);g.gain.exponentialRampToValueAtTime(.001,t+d);o.connect(g).connect(ac.destination);o.start(t);o.stop(t+d)}
const FX={boing:()=>suono(180,95,.7,'triangle',.22,17),peep:()=>suono(520,430,.28,'sawtooth',.09),toc:()=>{suono(320,120,.07,'square',.1);setTimeout(()=>suono(320,120,.07,'square',.1),130)},gomma:()=>suono(240,620,.22,'sine',.12),pof:()=>suono(150,60,.16,'sine',.25)};
let parlaFino=0,sess=0;
function di(t,muto){const id=++sess,f=$('#frase');f.textContent=t;f.classList.remove('su');void f.offsetWidth;f.classList.add('su');const dur=lim(t.length*72,900,9000);parlaFino=ora+dur/1000;clearTimeout(di.t);const via=ms=>{clearTimeout(di.t);di.t=setTimeout(()=>{if(id===sess)f.classList.remove('su')},ms)};via(dur+1700);
 if(!P.voce||muto)return;try{speechSynthesis.cancel();const u=new SpeechSynthesisUtterance(t);u.lang='it-IT';if(voceIt)u.voice=voceIt;u.pitch=.72;u.rate=1.06;u.onstart=()=>{if(id===sess)parlaFino=ora+30};const fine=()=>{if(id===sess){parlaFino=ora;via(1500)}};u.onend=fine;u.onerror=fine;setTimeout(()=>speechSynthesis.speak(u),30)}catch(_){}}
/* ---------- posti ---------- */
const POSTI=[['Sole','linear-gradient(#ffd166,#f7a13c 72%,#d9772b 72.2%,#c9621f)'],['Notte','radial-gradient(circle at 78% 14%,#fff6cf 0 5%,transparent 5.4%),radial-gradient(circle at 20% 20%,#fff 0 .5%,transparent .7%),radial-gradient(circle at 42% 9%,#fff 0 .4%,transparent .6%),radial-gradient(circle at 62% 30%,#fff 0 .4%,transparent .6%),radial-gradient(circle at 10% 44%,#fff 0 .4%,transparent .6%),linear-gradient(#152050,#46408f 72%,#241d4d 72.2%,#1a1538)'],['Mare','linear-gradient(#8fd6f5,#dff4fb 46%,#1f8fb8 46.2%,#4bb7cf 71%,#f3d9a0 71.3%,#e5bf78)'],['Palco','radial-gradient(ellipse 60% 70% at 50% 40%,#ffe7b0 0,#c9364099 55%,transparent 80%),repeating-linear-gradient(90deg,#8e1622 0 34px,#b21f2e 34px 68px)']];
const CAPPELLI=[[null,'Niente'],['natale','Natale'],['corona','Re'],['cuoco','Cuoco']];
/* ---------- figura ---------- */
const img={};for(const n of['testa','corpo','natale','corona','cuoco']){img[n]=new Image();img[n].src='img/'+n+'.webp'}
const c1=$('#c1'),c2=$('#c2'),c3=$('#c3'),x1=c1.getContext('2d'),x3=c3.getContext('2d'),gl=c2.getContext('webgl',{alpha:true,premultipliedAlpha:true,antialias:true});
let W,H,D,s,ox,oy;function misura(){D=Math.min(3,devicePixelRatio||1);W=innerWidth;H=innerHeight;for(const c of[c1,c2,c3]){c.width=W*D;c.height=H*D}const cp=P.cap?{natale:150,corona:95,cuoco:165}[P.cap]||0:0;s=Math.min(W*.94/LW,(H-126)/(HH+cp-20));ox=(W-LW*s)/2;oy=H-46-HH*s;if(gl)gl.viewport(0,0,c2.width,c2.height)}misura();addEventListener('resize',misura);
/* stato della molla: angolo, spostamento, stiramento del viso, occhi, bocca */
let ora=0,T=0,a=0,va=0,tx=0,ty=0,vx=0,vy=0,bx=0,vbx=0,occ=[0,0],batt=2,bocca=0,strizza=[0,0],piacere=0,dorme=false,ultimo=0,noia=18,presa=null;
const tira={x:0,y:0,r:50,dx:0,dy:0,vx:0,vy:0};const cuori=[],fumi=[];
const OCCHI=[[101,257,273],[252,260,276]];
function piega(x,y){let u=x,v=y;OCCHI.forEach(([cx,su,giu],i)=>{const lato=1-liscio(26,42,Math.abs(x-cx));if(lato>0&&y>su-20&&y<giu+2){const ar=giu-1;v+=occ[i]*lato*(y<su?(ar-su)*liscio(su-20,su,y):Math.max(0,ar-y))}});
 if(y>428){const l=62+(y-428)*.9;v+=bocca*liscio(430,442,y)*Math.exp(-((x-175)**2)/(2*l*l))}
 if(tira.dx||tira.dy){const q=Math.exp(-((x-tira.x)**2+(y-tira.y)**2)/(2*tira.r*tira.r));u+=tira.dx*q;v+=tira.dy*q}return[u,v]}
/* dalla testa allo schermo e ritorno */
const fuori=(x,y)=>{const r=a*Math.PI/180,c=Math.cos(r),n=Math.sin(r),dx=x-PX,dy=y-PY;return[ox+(PX+dx*c-dy*n+tx+bx)*s,oy+(PY+dx*n+dy*c+ty)*s]};
const dentro=(X,Y)=>{const r=-a*Math.PI/180,c=Math.cos(r),n=Math.sin(r),dx=(X-ox)/s-PX-tx-bx,dy=(Y-oy)/s-PY-ty;return[PX+dx*c-dy*n,PY+dx*n+dy*c]};
/* WebGL: la testa è una rete elastica */
const NX=44,NY=64;let prog,vb,tex,pos;if(gl){const sh=(t,q)=>{const o=gl.createShader(t);gl.shaderSource(o,q);gl.compileShader(o);return o};prog=gl.createProgram();gl.attachShader(prog,sh(gl.VERTEX_SHADER,'attribute vec2 p;attribute vec2 t;varying vec2 q;void main(){q=t;gl_Position=vec4(p,0.,1.);}'));gl.attachShader(prog,sh(gl.FRAGMENT_SHADER,'precision mediump float;varying vec2 q;uniform sampler2D m;void main(){gl_FragColor=texture2D(m,q);}'));gl.linkProgram(prog);gl.useProgram(prog);
 const uv=[],ix=[];for(let j=0;j<=NY;j++)for(let i=0;i<=NX;i++)uv.push(i/NX,j/NY);for(let j=0;j<NY;j++)for(let i=0;i<NX;i++){const k=j*(NX+1)+i;ix.push(k,k+1,k+NX+1,k+1,k+NX+2,k+NX+1)}
 const b=gl.createBuffer();gl.bindBuffer(gl.ARRAY_BUFFER,b);gl.bufferData(gl.ARRAY_BUFFER,new Float32Array(uv),gl.STATIC_DRAW);let l=gl.getAttribLocation(prog,'t');gl.enableVertexAttribArray(l);gl.vertexAttribPointer(l,2,gl.FLOAT,false,0,0);vb=gl.createBuffer();gl.bindBuffer(gl.ARRAY_BUFFER,vb);l=gl.getAttribLocation(prog,'p');gl.enableVertexAttribArray(l);gl.vertexAttribPointer(l,2,gl.FLOAT,false,0,0);
 gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER,gl.createBuffer());gl.bufferData(gl.ELEMENT_ARRAY_BUFFER,new Uint16Array(ix),gl.STATIC_DRAW);pos=new Float32Array((NX+1)*(NY+1)*2);gl.enable(gl.BLEND);gl.blendFunc(gl.ONE,gl.ONE_MINUS_SRC_ALPHA)}
function testa(){if(!gl||!img.testa.complete||!img.testa.naturalWidth)return;if(!tex){tex=gl.createTexture();gl.bindTexture(gl.TEXTURE_2D,tex);gl.pixelStorei(gl.UNPACK_PREMULTIPLY_ALPHA_WEBGL,true);gl.texImage2D(gl.TEXTURE_2D,0,gl.RGBA,gl.RGBA,gl.UNSIGNED_BYTE,img.testa);for(const[k,v]of[[gl.TEXTURE_WRAP_S,gl.CLAMP_TO_EDGE],[gl.TEXTURE_WRAP_T,gl.CLAMP_TO_EDGE],[gl.TEXTURE_MIN_FILTER,gl.LINEAR],[gl.TEXTURE_MAG_FILTER,gl.LINEAR]])gl.texParameteri(gl.TEXTURE_2D,k,v)}
 let k=0;for(let j=0;j<=NY;j++)for(let i=0;i<=NX;i++){const[u,v]=piega(i*LW/NX,j*HT/NY),[X,Y]=fuori(u,v);pos[k++]=X/W*2-1;pos[k++]=1-Y/H*2}
 gl.clearColor(0,0,0,0);gl.clear(gl.COLOR_BUFFER_BIT);gl.bufferData(gl.ARRAY_BUFFER,pos,gl.DYNAMIC_DRAW);gl.drawElements(gl.TRIANGLES,NX*NY*6,gl.UNSIGNED_SHORT,0)}
function corpo(){x1.setTransform(D,0,0,D,0,0);x1.clearRect(0,0,W,H);const X=x=>ox+(x+bx)*s,Y=y=>oy+y*s;x1.fillStyle='#0003';x1.beginPath();x1.ellipse(ox+182*s,oy+1056*s,190*s,30*s,0,0,7);x1.fill();if(img.corpo.complete&&img.corpo.naturalWidth){x1.save();x1.translate(ox,oy);x1.scale(s,s);x1.transform(1,0,-bx/500,1,bx*1080/500,0);x1.drawImage(img.corpo,0,YC,377,522);x1.restore()}
 /* la molla vera, dal colletto al mento */
 const[mx,my]=fuori(176,552),bX=ox+(176+bx)*s,bY=Y(594),n=7;for(const[c,w]of[['#4a4a50',5.5],['#c9ccd2',3]]){x1.strokeStyle=c;x1.lineWidth=w*s;x1.lineCap='round';x1.beginPath();for(let i=0;i<=n*16;i++){const q=i/(n*16),g=q*n*Math.PI*2,px=bX+(mx-bX)*q+Math.cos(g)*22*s,py=bY+(my-bY)*q+Math.sin(g)*5*s;i?x1.lineTo(px,py):x1.moveTo(px,py)}x1.stroke()}}
function sopra(){x3.setTransform(D,0,0,D,0,0);x3.clearRect(0,0,W,H);const p=(x,y)=>fuori(...piega(x,y)),raw=(x,y)=>{const q=(tira.dx||tira.dy)?Math.exp(-((x-tira.x)**2+(y-tira.y)**2)/(2*tira.r*tira.r)):0;return fuori(x+tira.dx*q,y+tira.dy*q)};
 if(bocca>1){const b=bocca;x3.save();x3.beginPath();const Q=(l)=>l.map(([x,y])=>raw(x,y));const[A,B1,B2,C1,C2,E1,E2,F1]=Q([[119,419],[140,432],[175,433],[212,432],[231,419],[216,433+b*.95],[175,434+b],[136,433+b*.95]]);x3.moveTo(...A);x3.quadraticCurveTo(...B1,...B2);x3.quadraticCurveTo(...C1,...C2);x3.quadraticCurveTo(...E1,...E2);x3.quadraticCurveTo(...F1,...A);x3.closePath();x3.clip();x3.fillStyle='#3a1210';x3.fillRect(0,0,W,H);const[l,m]=raw(175,440+b);x3.fillStyle='#b2524f';x3.beginPath();x3.ellipse(l,m,33*s,(6+b*.45)*s,a*Math.PI/180,0,7);x3.fill();x3.restore()}
 const cp=P.cap&&img[P.cap];if(cp&&cp.naturalWidth){const M={natale:[205,-22,330,.05],corona:[186,-22,230,0],cuoco:[186,-62,300,0]}[P.cap],[X,Y]=raw(M[0],M[1]),w=M[2]*s,h=w*cp.naturalHeight/cp.naturalWidth;x3.save();x3.translate(X,Y);x3.rotate(a*Math.PI/180+M[3]);x3.drawImage(cp,-w/2,-h/2,w,h);x3.restore()}
 for(const c of cuori){x3.globalAlpha=Math.min(1,c.t*1.6);x3.font=c.g+'px sans-serif';x3.textAlign='center';x3.fillText(c.e,c.x+Math.sin(c.t*5+c.f)*10,c.y);x3.globalAlpha=1}}
const lancia=(e,X,Y,g=26)=>cuori.push({e,x:X,y:Y,t:1.3,g,f:R(0,6)});
let prima=0;function giro(ms){const d=Math.min(.034,(ms-prima)/1000||.016);prima=ms;T+=d;ora=T;const parla=T<parlaFino;
 for(let k=0;k<2;k++){const e=d/2;if(presa&&presa.modo==='testa'){va+=((presa.a-a)*160-va*16)*e;vx+=((presa.x-tx)*220-vx*22)*e;vy+=((presa.y-ty)*220-vy*22)*e}
  else{const vuole=dorme?9+Math.sin(T*.9)*2:parla?Math.sin(T*2.7)*3.5+Math.sin(T*5.9)*1.5:Math.sin(T*1.15)*2.2;va+=((vuole-a)*62-va*2.6)*e;vx+=(-tx*70-vx*3)*e;vy+=((dorme?10:parla?3*Math.sin(T*7.4):0)-ty)*110*e-vy*4*e}
  a=lim(a+va*e,-38,38);tx=lim(tx+vx*e,-120,120);ty=lim(ty+vy*e,-130,34);vbx+=(-bx*180-vbx*5)*e;bx+=vbx*e;
  if(!(presa&&presa.modo==='tira')){tira.vx+=(-tira.dx*420-tira.vx*9)*e;tira.vy+=(-tira.dy*420-tira.vy*9)*e;tira.dx+=tira.vx*e;tira.dy+=tira.vy*e;if(Math.abs(tira.dx)+Math.abs(tira.dy)+Math.abs(tira.vx)+Math.abs(tira.vy)<.5)tira.dx=tira.dy=tira.vx=tira.vy=0}}
 if(T>batt+.19)batt=T+R(1.6,4.6);const b=T>=batt&&T<=batt+.19?Math.sin((T-batt)/.19*Math.PI):0;piacere=Math.max(0,piacere-d);for(const i of[0,1]){strizza[i]=Math.max(0,strizza[i]-d);const v=dorme||piacere>0||strizza[i]>0?1:Math.min(1,b*1.35);occ[i]+=(v-occ[i])*Math.min(1,d*22)}
 const sil=Math.abs(Math.sin(T*10.3)*.65+Math.sin(T*6.1+1)*.45),vb0=parla?3+17*sil:dorme?4+3*Math.sin(T*1.6):presa&&presa.modo==='testa'?13:0;bocca+=(vb0-bocca)*Math.min(1,d*20);
 for(let i=cuori.length-1;i>=0;i--){const c=cuori[i];c.t-=d;c.y-=60*d;if(c.t<=0)cuori.splice(i,1)}
 if(dorme&&Math.random()<d*.8){const[X,Y]=fuori(300,120);lancia('💤',X,Y,24)}
 if(!presa&&!parla&&!$('#foglio.su')){if(!dorme&&T-ultimo>70){dorme=true;$('#frase').classList.remove('su')}else if(!dorme&&T-ultimo>noia){noia=T-ultimo+R(16,26);di(pesca('noia'));va+=R(-60,60)}}
 corpo();testa();sopra();requestAnimationFrame(giro)}
/* ---------- tocchi ---------- */
function zona(X,Y){let[x,y]=dentro(X,Y);if(y<HT-4&&y>-60&&x>-16&&x<LW+16){const lar=y<95?150-(95-y)*.6:y<260?168:y<420?172:172-(y-420)*.75;const dx=Math.abs(x-176);
   if((x<26||x>340)&&y>250&&y<420)return['orecchie',x,y];if(dx>lar+14)return null;if(y<100)return['capelli',x,y];if(y<215)return['fronte',x,y];if(y<292&&(Math.abs(x-101)<48||Math.abs(x-252)<48))return['occhi',x,y];if(Math.abs(x-176)<46&&y>215&&y<368)return['naso',x,y];if(y>395&&y<458&&Math.abs(x-175)<72)return['bocca',x,y];if(y>=440)return['barba',x,y];return['guance',x,y]}
  x=(X-ox)/s;y=(Y-oy)/s;if(x>120&&x<235&&y>548&&y<606)return['molla',x,y];if(x>40&&x<330&&y>590&&y<735)return['maglione',x,y];if(y>=715&&y<775&&(Math.abs(x-108)<38||Math.abs(x-226)<38))return['mani',x,y];if(y>=735&&y<900&&x>85&&x<255)return['jeans',x,y];if(y>=880&&y<970&&x>50&&x<290)return['scarpe',x,y];if(y>=895&&x>15&&x<340)return['base',x,y];return null}
let raffica=[];
function reagisci(z,x,y,X,Y){const l=x<176?1:-1;ultimo=T;noia=18;raffica=raffica.filter(t=>T-t<2.6);raffica.push(T);if(navigator.vibrate)try{navigator.vibrate(18)}catch(_){}
 if(raffica.length>8){raffica=[];va+=l*260;vy-=260;FX.boing();di(pesca('troppo'));return}
 ({capelli(){vy+=150;va+=l*70;FX.pof()},fronte(){vy+=230;va+=l*120;FX.toc();lancia('💡',X,Y-30)},occhi(){strizza[x<176?0:1]=1.1;va+=l*150;FX.pof()},naso(){Object.assign(tira,{x:176,y:330,r:46,dx:0,dy:-16});va+=l*40;FX.peep()},guance(){Object.assign(tira,{x,y,r:55,dx:l*16,dy:0});va+=l*160;FX.gomma()},bocca(){vy+=90;FX.pof()},barba(){vy-=190;va+=l*60;FX.pof()},orecchie(){Object.assign(tira,{x,y,r:44,dx:l*14,dy:4});va+=l*200;FX.pof()},molla(){vy-=520;va+=R(-160,160);FX.boing()},maglione(){vbx+=l*160;va+=l*170;FX.gomma();lancia('😂',X,Y-20,28)},mani(){vbx+=l*70},jeans(){vbx+=l*220;va-=l*120;FX.pof()},scarpe(){vy-=230;vbx+=l*90;FX.pof()},base(){vbx+=l*320;va-=l*220;vy-=200;FX.boing()}})[z]();
 di(pesca(z))}
const area=$('#tocco');
area.addEventListener('pointerdown',e=>{audio();chiudiFoglio();if(presa)return;const z=zona(e.clientX,e.clientY);if(dorme){dorme=false;ultimo=T;noia=18;va+=200;vy-=300;FX.boing();di(pesca('sveglia'));return}if(!z)return;try{area.setPointerCapture(e.pointerId)}catch(_){}presa={id:e.pointerId,z:z[0],x0:z[1],y0:z[2],X:e.clientX,Y:e.clientY,ux:e.clientX,uy:e.clientY,via:0,giri:0,dir:0,modo:null,t:T}});
area.addEventListener('pointermove',e=>{const p=presa;if(!p||e.pointerId!==p.id)return;const dX=e.clientX-p.X,dY=e.clientY-p.Y,m=Math.hypot(dX,dY),passo=e.clientX-p.ux;p.via+=Math.hypot(passo,e.clientY-p.uy);if(Math.abs(passo)>2){const g=Math.sign(passo);if(p.dir&&g!==p.dir)p.giri++;p.dir=g}p.ux=e.clientX;p.uy=e.clientY;ultimo=T;
 if(!p.modo&&m>12){if(['capelli','fronte'].includes(p.z))p.modo='carezza';else if(['guance','naso','orecchie','bocca','occhi'].includes(p.z)){p.modo='tira';Object.assign(tira,{x:p.x0,y:p.y0,r:{naso:44,orecchie:48,guance:66,bocca:52,occhi:44}[p.z],vx:0,vy:0});FX.gomma()}else if(['barba','molla'].includes(p.z)){p.modo='testa';p.x=p.y=p.a=0;di(pesca('testa'))}else p.modo='gratta'}
 if(p.modo==='tira'){const r=-a*Math.PI/180,q=Math.min(1,95/Math.max(1,m/s)),x=dX/s*q,y=dY/s*q;tira.dx=x*Math.cos(r)-y*Math.sin(r);tira.dy=x*Math.sin(r)+y*Math.cos(r);va+=lim(dX*.25,-14,14)}
 else if(p.modo==='testa'){p.x=lim(dX/s*.6,-110,110);p.y=lim(dY/s*.7,-120,26);p.a=lim(dX/s*.16,-30,30)}
 else if(p.modo==='carezza'){piacere=.7;va+=lim(passo*.8,-20,20);if(p.via>(p.cuore||60)){p.cuore=p.via+70;lancia('❤️',e.clientX+R(-20,20),e.clientY-26)}if(p.via>150&&T>(p.dico||0)&&T>parlaFino){p.dico=T+3.2;di(pesca('carezza'))}}
 else if(p.modo==='gratta'){vbx+=lim(passo*3,-60,60);if(p.via>120&&T>(p.dico||0)&&T>parlaFino){p.dico=T+3;lancia('😂',e.clientX,e.clientY-20,28);di(pesca('maglione'))}}});
const lascia=e=>{const p=presa;if(!p||e.pointerId!==p.id)return;presa=null;if(!p.modo&&e.type==='pointerup')reagisci(p.z,p.x0,p.y0,e.clientX,e.clientY);else if(p.modo==='tira'){va+=tira.dx*3;FX.boing();di(pesca(p.z==='naso'?'naso':p.z==='guance'?'guance':'tiro'))}else if(p.modo==='testa'){FX.boing();if(T>parlaFino)di(pesca('molla'))}ultimo=T;noia=18};
area.addEventListener('pointerup',lascia);area.addEventListener('pointercancel',lascia);
/* scuoti il telefono: la testa balla */
let um=null,scosse=0;addEventListener('devicemotion',e=>{const g=e.accelerationIncludingGravity;if(!g||g.x==null)return;if(um){const dx=g.x-um[0],dy=g.y-um[1],f=Math.hypot(dx,dy);if(f>2.5){va+=lim(dx*14,-160,160);vy+=lim(-dy*16,-180,180);ultimo=T;if(dorme&&f>7){dorme=false;di(pesca('sveglia'))}}scosse=Math.max(0,scosse-.12)+(f>13?1:0);if(scosse>5&&T>parlaFino+1){scosse=0;FX.boing();di(pesca('scossa'))}}um=[g.x,g.y]});
/* ---------- tasti ---------- */
const foglio=$('#foglio');let quale=null;function chiudiFoglio(){foglio.classList.remove('su');quale=null;if(document.activeElement&&document.activeElement.blur)document.activeElement.blur()}
const nomeCap=c=>di(pesca(c?(Math.random()<.6?c:'cappello'):'nudo'));
function apri(k){if(quale===k)return chiudiFoglio();quale=k;ultimo=T;foglio.classList.add('su');
 if(k==='dillo'){foglio.innerHTML='<h2>Cosa gli faccio dire?</h2><form><input maxlength="160" enterkeyhint="send" autocomplete="off" aria-label="Frase da dire" placeholder="Scrivi una frase"><button>Dillo</button></form><p id="aiuto">Prova anche a toccarlo dappertutto, tirargli il naso, accarezzargli i capelli o scuotere il telefono.</p><button class="pieno" id="inst">Installa sul telefono</button>';const i=$('#foglio input');i.focus();$('#foglio form').onsubmit=e=>{e.preventDefault();const t=i.value.trim();if(!t)return;dorme=false;chiudiFoglio();va+=R(-80,80);di(t)};if(dp){$('#inst').style.display='block';$('#inst').onclick=async()=>{dp.prompt();await dp.userChoice;dp=null;chiudiFoglio()}}}
 if(k==='cappello'){foglio.innerHTML='<h2>Che cappello gli metti?</h2><div class="gr">'+CAPPELLI.map(([c,n])=>`<button data-c="${c||''}" aria-pressed="${P.cap===c}">${c?`<img src="img/${c}.webp" alt="">`:'<span style="font-size:28px">🙂</span>'}${n}</button>`).join('')+'</div>';foglio.querySelectorAll('[data-c]').forEach(b=>b.onclick=()=>{P.cap=b.dataset.c||null;salva();misura();dorme=false;vy+=200;FX.pof();chiudiFoglio();nomeCap(P.cap)})}
 if(k==='posto'){foglio.innerHTML='<h2>Dove lo porti?</h2><div class="gr">'+POSTI.map(([n,b],i)=>`<button data-p="${i}" aria-pressed="${P.posto===i}"><i style="background:${b}"></i>${n}</button>`).join('')+'</div>';foglio.querySelectorAll('[data-p]').forEach(b=>b.onclick=()=>{P.posto=+b.dataset.p;salva();posto();chiudiFoglio();va+=140;di(['Che bel sole!','Buonanotte, luna.','Al mare col maglione, bravo.','Signore e signori, eccomi!'][P.posto])})}}
const posto=()=>{$('#scena').style.background=(POSTI[P.posto]||POSTI[0])[1]},vocet=()=>{const b=$('[data-b=voce]');b.innerHTML=P.voce?'<span>🔊</span>Voce':'<span>🔇</span>Muto'};posto();vocet();
document.querySelectorAll('[data-b]').forEach(b=>b.onclick=()=>{audio();if(b.dataset.b==='voce'){P.voce=!P.voce;salva();vocet();chiudiFoglio();if(!P.voce){try{speechSynthesis.cancel()}catch(_){}parlaFino=T}di(P.voce?'Eccomi, mi senti?':'Sto zitto, ma parlo lo stesso.')}else apri(b.dataset.b)});
let dp=null;addEventListener('beforeinstallprompt',e=>{e.preventDefault();dp=e});if('serviceWorker' in navigator)navigator.serviceWorker.register('sw.js').catch(()=>{});
document.addEventListener('visibilitychange',()=>{if(document.hidden)try{speechSynthesis.cancel()}catch(_){}});
if(P.cap===null&&!localStorage.getItem('molla')){const g=new Date();if(g.getMonth()===11&&g.getDate()>7||g.getMonth()===0&&g.getDate()<7)P.cap='natale';misura()}
requestAnimationFrame(giro);setTimeout(()=>{const g=new Date(),h=g.getHours();di(g.getMonth()===11&&(g.getDate()===24||g.getDate()===25)?(g.getDate()===24?'Buona vigilia! Toccami.':'Buon Natale! Toccami.'):h<5?'Ancora sveglio? Toccami.':h<13?'Buongiorno! Toccami.':h<18?'Ciao! Toccami.':'Buonasera! Toccami.',true)},700);
window.Molla={zona,fuori,dentro,FRASI,get s(){return{a,tx,ty,bx,occ,bocca,dorme,T,tira,presa}},addormenta(){ultimo=T-100}};
