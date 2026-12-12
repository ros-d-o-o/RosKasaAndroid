

ALTER TABLE AKCIJA ADD (OPIS VARCHAR2(240 Byte));
ALTER TABLE AKCIJA_TIP ADD (TISK VARCHAR2(40 Byte));

03.12.2020 : akcija_ strm : v tej tabeli SO podatki kje se lahko akcija koristi ! BacOffice UI za vnos strm (vsa,..multiselect, po firmi)

paketi : določi se šele v ceniku ?! dovolimo pakete v kuponih ?  potem bo enak kupon večkrat na vrstici ==> problemi s storno etc. split ipd..
storno : ??

racglava.akcija_id : ? tako vemo da moramo stornirat kupone ... izpišemo na računu..statistika ... da ne iščemo preko kuponov ... še kaj ?
racglava.tip_akcije : omogoča kontrole; statistiko
racglava.kupon_id (za TIP_AKCIJE=1,2,4): na 1 računu je lahko samo 1 kupon ! deluje razen teoretično za popust kupon, kjer bi lahko vnovčili več zneskovnih kuponov
racplaci.kupon_id za TIP_AKCIJE=3 (POPUST KUPON) je vsako plačilo kupon ==> kako na sobo !
??? racpozic.kupon_id : za tip_akcije 1,4
??? kam zapisat kupon ??? : za tip_akcije = 3

Lojalnost tip_akcije=2 : kam vpišemo kupon_id ? v vse pozicije ki so nivo 1,2,3,4 ? s tem dobimo več zapisov ==> problemi s storno etc. split ipd..

tip_akcije=3 popust na pozicije (ala popust 99 - sorazmerno na vse pozicije, vendar ne kot plačilo)

forma kuponi pri plačilo za tip_akcije =2,3, kje pa za tip_akcije 1,4 : ? ne moremo brez pozicij v plačilo ? marker ?
forma kuponi : vo = 1 (1,4) kreira racglava, racpozic, racplaci,marker,..vse
forma kuponi : vo = 2 (2,3) edit racpozic, opcijsko racplaci, NO EDIT after 
dmGisOrder.PopustNaRacun(const PracunId: integer; Pprocent,Pznesek: Currency):Currency;

akcija_avtomat : ? 
- da ne bi pri vsakem nivo4 iskali akcije - neko polje/flag na nivo4 da je akcija aktivna ? 
- request preveri akcijo za račun ki se izvede po tiskanju in po potrebiu natisne kupon 
- storno računa, ki je izdal kupon ? kje/kako 

Odprto 24.11.2020 : kako kontrolirti koliko jih je možno izbrat ? 1 ali več ... skupine za izbor ?


Kontrole : 
multiizbor : ali je vedno samo 1 v izboru (prejšni izbor se sam  pobriše? ali ga mora kelenr pobrisat ?)
edit ni možen ko je akcija
split ni možen
paket ni možen
več kot 1 kupon ni možen
sprememba količine ni možna za tip_akcije 1,4
novi račun na podlagi storno ni možen 

