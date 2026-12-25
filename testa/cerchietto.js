/* Massi a molla (25/12/2026): a destra un tasto solo, piccolo come quello delle faccine. Lo premi ed escono Registra, Frasi, Live e Menu; da Menu si apre il rettangolo con tutte le opzioni.
   Con la colonna chiusa restano fuori solo Chiudi (Live accesa) e Ferma (mentre registra). Si carica per ultimo. */
$('#sto').insertAdjacentHTML('beforebegin','<style>#apri{position:absolute;right:12px;bottom:calc(14px + env(safe-area-inset-bottom));z-index:6;width:52px;height:48px;padding:0;border-radius:18px;background:#fff;font-size:24px;line-height:1;transition:opacity .4s}#apri[aria-expanded=true]{background:#2b1a10;color:#fff}.numero #apri{opacity:.12}#menu{bottom:calc(68px + env(safe-area-inset-bottom));height:46px}#live{bottom:calc(122px + env(safe-area-inset-bottom))}#sto{bottom:calc(176px + env(safe-area-inset-bottom))}#reg{bottom:calc(230px + env(safe-area-inset-bottom))}#scena:not(.colonna) :is(#menu,#sto,#live:not(.accesa),#reg:not(.va)){display:none}#scena:not(.colonna) #live.accesa,#scena:not(.colonna) #reg.va{bottom:calc(68px + env(safe-area-inset-bottom))}#scena:not(.colonna):has(#live.accesa) #reg.va{bottom:calc(122px + env(safe-area-inset-bottom))}</style><button id="apri" aria-label="Apri i tasti" aria-expanded="false">☰</button>');
const scenaC=$('#scena'),apriC=$('#apri'),colonna=si=>{scenaC.classList.toggle('colonna',si);apriC.setAttribute('aria-expanded',si||menuD.classList.contains('su'))};
/* premuto di nuovo chiude quello che è aperto, colonna o rettangolo */
apriC.onclick=()=>{audio();const s=!scenaC.classList.contains('colonna')&&!menuD.classList.contains('su');chiudiFoglio();chiudiMenu();colonna(s)};
{const m=apriD.onclick;apriD.onclick=()=>{m();colonna(false)}}
for(const i of['#reg','#sto','#live'])$(i).addEventListener('click',()=>colonna(false));
apriS.addEventListener('click',()=>colonna(false));area.addEventListener('pointerdown',()=>colonna(false));menuD.addEventListener('click',()=>setTimeout(()=>colonna(false)));
/* tasto indietro del telefono: chiude prima la colonna */
{const m=window.mollaIndietro;window.mollaIndietro=()=>{if(scenaC.classList.contains('colonna')){colonna(false);return true}const r=m();colonna(false);return r}}
