/* Diario a voce: salva il vocale (IndexedDB) e la nota scritta, e compila la scheda da quello che dici. */
(()=>{
const N=/[^a-zà-ù]/i;S.note=S.note||[];
/* ---- i vocali ---- */
const db=()=>new Promise((ok,no)=>{const r=indexedDB.open('miao-vocali',1);r.onupgradeneeded=()=>r.result.createObjectStore('v');r.onsuccess=()=>ok(r.result);r.onerror=()=>no(r.error)});
const opera=async(m,f)=>{const d=await db();try{return await new Promise((ok,no)=>{const t=d.transaction('v',m),r=f(t.objectStore('v'));t.oncomplete=()=>ok(r.result);t.onerror=t.onabort=()=>no(t.error)})}finally{d.close()}};
const metti=(id,b)=>opera('readwrite',s=>s.put(b,id)),prendi=id=>opera('readonly',s=>s.get(id)),butta=id=>opera('readwrite',s=>s.delete(id));

/* ---- capire la nota ---- */
const NUM={un:1,uno:1,una:1,due:2,tre:3,quattro:4,cinque:5,sei:6,sette:7,otto:8,nove:9,dieci:10,undici:11,dodici:12,tredici:13,quattordici:14,quindici:15};
const MESI=['gennaio','febbraio','marzo','aprile','maggio','giugno','luglio','agosto','settembre','ottobre','novembre','dicembre'];
const num=s=>s==null?null:/^\d/.test(s)?parseFloat(s.replace(',','.')):NUM[s]??null;
const CIBI='tonno|pollo|salmone|umido|crocchette|croccantini|manzo|tacchino|pesce|merluzzo|gamberetti|gamberi|prosciutto|coniglio|vitello|paté|patè|scatolette|bustine|yogurt|formaggio|verdure|sardine|sgombro|anatra|fegato';
const GIOCHI='pallina|palline|laser|piume|gomitolo|gomitoli|bastoncino|topolino|topolini|scatole|scatola|sacchetto|canna|tunnel';
const rx=g=>{const e=g.toLowerCase().replace(/[.*+?^${}()|[\]\\]/g,'\\$&');return new RegExp("(^|[^a-zà-ù'’])("+(g==='Pandoro'?'pandoro|pandora':e)+')(?![a-zà-ù])','i')};
const chiC=t=>S.gatti.filter(g=>rx(g).test(t));
const iso=d=>d.getFullYear()+'-'+String(d.getMonth()+1).padStart(2,'0')+'-'+String(d.getDate()).padStart(2,'0');
function data(t,ora){const d=new Date(ora);d.setHours(12,0,0,0);if(/dopodomani/.test(t)){d.setDate(d.getDate()+2);return iso(d)}if(/domani/.test(t)){d.setDate(d.getDate()+1);return iso(d)}
 const m=t.match(new RegExp('\\b(\\d{1,2}|primo|'+Object.keys(NUM).join('|')+')\\s+('+MESI.join('|')+')(?:\\s+(\\d{4}))?'));if(!m)return null;const g=m[1]==='primo'?1:num(m[1]),me=MESI.indexOf(m[2]);const x=new Date(m[3]?+m[3]:d.getFullYear(),me,g,12);if(x.getMonth()!==me||x.getDate()!==g)return null;if(!m[3]&&x<d)x.setFullYear(x.getFullYear()+1);return iso(x)}
function capisci(testo,ora=Date.now(),sel=S.sel){let t=' '+testo.toLowerCase().replace(/[’`]/g,"'")+' ';const nomi=S.gatti.map(g=>g==='Pandoro'?'pandoro|pandora':g.toLowerCase().replace(/[.*+?^${}()|[\]\\]/g,'\\$&')).join('|');
 t=t.replace(new RegExp('('+nomi+') e (?='+nomi+')','g'),'$1 & ');
 const pezzi=t.split(new RegExp("[;!?\\n]|[,.](?!\\d)|\\s(?:ma|mentre|invece|poi)\\s|\\se\\s(?=(?:"+nomi+")(?![a-zà-ù]))|\\se\\s(?=(?:ho|gli ho|ha|pesa|non)\\s)"));
 let chi=chiC(t).length===1?chiC(t):[sel];const visti=new Set(),fatti=[];
 for(const p of pezzi){const c=chiC(p);if(c.length)chi=c;chi.forEach(g=>c.includes(g)&&visti.add(g));if(/tutti e due|entrambi|tutti i gatti|i gatti /.test(p))chi=S.gatti.slice(0,Math.max(2,S.gatti.length));
  const non=/\bnon\b/.test(p),dopo=/\b(devo|dobbiamo|dovrei|bisogna|ricorda\w*|voglio|vorrei|quando|se)\b/.test(p),add=(k,v,x)=>chi.forEach(g=>{visti.add(g);fatti.push({g,k,v,x})});
  if(!non&&!dopo&&/\b(pulit[oa]|cambiat[oa]|lavat[oa]|svuotat[oa])\b/.test(p)&&/lettier|sabbi/.test(p))add('ultLet',ora,'🧺 Lettiera pulita');
  if(!non&&!dopo&&!/niente|nulla|piant|erba|plastica|topo|lucertol|insett|mosc|vomit/.test(p)&&/\b(ha|hanno|abbia) (?:\w+ ){0,3}mangiat[oi]\b|\bho dato (?:\w+ ){0,3}(da mangiare|pappa|croccantini|crocchette|umido|scatoletta|bustina)/.test(p))add('ultPap',ora,'🍽️ Ha mangiato');
  const w=p.match(/\bpes(?:a|ano|ato)\b(?: (?:circa|adesso|ora|oggi|quasi|e|fa|è))* ?(\d+(?:[.,]\d+)?|[a-z]+)(?: virgola (\d+|[a-z]+))? ?(?:chil[oi]|kg)?(?: e (mezzo|\d+|[a-z]+)(?: ?(etti|etto|grammi|g)\b)?)?/);
  if(w&&!non){let v=num(w[1]);if(v!=null){if(w[2]&&num(w[2])!=null)v+=num(w[2])/10**String(num(w[2])).length;else if(w[3]==='mezzo')v+=.5;else if(w[3]&&num(w[3])!=null)v+=/^g/.test(w[4]||'')?num(w[3])/1000:num(w[3])>=100?num(w[3])/1000:num(w[3])/10;v=Math.round(v*100)/100;if(v>=.2&&v<=20){const s=String(v).replace('.',',');add('peso',s,'⚖️ Peso '+s+' kg')}}}
  if(!non&&/antipulci|pulci|pipett|zecche/.test(p)&&!/\bfatto\b|\bmess[oa]\b|\bdat[oa]\b/.test(p)){const d=data(p,ora);if(d)add('pulci',d,'🪲 Antipulci il '+new Date(d+'T12:00').toLocaleDateString('it-IT',{day:'numeric',month:'long'}))}
  if(!non&&/vaccin|veterinari|controllo/.test(p)&&!/\bfatto\b|siamo (?:stati|andati)|portat[oa]|\bè stat/.test(p)){const d=data(p,ora);if(d)add('vacc',d,'💉 Vaccino o controllo il '+new Date(d+'T12:00').toLocaleDateString('it-IT',{day:'numeric',month:'long'}))}
  const fc=[...p.matchAll(new RegExp('\\b('+CIBI+')\\b','g'))].map(m=>m[1]),gc=[...p.matchAll(new RegExp('\\b('+GIOCHI+')\\b','g'))].map(m=>m[1]);
  if(non&&fc.length&&/piac|\bmangia\b|\bvuole\b/.test(p))fc.forEach(x=>add('noCibo',x,'🚫 Non mangia: '+x));
  else if(!non&&/piac|preferit|matto|adora/.test(p)){fc.forEach(x=>add('cibo',x,'❤️ Gli piace: '+x));gc.forEach(x=>add('gioco',x,'🧶 Gioco preferito: '+x))}}
 if(!visti.size)visti.add(sel);return{g:S.gatti.filter(g=>visti.has(g)),fatti}}
const LISTE=['cibo','noCibo','gioco'];
function compila(fatti){const f=[];for(const x of fatti){const d=SK(x.g),prima=d[x.k]??null;let v=x.v;if(LISTE.includes(x.k)&&prima){if(prima.toLowerCase().includes(v))continue;v=prima+', '+v}if(prima===v)continue;d[x.k]=v;f.push({...x,v,prima})}return f}
function annulla(n){for(const x of (n.fatti||[]).slice().reverse()){const d=SK(x.g);if(d[x.k]===x.v){if(x.prima==null)delete d[x.k];else d[x.k]=x.prima}}n.fatti=[]}

/* ---- registrazione ---- */
let R=null;const SR=window.SpeechRecognition||window.webkitSpeechRecognition;
function ascolta(suTesto){if(!SR)return null;let fissi='',ult='',morto=false,giri=0,r,fineOk;const fine=new Promise(k=>fineOk=k);
 const parti=()=>{r=new SR();r.lang='it-IT';r.continuous=true;r.interimResults=true;let base=fissi;
  r.onresult=e=>{let a='',i='';for(const x of e.results){const t=x[0].transcript.trim();if(!t)continue;if(x.isFinal){if(a&&t.toLowerCase().startsWith(a.toLowerCase()))a=t;else a=(a+' '+t).trim()}else i=(i+' '+t).trim()}
   if(a&&i.toLowerCase().startsWith(a.toLowerCase()))a='';fissi=(base+' '+a).trim();ult=(fissi+' '+i).trim();suTesto(ult)};
  r.onerror=e=>{if(/not-allowed|service-not|audio-capture|language/.test(e.error))morto=true};
  r.onend=()=>{fissi=ult||fissi;if(!morto&&++giri<12)setTimeout(()=>{if(!morto)try{parti()}catch(_){fineOk()}else fineOk()},150);else fineOk()};r.start()};
 try{parti()}catch(_){return null}
 return{testo:()=>ult||fissi,stop:async()=>{morto=true;try{r.stop()}catch(_){}await Promise.race([fine,new Promise(k=>setTimeout(k,1800))]);return ult||fissi}}}
const tipo=()=>['audio/webm;codecs=opus','audio/mp4','audio/ogg;codecs=opus'].find(t=>window.MediaRecorder&&MediaRecorder.isTypeSupported(t))||'';
const mmss=s=>Math.floor(s/60)+':'+String(Math.floor(s%60)).padStart(2,'0');
async function inizia(){if(R)return ferma();const b=$('#dvBtn');let st;try{st=await navigator.mediaDevices.getUserMedia({audio:true})}catch(_){$('#dvStato').textContent='Mi serve il microfono: tocca di nuovo e scegli "Consenti".';return}
 const pezzi=[],m=new MediaRecorder(st,{...(tipo()?{mimeType:tipo()}:{}),audioBitsPerSecond:32000});m.ondataavailable=e=>e.data.size&&pezzi.push(e.data);m.start(1000);
 const ac=new (window.AudioContext||window.webkitAudioContext)(),an=ac.createAnalyser();an.fftSize=512;ac.createMediaStreamSource(st).connect(an);const buf=new Float32Array(512);
 R={m,st,pezzi,ac,t0:Date.now(),picco:0};R.ric=ascolta(t=>{if(R)$('#dvTesto').textContent=t});
 b.classList.add('rec');$('#dvTit').textContent='Tocca per finire';$('#dvTesto').textContent='';
 R.giro=setInterval(()=>{an.getFloatTimeDomainData(buf);let p=0;for(const v of buf)p=Math.max(p,Math.abs(v));R.picco=Math.max(R.picco,p);b.style.setProperty('--l',Math.min(1,p*3));const s=(Date.now()-R.t0)/1000;$('#dvStato').textContent='Ti ascolto '+mmss(s);if(s>=90)ferma()},120)}
async function ferma(){const r=R;if(!r||r.fine)return;r.fine=true;clearInterval(r.giro);const dur=Math.round((Date.now()-r.t0)/1000),b=$('#dvBtn');b.classList.remove('rec');b.style.setProperty('--l',0);b.disabled=true;$('#dvStato').textContent='Salvo il vocale…';
 try{await new Promise(k=>{r.m.onstop=k;setTimeout(k,2500);r.m.stop()});const blob=new Blob(r.pezzi,{type:r.m.mimeType||'audio/webm'});let txt=(r.ric?await r.ric.stop():'').trim();r.st.getTracks().forEach(t=>t.stop());r.ac.close().catch(()=>{});
  if(dur<1&&!txt){$('#dvStato').textContent='Troppo corto: tocca, parla, e tocca di nuovo quando hai finito.';return}
  const n={id:'n'+Date.now(),ts:r.t0,dur,txt:'',g:[S.sel],fatti:[],audio:false};if(blob.size>200&&r.picco>.004)try{await metti(n.id,blob);n.audio=true}catch(_){}
  if(!n.audio&&!txt){$('#dvStato').textContent='Non ho sentito niente. Riprova parlando più vicino al telefono.';return}
  try{navigator.storage&&navigator.storage.persist&&navigator.storage.persist()}catch(_){}
  S.note.push(n);if(txt)scrivi(n,txt);save();disegna();$('#dvTesto').textContent='';
  if(!txt){$('#dvStato').textContent='Vocale salvato. Sto scrivendo quello che hai detto…';txt=await dalVocale(blob);if(txt){scrivi(n,txt);save();disegna()}}
  $('#dvStato').textContent=txt?(n.fatti.length?'Salvato. Ho aggiornato anche la scheda.':'Salvato.'):'Vocale salvato. Non sono riuscito a scriverlo: tocca "Dettala" sulla nota.';
 }catch(_){$('#dvStato').textContent='Qualcosa è andato storto: riprova.'}finally{R=null;b.disabled=false;$('#dvTit').textContent='Racconta com\'è andata'}}
/* nell'APK: il telefono scrive il vocale già registrato (Android 13+), oppure apre la sua dettatura */
const b64di=u=>{let s='';for(let i=0;i<u.length;i+=32768)s+=String.fromCharCode.apply(null,u.subarray(i,i+32768));return btoa(s)};
const nativo=(f,ms)=>new Promise(k=>{const t=setTimeout(()=>k(''),ms);window.miaoTesto=x=>{clearTimeout(t);k(String(x||'').trim())};try{f()}catch(_){clearTimeout(t);k('')}});
/* riserva: se il telefono non ha scritto le parole, il vocale va a Gemini */
async function dalVocale(blob){try{const ac=new OfflineAudioContext(1,16000,16000),a=await ac.decodeAudioData(await blob.arrayBuffer()),d=a.getChannelData(0),v=new DataView(new ArrayBuffer(44+d.length*2)),w=(o,s)=>[...s].forEach((c,i)=>v.setUint8(o+i,c.charCodeAt(0)));w(0,'RIFF');v.setUint32(4,36+d.length*2,true);w(8,'WAVEfmt ');v.setUint32(16,16,true);v.setUint16(20,1,true);v.setUint16(22,1,true);v.setUint32(24,16000,true);v.setUint32(28,32000,true);v.setUint16(32,2,true);v.setUint16(34,16,true);w(36,'data');v.setUint32(40,d.length*2,true);for(let i=0;i<d.length;i++)v.setInt16(44+i*2,Math.max(-1,Math.min(1,d[i]))*32767,true);
  if(window.Nativo){const t=await nativo(()=>Nativo.trascrivi(b64di(new Uint8Array(v.buffer,44))),30000);if(t)return t}
  const b64=await new Promise(k=>{const f=new FileReader();f.onload=()=>k(f.result.split(',')[1]);f.readAsDataURL(new Blob([v.buffer]))});const ctl=new AbortController();setTimeout(()=>ctl.abort(),40000);
  const r=await fetch(API,{method:'POST',signal:ctl.signal,body:JSON.stringify({json:true,messages:[{role:'user',audio:b64,mime:'audio/wav'}],system:'Trascrivi in italiano, parola per parola, il messaggio vocale. Parla dei gatti '+S.gatti.join(', ')+'. Rispondi SOLO in JSON {"testo":"..."}; se non si capisce niente, testo vuoto.'})});const j=await r.json();if(!j.text)return'';return String(JSON.parse(j.text.replace(/^```json|```$/g,'').trim()).testo||'').trim()}catch(_){return''}}
function scrivi(n,txt){annulla(n);n.txt=txt.charAt(0).toUpperCase()+txt.slice(1);const c=capisci(txt,n.ts,n.g[0]);n.g=c.g;n.fatti=compila(c.fatti);save();scheda()}

/* ---- elenco ---- */
let suona=null,quante=12;
const giorno=ts=>{const d=new Date(ts),o=new Date(),i=new Date();i.setDate(i.getDate()-1);const f=x=>x.toDateString();return f(d)===f(o)?'Oggi':f(d)===f(i)?'Ieri':d.toLocaleDateString('it-IT',{weekday:'long',day:'numeric',month:'long',...(d.getFullYear()!==o.getFullYear()?{year:'numeric'}:{})})};
function disegna(){const l=S.note.filter(n=>n.g.includes(S.sel)).sort((a,b)=>b.ts-a.ts);let g='';
 $('#note').innerHTML=l.length?l.slice(0,quante).map(n=>{const x=giorno(n.ts),h=x!==g?`<h3>${x}</h3>`:'';g=x;const f=n.fatti||[];return h+`<div class="nt" data-id="${n.id}"><div class="nt-su">${n.audio?`<button class="nt-play" data-a="play" aria-label="Riascolta il vocale">▶</button>`:''}<span>${new Date(n.ts).toLocaleTimeString('it-IT',{hour:'2-digit',minute:'2-digit'})}${n.audio?', vocale di '+mmss(n.dur):''}${n.g.length>1?', '+esc(n.g.join(' e ')):''}</span></div>${n.txt?`<p>${esc(n.txt)}</p>`:'<p class="vuoto">Vocale senza testo</p>'}${f.length?`<div class="nt-f">${f.map(z=>`<span>${esc(z.x)}${n.g.length>1?' ('+esc(z.g)+')':''}</span>`).join('')}</div>`:''}<div class="nt-az">${n.txt?'':'<button data-a="detta">Dettala</button>'}<button data-a="mod">${n.txt?'Correggi':'Scrivila'}</button>${f.length?'<button data-a="ann">Togli dalla scheda</button>':''}<button data-a="via">Cancella</button></div></div>`}).join('')+(l.length>quante?'<button class="altre" id="altre">Mostra le più vecchie</button>':''):`<p class="vuoto">Tocca il microfono e racconta, per esempio: "${esc(S.sel)} stamattina ha mangiato poco, ho pulito la lettiera".</p>`;
 const al=$('#altre');if(al)al.onclick=()=>{quante+=20;disegna()};
 $('#note').querySelectorAll('.nt').forEach(el=>{const n=S.note.find(z=>z.id===el.dataset.id);el.querySelectorAll('[data-a]').forEach(b=>b.onclick=()=>AZ[b.dataset.a](n,el,b))})}
const AZ={
 async play(n,el,b){const era=suona&&suona.id===n.id;if(suona){suona.a.pause();URL.revokeObjectURL(suona.u);suona.b.textContent='▶';suona=null}if(era)return;const f=await prendi(n.id).catch(()=>null);if(!f){b.textContent='–';$('#dvStato').textContent='Questo vocale non c\'è più nella memoria del telefono.';return}const u=URL.createObjectURL(f),a=new Audio(u);suona={id:n.id,a,u,b};b.textContent='❚❚';a.onended=()=>{b.textContent='▶';URL.revokeObjectURL(u);suona=null};a.play().catch(()=>{b.textContent='▶';suona=null})},
 mod(n,el){const p=el.querySelector('p');p.outerHTML=`<textarea aria-label="Testo della nota">${esc(n.txt)}</textarea>`;const t=el.querySelector('textarea'),z=el.querySelector('.nt-az');z.innerHTML='<button class="si">Salva</button><button class="no">Lascia com\'è</button>';t.focus();z.querySelector('.si').onclick=()=>{const v=t.value.trim();if(v&&v!==n.txt)scrivi(n,v);disegna()};z.querySelector('.no').onclick=disegna},
 async detta(n,el,b){if(window.Nativo){const t=await nativo(()=>Nativo.detta(),60000);if(t)scrivi(n,t);disegna();return}if(R||b.ric){if(b.ric)b.stop();return}const p=el.querySelector('p');const r=ascolta(t=>p.textContent=t);if(!r){$('#dvStato').textContent='Qui la dettatura non funziona: usa "Scrivila".';return}b.ric=true;b.textContent='Ho finito';p.textContent='Ti ascolto…';b.stop=async()=>{b.disabled=true;const t=(await r.stop()).trim();if(t)scrivi(n,t);disegna()}},
 ann(n){annulla(n);save();scheda();disegna()},
 via(n,el,b){if(!b.sicuro){b.sicuro=true;b.textContent='Sì, cancella';b.classList.add('rosso');setTimeout(()=>{if(b.isConnected){b.sicuro=false;b.textContent='Cancella';b.classList.remove('rosso')}},3500);return}S.note=S.note.filter(z=>z.id!==n.id);save();butta(n.id).catch(()=>{});disegna()}};
$('#dvBtn').onclick=inizia;$('#vaiDiario').onclick=()=>{$('#sDiario').scrollIntoView({behavior:'smooth'});if(!R)inizia()};$('#vaiGiochi').onclick=()=>$('#sGiochi').scrollIntoView({behavior:'smooth'});
window.Diario={disegna,capisci};disegna();
})();