Hotel kredit : 
1. če je že hotel kredit ==> popust99 ni možen
2. če je samo popust99 ==> hotel kredit je možen
kasamobile source : // 17.12.2020 za kupone ni dobro ==> preveriti je potrebno ali so na računu samo plačila 99 = popust ==> potem je možno akcija kuponi
1. ==> popust znesek/procent knjižimo večkrat ? če je že popust 99 na računu je sedaj kontrola da ne gre ==> override preko knjiženja akcijakupon (da se ne proži kontrola)
2. preveri brisanje takšnih popustov 
preveri ali deluje pravilno seštevanje popustov : Function TdmGisOrder.PopustNaRacun(const PracunId: integer; Pprocent,Pznesek: Currency):Currency;
17.12.2020 ko dodajamo popust99 se vedno računa procent od polnega zneska računa in ne od razlike !! če so kuponi po 2 eur je to x% je to pravilno ?! nisem ziher :-(

CREATE TABLE AKCIJA	
(
AKCIJA_ID NUMBER(9,0) NOT NULL, --	Unique ID akcije
NAZIV VARCHAR2(50),--	Naziv akcije
TIP_AKCIJE	NUMBER(9,0), 
--1 – generira in natisne se račun
--4 – prikaže se izbira artikla iz nabora AKCIJA_ARTIKLI, po izbir se natisne račun z plačilom iz AKCIJA.PLACILO_ID
--2 – lojalnost opcija - poiščemo in knjižimo popust preko AKCIJA_ARTIKLI (nivo1-4)
--3 – popust kupon na račun damo popust99 ne glede na vsebino (seveda pogoj da že ni popusta)
--5 - avtomat
DATUM_OD DATE, -- Če je vnesen se datum prepiše na veljavnost kupona
DATUM_DO DATE, --	Če je vnesen se datum prepiše na veljavnost kupona
AVTOMAT_ODKDAJ	NUMBER(9,0) DEFAULT 1, --V začetna veljavnost kupona se vpiše SYSDATE+AVTOMAT_ODKDAJ (akcija_avtomat)
AVTOMAT_STDNI NUMBER(9,0) DEFAULT 1, --	V končno veljavnost kupona se vpiše SYSDATE+AKCIJA.AVTOMAT_ODKDAJ+AKCIJA.AVTOMAT_STDNI  (akcija_avtomat)
PLACILO_ID	NUMBER(9,0), --V primeru ko je TIP_AKCIJE=1,4
PARTNER_ID_ZAPLACILO NUMBER, --	šIfra na koga gre reprezentanca za TIP_AKCIJE=1,4
MIN_VREDNOST_RACUNA	NUMBER(14,2), --Minimalna vrednost računa, da se upošteva akcija
POPUST_ZNESEK NUMBER(14,2), --	V primeru ko je TIP_AKCIJE=3
POPUST_PROC	 NUMBER(14,2) --V primeru ko je TIP_AKCIJE=3
);
-- ST_POTRDITEV za TIP_AKCIJE=4 za kontrolo koliko artiklo moramo potrditi (1 ali 2...)

CREATE UNIQUE INDEX PK_AKCIJA ON AKCIJA
(AKCIJA_ID);

ALTER TABLE AKCIJA ADD (
  CONSTRAINT PK_AKCIJA
  PRIMARY KEY
  (AKCIJA_ID)
  USING INDEX PK_AKCIJA
  ENABLE VALIDATE); 

ALTER TABLE NACPLAC
  ADD CONSTRAINT PK_NACPLAC_01
  PRIMARY KEY (PLACILO_ID);
  
  
ALTER TABLE AKCIJA ADD (
  CONSTRAINT PKC_AKCIJA_1 
  FOREIGN KEY (PLACILO_ID) 
  REFERENCES NACPLAC (PLACILO_ID)
  --ON DELETE CASCADE
  ENABLE VALIDATE
);

CREATE SEQUENCE AKCIJA_ID
  START WITH 1
  MAXVALUE 999999999999999999999999999
  MINVALUE 1
  NOCYCLE
  NOCACHE
  ORDER;


CREATE SEQUENCE AKCIJA_ARTIKLI_AI
  START WITH 1
  MAXVALUE 999999999999999999999999999
  MINVALUE 1
  NOCYCLE
  NOCACHE
  ORDER;
  
CREATE TABLE AKCIJA_ARTIKLI	-- TUKAJ SO PE PROBLEMI !! KAJ ČE IMA NE ZAPIS NIVO2_ID IN NIVO4_ID =? PREPREČIT PRI VNOSU ?
(
AKCIJA_ARTIKLI_AI NUMBER(9,0) NOT NULL, -- Unique ID ZA TABELO
AKCIJA_ID NUMBER(9,0) NOT NULL,	--  ID akcije
NIVO1_ID NUMBER(9,0) ,	
NIVO2_ID NUMBER(9,0) ,	
NIVO3_ID NUMBER(9,0) ,	
NIVO4_ID NUMBER(9,0) ,	
IZBIRA NUMBER(9,0) DEFAULT 0,	-- tip_akcije=4 ali se lahko izbira izu seznama 
ENOTA_PRODAJE NUMBER(9,3) DEFAULT 1,	
KOLICINA NUMBER(14,2),
CENA NUMBER(14,2),
POPUST_PROC	NUMBER(14,2)
);

  
CREATE UNIQUE INDEX PK_AKCIJA_ARTIKLI ON AKCIJA_ARTIKLI
(AKCIJA_ARTIKLI_AI);

CREATE UNIQUE INDEX IN01_AKCIJA_ARTIKLI ON AKCIJA_ARTIKLI
(AKCIJA_ID, NIVO1_ID, NIVO2_ID, NIVO3_ID, NIVO4_ID)

ALTER TABLE AKCIJA_ARTIKLI ADD (
  CONSTRAINT PK_AKCIJA__ARTIKLI
  PRIMARY KEY
  (AKCIJA_ARTIKLI_AI)
  USING INDEX PK_AKCIJA_ARTIKLI
  ENABLE VALIDATE);
  
ALTER TABLE NIVO1 
  ADD CONSTRAINT PK_NIVO_01
  PRIMARY KEY (NIVO1_ID);

ALTER TABLE NIVO2 
  ADD CONSTRAINT PK_NIVO_02
  PRIMARY KEY (NIVO2_ID);

ALTER TABLE NIVO3 
  ADD CONSTRAINT PK_NIVO_03
  PRIMARY KEY (NIVO3_ID);

ALTER TABLE NIVO4 
  ADD CONSTRAINT PK_NIVO_04
  PRIMARY KEY (NIVO4_ID);
  
  
ALTER TABLE AKCIJA_ARTIKLI ADD (
  CONSTRAINT PKC_AKCIJA_ARTIKLI_1 
  FOREIGN KEY (NIVO4_ID) 
  REFERENCES NIVO4 (NIVO4_ID)
  --ON DELETE CASCADE
  ENABLE VALIDATE
);  

ALTER TABLE AKCIJA_ARTIKLI ADD (
  CONSTRAINT PKC_AKCIJA_ARTIKLI_2 
  FOREIGN KEY (NIVO3_ID) 
  REFERENCES NIVO3 (NIVO3_ID)
  --ON DELETE CASCADE
  ENABLE VALIDATE
);

ALTER TABLE AKCIJA_ARTIKLI ADD (
  CONSTRAINT PKC_AKCIJA_ARTIKLI_3 
  FOREIGN KEY (NIVO2_ID) 
  REFERENCES NIVO2 (NIVO2_ID)
  --ON DELETE CASCADE
  ENABLE VALIDATE
);

ALTER TABLE AKCIJA_ARTIKLI ADD (
  CONSTRAINT PKC_AKCIJA_ARTIKLI_4
  FOREIGN KEY (NIVO1_ID) 
  REFERENCES NIVO1 (NIVO1_ID)
  --ON DELETE CASCADE
  ENABLE VALIDATE
);


 
CREATE TABLE AKCIJA_STRM
(
AKCIJA_ID NUMBER(9,0) NOT NULL, 
STR_MESTO_ID NUMBER(9,0) NOT NULL
);

CREATE UNIQUE INDEX PK_AKCIJA_STRM ON AKCIJA_STRM
(AKCIJA_ID,STR_MESTO_ID);

ALTER TABLE AKCIJA_STRM ADD (
  CONSTRAINT PK_AKCIJA__STRM
  PRIMARY KEY
  (AKCIJA_ID,STR_MESTO_ID)
  USING INDEX PK_AKCIJA_STRM
  ENABLE VALIDATE);
  
 
  
CREATE TABLE AKCIJA_KUPONI
(
KUPON_ID VARCHAR2(15) NOT NULL,
AKCIJA_ID NUMBER(9,0) NOT NULL, 
RACUN_ID NUMBER(9,0),
PRIJAVA_ID NUMBER(9,0),
SKUPINA_ID NUMBER(9,0),
DATUM_OD DATE, -- Če je vnesen V akciji se datum prepiše na veljavnost kupona
DATUM_DO DATE, --	Če je vnesen v akciji se datum prepiše na veljavnost kupona
STATUS NUMBER(9,0),
DATUM DATE, --	za HIS editiranje in kontrolo
);

CREATE UNIQUE INDEX PK_AKCIJA_KUPONI ON AKCIJA_KUPONI
(KUPON_ID);

ALTER TABLE AKCIJA_KUPONI ADD (
  CONSTRAINT PK_AKCIJA_KUPONI
  PRIMARY KEY
  (KUPON_ID)
  USING INDEX PK_AKCIJA_KUPONI
  ENABLE VALIDATE);
  
  
 
  
CREATE TABLE AKCIJA_AVTOMAT
(
AKCIJA_ID NUMBER(9,0) NOT NULL, 
NIVO4_ID NUMBER(9,0) NOT NULL,
STR_MESTO_ID NUMBER(9,0) NOT NULL 
);

CREATE UNIQUE INDEX PK_AKCIJA_AVTOMAT ON AKCIJA_AVTOMAT
(AKCIJA_ID,NIVO4_ID,STR_MESTO_ID);

ALTER TABLE AKCIJA_AVTOMAT ADD (
  CONSTRAINT PK_AKCIJA__AVTOMAT
  PRIMARY KEY
  (AKCIJA_ID,NIVO4_ID,STR_MESTO_ID)
  USING INDEX PK_AKCIJA_AVTOMAT
  ENABLE VALIDATE);
  
  
 
CREATE TABLE AKCIJA_TIP
(
TIP_AKCIJE NUMBER(9,0) NOT NULL, 
NAZIV VARCHAR2(40) NOT NULL
);

CREATE UNIQUE INDEX PK_AKCIJA_TIP ON AKCIJA_TIP
(TIP_AKCIJE);

ALTER TABLE AKCIJA_TIP ADD (
  CONSTRAINT PK_AKCIJA_TIP
  PRIMARY KEY
  (TIP_AKCIJE)
  USING INDEX PK_AKCIJA_TIP
  ENABLE VALIDATE);

INSERT INTO AKCIJA_TIP ( TIP_AKCIJE, NAZIV) VALUES ( 1, 'KASA KREIRANJE RAČUNA' );
INSERT INTO AKCIJA_TIP ( TIP_AKCIJE, NAZIV) VALUES ( 2, 'LOJALNOST POPUST' );
INSERT INTO AKCIJA_TIP ( TIP_AKCIJE, NAZIV) VALUES ( 3, 'POPUST KUPON' );
INSERT INTO AKCIJA_TIP ( TIP_AKCIJE, NAZIV) VALUES ( 4, 'KASA SEZNAM NIVO4 ZA IZBOR' );


ALTER TABLE RACGLAVA ADD (AKCIJA_ID NUMBER(9,0));
ALTER TABLE RACGLAVA ADD (TIP_AKCIJE NUMBER(9,0));
ALTER TABLE RACGLAVA ADD (KUPON_ID VARCHAR2(15));


UPDATE AKCIJA_KUPONI SET STATUS=NULL WHERE KUPON_ID=:PKUPONID
UPDATE RACGLAVA SET AKCIJA_ID=NULL, KUPON_ID=NULL, TIP_AKCIJE=NULL 
UPDATE RACPLACI SET KUPON_ID=NULl WHERE RACUN_ID=:PRACUNID AND KUPON_ID IS NOT NULL

315100008


POPUST LOJALNOST 

update RACPOZIC
set
  RACPOZIC.LOJALNOST_POPUST = 
    (
      select 
        coalesce(AN4.POPUST_PROC, AN3.POPUST_PROC, AN2.POPUST_PROC, AN1.POPUST_PROC, 0) as POPUST_PROC 
      from NIVO4 N4 
        left outer join AKCIJA_ARTIKLI AN4 on N4.NIVO4_ID = AN4.NIVO4_ID and AN4.AKCIJA_ID = :AKCIJAID
        left outer join AKCIJA_ARTIKLI AN3 on N4.NIVO3_ID = AN3.NIVO3_ID and AN3.AKCIJA_ID = :AKCIJAID
        left outer join AKCIJA_ARTIKLI AN2 on N4.NIVO2_ID = AN2.NIVO2_ID and AN2.AKCIJA_ID = :AKCIJAID
        left outer join AKCIJA_ARTIKLI AN1 on N4.NIVO1_ID = AN1.NIVO1_ID and AN1.AKCIJA_ID = :AKCIJAID
      where N4.NIVO4_ID = RACPOZIC.NIVO4_ID 
    )
where RACPOZIC.RACUN_ID = :RACUN_ID
  and not exists (select null from RACPOZIC where RACUN_ID = :RACUN_ID and (coalesce(LOJALNOST_POPUST, 0) != 0 or coalesce(ZNESEK_LOJALNOST, 0) != 0))
  and not exists (select null from RACGLAVA where RACUN_ID = :RACUN_ID and coalesce(LOJALNOST_ID, 0) != 0)
  and exists (select null from VERZIJA_RACGLAVA where RACUN_ID = :RACUN_ID and VERZIJA = :VERZIJA)


AKCIJA_AVTOMAT:
pravilo 1 : Na katerokoli AKCIJO lahko obesimo AKCIJA_AVTOMAT ki povzroči od prodaji nekega nivo4_id kupine za to akcijo ! 
pod pogojem da na tem računu NI uporabljena druga akcija.
Odprto  : 
Kaj pa če je će popust na računu ==> se kvalificira za kreiranje kupona ?
Kaj vse so omejitve da NE pride do kreiranja kupona ? dobavnica ipd...

pravilo 2 : račun, ki je kreiral kupone dobi v glavi RAGLAVA.TIP_AKCIJE=99 

pravilo 3 : NIVO4_ID ne more biti v več veljavnih akcijah hkrati !!! KONTROLA ! 



TRIGER : RACGLAVA.STATUS=2 ==> kreira se zapisi v AKCIJA_KUPONI za RACPOZIC.NIVO4_ID IN AKCIJA_AVTOMAT WHERE TOCILNICA_ID=RACPOZIC.TOCILNICA_ID AND NIVO4_ID=AKCIJA_AVTOMAT
KORAK 1: PREVERI ALI OBSTAJA VELJAVNA AKCIJA ZA RACPOZIC.NIVO4_ID -JE in aktiven račun/parameter
KORAK 2: KREIRAJ KUPONE ZA NIVO4_ID IN KOLIČINO (INSERT INTO AKCIJA_KUPONI ... glej spodaj)
 in ZAPIŠI PODATKE O AKCIJA_ID, TIP_AKCIJE v RACGLAVA 
KORAK 3: VRNI LISTO KUPONOV ZA aktiven račun/parameter (SELECT KUPON_ID FROM AKCIJA_KUPONI WHERE RACUN_ID=:PRACUNID)




AD1)
SELECT
  KUPONKODA() as KUPON_ID,
  AA.AKCIJA_ID,
  :RACUN_ID as RACUN_ID,
  trunc(sysdate) + a.avtomat_odkdaj as DATUM_OD,
  trunc(sysdate) + a.avtomat_odkdaj + a.avtomat_stdni as DATUM_DO
