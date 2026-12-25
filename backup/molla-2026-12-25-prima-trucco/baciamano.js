/* Il baciamano (25/12/2026). Lei (Soraya, o Testa a molla donna) dice "Baciami la mano!" e allunga la mano: la tocchi e la baci.
   Se siete collegati, all'altro arriva la mano: si inchina, la bacia, e da lei compare il bacio. Lui può farlo anche da solo (Azioni, "Baciamano"). Si carica per ultimo. */
Object.assign(FRASI,{b_chiede:['Baciami la mano!','Su, da bravo: baciami la mano!','Un baciamano, grazie.'],b_attende:['E allora? La mano si stanca!'],b_grazie:['Che galante!','Così si fa, con le signore!','Ancora uno, dai!'],b_inchina:['Ai suoi piedi, signora!','Permette, madame?','Il mio inchino più bello!'],b_dopo:['Una mano così va baciata.','Sono un cavaliere, io.']});
for(const k in FRASI)if(k.startsWith('b_'))FRASI[k].forEach(f=>NORMALI.add(f));if(window.TESTA&&typeof FEMM==='object')FEMM['Sono un cavaliere, io.']='Sono una dama, io.';
const eLei=()=>!P.avatar&&(!!window.corpoSoraya||!!window.TESTA&&donna()),MANOB=PT(326,YC+84),FINEB=13;
Object.assign(AZIONI,{
 baciamano:{n:'Baciami la mano',e:'🫴',zitto:true,p:[[0,TASCA],[1,MANOB,0,()=>{if(!az.muta)di(pesca('b_chiede'))}],[6.5,MANOB,0,()=>{if(!az.baciata&&T>parlaFino)di(pesca('b_attende'))}],[FINEB,MANOB],[FINEB+.9,TASCA]]},
 inchino:{n:'Baciamano',e:'🙇',zitto:true,p:[[0,TASCA],[.8,PT(196,YC+92),0,()=>{if(!az.detto2)di(pesca('b_inchina'))}],[6.4,PT(196,YC+92)],[7.2,TASCA]],dopo:()=>di(pesca('b_dopo'))}});
/* ---------- il bacio sulla sua mano ---------- */
const puntoMano=()=>{const m=mano0(T-az.t);return[ox+(bx*.4+m[0]+16)*s,oy+(m[1]+8)*s]},schiocco=()=>{suono(500,1500,.13,'sine',.2);setTimeout(()=>suono(900,1700,.08,'sine',.12),120)};
const orme=[];function baciaMano(){if(!az||az.k!=='baciamano'||az.baciata)return false;az.baciata=T;const[X,Y]=puntoMano();schiocco();orme.push({X,Y,t:T});for(let i=0;i<8;i++)lancia(['❤️','💋','💖'][i%3],X+R(-50,40),Y+R(-30,20),R(22,36));va+=120;piacere=1.4;di(pesca('b_grazie'));return true}
/* risposta di chi ha fatto l'inchino dall'altra parte */
window.manoBaciata=n=>{if(live||rec||gioco||foglio.classList.contains('su'))return;baciaMano()};
document.addEventListener('pointerdown',e=>{if(e.target!==area||!az||az.k!=='baciamano'||az.baciata||T-az.t<.7)return;const[X,Y]=puntoMano();if(Math.hypot(e.clientX-X,e.clientY-Y)<62){e.stopPropagation();audio();baciaMano()}},true);
/* ---------- l'inchino, con la mano di lei che arriva da destra ---------- */
let inviaA=null;const piega0=e=>liscio(1.7,2.7,e)*(1-liscio(4.1,5.1,e));
const giroBa=giroGesti;giroGesti=function(d){giroBa(d);if(!az)return;const e=T-az.t;
 if(az.k==='baciamano'){if(az.baciata&&T-az.baciata>2.2&&e<FINEB)az.t=T-FINEB;if(e>1&&e<FINEB&&!az.baciata)va+=(6-a)*10*d;return}
 if(az.k!=='inchino')return;const q=piega0(e);if(q>0){ty+=(96*q-ty)*Math.min(1,d*12);tx+=(34*q-tx)*Math.min(1,d*12);vy=vx=0;va+=(13*q-a)*20*d;occ[0]=Math.max(occ[0],q*.95);occ[1]=Math.max(occ[1],q*.95)}
 if(e>2.9&&!az.bacio){az.bacio=T;smorfia={k:'bacio',t:T,fine:T+1.1,fatto:true};window.smorfiaOn=true;setTimeout(()=>{if(!document.hidden)schiocco()},200);const[X,Y]=manoLei(1);for(let i=0;i<7;i++)lancia(['❤️','💋','💕'][i%3],X+R(-30,50),Y+R(-40,10),R(22,34));if(inviaA&&window.Amici){Amici.manda('fai','baciata',inviaA);inviaA=null}}};
