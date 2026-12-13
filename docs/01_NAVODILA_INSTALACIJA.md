# Navodila za namestitev in prvo nastavitev — RosKasa Android (`C:\GeminiCli\RosKasa`)

Mobilna POS blagajna **RosKasa** deluje na napravah Android (telefoni, tablice, Android POS terminali s tiskalnikom ali zunanjim Bluetooth ESC/POS tiskalnikom) in komunicira s centralnim SOAP servisom ROS.

---

## 1. Sistemske zahteve na napravi Android
- **Android OS:** Android 8.0 (API 26) ali novejši (32-bit ali 64-bit)
- **Omrežje:** stabilna Wi-Fi ali mobilna povezava do strežnika SOAP (`RosKasa_ceniki_wsdl.wsdl`)
- **Tiskalnik:** vgrajen termični tiskalnik (POS terminal) ali seznanjen zunanji Bluetooth ESC/POS tiskalnik (RFCOMM SPP)
- **Opcijsko (kartična plačila SoftPOS):** nameščena aplikacija **Payten** ali **WorldLine / SixTap** na isti napravi

---

## 2. Namestitev aplikacije (APK)
1. Prenesite zadnjo podpisano APK datoteko (`RosKasa-*.apk`) na Android napravo (prek USB, interne povezave ali MDM orodja).
2. Na napravi omogočite namestitev iz neznanih virov (*Nastavitve → Aplikacije → Namesti neznane aplikacije*).
3. Zaženite `.apk` in potrdite **Namesti**.
4. Ob prvem zagonu dovolite zahtevana dovoljenja:
   - **Bluetooth / Naprave v bližini** (za povezavo s termičnim tiskalnikom),
   - **Kamera** (opcijsko za branje QR / črtnih kod in darilnih bonov),
   - **NFC** (opcijsko za prijavo natakarjev z RFID/NFC kartico).

---

## 3. Povezava na SOAP strežnik in registracija naprave (`MOBILESETUP`)
Pred prvim zagonom mora biti naprava (`MOBILE_ID`) vpisana in aktivirana v centralni bazi (prek **ROS Web Šifranti → Mobile → Setup / Aktivacija** ali Delphi `FormMobileSetup`):

1. Odprite **RosKasa** → na prijavnem zaslonu odprite **Nastavitve povezave**.
2. Vnesite:
   - **URL SOAP strežnika:** npr. `http://<streznik>:<port>/soap/IRosKasa` (ali HTTPS naslov pri stranki),
   - **Mobile ID (`mobileId`):** šifra blagajne iz tabele `MOBILESETUP`.
3. Prijavite se z uporabniškim imenom in geslom natakarja (`OSEBJE`) → aplikacija prek `getOsebaToken` pridobi žeton (`token`) in prek `getAppConfig` samodejno naloži:
   - podatke podjetja, prodajno mesto in davčne stopnje,
   - nastavitve iz `MOBINI` (glejte podroben katalog parametrov v [NAVODILA_KASA_MOBINI.MD](./NAVODILA_KASA_MOBINI.MD)),
   - cenik (`getCenik`), hitre tipke (`getHitreTipke`) in mize (`getMize`).

---

## 4. Nastavitev Bluetooth tiskalnika
1. V sistemskih nastavitvah Androida (**Nastavitve → Bluetooth**) seznanite (*Pair*) termični tiskalnik (običajen PIN: `0000` ali `1234`).
2. V **RosKasa → Nastavitve tiskalnika** izberite seznanjen tiskalnik (ali ga določite v bazi v `MOBILESETUP.PRINTER_RACUNI`).
3. Izvedite **Testni izpis** in preverite pravilnost slovenskih šumnikov (`č, š, ž`) ter FURS QR kode.

---

## 5. Hierarhija in vrstni red branja nastavitev `MOBINI`
Ob vsakem klicu `RosKasaSoapClient.getAppConfig` (ob zagonu, prijavi ali ročni osvežitvi šifrantov) ter ob branju lokalnega predpomnilnika (`AppPreferences` / `LocalCacheManager`) se parametri `MOBINI` nalagajo **zaporedno v 3 nivojih** (vsak naslednji nivo dopolni ali prepiše predhodnega):

1. **`MOBINI0` — `MOBILE_SETUP.MOBINI` za `MOBILE_SETUP_ID = 0`**  
   Globalne privzete nastavitve za vse blagajne (prebrane iz polja `<MOBINI0>` oz. z ločenim klicem `getAppConfig(0, token)` → `MobileSetup.MOBINI`, identično kot v Delphi `FormKasaMobile.pas`).
