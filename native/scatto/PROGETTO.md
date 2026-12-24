# Scatto per fotografi: progetto (deciso il 24/12/2026, da costruire)

Richiesta di Massi: una sola app al posto delle due Scatto (APK e sito), che regga un evento intero (migliaia di foto, anche 500 GB di RAW), scarti le brutte, tenga le migliori, sistemi con l'AI quelle da salvare, molto attenta ai particolari. Usa la regola fissa: aggiungere, mai togliere (Colore, Social, Migliori, Studio, chiavi di riserva restano).

## Limiti della versione di oggi (letti nel codice)
- `Store.kt` tiene tutto in un file JSON in memoria: con migliaia di foto non regge.
- `Analisi.kt`: nitidezza su tutta la foto e non sugli occhi; ML Kit in modo veloce con volto minimo 8%: nelle foto di gruppo ne perde.
- "Occhi chiusi" è sempre un difetto: sbaglia sui baci, sulle risate e sulle preghiere.
- Doppioni con dHash da 64 bit confrontati tutti con tutti.
- Niente RAW gestiti apposta, niente XMP, niente ripresa se si interrompe.

## Come deve funzionare
1. **Mai copiare i 500 GB.** Si collega l'SSD o il lettore di schede al telefono (USB-C) e si sceglie la cartella (`ACTION_OPEN_DOCUMENT_TREE`). Elenco con `DocumentsContract` diretto, non `DocumentFile` (lento).
2. **Dai RAW si legge solo l'anteprima JPEG interna** (CR2, CR3, NEF, ARW, RAF, DNG, ORF, RW2): lettore nostro in Kotlin che va al punto giusto del file, senza leggerlo tutto. Se manca: LibRaw o "da vedere a mano". Coppie RAW+JPEG = una foto sola.
3. **Database Room**, una riga per foto, scritto a blocchi. Servizio in primo piano con notifica, pausa, ripresa da dove era, rallenta se il telefono scalda o la batteria è bassa.
4. **Primo giro veloce, tutto sul telefono:** esposizione, mosso o fuori fuoco, orario, raffiche (tempo + somiglianza).
5. **Secondo giro attento, sui volti:** MediaPipe Face Landmarker (occhi, sorriso) sui ritagli ad alta risoluzione; nitidezza misurata sugli OCCHI; ogni persona con il suo giudizio (foto di gruppo: "6 su 7 a posto"). Bacio, risata, preghiera: occhi chiusi NON è un difetto.
6. **La migliore di ogni raffica**, col motivo scritto. Le altre restano vicine, si cambia con un tocco.
7. **AI online solo sulle dubbie** e solo col sì di chi usa l'app (foto di invitati e bambini): particolari come persone tagliate, estranei, oggetti che spuntano dalla testa, macchie. Chiavi con le riserve.
8. **Mai cancellare gli originali.** Tre gruppi: Tieni, Da vedere, Scarta. Si esporta con stelle e colori in XMP accanto al RAW, elenco CSV, oppure cartella con le sole scelte. Cancellare solo a mano, con conferma.
9. **Migliora:** luce, bianco, orizzonte, rumore, su una copia JPEG. Il volto non si rifà con l'AI.
10. **Schermo:** griglia veloce, confronto 2-4 foto con zoom sullo stesso volto, scorri per tenere o scartare, filtri, tappe della giornata (preparativi, cerimonia, ricevimento) dai buchi di orario.
11. **Impara:** le correzioni a mano spostano le soglie di quel fotografo.

## Licenze
Solo modelli liberi per uso commerciale. Attenzione: InsightFace e molti modelli di pyiqa sono solo per uso non commerciale. Idee da studiare, senza copiare: ncoevoet/facet (codice MIT).

## Prove prima di consegnarla
- 5.000 foto finte: memoria stabile, ripresa dopo la chiusura forzata, disco staccato a metà.
- Un RAW vero per ogni marca, tempo misurato sul Vivo con un SSD.
- 200 foto vere di un evento scelte prima da un fotografo: si contano gli sbagli. Il numero che conta: quante foto buone finiscono in Scarta.

## Ordine
A. cartella da USB, anteprime RAW, Room, ripresa. B. volti, raffiche, migliore. C. XMP e consegna. D. confronto e filtri. E. AI sulle dubbie, Migliora. F. unione col sito.
