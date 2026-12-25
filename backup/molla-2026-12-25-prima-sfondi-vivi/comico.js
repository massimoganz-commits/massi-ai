/* Il comico a teatro (25/12/2026): Menu → Comico. Via il piedistallo: sipario, palcoscenico, pubblico. Cammina, racconta freddure, beve, si siede al pianoforte, si alza e va avanti da solo.
   Le battute sono freddure popolari o scritte da noi: niente pezzi presi da comici, libri o programmi. Con la chiave di chi usa l'app se ne inventa altre.
   Si carica per ultimo, dopo cerchietto.js. */
document.head.insertAdjacentHTML('beforeend','<style>#finecom{position:absolute;left:50%;transform:translateX(-50%);bottom:calc(14px + env(safe-area-inset-bottom));z-index:6;height:48px;padding:0 16px;border-radius:18px;background:#2b1a10;color:#fff;font-size:15px;white-space:nowrap;display:none}#finecom.su{display:block}</style>');
/* tasto indietro del telefono: chiude lo spettacolo */
{const f=window.mollaIndietro;window.mollaIndietro=()=>{if(com&&!scenaC.classList.contains('colonna')&&!foglio.classList.contains('su')&&!menuD.classList.contains('su')){fineComico();return true}return f()}}
/* ---------- freddure: domanda | risposta ---------- */
const BATTUTE=`Che cosa fa un gallo in mezzo al mare?|Galleggia!
Qual è il colmo per un elettricista?|Non trovare la corrente giusta!
Che cosa dice un muro a un altro muro?|Ci vediamo all'angolo!
Perché il pomodoro è diventato rosso?|Perché ha visto l'insalata condirsi!
Che cosa fa un'ape in palestra?|Ronza e lievita!
Qual è il colmo per un giardiniere?|Essere piantato in asso!
Che cosa ordina un fantasma al bar?|Uno spirito!
Sai perché lo scheletro non va alle feste?|Perché non ha il corpo per ballare!
Qual è il colmo per un fornaio?|Avere una figlia di nome Rosetta e non saperla prendere!
Che cosa fa una mucca col terremoto?|Il frullato!
Come si chiama il re dei formaggi?|Sua maestà il Grana!
Qual è l'animale più puntuale?|Il ragno, perché ha sempre la tela in orario. Non fa ridere? Lo so.
Che cosa dice una lampadina al dottore?|Mi sento un po' spenta!
Qual è il colmo per un idraulico?|Non capire un tubo!
Perché l'orologio va dallo psicologo?|Perché ha sempre l'ansia dei minuti!
Che cosa fa un pesce che si annoia?|Fa il muto. Come sempre!
Qual è il colmo per un sarto?|Perdere il filo del discorso!
Che cosa dice il caffè allo zucchero?|Senza di te la vita è amara!
Perché il libro di matematica è triste?|Perché è pieno di problemi!
Qual è il colmo per un barbiere?|Perdere il treno per un pelo!
Che cosa fa un cane con la chitarra?|Abbaia in do maggiore!
Come si saluta un pianoforte?|Ciao, ti lascio in buone mani!
Qual è il colmo per un pescatore?|Non saper che pesci pigliare!
Che cosa mangia un computer a merenda?|I biscotti. Li accetta sempre tutti!
Perché la scopa è arrivata in ritardo?|Perché ha spazzato via la sveglia!
Qual è il colmo per un camionista?|Avere un carico di nervi!
Che cosa dice un cestino a un altro cestino?|Oggi mi sento proprio giù, ma mi riciclo!
Qual è il colmo per un operatore ecologico?|Avere una moglie che lo pianta e non sapere dove buttarsi!
Sai qual è il bidone più allegro?|Quello della carta: ha sempre qualcosa da raccontare!
Perché il vetro non litiga mai?|Perché va subito in mille pezzi!
Che cosa fa la plastica in vacanza?|Si rilassa e non si scompone!
Qual è il colmo per un cuoco?|Avere una fidanzata acida e non poterla girare!
Che cosa dice la pasta all'acqua?|Con te mi sciolgo, ma resto al dente!
Perché la pizza non racconta segreti?|Perché poi fila tutto!
Che cosa fa un limone in banca?|Chiede un prestito, perché è spremuto!
Qual è il colmo per un ladro?|Rubare un calendario e prendersi dodici mesi!
Che cosa dice un dente quando il dentista va via?|Che vuoto che sento!
Qual è il colmo per un pilota?|Avere sempre la testa fra le nuvole!
Come fa un elefante a nascondersi?|Si mette gli occhiali da sole. Mai visto uno? Ecco, funziona!
Che cosa fa un pinguino al sole?|Si pente!
Qual è il colmo per un pittore?|Vedere tutto nero!
Perché la bicicletta non sta in piedi da sola?|Perché è a due ruote e tanto stanca!
Che cosa dice la forchetta al coltello?|Sei proprio tagliente stamattina!
Qual è il colmo per un musicista?|Avere una vita senza note!
Che cosa fa un pollo in ascensore?|Va su di pio, e giù di coccodè!
Perché il mare è salato?|Perché i pesci non hanno mai pagato il conto!
Qual è il colmo per un postino?|Non lasciare mai il segno, solo l'avviso!
Che cosa dice una candela all'altra?|Stasera esco a prendere fuoco!
Perché il gatto guarda sempre il computer?|Perché vuole prendere il mouse!
Che cosa fa un gatto dal notaio?|Mette la zampa sul testamento del pesce rosso!
Qual è il colmo per un veterinario?|Avere una fame da lupi e un freddo cane!
Come si chiama la moglie del vulcano?|Eruzia. E quando si arrabbia, scappa!
Che cosa dice un ascensore stanco?|Oggi mi sento un po' giù!
Qual è il colmo per un astronauta?|Non avere spazio in casa!
Perché la luna non mangia più?|Perché è piena!
Che cosa fa il sole la sera?|Stacca. Beato lui!
Qual è il colmo per una sveglia?|Dormire in piedi!
Dottore, dottore, mi sento una tenda!|Su, si tiri su!
Dottore, tutti mi ignorano!|Avanti un altro!
Dottore, mi vedo dappertutto delle macchie!|Ha visto un oculista? No, solo macchie!
Dottore, perdo la memoria!|Da quando? Da quando che cosa?
Cameriere, c'è una mosca nella minestra!|Stia tranquillo, ci pensa il ragno nel pane!
Cameriere, questo caffè sa di terra!|Per forza, l'hanno macinato stamattina!
Cameriere, avete spaghetti alla carbonara?|Sì. E allora ci saluti la carbonara!
Mia nonna fa una dieta di tre giorni.|Ha già perso settantadue ore!
Ieri ho comprato un boomerang nuovo.|Sono tre ore che provo a buttare quello vecchio!
Ho comprato una scatola di niente.|Era in offerta. Ne ho prese due!
Il mio cane fa finta di non sentirmi.|È un cane di carattere. O è il gatto!
Ho chiesto alla bilancia un consiglio.|Mi ha detto: uno alla volta, per favore!
Ho provato a fare ginnastica.|Mi sono alzato. Poi mi è passata!
Ho messo la sveglia sotto il cuscino.|Adesso arrivo in ritardo, ma in tempo per i sogni!
Mio cugino ha una memoria di ferro.|Infatti è tutta arrugginita!
Sono andato a letto con le galline.|Russano da matti!
Al supermercato mi hanno chiesto: sacchetto?|No, grazie, mi chiamo in un altro modo!
Ho aperto il frigo e c'era la luce accesa.|Ho capito perché la bolletta è così alta: legge di notte!
Mi hanno rubato il dizionario.|Sono rimasto senza parole!
Volevo raccontarvi la barzelletta del tempo.|Ma non ne ho!
Volevo raccontarvi quella dell'ascensore.|Ma fa troppi alti e bassi!
Sapete quella del muratore?|Lasciamo stare, è ancora in costruzione!
Sapete quella del letto?|Non l'hanno ancora rifatta!
Sapete quella del pane?|È vecchia, è rafferma!
Ho un amico che parla con le piante.|Dice che almeno loro lo lasciano finire!
Ho fatto il corso di lettura veloce.|Ho letto un libro in dieci minuti. Parlava di gente!
Il mio dottore mi ha detto di mangiare leggero.|Adesso mangio al buio!
Il mio telefono è più intelligente di me.|Ma io so stare senza batteria. Mezz'ora!
Lo sapete perché ho la testa a molla?|Perché la testa a posto era finita!
Mi hanno chiesto se ho la testa sulle spalle.|Ho detto: dipende dal vento!
Da piccolo volevo fare l'equilibrista.|Poi mi sono visto allo specchio!
Che cosa fa uno zero davanti a un otto?|Gli dice: bella cintura!
Che cosa dice il numero uno al dieci?|Senza di me non sei nessuno!
Perché il fantasma ha preso l'ascensore?|Per tirarsi su di spirito!
Qual è la città preferita dei ragni?|Mosca!
Qual è il paese dove si ride di più?|Dove non raccontano le mie!
Che cosa fa una lumaca su una tartaruga?|Urla: piano, che ho paura!
Perché le giraffe hanno il collo lungo?|Perché gli puzzano i piedi!
Che cosa dice un cappello a una sciarpa?|Tu resta in giro, io vado avanti di testa!
Qual è il colmo per un comico?|Raccontare questa!
Che cosa fa un maiale sotto il sole?|La porchetta!
Che cosa cerca un mago al supermercato?|Le offerte che spariscono!
Perché il ghiacciolo non va mai a scuola?|Perché al primo compito si scioglie!`.split('\n').map(r=>r.split('|'));
Object.assign(FRASI,{c_apre:['Buonasera, buonasera! Comodi, tanto dura poco!','Eccomi! Chi ha pagato il biglietto? Nessuno? Meglio così!','Benvenuti a teatro! Le uscite di sicurezza sono lì, vi serviranno!'],
 c_ride:['Grazie, grazie! Siete troppo buoni!','Avete riso davvero? Allora ne ho altre cento!','Ride anche quello in fondo, l\'ho visto!'],
 c_grilli:['Silenzio. Sento i grilli.','Questa la capite domani.','Non fa ridere? Nemmeno a me.','Ci ho messo tre giorni a scriverla. Si sente, eh?','Va bene, questa la taglio.'],
 c_pomodoro:['Ehi! Il pomodoro lo voglio nel sugo!','Grazie, mi mancava giusto il contorno!'],
 c_acqua:['Un sorso d\'acqua, che la battuta era secca.','Scusate, mi si è asciugata la molla.'],c_piano:['E adesso, un po\' di cultura. Pianoforte!','Mi siedo, così riposate anche voi.'],c_dopopiano:['Grazie! Il pianoforte sapeva già tutto.','Ho sbagliato solo le note!'],
 c_fuma:['Pausa sigaretta. Voi no, voi restate lì.'],c_fine:['Grazie a tutti! Siete stati un pubblico bellissimo!','Buonanotte! E guidate piano, che la testa balla!']});
