/* Massi a molla, seconda parte: capelli, vestiti, "Fai" (balli, giochi...) e impostazioni. Si carica dopo app.js */
const TINTE=[[null,'I suoi','#8d7a63'],['nero','Neri','#2a2624'],['castano','Castani','#6b3f22'],['biondo','Biondi','#e2b34a'],['rosso','Rossi','#c4491d'],['bianco','Bianchi','#eeeae2'],['blu','Blu','#2f6fe0'],['verde','Verdi','#36a852'],['viola','Viola','#8b45c9'],['rosa','Rosa','#ee5fa0'],['arco','Arcobaleno',null]];
const TAGLI=[[null,'I suoi','🙂'],['cresta','Cresta','🐓'],['ricci','Ricci','🐑'],['lunghi','Lunghi','🎸'],['ciuffo','Ciuffo','🕺'],['pelato','Pelato','🥚']];
const STOFFE=[[null,'Il suo','linear-gradient(135deg,#1d1d1f 50%,#1f2f55 50%)'],['#c9252d','Rosso','#c9252d'],['#1f6fd1','Blu','#1f6fd1'],['#2f9e4f','Verde','#2f9e4f'],['#f2b21b','Giallo','#f2b21b'],['#8b45c9','Viola','#8b45c9'],['#f06a9b','Rosa','#f06a9b'],['#ece8df','Bianco','#ece8df']];
const FACCIA=[[null,'Niente','🙂'],['vista','Da vista','👓'],['sole','Da sole','🕶️'],['cuori','A cuore','😍'],['benda','Pirata','🏴‍☠️'],['baffi','Baffoni','🥸']];
Object.assign(FRASI,{
 pelo:['Nuovo taglio, nuova vita.','Quanto ti devo, barbiere?','Mi riconosci ancora?','Adesso sì che faccio colpo.'],pelato:['Oh, che fresco in testa!','Almeno risparmio lo shampoo.'],cresta:['Punk non è morto!','Largo, passa la cresta!'],ricci:['Guarda che riccioli!','Ci si perde il pettine.'],lunghi:['Adesso mi manca la chitarra.','Sembro un cantante rock.'],ciuffo:['Che ciuffo, ragazzi!','Stasera si balla.'],
 stoffa:['Bello, della mia misura.','Vado a una festa?','Che eleganza!','Questo me lo tengo.'],faccia:['Adesso ci vedo benissimo.','Chi è questo bel ragazzo?','Che stile, eh?'],
 barza:['Che fa un gallo in mezzo al mare? Galleggia!','Qual è il colmo per un elettricista? Non fare scintille.','Che cosa fa una mucca in ascensore? Va su e giù, ma il latte lo fa giù.','Qual è il colmo per un giardiniere? Piantare la fidanzata.','Dottore, ho paura dei numeri pari! E da quando? Da due anni.','Che fa un orologio a dieta? Perde i minuti.','Qual è il colmo per una molla? Essere giù di tono. Ma io torno sempre su!','Un pesce chiede a un altro: che fa tuo figlio? Nuota!'],
 oracolo:['Sì, sicuro.','No, lascia perdere.','Forse. Dipende da quanto mi accarezzi.','La molla dice sì.','La molla dice no.','Chiedimelo dopo il caffè.','Certo, vai tranquillo.','Mah, io aspetterei domani.','Ci puoi scommettere un caffè.'],
 starnuto:['Et, et, etciù! Scusate.','Etciù! Mi è partita la testa.'],
 bravo:['Preso!','Giusto!','Bravo!','Sì, lì!'],sbaglio:['No, lì no!','Hai sbagliato!','Ma dove tocchi?'],
});
/* ---------- capelli: si ricolora solo la zona dei capelli della foto (misure della foto: 648 x 966) ---------- */
const mano=(c,p)=>{c.beginPath();p.forEach(([x,y],i)=>i?c.lineTo(x,y):c.moveTo(x,y));c.closePath();c.fill()};
const tela=(w,h)=>{const c=document.createElement('canvas');c.width=w;c.height=h;return c};
const rgb=h=>[1,3,5].map(i=>parseInt(h.slice(i,i+2),16)),hsl=(h,s,l)=>{const k=n=>(n+h/30)%12,A=s*Math.min(l,1-l),f=n=>255*(l-A*Math.max(-1,Math.min(k(n)-3,9-k(n),1)));return[f(0),f(8),f(4)]};
const LINEA=[[38,498],[46,440],[57,360],[60,290],[62,225],[78,175],[118,138],[190,122],[260,118],[330,124],[410,124],[475,130],[520,150],[552,190],[572,250],[579,330],[580,410],[588,480],[597,518]];
const mCap={};function mascheraCapelli(largo){if(mCap[largo])return mCap[largo];const c=tela(648,966),x=c.getContext('2d');x.filter=`blur(${largo?7:3}px)`;if(largo){x.lineWidth=30;x.lineJoin='round';x.beginPath();LINEA.slice(1,-1).forEach(([a,b],i)=>i?x.lineTo(a,b):x.moveTo(a,b));x.stroke()}mano(x,[...LINEA,[618,482],[660,470],[660,-20],[-20,-20],[-20,452],[22,462]]);return mCap[largo]=x.getImageData(0,0,648,966).data}
const tinta=()=>{const t=TINTE.find(t=>t[0]===P.capCol)||TINTE[0];return t[2]};
const coloreA=x=>P.capCol==='arco'?hsl(lim(x/377,0,1)*300,.85,.55):rgb(tinta());
function rifaiTesta(){const im=img.testa;if(!im.complete||!im.naturalWidth)return;const st=P.capStile,rasa=st==='pelato'||st==='cresta';if(!P.capCol&&!rasa){pelleTesta=null;rifare=true;return}
 const c=tela(648,966),x=c.getContext('2d');x.drawImage(im,0,0,648,966);const D0=x.getImageData(0,0,648,966),d=D0.data,m=mascheraCapelli(rasa?1:0);
 /* pelle sotto i capelli: il colore della fronte portato in su, più scuro verso il bordo */
 const stretta=rasa?mascheraCapelli(0):null;let bordo=null,sf=null;if(rasa){const b=tela(648,966),y=b.getContext('2d');y.filter='blur(9px)';y.drawImage(im,0,0,648,966);sf=y.getImageData(0,0,648,966).data;bordo=new Float32Array(720);for(let k=0;k<720;k++){const g=k/720*Math.PI*2,cx=Math.cos(g),sy=Math.sin(g);let r=40;for(;r<470;r+=2){const X=Math.round(320+cx*r),Y=Math.round(330+sy*r);if(X<0||Y<0||X>647||m[(Y*648+X)*4+3]>8)break}bordo[k]=Math.max(20,r-24)}}
 for(let Y=0;Y<530;Y++)for(let X=0;X<648;X++){const i=(Y*648+X)*4,q=m[i+3]/255;if(q<.01||d[i+3]<4)continue;const l=(d[i]*.3+d[i+1]*.59+d[i+2]*.11)/255;let r=d[i],g=d[i+1],b=d[i+2];
  if(P.capCol&&(!rasa||st==='cresta')){const t=coloreA(X/1.7188),chiari=Math.pow(l/.47,1.15),luce=Math.max(0,l-.68)*1.5;r=t[0]*chiari+255*luce;g=t[1]*chiari+255*luce;b=t[2]*chiari+255*luce}
  if(rasa){const dx=X-320,dy=Y-330,R0=Math.hypot(dx,dy),k=Math.floor((Math.atan2(dy,dx)/(Math.PI*2)+1)%1*720),rb=bordo[k],j=(Math.round(330+dy/R0*rb)*648+Math.round(320+dx/R0*rb))*4,h=lim((R0-rb)/(st?95:95),0,1.5),om=1.02-.2*h*h+.16*Math.exp(-((X-250)**2/9000+(Y-62)**2/1400)),z=st==='cresta'?.34*stretta[i+3]/255:0;r=sf[j]*om*(1-z)+r*z*.8;g=sf[j+1]*om*(1-z)+g*z*.8;b=sf[j+2]*om*(1-z)+b*z*.8}
  d[i]+=(Math.min(255,r)-d[i])*q;d[i+1]+=(Math.min(255,g)-d[i+1])*q;d[i+2]+=(Math.min(255,b)-d[i+2])*q}
 x.putImageData(D0,0,0);pelleTesta=c;rifare=true}
