const C='etichetta-chiara-v27',T='ec-tiles-v1',TMAX=4000;
const F=['./','index.html','additivi.js','lib/zxing-browser.min.js','lib/leaflet/leaflet.js','lib/leaflet/leaflet.css','manifest.webmanifest','icon-192.png','icon-512.png'];
self.addEventListener('install',e=>{e.waitUntil(caches.open(C).then(c=>c.addAll(F)));self.skipWaiting()});
self.addEventListener('activate',e=>{e.waitUntil(caches.keys().then(k=>Promise.all(k.filter(x=>x.startsWith('etichetta-chiara')&&x!==C).map(x=>caches.delete(x)))));self.clients.claim()});
let puts=0;
async function trim(){const c=await caches.open(T);const k=await c.keys();if(k.length>TMAX)for(const r of k.slice(0,k.length-TMAX))await c.delete(r)}
self.addEventListener('fetch',e=>{const u=new URL(e.request.url);if(e.request.method!=='GET')return;
  // mappe: prima quelle salvate (le zone viste restano disponibili offline)
  if(u.hostname==='tile.openstreetmap.org'){e.respondWith(caches.open(T).then(c=>c.match(e.request).then(hit=>hit||fetch(e.request).then(r=>{if(r.ok&&r.type!=='opaque'){c.put(e.request,r.clone());if(++puts%200===0)trim()}return r}))));return}
  if(u.origin!==location.origin)return;
  e.respondWith(fetch(e.request,{cache:'no-cache'}).then(r=>{const cp=r.clone();caches.open(C).then(c=>c.put(e.request,cp));return r}).catch(()=>caches.match(e.request,{ignoreSearch:true}).then(r=>r||caches.match('./'))))});