if(!Array.isArray(P.batt))P.batt=[];
const tutteB=()=>[...BATTUTE,...P.batt],nuovaB=()=>{const l=tutteB(),d=nuovaFrase('battute',l.map(b=>b[0]));return l.find(b=>b[0]===d)};
let nasceB=false;async function inventaB(){if(nasceB||!haChiave()||Date.now()-(P.battIl||0)<864e5)return;nasceB=true;P.battIl=Date.now();salva();
 const r=await chiediAI('Scrivi 25 freddure italiane originali, giochi di parole stupidi e innocenti, del tipo "qual è il colmo per", "che cosa fa", "dottore, dottore", "cameriere". Inventale tu, non copiare battute di comici famosi. Niente parolacce, sesso, politica, religione, malattie gravi o prese in giro di gruppi di persone. Una per riga, così: domanda o premessa|risposta. Senza numeri e senza emoji.');nasceB=false;
 const l=r.split('\n').map(t=>t.replace(/^[\s\d.)*•-]+/,'').split('|').map(q=>q.trim().replace(/[*"«»]/g,''))).filter(b=>b.length===2&&b[0].length>7&&b[1].length>2&&b[0].length<120&&b[1].length<140);if(l.length){P.batt=[...P.batt,...l].slice(-150);salva()}}
/* ---------- rumori di sala ---------- */
const adesso=()=>ac.currentTime,sala=()=>P.voce&&P.vol&&audio();
const badum=()=>{if(!sala())return;const t=adesso()+.03,g=ac.createGain();g.gain.value=P.vol*.8;g.connect(ac.destination);colpoS(rullB(),t,.8,g);colpoS(rullB(),t+.16,.8,g);colpoS(cassaB(),t+.36,1,g);colpoS(piattoB(),t+.36,.7,g)};
const applausi=(sec=2.2,forte=.2)=>{if(!sala())return;const t=adesso(),g=ac.createGain();g.gain.value=P.vol;g.connect(ac.destination);for(let i=0;i<sec*42;i++){const q=Math.random();colpoS(charB(),t+q*sec,forte*(1-q*.6)*R(.4,1.5),g)}};
const grilli=()=>{for(let i=0;i<3;i++)for(let j=0;j<4;j++)setTimeout(()=>com&&suono(4300,4300,.05,'sine',.04),i*620+j*85)};
/* ---------- la scena ---------- */
VIVI.push(['teatro','Teatro','repeating-linear-gradient(90deg,#8e1622 0 10px,#c0263a 10px 20px)']);
const pavimento=()=>H-26-150*s;let faro=0;
let teatroK='',teatroF=null;function teatroFermo(){const dd=Math.min(1.5,D),c=tela(Math.round(W*dd),Math.round(H*dd)),x=c.getContext('2d');x.scale(dd,dd);const Y=H*.71;let g=x.createLinearGradient(0,0,0,Y);g.addColorStop(0,'#1a0610');g.addColorStop(1,'#4a0f22');x.fillStyle=g;x.fillRect(0,0,W,Y+2);
 /* fondale di velluto */for(let i=0;i<Math.ceil(W/26);i++){g=x.createLinearGradient(i*26,0,i*26+26,0);g.addColorStop(0,'#3d0b1a');g.addColorStop(.5,'#74162d');g.addColorStop(1,'#33091a');x.fillStyle=g;x.fillRect(i*26,0,27,Y)}g=x.createLinearGradient(0,0,0,Y);g.addColorStop(0,'#0009');g.addColorStop(.6,'#0002');g.addColorStop(1,'#0007');x.fillStyle=g;x.fillRect(0,0,W,Y);
 /* assi di legno in prospettiva */g=x.createLinearGradient(0,Y,0,H);g.addColorStop(0,'#6b3c1c');g.addColorStop(.5,'#a9662f');g.addColorStop(1,'#7a4420');x.fillStyle=g;x.fillRect(0,Y,W,H-Y);x.strokeStyle='#3b1d0a99';x.lineWidth=2;for(let i=-9;i<=9;i++){x.beginPath();x.moveTo(W/2+i*W*.075,Y);x.lineTo(W/2+i*W*.19,H);x.stroke()}x.fillStyle='#0004';x.fillRect(0,Y,W,5);
 /* quinte e mantovana */for(const v of[0,1]){x.save();if(v){x.translate(W,0);x.scale(-1,1)}for(let i=0;i<4;i++){const w=W*.045;g=x.createLinearGradient(i*w,0,i*w+w,0);g.addColorStop(0,'#7a0f1e');g.addColorStop(.45,'#d2303f');g.addColorStop(1,'#6a0c1a');x.fillStyle=g;x.beginPath();x.moveTo(i*w,0);x.lineTo(i*w+w+1,0);x.quadraticCurveTo(i*w+w*(.7-i*.12),H*.45,i*w*.62+w*.8,Y+H*.05);x.lineTo(i*w*.62-2,Y+H*.05);x.quadraticCurveTo(i*w*.75,H*.45,i*w,0);x.fill()}x.strokeStyle='#f0c653';x.lineWidth=6;x.beginPath();x.moveTo(-4,H*.47);x.quadraticCurveTo(W*.07,H*.5,W*.125,H*.46);x.stroke();x.restore()}
 const n=6;for(let i=0;i<n;i++){const a1=W/n*i,b1=W/n;g=x.createLinearGradient(a1,0,a1+b1,0);g.addColorStop(0,'#7a0f1e');g.addColorStop(.5,'#d9374a');g.addColorStop(1,'#7a0f1e');x.fillStyle=g;x.beginPath();x.moveTo(a1,0);x.lineTo(a1+b1,0);x.lineTo(a1+b1,H*.045);x.quadraticCurveTo(a1+b1/2,H*.1,a1,H*.045);x.fill();x.strokeStyle='#f0c653';x.lineWidth=4;x.beginPath();x.moveTo(a1+b1,H*.045);x.quadraticCurveTo(a1+b1/2,H*.1,a1,H*.045);x.stroke()}return c}
DS.teatro=function(x,d){const k=W+'/'+H+'/'+D;if(k!==teatroK){teatroK=k;teatroF=teatroFermo()}x.drawImage(teatroF,0,0,W,H);faro+=((ox+176*s)-faro)*Math.min(1,d*3);const F=pavimento();
 x.save();x.globalCompositeOperation='lighter';let g=x.createLinearGradient(0,0,0,F);g.addColorStop(0,'rgba(255,240,190,.34)');g.addColorStop(1,'rgba(255,240,190,.1)');x.fillStyle=g;x.beginPath();x.moveTo(W*.5-14,-10);x.lineTo(W*.5+14,-10);x.lineTo(faro+190*s,F);x.lineTo(faro-190*s,F);x.fill();x.translate(faro,F);x.scale(1,.2);g=x.createRadialGradient(0,0,10,0,0,215*s);g.addColorStop(0,'rgba(255,240,190,.6)');g.addColorStop(.75,'rgba(255,235,170,.3)');g.addColorStop(1,'rgba(255,235,170,0)');x.fillStyle=g;x.beginPath();x.arc(0,0,215*s,0,7);x.fill();x.restore()};
/* al posto del piedistallo: ombra, asta col microfono e sgabello */
let com=null,giu=0;const palcoTe=palco;palco=function(x){if(!com)return palcoTe(x);window.senzaPalco=true;const S1=(f)=>{x.save();x.translate(ox,oy);x.scale(s,s);f();x.restore()};S1(()=>{const F=YC+388+(window.piuAlto||0);x.fillStyle='#0006';x.beginPath();x.ellipse(176,F,120,20,0,0,7);x.fill();
  if(giu>1){const q=liscio(0,26,giu);x.globalAlpha=q;seg(x,'#1a1a1e',9,130,F-150,118,F+6);seg(x,'#1a1a1e',9,222,F-150,234,F+6);x.fillStyle='#b3141f';x.beginPath();x.roundRect(108,F-176,136,30,12);x.fill();x.globalAlpha=1}});
 /* il microfono resta al suo posto */x.save();x.translate(W*.5+(LW*.5+16)*s*(W<430?.62:.9),oy);x.scale(s,s);{const F=YC+372;ov(x,'#0006',0,F+6,40,8);ov(x,'#17171b',0,F,36,8);seg(x,'#8d949b',6,0,F,0,YC+40);seg(x,'#8d949b',5,0,YC+42,-18,YC+20);x.save();x.translate(-24,YC+12);x.rotate(-.8);x.fillStyle='#26262c';x.fillRect(-7,-4,14,34);ov(x,'#c9ced3',0,-12,13,15);x.strokeStyle='#6d747b';x.lineWidth=1.6;for(let i=-8;i<=8;i+=5){x.beginPath();x.moveTo(-12,-12+i);x.lineTo(12,-12+i);x.moveTo(i,-25);x.lineTo(i,1);x.stroke()}x.restore()}x.restore();
 try{palcoTe(x)}finally{window.senzaPalco=false}};
{const m=misura;removeEventListener('resize',misura);misura=function(){m();/* col cappello serve spazio per il fumetto */let k=P.cap?(H-146)/(H-104):1;if(com)k*=.76;if(k!==1){s*=k;ox=(W-LW*s)/2+cam*s+(window.spostaS?spostaS():0);oy=H-26-(HH+(window.piuAlto||0))*s}};addEventListener('resize',()=>misura())}
/* seduto al pianoforte: scende lui, il pianoforte resta dov'è */
{const p=DIS.piano,a1=MANO1.piano,b1=MANO2.piano;DIS.piano=(x,q)=>{x.translate(0,-giu);p(x,q)};MANO1.piano=()=>{const m=a1();return[m[0],m[1]-giu]};MANO2.piano=()=>{const m=b1();return[m[0],m[1]-giu]}}
/* ---------- pubblico, sipario e pomodori: davanti a tutto ---------- */
let gioia=0;const pomi=[],gestiTe=disegnaGesti;disegnaGesti=function(x){gestiTe(x);if(!com)return;const n=Math.ceil(W/54)+1;x.save();for(let f=0;f<2;f++)for(let i=0;i<n;i++){const X=i*54-(f?0:27),sa=Math.abs(Math.sin(T*(7+i%3)+i))*10*gioia,Y=H-(f?2:20)-sa,r=19+(i*7+f*3)%6;x.fillStyle=f?'#120710':'#25101d';x.beginPath();x.ellipse(X,Y-r*.4,r*.82,r,0,0,7);x.fill();x.beginPath();x.ellipse(X,Y+r*1.5,r*1.6,r*1.1,0,0,7);x.fill();if((i+f)%4===1){x.beginPath();x.ellipse(X,Y-r*1.3,r*.55,r*.45,0,0,7);x.fill()}if(gioia>.4&&(i+f)%2){for(const v of[-1,1]){x.beginPath();x.ellipse(X+v*(5+6*Math.abs(Math.sin(T*16+i))),Y-r*1.9,5,9,v*.3,0,7);x.fill()}}}
 for(let i=pomi.length-1;i>=0;i--){const p=pomi[i],q=(T-p.t)/.7;if(q>3){pomi.splice(i,1);continue}const X=p.x+(p.X-p.x)*Math.min(1,q),Y=q<1?H-30+(p.Y-H+30)*q-Math.sin(q*Math.PI)*H*.12:p.Y+(q-1)*60;x.globalAlpha=q<1?1:1-(q-1)/2;x.font=`${q<1?34:46}px sans-serif`;x.textAlign='center';if(q<1)x.fillText('🍅',X,Y);else{x.fillStyle='#d8321f';for(let j=0;j<7;j++){x.beginPath();x.ellipse(X+Math.cos(j*.9)*(14+j),Y+Math.sin(j*.9)*(10+j),9,12,0,0,7);x.fill()}}if(q>=1&&!p.b){p.b=1;va+=260;FX.pof()}x.globalAlpha=1}
 const q=com.chiude?liscio(0,1.6,T-com.chiude):1-liscio(.5,2.6,T-com.t);if(q>.002){const w=W*.52*q;for(const v of[0,1]){x.save();if(v){x.translate(W,0);x.scale(-1,1)}for(let i=0;i<7;i++){const a1=w/7*i,g=x.createLinearGradient(a1,0,a1+w/7,0);g.addColorStop(0,'#74101d');g.addColorStop(.5,'#cf2b3c');g.addColorStop(1,'#6a0c1a');x.fillStyle=g;x.fillRect(a1,0,w/7+1,H)}x.fillStyle='#f0c653';x.fillRect(0,H-14,w,8);x.restore()}}x.restore()};
/* ---------- la scaletta: va avanti da sola, come un video ---------- */
const zittoC=(g=.5)=>()=>T>parlaFino+g,ferm=()=>!az&&T>parlaFino+.3,largoT=()=>Math.max(16,Math.min(150,(W/2-10)/s-(window.spostaS&&spostaS()?235:180)));
const cammC=x=>[()=>{meta=lim(x,-largoT(),largoT())},()=>meta==null],dice=(t,g)=>[()=>{di(t);va+=R(-90,90)},zittoC(g)],pausa=n=>{let t;return[()=>{t=T},()=>T-t>n]};
function reazione(){const q=Math.random();if(q<.6)return[[()=>{badum();setTimeout(()=>{if(!com)return;applausi(1.8);com.gode=T+2.4;for(let i=0;i<6;i++)lancia(['😂','👏','🤣'][i%3],R(20,W-20),H-50,30)},520)},()=>true],pausa(2.3),...(Math.random()<.3?[dice(pesca('c_ride'),.4)]:[])];
 if(q<.88)return[[()=>{badum();setTimeout(grilli,900);setTimeout(()=>com&&lancia('🦗',W*.8,H-60,30),900)},()=>true],pausa(2.4),dice(pesca('c_grilli'),.4)];
 return[[()=>{pomi.push({t:T,x:R(W*.1,W*.9),X:ox+176*s,Y:oy+300*s})},()=>true],pausa(1),dice(pesca('c_pomodoro'),.4)]}
const battutaP=()=>{const b=nuovaB();return[dice(b[0],.55),dice(b[1],.1),...reazione()]};
const NUMERI={acqua:()=>[dice(pesca('c_acqua'),.2),[()=>azione('acqua'),ferm]],piano:()=>[cammC(0),dice(pesca('c_piano'),.2),[()=>suonaDaSe(['gioia','notte'][RIN(2)],'piano'),()=>!inConcerto()&&!az],[()=>{applausi(2);com.gode=T+2},()=>true],dice(pesca('c_dopopiano'),.3)],giocoliere:()=>[[()=>azione('giocoliere'),ferm]],magia:()=>[[()=>azione('magia'),ferm]],balla:()=>[[()=>balla(),()=>ballo<T&&!az&&T>parlaFino+.3]],telefono:()=>[[()=>azione('telefono'),ferm]],...(window.fumo?{sigaretta:()=>[dice(pesca('c_fuma'),.2),[()=>azione('sigaretta'),ferm]]}:{})};
function altriPassi(){const c=com;c.n++;const p=[cammC((c.n%2?-1:1)*R(.4,1)*largoT()),...battutaP()];if(c.n%2===0){if(!c.num.length)c.num=Object.keys(NUMERI).sort(()=>Math.random()-.5);const k=c.num.shift();p.push(pausa(.4),...NUMERI[k]())}return p}
function comincia(){if(com)return;audio();sveglialo();ferma();chiudiFoglio();chiudiMenu();colonna(false);spegniLive();P.sfondoPrima={v:P.sfondo||null};com={t:T,passi:[],n:0,num:['piano','acqua'],gode:0,prima:P.sfondo};P.sfondo='teatro';mettiSfondo();cam=0;meta=null;misura();$('#finecom').classList.add('su');applausi(2.4);com.gode=T+3;com.passi=[pausa(2.6),dice(pesca('c_apre'),.4)];com.via=false;inventaB()}
function fineComico(){if(!com||com.chiude)return;ferma();com.passi=[];com.ora=null;com.chiude=T;di(pesca('c_fine'));applausi(2.6);com.gode=T+3;$('#finecom').classList.remove('su');const mio=com;setTimeout(()=>{if(com!==mio)return;ferma();com=null;giu=0;P.sfondo=P.sfondoPrima?P.sfondoPrima.v:null;P.sfondoPrima=null;salva();mettiSfondo();cam=0;meta=null;misura()},3400)}
const giroTe=giroGesti;giroGesti=function(d){giroTe(d);const siede=com&&inConcerto()&&str==='piano';if(siede||giu>.05){giu+=((siede?30:0)-giu)*Math.min(1,d*4);if(giu<.06)giu=0;if(!cerchio)oy=H-26-(HH+(window.piuAlto||0))*s+giu*s}
 if(!com)return;ultimo=T;gioia+=((T<com.gode?1:0)-gioia)*Math.min(1,d*5);if(com.chiude||presa||gioco||rec||live||foglio.classList.contains('su')||menuD.classList.contains('su'))return;
 if(com.ora){if(!com.ora[1]())return;com.ora=null}if(!com.passi.length)com.passi=altriPassi();com.ora=com.passi.shift();com.ora[0]()};
/* toccarlo a teatro: risponde e poi riprende da dove era */
{const f=vaiA;vaiA=function(x,g){f(x,g);if(com)meta=lim(x,-largoT(),largoT())}}
if(P.sfondoPrima){P.sfondo=P.sfondoPrima.v;P.sfondoPrima=null;salva();mettiSfondo()}
/* ---------- tasti e voce ---------- */
$('#facce').insertAdjacentHTML('afterend','<button id="finecom">🎭 Fine spettacolo</button>');$('#finecom').onclick=fineComico;
$('#barra').insertAdjacentHTML('afterbegin','<button data-b="comico"><span>🎭</span>Comico</button>');$('[data-b=comico]').onclick=()=>{com?fineComico():comincia()};
ORDINI.unshift([/\b(fai il comico|vai a teatro|cabaret|fai lo spettacolo)\b/,()=>comincia()]);
/* la barzelletta singola pesca dalle stesse */
{const una=()=>{sveglialo();ferma();const b=nuovaB(),mio=di(b[0]);const q=setInterval(()=>{if(T>parlaFino+.5){clearInterval(q);if(live&&0)return;di(b[1]);const z=setInterval(()=>{if(T>parlaFino+.1){clearInterval(z);badum();for(let i=0;i<4;i++)lancia('😂',W/2+R(-90,90),H*.4,30)}},150)}},150)};const i=COSE.findIndex(c=>c[0]==='Barzelletta');if(i>=0)COSE[i][2]=una;ORDINI.unshift([/\b(barzelletta|una battuta|fammi ridere)\b/,una])}
misura();if(/[#&]comico/.test(location.hash))setTimeout(comincia,1500);
window.Comico={comincia,fineComico,get s(){return com&&{n:com.n,passi:com.passi.length,giu,chiude:!!com.chiude}}};
if(window.TESTA&&typeof FEMM==='object')Object.assign(FEMM,{'Sono rimasto senza parole!':'Sono rimasta senza parole!','Mi sono alzato. Poi mi è passata!':'Mi sono alzata. Poi mi è passata!','Sono andato a letto con le galline.':'Sono andata a letto con le galline.','Poi mi sono visto allo specchio!':'Poi mi sono vista allo specchio!'});