/* ciocche disegnate, sopra la testa (misure della statuina; il foglio parte da -130,-230) */
const FX0=-130,FY0=-230,FS=1.7;let ciocche=null,occhiali=null;
const foglia=()=>{const c=tela(640*FS,930*FS),x=c.getContext('2d');x.scale(FS,FS);x.translate(-FX0,-FY0);return[c,x]};
const tono=(c,k)=>`rgb(${c.map(v=>Math.round(k>1?v+(255-v)*(k-1):v*k)).join()})`;
function ciocca(x,p0,p1,p2,w,k){const c=coloreA((p0[0]+p2[0])/2),n=16,A=[],B=[],M=[];for(let i=0;i<=n;i++){const t=i/n,u=1-t,X=u*u*p0[0]+2*u*t*p1[0]+t*t*p2[0],Y=u*u*p0[1]+2*u*t*p1[1]+t*t*p2[1],dx=2*u*(p1[0]-p0[0])+2*t*(p2[0]-p1[0]),dy=2*u*(p1[1]-p0[1])+2*t*(p2[1]-p1[1]),h=Math.hypot(dx,dy)||1,q=w*Math.sin(Math.min(1,.35+t*.65)*Math.PI*.98)*.5+.4;A.push([X-dy/h*q,Y+dx/h*q]);B.unshift([X+dy/h*q,Y-dx/h*q]);M.push([X-dy/h*q*.35,Y+dx/h*q*.35])}
 x.fillStyle=tono(c,k*.55);mano(x,[...A.map(([a,b])=>[a+1.5,b+1.5]),...B]);x.fillStyle=tono(c,k);mano(x,[...A,...B]);x.strokeStyle=tono(c,Math.min(1.75,k+.35));x.lineWidth=Math.max(.8,w*.14);x.lineCap='round';x.beginPath();M.slice(3,12).forEach(([a,b],i)=>i?x.lineTo(a,b):x.moveTo(a,b));x.stroke()}