2. **`MOBINI` — `MOBILE_SETUP.MOBINI` za aktivni `MOBILE_SETUP_ID`**  
   Nastavitve aktivnega profila (`MOBILE_SETUP`), ki je pripet napravi.
3. **`MOBINI2` — `MOBILE.MOBINI` za konkretni `MOBILE_ID` (npr. `mobile_id = 6`)**  
   Specifične nastavitve posamezne fizične naprave (najvišja prioriteta).

**Pravilo praznih vrednosti (`"vrednost": ""`):**  
Prazne vrednosti v JSON ali INI zapisu `MOBINI` se vedno preskočijo (enako kot `if temps <> ''` v Delphi `MobIniRead`), zato prazna postavka v aktivnem `MOBILE_SETUP` ali `MOBILE.MOBINI` nikoli ne povozi nastavljene vrednosti z višjega nivoja ali privzete vrednosti v kodi.

---

## 6. Prioritete in privilegiji uporabnikov (Projekt `5` — Kasa)

### 6.1 Pravila preverjanja pravic (`Globals.osebiDovoljeno` in `MaxPopOseba`)
- **Strogo branje iz `PRIORITETE_PROJEKTOV` + `OsebaTp.Pravice` (brez obvoda `XXL`):**  
  Metoda `Globals.osebiDovoljeno(osebaId, caption)` (`Globals.isDovoljeno(caption)`) poišče `POZICIJA_ID` (1-based) v `PRIORITETE_PROJEKTOV` in preveri znak v nizu `OsebaTp.Pravice` na indeksu `POZICIJA_ID - 1` (`== '1'`). Polje `OSEBJE.PRIVILEGIJI = 'XXL'` ali `ODDELEK = 'ADMIN'` **ne zaobide** tabele prioritet (100-% skladno z Delphi `TdmGisOrder.OsebiDovoljeno`). Ob vsakem `getAppConfig` se sproti osveži tudi objekt trenutno prijavljene `tekocaOseba`.
- **Maksimalni ročni popust operaterja (`OSEBJE.PRIORITETA` → `Globals.getMaxPopOseba()`):**  
  Določa najvišji dovoljeni odstotek (`0..100 %`) ročnega popusta na celoten račun (`Popust 99` v `NarocilaFragment` / `PlacilaFragment` → `Popust99Dialog`) in na posamezno postavko (`RacpozicEditDialog`). Pri vrednosti **`0`** operater **nima pravice** do ročnega dodeljevanja popusta (`0 %`). Omejitve `MaxPopOseba` ne blokirajo prednastavljenih akcijskih kuponov (`TIP_AKCIJE = 3` ali plačilne metode `METODA = 26`).
- **Vloga osebe (`Globals.getVlogaOsebe()`):**  
  Nivo šefa (`>= 4`) se v aplikaciji prizna le, če ima oseba v prioritetah dejansko vklopljeno pravico **`Vidi vse račune` (`poz = 4`)** (ali `VIDNIVSIRACUNI = D` v `MOBINI`).
- **Dnevni obračun na Android napravi (kombinacija privilegija in `MOBINI`):**  
  Za izvedbo gumba **Obračun** v zavihku *Računi* (`RacuniFragment.izvediObracun`) morajo biti izpolnjeni pogoji:
  1. Oseba mora imeti v prioritetah vklopljeno pravico **`Lahko požene obračun` (`poz = 6`)**.
  2. V `MOBINI` (običajno v `MOBILE.MOBINI` za konkretni `mobile_id`) mora biti izrecno vklopljen **`OBRACUNANDROID = D`** (privzeto `false`).
  3. Splošno stikalo `OBRACUNDOVOLJEN` je privzeto `true` (v `MOBINI` ga ni treba dodajati; uporabi se le `OBRACUNDOVOLJEN = N`, če želimo obračun na blagajni v celoti onemogočiti).

### 6.2 Referenčna tabela vseh 30 prioritet (`PRIORITETE_PROJEKTOV`)