const manoLei=q=>[ox+(176+118)*s+(1-q)*(W*.7),oy+(YC+18)*s-(1-q)*20];
function disegnaMano(x,e){const q=liscio(.9,1.8,e)*(1-liscio(5,5.9,e));if(q<.01)return;const[X,Y]=manoLei(q);x.save();x.translate(X,Y+Math.sin(T*2.2)*2);x.scale(s,s);x.rotate(-.1);
 /* manica di velluto col pizzo */x.fillStyle=grad(x,0,-34,0,38,'#d2405a','#9a1c38','#5c0d20');x.beginPath();x.moveTo(74,-27);x.quadraticCurveTo(220,-58,900,-120);x.lineTo(900,60);x.quadraticCurveTo(220,52,74,29);x.fill();for(let i=0;i<7;i++)ov(x,'#fff',72+Math.sin(i*2)*3,-28+i*9.6,10,7);
 x.save();x.translate(44,2);x.rotate(-Math.PI/2);x.scale(1.5,1.5);dita(x,[[21,0,24,0,2],[23,1,2,1,-12],[9,-9,-14,-13,-32,-9,-45],[9,-2,-16,-4,-38,-1,-54],[9,6,-15,6,-36,9,-49],[8,12,-11,15,-26,18,-37],[9,-11,-2,-23,-8,-24,-20]]);for(const[u,v]of[[-8.500,-46],[-.8,-55],[9.200,-50],[18.200,-38]]){x.fillStyle='#c4122f';x.beginPath();x.ellipse(u,v,3.6,5.4,.1,0,7);x.fill();ov(x,'#ffffff99',u-1,v-2,1,2)}
 /* anello e bracciale */seg(x,'#f0c653',3,-7.500,-28,2,-30);ov(x,'#7fe0ff',-3,-31,3.4,3);x.restore();for(let i=0;i<6;i++)ov(x,'#ffe08a',62,-17+i*7,4.2,4.2);x.restore()}
const gestiBa=disegnaGesti;disegnaGesti=function(x){gestiBa(x);if(az&&az.k==='inchino'&&!az.sola)disegnaMano(x,T-az.t);
 if(az&&az.k==='baciamano'&&!az.baciata&&T-az.t>1.2&&T-az.t<FINEB){const[X,Y]=puntoMano(),r=26+5*Math.sin(T*5);x.save();x.strokeStyle='#fffb';x.lineWidth=3;x.setLineDash([7,7]);x.lineDashOffset=-T*20;x.beginPath();x.arc(X,Y,r,0,7);x.stroke();x.restore()}
 for(let i=orme.length-1;i>=0;i--){const o=orme[i],q=(T-o.t)/2;if(q>1){orme.splice(i,1);continue}x.save();x.globalAlpha=1-liscio(.6,1,q);x.font=`${Math.max(26,44*s+14)*(1+.3*Math.sin(Math.min(1,q*6)*Math.PI))}px sans-serif`;x.textAlign='center';x.fillText('💋',o.X,o.Y+8);x.restore()}};
/* ---------- con gli amici ---------- */
const libero=()=>!(live||rec||gioco),chiudiF=()=>{if(foglio.classList.contains('su'))chiudiFoglio()};
if(window.Amici&&Amici.FARE){const F=Amici.FARE;
 /* lei lo chiede: la mano si allunga da lei, l'altro si inchina e la bacia */
 F.baciamano=Object.assign(['🫴','Baciami la mano',()=>azione('baciamano')],{se:eLei,parte(){setTimeout(()=>{if(libero()){chiudiF();azione('baciamano')}},300)},arriva(n,id){di(`${n} dice: baciami la mano!`);setTimeout(()=>{if(libero()){inviaA=id;azione('inchino')}},2300)}});
 /* lui lo offre: si inchina lui, e lei allunga la mano */
 F.galante=Object.assign(['🙇','Baciale la mano',()=>azione('inchino')],{se:()=>!eLei(),parte(n,id){setTimeout(()=>{if(libero()){chiudiF();inviaA=id;azione('inchino')}},900)},arriva(n){if(!eLei()){di(`${n} si inchina!`);return void setTimeout(()=>{if(libero())azione('inchino')},1900)}azione('baciamano');az.muta=true;di(`${n} ti bacia la mano!`)}});
 /* dal menu Azioni: se c'è uno solo collegato, o uno scelto, arriva anche a lui */
 window.baciamanoQui=()=>{const a1=Amici.scelto,k=eLei()?'baciamano':'inchino';if(a1){Amici.manda('fai',eLei()?'baciamano':'galante',a1);if(k==='inchino')inviaA=a1}azione(k)}}
{const g=foglioExtra;foglioExtra=function(k){g(k);if(k!=='azioni')return;const b=foglio.querySelector('[data-az=baciamano]'),i=foglio.querySelector('[data-az=inchino]');if(b&&!eLei())b.remove();for(const q of[b,i])if(q)q.onclick=()=>{const z=q.dataset.az;chiudiFoglio();window.baciamanoQui&&(z==='baciamano')===eLei()?baciamanoQui():azione(z)}}}
ORDINI.unshift([/\b(baciami la mano|allunga la mano|fatti baciare la mano)\b/,()=>eLei()?baciamanoQui():azione('inchino')],[/\b(inchino|inchinati|baciamano|bacia la mano)\b/,()=>eLei()?azione('inchino'):baciamanoQui()]);
