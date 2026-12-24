# Frasi di Massi a molla con Kokoro-82M (licenza Apache 2.0), voce italiana da uomo "im_nicola": si possono dare e vendere.
# Ogni frase viene riascoltata (Whisper) e si tiene la prova più fedele.
import re, os, json, subprocess, difflib, unicodedata, numpy as np, soundfile as sf
from kokoro import KPipeline
from faster_whisper import WhisperModel
os.makedirs("molla/voce", exist_ok=True); os.makedirs("out", exist_ok=True)
p = KPipeline(lang_code="i", repo_id="hexgrad/Kokoro-82M"); ear = WhisperModel("small", device="cpu", compute_type="int8")
n = lambda s: re.sub(r"[^a-z0-9]+", " ", "".join(c for c in unicodedata.normalize("NFD", s.lower()) if not unicodedata.combining(c))).strip()
righe = [l.rstrip("\n").split("\t") for l in open("studio/voce-molla/frasi.tsv", encoding="utf8") if l.strip()]
ok = []; esito = []
for sigla, frase in righe:
    ok.append(sigla)
    if os.path.exists(f"molla/voce/{sigla}.mp3"): continue
    best = (-1, None, "")
    for vel in (.92, .86, 1.0):
        a = np.concatenate([np.asarray(x.audio) for x in p(frase, voice="im_nicola", speed=vel)])
        sf.write("t.wav", a, 24000)
        testo = " ".join(s.text for s in ear.transcribe("t.wav", language="it")[0]).strip()
        v = difflib.SequenceMatcher(None, n(frase), n(testo)).ratio()
        if v > best[0]: best = (v, a, testo)
        if v > .93: break
    sf.write("t.wav", best[1], 24000)
    # un po' più bassa e calda, senza silenzi ai bordi, volume uguale per tutte
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", "t.wav", "-af",
        "silenceremove=start_periods=1:start_threshold=-45dB,areverse,silenceremove=start_periods=1:start_threshold=-45dB,areverse,"
        "rubberband=pitch=0.93:formant=preserved,equalizer=f=170:t=q:w=1:g=3,equalizer=f=6500:t=q:w=1:g=-2,loudnorm=I=-16:TP=-1.5,adelay=40,apad=pad_dur=0.1",
        "-ar", "24000", "-ac", "1", "-b:a", "56k", f"molla/voce/{sigla}.mp3"], check=True)
    esito.append(f"{best[0]:.2f}\t{sigla}\t{frase}\t{best[2]}"); print(esito[-1], flush=True)
json.dump(sorted(set(ok)), open("molla/voce/indice.json", "w"))
open("out/esito.txt", "w").write("\n".join(sorted(esito)))
