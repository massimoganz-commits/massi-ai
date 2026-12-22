const $ = id => document.getElementById(id);
const stato = (testo, errore = false) => { $("stato").textContent = testo; $("stato").classList.toggle("errore", errore); };

// Spiega in italiano perché il telefono ha detto di no
function motivo(e, cosa) {
  if (e.name === "NotAllowedError" || e.code === 1) return "Permesso non dato: consenti " + cosa + " e riprova.";
  if (e.name === "NotFoundError") return "Su questo telefono non trovo " + cosa + ".";
  if (e.name === "NotReadableError") return "Un'altra app sta usando " + cosa + ".";
  if (e.code === 3) return "Ci sta mettendo troppo: prova vicino a una finestra o all'aperto.";
  return "Non riesco a usare " + cosa + ".";
}

// ---------- archivio: foto e registrazioni restano anche chiudendo l'app ----------
let archivio;
function apriArchivio() {
  return archivio ??= new Promise((ok, no) => {
    const r = indexedDB.open("strumenti", 1);
    r.onupgradeneeded = () => r.result.createObjectStore("cose", { keyPath: "id", autoIncrement: true });
    r.onsuccess = () => ok(r.result);
    r.onerror = () => no(r.error);
  });
}
async function su(modo, fai) {
  const db = await apriArchivio();
  return new Promise((ok, no) => {
    const r = fai(db.transaction("cose", modo).objectStore("cose"));
    r.onsuccess = () => ok(r.result);
    r.onerror = () => no(r.error);
  });
}

// Una scheda con anteprima, "Salva" (sul telefono) ed "Elimina"
function scheda(cosa, dentro) {
  const url = URL.createObjectURL(cosa.blob);
  const d = document.createElement("div");
  d.className = "scheda";
  dentro.src = url;
  const azioni = document.createElement("div");
  azioni.className = "azioni";
  const salva = document.createElement("a");
  salva.className = "tasto";
  salva.textContent = "Salva";
  salva.href = url;
  salva.download = cosa.nome;
  const via = document.createElement("button");
  via.textContent = "Elimina";
  via.onclick = async () => { await su("readwrite", s => s.delete(cosa.id)); d.remove(); URL.revokeObjectURL(url); stato("Eliminato."); };
  azioni.append(salva, via);
  d.append(dentro, azioni);
  return d;
}
function mostra(cosa) {
  if (cosa.tipo === "foto") {
    const img = new Image();
    img.alt = cosa.nome;
    $("foto").prepend(scheda(cosa, img));
  } else {
    const audio = document.createElement("audio");
    audio.controls = true;
    $("voci").prepend(scheda(cosa, audio));
  }
}
async function conserva(tipo, nome, blob) {
  const cosa = { tipo, nome, blob };
  try { cosa.id = await su("readwrite", s => s.add({ tipo, nome, blob })); }
  catch (e) { stato("Memoria piena: elimina qualcosa.", true); }
  mostra(cosa);
}
const adesso = () => new Date().toISOString().slice(0, 19).replace(/[T:]/g, "-");

// ---------- foto ----------
let flusso = null, davanti = false;
async function accendi() {
  spegni();
  try {
    flusso = await navigator.mediaDevices.getUserMedia({ video: { facingMode: davanti ? "user" : "environment", width: { ideal: 1920 } } });
    $("video").srcObject = flusso;
    $("video").hidden = false;
    $("spenta").hidden = true;
    $("accendi").hidden = true;
    $("comandi").hidden = false;
    stato("Fotocamera accesa.");
  } catch (e) { stato(motivo(e, "la fotocamera"), true); }
}
function spegni() {
  flusso?.getTracks().forEach(t => t.stop());
  flusso = null;
  $("video").srcObject = null;
  $("video").hidden = true;
  $("spenta").hidden = false;
  $("accendi").hidden = false;
  $("comandi").hidden = true;
}
$("accendi").onclick = accendi;
$("gira").onclick = () => { davanti = !davanti; accendi(); };
$("spegni").onclick = () => { spegni(); stato("Fotocamera spenta."); };
$("scatta").onclick = () => {
  const v = $("video");
  if (!v.videoWidth) return stato("Un attimo, la fotocamera si sta accendendo.");
  const c = document.createElement("canvas");
  c.width = v.videoWidth;
  c.height = v.videoHeight;
  c.getContext("2d").drawImage(v, 0, 0);
  c.toBlob(async b => { await conserva("foto", "foto-" + adesso() + ".jpg", b); stato("Foto scattata."); }, "image/jpeg", 0.92);
};