function rifaiCiocche(){const st=P.capStile;ciocche=null;if(!st||st==='pelato')return;const[c,x]=foglia(),sp=x=>378-x;
 if(st==='cresta')for(let f=0;f<3;f++)for(let i=0;i<=16;i++){const q=i/16*2-1,al=-150+Math.abs(q)*70+f*38;ciocca(x,[188+q*34,72-Math.abs(q)*4],[188+q*46+R(-5,5),0],[188+q*92+R(-9,9),al+R(-12,12)],19,R(.72,1.12))}
 if(st==='ciuffo')for(let f=0;f<3;f++)for(let i=0;i<=20;i++){const q=i/20;ciocca(x,[76+q*216,74-Math.sin(q*3.14)*6-f*9],[50+q*200,-95+q*40+f*22],[165+q*170+R(-8,8),-62+q*70+f*22+R(-6,6)],20,R(.7,1.12))}
 if(st==='lunghi'){for(const giro of[0,1])for(let i=0;i<76;i++){const v=i/76,X=u=>giro?sp(u):u;ciocca(x,[X(R(84,176)),R(0,34)],[X(R(-84,-26)+v*34),R(60,140)],[X(R(-34,30)+v*30),R(500,610)],R(17,27),R(.62,1.12))}}
 if(st==='ricci'){const L=[];for(let i=0;i<330;i++){const g=Math.PI*(.9+1.2*Math.random()),al=Math.max(0,-Math.sin(g)),k=R(.95-.29*al,1.19);L.push([188+Math.cos(g)*176*k,212+Math.sin(g)*218*k])}for(const[X,Y]of L){const r=R(10,17),cc=coloreA(X),k=R(.65,1.1);x.lineCap='round';x.fillStyle=tono(cc,k*.5);x.beginPath();x.arc(X,Y+1.5,r+2,0,7);x.fill();const g=R(0,6);for(const[w,t]of[[r*.62,k],[r*.18,Math.min(1.7,k+.4)]]){x.strokeStyle=tono(cc,t);x.lineWidth=w;x.beginPath();for(let q=0;q<=26;q++){const z=q/26,h=r*(1-z*.75);x[q?'lineTo':'moveTo'](X+Math.cos(g+z*8.5)*h,Y+Math.sin(g+z*8.5)*h)}x.stroke()}}}
 ciocche=c}
function rifaiFaccia(){occhiali=null;const o=P.faccia;if(!o)return;const[c,x]=foglia(),E=[[101,268],[252,270]];x.lineJoin=x.lineCap='round';
 const aste=(col,w)=>{x.strokeStyle=col;x.lineWidth=w;x.beginPath();x.moveTo(52,258);x.lineTo(14,276);x.moveTo(301,260);x.lineTo(358,282);x.moveTo(150,262);x.quadraticCurveTo(176,246,203,263);x.stroke()};
 if(o==='vista'){aste('#26211f',8);for(const[a,b]of E){x.beginPath();x.roundRect(a-50,b-38,100,76,32);x.fillStyle='#ffffff22';x.fill();x.strokeStyle='#26211f';x.lineWidth=8;x.stroke();x.strokeStyle='#ffffff55';x.lineWidth=2;x.stroke()}}
 if(o==='sole'){aste('#15151a',9);for(const[a,b]of E){x.beginPath();x.roundRect(a-52,b-34,104,76,[14,14,38,38]);const g=x.createLinearGradient(0,b-34,0,b+42);g.addColorStop(0,'#08080c');g.addColorStop(1,'#3d3a52');x.fillStyle=g;x.fill();x.strokeStyle='#15151a';x.lineWidth=7;x.stroke();x.strokeStyle='#ffffff88';x.lineWidth=5;x.beginPath();x.moveTo(a-32,b+4);x.lineTo(a-12,b-20);x.stroke()}}
 if(o==='cuori'){aste('#d81e5b',8);for(const[a,b]of E){x.beginPath();x.moveTo(a,b+44);x.bezierCurveTo(a-78,b-4,a-46,b-54,a,b-20);x.bezierCurveTo(a+46,b-54,a+78,b-4,a,b+44);x.fillStyle='#ff4d8dcc';x.fill();x.strokeStyle='#d81e5b';x.lineWidth=7;x.stroke();x.strokeStyle='#ffffffaa';x.lineWidth=5;x.beginPath();x.moveTo(a-32,b-2);x.lineTo(a-20,b-20);x.stroke()}}
 if(o==='benda'){x.strokeStyle='#17130f';x.lineWidth=9;x.beginPath();x.moveTo(24,150);x.quadraticCurveTo(170,190,346,300);x.stroke();x.fillStyle='#17130f';x.beginPath();x.moveTo(204,232);x.quadraticCurveTo(255,212,304,246);x.quadraticCurveTo(300,318,254,318);x.quadraticCurveTo(208,306,204,232);x.fill();x.strokeStyle='#5b4a3a';x.lineWidth=2.5;x.setLineDash([6,6]);x.stroke()}
 if(o==='baffi'){for(let f=0;f<2;f++)for(const v of[1,-1])for(let i=0;i<13;i++){const q=i/13;ciocca(x,[176+v*(1-q)*30,366+f*8+q*6],[176+v*(44+q*34),392+f*8+q*16],[176+v*(112+q*16),346+R(-7,7)+q*14],14,R(.7,1.08))}}
 occhiali=c}
