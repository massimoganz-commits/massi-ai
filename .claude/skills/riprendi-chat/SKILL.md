---
name: "riprendi-chat"
description: "Quando una chat di Massi diventa lunga salva il punto in memoria, e quando apre una chat nuova riprende da lì come se fosse la stessa chat."
---

# Riprendi chat

Massi non vuole sprecare token con chat troppo lunghe, ma vuole che la chat nuova continui la vecchia senza rispiegare niente. Risposte brevi, in italiano.

## A) La chat è lunga: salva il punto
Quando la chat è diventata lunga (molti lavori fatti, tanti file letti), oppure Massi dice "salva", "chiudiamo" o "apro una chat nuova":
1. Leggi il file di memoria `/areas/ultima-chat.md` (se c'è) con memory_read, per avere il numero di versione.
2. Riscrivilo tutto con memory_write (con if_version, oppure `new` se non esiste). Contenuto:
   - frontmatter: `name: ultima-chat`, `description: Punto in cui è rimasta l'ultima chat di Massi — leggere quando dice riprendi o continua`, `sources: [cowork]`, `aliases: [ultima chat, riprendi]`
   - data e ora
   - progetto su cui si lavorava (nome, repo, cartella, link online)
   - cosa è stato fatto, in righe brevi
   - cosa resta da fare, nell'ordine giusto
   - limiti o cose che mancano (es. chiavi API da dare)
   - le ultime richieste di Massi, con le sue parole
   Ogni riga inizia con `[stated]`. Massimo 40 righe: tieni solo quello che serve per continuare.
3. Di' a Massi in una riga: "Ho salvato il punto. Apri una chat nuova e di' 'riprendi'."

Ricordagli tu di aprire una chat nuova quando la chat è lunga, e salva il punto prima di dirlo.

## B) Chat nuova: riprendi
Quando Massi apre una chat nuova e dice "riprendi", "continua", "dove eravamo" o "l'ultima chat":
1. Leggi `/areas/ultima-chat.md` e il file di memoria del progetto nominato lì (es. `/areas/app-tipo-yuka.md`).
2. Se c'è un repo, riaprilo (add_repo, clone) come dicono le skill del progetto (es. app-web-massi).
3. Rispondi in una o due frasi: su cosa eravamo e qual è il prossimo passo. Poi parti subito con quel passo, senza chiedere conferma.
4. Se il file non c'è, dillo in una riga e chiedi solo su quale progetto continuare.

## Regole
- Non salvare mai dati sensibili (salute, soldi, numeri di carte o documenti).
- Il file contiene solo l'ultima chat: ogni volta si riscrive da capo, non si accumula.