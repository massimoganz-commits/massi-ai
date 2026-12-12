// Banca dati additivi di Etichetta Chiara.
// Livello: "alto" | "moderato" | "basso". Valutazione prudenziale basata su fonti ufficiali
// (EFSA, IARC, Regolamento CE 1333/2008). Non è un parere medico.
const NOTE = {
  azo: "Colorante azoico: nell'UE l'etichetta deve riportare \"può influire negativamente sull'attività e l'attenzione dei bambini\" (Reg. CE 1333/2008).",
  nitriti: "Può formare nitrosammine, sostanze potenzialmente cancerogene (parere EFSA 2023). Usato soprattutto in salumi e carni lavorate.",
  benzoati: "Insieme alla vitamina C (E300) può formare piccole quantità di benzene. Può dare reazioni in persone sensibili.",
  solfiti: "Allergene: va dichiarato in etichetta sopra 10 mg/kg. Può dare reazioni in persone sensibili, soprattutto asmatiche.",
  fosfati: "L'EFSA (2019) ha fissato una dose giornaliera di sicurezza: chi mangia molti cibi industriali può superarla.",
  caramello: "Può contenere 4-MEI, sostanza classificata \"possibile cancerogeno\" (gruppo 2B) dalla IARC.",
  microbiota: "Studi sugli animali indicano possibili effetti sulla flora intestinale. Ammesso nell'UE.",
  glutammati: "L'EFSA (2017) ha fissato una dose giornaliera di 30 mg/kg di peso; a dosi alte può dare mal di testa in persone sensibili.",
  sintesi: "Antiossidante di sintesi con dose giornaliera massima fissata dall'EFSA.",
  insetto: "Di origine animale: ricavato da insetti."
};
const A = {
  e100:["Curcumina","basso"], e101:["Riboflavina","basso"],
  e102:["Tartrazina","moderato",NOTE.azo], e104:["Giallo di chinolina","moderato",NOTE.azo],
  e110:["Giallo tramonto FCF","moderato",NOTE.azo],
  e120:["Cocciniglia, acido carminico (carminio)","basso","Colorante rosso ricavato dall'insetto cocciniglia. Può dare allergie in persone sensibili."],
  e122:["Azorubina","moderato",NOTE.azo], e123:["Amaranto","moderato","Ammesso nell'UE solo in pochi prodotti (aperitivi, uova di pesce)."],
  e124:["Ponceau 4R","moderato",NOTE.azo], e127:["Eritrosina","moderato","Nell'UE ammessa solo nelle ciliegie candite e da cocktail."],
  e129:["Rosso allura AC","moderato",NOTE.azo], e131:["Blu patent V","basso"], e132:["Indigotina","basso"],
  e133:["Blu brillante FCF","basso"], e140:["Clorofille","basso"], e141:["Complessi rameici delle clorofille","basso"],
  e150a:["Caramello semplice","basso"], e150b:["Caramello solfito caustico","basso"],
  e150c:["Caramello ammoniacale","moderato",NOTE.caramello], e150d:["Caramello solfito-ammoniacale","moderato",NOTE.caramello],
  e151:["Nero brillante BN","basso"], e153:["Carbone vegetale","basso"], e160a:["Caroteni","basso"], e160b:["Annatto","basso"],
  e160c:["Estratto di paprika","basso"], e160d:["Licopene","basso"], e161b:["Luteina","basso"], e162:["Rosso di barbabietola","basso"],
  e163:["Antociani","basso"], e170:["Carbonato di calcio","basso"],
  e171:["Biossido di titanio","alto","Vietato come additivo alimentare nell'UE dal 2022: l'EFSA non lo considera più sicuro (non si può escludere che danneggi il DNA)."],
  e172:["Ossidi di ferro","basso"],
  e200:["Acido sorbico","basso"], e202:["Sorbato di potassio","basso"], e203:["Sorbato di calcio","basso"],
  e210:["Acido benzoico","moderato",NOTE.benzoati], e211:["Benzoato di sodio","moderato",NOTE.benzoati],
  e212:["Benzoato di potassio","moderato",NOTE.benzoati], e213:["Benzoato di calcio","moderato",NOTE.benzoati],
  e214:["p-idrossibenzoato di etile","moderato","Parabene: ammesso nell'UE con limiti."],
  e220:["Anidride solforosa","moderato",NOTE.solfiti], e221:["Solfito di sodio","moderato",NOTE.solfiti],
  e222:["Bisolfito di sodio","moderato",NOTE.solfiti], e223:["Metabisolfito di sodio","moderato",NOTE.solfiti],
  e224:["Metabisolfito di potassio","moderato",NOTE.solfiti], e226:["Solfito di calcio","moderato",NOTE.solfiti],
  e227:["Bisolfito di calcio","moderato",NOTE.solfiti], e228:["Bisolfito di potassio","moderato",NOTE.solfiti],
  e234:["Nisina","basso"], e235:["Natamicina","basso"],
  e239:["Esametilentetrammina","moderato","Ammessa nell'UE solo nel provolone; rilascia formaldeide."],
  e242:["Dimetildicarbonato","basso"],
  e249:["Nitrito di potassio","alto",NOTE.nitriti], e250:["Nitrito di sodio","alto",NOTE.nitriti],
  e251:["Nitrato di sodio","alto",NOTE.nitriti], e252:["Nitrato di potassio","alto",NOTE.nitriti],
  e260:["Acido acetico","basso"], e261:["Acetato di potassio","basso"], e262:["Acetati di sodio","basso"],
  e263:["Acetato di calcio","basso"], e270:["Acido lattico","basso"], e280:["Acido propionico","basso"],
  e281:["Propionato di sodio","basso"], e282:["Propionato di calcio","basso"], e283:["Propionato di potassio","basso"],
  e290:["Anidride carbonica","basso"], e296:["Acido malico","basso"], e297:["Acido fumarico","basso"],
  e300:["Acido ascorbico (vitamina C)","basso"], e301:["Ascorbato di sodio","basso"], e302:["Ascorbato di calcio","basso"],
  e304:["Palmitato di ascorbile","basso"], e306:["Tocoferoli (vitamina E)","basso"], e307:["Alfa-tocoferolo","basso"],
  e308:["Gamma-tocoferolo","basso"], e309:["Delta-tocoferolo","basso"],
  e310:["Gallato di propile","moderato",NOTE.sintesi], e315:["Acido eritorbico","basso"], e316:["Eritorbato di sodio","basso"],
  e319:["TBHQ (butilidrochinone terziario)","moderato",NOTE.sintesi],
  e320:["BHA (butilidrossianisolo)","alto","Classificato \"possibile cancerogeno per l'uomo\" (gruppo 2B) dalla IARC."],
  e321:["BHT (butilidrossitoluene)","moderato",NOTE.sintesi],
  e322:["Lecitine","basso"], e325:["Lattato di sodio","basso"], e326:["Lattato di potassio","basso"], e327:["Lattato di calcio","basso"],
  e330:["Acido citrico","basso"], e331:["Citrati di sodio","basso"], e332:["Citrati di potassio","basso"], e333:["Citrati di calcio","basso"],
  e334:["Acido tartarico","basso"], e335:["Tartrati di sodio","basso"], e336:["Tartrati di potassio","basso"],
  e338:["Acido fosforico","moderato",NOTE.fosfati], e339:["Fosfati di sodio","moderato",NOTE.fosfati],
  e340:["Fosfati di potassio","moderato",NOTE.fosfati], e341:["Fosfati di calcio","moderato",NOTE.fosfati],
  e343:["Fosfati di magnesio","moderato",NOTE.fosfati],
  e385:["EDTA di calcio disodico","moderato","Sostanza di sintesi che lega i metalli; ammessa con limiti."],
  e392:["Estratto di rosmarino","basso"],
  e400:["Acido alginico","basso"], e401:["Alginato di sodio","basso"], e402:["Alginato di potassio","basso"],
  e404:["Alginato di calcio","basso"], e405:["Alginato di propan-1,2-diolo","basso"], e406:["Agar-agar","basso"],
  e407:["Carragenina","moderato","Alcuni studi sugli animali indicano effetti infiammatori sull'intestino; l'EFSA (2018) ha chiesto altri dati."],
  e407a:["Alghe Eucheuma trasformate","moderato","Contiene carragenina: alcuni studi sugli animali indicano effetti infiammatori sull'intestino."],
  e410:["Farina di semi di carrube","basso"], e412:["Gomma di guar","basso"], e413:["Gomma adragante","basso"],
  e414:["Gomma arabica","basso"], e415:["Gomma di xantano","basso"], e417:["Gomma di tara","basso"], e418:["Gomma di gellano","basso"],
  e420:["Sorbitolo","basso","In grandi quantità può avere effetto lassativo."], e421:["Mannitolo","basso","In grandi quantità può avere effetto lassativo."],
  e422:["Glicerolo","basso"], e425:["Konjac","basso"],
  e432:["Polisorbato 20","moderato",NOTE.microbiota], e433:["Polisorbato 80","moderato",NOTE.microbiota],
  e434:["Polisorbato 40","moderato",NOTE.microbiota], e435:["Polisorbato 60","moderato",NOTE.microbiota], e436:["Polisorbato 65","moderato",NOTE.microbiota],
  e440:["Pectine","basso"], e442:["Fosfatidi d'ammonio","basso"],
  e450:["Difosfati","moderato",NOTE.fosfati], e451:["Trifosfati","moderato",NOTE.fosfati], e452:["Polifosfati","moderato",NOTE.fosfati],
  e460:["Cellulosa","basso"], e461:["Metilcellulosa","basso"], e463:["Idrossipropilcellulosa","basso"], e464:["Idrossipropilmetilcellulosa","basso"],
  e466:["Carbossimetilcellulosa","moderato",NOTE.microbiota],
  e470a:["Sali di sodio, potassio e calcio degli acidi grassi","basso"], e470b:["Sali di magnesio degli acidi grassi","basso"],
  e471:["Mono- e digliceridi degli acidi grassi","basso"], e472a:["Esteri acetici dei mono- e digliceridi","basso"],
  e472b:["Esteri lattici dei mono- e digliceridi","basso"], e472c:["Esteri citrici dei mono- e digliceridi","basso"],
  e472e:["Esteri diacetiltartarici dei mono- e digliceridi","basso"], e475:["Esteri poliglicerici degli acidi grassi","basso"],
  e476:["Poliricinoleato di poliglicerolo","basso"], e481:["Stearoil-2-lattilato di sodio","basso"], e482:["Stearoil-2-lattilato di calcio","basso"],
  e491:["Monostearato di sorbitano","basso"], e492:["Tristearato di sorbitano","basso"],
  e500:["Carbonati di sodio (bicarbonato)","basso"], e501:["Carbonati di potassio","basso"], e503:["Carbonati d'ammonio","basso"],
  e504:["Carbonati di magnesio","basso"], e507:["Acido cloridrico","basso"], e508:["Cloruro di potassio","basso"], e509:["Cloruro di calcio","basso"],
  e511:["Cloruro di magnesio","basso"], e516:["Solfato di calcio","basso"], e524:["Idrossido di sodio","basso"],
  e551:["Biossido di silicio","basso"], e570:["Acidi grassi","basso"], e575:["Glucono-delta-lattone","basso"],
  e620:["Acido glutammico","moderato",NOTE.glutammati], e621:["Glutammato monosodico","moderato",NOTE.glutammati],
  e622:["Glutammato monopotassico","moderato",NOTE.glutammati], e623:["Diglutammato di calcio","moderato",NOTE.glutammati],
  e624:["Glutammato monoammonico","moderato",NOTE.glutammati], e625:["Diglutammato di magnesio","moderato",NOTE.glutammati],
  e627:["Guanilato disodico","basso"], e631:["Inosinato disodico","basso"], e635:["5'-ribonucleotidi di sodio","basso"],
  e901:["Cera d'api","basso"], e903:["Cera carnauba","basso"],
  e904:["Gommalacca","basso","Resina ricavata da un insetto (cocciniglia della lacca), usata per lucidare confetti e frutta."],
  e920:["L-cisteina","basso"], e941:["Azoto","basso"], e942:["Protossido di azoto","basso"], e948:["Ossigeno","basso"],
  e950:["Acesulfame K","basso"],
  e951:["Aspartame","moderato","Classificato \"possibile cancerogeno\" (gruppo 2B) dalla IARC nel 2023; la dose giornaliera accettabile resta 40 mg/kg di peso (EFSA, JECFA). Vietato a chi ha la fenilchetonuria."],
  e952:["Ciclammati","moderato","Vietato negli Stati Uniti dal 1969; ammesso nell'UE con limiti."],
  e954:["Saccarina","basso"], e955:["Sucralosio","basso"], e959:["Neoesperidina DC","basso"], e960:["Glicosidi steviolici (stevia)","basso"],
  e961:["Neotame","basso"], e962:["Sale di aspartame-acesulfame","moderato","Contiene aspartame (IARC gruppo 2B dal 2023)."],
  e965:["Maltitolo","basso","In grandi quantità può avere effetto lassativo."], e966:["Lattitolo","basso"], e967:["Xilitolo","basso"],
  e968:["Eritritolo","basso"], e1103:["Invertasi","basso"],
  e1404:["Amido ossidato","basso"], e1410:["Fosfato di monoamido","basso"], e1412:["Fosfato di diamido","basso"],
  e1414:["Fosfato di diamido acetilato","basso"], e1420:["Amido acetilato","basso"], e1422:["Adipato di diamido acetilato","basso"],
  e1440:["Amido idrossipropilato","basso"], e1442:["Fosfato di diamido idrossipropilato","basso"],
  e1450:["Ottenilsuccinato di amido sodico","basso"], e1505:["Citrato di trietile","basso"], e1520:["Glicole propilenico","basso"]
};
function categoriaAdditivo(n){
  if(n>=100&&n<200)return "Colorante";
  if(n>=200&&n<300)return "Conservante";
  if(n>=300&&n<400)return "Antiossidante / correttore di acidità";
  if(n>=400&&n<500)return "Addensante / emulsionante";
  if(n>=500&&n<600)return "Correttore di acidità / antiagglomerante";
  if(n>=600&&n<700)return "Esaltatore di sapidità";
  if(n>=900&&n<950)return "Agente di rivestimento / gas";
  if(n>=950&&n<1000)return "Edulcorante";
  if(n>=1000)return "Amido modificato / altro";
  return "Additivo";
}
function infoAdditivo(tag){
  const id=String(tag).replace(/^[a-z]{2}:/,'').toLowerCase();
  const m=id.match(/^e(\d{3,4})([a-z]*)/);
  if(!m)return null;
  const num=+m[1], base='e'+m[1];
  const d=A[base+m[2]]||A[base];
  return {codice:'E'+m[1]+m[2],numero:num,nome:d?d[0]:null,livello:d?d[1]:'nd',nota:d?d[2]||'':'',
    categoria:categoriaAdditivo(num),conservante:num>=200&&num<300,daInsetto:base==='e120'||base==='e904'};
}
