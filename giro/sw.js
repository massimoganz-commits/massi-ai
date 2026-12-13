const C='giro-v6',T='giro-mappe',F=['./','index.html','lib/leaflet.js','lib/leaflet.css','manifest.webmanifest','icon-192.png','icon-512.png','icon-512-maskable.png'];
self.addEventListener('install',e=>{e.waitUntil(caches.open(C).then(c=>c.addAll(F)));self.skipWaiting()});
self.addEventListener('activate',e=>{e.waitUntil(caches.keys().then(k=>Promise.all(k.filter(x=>x!==C&&x!==T).map(x=>caches.delete(x)))));self.clients.claim()});
let n=0;
async function pota(){const c=await caches.open(T);const k=await c.keys();if(k.length>2500)for(const r of k.slice(0,k.length-2500))await c.delete(r)}
self.addEventListener('fetch',e=>{const u=new URL(e.request.url);if(e.request.method!=='GET')return;
 if(/\.tile\.openstreetmap\.org$/.test(u.hostname)){ /* mappe viste restano sul telefono: funzionano anche senza campo */
  e.respondWith(caches.open(T).then(async c=>{const h=await c.match(e.request);if(h)return h;try{const r=await fetch(e.request);if(r.ok||r.type==='opaque'){c.put(e.request,r.clone());if(++n%100==0)pota()}return r}catch(x){return h||Response.error()}}));return}
 if(u.origin!==location.origin)return;
 e.respondWith(fetch(e.request,{cache:'no-cache'}).then(r=>{if(r.status===200){const cp=r.clone();caches.open(C).then(c=>c.put(e.request,cp))}return r}).catch(()=>caches.match(e.request)))});
