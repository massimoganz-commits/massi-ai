/* Sfondi vivi e città nelle app a molla (25/12/2026). I disegni stanno in vivi.js, uguale a quello di Ginevra. Qui: il menu Sfondo, la luce, e le gite con la meta (cavallo, motorino o slitta fino a Napoli, Roma...).
   Solo aggiunte: gli sfondi e le gite di prima restano uguali. Si carica per ultimo. P.oraV: '' = ora vera, oppure giorno, tramonto, notte. */
(()=>{
const SC=Vivi.SCENE,CH=Object.keys(SC),oraV=()=>P.oraV||Vivi.oraAdesso();
/* riempie tutto lo schermo senza deformare; z = ingrandimento, u = da 0 a 1 dove guarda di lato */
const stendi=(x,id,w,h,z=1,u=.5)=>{const k=Math.max(w/Vivi.LW,h/Vivi.LH)*z,L=Vivi.LW*k,A=Vivi.LH*k;x.save();x.translate(-(L-w)*u,-(A-h)*(z>1?.86:.5));x.scale(k,k);try{Vivi.disegna(x,id,oraV(),T+20)}finally{x.restore();x.globalAlpha=1}};
for(const id of CH)DS['v_'+id]=x=>stendi(x,id,W,H);
const FONDI={napoli:'#8fc6ee 45%,#6f7fa0 46% 60%,#2a7fae 61%',roma:'#f2b189 50%,#d9bd92 51% 72%,#7d746c 73%',milano:'#8fc6ee 40%,#ece1d6 41% 72%,#a89f98 73%',firenze:'#f2b189 45%,#b5533a 46% 62%,#c9a673 63%',bologna:'#8fc6ee 40%,#c4623f 41% 72%,#97837a 73%',venezia:'#8fc6ee 45%,#d9876a 46% 60%,#4f9fc4 61%',mare:'#f2b189 55%,#5fb0d3 56% 70%,#e8d0a0 71%',parco:'#a9d6ef 50%,#6b9a5e 51% 62%,#86b45c 63%',stelle:'#0e1a40 60%,#22355f 61% 72%,#0b1326 73%'};
const metti=id=>{P.sfondo='v_'+id;salva();mettiSfondo();va+=140;di(pesca('p_'+id))};
const LU=[['','🕰️','Ora vera'],['giorno','☀️','Giorno'],['tramonto','🌇','Tramonto'],['notte','🌙','Notte']];
const primaP=foglioPosto;foglioPosto=function(){primaP();
 const gr=g=>`<div class="gr">${CH.filter(k=>SC[k].g===g).map(k=>`<button data-vv="${k}" aria-pressed="${P.sfondo==='v_'+k}"><i style="background:linear-gradient(${FONDI[k]})"></i>${SC[k].n}</button>`).join('')}</div>`;
 foglio.insertAdjacentHTML('afterbegin',`<h2>Italia</h2>${gr('Italia')}<h2>Natura</h2>${gr('Natura')}<h2>La luce di città e natura</h2><div class="gr">${LU.map(([k,e,n])=>`<button data-vo="${k}" aria-pressed="${(P.oraV||'')===k}"><span style="font-size:28px">${e}</span>${n}</button>`).join('')}</div>`);
 foglio.querySelectorAll('[data-vv]').forEach(b=>b.onclick=()=>{chiudiFoglio();metti(b.dataset.vv)});
 foglio.querySelectorAll('[data-vo]').forEach(b=>b.onclick=()=>{P.oraV=b.dataset.vo;salva();const y=foglio.scrollTop;foglioPosto();foglio.scrollTop=y})};
/* ---------- parole ---------- */
Object.assign(FRASI,{p_napoli:['Napoli! Guarda il Vesuvio e il mare!','Che aria! Mi è venuta voglia di pizza.'],p_roma:['Roma! Il Colosseo è sempre lì che mi aspetta.','Eccoci a Roma, che meraviglia!'],p_milano:['Il Duomo! Quante guglie, le hai mai contate?','Milano! Attento al tram!'],p_firenze:['Firenze! Guarda che cupola!','Il Ponte Vecchio! Sembra un quadro.'],p_bologna:['Bologna! Due torri, e una è storta come me.','Che profumo di ragù sotto i portici!'],p_venezia:['Venezia! Chi mi porta in gondola?','Qui si dondola, è il posto mio!'],p_mare:['Il mare! Mi levo le scarpe?','Senti le onde, che pace.'],p_parco:['Che bel parco! Senti gli uccellini?','Le foglie cadono piano piano.'],p_stelle:['Una stella cadente! Esprimi un desiderio!','Quante stelle! Ne ho contate tre.']});
for(const id of CH)FRASI['p_'+id].forEach(f=>NORMALI.add(f));
/* ---------- gite con la meta ---------- */
if(typeof GITE==='undefined')return;
const DOVE={napoli:'a Napoli',roma:'a Roma',milano:'a Milano',firenze:'a Firenze',bologna:'a Bologna',venezia:'a Venezia',mare:'al mare',parco:'al parco',stelle:'sotto le stelle'},CON={cavallo:'a cavallo',motorino:'in motorino',slitta:'in slitta'},META={};
for(const id of CH){VISITE['meta_'+id]=[SC[id].e,SC[id].n,'porta '+DOVE[id]];for(const m in CON){const k=m+'_'+id;META[k]=[m,id];VISITE[k]=[SC[id].e,`Andate ${DOVE[id]} ${CON[m]}`,`porta ${DOVE[id]} ${CON[m]}`];CHIEDE[k]=`Andiamo ${DOVE[id]} ${CON[m]}?`;VIENE[k]=`arriva ${CON[m]}: si va ${DOVE[id]}!`;FINEV[k]=FG;VICINO_V[k]=0}}
GRUPPI_V.splice(2,0,['🗺️ Gita con la meta',CH.map(k=>'meta_'+k)]);
/* prima il posto, poi il mezzo */
const vaiP=vaiInVisita;vaiInVisita=async function(k,ok){if(!k.startsWith('meta_'))return vaiP(k,ok);const id=k.slice(5);if(!SC[id])return;if(!(window.Amici&&Amici.scelto)){avvisoV('Scegli prima a chi: tocca un nome');return}if(window.Chat)Chat.chiudi();
 foglio.innerHTML=`<h2>${SC[id].e} Come ci andate ${DOVE[id]}?</h2><div class="gr">${Object.keys(CON).map(m=>`<button data-mz="${m}"><span style="font-size:34px">${GITE[m][0]}</span>${CON[m][0].toUpperCase()+CON[m].slice(1)}</button>`).join('')}</div><p id="aiuto" style="margin:12px 0 0">Si parte quando ${sicuro1(Amici.nome(Amici.scelto))} tocca Accetta. Serve l'ultima versione su tutti e due i telefoni.</p>`;foglio.classList.add('su');foglio.scrollTop=0;
 foglio.querySelectorAll('[data-mz]').forEach(b=>b.onclick=()=>vaiP(b.dataset.mz+'_'+id))};
const sicuro1=t=>String(t||'').replace(/[&<>"]/g,'');
const entraP=entraVis;entraVis=function(q){const m=META[q.k]||(q.k.startsWith('meta_')&&SC[q.k.slice(5)]?['motorino',q.k.slice(5)]:null);if(!m)return entraP(q);const r=entraP({...q,k:m[0]});vis.dove=m[1];di(`${q.n} ${VIENE[m.join('_')]}`);return r};
/* in viaggio c'è il paesaggio di prima, poi si arriva in città: lei scorre piano e il mezzo rallenta */
const DA=14.2;let fo=null;const arrivati=V=>V.dove?liscio(DA,DA+1.4,T-V.t):0;
for(const m in CON){const pa=PAESAGGI[m],sc=SCENE_V[m];
 SCENE_V[m]=function(V,e,d){if(!V.dove)return sc(V,e,d);const r0=V.ruota||0,q=arrivati(V);if(e>15)V.fatti.p3=1;const y=sc(V,e,d);V.ruota=r0+(V.ruota-r0)*(1-.5*q);V.gas*=1-.4*q;volta('pd',15.8,()=>di(FRASI['p_'+V.dove][0]));volta('pe',19-.4,()=>di(FRASI['p_'+V.dove][1]));return y};
 PAESAGGI[m]=function(x,V){const q=arrivati(V);if(q<1)pa(x,V);if(q<=0)return;const k=Math.min(1.5,D),w=Math.round(W*k),h=Math.round(H*k);if(!fo||fo.width!==w||fo.height!==h)fo=tela(w,h);const y=fo.getContext('2d');y.setTransform(1,0,0,1,0,0);stendi(y,V.dove,w,h,1.45,1-liscio(DA-6,FG+3,T-V.t));x.save();x.globalAlpha*=q;x.drawImage(fo,0,0,W,H);x.restore()}}
const fr=window.fotoRicordo;window.fotoRicordo=function(f,t,id){return fr(f,vis&&vis.dove?t+' '+DOVE[vis.dove]:t,id)};
})();
