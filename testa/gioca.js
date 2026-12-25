/* Aggancio della libreria dei giochi (giochi.js) alle app a molla (25/12/2026): tasto Giochi nel menu, voce e suoni del pupazzo, comandi a voce, tasto indietro. */
(()=>{
Giochi.host={dice:t=>{if(!live&&!rec)di(t)},suono:(...a)=>suono(...a),get nome(){return P.nome||'Io'},get lei(){return typeof eLei==='function'&&eLei()},apre(){if(typeof chiudiMenu==='function')chiudiMenu();if(foglio.classList.contains('su'))chiudiFoglio();if(window.Chat)Chat.chiudi();ferma();if(live)spegniLive()},chiude(){sveglialo()}};
$('#barra').insertAdjacentHTML('afterbegin','<button data-b="giochi"><span>🎲</span>Giochi</button>');$('[data-b=giochi]').onclick=()=>{audio();Giochi.apri()};
{const g0=giroGesti;giroGesti=function(d){g0(d);if(Giochi.su){ultimo=T;noia=18}}}
const nomi=Object.entries(Giochi.GIOCHI).map(([k,g])=>[k,g[0].toLowerCase()]);
ORDINI.unshift([{test:t=>t.split(' ').length<7&&/\b(apri i giochi|giochiamo|facciamo un gioco|voglio giocare)\b/.test(t)&&!nomi.some(([,n])=>t.includes(n))},()=>Giochi.apri()],[{test:t=>t.split(' ').length<9&&/\b(gioc\w*|partita|facciamo una?)\b/.test(t)&&nomi.some(([,n])=>t.includes(n))},t=>{const x=nomi.filter(([,n])=>String(t).toLowerCase().includes(n)).sort((a,b)=>b[1].length-a[1].length)[0];Giochi.apri(x&&x[0])}]);
{const f=window.mollaIndietro;window.mollaIndietro=()=>Giochi.indietro()||(f?f():false)}
/* un invito, una visita o una chiamata non aspettano la fine della partita */
{const v=window.visitaArriva;window.visitaArriva=function(t,x,n,id){if(Giochi.su&&(t==='invito'||t==='visita'||t==='rtc'&&x&&x.k==='chiama'))Giochi.chiudi();return v?v(t,x,n,id):false}}
})();