/* app.js lo chiama prima del cappello */
function strati(x){const alto=P.cap&&(P.capStile==='cresta'||P.capStile==='ciuffo');for(const c of[alto?null:ciocche,occhiali]){if(!c)continue;const[X,Y]=fuori(0,0);x.save();x.translate(X,Y);x.rotate(a*Math.PI/180);x.drawImage(c,FX0*s,FY0*s,640*s,930*s);x.restore()}}
/* ---------- vestiti: foto del corpo 648 x 898 ---------- */
let mCor=null;const ZCOR={magl:[[[215,60],[232,28],[262,28],[262,52],[300,60],[342,54],[342,28],[372,30],[384,62],[450,95],[490,230],[440,345],[424,342],[405,300],[378,344],[300,350],[230,338],[200,298],[182,345],[160,340],[112,230],[155,90]]],jeans:[[[186,352],[205,357],[228,336],[300,349],[378,343],[392,357],[428,352],[420,590],[330,590],[322,470],[303,404],[290,470],[278,584],[180,574]]],scar:[[[186,568],[274,582],[278,646],[215,702],[125,702],[112,650],[150,606]],[[332,582],[424,570],[468,606],[492,660],[484,706],[400,706],[328,646]]]};
function rifaiCorpo(){const im=img.corpo;if(!im.complete||!im.naturalWidth)return;if(!P.magl&&!P.jeans&&!P.scar){stoffaCorpo=null;pezzi=tagliaCorpo(im);return}if(!mCor){mCor={};for(const k in ZCOR){const c=tela(648,898),x=c.getContext('2d');x.filter='blur(1.5px)';ZCOR[k].forEach(p=>mano(x,p));mCor[k]=x.getImageData(0,0,648,898).data}}
 const c=tela(648,898),x=c.getContext('2d');x.drawImage(im,0,0,648,898);const D0=x.getImageData(0,0,648,898),d=D0.data;
 for(const k in ZCOR){if(!P[k])continue;const t=rgb(P[k]),m=mCor[k],med=k==='jeans'?.2:.15;for(let i=0;i<d.length;i+=4){const q=m[i+3]/255;if(q<.01||d[i+3]<4)continue;const pelle=lim((d[i]-d[i+2]-34)/24,0,1);if(pelle>=1)continue;const l=(d[i]*.3+d[i+1]*.59+d[i+2]*.11)/255,f=.3+.62*Math.pow(l/med,.75),w=Math.max(0,l-.42)*1.1,z=q*(1-pelle);for(let j=0;j<3;j++)d[i+j]+=(Math.min(255,t[j]*Math.min(1.25,f)+255*w)-d[i+j])*z}}
 x.putImageData(D0,0,0);stoffaCorpo=c;pezzi=tagliaCorpo(c)}
function rifai(){rifaiTesta();rifaiCiocche();rifaiFaccia();rifaiCorpo();misura()}
Promise.all(['testa','corpo'].map(k=>img[k].decode?img[k].decode().catch(()=>{}):0)).then(rifai);
/* ---------- il palco: il corpo è tagliato in busto, due gambe e palco, così può camminare ---------- */
let pezzi=null,cam=0,meta=null,passo=0,forza=0,poiRecita=null;
function tagliaCorpo(im){const g=(f,...pp)=>{const c=tela(648,898),x=c.getContext('2d');x.filter=`blur(${f}px)`;pp.forEach(p=>mano(x,p));x.filter='none';x.globalCompositeOperation='source-in';x.drawImage(im,0,0,648,898);return c};
 const sinistra=[[180,352],[303,352],[303,404],[292,470],[279,584],[279,640],[262,668],[222,704],[128,706],[108,672],[116,645],[150,604],[182,572]],destra=[[303,352],[432,352],[424,574],[470,606],[492,652],[490,700],[430,712],[372,688],[326,648],[330,584],[320,470],[303,404]];
 return{su:g(1,[[0,-9],[648,-9],[648,330],[440,352],[420,372],[415,398],[303,406],[196,398],[186,372],[165,352],[0,330]]),sx:g(1,sinistra),dx:g(1,destra)}}
