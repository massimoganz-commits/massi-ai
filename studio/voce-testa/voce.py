# Frasi di Testa a molla con Kokoro-82M (licenza Apache 2.0), uomo "im_nicola", donna "if_sara": si possono dare e vendere.
# Ogni frase viene riascoltata (Whisper) e si tiene la prova più fedele.
import re, os, json, subprocess, difflib, unicodedata, numpy as np, soundfile as sf
from kokoro import KPipeline
from faster_whisper import WhisperModel
G = os.environ["GENERE"]; VOCE = {"uomo": "im_nicola", "donna": "if_sara"}[G]; DOVE = f"native/testa/pagina/voce-{G}"; TONO = "pitch=0.93:formant=preserved,equalizer=f=170:t=q:w=1:g=3" if G == "uomo" else "pitch=1.02:formant=preserved,equalizer=f=220:t=q:w=1:g=1.5"
os.makedirs(DOVE, exist_ok=True); os.makedirs("out", exist_ok=True)
p = KPipeline(lang_code="i", repo_id="hexgrad/Kokoro-82M"); ear = WhisperModel("small", device="cpu", compute_type="int8")
n = lambda s: re.sub(r"[^a-z0-9]+", " ", "".join(c for c in unicodedata.normalize("NFD", s.lower()) if not unicodedata.combining(c))).strip()
righe = [l.rstrip("\n").split("\t") for l in open(f"studio/voce-testa/{G}.tsv", encoding="utf8") if l.strip()]
ok = []; esito = []
for sigla, frase in righe:
    ok.append(sigla)
    if os.path.exists(f"{DOVE}/{sigla}.mp3"): continue
    best = (-1, None, "")
    for vel in (.92, .86, 1.0):
        a = np.concatenate([np.asarray(x.audio) for x in p(frase, voice=VOCE, speed=vel)])
        sf.write("t.wav", a, 24000)
        testo = " ".join(s.text for s in ear.transcribe("t.wav", language="it")[0]).strip()
        v = difflib.SequenceMatcher(None, n(frase), n(testo)).ratio()
        if v > best[0]: best = (v, a, testo)
        if v > .93: break
    sf.write("t.wav", best[1], 24000)
    # un po' più bassa e calda, senza silenzi ai bordi, volume uguale per tutte
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", "t.wav", "-af",
        "silenceremove=start_periods=1:start_threshold=-45dB,areverse,silenceremove=start_periods=1:start_threshold=-45dB,areverse,"
        f"rubberband={TONO},equalizer=f=6500:t=q:w=1:g=-2,loudnorm=I=-16:TP=-1.5,adelay=40,apad=pad_dur=0.1",
        "-ar", "24000", "-ac", "1", "-b:a", "56k", f"{DOVE}/{sigla}.mp3"], check=True)
    esito.append(f"{best[0]:.2f}\t{sigla}\t{frase}\t{best[2]}"); print(esito[-1], flush=True)
json.dump(sorted(set(ok)), open(f"{DOVE}/indice.json", "w"))
open("out/esito-" + G + ".txt", "w").write("\n".join(sorted(esito)))
