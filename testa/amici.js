/* Amici collegati (25/12/2026): due o più teste a molla (Massi, Testa, Soraya, web o APK) nella stessa stanza si toccano, si mandano frasi, baci e azioni.
   Non c'è un server nostro: si passa da tre centralini MQTT pubblici e gratuiti, tutti insieme, così se uno è giù restano gli altri.
   Ogni messaggio è chiuso con AES-GCM: la chiave nasce dal codice della stanza, il centralino non può leggerlo. Funziona con l'app aperta.
   Dal 25/12 sera: si vede chi c'è, si scrive a tutti o in privato a uno (chiusi con una chiave che hanno solo quei due), i gesti vanno a uno solo, più stanze coi loro nomi. */
(()=>{
const CENTRALINI=window.CENTRALINI||['wss://broker.emqx.io:8084/mqtt','wss://broker.hivemq.com:8884/mqtt','wss://test.mosquitto.org:8081/mqtt'];
const LET='ABCDEFGHJKMNPQRSTUVWXYZ23456789',caso=n=>[...crypto.getRandomValues(new Uint8Array(n))],mioId=caso(8).map(b=>b.toString(16).padStart(2,'0')).join('');
const nuovoCodice=()=>{let c='';while(c.length<12){const b=caso(1)[0];if(b<248)c+=LET[b%31]}return c},pulito=c=>String(c||'').toUpperCase().replace(/[^A-Z0-9]/g,''),bello=c=>c.replace(/(.{4})(?=.)/g,'$1-');
const enc=new TextEncoder(),dec=new TextDecoder();let st=null;/* stanza aperta: {cod,topic,key,linee,visti,amici} */
/* chiave dei messaggi privati: ognuno ne fa una nuova ogni volta che apre l'app e manda in giro solo la metà pubblica */
const b64=b=>btoa(String.fromCharCode(...b)),da64=t=>Uint8Array.from(atob(t),c=>c.charCodeAt(0));let coppiaP=null;const coppia=()=>coppiaP||(coppiaP=(async()=>{const k=await crypto.subtle.generateKey({name:'ECDH',namedCurve:'P-256'},false,['deriveKey']);return{k:k.privateKey,p:b64(new Uint8Array(await crypto.subtle.exportKey('raw',k.publicKey)))}})());
const chiaveCon=async p=>crypto.subtle.deriveKey({name:'ECDH',public:await crypto.subtle.importKey('raw',da64(p),{name:'ECDH',namedCurve:'P-256'},false,[])},(await coppia()).k,{name:'AES-GCM',length:256},false,['encrypt','decrypt']);
const chiudiB=async(key,o)=>{const iv=new Uint8Array(caso(12)),c=new Uint8Array(await crypto.subtle.encrypt({name:'AES-GCM',iv},key,enc.encode(JSON.stringify(o))));return new Uint8Array([...iv,...c])},apriB=async(key,b)=>JSON.parse(dec.decode(await crypto.subtle.decrypt({name:'AES-GCM',iv:b.slice(0,12)},key,b.slice(12))));
const pulisci=n=>String(n||'').replace(/[<>&"]/g,'').trim().slice(0,20),mioNome=()=>pulisci(P.nomeA)||P.nome;
/* ---------- le mie stanze ---------- */
const stanze=()=>Array.isArray(P.stanze)?P.stanze:(P.stanze=[]),nomeS=c=>(stanze().find(x=>x.c===c)||{}).n||'Stanza';
function ricorda(c,n){const l=stanze(),x=l.find(q=>q.c===c);if(x)return;let k=l.length+1;while(l.some(q=>q.n==='Stanza '+k))k++;l.push({c,n:pulisci(n)||'Stanza '+k});if(l.length>20)l.shift()}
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
async function entra(cod,nome){cod=pulito(cod);if(cod.length!==12)return false;if(st&&st.cod===cod)return true;esci(true);
 const base=await crypto.subtle.importKey('raw',enc.encode(cod),'PBKDF2',false,['deriveBits']),bit=new Uint8Array(await crypto.subtle.deriveBits({name:'PBKDF2',hash:'SHA-256',salt:enc.encode('testa a molla, stanza degli amici'),iterations:150000},base,512));
 const S={cod,topic:'massiamolla/'+[...bit.slice(32,56)].map(b=>b.toString(16).padStart(2,'0')).join(''),key:await crypto.subtle.importKey('raw',bit.slice(0,32),'AES-GCM',false,['encrypt','decrypt']),visti:new Set(),amici:{},linee:[],a:null,chat:[]};
 esci(true);st=S;P.stanza=cod;ricorda(cod,nome);salva();S.linee=CENTRALINI.map(u=>linea(u,S));S.tm=setInterval(()=>{if(!document.hidden)manda('ciao');for(const k in S.amici)if(Date.now()-S.amici[k].q>75000)delete S.amici[k];stato()},25000);stato();return true}
function esci(tieni){if(!st)return;const S=st;manda('via');st=null;clearInterval(S.tm);setTimeout(()=>S.linee.forEach(l=>l.chiudi()),300);if(!tieni){P.stanza=null;salva()}stato()}
/* a = a chi: senza, va a tutta la stanza. Con a, il messaggio lo può aprire solo quella persona */
async function manda(t,v,a){const S=st;if(!S)return false;const o={i:caso(6).join('.'),d:mioId,n:mioNome(),t,v,o:Date.now()};
 if(a){const A=S.amici[a];if(!A)return false;const k=A.c&&await A.c.catch(()=>null);if(k){o.t='solo';o.a=a;o.v=b64(await chiudiB(k,{t,v,d:mioId,a}))}else if(Object.keys(S.amici).length>1)return'vecchia'}
 if(t==='ciao')o.k=(await coppia()).p;const b=await chiudiB(S.key,o);if(S!==st&&t!=='via')return false;S.linee.forEach(l=>l.manda(b));return S.linee.some(l=>l.su)}
async function arriva(S,b){if(S!==st||b.length<29||b.length>4000)return;let m;try{m=await apriB(S.key,b)}catch(_){return}
 if(S!==st||!m||m.d===mioId||typeof m.i!=='string'||S.visti.has(m.i)||Math.abs(Date.now()-m.o)>3e5)return;S.visti.add(m.i);if(S.visti.size>600)S.visti=new Set([...S.visti].slice(-300));
 const id=String(m.d).slice(0,20),nuovo=!S.amici[id];let n=pulisci(m.n)||'Un amico';if(m.t==='via'){if(nuovo)return;n=nomi(S)[id];delete S.amici[id];stato();return dico(`${n} saluta e se ne va.`)}
 if(nuovo&&Object.keys(S.amici).length>=20)return;const A=S.amici[id]||(S.amici[id]={f:[]});A.n=n;A.q=Date.now();if(m.t==='ciao'&&!A.c&&typeof m.k==='string'&&m.k.length<120)(A.c=chiaveCon(m.k)).catch(()=>{});n=nomi(S)[id];if(nuovo||m.t==='ciao'&&m.v)manda('ciao');stato();if(nuovo){dico(`Guarda chi c'è: ${n}!`);lancia('👋',W/2,H*.4,40)}
 /* chi esagera aspetta: al massimo 8 cose ogni 5 secondi */const f=A.f;while(f.length&&Date.now()-f[0]>5000)f.shift();if(m.t==='ciao'||f.length>=8||document.hidden)return;f.push(Date.now());
 if(m.t!=='solo')return succede(m.t,m.v,n);if(m.a!==mioId||!A.c)return;let p;try{p=await apriB(await A.c,da64(m.v))}catch(_){return}if(S===st&&p&&p.d===id&&p.a===mioId)succede(p.t,p.v,n,true)}
/* due con lo stesso nome: il secondo diventa "Gina 2" */
const nomi=S=>{const v={},o={};for(const k of Object.keys(S.amici).sort()){const n=S.amici[k].n;v[n]=(v[n]||0)+1;o[k]=v[n]>1?n+' '+v[n]:n}return o};
const segna=(chi,x,priv,mio)=>{if(!st)return;st.chat.push({chi,x,priv,mio});if(st.chat.length>80)st.chat.shift();chat()};
/* ---------- quello che arriva ---------- */
const ZONE={capelli:'i capelli',fronte:'la fronte',occhi:'un occhio',naso:'il naso',guance:'le guance',bocca:'la bocca',barba:'il mento',orecchie:'un orecchio',molla:'la molla',maglione:'la pancia',mani:'le mani',jeans:'le gambe',scarpe:'le scarpe',base:'il palco'},DOVE={capelli:[176,60],fronte:[176,160],occhi:[101,268],naso:[176,320],guance:[80,350],bocca:[175,428],barba:[176,490],orecchie:[350,330]};
const occupato=()=>!!(rec||gioco||foglio.classList.contains('su')),dico=t=>{if(!occupato()&&!live&&T>parlaFino)di(t)};
const aperta=()=>foglio.classList.contains('su')&&quale==='amici',scrivo=()=>aperta()&&$('#amT')&&$('#amT').value.trim();
function succede(t,v,n,priv){
 if(t==='frase'&&typeof v==='string'&&v.trim())segna(n,v.trim().slice(0,160),priv);else if(t==='bacio')segna(n,'😘 un bacio',priv);else if(t==='cuori')segna(n,'❤️ una carezza',priv);else if(t==='fai'&&Object.hasOwn(FARE,v))segna(n,FARE[v][0]+' '+FARE[v][1],priv);
 if(rec||gioco)return;const[X,Y]=DOVE[v]?fuori(...DOVE[v]):[ox+176*s,oy+700*s];
 if(t==='tocco'&&ZONE[v]){sveglialo();lancia('👆',X,Y,38);va+=R(-1,1)>0?170:-170;vy-=150;FX.gomma();return dico(`${n} mi ha toccato ${ZONE[v]}!`)}
 if(t==='cuori'){sveglialo();piacere=1.2;for(let i=0;i<7;i++)setTimeout(()=>lancia('❤️',W/2+R(-110,110),H*R(.35,.7),R(24,38)),i*110);return dico(`${n} ti manda una carezza.`)}
 if(live||foglio.classList.contains('su')&&quale!=='amici')return;if(t==='frase'&&typeof v==='string'&&v.trim()){sveglialo();lancia('💬',W*.7,H*.3,34);return di(`${n}${priv?', in privato,':''} dice: ${v.trim().slice(0,160)}`)}
 /* mentre scrivo il foglio resta aperto, il gesto si legge nella chat */if(scrivo())return;if(foglio.classList.contains('su')&&(t==='bacio'||t==='fai'))chiudiFoglio();
 if(t==='bacio'){di(`Un bacio da ${n}!`);return void setTimeout(()=>{if(!live&&!rec&&!gioco)fai('bacio')},1700)}
 if(t==='fai'){const f=Object.hasOwn(FARE,v)&&FARE[v];if(f){di(`${n} vuole vedermi così!`);setTimeout(()=>{if(!live&&!rec&&!gioco)f[2]()},1900)}}}
const FARE={balla:['💃','Fallo ballare',()=>balla()],salta:['🦘','Fallo saltare',()=>salta()],piroetta:['🌀','Piroetta',()=>piroetta()],magia:['🎩','Magia',()=>azione('magia')],clacson:['🚛','Clacson',()=>azione('clacson')],rose:['🌹','Rose',()=>azione('rose')],barza:['😂','Barzelletta',()=>di(pesca('barza'))],caffe:['☕','Offri un caffè',()=>azione('caffe')]};
/* quello che faccio io sul mio pupazzo lo sentono anche gli altri */
let ultT=0;const reagA=reagisci;reagisci=function(z,x,y,X,Y){reagA(z,x,y,X,Y);if(st&&ciSono()&&Date.now()-ultT>1500){ultT=Date.now();if(st.a===null||st.amici[st.a])manda('tocco',z,st.a)}};
let ultC=0;area.addEventListener('pointermove',()=>{const p=presa;if(p&&['carezza','gratta'].includes(p.modo)&&p.vel<.42&&p.via>220&&ciSono()&&Date.now()-ultC>6000){ultC=Date.now();if(st.a===null||st.amici[st.a])manda('cuori',undefined,st.a)}});
const ciSono=()=>!!st&&Object.keys(st.amici).length>0;
/* ---------- menu ---------- */
document.head.insertAdjacentHTML('beforeend','<style>#amiciN{position:absolute;left:72px;bottom:calc(14px + env(safe-area-inset-bottom));z-index:6;height:48px;padding:0 10px;border-radius:18px;background:#fff;font-size:15px;display:none}#amiciN.su{display:block}.cod{font-size:26px;font-weight:800;letter-spacing:1px;text-align:center;margin:4px 0 10px;user-select:text;-webkit-user-select:text}#stA .chi{display:flex;flex-wrap:wrap;gap:8px;margin:8px 0 0}#stA .chi button,#amS button{min-height:44px;padding:0 14px;border-radius:22px;background:#fbe9cc;font-weight:700;border:3px solid transparent}#stA .chi button.on,#amS button.on{border-color:#2b1a10;background:#ffcf66}#amS{display:flex;flex-wrap:wrap;gap:8px;margin:0 0 12px}#amCh{max-height:170px;overflow-y:auto;background:#f6efe4;border-radius:16px;padding:10px 12px;margin:0 0 10px;font-size:15px;line-height:1.4;user-select:text;-webkit-user-select:text}#amCh:empty{display:none}#amCh p{margin:0 0 6px;overflow-wrap:anywhere}#amCh .pr{color:#8a2f6b}</style>');
$('#facce').insertAdjacentHTML('afterend','<button id="amiciN" aria-label="Amici collegati"></button>');$('#barra').insertAdjacentHTML('beforeend','<button data-b="amici"><span>👥</span>Amici</button>');
const apriA=()=>{audio();if(quale==='amici'&&foglio.classList.contains('su'))return chiudiFoglio();ferma();pagina()};$('[data-b=amici]').onclick=apriA;$('#amiciN').onclick=apriA;
/* chi riceve l'invito apre Testa a molla nel browser: niente da installare */
const linkS=()=>'https://massimoganz-commits.github.io/massi-ai/testa/#amici='+st.cod+'&stanza='+encodeURIComponent(nomeS(st.cod));
function stato(){const n=st?Object.keys(st.amici).length:0,b=$('#amiciN');b.textContent='👥 '+n;b.classList.toggle('su',!!st);if(aperta()&&$('#stA')){$('#stA').innerHTML=testoStato();aChi()}}
function chat(){const c=$('#amCh');if(!c||!st)return;c.innerHTML=st.chat.map(m=>`<p class="${m.priv?'pr':''}">${m.priv?'🔒 ':''}<b>${sicuro(m.chi)}:</b> ${sicuro(m.x)}</p>`).join('');c.scrollTop=1e6}
function aChi(){const i=$('#amT');if(!i||!st)return;const n=st.a&&nomi(st)[st.a];i.placeholder=st.a?(n?`🔒 In privato a ${n}`:'Scegli a chi'):'Scrivi a tutti'}
const testoStato=()=>{if(!st)return'';const o=nomi(st),l=Object.keys(o),su=st.linee.some(x=>x.su);return l.length?`<b>Nella stanza con te:</b> ${l.length===1?'una persona':l.length+' persone'}. A chi?<span class="chi"><button type="button" data-a="" class="${st.a===null?'on':''}">👥 Tutti</button>${l.map(k=>`<button type="button" data-a="${sicuro(k)}" class="${st.a===k?'on':''}">${sicuro(o[k])}</button>`).join('')}</span>`:su?'Aspetto che entri qualcuno. L\'altro deve avere l\'app aperta.':navigator.onLine===false?'Serve internet.':'Mi collego…'};
function pagina(){quale='amici';foglio.classList.add('su');foglio.scrollTop=0;
 if(!st){foglio.innerHTML='<h2>Collegati con gli amici</h2><p id="aiuto" style="margin:0 0 12px">Chi entra nella stessa stanza sente i tocchi degli altri: gli prudono il naso e la pancia, arrivano frasi, baci e balletti.</p><button class="pieno largo" id="amN">Crea una stanza</button><h2>Hai un codice?</h2><form id="amF"><input id="amC" maxlength="20" autocomplete="off" autocapitalize="characters" aria-label="Codice della stanza" placeholder="ABCD-EFGH-JKMN"><button>Entra</button></form><div id="avv" role="status"></div>'+(stanze().length?'<h2>Le tue stanze</h2>'+listaS():'')+nomeMio();legaS();
  $('#amN').onclick=async()=>{await entra(nuovoCodice());pagina()};$('#amF').onsubmit=async e=>{e.preventDefault();if(await entra(leggi($('#amC').value)))pagina();else avviso('Il codice ha 12 lettere e numeri')};return}
 foglio.innerHTML=`<h2>${sicuro(nomeS(st.cod))}</h2><div class="cod">${bello(st.cod)}</div><div class="due"><button id="amI" style="background:#2b1a10;color:#fff">📤 Invita</button><button id="amK">📋 Copia codice</button></div><div id="avv" role="status"></div><div id="stA" style="margin:4px 0 12px;font-weight:500">${testoStato()}</div><div id="amCh" aria-live="polite" aria-label="Messaggi della stanza"></div>
 <form id="amD"><input id="amT" maxlength="160" enterkeyhint="send" autocomplete="off" aria-label="Frase da far dire al pupazzo degli amici" placeholder="Scrivi a tutti"><button>Manda</button></form><div class="gr" style="margin-top:10px"><button data-am="bacio">${faccina('😘')}Manda un bacio</button><button data-am="cuori">${faccina('❤️')}Carezza</button>${Object.entries(FARE).map(([k,f])=>`<button data-am="fai" data-v="${k}">${faccina(f[0])}${f[1]}</button>`).join('')}</div><p id="aiuto">Con «Tutti» la frase la sentono tutti. Se scegli un nome, frasi e gesti vanno solo a quella persona, in privato 🔒. Baci e gesti vanno sempre a uno solo. Dai il codice solo a chi vuoi tu. I messaggi non restano salvati.</p><h2>Le tue stanze</h2>${listaS()}<button class="largo" id="amN2">➕ Nuova stanza</button><h2>Nome di questa stanza</h2><form id="amR"><input id="amRn" maxlength="20" autocomplete="off" aria-label="Nome della stanza" value="${sicuro(nomeS(st.cod))}"><button>Salva</button></form>${nomeMio()}<button class="largo piano" id="amX">Esci dalla stanza</button><button class="largo piano" id="amZ">Togli questa stanza dall'elenco</button>`;legaS();chat();aChi();
 $('#stA').onclick=e=>{const b=e.target.closest('[data-a]');if(!b)return;st.a=b.dataset.a||null;stato()};
 $('#amN2').onclick=async()=>{await entra(nuovoCodice());pagina()};$('#amR').onsubmit=e=>{e.preventDefault();const x=stanze().find(q=>q.c===st.cod),v=pulisci($('#amRn').value);if(x&&v){x.n=v;salva()}pagina()};
 $('#amZ').onclick=()=>{const c=st.cod;esci();P.stanze=stanze().filter(q=>q.c!==c);salva();pagina()};
 const spedisci=async(t,v)=>{if(!ciSono()){avviso('Adesso non c\'è nessuno collegato');return false}const S=st,l=Object.keys(S.amici);let a=S.a;
  if(a&&!S.amici[a]){avviso('Quella persona è uscita: scegli a chi');return false}if(!a&&t!=='frase'){if(l.length>1){avviso('Scegli prima a chi: tocca un nome');$('#stA').scrollIntoView({block:'center'});return false}a=l[0]}
  const n=a&&nomi(S)[a],e=await manda(t,v,a);if(e==='vecchia'){avviso(`${n} deve aggiornare l'app per i messaggi a uno solo`);return false}if(!e){avviso('Non c\'è collegamento');return false}
  segna(a?`Tu a ${n}`:'Tu',t==='frase'?v:t==='bacio'?'😘 un bacio':t==='cuori'?'❤️ una carezza':FARE[v][0]+' '+FARE[v][1],!!a,true);avviso(a?`Mandato a ${n}!`:'Mandato a tutti!');return true};
 $('#amI').onclick=async()=>{const t=`Collega la tua testa a molla con la mia! Apri questo link: ${linkS()}\nOppure nell'app: Menu, Amici, e scrivi il codice ${bello(st.cod)}`;if(window.Nativo&&Nativo.condividi)return Nativo.condividi(t);try{if(navigator.share)await navigator.share({text:t});else{await navigator.clipboard.writeText(t);avviso('Invito copiato: incollalo dove vuoi')}}catch(e){if(e.name!=='AbortError')avviso('Non riesco a condividerlo')}};
 $('#amK').onclick=async()=>{try{await navigator.clipboard.writeText(bello(st.cod));avviso('Codice copiato')}catch(_){avviso('Copialo a mano: è scritto qui sopra')}};
 $('#amD').onsubmit=e=>{e.preventDefault();const v=$('#amT').value.trim();if(!v)return;$('#amT').value='';spedisci('frase',v).then(x=>{const i=$('#amT');if(!x&&i&&!i.value)i.value=v})};foglio.querySelectorAll('[data-am]').forEach(b=>b.onclick=()=>spedisci(b.dataset.am,b.dataset.v));$('#amX').onclick=()=>{esci();pagina()}}
const listaS=()=>`<div id="amS">${stanze().map(x=>`<button type="button" data-s="${sicuro(x.c)}" class="${st&&st.cod===x.c?'on':''}">🚪 ${sicuro(x.n)}</button>`).join('')}</div>`,nomeMio=()=>`<h2>Il tuo nome per gli altri</h2><form id="amM"><input id="amMn" maxlength="20" autocomplete="off" aria-label="Il tuo nome per gli altri" value="${sicuro(mioNome())}"><button>Salva</button></form>`;
function legaS(){foglio.querySelectorAll('[data-s]').forEach(b=>b.onclick=async()=>{await entra(b.dataset.s);pagina()});$('#amM').onsubmit=e=>{e.preventDefault();P.nomeA=pulisci($('#amMn').value);salva();$('#amMn').blur();manda('ciao');avviso('Gli altri ti vedono come '+mioNome())}}
/* dall'invito incollato intero si prende solo il codice */
const leggi=t=>{const m=/amici=([A-Za-z0-9-]{12,15})/.exec(t)||/([A-Za-z0-9]{4}-[A-Za-z0-9]{4}-[A-Za-z0-9]{4})/.exec(t);return m?m[1]:t};
const daLink=()=>{const m=/[#&]amici=([A-Za-z0-9-]{12,15})/.exec(location.hash);if(!m)return false;let ns='';try{ns=decodeURIComponent((/[&]stanza=([^&]*)/.exec(location.hash)||[])[1]||'')}catch(_){}history.replaceState(null,'',location.pathname+location.search);entra(m[1],ns).then(()=>setTimeout(()=>di('Eccomi nella stanza degli amici!'),1500));return true};
if(!daLink()&&P.stanza)entra(P.stanza).catch(()=>{});addEventListener('hashchange',daLink);
document.addEventListener('visibilitychange',()=>{if(!document.hidden&&st){st.linee.forEach(l=>l.sveglia());manda('ciao',1)}});addEventListener('online',()=>st&&st.linee.forEach(l=>l.sveglia()));addEventListener('pagehide',()=>{if(st)manda('via')});
window.Amici={entra,esci,manda,nuovoCodice,get stanza(){return st&&{cod:st.cod,amici:Object.values(st.amici).map(a=>a.n),chi:nomi(st),chat:st.chat,su:st.linee.map(l=>l.su)}}};
})();