function palco(x){/* più largo di prima, così c'è posto per camminare */const cx=ox-cam*s+176*s,cy=oy+(YC+392)*s,rx=Math.min(212*s,W/2-10),ry=60*s,h=66*s;
 x.fillStyle='#0003';x.beginPath();x.ellipse(cx,cy+h+8*s,rx*1.08,ry*1.02,0,0,7);x.fill();
 let g=x.createLinearGradient(cx-rx,0,cx+rx,0);[[0,'#0b0b0c'],[.13,'#3a3a3d'],[.24,'#161617'],[.6,'#1d1d1f'],[.86,'#2f2f32'],[1,'#09090a']].forEach(([a,b])=>g.addColorStop(a,b));x.fillStyle=g;x.beginPath();x.ellipse(cx,cy+h,rx,ry,0,0,Math.PI);x.lineTo(cx-rx,cy);x.ellipse(cx,cy,rx,ry,0,Math.PI,0,true);x.closePath();x.fill();
 g=x.createLinearGradient(cx-rx*.5,cy-ry,cx+rx*.4,cy+ry);[[0,'#1c1c1e'],[.45,'#34343a'],[.6,'#232326'],[1,'#121213']].forEach(([a,b])=>g.addColorStop(a,b));x.fillStyle=g;x.beginPath();x.ellipse(cx,cy,rx,ry,0,0,7);x.fill();x.strokeStyle='#55555c';x.lineWidth=2*s;x.beginPath();x.ellipse(cx,cy,rx-s,ry-s,0,.15,Math.PI-.15);x.stroke()}
function disegnaCorpo(x){palco(x);if(!pezzi)return;const K=377/648,on=Math.sin(passo),lato=Math.sign(meta==null?1:meta-cam)||1;
 x.save();x.translate(ox,oy);x.scale(s,s);
 x.fillStyle='#0006';x.beginPath();x.ellipse(176,YC+386,112,20,0,0,7);x.fill();
 x.transform(1,0,-bx/500,1,bx*1080/500,0);
 for(const[c,px,q]of[[pezzi.sx,142,on],[pezzi.dx,210,-on]]){const alza=Math.max(0,q)*forza,gira=(q>0?-1:1)*Math.cos(passo)*.0+lato*q*-.1*forza;x.save();x.translate(px,YC+215);x.rotate(gira);x.scale(1,1-alza*.09);x.translate(-px,-YC-215);x.drawImage(c,0,YC-alza*5,648*K,898*K);x.restore()}
 x.save();x.translate(176,YC+230);x.rotate(on*.022*forza);x.translate(-176,-YC-230);x.drawImage(pezzi.su,0,YC-Math.abs(on)*4*forza,648*K,898*K);x.restore();x.restore()}
/* chiamato a ogni fotogramma da app.js */
function cammina(d){const fermo=presa||dorme||ballo>T||gioco||rec;if(meta!=null&&!fermo){const v=lim((meta-cam)*3,-52,52);cam+=v*d;passo+=d*9.5;forza+=(1-forza)*Math.min(1,d*7);va+=Math.sin(passo)*62*d;vy+=Math.abs(Math.cos(passo))*-60*d;ultimo=Math.max(ultimo,T-noia+1);if(Math.floor(passo/Math.PI)!==Math.floor((passo-d*9.5)/Math.PI))suono(95,60,.06,'sine',.12);if(Math.abs(meta-cam)<3){meta=null;const f=poiRecita;poiRecita=null;if(f)f()}}else{forza*=Math.max(0,1-d*8);if(forza<.02){forza=0;passo=0}}
 ox=(W-LW*s)/2+cam*s}
