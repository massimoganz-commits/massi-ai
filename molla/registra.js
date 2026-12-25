/* Registra (24/12/2026): fa un video di Massi a molla (e di Testa a molla) mentre balla, canta, suona o parla. Nel video ci sono la scena, il fumetto e l'audio dell'app, non i tasti.
   Resta fuori quello che la pagina non può prendere: YouTube e la voce di chi parla al microfono. */
(()=>{
$('#sto').insertAdjacentHTML('beforebegin','<style>#reg{position:absolute;right:12px;bottom:calc(176px + env(safe-area-inset-bottom));z-index:6;background:#fff;border-radius:18px;height:46px;padding:0 14px;display:flex;align-items:center;gap:8px;font-size:15px;font-variant-numeric:tabular-nums}#reg i{width:14px;height:14px;border-radius:50%;background:#c9252d}#reg.va{background:#c9252d;color:#fff}#reg.va i{border-radius:3px;background:#fff}#vreg{display:block;width:100%;max-height:34vh;border-radius:18px;background:#2b1a10;margin-bottom:8px}</style><button id="reg"><i></i><b>Registra</b></button>');
const MAXREG=180;let reg=null,filmato=null;
/* ---------- audio: tutto quello che esce dall'app va anche nel video ---------- */
const canali=new WeakMap(),collega=AudioNode.prototype.connect,canale=c=>{if(!canali.has(c)){const g=c.createGain();collega.call(g,c.destination);canali.set(c,g)}return canali.get(c)};
AudioNode.prototype.connect=function(a,...r){return a instanceof AudioDestinationNode?(collega.call(this,canale(this.context)),a):collega.call(this,a,...r)};
const agganciati=new WeakSet(),aggancia=d=>{if(agganciati.has(d)||!audio())return;try{const n=ac.createMediaElementSource(d);agganciati.add(d);n.connect(ac.destination)}catch(e){console.warn('audio non agganciato '+e.message)}};
const suonaSuo=HTMLMediaElement.prototype.play;HTMLMediaElement.prototype.play=function(){if(reg&&this instanceof HTMLAudioElement)aggancia(this);return suonaSuo.call(this)};
/* la voce del telefono parla fuori dalla pagina: mentre si registra arriva come file e la suona la pagina */
let nFile=0;const attesaF={};window.mollaFile=(n,a)=>{const f=attesaF[n];if(f){delete attesaF[n];f(a)}};
function parlaFile(t,tono,vel,vol,nome){const mio=sess,dopo=window.mollaVoce,n=++nFile,male=()=>{if(mio===sess)Nativo.parla(t,tono,vel,vol,nome)};attesaF[n]=a=>{if(mio!==sess)return;if(!a)return male();suonaVoce(new Blob([Uint8Array.from(atob(a),c=>c.charCodeAt(0))],{type:'audio/wav'}),()=>dopo('inizio'),()=>dopo('fine'),male)};setTimeout(()=>mollaFile(n,''),8000);Nativo.voceFile(n,t,tono,vel,nome)}
/* ---------- immagine: sfondo, scena e fumetto su un foglio solo ---------- */
const tr=document.createElement('canvas'),xr=tr.getContext('2d',{alpha:false});let fondoImg=null,fondoDa='';
function preparaFondo(){const st=$('#scena').style.background;if(st===fondoDa)return;fondoDa=st;const i=new Image(),u=/url\("?([^")]+)"?\)/.exec(st);
 i.onload=()=>{if(fondoDa===st)fondoImg=i};i.onerror=()=>console.warn('sfondo del video non pronto');
 if(u)i.src=u[1];else{const d=document.createElement('div');d.setAttribute('xmlns','http://www.w3.org/1999/xhtml');d.style.cssText=`width:${W}px;height:${H}px`;d.style.background=st;i.src='data:image/svg+xml;charset=utf-8,'+encodeURIComponent(`<svg xmlns="http://www.w3.org/2000/svg" width="${W}" height="${H}"><foreignObject width="100%" height="100%">${new XMLSerializer().serializeToString(d)}</foreignObject></svg>`)}}