FROM RACGLAVA RG 
JOIN RACPOZIC RP
  ON RG.RACUN_ID = RP.RACUN_ID
JOIN AKCIJA_AVTOMAT AA
  ON RP.NIVO4_ID = AA.NIVO4_ID 
  AND RP.TOCILNICA_ID = AA.STR_MESTO_ID 
JOIN AKCIJA A
  ON AA.AKCIJA_ID = A.AKCIJA_ID 
  AND RP.DATUM BETWEEN A.DATUM_OD AND A.DATUM_DO
JOIN ENUM E 
  ON E.I < RP.KOLICINA
WHERE RG.RACUN_ID = :RACUN_ID 
  AND RG.AKCIJA_ID IS NULL
  
-- AND pogoji ni popusta ni akcija etc.

AD2)
INSERT INTO AKCIJA_KUPONI (
   KUPON_ID, AKCIJA_ID, RACUN_ID, 
   PRIJAVA_ID, SKUPINA_ID, DATUM_OD, 
   DATUM_DO, STATUS) 
VALUES ( /* bazna funkcija KUPONKODA vrne unikatno šifro */,
/* AKCIJA.AKCIJA_ID */, --iz SELECTA zgoraj
/* RACGLAVA.RACUN_ID */,
/* NULL */,
/* NULL */,
/* DATUM_OD = SYSDATE+AKCIJA.AVTOMAT_ODKDAJ */,
/* DATUM_DO = SYSDATE+AKCIJA.AVTOMAT_ODKDAJ+AKCIJA.AVTOMAT_STDNI */, 
/* NULL */ ) 