const largo=()=>Math.min(90,Math.max(20,(W/2-10)/s-125));
function vaiA(x,f){sveglialo();meta=lim(x,-largo(),largo());poiRecita=f||null}
const altrove=()=>(cam>0?-1:1)*R(.45,1)*largo();
function recita(){va+=R(-120,120);vy-=120;ultimo=T;di(pesca('teatro'))}
function spettacolo(){sveglialo();ferma();let n=0;const v=()=>vaiA(n===3?0:(n%2?1:-1)*largo(),()=>{if(n++<3){recita();const q=setInterval(()=>{if(poiRecita||meta!=null||!atto){clearInterval(q);return}if(T>parlaFino+.7){clearInterval(q);v()}},200)}else{atto=false;di('Grazie, pubblico! Troppo buoni!');for(let i=0;i<8;i++)lancia(['🌹','👏','⭐'][i%3],R(30,W-30),H*.55,30)}});atto=true;v()}
let atto=false;
FRASI.teatro=['Essere o non essere, questo è il problema!','O Romeo, Romeo! Perché sei tu, Romeo? Ah no, sono Massi.','Signori, la vita è un palcoscenico. Il mio è piccolo, ma è mio.','Un cavallo! Un cavallo! Il mio regno per un caffè!','Nel mezzo del cammin di nostra vita, mi ritrovai su una molla.','Silenzio in sala! Adesso viene il pezzo forte.','E lei mi disse: resta. E io restai, tanto sono di plastica.','Tutto il mondo è teatro, e io ho la testa che balla.'];
/* ---------- quello che sa fare ---------- */
let ballo=0,canto=null,gioco=null,rec=null,pTocco=0;
const smetti=()=>{atto=false;meta=null;poiRecita=null},sveglialo=()=>{dorme=false;ultimo=T;noia=18},ferma=()=>{smetti();ballo=0;clearInterval(canto);canto=null;if(gioco)finisci(true);if(rec)rec.butta()};
const nota=(f,d,v=.12,t='triangle')=>suono(f,f*.995,d,t,v);
function balla(){sveglialo();ferma();ballo=T+11;let n=0;const B=[196,0,196,247,294,0,247,196,220,0,220,262,330,0,294,247];canto=setInterval(()=>{if(T>ballo||document.hidden){clearInterval(canto);canto=null;ballo=0;if(!document.hidden)di('Uff, che balletto!');return}if(n%2===0)suono(130,48,.13,'sine',.3);if(n%4===2)suono(1900,900,.05,'square',.03);const f=B[n%16];if(f)nota(f*2,.16,.07,'square');n++;if(n%8===4)lancia('🎵',R(40,W-40),H*.45,30)},210);di('Musica, maestro!',true);(function g(){if(T>=ballo)return;const b=T*Math.PI*2/.84;va+=Math.sin(b)*26;vbx+=Math.cos(b)*42;vy+=Math.sin(b*2)*34;requestAnimationFrame(g)})()}
function canta(){sveglialo();ferma();/* Jingle Bells, Pierpont 1857 */const N=[[330,1],[330,1],[330,2],[330,1],[330,1],[330,2],[330,1],[392,1],[262,1.5],[294,.5],[330,4],[349,1],[349,1],[349,1.5],[349,.5],[349,1],[330,1],[330,1],[330,.5],[330,.5],[330,1],[294,1],[294,1],[330,1],[294,2],[392,2]];let t=0;const id=canto=setInterval(()=>{},1e6),q=250;di('La la la, la la la!',true);parlaFino=T+N.reduce((a,b)=>a+b[1],0)*q/1000;for(const[f,l]of N){setTimeout(()=>{if(canto!==id||document.hidden)return;nota(f,l*q/1000*.95,.2,'sawtooth');va+=R(-50,50);lancia('🎶',W/2+R(-90,90),H*.4)},t);t+=l*q}setTimeout(()=>{if(canto===id){canto=null;di('Grazie, grazie! Troppo buoni.')}},t+200)}
function salta(){sveglialo();ferma();[0,520,1040].forEach((t,i)=>setTimeout(()=>{vy-=900;va+=R(-160,160);FX.boing()},t));di('Hop, hop, hop!')}
function starnuto(){sveglialo();ferma();va-=120;di(pesca('starnuto'));setTimeout(()=>{va+=420;vy-=500;vbx+=200;suono(900,120,.3,'sawtooth',.1);for(let i=0;i<6;i++)lancia('💦',W/2+R(-70,70),H*.45+R(-20,20),22)},900)}
const NUM=['mezzanotte','l\'una','le due','le tre','le quattro','le cinque','le sei','le sette','le otto','le nove','le dieci','le undici','mezzogiorno'];
function ore(){sveglialo();ferma();const g=new Date(),h=g.getHours(),m=g.getMinutes(),n=NUM[h===12?12:h%12]||'',una=h%12<=1&&h!==0||h===0;di((h===0||h===12||h%12===1?'È ':'Sono ')+n+(m?` e ${m===1?'un minuto':m===30?'mezza':m===15?'un quarto':m}`:' in punto')+'. '+(h<6?'Ma tu non dormi mai?':h<12?'Il caffè l\'hai preso?':h<15?'Hai mangiato?':h<20?'Come passa il tempo!':'Tra poco si dorme.'))}
function oracolo(){sveglialo();ferma();va+=260;vy-=200;FX.boing();di('Fammi una domanda, a voce o in testa.');foglio.innerHTML='<h2>Pensa a una domanda da sì o no</h2><button class="pieno largo" id="risp">Rispondi, molla!</button>';foglio.classList.add('su');quale='oracolo';$('#risp').onclick=()=>{chiudiFoglio();va+=R(0,1)<.5?-300:300;vy-=300;FX.boing();setTimeout(()=>di(pesca('oracolo')),700)}}
/* ripete quello che dici, con la voce buffa */
async function ripeti(){sveglialo();ferma();try{speechSynthesis.cancel()}catch(_){}if(window.Nativo)Nativo.zitto();
 let st;try{st=await navigator.mediaDevices.getUserMedia({audio:true})}catch(_){di('Mi serve il microfono, se no non ti sento.');return}
 const mr=new MediaRecorder(st),pz=[];let via=false;const fine=()=>{clearTimeout(tm);if(mr.state!=='inactive')mr.stop()};rec={butta(){via=true;fine()}};mr.ondataavailable=e=>pz.push(e.data);
 mr.onstop=async()=>{st.getTracks().forEach(t=>t.stop());rec=null;if(quale==='ripeti')chiudiFoglio();if(via)return;try{const b=await audio().decodeAudioData(await new Blob(pz).arrayBuffer()),o=ac.createBufferSource(),g=ac.createGain(),v=1.38;o.buffer=b;o.playbackRate.value=v;g.gain.value=1.6*P.vol;o.connect(g).connect(ac.destination);$('#frase').classList.remove('su');sess++;parlaFino=T+b.duration/v;o.start();ultimo=T}catch(_){di('Non ho sentito niente. Riprova.')}};
 mr.start();foglio.innerHTML='<h2>Ti ascolto, parla!</h2><button class="pieno largo rosso" id="basta">Ho finito</button>';foglio.classList.add('su');quale='ripeti';$('#basta').onclick=fine;const tm=setTimeout(fine,9000)}