const copri=(m,w,h)=>{if(!w||!h)return;const k=Math.max(tr.width/w,tr.height/h);xr.drawImage(m,(tr.width-w*k)/2,(tr.height-h*k)/2,w*k,h*k)};
let fumCache=null;function fumetto(k){const f=$('#frase');if(!f.textContent)return;const c=getComputedStyle(f),op=+c.opacity;if(op<.02)return;const r=f.getBoundingClientRect(),w0=f.offsetWidth,h0=f.offsetHeight,z=r.width/w0,px=parseFloat(c.fontSize),lh=parseFloat(c.lineHeight)||px*1.18;
 xr.save();xr.globalAlpha=op;xr.scale(k,k);xr.translate(r.left,r.top);xr.scale(z,z);xr.fillStyle='#fff';xr.beginPath();xr.roundRect(0,0,w0,h0,26);xr.moveTo(w0/2-14,h0-1);xr.lineTo(w0/2+14,h0-1);xr.lineTo(w0/2,h0+13);xr.fill();
 xr.font=`800 ${px}px RHD,system-ui,sans-serif`;xr.fillStyle='#2b1a10';xr.textAlign='center';xr.textBaseline='middle';const q0=f.textContent+'|'+w0+'|'+px;let righe;if(fumCache&&fumCache.q0===q0)righe=fumCache.righe;else{righe=[''];for(const p of f.textContent.split(/\s+/)){const u=righe[righe.length-1],n=u?u+' '+p:p;if(u&&xr.measureText(n).width>w0-39)righe.push(p);else righe[righe.length-1]=n}fumCache={q0,righe}}
 righe.forEach((q,i)=>xr.fillText(q,w0/2,h0/2+(i-(righe.length-1)/2)*lh,w0-20));xr.restore()}
function quadro(){preparaFondo();const w=tr.width,h=tr.height;xr.setTransform(1,0,0,1,0,0);xr.fillStyle='#222';xr.fillRect(0,0,w,h);if(fondoImg)copri(fondoImg,fondoImg.naturalWidth,fondoImg.naturalHeight);
 if(vMio.style.display==='block')copri(vMio,vMio.videoWidth,vMio.videoHeight);if(c0.style.display==='block')copri(c0,c0.width,c0.height);for(const c of[c1,c2,c3])xr.drawImage(c,0,0,w,h);fumetto(w/W)}
const sopraReg=sopra;sopra=function(){sopraReg();if(!reg)return;if(reg.via&&!fondoImg&&performance.now()-reg.da<1500)return preparaFondo();quadro();if(reg.via){reg.via=false;reg.da=performance.now();reg.m.start(1000)}};
/* una foto della scena com'è adesso (selfie insieme): da chiamare dentro sopra(), quando tutto è disegnato */
window.fotoScena=()=>{if(!reg){tr.width=720;tr.height=Math.round(720*H/W/2)*2;quadro()}const c=tela(tr.width,tr.height);c.getContext('2d').drawImage(tr,0,0);return c};window.preparaFoto=preparaFondo;
/* ---------- parte e si ferma ---------- */
const tipoReg=()=>['video/mp4;codecs=avc1,mp4a.40.2','video/mp4;codecs=avc1.64001f,mp4a.40.2','video/mp4;codecs=avc1.42E01E,mp4a.40.2','video/mp4;codecs=avc1.42E01E,opus','video/mp4','video/webm;codecs=vp8,opus','video/webm'].find(t=>MediaRecorder.isTypeSupported(t));
const minuti=s=>Math.floor(s/60)+':'+String(Math.floor(s%60)).padStart(2,'0');
function registra(){if(reg)return;if(!window.MediaRecorder||!tipoReg()||!audio())return di('Su questo telefono non riesco a registrare. Aggiorna Android System WebView.');
 if(foglio.classList.contains('su'))chiudiFoglio();const w=720;tr.width=w;tr.height=Math.round(w*H/W/2)*2;fondoDa='';fondoImg=null;ultimo=T;
 const st=tr.captureStream(30);const presa=ac.createMediaStreamDestination();collega.call(canale(ac),presa);presa.stream.getAudioTracks().forEach(t=>st.addTrack(t));const pezzi=[],tipo=tipoReg();let m;
 try{m=new MediaRecorder(st,{mimeType:tipo,videoBitsPerSecond:4e6,audioBitsPerSecond:128e3})}catch(e){console.error('registra: '+e.message);canale(ac).disconnect(presa);return di('Non riesco a registrare. Riprova tra poco.')}
 const mio=reg={m,presa,via:true,da:performance.now()};if(window.Nativo&&Nativo.voceFile)window.parlaReg=parlaFile;if(discoV)aggancia(discoV);
 m.ondataavailable=e=>{if(e.data.size)pezzi.push(e.data)};m.onerror=e=>{console.error('registra: '+(e.error&&e.error.message));ferma2()};
 m.onstop=()=>{st.getVideoTracks().forEach(t=>t.stop());spenta(mio);const b=new Blob(pezzi,{type:tipo.split(';')[0]});if(b.size<2000){console.error('registra: video vuoto');return di('Il video è venuto vuoto. Riprova.')}mostraFilmato(b)};
 const b=$('#reg');b.classList.add('va');mio.tm=setInterval(()=>{const s=(performance.now()-mio.da)/1000;b.lastChild.textContent='Ferma '+minuti(s);if(s>=MAXREG)ferma2()},250);b.lastChild.textContent='Ferma 0:00'}
