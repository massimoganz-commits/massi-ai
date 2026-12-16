import json
CAT={'P':'Primi','Z':'Zuppe','S':'Secondi','U':'Uova','C':'Contorni','B':'Pizze e pane','D':'Dolci'}
FILE={'europa':'Europa','africa':'Africa','asia':'Asia','americhe':'Americhe'}
OCEANIA={'Australia','Nuova Zelanda','Figi','Samoa','Tonga','Vanuatu','Isole Salomone','Kiribati','Isole Marshall','Micronesia','Palau','Nauru','Tuvalu','Papua Nuova Guinea'}
MO={'Iran','Iraq','Siria','Libano','Giordania','Palestina','Israele','Arabia Saudita','Yemen','Oman','Emirati Arabi Uniti','Qatar','Bahrein','Kuwait','Medio Oriente'}
d=json.load(open('mondo/ricette-originale-backup.json'))
CONT_OLD={'Francia':'Europa','Spagna':'Europa','Grecia':'Europa','Ungheria':'Europa','Svizzera':'Europa','India':'Asia','Cina':'Asia','Giappone':'Asia','Corea':'Asia','Vietnam':'Asia','Thailandia':'Asia','Marocco':'Africa','Nord Africa':'Africa','Messico':'Americhe','Stati Uniti':'Americhe','Medio Oriente':'Medio Oriente'}
for r in d:
    if r['estero']:
        r['cont']=CONT_OLD[r['cucina']]
        if r['cucina']=='Corea': r['cucina']='Corea del Sud'
nid=1000; ord_paesi=[]
for f,cont in FILE.items():
    for l in open(f'mondo/{f}.txt',encoding='utf-8'):
        l=l.rstrip('\n')
        if not l.strip() or l.startswith('#'): continue
        paese,nome,c,mi,co,ing,passi,var=l.split('|')
        ct = 'Oceania' if paese in OCEANIA else ('Medio Oriente' if paese in MO else cont)
        d.append(dict(id=nid,nome=nome,cat=CAT[c],cucina=paese,min=int(mi),costo=int(co),porz=4,
            ing=[x.strip() for x in ing.split(';') if x.strip()],passi=[x.strip() for x in passi.split(';') if x.strip()],
            estero=True,cont=ct,var=[x.strip() for x in var.split(';') if x.strip()]))
        nid+=1
        if paese not in ord_paesi: ord_paesi.append(paese)
json.dump(d,open('app/src/main/assets/ricette.json','w',encoding='utf-8'),ensure_ascii=False,separators=(',',':'))
est=[r for r in d if r['estero']]
import collections
print(len(d),'ricette;',len(est),'estere;',len({r['cucina'] for r in est}),'paesi')
print(collections.Counter(r['cont'] for r in est))