// ---------- voce ----------
let registratore = null, orologio = 0;
$("registra").onclick = async () => {
  if (registratore) return registratore.stop();
  try {
    const audio = await navigator.mediaDevices.getUserMedia({ audio: true });
    const tipo = ["audio/mp4", "audio/webm"].find(t => MediaRecorder.isTypeSupported(t));
    const pezzi = [], inizio = Date.now();
    registratore = new MediaRecorder(audio, tipo ? { mimeType: tipo } : {});
    registratore.ondataavailable = e => e.data.size && pezzi.push(e.data);
    registratore.onstop = async () => {
      clearInterval(orologio);
      audio.getTracks().forEach(t => t.stop());
      const blob = new Blob(pezzi, { type: registratore.mimeType.split(";")[0] });
      registratore = null;
      $("s-voce").classList.remove("registra");
      $("registra").textContent = "Registra";
      await conserva("voce", "voce-" + adesso() + (blob.type.includes("mp4") ? ".m4a" : ".webm"), blob);
      stato("Registrazione pronta.");
    };
    registratore.start(1000);
    $("s-voce").classList.add("registra");
    $("registra").textContent = "Ferma";
    $("tempo").textContent = "00:00";
    orologio = setInterval(() => {
      const s = Math.floor((Date.now() - inizio) / 1000);
      $("tempo").textContent = String(Math.floor(s / 60)).padStart(2, "0") + ":" + String(s % 60).padStart(2, "0");
    }, 250);
    stato("Sto registrando…");
  } catch (e) { stato(motivo(e, "il microfono"), true); }
};

// ---------- luogo ----------
$("trova").onclick = () => {
  stato("Cerco la posizione…");
  navigator.geolocation.getCurrentPosition(p => {
    const { latitude: la, longitude: lo, accuracy } = p.coords;
    $("lat").textContent = la.toFixed(5);
    $("lon").textContent = lo.toFixed(5);
    $("prec").textContent = "circa " + Math.round(accuracy) + " m";
    $("mappa").href = "geo:" + la + "," + lo + "?q=" + la + "," + lo;
    $("luogo").hidden = $("mappa").hidden = false;
    stato("Posizione trovata.");
  }, e => stato(motivo(e, "la posizione"), true), { enableHighAccuracy: true, timeout: 20000 });
};

// ---------- file ----------
$("scegli").onchange = async e => {
  const scelti = [...e.target.files];
  e.target.value = "";
  for (const f of scelti) {
    const d = document.createElement("div"), nome = document.createElement("b");
    d.className = "scheda";
    nome.textContent = f.name + " (" + Math.max(1, Math.round(f.size / 1024)) + " KB)";
    d.append(nome);
    if (f.type.startsWith("image/")) { const i = new Image(); i.alt = f.name; i.src = URL.createObjectURL(f); d.append(i); }
    else if (f.type.startsWith("text/")) { const t = document.createElement("pre"); t.textContent = (await f.text()).slice(0, 5000); d.append(t); }
    $("file").prepend(d);
  }
  if (scelti.length) stato(scelti.length === 1 ? "File aperto." : scelti.length + " file aperti.");
};
$("salvanota").onclick = () => {
  const testo = $("nota").value.trim();
  if (!testo) return stato("Scrivi prima la nota.");
  const a = document.createElement("a");
  a.href = URL.createObjectURL(new Blob([testo], { type: "text/plain" }));
  a.download = "nota-" + adesso() + ".txt";
  a.click();
  stato("Nota salvata.");
};

// ---------- schede in basso ----------
document.querySelectorAll("nav button").forEach(b => b.onclick = () => {
  if (b.dataset.vai !== "foto") spegni();
  document.querySelectorAll("nav button").forEach(x => x.classList.toggle("attivo", x === b));
  document.querySelectorAll("section").forEach(s => s.hidden = s.id !== "s-" + b.dataset.vai);
});

su("readonly", s => s.getAll()).then(tutte => tutte.forEach(mostra)).catch(() => {});