| Poz. | Naziv v bazi (`CAPTION`) | Konstanta v `PraviceConsts` | Status v `RosKasa` | Kje v kodi in kako se upošteva |
|---:|---|---|---|---|
| **1** | `Lahko stornira račun` | `SLahkoStorniraRacun` | **Aktivna** | `RacuniFragment` (seznam in predogled): dovoli storno zaključenega računa (`STATUS = 2` ali `4`). |
| **2** | `Lahko stornira pozicijo računa` | `SLahkoStorniraPozicijoRacuna` | *Nadomeščena s poz. 9* | V Delphi `FormKasaMobile.pas` jo takoj prepiše kontrola poz. 9 (`SStorniraPoslanoNarocilo`); neoddane vrstice (`POZICIJA_ID <= 0`) lahko briše vsak operater. |
| **3** | `Lahko briše pozicije plačil` | `SLahkoBrisePozicijePlacil` | **Aktivna** | `PlacilaFragment` (`btnBrisanje`): dovoli brisanje vnesenih plačil / popustov na še nezaključenem računu. |
| **4** | `Vidi vse račune` | `SVidiVseRacune` | **Aktivna** | `MizeFragment`, `NarocilaFragment`, `RacuniFragment`: vidi in odpira mize ter vse račune (`STATUS = 1, 2, 4`) vseh natakarjev, nima časovne omejitve `IZPISANIVIDNIDO` (v minutah) in lahko v *Obračunani* išče račune drugih natakarjev. |
| **5** | `Lahko ponovno izpiše račun` | `SLahkoPonovnoIzpiseRacun` | **Aktivna** | `RacuniFragment`: dovoli ponovni izpis kopije zaključenega računa (`STATUS >= 2` oz. nad `MAXIZPISOVRACUNA`) ter iskanje lastnih računov prek gumba *Obračunani*. |
| **6** | `Lahko požene obračun` | `SLahkoPozeneObracun` | **Aktivna** | `RacuniFragment.izvediObracun` (`btnObracun`): obvezna pravica za zagon dnevnega obračuna (skupaj z `OBRACUNANDROID = D` na Androidu). |
| **7** | `Lahko preklopi cenik` | `SLahkoPreklopiCenik` | **Aktivna** | `Globals.isLahkoPreklopiCenik`, `NarocilaFragment` (`btnPreklopiCenik`): dovoli ročni preklop med *Ceno 1* in *Ceno 2* (če ni zaklenjeno s `CENA2PREKLOPOFF = D`). |
| **8** | `Izvede kompleten finančni pregled` | `SIzvedeKompletenFinancniPregled` | **Aktivna** | `RacuniFragment.izvediPrintInkaso` (`btnInkaso`): izpiše skupni inkaso celotnega obrata za vse natakarje (`osebaId = 0`). |
| **9** | `Stornira poslano naročilo` | `SStorniraPoslanoNarocilo` | **Aktivna** | `Globals.isStornoPoslanegaNarocilaDovoljen`, `NarocilaFragment`, `RacpozicEditDialog` (brisanje, vnos manjše količine in gumb `-1`), `RacuniFragment` (brisanje odprtega računa z že oddanimi postavkami). Lahko jo globalno prepiše `MOBINI` parameter `OVERRIDESTORNOPOSLAN = D`. |
| **10** | `Ima vpogled v trenutne zaloge` | `SImaVpogledVTrenutneZaloge` | *Stacionarna / BO* | Rezervirano za BackOffice / stacionarno blagajno (v mobilni blagajni ni zaslona zalog). |
| **11** | `Ima vpogled v končne zaloge` | `SImaVpogledVKoncneZaloge` | *Stacionarna / BO* | Rezervirano za BackOffice / stacionarno blagajno. |
| **12** | `Ima vpogled v kronologijo` | `SImaVpogledVKronologijo` | *Stacionarna / BO* | Rezervirano za pregled kronologije v BackOffice. |
| **13** | `Izvede kontrolni obračun` | `SIzvedeKontrolniObracun` | *Stacionarna / BO* | Rezervirano za stacionarno blagajno (na mobilni blagajni se uporablja *Inkaso* prek poz. 8 / 15). |
| **14** | `Rezervirano (storno RETA)` | `SRezerviranoStornoRETA` | *Rezervirano* | Rezervirano polje (RETA). |
| **15** | `Izvede finančni pregled` | `SIzvedeFinancniPregled` | **Aktivna** | `RacuniFragment.izvediPrintInkaso` (`btnInkaso`): dovoli izpis osebnega inkasa prijavljenega natakarja (`osebaId = TekocaOseba`). |
| **16** | `Knjigovodski storno (minus količina)` | `SKnjigovodskiStornoMinusKolicina` | *Stacionarna / BO* | Rezervirano za stacionarno blagajno / BackOffice. |
| **17** | `Rezervirano (tisk RETA)` | `SRezerviranoTiskRETA` | *Rezervirano* | Rezervirano polje (RETA). |
| **18** | `Izpis računa-popust` | `SIzpisRacunaPopust` | *Stacionarna / BO* | V mobilni blagajni se izpis popusta na računu krmili prek `MOBILE_SETUP.POPUSTIZPIS`. |
| **19** | `Ponovno izpiše lep račun` | `SPonovnoIzpiseLepRacun` | *Stacionarna / BO* | Rezervirano za A4 / lep izpis v stacionarni blagajni. |
| **20** | `Lahko dela s kaso` | `SLahkoDelaSKaso` | **Aktivna (obvezna)** | `LoginFragment.potrdiPrijavoOsebe`: osnovni pogoj za PIN ali NFC prijavo v aplikacijo RosKasa. |
| **21** | `Ročna izbira kartice dobroimetja/malice` | `SRocnaIzbiraKarticeDobroimetja` | *Stacionarna / BO* | Rezervirano za specifične kartične module v stacionarni blagajni. |
| **22** | `Dovolim ročno odpiranje predala` | `SDovolimRocnoOdpiranjePredala` | *Stacionarna / BO* | Rezervirano za blagajne s fizičnim denarnim predalom. |
| **23** | `Lahko plača račun z zneskom 0` | `SLahkoPlacaRacunZZneskom0` | *Prek `MOBINI`* | V mobilni blagajni (Delphi in Android) prodajo/plačilo z zneskom `0` krmili `MOBINI` parameter `CENA0DOVOLJENA = D`. |
| **24** | `Preprečim urejanje pozicij pri stornaciji računa` | `SpreprecimEditStornoPozicij` | **Aktivna (omejitev)** | `RacuniFragment` (storno) in `NarocilaFragment`: pri vklopljeni omejitvi se ob stornu samodejno ustvari nov račun z `UREJAMSTORNO = 0` (zaklenjene pozicije brez urejanja). |
| **25** | `Vezana knjiga računov (VKR)` | `SvezanaKnjigaRacunov` | *Ni v mobilnem UI* | VKR vnos v Android mobilni blagajni ni prikazan. |
| **26** | `Dovoljen ročen vnos CMP KARTICE` | `SDovoljenRocenVnosCMPKARTICE` | *Stacionarna / CMP* | Rezervirano za CMP modul. |
| **27** | `DOVOLJEN izpis računa za preteklo obdobje` | `SDovoljenIzpisRacunaZaPretekloObdobje` | *Stacionarna / BO* | Rezervirano za BackOffice fakturiranje za preteklo obdobje. |
| **28** | `Preprečim odpiranje cenika` | `SPreprecimOdpiranjeCenika` | **Aktivna (omejitev)** | `NarocilaFragment` (`btnCenikTipke`): če ima oseba to omejitev vklopljeno (`'1'`), ne more preklopiti iz mreže hitrih tipk na prosti iskalni seznam cenika. |
| **29** | `Uporaba CRM sistema` | `SUporabaCRMSistema` | **Aktivna** | `PlacilaFragment` (`btnCrm`): prikaže in dovoli uporabo gumba *CRM* (kadar je v `MOBINI` vklopljen tudi `CRMAKTIVEN = D`). |
| **30** | `Vidi Vsa Narocila` | `SVidiVsaNarocila` | **Aktivna** | `MizeFragment`, `RacuniFragment`, `NarocilaFragment`: vidi in odpira vsa **odprta naročila (`STATUS = 1`)** drugih natakarjev (izpisanih računov `STATUS = 2/4` drugih natakarjev pa ne vidi brez poz. 4), ter dovoli ročni vnos cene pri artiklih s ceno `-1` / `-2`. |

---

## 7. Nadaljnja dokumentacija v mapi `docs/`
- **Vsi parametri `MOBINI`:** [NAVODILA_KASA_MOBINI.MD](./NAVODILA_KASA_MOBINI.MD) in `Nastavitev_parametrov_kasa_2026_Verzija2.docx`
- **Hitre tipke in uporaba:** [HitreTipke.md](./HitreTipke.md)
- **Arhitektura in status modulov:** [Arhitektura_in_Status.md](./Arhitektura_in_Status.md)
- **Regresijsko testiranje:** `..\tests\regression\NAVODILA_REGRESIJSKI_TESTI.md`