AD3)
SELECT AK.KUPON_ID, AT.NAZIV AS AKCIJATIP, A.NAZIV,AK.DATUM_OD, AK.DATUM_DO FROM AKCIJA_KUPONI AK
LEFT OUTER JOIN AKCIJA A ON A.AKCIJA_ID=AK.AKCIJA_ID 
LEFT OUTER JOIN AKCIJA_TIP AT ON AT.TIP_AKCIJE=A.TIP_AKCIJE 
WHERE AK.RACUN_ID=:PRACUNID 


Metode za storno AKCIJA_AVTOMAT: 
1. v racglava si je potrebno nekaj zapisat !!! npr tip_akcije=5 ali pa tip_akcije=99 da imamo rezervo 
2. pri storno pogledamo če imamo tip_akcije =5 in nato akcijaGet za RACUN_ID 
3. nato koristimo vse te kupone


StornoAKcijaKupon2021AA
če dobim listo kuponov za račun ==> lahko koristim in s tem storniram vse kupone na računu  (racglava.akcija_id>0 and racglava.tip_akcije=5 )



Print podatki: 
tip akcije : da kelner ve kaj naj sproži na blagajni (tip 1,3 ali 2 lojalnost ali 3 popust)
opcija : naziv akcije
datum veljavnosi od..do
kupon id : velik bold



Zavod RS za zaposlovanje
Rožna dolina, cesta IX/6
1000 LJUBLJANA
T: 01 479 09 00
F: 01 479 02 62
www.ess.gov.si
