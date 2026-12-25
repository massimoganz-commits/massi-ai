/* Voci da scegliere (menu Voci): in Massi a molla da uomo, in Testa a molla per la donna e per l'uomo. Si carica per ultimo, dopo dialetti.js.
   Senza chiave: voci Microsoft, le stesse di Soraya e Amiche (Nativo.voceNet). Con la chiave Gemini di chi usa l'app: voci recitate.
   Senza internet, o se la voce non arriva, parla sempre quella registrata. */
const IS='it-IT-IsabellaNeural',EL='it-IT-ElsaNeural',AV='en-US-AvaMultilingualNeural',EM='en-US-EmmaMultilingualNeural',DG='it-IT-DiegoNeural',GP='it-IT-GiuseppeMultilingualNeural',AN='en-US-AndrewMultilingualNeural',BR='en-US-BrianMultilingualNeural';
const VOCI={donna:{
 isa_s:['💋','Isabella sensuale',IS,'-12%','-6Hz'],ava_s:['💋','Ava sensuale',AV,'-12%','-6Hz'],emma_s:['🌙','Emma vellutata',EM,'-12%','-5Hz'],ava_c:['🔥','Ava calda',AV,'-6%','-3Hz'],emma_c:['☕','Emma calda',EM,'-6%','-2Hz'],isa:['🌸','Isabella dolce',IS,'+0%','+2Hz'],ava:['✨','Ava naturale',AV,'+0%','+0Hz'],elsa:['👩‍💼','Elsa decisa',EL,'+0%','+0Hz'],isa_v:['🎉','Isabella allegra',IS,'+10%','+8Hz'],
 g_sens:['💋','Sussurrata','g:Aoede','con voce sensuale, bassa, lenta e quasi sussurrata, avvolgente'],g_sexy:['😏','Maliziosa','g:Despina','con voce maliziosa e divertita, un po\' sussurrata, sorridendo'],g_cal:['💃','Caliente','g:Sulafat','con voce calda ed esuberante, ritmo vivace e appassionato, accento leggermente spagnolo']},
uomo:{
 die_s:['💋','Diego sensuale',DG,'-12%','-8Hz'],giu_s:['💋','Giuseppe sensuale',GP,'-12%','-7Hz'],and_s:['🌙','Andrea vellutato',AN,'-12%','-6Hz'],die_p:['🎙️','Diego profondo',DG,'-6%','-14Hz'],bri_c:['☕','Bruno caldo',BR,'-7%','-4Hz'],giu:['😊','Giuseppe simpatico',GP,'+0%','+0Hz'],and:['✨','Andrea naturale',AN,'+0%','+0Hz'],die:['👨‍💼','Diego deciso',DG,'+0%','+0Hz'],die_v:['🎉','Diego allegro',DG,'+10%','+8Hz'],
 g_sens:['💋','Sussurrato','g:Algieba','con voce sensuale, bassa, lenta e quasi sussurrata, avvolgente'],g_sexy:['😏','Malizioso','g:Puck','con voce maliziosa e divertita, un po\' sussurrata, sorridendo'],g_prof:['🎬','Da cinema','g:Charon','con voce profondissima e solenne, da trailer di un film']}};
const gen=()=>window.TESTA&&donna()?'donna':'uomo',haNet=()=>!!(window.Nativo&&Nativo.voceNet),vScelta=()=>{const k=(P.voceE||{})[gen()],v=VOCI[gen()][k];return v&&(v[2].startsWith('g:')?P.chiave:haNet())?[k,v]:null};
let nNet=0;const attesa={};window.mollaNet=(n,a)=>{const f=attesa[n];if(!f)return;delete attesa[n];f(a?new Blob([Uint8Array.from(atob(a),c=>c.charCodeAt(0))],{type:'audio/mpeg'}):null)};
const daNet=(t,v)=>new Promise(ok=>{const n=++nNet;attesa[n]=ok;setTimeout(()=>{if(attesa[n]){delete attesa[n];ok(null)}},9000);Nativo.voceNet(n,t,v[2],v[3],v[4])});
/* se Google non risponde: voce Microsoft dello stesso tipo, e nella pagina Voci si legge il perché */
const RIS={donna:{g_sens:'isa_s',g_sexy:'ava_s',g_cal:'emma_c'},uomo:{g_sens:'die_s',g_sexy:'giu_s',g_prof:'die_p'}};
let gMale='';const diMale=x=>{gMale=x;const a=$('#voAvv');if(a)a.textContent=x};
let gFerma=0;async function daGem(t,v){if(Date.now()<gFerma)return null;const d=dia(),st=new AbortController(),tm=setTimeout(()=>st.abort(),20000);diMale('');
 try{for(const m of MODV){const q=await fetch(`https://generativelanguage.googleapis.com/v1beta/models/${m}:generateContent`,{method:'POST',signal:st.signal,headers:{'Content-Type':'application/json','x-goog-api-key':P.chiave},body:corpoV(t,`in italiano, ${v[3]}${d?', con accento '+d.acc:''}`,v[2].slice(2))});
  if(q.ok){const p=(await q.json()).candidates?.[0]?.content?.parts?.find(p=>p.inlineData)?.inlineData;if(!p)continue;const b=Uint8Array.from(atob(p.data),c=>c.charCodeAt(0));return/wav/.test(p.mimeType)?new Blob([b],{type:'audio/wav'}):wav(b,+(/rate=(\d+)/.exec(p.mimeType)||[])[1]||24000)}
  if([401,403].includes(q.status)||q.status===400&&/api key/i.test(await q.text())){gFerma=Date.now()+6e4;diMale('Google non accetta la chiave Gemini: controllala in Opzioni.');break}if(q.status===429){gFerma=Date.now()+3e5;diMale('Le voci recitate gratis di oggi sono finite: intanto uso una voce simile.')}else diMale('Google non risponde: intanto uso una voce simile.')}}catch(_){diMale('Google non risponde: intanto uso una voce simile.')}finally{clearTimeout(tm)}return null}
