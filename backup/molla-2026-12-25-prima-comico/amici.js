/* Amici collegati (25/12/2026): due o più teste a molla (Massi, Testa, Soraya, web o APK) nella stessa stanza si toccano, si mandano frasi, baci e azioni.
   Non c'è un server nostro: si passa da tre centralini MQTT pubblici e gratuiti, tutti insieme, così se uno è giù restano gli altri.
   Ogni messaggio è chiuso con AES-GCM: la chiave nasce dal codice della stanza, il centralino non può leggerlo. Funziona con l'app aperta. */
(()=>{
const CENTRALINI=window.CENTRALINI||['wss://broker.emqx.io:8084/mqtt','wss://broker.hivemq.com:8884/mqtt','wss://test.mosquitto.org:8081/mqtt'];
const LET='ABCDEFGHJKMNPQRSTUVWXYZ23456789',caso=n=>[...crypto.getRandomValues(new Uint8Array(n))],mioId=caso(8).map(b=>b.toString(16).padStart(2,'0')).join('');
const nuovoCodice=()=>{let c='';while(c.length<12){const b=caso(1)[0];if(b<248)c+=LET[b%31]}return c},pulito=c=>String(c||'').toUpperCase().replace(/[^A-Z0-9]/g,''),bello=c=>c.replace(/(.{4})(?=.)/g,'$1-');
const enc=new TextEncoder(),dec=new TextDecoder();let st=null;/* stanza aperta: {cod,topic,key,linee,visti,amici} */
/* ---------- MQTT 3.1.1, solo quello che serve ---------- */
const str=t=>{const b=enc.encode(t);return[b.length>>8,b.length&255,...b]},pacco=(h,c)=>{const l=[];let n=c.length;do{let b=n%128;n=n>>7;if(n)b|=128;l.push(b)}while(n);return new Uint8Array([h,...l,...c])};
function linea(url,S){const L={ws:null,su:false,via:false,prova:0};let buf=new Uint8Array(0),ping=0,tm=0;
 const chiusa=()=>{clearInterval(ping);clearTimeout(tm);if(L.ws===null&&L.via)return;L.su=false;L.ws=null;if(!L.via)tm=setTimeout(apri1,Math.min(60000,3000*2**L.prova++));stato()};
 function apri1(){if(L.via)return;let w;try{w=new WebSocket(url,'mqtt')}catch(_){return chiusa()}L.ws=w;buf=new Uint8Array(0);w.binaryType='arraybuffer';tm=setTimeout(()=>{if(!L.su)w.close()},12000);
  w.onopen=()=>w.send(pacco(0x10,[...str('MQTT'),4,2,0,60,...str('molla'+mioId+caso(3).join(''))]));
  w.onclose=()=>{if(L.ws===w)chiusa()};w.onerror=()=>{};
  w.onmessage=e=>{const n=new Uint8Array(e.data),b=new Uint8Array(buf.length+n.length);b.set(buf);b.set(n,buf.length);buf=b;
   for(;;){if(buf.length<2)return;let len=0,m=1,i=1,c;do{if(i>=buf.length)return;if(i>4)return w.close();c=buf[i++];len+=(c&127)*m;m*=128}while(c&128);if(len>20000)return w.close();if(buf.length<i+len)return;const h=buf[0],p=buf.slice(i,i+len);buf=buf.slice(i+len);
    if(h>>4===2){if(p[1]!==0)return w.close();w.send(pacco(0x82,[0,1,...str(S.topic),0]))}
    else if(h>>4===9){clearTimeout(tm);L.su=true;L.prova=0;clearInterval(ping);ping=setInterval(()=>{if(w.readyState===1)w.send(new Uint8Array([0xc0,0]))},25000);stato();manda('ciao',1)}
    else if(h>>4===3){const q=(p[0]<<8)+p[1];arriva(S,p.slice(2+q))}}}}
 L.manda=b=>{if(L.su&&L.ws&&L.ws.readyState===1)L.ws.send(pacco(0x30,[...str(S.topic),...b]))};
 L.chiudi=()=>{L.via=true;L.su=false;clearInterval(ping);clearTimeout(tm);if(L.ws){try{if(L.ws.readyState===1)L.ws.send(new Uint8Array([0xe0,0]));L.ws.close()}catch(_){}}L.ws=null};
 L.sveglia=()=>{if(!L.ws&&!L.via){clearTimeout(tm);L.prova=0;apri1()}};apri1();return L}
/* ---------- stanza ---------- */
async function entra(cod){cod=pulito(cod);if(cod.length!==12)return false;if(st&&st.cod===cod)return true;esci(true);
 const base=await crypto.subtle.importKey('raw',enc.encode(cod),'PBKDF2',false,['deriveBits']),bit=new Uint8Array(await crypto.subtle.deriveBits({name:'PBKDF2',hash:'SHA-256',salt:enc.encode('testa a molla, stanza degli amici'),iterations:150000},base,512));
 const S={cod,topic:'massiamolla/'+[...bit.slice(32,56)].map(b=>b.toString(16).padStart(2,'0')).join(''),key:await crypto.subtle.importKey('raw',bit.slice(0,32),'AES-GCM',false,['encrypt','decrypt']),visti:new Set(),amici:{},linee:[]};
 esci(true);st=S;P.stanza=cod;salva();S.linee=CENTRALINI.map(u=>linea(u,S));S.tm=setInterval(()=>{if(!document.hidden)manda('ciao');for(const k in S.amici)if(Date.now()-S.amici[k].q>75000)delete S.amici[k];stato()},25000);stato();return true}
function esci(tieni){if(!st)return;const S=st;manda('via');st=null;clearInterval(S.tm);setTimeout(()=>S.linee.forEach(l=>l.chiudi()),300);if(!tieni){P.stanza=null;salva()}stato()}
async function manda(t,v){const S=st;if(!S)return false;const iv=new Uint8Array(caso(12)),c=new Uint8Array(await crypto.subtle.encrypt({name:'AES-GCM',iv},S.key,enc.encode(JSON.stringify({i:caso(6).join('.'),d:mioId,n:P.nome,t,v,o:Date.now()}))));const b=[...iv,...c];S.linee.forEach(l=>l.manda(b));return S.linee.some(l=>l.su)}
async function arriva(S,b){if(S!==st||b.length<29||b.length>4000)return;let m;try{m=JSON.parse(dec.decode(await crypto.subtle.decrypt({name:'AES-GCM',iv:b.slice(0,12)},S.key,b.slice(12))))}catch(_){return}
 if(S!==st||!m||m.d===mioId||typeof m.i!=='string'||S.visti.has(m.i)||Math.abs(Date.now()-m.o)>3e5)return;S.visti.add(m.i);if(S.visti.size>600)S.visti=new Set([...S.visti].slice(-300));
 const id=String(m.d).slice(0,20),n=String(m.n||'Un amico').replace(/[<>&"]/g,'').slice(0,20)||'Un amico',nuovo=!S.amici[id];if(m.t==='via'){delete S.amici[id];stato();return dico(`${n} saluta e se ne va.`)}
 if(nuovo&&Object.keys(S.amici).length>=20)return;S.amici[id]={n,q:Date.now(),f:nuovo?[]:S.amici[id].f};if(nuovo||m.t==='ciao'&&m.v)manda('ciao');stato();if(nuovo){dico(`Guarda chi c'è: ${n}!`);lancia('👋',W/2,H*.4,40)}
 /* chi esagera aspetta: al massimo 8 cose ogni 5 secondi */const f=S.amici[id].f;while(f.length&&Date.now()-f[0]>5000)f.shift();if(m.t==='ciao'||f.length>=8||document.hidden)return;f.push(Date.now());succede(m.t,m.v,n)}
/* ---------- quello che arriva ---------- */
const ZONE={capelli:'i capelli',fronte:'la fronte',occhi:'un occhio',naso:'il naso',guance:'le guance',bocca:'la bocca',barba:'il mento',orecchie:'un orecchio',molla:'la molla',maglione:'la pancia',mani:'le mani',jeans:'le gambe',scarpe:'le scarpe',base:'il palco'},DOVE={capelli:[176,60],fronte:[176,160],occhi:[101,268],naso:[176,320],guance:[80,350],bocca:[175,428],barba:[176,490],orecchie:[350,330]};
const occupato=()=>!!(rec||gioco||foglio.classList.contains('su')),dico=t=>{if(!occupato()&&!live&&T>parlaFino)di(t)};
function succede(t,v,n){if(rec||gioco)return;const[X,Y]=DOVE[v]?fuori(...DOVE[v]):[ox+176*s,oy+700*s];
 if(t==='tocco'&&ZONE[v]){sveglialo();lancia('👆',X,Y,38);va+=R(-1,1)>0?170:-170;vy-=150;FX.gomma();return dico(`${n} mi ha toccato ${ZONE[v]}!`)}
 if(t==='cuori'){sveglialo();piacere=1.2;for(let i=0;i<7;i++)setTimeout(()=>lancia('❤️',W/2+R(-110,110),H*R(.35,.7),R(24,38)),i*110);return dico(`${n} ti manda una carezza.`)}
 if(live||foglio.classList.contains('su')&&quale!=='amici')return;if(foglio.classList.contains('su'))chiudiFoglio();
 if(t==='frase'&&typeof v==='string'&&v.trim()){sveglialo();lancia('💬',W*.7,H*.3,34);return di(`${n} dice: ${v.trim().slice(0,160)}`)}
 if(t==='bacio'){di(`Un bacio da ${n}!`);return void setTimeout(()=>{if(!live&&!rec&&!gioco)fai('bacio')},1700)}
 if(t==='fai'){const f=FARE[v];if(f){di(`${n} vuole vedermi così!`);setTimeout(()=>{if(!live&&!rec&&!gioco)f[2]()},1900)}}}
const FARE={balla:['💃','Fallo ballare',()=>balla()],salta:['🦘','Fallo saltare',()=>salta()],piroetta:['🌀','Piroetta',()=>piroetta()],magia:['🎩','Magia',()=>azione('magia')],clacson:['🚛','Clacson',()=>azione('clacson')],rose:['🌹','Rose',()=>azione('rose')],barza:['😂','Barzelletta',()=>di(pesca('barza'))],caffe:['☕','Offri un caffè',()=>azione('caffe')]};
/* quello che faccio io sul mio pupazzo lo sentono anche gli altri */
let ultT=0;const reagA=reagisci;reagisci=function(z,x,y,X,Y){reagA(z,x,y,X,Y);if(st&&ciSono()&&Date.now()-ultT>1500){ultT=Date.now();manda('tocco',z)}};
let ultC=0;area.addEventListener('pointermove',()=>{const p=presa;if(p&&['carezza','gratta'].includes(p.modo)&&p.vel<.42&&p.via>220&&ciSono()&&Date.now()-ultC>6000){ultC=Date.now();manda('cuori')}});
const ciSono=()=>!!st&&Object.keys(st.amici).length>0;
/* ---------- menu ---------- */
document.head.insertAdjacentHTML('beforeend','<style>#amiciN{position:absolute;left:72px;bottom:calc(14px + env(safe-area-inset-bottom));z-index:6;height:48px;padding:0 10px;border-radius:18px;background:#fff;font-size:15px;display:none}#amiciN.su{display:block}.cod{font-size:26px;font-weight:800;letter-spacing:1px;text-align:center;margin:4px 0 10px;user-select:text;-webkit-user-select:text}</style>');
$('#facce').insertAdjacentHTML('afterend','<button id="amiciN" aria-label="Amici collegati"></button>');$('#barra').insertAdjacentHTML('beforeend','<button data-b="amici"><span>👥</span>Amici</button>');
const apriA=()=>{audio();if(quale==='amici'&&foglio.classList.contains('su'))return chiudiFoglio();ferma();pagina()};$('[data-b=amici]').onclick=apriA;$('#amiciN').onclick=apriA;
/* chi riceve l'invito apre Testa a molla nel browser: niente da installare */
const linkS=()=>'https://massimoganz-commits.github.io/massi-ai/testa/#amici='+st.cod;
function stato(){const n=st?Object.keys(st.amici).length:0,b=$('#amiciN');b.textContent='👥 '+n;b.classList.toggle('su',!!st);if(quale==='amici'&&foglio.classList.contains('su')&&$('#stA'))$('#stA').innerHTML=testoStato()}
const testoStato=()=>{if(!st)return'';const l=Object.values(st.amici).map(a=>a.n),su=st.linee.some(x=>x.su);return l.length?`<b>Collegati adesso:</b> ${l.map(sicuro).join(', ')}`:su?'Aspetto che entri qualcuno. L\'altro deve avere l\'app aperta.':navigator.onLine===false?'Serve internet.':'Mi collego…'};
function pagina(){quale='amici';foglio.classList.add('su');foglio.scrollTop=0;
 if(!st){foglio.innerHTML='<h2>Collegati con gli amici</h2><p id="aiuto" style="margin:0 0 12px">Chi entra nella stessa stanza sente i tocchi degli altri: gli prudono il naso e la pancia, arrivano frasi, baci e balletti.</p><button class="pieno largo" id="amN">Crea una stanza</button><h2>Hai un codice?</h2><form id="amF"><input id="amC" maxlength="20" autocomplete="off" autocapitalize="characters" aria-label="Codice della stanza" placeholder="ABCD-EFGH-JKMN"><button>Entra</button></form><div id="avv" role="status"></div>';
  $('#amN').onclick=async()=>{await entra(nuovoCodice());pagina()};$('#amF').onsubmit=async e=>{e.preventDefault();if(await entra(leggi($('#amC').value)))pagina();else avviso('Il codice ha 12 lettere e numeri')};return}
 foglio.innerHTML=`<h2>La tua stanza</h2><div class="cod">${bello(st.cod)}</div><div class="due"><button id="amI" style="background:#2b1a10;color:#fff">📤 Invita</button><button id="amK">📋 Copia codice</button></div><div id="avv" role="status"></div><p id="stA" style="margin:4px 0 12px;font-weight:500">${testoStato()}</p>
 <form id="amD"><input id="amT" maxlength="160" enterkeyhint="send" autocomplete="off" aria-label="Frase da far dire al pupazzo degli amici" placeholder="Fagli dire una frase"><button>Manda</button></form><div class="gr" style="margin-top:10px"><button data-am="bacio">${faccina('😘')}Manda un bacio</button><button data-am="cuori">${faccina('❤️')}Carezza</button>${Object.entries(FARE).map(([k,f])=>`<button data-am="fai" data-v="${k}">${faccina(f[0])}${f[1]}</button>`).join('')}</div><p id="aiuto">Con le app aperte, quello che fai qui succede sul telefono degli amici. Anche quando tocchi il tuo pupazzo, il loro lo sente. I messaggi viaggiano cifrati: dai il codice solo a chi vuoi tu.</p><button class="largo piano" id="amX">Esci dalla stanza</button>`;
 const spedisci=async(t,v)=>{if(!ciSono())return avviso('Adesso non c\'è nessuno collegato');avviso(await manda(t,v)?'Mandato!':'Non c\'è collegamento')};
 $('#amI').onclick=async()=>{const t=`Collega la tua testa a molla con la mia! Apri questo link: ${linkS()}\nOppure nell'app: Menu, Amici, e scrivi il codice ${bello(st.cod)}`;if(window.Nativo&&Nativo.condividi)return Nativo.condividi(t);try{if(navigator.share)await navigator.share({text:t});else{await navigator.clipboard.writeText(t);avviso('Invito copiato: incollalo dove vuoi')}}catch(e){if(e.name!=='AbortError')avviso('Non riesco a condividerlo')}};
 $('#amK').onclick=async()=>{try{await navigator.clipboard.writeText(bello(st.cod));avviso('Codice copiato')}catch(_){avviso('Copialo a mano: è scritto qui sopra')}};
 $('#amD').onsubmit=e=>{e.preventDefault();const v=$('#amT').value.trim();if(!v)return;spedisci('frase',v);$('#amT').value=''};foglio.querySelectorAll('[data-am]').forEach(b=>b.onclick=()=>spedisci(b.dataset.am,b.dataset.v));$('#amX').onclick=()=>{esci();pagina()}}
/* dall'invito incollato intero si prende solo il codice */
const leggi=t=>{const m=/amici=([A-Za-z0-9-]{12,15})/.exec(t)||/([A-Za-z0-9]{4}-[A-Za-z0-9]{4}-[A-Za-z0-9]{4})/.exec(t);return m?m[1]:t};
const daLink=()=>{const m=/[#&]amici=([A-Za-z0-9-]{12,15})/.exec(location.hash);if(!m)return false;history.replaceState(null,'',location.pathname+location.search);entra(m[1]).then(()=>setTimeout(()=>di('Eccomi nella stanza degli amici!'),1500));return true};
if(!daLink()&&P.stanza)entra(P.stanza).catch(()=>{});addEventListener('hashchange',daLink);
document.addEventListener('visibilitychange',()=>{if(!document.hidden&&st){st.linee.forEach(l=>l.sveglia());manda('ciao',1)}});addEventListener('online',()=>st&&st.linee.forEach(l=>l.sveglia()));addEventListener('pagehide',()=>{if(st)manda('via')});
window.Amici={entra,esci,manda,nuovoCodice,get stanza(){return st&&{cod:st.cod,amici:Object.values(st.amici).map(a=>a.n),su:st.linee.map(l=>l.su)}}};
})();