/* gioco: tocca il punto che dice, 30 secondi */
const BERSAGLI={naso:'il naso',bocca:'la bocca',barba:'la barba',occhi:'un occhio',orecchie:'un orecchio',guance:'una guancia',capelli:'i capelli',fronte:'la fronte',maglione:'la pancia',jeans:'i pantaloni',scarpe:'una scarpa',mani:'una mano'};
const conto=$('#conto');
function giocaSvelto(){sveglialo();ferma();gioco={p:0,fine:T+30.5,z:null};conto.style.display='flex';prossimo();(function g(){if(!gioco)return;ultimo=T;const r=Math.ceil(gioco.fine-T);if(r<=0)return finisci();conto.textContent=`${gioco.p} ${gioco.p===1?'punto':'punti'}  ·  ${r} s`;requestAnimationFrame(g)})()}
function prossimo(){const k=Object.keys(BERSAGLI).filter(z=>z!==gioco.z);gioco.z=k[Math.floor(Math.random()*k.length)];di('Toccami '+BERSAGLI[gioco.z]+'!')}
function finisci(zitto){const p=gioco.p;gioco=null;conto.style.display='none';if(zitto===true)return;const rec=p>P.record;if(rec){P.record=p;salva()}va+=300;vy-=400;FX.boing();if(rec)for(let i=0;i<10;i++)lancia('🎉',R(30,W-30),H*.5+R(-80,80),30);di(rec&&p?`Tempo! ${p} punti, è il tuo record!`:`Tempo! ${p} ${p===1?'punto':'punti'}. Il record è ${P.record}.`)}
function toccoGioco(z,X,Y){if(z===gioco.z){gioco.p++;FX.gomma();lancia('⭐',X,Y-20,34);va+=R(-120,120);prossimo()}else{suono(170,110,.25,'sawtooth',.1);va+=R(-60,60);lancia('❌',X,Y-20,26)}if(P.vibra&&navigator.vibrate)try{navigator.vibrate(18)}catch(_){}}
const COSE=[['Cammina e recita','🎭',spettacolo],['Balla','💃',balla],['Canta','🎄',canta],['Ripeti la mia voce','🎤',ripeti],['Gioco: svelto!','🎯',giocaSvelto],['Barzelletta','😂',()=>{sveglialo();ferma();di(pesca('barza'));setTimeout(()=>{for(let i=0;i<4;i++)lancia('😂',W/2+R(-90,90),H*.4,30)},2600)}],['Sì o no?','🔮',oracolo],['Salta','🦘',salta],['Starnuto','🤧',starnuto],['Che ore sono?','⏰',ore],['Dormi','😴',()=>{ferma();$('#frase').classList.remove('su');parlaFino=T;dorme=true;lancia('💤',W*.7,H*.3)}]];
/* ---------- fogli nuovi ---------- */
const griglia=(k,l,att,fn)=>`<div class="gr">${l.map(([v,n,x],i)=>`<button data-k="${k}" data-i="${i}" aria-pressed="${(att||null)===v}">${fn(x,v)}${n}</button>`).join('')}</div>`;
const pallino=(x)=>`<i style="background:${x||'linear-gradient(90deg,#e33,#fa0,#3b5,#37f,#a3d)'}"></i>`,faccina=x=>`<span style="font-size:28px">${x}</span>`;
let voci=[];const elencoVoci=()=>{try{voci=window.Nativo?JSON.parse(Nativo.voci()):speechSynthesis.getVoices().filter(v=>/^it/i.test(v.lang)).map(v=>v.name)}catch(_){voci=[]}return voci};
function foglioExtra(k){
 if(k==='capelli'){foglio.innerHTML='<h2>Taglio</h2>'+griglia('capStile',TAGLI,P.capStile,faccina)+'<h2>Colore</h2>'+griglia('capCol',TINTE,P.capCol,pallino);
  scelte({capStile:TAGLI,capCol:TINTE},(q,v)=>{if(P.cap&&q==='capStile'&&(v==='cresta'||v==='ciuffo')){P.cap=null;salva()}rifai();FX.pof();vy+=160;di(pesca(q==='capStile'&&v&&Math.random()<.7?v:'pelo'))},k)}
 if(k==='vestiti'){foglio.innerHTML='<h2>Maglione</h2>'+griglia('magl',STOFFE,P.magl,pallino)+'<h2>Pantaloni</h2>'+griglia('jeans',STOFFE,P.jeans,pallino)+'<h2>Scarpe</h2>'+griglia('scar',STOFFE,P.scar,pallino)+'<h2>Sulla faccia</h2>'+griglia('faccia',FACCIA,P.faccia,faccina);
  scelte({magl:STOFFE,jeans:STOFFE,scar:STOFFE,faccia:FACCIA},(q,v)=>{rifai();FX.gomma();vbx+=150;if(v)di(pesca(q==='faccia'?'faccia':'stoffa'))},k)}
 if(k==='fai'){foglio.innerHTML='<h2>Cosa gli fai fare?</h2><div class="gr">'+COSE.map(([n,e],i)=>`<button data-f="${i}">${faccina(e)}${n}</button>`).join('')+'</div>';foglio.querySelectorAll('[data-f]').forEach(b=>b.onclick=()=>{chiudiFoglio();COSE[+b.dataset.f][2]()})}
 if(k==='regola')regola()}