/* la voce scelta: la prima volta la chiede, poi le frasi fisse restano nel telefono */
let netFerma=0;const regVo=registrata;registrata=function(t,inizio,fine,male){const s=P.voceN?null:vScelta();if(!s)return regVo(t,inizio,fine,male);
 const mio=sess,[k,v]=s,gem=v[2].startsWith('g:'),kk=`e|${gen()}|${k}|${gem?P.dia||'':''}|${siglaV(t)}`,normale=()=>{if(mio===sess&&!regVo(t,inizio,fine,male))male()};
 const suona=f=>{if(mio!==sess)return;suonaVoce(f,inizio,fine,normale);if(discoV&&!gem){discoV.preservesPitch=Math.abs(P.tono-.72)<.03;discoV.playbackRate=lim(P.vel/1.06*(discoV.preservesPitch?1:Math.pow(P.tono/.72,.45)),.5,2)}};
 try{speechSynthesis.cancel()}catch(_){}if(window.Nativo)Nativo.zitto();parlaFino=T+22;
 (async()=>{let f=null;try{f=await cassaFoto(kk)}catch(_){}if(f)return suona(f);if(mio!==sess)return;if(!gem&&Date.now()<netFerma)return normale();
  f=await(gem?daGem(t,v):daNet(t,v));if(!f&&gem&&haNet()&&mio===sess&&Date.now()>=netFerma){const r=await daNet(t,VOCI[gen()][RIS[gen()][k]]);if(r)return suona(r)}if(!f){if(!gem)netFerma=Date.now()+45e3;return normale()}
  if((indice&&indice.has(siglaV(t)))||t===PROVA_V)cassaFoto(kk,f).catch(()=>{});suona(f)})();return true};
/* ---------- menu ---------- */
const PROVA_V='Eccomi, questa è la mia voce. Ti piace?';
$('[data-b=dialetto]').insertAdjacentHTML('beforebegin','<button data-b="voci"><span>🎙️</span>Voci</button>');$('[data-b=voci]').onclick=()=>{audio();apri('voci')};
function mettiVoce(k){P.voceE={...(P.voceE||{}),[gen()]:k||null};P.voceN=null;netFerma=0;gFerma=0;gMale='';salva();sveglialo();ferma();zittaRegistrata();va+=200;vy-=180;di(vScelta()?PROVA_V:window.TESTA?FRASI[donna()?'genD':'genU'][0]:'Eccomi, mi senti?')}
function foglioVoci(){const s=(P.voceE||{})[gen()]||'',b=([k,v])=>`<button data-vo="${k}" aria-pressed="${s===k}"><span style="font-size:26px">${v[0]}</span>${v[1]}</button>`,l=Object.entries(VOCI[gen()]),g=l.filter(x=>x[1][2].startsWith('g:'));
 foglio.innerHTML=(window.TESTA?tastiGenere():'')+'<h2>Che voce?</h2><div class="gr">'+b(['',['⭐','La voce di sempre']])+(haNet()?l.filter(x=>!x[1][2].startsWith('g:')).map(b).join(''):'')+'</div><p class="avv2">'+(haNet()?'Queste vogliono internet. Senza, parlo con la voce di sempre.':'Altre nove voci, senza chiave, sono nell\'app per Android.')+'</p><h2>Voci recitate</h2>'+(P.chiave?'<div class="gr">'+g.map(b).join('')+'</div><p class="avv2">Usano la tua chiave Gemini: la prima volta ci mettono qualche secondo.</p><p class="avv2" id="voAvv" role="status">'+gMale+'</p>':'<p class="avv2">Sussurrata, maliziosa e altre: ci sono con la tua chiave Gemini, gratis.</p><button class="pieno largo" id="vochiave">🔑 Metti la chiave</button>');
 if(!P.chiave)$('#vochiave').onclick=()=>{chiudiFoglio();apri('regola')};if(window.TESTA)legaGenere(foglioVoci);foglio.querySelectorAll('[data-vo]').forEach(x=>x.onclick=()=>{mettiVoce(x.dataset.vo);foglioVoci()})}
const extraVo=foglioExtra;foglioExtra=function(k){extraVo(k);if(k==='voci')foglioVoci()};
/* anche da Foto e da Opzioni, dove si sceglie uomo o donna */
const altreVoci=()=>{const d=foglio.querySelector('[data-ge]'),q=d?d.parentNode:$('#cv');if(!q)return;q.insertAdjacentHTML('afterend','<button class="largo piano" id="altrev">🎙️ Altre voci</button>');$('#altrev').onclick=()=>{chiudiFoglio();apri('voci')}};
const fotoVo=foglioFoto;foglioFoto=function(){fotoVo();altreVoci()};const regolaVo=regola;regola=function(){regolaVo();altreVoci();const z=$('#zero').onclick;$('#zero').onclick=e=>{z(e);if(!foglio.classList.contains('su')){P.voceE=null;salva()}}};
