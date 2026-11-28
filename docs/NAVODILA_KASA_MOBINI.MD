# Navodila za MOBINI parametre blagajne (RosKasa / RosKasaMobile)

Kompletna, enovrstična navodila za vse **270 `MOBINI` parametrov** (združeno iz `C:\GeminiCli\Delphi\RosKasaMobile2027\globals.pas`, `Globals.java` v `RosKasa` Android in dopolnjenega/popravljenega dokumenta `Nastavitev_parametrov_kasa_2026_Verzija2.docx`).

## Kako delujejo MOBINI nastavitve (za administratorja)
- **3-stopenjsko branje (plastenje):** Blagajna ob zagonu zaporedno prebere **`MOBINI0`** (globalno za `MOBILE_ID = 0`) → **`MOBINI`** (prodajno mesto: `Mobile -> Prodajna mesta`) → **`MOBINI2`** (posamezna naprava: `Mobile -> Naprave`). Kasnejši sloj prepiše vrednost prejšnjega.
- **Parametri samo za posamezno napravo (`Mobile -> Naprave`):** Parametri, vezani na lokalno strojno opremo ali omrežni naslov (`ECRIP`, `ECRPORT`, `SIXTERMINALIDIP`, `SIXPOSID`, `SIXCDLLPATH`, `ICEPOS`, `ESCPREDAL`, `WINDOWSPRINTER`, `PRINTEROPTIPOS32`, `PRINTER_RACUNI`, `TIPQRKODE`, `PRINTBLOKPAVZA`, `TISKANJEPAVZA`, `BREZVIRTUALKEYBOARD`, `EKRAN1280`, `HIDPRIJAVA`, `HIDPRIJAVAFS`, `METRAURL`, `METRAPOS`, `METRADEVICE`, `METRACITALEC`, `TENZORIP`, `TENZORPORT`, `VALUTID`, `RAJONDEFAULT`, `FORCETABLETSCREEN`, `KOREKCIJAGUMBMIZE`), se nastavljajo **izključno na posamezni napravi**.
- **JSON format v bazi:** Vsak parameter je zapisan kot objekt `{"naziv": "...", "vrednost": "...", "opis": "..."}` znotraj CLOB stolpca `GASTS.MOBILE_SETUP.MOBINI` (polje `"mobini": [...]`). Za samodejno polnjenje ključa `"opis"` za obstoječe parametre uporabite priloženo SQL skripto [`UPDATE_MOBINI_OPIS.sql`](file:///c:/GeminiCli/RosKasa/docs/UPDATE_MOBINI_OPIS.sql).

## 0. Parametri iz tabele `GASTS.MOBILE_SETUP` (`getAppConfig`) — kaj se dejansko upošteva

Ob zagonu blagajna pokliče `getAppConfig(MOBILE_ID)` in prebere stolpce tabele `GASTS.MOBILE_SETUP` (ter z njimi povezan `SET_TISKALNIKOV` in podatke naprave). Spodnja tabela za vsak stolpec jasno označuje, **ali in kje se v aplikaciji zares upošteva** (Delphi `FormKasaMobile.pas` vs. RosKasa Android `Globals.java`).

| Stolpec (`GASTS.MOBILE_SETUP`) | Tip | Upoštevano (Delphi / Java) | Opis za operaterja (kasa) | Komentar za administratorja (dejansko obnašanje v kodi) |
|---|---|---|---|---|
| `MOBILE_SETUP_ID` | `NUMBER(9)` | Strežnik (`getAppConfig`) | Brez neposrednega vpliva na operaterja. | Primarni ključ prodajnega mesta; zapis `MOBILE_SETUP_ID = 0` služi kot globalni `MOBINI0` sloj. |
| `NAZIV` | `VARCHAR2(80)` | **DA** (Delphi + Java) | Prikazuje naziv prodajnega mesta/blagajne v aplikaciji. | Polni `NAZIV_MOBILE` / `nazivMobile`. |
| `TOCILNICA_ID` | `NUMBER(9)` | **DA** (Delphi + Java) | Določa stroškovno mesto (točilnico), na katero se knjižijo računi. | Polni `TOCILNICA_ID` in `TekociStrm`; obvezno za cenik, zaloge in kronologijo. |
| `KUHINJA_ID` | `NUMBER(9)` | **DA** (Delphi + Java) | Določa kuhinjo, kamor se usmerjajo naročila hrane. | Polni `KUHINJA_ID` / `kuhinjaId`. |
| `TIPKE_POS_ID` | `NUMBER(9)` | **DA** (Delphi + Java) | Določa komplet hitrih tipk na zaslonu naročil. | Polni `TIPKE_POS_ID`; če je `< 0` ali `> 1000000`, ga aplikacija samodejno zamenja s `POMTIPKE_POS_ID` iz `MOBINI`. |
| `F_POS_ID` | `NUMBER(9)` | **DA** (Delphi + Java) | Oznaka elektronske naprave na davčno potrjenem računu. | Obvezno za FURS fiskalizacijo (`F_POS_ID`). |
| `F_POSLOVNI_PROSTOR_ID` | `NUMBER(9)` | **DA** (Delphi + Java) | Oznaka poslovnega prostora na davčno potrjenem računu. | Obvezno za FURS fiskalizacijo (`F_POSLOVNI_PROSTOR_ID`). |
| `FISKALIZACIJA` | `NUMBER(3)` | **DA** (Delphi + Java) | Določa, ali se računi davčno potrjujejo. | Polni `FISKALIZACIJA` / `fiskalizacija`. |
| `FIRMA` | `VARCHAR2(15)` | **Samo strežnik (WS)** | Brez neposrednega vpliva na operaterja. | Klijenta (`FormKasaMobile.pas` in `Globals.java`) polja ne preslikata v globalno spremenljivko; uporablja ga WS na strežniku. |
| `DAVCNA_ZAFURS` | `VARCHAR2(25)` | **DA** (Delphi + Java) | Davčna številka podjetja za FURS potrjevanje. | Polni `DAVCNA_ZAFURS` / `davcnaZaFurs`. |
| `ZOI_LOKALNO` | `VARCHAR2(1)` | **Samo Delphi** (NE v Java) | Omogoča offline lokalno številčenje in ZOI v Delphi blagajni (`D`). | Delphi: `ZOILOKALNO := (ZOI_LOKALNO='D')` (upošteva tudi `S`/`K` za lokalno št.); RosKasa Android tega ne bere (vse prek WS). |
| `HIS_DESTINACIJA` | `NUMBER` | **DA** (Delphi + Java) | Določa hotelsko destinacijo pri plačilu na sobo. | Polni `HIS_DESTINACIJA` / `hisDestinacija`. |
| `HIS_OBRAT` | `NUMBER` | **DA** (Delphi + Java) | Določa hotelski obrat pri plačilu na sobo. | Polni `HIS_OBRAT` / `hisObrat` (tudi fallback obrat za kronologijo). |
| `NAZIVPODJETJA` | `VARCHAR2(30)` | **DA** (Delphi + Java) | Naziv podjetja v glavi izpisanega računa. | Polni `nazivpodjetja` (krepki tisk ureja `BOLDNAZIVPODJETJA`). |
| `NASLOVPODJETJA` | `VARCHAR2(30)` | **DA** (Delphi + Java) | Naslov sedeža podjetja v glavi računa. | Polni `naslovpodjetja`. |
| `DDVPODJETJA` | `VARCHAR2(25)` | **DA** (Delphi + Java) | ID za DDV podjetja v glavi računa. | Polni `ddvstevilka` / `ddvStevilka`. |
| `NAZIVPRODAJNEGAMESTA` | `VARCHAR2(30)` | **DA** (Delphi + Java) | Naziv prodajnega mesta v glavi računa. | Polni `nazivprodajnegamesta`. |
| `OBRATPRODAJNEGAMESTA` | `VARCHAR2(30)` | **DA** (Delphi + Java) | Naziv obrata / poslovne enote v glavi računa. | Polni `nazivobratPE` / `nazivObratPE`. |
| `NASLOVPRODAJNEGA` | `VARCHAR2(30)` | **DA** (Delphi + Java) | Naslov prodajnega mesta v glavi računa. | Polni `naslovprodajnega`. |
| `NAZIVSTREGELVASJE` | `VARCHAR2(30)` | **DA** (Delphi + Java) | Napis pred imenom natakarja na računu (npr. `Stregel/a vas je :`). | Polni `nazivStregelVasJe`. |
| `NAZIVZAHVALA1` | `VARCHAR2(30)` | **DA** (Delphi + Java) | 1. vrstica pozdrava/zahvale na dnu računa. | Polni `nazivZahvala1`. |
| `NAZIVZAHVALA2` | `VARCHAR2(30)` | **DA** (Delphi + Java) | 2. vrstica pozdrava/zahvale na dnu računa. | Polni `nazivZahvala2`. |
| `NAZIVZAHVALA3` | `VARCHAR2(30)` | **DA** (Delphi + Java) | 3. vrstica pozdrava/zahvale na dnu računa. | Polni `nazivZahvala3`. |
| `NAZIVZAHVALA4` | `VARCHAR2(30)` | **DA** (Delphi + Java) | 4. vrstica pozdrava/zahvale na dnu računa. | Polni `nazivZahvala4`. |
| `CERTIFIKAT` | `VARCHAR2(25)` | **Samo Delphi** (NE v Java) | Ime datoteke FURS certifikata (`.pfx`) za offline podpisovanje. | Delphi prebere `CERTIFIKAT`, `CertPass` in `CertBytes` (če prazno -> `mycert.pfx`); RosKasa Android lokalnega certifikata ne uporablja. |
| `HTSTYLENAME` | `VARCHAR2(10)` | **DA** (Delphi + Java) | Barvna tema/stil hitrih tipk. | Polni `AktivenStyle` / `aktivenStyle` (npr. `Style1`). |
| `HTCOLOR` | `VARCHAR2(1)` | **DA** (Delphi + Java) | Vklopi barvno označevanje hitrih tipk (`D`). | Polni `BarvamTipke` / `barvamTipke` (`D` = vključeno). |
| `VNOSPOGRINJKOV` | `VARCHAR2(1)` | **DA** (Delphi + Java) | Omogoči vnos števila pogrinjkov (gostov) pri odprtju računa (`D`). | Polni `Pogrinjki` / `pogrinjki` (`D` = vključeno). |
| `POPUST99` | `VARCHAR2(1)` | **DA** (Delphi + Java) | Prikaže (`D`) ali skrije (`N`) gumb za skupni popust na celoten račun. | Privzeto `True`; samo vrednost `'N'` izklopi `pPopust99` in skrije gumb Popust. |
| `POPUSTLOJALNOST` | `VARCHAR2(1)` | **DA** (Delphi + Java) | Omogoči popuste na kartice lojalnosti (`D`). | Polni `pLojalnostPopust`; v RosKasa Android ga lahko naknadno prepiše `MOBINI` ključ `POPUSTLOJALNOST`. |
| `KKARTICEVPLACILIH` | `VARCHAR2(1)` | **DA** (Delphi + Java) | Prikaže plačilo s kreditnimi karticami v izboru plačil (`D`). | Polni `KreditnaKarticaPlacilo` (`D` = vključeno). |
| `POPUSTIZPIS` | `VARCHAR2(1)` | **DA** (Delphi + Java) | Izpis popusta na posamezni poziciji računa (`D` = da, `N` = ne). | Privzeto `True`; samo vrednost `'N'` izklopi `pPopustIzpisPozicije`. |
| `NFCPRIJAVA` | `VARCHAR2(1)` | **DA (Android)** | Omogoči prijavo natakarja z NFC kartico na Android napravi (`D`). | Polni `pNfc` in `pnfcprijava` (Delphi samo `{$IF DEFINED(ANDROID)}`; v RosKasa Java jo lahko izklopi `ANDROIDNFCIZKLOP=D`). |
| `MOBINI` | `CLOB` | **DA** (Delphi + Java) | JSON z razširjenimi nastavitvami prodajnega mesta (glej sklope 1–5). | Bere se zaporedno kot `MOBINI0` (`ID=0`) -> `MOBINI` (prodajno mesto) -> `MOBINI2` (naprava). |
| `SET_TISKALNIKOV` | `NUMBER(9)` | **DA (posredno prek WS)** | Določa širino papirja in ESC ukaze tiskalnika računov. | Strežnik na podlagi ID-ja vrne `PRINTER_RACUNI`, `STEVILOZNAKOV` (vrednost `48` oba klijenta samodejno znižata na `42`!) in 18 `ESC*` kod (`PretvoriROSESC`). |

## Pomembnejši popravki glede na `Nastavitev_parametrov_kasa_2026_Verzija2.docx`
- **`STDNIVALUTA`**: ni *"Standardna valuta"*, temveč **število dni valute** za izračun roka plačila na fakturah (`Datum + StDniValuta`).
- **`VALUTID`**: ni *"ID valute"*, temveč **Valú Terminal ID (TID)** za mobilno plačevanje Valú (privzeto `91035`).
- **`FISKALNOENAKO`**: privzeta vrednost v kodi je **`D`** (ne `N`).
- **`SKUPINENASOBO`**: privzeta vrednost v kodi je **`N`** (ne `D`).
- **`OBROKI`**: ni *"plačevanje na obroke"*, temveč **vklop pregleda hotelskih obrokov gostov (Zajtrk / Kosilo / Večerja)** — prikaže gumb `Obroki` v zavihku Računi in v oknu Sobe.
- **`PAYTENAPIN`**: vrednost je **PIN niz** (npr. `1234`), ne `D/N`.
- **`ANDROIDNFCIZKLOP`**: v RosKasa Android (Java) `D` izklopi NFC, v starem Delphi pa `D` vklopi NFC (`pnfcprijava := temps = 'D'`).
- **Popravljene platforme**: `BREZVIRTUALKEYBOARD`, `EKRAN1280`, `WINDOWSDOUBLECLICK` so v Delphi samo **Windows**; `BRISIPLACILAZAANDROID`, `FORCETABLETSCREEN`, `KOREKCIJAGUMBMIZE`, `PRINTEROPTIPOS32` so samo **Android/iOS**; `PINLOGIN` je **Universal**.
- **Dodani manjkajoči parametri**: dodanih **48 parametrov** iz `globals.pas`, **18 parametrov** iz `RosKasa` Android (`Globals.java`, vključno z `AI_*` za glasovno naročanje), ter označeni 4 zastareli/preseljeni parametri.

## 1. Splošni parametri (Universal — Windows in Android) (162)

| Parameter | Platforma | Vrednosti (privzeto) | Opis za operaterja (kasa) | Komentar za administratorja |
|---|---|---|---|---|
| `AKCIJE` | Universal | `D/N (N)` | Ob prodaji določenih artiklov blagajna samodejno izpiše akcijski kupon. | Vklopi modul akcij in kuponov; akcije morajo biti nastavljene v šifrantu akcij. |
| `AVTOMATSKIIZPISRACUNA` | Universal | `D/N (N)` | Ko je celoten znesek računa poravnan s plačili, se račun samodejno izpiše brez dodatnega klika. | Pospeši zaključevanje računov; pazi pri kombiniranih plačilih. |
| `BARCODENIVO4` | Universal | `D/N (N)` | Omogoča skeniranje artiklov po črtni kodi iz šifranta Nivo 4. | Uporabi v kombinaciji z BARCODEPRODAJA=D, kadar so EAN kode vezane na Nivo 4. |
| `BARCODEPRODAJA` | Universal | `D/N (N)` | Omogoča dodajanje artiklov na račun s skeniranjem črtne kode. | Izključuje se z LOKATORJI=D (ob vklopljenih obeh aplikacija javi napako). |
| `BAZENCENASERIJSKEKARTECENIK` | Universal | `D/N (N)` | Pri prodaji serijske bazenske karte blagajna uporabi ceno iz cenika. | Nastavi D, kadar cene serijskih kart vzdržujete v ceniku in ne fiksno v bazenskem modulu. |
| `BAZENPRODAJASKPAKET` | Universal | `D/N (N)` | Omogoča prodajo serijskih bazenskih kart v obliki paketa. | Vklopi samo na bazenskih blagajnah, ki prodajajo paketne serijske karte. |
| `BOLDNAZIVPODJETJA` | Universal | `D/N (D)` | Naziv podjetja v glavi računa se izpiše s krepko pisavo. | Privzeto D; nastavi N samo, če tiskalnik ne podpira ESC bold kod ali se tekst lomi. |
| `BONIIDDOLZINA` | Universal | `število (4)` | Določa, koliko znakov ima številka darilnega bona pri vnosu ali skeniranju. | Privzeto 4 (pogosto 6); uskladi s formatom tiskanih bonov. |
| `BONIVKBREZ` | Universal | `D/N (N)` | Operater lahko unovči darilni bon brez vnosa varnostne kode. | Privzeto N; nastavi D samo za interne/stare bone brez varnostne kode. |
| `BONIVKDOLZINA` | Universal | `število (6)` | Določa zahtevano število znakov varnostne kode darilnega bona. | Privzeto 6; uporablja se pri validaciji vnosa varnostne kode bona. |
| `BONIVKMD5` | Universal | `D/N (N)` | Blagajna pri vsakem bonu strogo preveri varnostno kodo. | Vklop MD5 validacije varnostne kode bona (specifika Krka). |
| `BONNIVO4ID` | Universal | `ID artikla (1200130003)` | Določa artikel, ki se samodejno uporabi pri prodaji vrednostnih bonov. | Vnesi NIVO4_ID artikla za prodajo bonov iz šifranta artiklov. |
| `CENA0CENIK` | Universal | `D/N (N)` | V ceniku se prikažejo tudi artikli, ki imajo nastavljeno ceno 0,00 EUR. | Privzeto N (artikli s ceno 0 so skriti); nastavi D za brezplačne ali prostocenske artikle. |
| `CENA0DOVOLJENA` | Universal | `D/N (N)` | Operater lahko na račun doda artikel s ceno 0,00 EUR. | Privzeto N; za vnos artiklov brez cene (npr. gratis, pogrinjki) nastavi D. |
| `CENA2PREKLOPOFF` | Universal | `D/N (N)` | Operater ne more ročno preklopiti cenika na Ceno 2. | Nastavi D, kadar želite preprečiti ročno menjavo cenika (npr. pri samodejnem vikend ceniku). |
| `CENA2VIKEND` | Universal | `D/N (N)` | Ob zagonu blagajne ob vikendih (in petkih, če je PETEKWEND=D) se samodejno aktivira Cena 2. | Uskladi s parametroma PETEKWEND in PRAZNIKI. |
| `CENAPOLNJENJE` | Universal | `D/N (D)` | Pri deljeni prodaji pijač upošteva količino polnjenja iz šifranta Nivo 4. | Privzeto D; nastavi N samo, če se cena ne preračunava po polnjenju. |
| `CENIKLOKALNO` | Universal | `D/N (N)` | Cenik se naloži hitreje iz lokalnega pomnilnika naprave namesto vsakič s strežnika. | Priporočeno D na Android napravah; osveževanje ureja CENIKSTDNIOBNOVA. |
| `CENIKSTDNIOBNOVA` | Universal | `število dni (3)` | Lokalni cenik na napravi se samodejno posodobi po nastavljenem številu dni. | Velja pri CENIKLOKALNO=D; privzeto 3 dni (0 ali 1 za pogostejšo osvežitev). |
| `CHECKPINPOTEKEL` | Universal | `D/N (N)` | Ob prijavi blagajna opozori ali zavrne prijavo, če je operaterjev PIN potekel. | Vklopi politiko veljavnosti PIN-ov natakarjev (specifika Krka). |
| `CRMAKTIVEN` | Universal | `D/N (N)` | Prikaže gumba CRM in Delovni nalog na zaslonu plačil ter omogoči povezovanje gosta iz CRM. | Pri `N` sta skrita oba gumba (`btnCrm` in `btnDelovniNalog`); za HIT obvezno `N`. |
| `CROFISK` | Universal | `D/N (N)` | Računi se davčno potrjujejo po pravilih hrvaške fiskalizacije. | Nastavi D samo za hrvaške poslovne enote (za Slovenijo vedno N). |
| `CRONAPITNINE` | Universal | `D/N (N)` | Omogoči vnos in prijavo napitnin skladno s hrvaško zakonodajo (gumb Napojnice). | Deluje v kombinaciji s CROFISK=D. |
| `DATUMNAZAJDNI` | Universal | `število dni (3)` | Seznam izpisanih računov privzeto prikaže račune za toliko dni nazaj. | Privzeto 3 dni; manjše število pospeši nalaganje seznama računov. |
| `DAVKIFISKALMETODA` | Universal | `0 ali 1 (0)` | Brez neposrednega vpliva na delo operaterja (ozadje izračuna DDV na računu). | Privzeto 0; nastavi 1 samo po navodilu ROS za specifičen izračun davčnih osnov. |
| `DEBUGL0` | Universal | `D/N (D)` | Brez vpliva na delo operaterja. | RosKasa Android: osnovni nivo beleženja v kronologijo (privzeto D). |
| `DEBUGL1` | Universal | `D/N (N)` | Brez vpliva na delo operaterja. | Vklopi začasno pri diagnostiki napak prijave, ukazov in kronologije. |
| `DEBUGL2` | Universal | `D/N (N)` | Brez vpliva na delo operaterja (lahko rahlo upočasni delovanje). | Samo za diagnostiko; po končani analizi nastavi nazaj na N. |
| `DEBUGL3` | Universal | `D/N (N)` | Brez vpliva na delo operaterja (povečan zapis v kronologijo). | Samo za razvojno diagnostiko; v produkciji naj bo N. |
| `DNCENIK` | Universal | `D/N (N)` | Omogoča izbiro delovnega naloga, za katerega velja poseben cenik. | Vklopi samo, če uporabljate ločene cenike za dogodke/delovne naloge. |
| `DPO_VR1` | Universal | `besedilo / davčna št.` | Na dnu računa se izpiše 1. vrstica podatkov druge pravne osebe (izdaja v tujem imenu). | Vnesi naziv ali davčno št. druge pravne osebe (podprto DPO_VR1 do DPO_VR6). |
| `DPO_VR2` | Universal | `besedilo` | Na dnu računa se izpiše 2. vrstica podatkov druge pravne osebe. | Dodatna tekstovna vrstica za izpis DPO na računu. |
| `DPO_VR3` | Universal | `besedilo` | Na dnu računa se izpiše 3. vrstica podatkov druge pravne osebe. | Dodatna tekstovna vrstica za izpis DPO na računu. |
| `DPO_VR4` | Universal | `besedilo` | Na dnu računa se izpiše 4. vrstica podatkov druge pravne osebe. | Dodatna tekstovna vrstica za izpis DPO na računu. |
| `DPO_VR5` | Universal | `besedilo` | Na dnu računa se izpiše 5. vrstica podatkov druge pravne osebe. | Dodatna tekstovna vrstica za izpis DPO na računu. |
| `DPO_VR6` | Universal | `besedilo` | Na dnu računa se izpiše 6. vrstica podatkov druge pravne osebe. | Dodatna tekstovna vrstica za izpis DPO na računu. |
| `EDITKOLICINAADD` | Universal | `D/N (N)` | Pri vnosu količine na obstoječi postavki se nova vrednost prišteje namesto da jo prepiše. | Uporabno predvsem na zaslonih na dotik (Windows touch tipkovnica). |
| `ERRLOG` | Universal | `D/N (N)` | Brez vpliva na delo operaterja. | Vklopi zapisovanje programskih napak za podporo in diagnostiko. |
| `ESCPREDAL` | Universal | `ESC koda (npr. 27-112-0-25-250)` | Ob gotovinskem plačilu ali kliku na predal se samodejno odpre blagajniški predal. | Vnesi decimalne ASCII kode ločene z vezajem (npr. 27-112-0-25-250); vezano na model tiskalnika (nastavi na napravi). |
| `FISKALNOENAKO` | Universal | `D/N (D)` | Na enem računu ni dovoljeno mešati fiskalnih in nefiskalnih načinov plačila. | POPRAVEK (stari docx napačno N): v kodi je privzeto D; nastavi N samo, če je mešanje izrecno dovoljeno. |
| `HISOBRATI` | Universal | `seznam ID-jev (npr. 1210,561000)` | Operater lahko knjiži račune na hotelske sobe samo v dovoljenih hotelskih obratih. | Vnesi šifre hotelskih obratov iz HIS, ločene z vejico. |
| `HODNAROCILA` | Universal | `D/N (N)` | Operater lahko na naročilu določi hode (npr. 1. hod predjed, 2. hod glavna jed). | Vklopi v restavracijah z a-la-carte strežbo po hodih. |
| `HOTELKREDIT0` | Universal | `D/N (N)` | Omogoči plačilo s Hotel Kreditom tudi, če ima gost na kartici stanje 0,00 EUR. | Privzeto N (zahteva pozitivno stanje); nastavi D samo po dogovoru s hotelom. |
| `HOTKEY3PLACILOID` | Universal | `ID plačila (0)` | Prikaže hitro tipko za izbrano plačilo (poleg tipke Gotovina) za hitro zaključevanje. | Vnesi PLACILO_ID iz šifranta načinov plačil (0 = tipka skrita). |
| `HOTKEY4PLACILOID` | Universal | `ID plačila (0)` | Prikaže dodatno hitro tipko za izbrano plačilo v plačilnem oknu. | Vnesi PLACILO_ID iz šifranta načinov plačil (0 = tipka skrita). |
| `HOTKEY5PLACILOID` | Universal | `ID plačila (0)` | Prikaže dodatno hitro tipko za izbrano plačilo v plačilnem oknu. | Vnesi PLACILO_ID iz šifranta načinov plačil (0 = tipka skrita). |
| `HTPLACILOPOTRDI` | Universal | `D/N (N)` | Pred zaključkom računa prek hitre plačilne tipke se prikaže potrditveno okno. | Preprečuje nenamerne izpise računov ob napačnem dotiku hitre tipke. |
| `INKASOANALITIKA` | Universal | `D/N (N)` | Pri obračunu/inkasu se izpiše podrobna razčlenitev po natakarjih in načinih plačila. | Privzeto N (zbirni inkaso); nastavi D za podroben izpis inkasa. |
| `INTERVALIZPISANI` | Universal | `minute (0)` | Določa, za koliko minut nazaj se prikazujejo izpisani računi na seznamu. | 0 = brez minutne omejitve (uporabi DATUMNAZAJDNI). |
| `IZPISANIVIDNIDO` | Universal | `minute (0)` | Natakar vidi svoje izpisane račune samo še nastavljeno število minut po izpisu. | Ne velja za uporabnike s prioriteto "Vidi vse račune"; 0 = brez omejitve. |
| `IZPISOPOMBARACUN` | Universal | `D/N (D)` | Vnesena opomba na glavi računa se natisne tudi na izpisanem računu. | V Delphi privzeto D (v Java privzeto N, zato vedno eksplicitno nastavi D ali N). |
| `IZPISRACUNAPARALEL` | Universal | `D/N (N)` | Omogoča vzporedno (neblokirajoče) pošiljanje izpisa računa na tiskalnik. | Privzeto N; na Androidu pusti N, če prihaja do prepletanja izpisov na BT tiskalniku. |
| `KKARTICATIPPARTNERROCNO` | Universal | `število (4)` | Določa vrsto partnerjev (kreditorjev), ki se ponudijo pri ročnem vnosu kreditne kartice. | Privzeto 4 (lahko 3 ali 4 glede na šifrant tipov partnerjev). |
| `KKARTICA_KUPECID_ROCNO` | Universal | `ID kupca (0)` | Pri ročnem plačilu s kreditno kartico samodejno nastavi izbranega kupca/kreditorja. | Vnesi KUPEC_ID iz šifranta partnerjev, kadar je za ročni POS enoten kreditor. |
| `KKARTICA_TIPPARTNER_ROCNO` | Universal | `število (4)` | Enako kot KKARTICATIPPARTNERROCNO. | RosKasa Android podpira obe obliki zapisa; za združljivost z Delphi uporabi KKARTICATIPPARTNERROCNO. |
| `KKROCNO` | Universal | `D/N (N)` | Omogoča knjiženje plačila s kreditno kartico brez neposredne povezave s POS terminalom. | Nastavi D, kadar POS terminal ni povezan z blagajno (samostojni terminal). |
| `KLAVZULAFAKTURA` | Universal | `besedilo` | Na dnu izdane fakture se samodejno izpiše nastavljena klavzula. | Velja pri RACUNISOLAHKOFAKTURE=D. |
| `KLAVZULAFAKTURADAVEK0` | Universal | `besedilo` | Na fakturi z neobdavčenimi postavkami (0 % DDV) se izpiše ustrezna davčna klavzula. | Vnesi zakonsko besedilo oprostitve DDV (npr. člen ZDDV-1). |
| `KREDKARTICA_KUPECID` | Universal | `ID kupca (0)` | Samodejno dodeli partnerja (banko/procesorja) pri kartičnih plačilih. | Vnesi KUPEC_ID iz šifranta partnerjev za standardne kartice (Visa/Mastercard). |
| `KREDKARTICA_KUPECID_DINERS` | Universal | `ID kupca (0)` | Samodejno dodeli partnerja za Diners pri plačilih z Diners kartico. | Vnesi KUPEC_ID za Diners iz šifranta partnerjev. |
| `KRONOLOGIZKLOP` | Universal | `D/N (N)` | Brez vpliva na delo operaterja. | Privzeto N (kronologija vklopljena); nastavi D samo v izjemnih testnih primerih. |
| `LANGAPP` | Universal | `slo / eng / hr / de / it` | Določa jezik menijev, gumbov in sporočil v blagajni. | Če je prazno, uporabi privzeti jezik naprave; vnesi npr. slo, eng, hr. |
| `LESTVICAEP` | Universal | `D/N (N)` | Pri izbiri artikla z deljeno prodajo (npr. vino na dl) se odpre lestvica za izbiro mere. | Vklopi v gostinskih lokalih z deljeno prodajo pijač. |
| `LESTVICAEPHT` | Universal | `D/N (D)` | Tudi pri kliku na hitro tipko artikla z deljeno prodajo se prikaže izbor enote prodaje. | Privzeto D; nastavi N, če hitra tipka vedno doda točno določeno količino. |
| `LOGIRAJAKTIVNOST` | Universal | `D/N (D)` | Brez vpliva na delo operaterja. | RosKasa Android: privzeto D; nastavi N za izklop spletnega pošiljanja kronologije. |
| `LOGOUTCAS` | Universal | `sekunde (0)` | Če blagajne nihče ne uporablja nastavljeno število sekund, se operater samodejno odjavi. | Vnesi čas v sekundah (npr. 60, 120; 0 = izklopljeno). |
| `LOKATORJI` | Universal | `D/N (N)` | Omogoča vnos ali skeniranje številke lokatorja (ploščice) ob naročilu. | Izključuje se z BARCODEPRODAJA=D. |
| `MAXDNINAZAJ` | Universal | `število dni (365)` | Omeji, kako daleč v preteklost lahko operater išče ali pregleduje izpisane račune. | Privzeto 365 dni; za boljšo zmogljivost baze lahko zmanjšate (npr. 30 ali 90). |
| `MAXIZPISOVRACUNA` | Universal | `število (1)` | Omeji, kolikokrat lahko navaden operater ponovno izpiše isti račun. | Privzeto 1; omejitev lahko preseže le oseba s prioriteto za ponovni izpis. |
| `MIZEINRACUNI` | Universal | `D/N (N)` | Omogoča hkratno upravljanje miz in odprtih računov v istem delovnem toku. | Vklopi v lokalih, kjer natakarji delajo kombinirano z mizami in prostimi računi. |
| `MODELCENA2` | Universal | `1 ali 2 (1)` | 1 = prikaže vse artikle (Ceno 2 kjer obstaja, sicer Ceno 1); 2 = prikaže samo artikle s Ceno 2. | Privzeto 1; uporabi 2 za posebne dogodke z omejeno ponudbo. |
| `NAPITNINE` | Universal | `D/N (N)` | Omogoča vnos napitnine pri zaključevanju računa. | Uskladi z NAPITNINEPROCENTKUH ter na Androidu z NAPITNINAPOS / NAPITNINAROS. |
| `NAPITNINEPROCENTKUH` | Universal | `procent (0)` | Določa delež napitnin (%), ki se pri obračunu razdeli kuhinji. | Vnesi celo število (npr. 20 za 20 %); velja pri NAPITNINE=D. |
| `NAROCILOSTORNODO` | Universal | `minute (0)` | Poslano naročilo lahko operater stornira samo še znotraj nastavljenega časa po oddaji. | Preverja se glede na RACPOZIC.CAS_ZADNJE_SPREMEMBE; 0 = brez časovne omejitve. |
| `NEPRINTAMNART1` | Universal | `D/N (N)` | Artikli, nastavljeni na naročilni tiskalnik 1, se ob naročilu ne tiskajo. | Uporabi, kadar se na tem prodajnem mestu naročila za tiskalnik 1 (npr. šank) ne smejo tiskati. |
| `NEPRINTAMNART2` | Universal | `D/N (N)` | Artikli, nastavljeni na naročilni tiskalnik 2, se ob naročilu ne tiskajo. | Uporabi za izklop naročilnih bonov na tiskalniku 2 (cenikvr.tiskalnik=2). |
| `NEPRINTAMNART3` | Universal | `D/N (N)` | Artikli, nastavljeni na naročilni tiskalnik 3, se ob naročilu ne tiskajo. | Uporabi za izklop naročilnih bonov na tiskalniku 3. |
| `NEPRINTAMNART4` | Universal | `D/N (N)` | Artikli, nastavljeni na naročilni tiskalnik 4, se ob naročilu ne tiskajo. | Uporabi za izklop naročilnih bonov na tiskalniku 4. |
| `NISTORNONAROCILA` | Universal | `D/N (N)` | Operater ne more brisati ali stornirati postavk, ki so že bile poslane v kuhinjo/šank. | Strožja kontrola nad storni naročil; preveri prioriteto "Stornira poslano naročilo". |
| `NIVO4IDVOUCHER` | Universal | `ID artikla (0)` | Ob prodaji tega artikla (npr. parkirni listek) blagajna natisne ločen voucher. | Deluje v kombinaciji s PRINTVOUCHER=D; vnesi NIVO4_ID artikla. |
| `NOVAVRSTICANAROCILA` | Universal | `D/N (N)` | Ob ponovnem kliku istega artikla se ne poveča količina, ampak se doda nova vrstica. | Uporabno, kadar imajo enaki artikli različne opombe ali hode. |
| `OBRACUNBREZIZPISA` | Universal | `D/N (N)` | Obračun se zaključi v sistemu brez izpisa obračunskega traku na tiskalnik. | Nastavi D na blagajnah, kjer se obračuni pregledujejo izključno elektronsko. |
| `OBRACUNDOVOLJEN` | Universal | `D/N (D)` | Omogoča ali skrije/onemogoči zagon dnevnega obračuna na tej blagajni. | Privzeto D; za Android dodatno preveri OBRACUNANDROID in prioriteto osebe. |
| `OBROKI` | Universal | `D/N (N)` | Prikaže gumb **Obroki** v zavihku Računi in v Sobe za pregled obrokov hotelskih gostov (Zajtrk / Kosilo / Večerja). | POPRAVEK (stari docx napačno *"plačevanje na obroke"*): kliče `getObroki` za prikaz penzionskih obrokov gostov po sobi. |
| `ODJAVA` | Universal | `D/N (D)` | Prikaže gumb za odjavo operaterja; pri N se Android blagajna ne odjavi ob zaklepu zaslona. | Privzeto D; nastavi N na osebnih napravah, kjer dela samo en natakar. |
| `ODJAVADIALOG` | Universal | `D/N (N)` | Ob kliku na Odjava mora operater odjavo še potrditi (ali preklicati). | Preprečuje nenamerne odjave med delom. |
| `ODJAVAPOIZPISU` | Universal | `D/N (N)` | Takoj po izpisu računa blagajna samodejno odjavi operaterja na prijavni zaslon. | Priporočeno na skupnih fiksnih blagajnah z več natakarji. |
| `ODJAVAPONAROCILU` | Universal | `D/N (N)` | Takoj po poslanem naročilu blagajna samodejno odjavi operaterja. | Priporočeno na skupnih terminalih za hitro izmenjavo natakarjev. |
| `OPOMBETABELAOFF` | Universal | `D/N (N)` | Pri vnosu opombe k artiklu se ne prikaže tabela hitrih opomb, ampak le prosti vnos. | Privzeto N (tabela opomb vklopljena). |
| `OVERRIDESTORNOPOSLAN` | Universal | `D/N (N)` | Operater lahko ureja ali briše že poslane pozicije ne glede na uporabniške prioritete. | Privzeto N; uporabi previdno, ker zaobide prioriteto "Stornira poslano naročilo". |
| `OVERRIDESTORNOPOSLANONAROCILO` | Universal | `D/N (N)` | Enako kot OVERRIDESTORNOPOSLAN. | RosKasa Android podpira obe imeni; za Delphi uporabi krajše ime OVERRIDESTORNOPOSLAN. |
| `PARTNERFURS` | Universal | `D/N (N)` | Pri izpisu računa na podjetje se podatek o kupcu posreduje v FURS sporočilu. | Nastavi D skladno z zahtevami davčnega potrjevanja za B2B račune. |
| `PETEKWEND` | Universal | `D/N (N)` | Ob petkih se ob aktivnem CENA2VIKEND=D samodejno uporabi vikend cenik (Cena 2). | Velja skupaj s CENA2VIKEND=D. |
| `PINLOGIN` | Universal | `D/N (D)` | Na prijavnem zaslonu prikaže tipko/tipkovnico za prijavo s PIN-om. | Privzeto D; nastavi N, če dovolite prijavo izključno z NFC/RFID kartico (v Delphi je Universal). |
| `PLACILAENABLED` | Universal | `D/N (D)` | Omogoča plačevanje in zaključevanje računov na tej napravi. | Privzeto D; nastavi N na napravah, ki so namenjene samo sprejemanju naročil. |
| `PLACILAFAKTURA` | Universal | `seznam ID-jev (npr. 5,12)` | Pri izbiri teh načinov plačila se račun zaključi kot faktura z rokom plačila. | Vnesi PLACILO_ID-je ločene z vejico; deluje z RACUNISOLAHKOFAKTURE=D. |
| `PLACILANIZPOGOJ` | Universal | `seznam ID-jev (npr. 4,52,53)` | Ob izbiri teh plačil blagajna zahteva vnos dodatnih podatkov. | Vnesi PLACILO_ID-je ločene z vejico (specifika HIT d.d.). |
| `PLACILAPODPIS` | Universal | `seznam ID-jev (npr. 10,15)` | Na računu za ta plačila se natisne vrstica za podpis gosta (ali zahteva podpis). | Vnesi PLACILO_ID-je ločene z vejico. |
| `PLACILA_FIKSNI_KUPEC` | Universal | `seznam ID-jev (npr. 12,18)` | Prikaže izbrana plačila s fiksnim kupcem v oknu plačil tudi ob vključenem filtru kartic. | Vnesi `PLACILO_ID`-je ločene z vejico/podpičjem (upošteva se pri `KKARTICA_KUPECID_ROCNO=0` in `KreditnaKarticaPlacilo=D`). |
| `PLACILOHK` | Universal | `ID plačila (31)` | Določa način plačila, za katerega se izvaja kontrola stanja Hotel Kredita. | Privzeto 31; uskladi s šifrantom načinov plačil. |
| `PLUAKTIVEN` | Universal | `D/N (N)` | Operater lahko v ceniku hitro išče in dodaja artikle z vnosom PLU številke. | Vklopi, če natakarji uporabljajo numerične PLU šifre artiklov. |
| `PODATKINANAPRAVI` | Universal | `D/N (N)` | Podatki (ceniki, šifranti) se shranjujejo v lokalni pomnilnik naprave. | Uporabi za hitrejši zagon in delo pri slabši omrežni povezavi. |
| `POMTIPKE_POS_ID` | Universal | `ID (0)` | Zagotavlja delovanje hitrih tipk, če glavna nastavitev TIPKE_POS_ID ni veljavna. | Fallback za TIPKE_POS_ID (uporabi se, če je TIPKE_POS_ID < 0 ali > 1000000). |
| `POPUST99PROPORCIALNO` | Universal | `D/N (N)` | Dodatni procentualni popust na račun se izračuna od neto zneska po že obstoječem popustu (`ZNESEK - ZNESEK_POPUST`). | Varovalka za kombinacijo akcij in skupnega popusta 99; pri `N` se popust računa od celotnega bruto zneska. |
| `POPUSTLOJALNOST` | Universal | `D/N (N)` | Omogoči uporabo lojalnostnih kartic in samodejni obračun popusta lojalnosti. | RosKasa Android omogoča prepis nastavitve iz MobileSetup neposredno prek MOBINI. |
| `PRAZNIKI` | Universal | `D/N (N)` | Na praznične dni se samodejno vklopi vikend/praznični cenik (Cena 2). | Zahteva vzdrževan koledar praznikov in po potrebi nastavljen PRAZNIKIOBRAT. |
| `PRAZNIKIOBRAT` | Universal | `ID obrata (0)` | Brez neposrednega vpliva na delo operaterja. | Vnesi ID obrata, iz katerega se berejo datumi praznikov (velja pri PRAZNIKI=D). |
| `PRINTALIGNLEFT` | Universal | `D/N (N)` | Besedilo na izpisanem računu se poravna na levi rob namesto sredinsko. | Uporabi pri tiskalnikih, kjer sredinska ESC poravnava povzroča zamik. |
| `PRINTAMSLIPNARACUN` | Universal | `D/N (D)` | Bančni slip se natisne neposredno za računom brez vmesnega rezanja papirja. | Privzeto D; velja za SixPay in SixTap. |
| `PRINTAMSTORNONAROCILA` | Universal | `D/N (N)` | Ob stornu že poslanega naročila se v kuhinji/šanku natisne storno obvestilo. | Priporočeno D v restavracijah, da kuhinja ve za preklicano jed. |
| `PRINTBLOK` | Universal | `D/N (N)` | Naročilni blok se natisne lokalno na tiskalniku blagajne namesto prek strežnika. | Uporabi na samostojnih/mobilnih točkah brez strežniških kuhinjskih tiskalnikov. |
| `PRINTBLOKINNAROCILO` | Universal | `D/N (N)` | Naročilo se natisne tako na lokalnem tiskalniku kot tudi na oddaljenem tiskalniku. | Vklopi, ko potrebuješ lokalno kopijo bloka poleg kuhinjskega bona. |
| `PRINTBLOKNIKAMOR` | Universal | `D/N (N)` | Ob potrditvi naročila se naročilni boni ne tiskajo nikamor (ne lokalno ne v kuhinjo). | Uporabi na točkah s hitro strežbo (npr. slaščičarna, blagajna brez kuhinje). |
| `PRINTBLOKPAVZA` | Universal | `ms (0)` | Tiskalnik naredi kratek premor (npr. 1500 ms) za lažje trganje papirja med izpisi. | Vnesi čas v milisekundah (1000 = 1 s); nastavi na napravi s tiskalnikom brez rezalnika. |
| `PRINTBREZTISKALNIKA` | Universal | `D/N (N)` | Račun se zaključi in davčno potrdi brez pošiljanja na fizični tiskalnik. | Uporabi za testiranje ali naprave, ki izdajajo izključno e-račune/digitalna potrdila. |
| `PRINTERRACUN` | Universal | `ime/MAC tiskalnika` | Določa tiskalnik za račune na napravi. | RosKasa Android (nastavi na napravi); za združljivost raje nastavi tiskalnik v Mobile -> Naprave. |
| `PRINTERRACUNI` | Universal | `ime/MAC tiskalnika` | Določa tiskalnik za račune na napravi. | RosKasa Android (nastavi na napravi). |
| `PRINTER_RACUN` | Universal | `ime/MAC tiskalnika` | Določa tiskalnik za račune na napravi. | RosKasa Android (nastavi na napravi). |
| `PRINTER_RACUNI` | Universal | `ime/MAC tiskalnika` | Določa Bluetooth ime ali MAC naslov tiskalnika za izpis računov. | RosKasa Android: prepiše tiskalnik iz MobileSetup (nastavi samo na posamezni napravi!). |
| `PRINTNAROCILALOKALNO` | Universal | `D/N (N)` | Naročila se tiskajo neposredno prek lokalnega tiskalnika, nameščenega v Windows. | Učinkuje na Windows blagajnah; tiskalnik mora biti nameščen v sistemu Windows. |
| `PRINTOFF` | Universal | `D/N (N)` | Blagajna ne pošilja izpisov na tiskalnik. | Diagnostični/testni parameter; v produkciji mora biti N. |
| `PRINTVOUCHER` | Universal | `D/N (N)` | Ob plačilu določenih artiklov se natisne poseben voucher za prevzem (npr. stojnica, parking). | Za specifičen artikel dodatno nastavi NIVO4IDVOUCHER. |
| `PROCENTNIVELACIJE` | Universal | `procent (30)` | Omeji, za koliko odstotkov lahko operater ročno zniža/spremeni ceno artikla. | Privzeto 30 %; varovalka pred napačnim vnosom cen. |
| `QRKODAWEBLINK` | Universal | `URL naslov` | Na dnu računa se natisne QR koda za spletno povezavo (npr. anketa zadovoljstva gostov). | Vnesi poln URL (https://...); skupaj s QRKODAWEBLINKNASLOV. |
| `QRKODAWEBLINKNASLOV` | Universal | `besedilo` | Besedilo, ki se izpiše tik nad spletno QR kodo na dnu računa (npr. "Ocenite nas"). | Deluje v kombinaciji s QRKODAWEBLINK. |
| `RACUNISOLAHKOFAKTURE` | Universal | `D/N (N)` | Operater lahko na blagajni izda račun v obliki fakture s podatki kupca in datumom valute. | Dodatno nastavi PLACILAFAKTURA, STDNIVALUTA in KLAVZULAFAKTURA. |
| `RAJONDEFAULT` | Universal | `številka rajona (0)` | Ob odprtju zaslona miz se samodejno prikaže nastavljeni rajon. | Velja pri RAJONI=D; nastavi na posamezni napravi glede na delovno območje natakarja. |
| `RAJONI` | Universal | `D/N (N)` | Mize so razdeljene po zavihkih/rajonih (npr. terasa, notranjost) za lažjo preglednost. | Priporočeno D, kadar ima prodajno mesto več kot 50 miz. |
| `RAZLOGSTORNO` | Universal | `D/N (N)` | Ob stornaciji računa mora operater izbrati ali vpisati razlog storna. | Priporočeno D za revizijsko sled; razlogi se vzdržujejo v šifrantu razlogov storna. |
| `REPORTFORMAT` | Universal | `txt / pos / pos-txt (txt)` | Določa vizualni videz izpisanega obračuna (navadni tekst ali krepko formatirano). | txt = brez šumnikov/formatiranja; pos ali pos-txt = formatirano z ESC/POS krepko pisavo. |
| `REPREZENTANCAPOFIRMAH` | Universal | `D/N (N)` | Pri plačilu na reprezentanco se prikažejo samo partnerji, vezani na firmo prodajnega mesta. | Vklopi v podjetjih z več firmami v skupni bazi. |
| `SKRIJGUMBIZKLOP` | Universal | `D/N (N)` | Operater ne vidi gumba za zaprtje aplikacije blagajne. | Kiosk varnostna nastavitev, da operaterji po pomoti ne zapirajo aplikacije. |
| `SKUPINENASOBO` | Universal | `D/N (N)` | Pri plačilu na sobo omogoča knjiženje na skupino (nosilca) namesto neposredno na posameznega gosta. | POPRAVEK (stari docx napačno D): v kodi je privzeto N; nastavi D, če uporabljate skupinska knjiženja. |
| `SORTPLACILA` | Universal | `D/N (N)` | Načini plačil na zaslonu se uredijo po definiranem vrstnem redu. | Privzeto N; nastavi D za urejen prikaz plačilnih sredstev. |
| `STDNIVALUTA` | Universal | `število dni (0)` | Pri izdaji fakture se datum valute samodejno izračuna kot današnji datum + število dni. | POPRAVEK (stari docx napačno "Standardna valuta"): vnesi število dni (npr. 8, 15, 30); deluje z RACUNISOLAHKOFAKTURE=D. |
| `STKOPIJSLIP` | Universal | `število (1)` | Določa, koliko izvodov potrdila o kartičnem plačilu (slipa) se natisne. | Privzeto 1 (nastavi 2, če potrebujete izvod za gosta in izvod za blagajno). |
| `STORNOOSEBASTORNIRAL` | Universal | `D/N (N)` | Na storno računu se kot izdajatelj zapiše oseba, ki je izdala prvotni račun. | Privzeto N (zapiše osebo, ki je izvedla storno). |
| `STORNOPOSOVERRIDE` | Universal | `D/N (N)` | Dovoli storno računa tudi, če avtomatski storno na POS terminalu ni uspešen ali ni na voljo. | Uporabi izjemoma za reševanje zataknjenih kartičnih stornacij. |
| `STORNOPOSVIRTUAL` | Universal | `D/N (N)` | Omogoči storno računa s kartičnim plačilom brez pošiljanja zahteve na POS terminal. | Opozorilo: operater mora v tem primeru storno na POS terminalu izvesti ročno! |
| `STORNORAZLOGVR` | Universal | `D/N (N)` | Pri brisanju/stornu posamezne vrstice naročila mora operater izbrati razlog. | Dopolnjuje RAZLOGSTORNO (ki velja za celoten račun). |
| `TBDONATORON` | Universal | `D/N (N)` | Omogoča vnos podatkov donatorja ob unovčenju turističnega bona. | Zgodovinski parameter za slovenske turistične bone (BON21); običajno N. |
| `THREADIZPIS` | Universal | `D/N (N)` | Vmesnik med izpisom računa ostane odziven. | Tehnični parameter za Delphi niti; vklopi samo po testiranju stabilnosti na napravi. |
| `THREADNAROCILO` | Universal | `D/N (N)` | Vmesnik med pošiljanjem naročila ostane odziven. | Tehnični parameter za Delphi niti. |
| `THREADODPRTIIZPISANI` | Universal | `D/N (N)` | Seznam računov se osvežuje v ozadju brez zamrzovanja zaslona. | Tehnični parameter za Delphi niti. |
| `THREADSTORNO` | Universal | `D/N (N)` | Postopek storna teče v ozadju. | Tehnični parameter za Delphi niti. |
| `THREADT` | Universal | `D/N (N)` | Brez neposrednega vpliva na delo operaterja. | Interni tehnični parameter za upravljanje niti v Delphi aplikaciji. |
| `THREADVSE` | Universal | `D/N (N)` | Zmanjša kratke zastoje vmesnika pri komunikaciji s strežnikom. | Tehnični parameter za Delphi niti; ob težavah s sinhronizacijo nastavi N. |
| `TIPKAGOTOVINA` | Universal | `D/N (D)` | Prikaže hitro tipko za takojšnje gotovinsko plačilo računa. | Privzeto D; nastavi N na brezgotovinskih prodajnih mestih. |
| `TISKAMTEXT` | Universal | `D/N (N)` | Račun se tiska kot besedilo namesto grafične slike (hitrejši izpis). | Uporabi na starejših tiskalnikih ali pri težavah z grafičnim izpisom. |
| `TISKANJEINICIALKE` | Universal | `D/N (N)` | Na izpisanem računu se pod "Stregel vas je" izpišejo samo inicialke operaterja. | Uporabi za večjo zasebnost zaposlenih (GDPR) na izpisanih računih. |
| `TURBONIAKTIVNI` | Universal | `D/N (N)` | Omogoči vnos in unovčenje turističnih bonov pri plačilu računa. | Zgodovinski parameter (BON21); v produkciji običajno N. |
| `TURBONIMINZNESEK` | Universal | `znesek (0)` | Blagajna ne dovoli koriščenja turističnega bona pod nastavljenim zneskom. | Velja samo pri TURBONIAKTIVNI=D. |
| `TURBONINIVO1OK` | Universal | `seznam ID-jev (npr. 1,2,5)` | Turistični bon je mogoče uporabiti samo za artikle iz dovoljenih blagovnih skupin. | Vnesi NIVO1_ID-je ločene z vejico; velja pri TURBONIAKTIVNI=D. |
| `UPOSTEVAMZGORAJSPODAJ` | Universal | `D/N (N)` | Prilagodi prikaz/upoštevanje zgornjega in spodnjega območja na zaslonu. | Specifična nastavitev postavitve; privzeto N. |
| `VALUTID` | Universal | `TID številka (91035)` | Omogoča identifikacijo blagajne pri plačilih z mobilno denarnico Valú. | POPRAVEK (stari docx napačno "ID valute"): to je Valú Terminal ID (Telekom Slovenije), privzeto 91035; nastavi na napravi! |
| `VIDNIVSIRACUNI` | Universal | `D/N (D)` | Določa, ali uporabnik vidi vse račune ali samo svoje. | V novih verzijah to nadomešča uporabniška prioriteta "Vidi vse račune". |
| `VNOSCENEZAVSE` | Universal | `D/N (D)` | Omogoča operaterju ročni vnos cene pri artiklih (pri N je ročni vnos cene zaklenjen). | Privzeto D; nastavi N za preprečevanje ročnega spreminjanja cen. |
| `VRACILONUM` | Universal | `D/N (N)` | Ob gotovinskem plačilu odpre numerično tipkovnico za vnos prejetega zneska in prikaz vračila. | Zelo uporabno za operaterje pri gotovinskem poslovanju. |
| `WSRECONNECT` | Universal | `D/N (N)` | Ob kratki prekinitvi Wi-Fi blagajna samodejno obnovi povezavo s strežnikom. | Priporočeno D na mobilnih Android napravah z nestabilnim Wi-Fi signalom. |
| `ZAMENJAVAMARKEREDIT` | Universal | `D/N (N)` | Pri prenosu/zamenjavi mize lahko operater prosto vpiše nov naziv markerja. | Deluje v kombinaciji z ZAMENJAVAMARKERMIZE=D. |
| `ZAMENJAVAMARKERMIZE` | Universal | `D/N (N)` | Operater lahko premakne odprt račun na drugo mizo ali spremeni marker računa. | Priporočeno D v gostinstvu, kjer se gostje pogosto presedajo. |
| `ZAMUDAMINUTE` | Universal | `minute (30)` | Določa, na koliko minut se obračunava zamudnina ob prekoračitvi časa v bazenu/wellnessu. | Privzeto 30 minut; uporablja se v modulih Metra in e-denar. |

## 2. Windows parametri (Delphi Windows blagajna) (59)

| Parameter | Platforma | Vrednosti (privzeto) | Opis za operaterja (kasa) | Komentar za administratorja |
|---|---|---|---|---|
| `BAZENI` | Windows | `D/N (N)` | Vklopi funkcije za izdajo, preverjanje in obračun bazenskih/wellness kart. | Avtomatsko nastavi METRAAKTIVNA=D (razen če jo METRAAKTIVNA=N izrecno izklopi). |
| `BREZVIRTUALKEYBOARD` | Windows | `D/N (N)` | Zaslonska tipkovnica se ne odpira samodejno (za blagajne s fizično tipkovnico). | POPRAVEK: v Delphi se bere samo na Windows; nastavi D na PC blagajnah s fizično tipkovnico (na napravi). |
| `BRISIPLACILAZAWINDOWS` | Windows | `seznam ID-jev (npr. 1,2,3)` | Našteti načini plačil se na Windows blagajni ne prikažejo v izboru plačil. | Vnesi PLACILO_ID-je ločene z vejico (npr. da skriješ mobilna plačila na PC). |
| `ECRDEBUG` | Windows | `D/N (N)` | Brez vpliva na delo operaterja. | Vklopi podrobno beleženje komunikacije z ECR POS terminalom za diagnostiko. |
| `ECRIP` | Windows | `IP naslov (npr. 192.168.1.50)` | Brez vpliva na delo operaterja (povezava s kartičnim terminalom). | OBVEZNO nastavi samo na posamezni napravi (Mobile -> Naprave)! |
| `ECRPAY` | Windows | `D/N (N)` | Ob kartičnem plačilu blagajna samodejno pošlje znesek na povezan ECR POS terminal. | Avtomatsko izklopi ICEPOS; dodatno nastavi ECRIP in ECRPORT na napravi. |
| `ECRPAY262` | Windows | `D/N (D)` | Brez vpliva na delo operaterja. | Privzeto D (najnovejši ECR protokol); nastavi N samo za starejše terminale. |
| `ECRPORT` | Windows | `številka porta (npr. 3000)` | Brez vpliva na delo operaterja. | Nastavi na posamezni napravi skladno s konfiguracijo POS terminala. |
| `ECRPRINT` | Windows | `D/N (N)` | Bančni slip po ECR transakciji se natisne na tiskalniku blagajne. | Nastavi D, kadar ECR POS terminal nima lastnega tiskalnika. |
| `ECRREFUND` | Windows | `D/N (N)` | Operater lahko izvede vračilo sredstev na kartico (refund) prek ECR terminala. | Zahteva omogočeno funkcijo refund na strani banke/terminala. |
| `ECRRRNMESTO` | Windows | `število (34)` | Brez vpliva na delo operaterja. | Privzeto 34; prilagodi samo po navodilu ponudnika POS protokola. |
| `ECRSTORNO` | Windows | `D/N (N)` | Ob stornu računa blagajna sproži storno kartičnega plačila na ECR terminalu. | Uskladi s pravicami operaterjev za storno računov. |
| `ECRZABA` | Windows | `D/N (N)` | Brez vpliva na delo operaterja. | Nastavi D samo za POS terminale Zagrebačke banke (Hrvaška). |
| `EDENAR` | Windows | `D/N (N)` | Omogoča plačevanje, polnjenje in branje stanja na e-denar karticah/zapestnicah. | Windows modul za wellness/bazenske sisteme z e-denarjem. |
| `EKRAN1280` | Windows | `D/N (N)` | Okno blagajne se prikaže v velikosti 1280x720 namesto čez celoten zaslon. | POPRAVEK: v Delphi se bere samo na Windows; nastavi na napravi po potrebi. |
| `HIDPRIJAVA` | Windows | `D/N (N)` | Operater se prijavi v Windows blagajno s prislonitvijo RFID kartice/obeska. | Zahteva USB HID RFID čitalnik (emulacija tipkovnice); nastavi na napravi. |
| `HIDPRIJAVAFS` | Windows | `D/N (N)` | Omogoča prijavo z RFID kartico tudi na celozaslonskem prijavnem oknu. | Avtomatsko vklopi tudi HIDPRIJAVA; nastavi na napravi. |
| `HITRETIPKE5X5` | Windows | `D/N (N)` | Na Windows blagajni prikaže 25 hitrih tipk na stran (mreža 5x5). | Uporabi na večjih zaslonih na dotik za več hitrih tipk brez listanja. |
| `ICEPOS` | Windows | `D/N (N)` | Poveže blagajno s kartičnim terminalom prek vmesnika ICE5500. | Samodejno se izklopi, če sta vklopljena SIXPAY=D ali ECRPAY=D; nastavi na napravi. |
| `METRAAKTIVNA` | Windows | `D/N (D)` | Omogoča branje in programiranje Metra zapestnic/kart pri prodaji vstopnic. | Privzeto D (ob BAZENI=D); nastavi N za izklop Metra komunikacije na tej blagajni. |
| `METRAAREACODE` | Windows | `koda (npr. 1,2)` | Na blagajni prikazuje trenutno zasedenost bazena/savn za izbrano območje. | Vnesi Area Code iz Metra strežnika. |
| `METRACITALEC` | Windows | `D/N (N)` | Omogoča branje in zapisovanje Metra RFID medijev na namiznem čitalcu. | Nastavi D na napravi, ki ima priključen Metra čitalec. |
| `METRADEVICE` | Windows | `ID (550)` | Brez vpliva na delo operaterja. | Privzeto 550; nastavi na posamezni napravi po konfiguraciji Metra sistema. |
| `METRAHEXTODEC` | Windows | `D/N (N)` | Brez vpliva na delo operaterja. | Nastavi D, če čitalec vrača HEX številko kartice, Metra pa pričakuje decimalno. |
| `METRAISSUECOUNT` | Windows | `število` | Brez vpliva na delo operaterja. | Nastavi po specifikaciji Metra integracije na lokaciji. |
| `METRALOG` | Windows | `D/N (N)` | Brez vpliva na delo operaterja. | Vklopi začasno za diagnostiko težav pri komunikaciji z Metra strežnikom. |
| `METRAPOS` | Windows | `številka (1)` | Brez vpliva na delo operaterja. | Privzeto 1; nastavi unikatno številko POS na posamezni napravi. |
| `METRAQRKODA` | Windows | `D/N (N)` | Namesto RFID zapestnice blagajna natisne vstopnico s QR kodo za Metra vrtiljak. | Vklopi na blagajnah s QR vstopnicami za bazene. |
| `METRASTORNOKONTROLA` | Windows | `D/N (N)` | Blagajna pred stornom vstopnice preveri, ali je gost že vstopil v bazen. | Priporočeno D za preprečevanje zlorab pri storniranju uporabljenih kart. |
| `METRATIMEOUT` | Windows | `ms (5000)` | Določa, koliko časa blagajna čaka na odgovor Metra strežnika pred opozorilom. | Privzeto 5000 ms (5 sekund). |
| `METRAURL` | Windows | `URL (http://127.0.0.1:6781/)` | Brez vpliva na delo operaterja. | Privzeto http://127.0.0.1:6781/; nastavi na napravi, če Metra teče na drugem naslovu. |
| `METRAUSER` | Windows | `ID (2)` | Brez vpliva na delo operaterja. | Privzeto 2; nastavi po konfiguraciji Metra strežnika. |
| `METRAUSERDATA` | Windows | `besedilo (xyz)` | Brez vpliva na delo operaterja. | Privzeto xyz; nastavi po navodilu Metra administratorja. |
| `METRAWBCCODE` | Windows | `koda` | Brez vpliva na delo operaterja. | Vnesi WBC kodo iz Metra konfiguracije. |
| `POSICEBREZSLIP` | Windows | `D/N (N)` | Brez tiskanja slipa prek ICEPOS vmesnika. | Specifika za Savo (RS232 DLL, kjer se KUPEC_ID polni prek DB triggerja). |
| `POSICEPRINT` | Windows | `D/N (N)` | Tiska bančni slip prek blagajniškega tiskalnika za ICEPOS. | Nastavi D, če ICEPOS terminal ne tiska lastnih slipov. |
| `SIX2ACTIVE` | Windows | `D/N (N)` | Brez vpliva na delo operaterja. | Vklopi za novejšo generacijo SixPay/Worldline TIM API povezave. |
| `SIXCDLL` | Windows | `D/N (N)` | Brez vpliva na delo operaterja. | Nastavi D za neposredno povezavo prek TimApi.dll; po potrebi nastavi SIXCDLLPATH. |
| `SIXCDLLPATH` | Windows | `pot do mape` | Brez vpliva na delo operaterja. | Vnesi pot do mape s TimApi.dll (npr. C:\Six\), če ni v mapi programa; nastavi na napravi. |
| `SIXNAPITNINE` | Windows | `D/N (D)` | SixPay terminal ob kartičnem plačilu gostu ponudi vnos napitnine. | Privzeto D; nastavi N, če ne želite vprašanja za napitnino na terminalu. |
| `SIXPAY` | Windows | `D/N (N)` | Blagajna ob kartičnem plačilu samodejno pošlje znesek na SixPay POS terminal. | Avtomatsko izklopi ICEPOS; nastavi SIXTERMINALIDIP, SIXPOSID in SIXUSERID na napravi. |
| `SIXPAYPRINT` | Windows | `D/N (N)` | Bančni slip se natisne na tiskalniku blagajne (za terminale brez tiskalnika). | Nastavi D, kadar POS terminal nima lastnega tiskalnika. |
| `SIXPAYRESET` | Windows | `D/N (N)` | Ob težavah ali zagonu izvede ponastavitev povezave s SixPay terminalom. | Uporabi pri terminalih, ki zahtevajo ekspliciten reset seje. |
| `SIXPAYSTORNO` | Windows | `D/N (N)` | Omogoči storno kartičnega plačila neposredno prek SixPay POS terminala (s kartico). | Uskladi s pravicami operaterjev za storno. |
| `SIXPAYTHREAD` | Windows | `D/N (N)` | Blagajna med čakanjem na POS terminal ostane odzivna. | Tehnični parameter za SixPay komunikacijo. |
| `SIXPOSID` | Windows | `oznaka do 6 znakov (npr. M6)` | Brez vpliva na delo operaterja. | Največ 6 znakov (daljše se odreže); obvezno nastavi na posamezni napravi. |
| `SIXTERMINALIDIP` | Windows | `IP:Port (npr. 192.168.0.1:7784)` | Brez vpliva na delo operaterja. | OBVEZNO nastavi samo na posamezni napravi (Mobile -> Naprave)! |
| `SIXUSERID` | Windows | `številka (npr. 9999)` | Brez vpliva na delo operaterja. | Vnesi uporabniški ID za TIM API (pogosto 9999). |
| `STORNOPOSICE` | Windows | `D/N (N)` | Omogoči pošiljanje zahteve za storno na ICEPOS terminal. | Praviloma N (izklopljeno), razen na izrecno željo. |
| `TENZORGAT` | Windows | `D/N (N)` | Omogoči povezavo blagajne s sistemom kontrole pristopa Tenzor GAT. | Dodatno nastavi TENZORIP, TENZORPORT in TENZORMID na napravi. |
| `TENZORIP` | Windows | `IP naslov` | Brez vpliva na delo operaterja. | Nastavi na posamezni napravi (Mobile -> Naprave). |
| `TENZORLOG` | Windows | `D/N (N)` | Brez vpliva na delo operaterja. | Vklopi začasno za diagnostiko Tenzor povezave. |
| `TENZORMID` | Windows | `oznaka (MIF)` | Brez vpliva na delo operaterja. | Privzeto MIF; uskladi s Tenzor nastavitvami. |
| `TENZORPORT` | Windows | `številka porta` | Brez vpliva na delo operaterja. | Nastavi na posamezni napravi skupaj s TENZORIP. |
| `TENZORZAMUDNINA` | Windows | `vrednost/šifra` | Določa obravnavo zamudnine pri izhodu prek Tenzor sistema. | Vnesi vrednost po konfiguraciji Tenzor bazenskega sistema. |
| `TIPQRKODE` | Windows | `1, 2 ali 3 (1)` | Zagotavlja berljiv izpis FURS QR kode na papirnem računu. | 1 = Epson novi, 2 = Star SP100, 3 = Grafika Epson TMIII; nastavi na napravi! |
| `WEBNAROCILA` | Windows | `D/N (N)` | Gumb za osvežitev računov omogoča tudi prenos spletnih naročil na blagajno. | Vklopi samo na blagajnah, ki obdelujejo spletna naročila. |
| `WINDOWSDOUBLECLICK` | Windows | `D/N (N)` | V ceniku se artikel doda na račun z dvojnim klikom (pri N z enojnim klikom). | POPRAVEK: v Delphi se bere samo na Windows; nastavi N za zaslone na dotik, D za miško. |
| `WINDOWSPRINTER` | Windows | `D/N (N)` | Računi se tiskajo na tiskalnik, nameščen v sistemu Windows (namesto Bluetooth). | Na Windows blagajnah obvezno D (izklopi BlueToothPrint); ime tiskalnika nastavi na napravi. |

## 3. Android / iOS parametri (RosKasa Android in Delphi Mobile) (38)

| Parameter | Platforma | Vrednosti (privzeto) | Opis za operaterja (kasa) | Komentar za administratorja |
|---|---|---|---|---|
| `ANDROIDNET2X` | Android/iOS | `D/N (N)` | Zmanjša lažna opozorila o izpadu omrežja pri slabšem Wi-Fi signalu. | Nastavi D na napravah s pogostim preklapljanjem Wi-Fi dostopnih točk. |
| `ANDROIDNETTCP` | Android/iOS | `IP naslov (8.8.8.8)` | Brez vpliva na delo operaterja. | Privzeto 8.8.8.8; v zaprtih lokalnih omrežjih brez interneta nastavi lokalni IP strežnika! |
| `ANDROIDNETTCPPORT` | Android/iOS | `port (53)` | Brez vpliva na delo operaterja. | Privzeto 53; če uporabiš lokalni IP v ANDROIDNETTCP, nastavi odprt port strežnika (npr. 80/443). |
| `ANDROIDNFCIZKLOP` | Android/iOS | `D/N (N)` | Onemogoči prijavo z NFC kartico na tej Android napravi. | POZOR (razlika Delphi vs. Java): v RosKasa Java D = izklopi NFC; v starem Delphi je D = vklopi NFC! |
| `BRISIPLACILAZAANDROID` | Android/iOS | `seznam ID-jev (npr. 1,2,3)` | Našteti načini plačil se na Android napravi ne prikažejo. | POPRAVEK: v Delphi je samo Android/iOS; vnesi PLACILO_ID-je ločene z vejico. |
| `FORCETABLETSCREEN` | Android/iOS | `D/N (N)` | Tudi na telefonu prikaže razširjen tablični vmesnik z več hitrimi tipkami. | POPRAVEK: v Delphi je samo Android/iOS; nastavi na napravi z večjim zaslonom. |
| `HTFONTANDROID` | Android/iOS | `velikost pisave (0)` | Poveča ali zmanjša črke na gumbih hitrih tipk za boljšo berljivost. | 0 = privzeta velikost; vnesi npr. 12, 14, 16 glede na zaslon naprave. |
| `KBPSLIMIT` | Android/iOS | `število (0)` | Brez neposrednega vpliva na delo operaterja. | Privzeto 0 (brez omejitve); uporabi le pri specifičnih omrežnih omejitvah. |
| `KOREKCIJAGUMBMIZE` | Android/iOS | `0, 1 ali 2 (0)` | Popravi poravnavo gumbov miz, če je na napravi odrezan desni rob. | POPRAVEK: v Delphi je samo Android/iOS; nastavi na posamezni napravi po potrebi. |
| `NAPITNINAPOS` | Android/iOS | `D/N (D)` | Gost vnese napitnino neposredno v plačilni aplikaciji (TapOn/SoftPOS). | Privzeto D; samodejno se izklopi, če je NAPITNINAROS=D. |
| `NAPITNINAROS` | Android/iOS | `D/N (N)` | Operater vnese napitnino v RosKasa pred zagonom kartičnega plačila. | Nastavitev D samodejno izklopi NAPITNINAPOS. |
| `OBRACUNANDROID` | Android/iOS | `D/N (N)` | Omogoča zagon dnevnega obračuna neposredno z mobilne Android blagajne. | Privzeto N; za izvedbo mora imeti uporabnik tudi prioriteto "Lahko požene obračun". |
| `PAYTENA` | Android/iOS | `D/N (N)` | Omogoča brezstično kartično plačevanje na Android napravi prek Payten aplikacije. | Izključuje se s SIXTAP=D; dodatno preveri PAYTENAROSPACKAGE in PAYTENAACTIVITYMAIN. |
| `PAYTENAACTIVITIES` | Android/iOS | `ime razreda` | Brez vpliva na delo operaterja. | Privzeto com.payten.nlb.slovenia.activities.SplashActivity; spremeni le za drugo banko. |
| `PAYTENAACTIVITYMAIN` | Android/iOS | `ime paketa` | Brez vpliva na delo operaterja. | Privzeto com.payten.nlb.slovenia; prilagodi za druge Payten bančne pakete. |
| `PAYTENAPIN` | Android/iOS | `PIN niz (npr. 1234)` | Brez vpliva na delo operaterja (samodejno posredovanje PIN-a v Payten). | POPRAVEK (stari docx napačno D/N): v kodi je to besedilni niz (PIN koda), ne D/N! |
| `PAYTENAROSPACKAGE` | Android/iOS | `ime paketa` | Zagotavlja pravilen povratek v blagajno po zaključenem plačilu v Payten. | Za RosKasa Android: si.ros.RosKasa (v starem Delphi: si.ros.RosKasaLight2). |
| `PAYTENASTORNO` | Android/iOS | `D/N (N)` | Omogoča storno kartične transakcije neposredno prek Payten aplikacije. | Deluje pri PAYTENA=D. |
| `PRINTEROPTIPOS32` | Android/iOS | `ime BT tiskalnika (InnerPrinter)` | Omogoča tiskanje na vgrajeni termični tiskalnik mobilne blagajne. | POPRAVEK: v Delphi je Android/iOS; za OptiPos/Sunmi vnesi InnerPrinter (nastavi na napravi). |
| `RECOVERTAPON` | Android/iOS | `D/N (N/avto pri WPI 2.x)` | Če se povezava med kartičnim plačilom prekine, blagajna preveri zadnjo transakcijo v TapOn. | Avtomatsko se vklopi pri SIXTAPWPI_VERSION 2.x (in nastavi WPI 2.2); priporočeno D. |
| `SIXTAP` | Android/iOS | `D/N (N)` | Omogoča brezstično kartično plačevanje na Android napravi prek Worldline TapOn aplikacije. | Avtomatsko izklopi ICEPOS, SIXPAY in PAYTENA. |
| `SIXTAPPRINT` | Android/iOS | `D/N (N)` | Po kartičnem plačilu prek TapOn natisne bančni slip na tiskalniku blagajne. | Uskladi s PRINTAMSLIPNARACUN (brez rezanja med računom in slipom). |
| `SIXTAPSTATUS` | Android/iOS | `D/N (N)` | Prikazuje status povezave/transakcije Worldline TapOn. | RosKasa Android podpira SIXTAP_STATUS in SIXTAPSTATUS. |
| `SIXTAPSTORNO` | Android/iOS | `D/N (N)` | Omogoča storno kartičnega plačila prek aplikacije Worldline TapOn. | Uskladi s SIXTAPSTORNOZADNJI in pravicami operaterjev. |
| `SIXTAPSTORNOZADNJI` | Android/iOS | `D/N (N)` | Omeji kartični storno v TapOn izključno na zadnjo izvedeno transakcijo. | Varnostna omejitev pri SIXTAPSTORNO=D. |
| `SIXTAPWPI_VERSION` | Android/iOS | `verzija (npr. 2.2)` | Brez vpliva na delo operaterja. | Pri verziji 2.x (npr. 2.1, 2.2) samodejno vklopi RECOVERTAPON=D. |
| `SIXTAP_AUTO_LAST` | Android/iOS | `D/N (N)` | Ob vrnitvi iz TapOn brez odgovora blagajna sama preveri izid zadnje transakcije. | Uporabi skupaj s SIXTAP=D in WPI 2.2 za zanesljivo knjiženje plačil. |
| `SIXTAP_DEBUG` | Android/iOS | `D/N (N)` | Brez vpliva na delo operaterja. | Vklopi začasno ob diagnostiki TapOn intentov in JSON odgovorov. |
| `SIXTAP_FORMAT` | Android/iOS | `format (npr. JSON)` | Brez vpliva na delo operaterja. | Pusti prazno za privzeti format ali nastavi po navodilu Worldline integracije. |
| `SIXTAP_MANUAL_LAST` | Android/iOS | `D/N (N)` | Če TapOn ne vrne odgovora, operater s klikom na tipko Tap On preveri zadnjo transakcijo. | Ob težavah "Test tiskanja" počisti shranjen SESSION_ID; glej komentar v globals.pas. |
| `SIXTAP_STATUS` | Android/iOS | `D/N (N)` | Prikaže dodatne informacije o statusu TapOn transakcije. | RosKasa Android parameter za nadzor stanja TapOn. |
| `TAPONRECOVERINTENT` | Android/iOS | `D/N (N)` | Izboljša obnovitev rezultata plačila, če Android zapre aplikacijo v ozadju. | Nastavi D na novejših Android napravah (izklopi stari intent recovery). |
| `TAPONRECOVERLOGOUT` | Android/iOS | `D/N (N)` | Po uspešni obnovitvi prekinjene TapOn transakcije se operater samodejno odjavi. | Varnostna nastavitev za skupne naprave. |
| `TIMEOUTCONNECT` | Android/iOS | `ms (10000)` | Določa, koliko sekund aplikacija čaka na povezavo s strežnikom pred napako. | Privzeto 10000 ms (10 s); na slabem Wi-Fi lahko povečaš na 15000 ms. |
| `TIMEOUTRECEIVE` | Android/iOS | `ms (30000)` | Določa, koliko časa aplikacija čaka na odgovor strežnika (npr. pri obračunu ali FURS). | Privzeto 30000 ms (30 s). |
| `TIMEOUTSEND` | Android/iOS | `ms (20000)` | Določa največji čas pošiljanja podatkov na strežnik. | Privzeto 20000 ms (20 s). |
| `TIMERENABLEEKRAN` | Android/iOS | `ms (10000)` | Preprečuje trajno zamrznitev gumbov, če se strežniški klic zatakne. | Privzeto 10000 ms (10 s); po tem času se zaslon samodejno ponovno omogoči. |
| `TISKANJEPAVZA` | Android/iOS | `D/N (D)` | Med izpisom kopije ali slipa se blagajna ustavi in počaka na potrditev za trganje papirja. | V Java privzeto D (v Delphi privzeto N, zato vedno eksplicitno nastavi D ali N na napravi). |

## 4. AI glasovno naročanje (RosKasa Android) (7)

| Parameter | Platforma | Vrednosti (privzeto) | Opis za operaterja (kasa) | Komentar za administratorja |
|---|---|---|---|---|
| `AI_ENABLED` | RosKasa Android | `D/N (N)` | Na zaslonu naročil prikaže gumb za glasovno narekovanje naročil (AI asistent). | Zahteva veljaven AI_GEMINI_API_KEY in dovoljenje za mikrofon na Android napravi. |
| `AI_GEMINI_API_KEY` | RosKasa Android | `API ključ` | Brez vpliva na delo operaterja (skriti tehnični ključ). | Vnesi veljaven Gemini API ključ; hrani ga varno (zaupen podatek!). |
| `AI_GEMINI_MODEL` | RosKasa Android | `ime modela (gemini-3.8-flash)` | Brez vpliva na delo operaterja. | Privzeto gemini-3.8-flash; omogoča menjavo modela brez posodobitve APK. |
| `AI_LANG` | RosKasa Android | `auto / sl / en (auto)` | Določa, v katerem jeziku natakar narekuje naročila AI asistentu. | Privzeto auto (samodejna zaznava); za najboljšo natančnost v SLO lokalu nastavi sl. |
| `AI_LIVE_AUDIO_MODE` | RosKasa Android | `vad / push / live_ws (vad)` | vad = samodejno zazna pavzo govora; push = drži za govor; live_ws = neprekinjen tok. | Privzeto vad (najbolj zanesljivo v hrupnem lokalu in na Wi-Fi). |
| `AI_TTS_ENABLED` | RosKasa Android | `D/N (D)` | AI asistent na glas potrdi prepoznano naročilo ali zastavi kratko vprašanje. | Privzeto D; nastavi N v hrupnem okolju ali brez slušalke. |
| `AI_VAD_SILENCE_MS` | RosKasa Android | `350–5000 ms (700)` | Določa, koliko milisekund tišine pomeni, da je natakar končal narekovanje. | Privzeto 700 ms (dovoljeno 350–5000 ms); povečaj (npr. 1200 ms), če prekinja prehitro. |

## 5. Zastareli ali preseljeni parametri (iz stare dokumentacije) (4)

| Parameter | Platforma | Vrednosti (privzeto) | Opis za operaterja (kasa) | Komentar za administratorja |
|---|---|---|---|---|
| `SLIPPOSICE` | Windows (zastarelo) | `D/N` | Parameter v trenutni verziji aplikacije ni več v uporabi. | Nadomeščeno s POSICEPRINT / POSICEBREZSLIP; odstrani iz MOBINI. |
| `TABFUNKCIJE` | Universal (zastarelo) | `D/N` | Parameter v trenutni verziji aplikacije ni več v uporabi. | Ne bere se več v globals.pas niti v Globals.java; lahko odstraniš iz MOBINI. |
| `TIPKE_POS_ID` | Universal (MobileSetup) | `ID` | Določa komplet hitrih tipk prodajnega mesta. | Primarno polje v tabeli MobileSetup; v MOBINI se kot fallback bere POMTIPKE_POS_ID. |
| `VKR` | Universal (prioriteta) | `D/N` | Uporaba vezane knjige računov je odvisna od pravice uporabnika. | Ne bere se iz MOBINI; nastavi prek prioritete "Vezana knjiga računov (VKR)". |

## 6. Podprte uporabniške prioritete (program Prioritete)

Te pravice se ne nastavljajo v `MOBINI`, ampak po uporabnikih v programu **Prioritete**:

| Prioriteta | Opis za operaterja in administratorja |
|---|---|
| `Lahko dela s kaso` | Omogoči osebi prijavo in delo z mobilno/PC blagajno. |
| `Vidi vse račune` | Oseba vidi vse račune na prodajnem mestu (ne samo svojih) in zanjo ne velja `IZPISANIVIDNIDO`. |
| `Vidi Vsa Narocila` | Oseba vidi vsa odprta naročila na prodajnem mestu. |
| `Lahko stornira račun` | Oseba lahko izvede storno zaključenega računa. |
| `Lahko stornira pozicijo računa` | Oseba lahko briše posamezno vrstico na odprtem računu. |
| `Stornira poslano naročilo` | Oseba lahko stornira že poslano naročilo v kuhinjo/šank. |
| `Lahko briše pozicije plačil` | Oseba lahko briše vnesena plačila na računu pred zaključkom. |
| `Preprečim urejanje pozicij pri stornaciji računa` | T.i. "natakarski" storno: blagajna iz storno računa samodejno naredi nov račun brez možnosti urejanja pozicij. |
| `Lahko ponovno izpiše račun` | Oseba lahko ponovno izpiše račun (tudi prek omejitve `MAXIZPISOVRACUNA`). |
| `Ponovno izpiše lep račun` | Oseba lahko ponovno izpiše račun v razširjeni/lepi obliki. |
| `Lahko požene obračun` | Oseba lahko požene dnevni obračun na blagajni (glej tudi `OBRACUNDOVOLJEN` in `OBRACUNANDROID`). |
| `Izvede kontrolni obračun` | Oseba lahko izvede vmesni kontrolni obračun brez zaključka dneva. |
| `Izvede finančni pregled` | Oseba ima vpogled v osnovni finančni pregled. |
| `Izvede kompleten finančni pregled` | Oseba ima vpogled v celoten finančni pregled prodajnega mesta. |
| `Vezana knjiga računov (VKR)` | Omogoča vnos računov iz vezane knjige računov (nadomešča stari `MOBINI` parameter `VKR`). |
| `Lahko preklopi cenik` | Oseba lahko ročno preklaplja med Ceno 1 in Ceno 2 (če ni vklopljen `CENA2PREKLOPOFF=D`). |
| `Izpis računa-popust` | Omogoča dodeljevanje popusta pri izpisu računa. |
| `Knjigovodski storno (minus količina)` | Dovoli vnos negativne količine na računu. |
| `Ima vpogled v trenutne zaloge` | Omogoča vpogled v trenutne zaloge artiklov. |
| `Ima vpogled v končne zaloge` | Omogoča vpogled v končne zaloge artiklov. |
| `Ima vpogled v kronologijo` | Omogoča vpogled v kronološki dnevnik dogodkov. |
| `Uporaba CRM sistema` | Omogoča delo s CRM funkcijami na blagajni (glej tudi `CRMAKTIVEN`). |
| `Ročna izbira kartice dobroimetja/malice` | Dovoli ročno izbiro kartice dobroimetja ali malic. |
| `Dovoljen ročen vnos CMP KARTICE` | Dovoli ročni vnos številke CMP kartice. |