function scelte(L,fn,k){foglio.querySelectorAll('[data-k]').forEach(b=>b.onclick=()=>{const q=b.dataset.k,v=L[q][+b.dataset.i][0];P[q]=v;salva();sveglialo();foglio.querySelectorAll(`[data-k=${q}]`).forEach(o=>o.setAttribute('aria-pressed',o===b));fn(q,v)})}
const sicuro=t=>t.replace(/[&<>"]/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;'}[c]));
function regola(){const lev=(k,n,a,b,p)=>`<label class="riga">${n}<input type="range" data-r="${k}" min="${a}" max="${b}" step="${p}" value="${P[k]}"></label>`,sw=(k,n)=>`<button class="riga sw" role="switch" data-s="${k}" aria-checked="${!!P[k]}">${n}<b></b></button>`;
 foglio.innerHTML=`<h2>Come si chiama</h2><form id="fn"><input id="nome" maxlength="20" autocomplete="off" aria-label="Nome" value="${sicuro(P.nome)}"><button>Salva</button></form>
 <h2>Voce</h2>${lev('vol','Volume',0,1,.05)}${lev('tono','Grave o acuta',.4,1.8,.05)}${lev('vel','Lenta o veloce',.6,1.6,.05)}<button class="pieno largo" id="cv">Cambia voce</button>
 <h2>Frasi tue</h2><form id="fm"><input id="mia" maxlength="120" autocomplete="off" aria-label="Frase nuova" placeholder="Quando lo tocco dice…"><button>Aggiungi</button></form><div id="mie"></div>
 <h2>Comportamento</h2>${sw('vibra','Vibra quando lo tocchi')}${sw('chiacchiera','Parla da solo se ti fermi')}${sw('sonno','Si addormenta')}${sw('passeggia','Passeggia sul palco')}<button class="largo piano" id="zero">Rimetti tutto com'era</button>`;
 const mie=()=>{$('#mie').innerHTML=P.mie.map((f,i)=>`<div class="mia"><span>${sicuro(f)}</span><button data-t="${i}" aria-label="Togli ${sicuro(f)}">Togli</button></div>`).join('');foglio.querySelectorAll('[data-t]').forEach(b=>b.onclick=()=>{P.mie.splice(+b.dataset.t,1);salva();mie()})};mie();
 $('#fn').onsubmit=e=>{e.preventDefault();P.nome=$('#nome').value.trim()||'Massi';salva();$('#nome').value=P.nome;$('#nome').blur();di(`Piacere, ${P.nome}!`)};
 $('#fm').onsubmit=e=>{e.preventDefault();const t=$('#mia').value.trim();if(!t)return;P.mie.push(t);P.mie=P.mie.slice(-40);salva();$('#mia').value='';mie();di(t)};
 foglio.querySelectorAll('[data-r]').forEach(r=>r.onchange=()=>{P[r.dataset.r]=+r.value;salva();di('Così va bene?')});
 foglio.querySelectorAll('[data-s]').forEach(b=>b.onclick=()=>{const k=b.dataset.s;P[k]=!P[k];salva();b.setAttribute('aria-checked',P[k]);if(k==='vibra'&&P[k]&&navigator.vibrate)navigator.vibrate(40)});
 $('#cv').onclick=()=>{const l=elencoVoci();if(l.length<2){di('Su questo telefono ho solo questa voce.');return}P.voceN=l[(l.indexOf(P.voceN)+1)%l.length];salva();scegliVoce();di(`Voce numero ${l.indexOf(P.voceN)+1} di ${l.length}. Ti piace?`)};
 let certo=false;$('#zero').onclick=e=>{if(!certo){certo=true;e.target.textContent='Sicuro? Tocca ancora';return}Object.assign(P,{voce:true,cap:null,posto:0,capCol:null,capStile:null,magl:null,jeans:null,scar:null,faccia:null,nome:'Massi',vol:1,tono:.72,vel:1.06,voceN:null,vibra:true,chiacchiera:true,sonno:true,passeggia:true});salva();posto();vocet();scegliVoce();rifai();chiudiFoglio();di('Eccomi, come nuovo!')}}
/* tasto indietro del telefono: prima chiude quello che è aperto */
function mollaIndietro(){if(foglio.classList.contains('su')){if(rec)rec.butta();chiudiFoglio();return true}if(gioco||ballo>T||canto||atto){ferma();return true}return false}
document.addEventListener('visibilitychange',()=>{if(document.hidden){ferma();if(window.Nativo)Nativo.zitto()}});
window.smetti2=smetti;