function spenta(r){try{canale(ac).disconnect(r.presa)}catch(_){}clearInterval(r.tm);if(reg===r)reg=null;window.parlaReg=null;const b=$('#reg');b.classList.remove('va');b.lastChild.textContent='Registra'}
function ferma2(){const r=reg;if(!r)return;clearInterval(r.tm);if(r.m.state!=='inactive')r.m.stop();else spenta(r)}
$('#reg').onclick=()=>{audio();reg?ferma2():registra()};document.addEventListener('visibilitychange',()=>{if(document.hidden)ferma2()});
/* ---------- il video fatto: guardalo, scaricalo, condividilo ---------- */
let passato=false;
function mostraFilmato(b){if(filmato)URL.revokeObjectURL(filmato.u);const est=/mp4/.test(b.type)?'mp4':'webm',g=new Date(),z=n=>String(n).padStart(2,'0');passato=false;
 filmato={b,u:URL.createObjectURL(b),n:`${document.title.replace(/ /g,'_')}_${g.getFullYear()}-${z(g.getMonth()+1)}-${z(g.getDate())}_${z(g.getHours())}-${z(g.getMinutes())}-${z(g.getSeconds())}.${est}`};console.error('REGISTRATO '+b.type+' '+b.size);
 if(foglio.classList.contains('su'))chiudiFoglio();ferma();zittaRegistrata();$('#frase').classList.remove('su');quale='filmato';foglio.scrollTop=0;foglio.classList.add('su');
 foglio.innerHTML='<h2>Il tuo video è pronto</h2><video id="vreg" controls playsinline preload="metadata"></video><div class="due"><button id="vsc">⬇️ Scarica</button><button id="vco">📤 Condividi</button></div><p id="avv" role="status"></p><button class="largo piano" id="vno">Chiudi</button>';
 $('#vreg').src=filmato.u;$('#vsc').onclick=()=>daiFilmato('scarica');$('#vco').onclick=()=>daiFilmato('condividi');$('#vno').onclick=()=>{$('#vreg').pause();chiudiFoglio()}}
window.mollaFilm=t=>{const a=$('#avv');if(a)a.textContent=t};
let passando=false;async function daiFilmato(che){const f=filmato;if(!f||passando)return;passando=true;try{
 if(window.Nativo&&Nativo.filmPezzo){if(!passato){mollaFilm('Preparo il video…');const P1=393216;for(let i=0;i<f.b.size;i+=P1){const a=new Uint8Array(await f.b.slice(i,i+P1).arrayBuffer());let s='';for(let j=0;j<a.length;j+=8192)s+=String.fromCharCode.apply(null,a.subarray(j,j+8192));if(!Nativo.filmPezzo(i===0,btoa(s)))throw new Error('memoria')}passato=true}mollaFilm('');Nativo.filmFatto(f.n,che);return}
 const file=new File([f.b],f.n,{type:f.b.type});if(che==='condividi'&&navigator.canShare&&navigator.canShare({files:[file]}))return await navigator.share({files:[file]});const a=document.createElement('a');a.href=f.u;a.download=f.n;a.click();mollaFilm('Scaricato')}
 catch(e){if(e.name!=='AbortError'){console.error('film: '+e.message);mollaFilm('Non riesco a salvarlo. Controlla lo spazio libero sul telefono.')}}finally{passando=false}}
})();
