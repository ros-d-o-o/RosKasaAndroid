# Načrt nadgradnje: Razširitev `RacunSeznamTp` s poljem `PLACANO` (z dvosmerno združljivostjo za stare Web Service)

## 1. Ozadje in cilj nadgradnje

V SOAP/WSDL shemi strežnika (`http://ros.si/R16`) se kompleksni tip `RacunSeznamTp` (ki ga vrača metoda `getRacuniSeznam` prek `GetRacuniSeznamRsTp -> ArrayOfRacunSeznamTp`) razširja z novim poljem **`PLACANO`**:

```xml
<s:complexType name="RacunSeznamTp">
  <s:sequence>
    <s:element minOccurs="0" maxOccurs="1" name="ExtensionData" type="tns:ExtensionDataObject" />
    <s:element minOccurs="1" maxOccurs="1" name="KASIRAL" nillable="true" type="s:int" />
    <s:element minOccurs="0" maxOccurs="1" name="MARKER" type="s:string" />
    <s:element minOccurs="1" maxOccurs="1" name="RACUN_ID" type="s:int" />
    <s:element minOccurs="1" maxOccurs="1" name="STATUS" nillable="true" type="s:int" />
    <s:element minOccurs="1" maxOccurs="1" name="STORNO_RACUN_ID" nillable="true" type="s:int" />
    <s:element minOccurs="1" maxOccurs="1" name="ZNESEK" nillable="true" type="s:decimal" />
    <s:element minOccurs="1" maxOccurs="1" name="PLACANO" nillable="true" type="s:decimal" />
  </s:sequence>
</s:complexType>
```

> [!IMPORTANT]
> **Obvezna povratna združljivost (Dual-Mode delovanje):**
> Ista verzija mobilne aplikacije `RosKasa` se na terenu povezuje tako na **posodobljene SOAP strežnike** (kjer `RacunSeznamTp` že vrača `<PLACANO>`) kot tudi na **starejše SOAP strežnike** (kjer `RacunSeznamTp` tega polja še **nima**).
> Zato mora aplikacija samodejno zaznati prisotnost polja `PLACANO` v XML odgovoru:
> - **Način `SUPPORTED` (nov Web Service):** `PLACANO` se bere neposredno iz `RacunSeznamTp` (hitri klici `getRacuniSeznam` brez prenosa celotnih računov).
> - **Način `LEGACY` (stari Web Service brez polja `PLACANO`):** Aplikacija brez napak in brez izgube podatkov **ohrani in izvede sedanji model/algoritem izračuna `PLACANO`** (`getRacuniForMize` iz `RACGLAVA.PLACANO` + seštevka `RACPLACI`, lokalni predpomnilnik `Globals.paidRacuniMap`, `Globals.currentRacun` ter preverjanje polnega `RacunTp` prek `getRacun` pred kritičnimi akcijami).

---

## 2. Arhitektura dveh načinov: Novi model (`SUPPORTED`) vs. Sedanji algoritem (`LEGACY`)

```mermaid
flowchart TD
    A["Klic getRacuniSeznam"] --> B{"Ali XML RacunSeznamTp\nvsebuje značko PLACANO?"}
    B -- "DA (tudi če xsi:nil='true')" --> C["Način: SUPPORTED\nitem.placanoPresentInSoap = true"]
    B -- "NE (stari Web Service)" --> D["Način: LEGACY\nitem.placanoPresentInSoap = false"]

    C --> C1["Preberi PLACANO direktno iz RacunSeznamTp\nSinhroniziraj Globals.paidRacuniMap\nBrez klicev getRacuniForMize!"]
    D --> D1["Ohrani SEDANJI MODEL / ALGORITEM:\n1. Mize & Markerji -> klic getRacuniForMize (getRacuni: RACGLAVA.PLACANO + sum RACPLACI != 99)\n2. UI adapterji -> branje iz Globals.paidRacuniMap & currentRacun (NE briši paidRacuniMap!)\n3. Akcije v RacuniFragment (Izpis, Split) -> obvezna preverba prek getRacun + preracunajVsote()"]
```

### 2.1 Kako natančno deluje sedanji model/algoritem (ki ostane 100-% aktiven v `LEGACY` načinu)

Kadar Web Service še nima polja `PLACANO` v `RacunSeznamTp`, se plačanost računa izračunava po obstoječih štirih stebrih, ki jih **ne smemo odstraniti ali okrniti**:

1. **Izračun iz polnih odprtih računov (`RosKasaSoapClient.getRacuniForMize` -> SOAP `getRacuni`):**
   - Prebere `RACGLAVA.PLACANO` (`r.getPlacano()`).
   - Sešteje vse aktivne vrstice v `RACPLACI`, kjer velja `!pl.isRowDeleted() && pl.getPlaciloId() > 0 && pl.getPlaciloId() != 99` (popust na celoten račun `PLACILO_ID = 99` ima `DELNI_ZNESEK = 0` in ne šteje v plačano):
     - če je `pl.getDelniZnesek() > 0`, prišteje `DELNI_ZNESEK`, sicer `pl.getZnesek()`.
   - Končni znesek plačila je `max(r.getPlacano(), sumPl)`.
   - Če obstaja aktivno plačilo ali je `placano > 0`, nastavi `si.setIsLocked(true)` in zapiše znesek v `Globals.getInstance().setRacunPlacano(r.getRacunId(), placano)`, sicer pokliče `removeRacunPlacano(r.getRacunId())`.
2. **Sprotno lokalno beleženje plačil v seji (`Globals.paidRacuniMap` in `Globals.setCurrentRacun`):**
   - Ob vsakem dodajanju ali brisanju plačila v `PlacilaFragment` ter ob vsakem klicu `Globals.setCurrentRacun(racun)` se `paidRacuniMap` posodobi (`status == 2` ali `placano <= 0` -> `removeRacunPlacano`; `placano > 0` -> `setRacunPlacano`).
   - Upošteva se tudi pravilo ohranitve `RACGLAVA.PLACANO` ob praznem `RACPLACI` (`RacunTp.preracunajPlacano()`).
3. **Kaskadno ugotavljanje `PLACANO` na UI (`MizeFragment` in `RacunSeznamAdapter`):**
   - Če `item.isPlacanoPresentInSoap() == false`, UI povpraša po vrsti:
     1. pomožna polja iz SOAP (`DELNI_ZNESEK`, `ZAKLENJENO`),
     2. `Globals.getInstance().getRacunPlacano(acc.getRacunId())` (`paidRacuniMap`),
     3. `Globals.getInstance().getCurrentRacun()` (če se ujema `racunId`: preveri `cur.getPlacano()` in aktivne vrstice v `cur.getRacPlaci()` z `placiloId != 99`).
4. **Strežniška verifikacija pred izvedbo operacij (`RacuniFragment` -> `getRacun` + `r.preracunajVsote()`):**
   - Ker v `LEGACY` načinu `getRacuniSeznam` ne pozna plačil, narejenih na drugi blagajni (dokler ni bil klican `getRacuni`), morajo akcije *Izpis računa* in *Deli (Split)* ob `placanoPresentInSoap == false` še naprej naložiti polni račun prek `getRacun` in preveriti `r.preracunajVsote()`.

### 2.2 Primerjalna tabela obnašanja (`SUPPORTED` vs. `LEGACY`)

| Področje / Zaslon | Nov Web Service (`SUPPORTED` — polje `PLACANO` prisotno) | Stari Web Service (`LEGACY` — brez polja `PLACANO`) |
|---|---|---|
| **Zaznava pri parsanju XML** | Značka `<PLACANO>` obstaja v `SoapObject` (vrednost ali `xsi:nil="true"`). `placanoPresentInSoap = true`. | Značke `<PLACANO>` ni v `SoapObject`. `placanoPresentInSoap = false`. |
| **Upravljanje `Globals.paidRacuniMap`** | `parseRacunSeznamItem` avtoritativno posodobi ali pobriše `paidRacuniMap` glede na `PLACANO` in `STATUS`. | `parseRacunSeznamItem` **NE briše** `paidRacuniMap`! Vzdržujeta ga `getRacuniForMize` in `setCurrentRacun` (sedanji algoritem). |
| **Zaslon Mize (`MizeFragment`)** | Kliče samo lahki `getRacuniSeznam` (`STATUS=1`). | Če `getRacuniSeznam` pokaže `LEGACY` (ali je `LEGACY` že znan za ta URL), izvede sedanji klic **`getRacuniForMize`** (`getRacuni` + seštevek `RACPLACI`). |
| **Preverjanje mize (`NarocilaFragment`)** | Kliče lahki `getRacuniSeznam` (`STATUS=1`). | Kliče sedanji **`getRacuniForMize`**. |
| **Seznam računov (`RacuniFragment`, `STATUS=1`)** | `getRacuniSeznam` že vsebuje `PLACANO` za vse odprte račune. | Kliče `getRacuniSeznam`; če zazna `LEGACY` pri `STATUS=1`, dopolni zneske po sedanjem algoritmu (`getRacuniForMize` oz. kaskada `paidRacuniMap` + `currentRacun`). |
| **Seznam računov (`RacuniFragment`, `STATUS=2/4`)** | Izpiše dejanski `PLACANO` iz `RacunSeznamTp` (npr. `Izpisan • Plačano: 14,50 €`). | Ohrani sedanji klic `getRacuniSeznam` in sedanji izpis statusa (`Izpisan` / `Obračunan`) brez lažnega `Plačano: 0,00 €`. |
| **Zapora pred *Izpisom* in *Splitom* v seznamu** | Takojšnja kontrola že na seznamu (pred `getRacun`) + obstoječa kontrola po `getRacun`. | Če lokalni cache že ve za delno plačilo, opozori takoj; če ne ve (`0`), **ne blokira na slepo**, temveč preveri prek `getRacun` + `preracunajVsote()` po sedanjem modelu. |

---

## 3. Pregled prizadetih datotek

| Sklop | Datoteka | Namen spremembe |
|---|---|---|
| **WSDL & Dokumentacija** | `docs/RosKasa_ceniki_wsdl.wsdl` | Dodajanje elementa `PLACANO` v `RacunSeznamTp`. |
| | `docs/RosKasa_ceniki_wsdl.pas` | Posodobitev referenčnega Delphi razreda `RacunSeznamTp` (**strogo v Windows-1250 / ANSI brez UTF-8 BOM**). |
| | `docs/Project_RosKasa.md` | Dopolnitev dokumentacije polj `RacunSeznamTp`. |
| **Model** | `app/src/main/java/si/ros/RosKasa/models/RacunSeznamItem.java` | Dodajanje konstruktorja s `placano`, zastavice `placanoPresentInSoap`, uskladitev `isPlacan()`, `isDelnoPlacan()`, `getFormattedPlacano()` in `getPreostanekZaPlacilo()`. |
| **SOAP & Stanje strežnika** | `app/src/main/java/si/ros/RosKasa/Globals.java` | Sledenje načinu strežnika `SeznamPlacanoMode` (`UNKNOWN`, `SUPPORTED`, `LEGACY`) vezano na `serverUrl` + ohranitev celotnega `paidRacuniMap` mehanizma. |
| | `app/src/main/java/si/ros/RosKasa/soap/RosKasaSoapClient.java` | Detekcija prisotnosti `<PLACANO>` v `parseRacunSeznamItem`, ohranitev metode `getRacuniForMize` za `LEGACY` strežnike ter nova enotna fasadna metoda `getOpenRacuniSmart(...)`. |
| **Seznam računov (UI)** | `app/src/main/java/si/ros/RosKasa/ui/RacunSeznamAdapter.java` | Kaskadno razreševanje `PLACANO` (novi SOAP podatek -> sedanji algoritem iz `Globals`), prikaz zneska `PLAČANO` ter vizualna ločitev *delno plačanih* in *v celoti plačanih* računov. |
| | `app/src/main/res/layout/item_racun_seznam.xml` | Prilagoditev širine/postavitve desnega stolpca, da se tekst `Plačano: X,XX €` lepo izpiše na manjših zaslonih. |
| | `app/src/main/java/si/ros/RosKasa/ui/RacuniFragment.java` | Podpora `SUPPORTED` in `LEGACY` načina pri nalaganju `STATUS=1`, varne pred-kontrole za *Izpis* in *Split*, pametni dvojni klik in dopolnitev poročila ob neuspelem *Obračunu*. |
| **Mize, Naročila & Združi** | `app/src/main/java/si/ros/RosKasa/ui/MizeFragment.java` | Prehod na `getOpenRacuniSmart(...)` (`getRacuniSeznam` za nove strežnike, samodejni preklop na `getRacuniForMize` za stare strežnike) + kaskadni izračun plačanosti. |
| | `app/src/main/java/si/ros/RosKasa/ui/MizeAdapter.java` | Vizualno ločevanje v celoti plačane mize (zelena `#2E7D32`, `✓`) in delno plačane mize (oranžna `#EF6C00`, prikaz plačanega deleža). |
| | `app/src/main/java/si/ros/RosKasa/ui/NarocilaFragment.java` | Uporaba `getOpenRacuniSmart(...)` namesto neposrednega `getRacuniForMize`. |
| | `app/src/main/java/si/ros/RosKasa/ui/ZdruziRacuneDialog.java` | Uporaba kaskadnega preverjanja plačanosti (deluje v `SUPPORTED` in `LEGACY`) za preprečitev združevanja že plačanih / delno plačanih ali storno računov. |

---

## 4. Podroben fazni načrt izvedbe

### Faza 1: Posodobitev WSDL sheme in dokumentacije (`docs/`)

1. **`docs/RosKasa_ceniki_wsdl.wsdl` (vrstice 78–88):**
   - V `<s:complexType name="RacunSeznamTp">` pod element `ZNESEK` dodati:
     ```xml
     <s:element minOccurs="1" maxOccurs="1" name="PLACANO" nillable="true" type="s:decimal"/>
     ```
2. **`docs/RosKasa_ceniki_wsdl.pas` (vrstice 1580–1605 in `RacunSeznamTp.Destroy` okoli 7241):**
   - V razred `RacunSeznamTp` dodati `FPLACANO: TXSDecimal;` in `property PLACANO: TXSDecimal Index (IS_NLBL) read FPLACANO write FPLACANO;` ter `FreeAndNil(FPLACANO)` v destruktorju.
   - **Pravilo kodne tabele:** Datoteka `.pas` mora ohraniti izvorno kodno tabelo **Windows-1250 / ANSI brez UTF-8 BOM**.
3. **`docs/Project_RosKasa.md` (vrstica 56):**
   - Dopolniti opis strukture `RacunSeznamTp` s poljem `PLACANO` in opombo o povratni združljivosti.

---

### Faza 2: Nadgradnja modela `RacunSeznamItem.java` in sledenja v `Globals.java`

1. **`RacunSeznamItem.java`:**
   - Dodati zastavico `private boolean placanoPresentInSoap = false;` (`isPlacanoPresentInSoap()` / `setPlacanoPresentInSoap(boolean)`), ki označuje, ali je bil podatek `PLACANO` dejansko podan s strežnika (bodisi iz novega `RacunSeznamTp` bodisi izračunan prek sedanjega algoritma v `getRacuniForMize`).
   - Dodati razširjen 7-parametrski konstruktor z `BigDecimal placano` (obstoječi 6-parametrski konstruktor ostane za združljivost).
   - Uskladiti domenske metode z `RacunTp`:
     - `isPlacan()`: pokrije pozitivne račune (`znesek > 0 && placano >= znesek`) in negativne odprte storno račune (`znesek < 0 && placano <= znesek`).
     - `hasAnyPayment()`: `Boolean.TRUE.equals(isLocked) || (placano != null && placano.compareTo(BigDecimal.ZERO) != 0)`.
     - `isDelnoPlacan()`: `hasAnyPayment() && !isPlacan()`.
     - `getFormattedPlacano()` in `getPreostanekZaPlacilo()`.
2. **`Globals.java`:**
   - Dodati enum `public enum SeznamPlacanoMode { UNKNOWN, SUPPORTED, LEGACY }` ter polji `seznamPlacanoMode = UNKNOWN` in `seznamPlacanoServerUrl = ""`.
   - Če se `serverUrl` spremeni (npr. preklop testnega/produkcijskega strežnika) ali uporabnik sproži *Osveži šifrante*, se način samodejno ponastavi na `UNKNOWN`, da aplikacija na novem URL-ju ponovno preveri zmožnost Web Servisa.
   - **Ohraniti v celoti** obstoječi `paidRacuniMap` (`setRacunPlacano`, `getRacunPlacano`, `isRacunPlacan`, `removeRacunPlacano`) in logiko v `setCurrentRacun(...)`.
   - Dodati centralno pomožno metodo `resolveEffectivePlacano(RacunSeznamItem acc)`, ki na enem mestu združi oba modela:
     1. Če je `currentRacun != null && currentRacun.getRacunId() == acc.getRacunId()`, upošteva trenutno lokalno stanje (če je novejše v spominu).
     2. Če je `acc.isPlacanoPresentInSoap() == true`, vrne `acc.getPlacano() != null ? acc.getPlacano() : BigDecimal.ZERO`.
     3. Sicer (`LEGACY` zapis iz `getRacuniSeznam` brez polja `PLACANO`): vrne izračun po sedanjem modelu — najprej `acc.getPlacano()` (če je bil napolnjen iz `DELNI_ZNESEK`), nato `getRacunPlacano(acc.getRacunId())` iz `paidRacuniMap`.

---

### Faza 3: Parsanje in pametno preklapljanje v `RosKasaSoapClient.java`

1. **Zaznava XML značke `PLACANO` (`hasPropertyIgnoreCase(SoapObject soap, String name)`):**
   - V `ksoap2` metoda `getPropertyStringSafe` vrne `null` tako takrat, ko značke `<PLACANO>` sploh ni v XML-ju (`LEGACY`), kot tudi takrat, ko je značka prisotna kot `<PLACANO xsi:nil="true" />` (`anyType{}`).
   - Zato dodamo pomožno metodo `hasSoapPropertyIgnoreCase(SoapObject soap, "PLACANO")`, ki preveri `soap.hasProperty("PLACANO")` oz. pregleda `PropertyInfo.name`:
     - **Če značka OBSTAJA (`SUPPORTED`):**
       - `item.setPlacanoPresentInSoap(true);`
       - `Globals.getInstance().updateSeznamPlacanoMode(serverUrl, SeznamPlacanoMode.SUPPORTED);`
       - Če je vrednost `xsi:nil="true"` (`null` / `anyType{}`), nastavimo `item.setPlacano(BigDecimal.ZERO)`, sicer parsamo `BigDecimal`.
       - Sinhroniziramo `Globals.paidRacuniMap`: za `STATUS == 1 && placano != 0` pokličemo `setRacunPlacano`, sicer `removeRacunPlacano`.
     - **Če značka NE OBSTAJA (`LEGACY`):**
       - `item.setPlacanoPresentInSoap(false);`
       - `Globals.getInstance().updateSeznamPlacanoMode(serverUrl, SeznamPlacanoMode.LEGACY);`
       - Ohranimo obstoječi fallback na `DELNI_ZNESEK` in `ZAKLENJENO`.
       - **Kritično:** V `LEGACY` veji **NE kličemo** `removeRacunPlacano(item.getRacunId())`, da ne izbrišemo vrednosti, ki jih je izračunal sedanji model (`getRacuniForMize` / `PlacilaFragment`)!
2. **Ohranitev `getRacuniForMize` in uvedba enotne metode `getOpenRacuniSmart(...)`:**
   - Obstoječa metoda `getRacuniForMize(...)` ostane v `RosKasaSoapClient` nedotaknjena (le pri vsakem izračunanem elementu dodatno označi `si.setPlacanoPresentInSoap(true)`, saj je bil `placano` dejansko izračunan iz `RACGLAVA.PLACANO` + `RACPLACI`).
   - Dodamo metodo `getOpenRacuniSmart(serverUrl, token, mobileId, status, odDatum, osebaId, strmId)`:
     1. Če je za ta `serverUrl` že ugotovljen način `LEGACY` in je `status == 1`:
        -> takoj pokliče sedanji algoritem **`getRacuniForMize(...)`** (brez dvojnega klica!).
     2. Sicer (`UNKNOWN` ali `SUPPORTED`):
        -> pokliče hitri **`getRacuniSeznam(...)`**.
        -> Če se med parsanjem nepraznega rezultata (`status == 1`) izkaže, da strežnik še nima polja `PLACANO` (`mode` je prešel v `LEGACY`), metoda avtomatsko izvede še enkratni fallback na **`getRacuniForMize(...)`**, tako da že prvi prikaz vrne 100-% točen izračun po sedanjem algoritmu, vsi nadaljnji klici v seji pa gredo direktno po `LEGACY` poti.

---

### Faza 4: Prikaz in akcije v Seznamu računov (`RacunSeznamAdapter.java`, `item_racun_seznam.xml`, `RacuniFragment.java`)

#### 4.1 Vrstica v seznamu računov (`RacunSeznamAdapter.java`)

Za vsak `item` adapter prek `Globals.resolveEffectivePlacano(item)` ugotovi efektivni znesek plačila in stanji `isPolnoPlacan` ter `isDelnoPlacan`:

| Status in stanje plačila | Ozadje vrstice | Zgornji desni tekst (`tvZnesek`) | Spodnji desni tekst (`tvStatus`) |
|---|---|---|---|
| **`STATUS=1`, brez plačila (`PLACANO = 0`)** | `#1565C0` (moj) / `#B71C1C` (drug) | `20,00 €` | `Odprt • Plačano: 0,00 €` *(oz. `Odprt`, če podatek v `LEGACY` ni znan)* |
| **`STATUS=1`, delno plačan (`0 < PLACANO < ZNESEK`)** | `#EF6C00` (oranžna – delno plačano) | `20,00 €` *(brez `✓`!)* | `Odprt • Plačano: 5,00 € (še 15,00 €)` |
| **`STATUS=1`, v celoti plačan (`PLACANO >= ZNESEK`)** | `#2E7D32` (zelena – plačano) | `20,00 € ✓` | `Odprt • Plačano: 20,00 € ✓` |
| **`STATUS=2` ali `4` (`SUPPORTED` strežnik)** | `#1565C0` (moj) / `#B71C1C` (drug) | `20,00 €` | `Izpisan • Plačano: 20,00 €` / `Obračunan • Plačano: 20,00 €` |
| **`STATUS=2` ali `4` (`LEGACY` strežnik brez `PLACANO`)** | `#1565C0` (moj) / `#B71C1C` (drug) | `20,00 €` | `Izpisan` / `Obračunan` *(brez napačnega izpisa `0,00 €`)* |

#### 4.2 Posodobitev `RacuniFragment.java` za oba načina (`SUPPORTED` in `LEGACY`)

1. **Nalaganje računov (`loadRacuniFromApi`, vrstica 562):**
   - Za `currentStatusFilter == 1` (odprti računi) uporabi `RosKasaSoapClient.getOpenRacuniSmart(...)`!
     - Na novem strežniku (`SUPPORTED`) to pomeni 1 hiter klic `getRacuniSeznam`.
     - Na starem strežniku (`LEGACY`) to pomeni izračun po sedanjem modelu (`getRacuniForMize` iz `RACGLAVA.PLACANO` + `RACPLACI`), kar celo izboljša obstoječe stanje na starih strežnikih, saj bodo tudi v `RacuniFragment` takoj vidna vsa delna in celotna plačila!
   - Za `currentStatusFilter == 2` (izpisani in obračunani računi) se vedno kliče lahki `RosKasaSoapClient.getRacuniSeznam(...)` (nikoli ne prenašamo celotnih arhivskih računov prek `getRacuni`).
2. **Gumb `IZPIS RAČUNA` (`izvediIzpisIzbranegaRacuna`, vrstica 219):**
   - Če je `STATUS == 1` in je `PLACANO` zanesljivo znan (`selected.isPlacanoPresentInSoap() == true`) ter račun ni v celoti plačan (`!selected.isPlacan()`), se prikaže takojšnje opozorilo brez nepotrebnega omrežnega klica.
   - Če podatek v seznamu ni bil podan (`!selected.isPlacanoPresentInSoap()`, npr. ob robnem `LEGACY` fallbacku), aplikacija **ne blokira vnaprej**, temveč po sedanjem algoritmu naloži račun prek `getRacun(...)`, izvede `r.preracunajVsote()` in tam preveri `premaloPlacano`.
3. **Gumb `DELI` (`izvediSplitRacuna`, vrstica 1733):**
   - Če že v seznamu vemo, da ima račun plačilo (`effectivePlacano != 0` ali `selected.hasAnyPayment()`), takoj zavrne delitev z izpisom plačanega zneska.
   - Sicer nadaljuje po sedanjem postopku (`getRacun` -> `SplitRacunDialog.show`, ki še vedno preveri `originalRacun.getRacPlaci()`).
4. **Dvojni klik v seznamu (`onItemDoubleClick`, vrstica 1829):**
   - Za odprt račun (`STATUS == 1`), ki ima zabeleženo plačilo (`effectivePlacano != 0` / `hasAnyPayment()`), dvojni klik odpre **`PlacilaFragment`** (za doplačilo razlike ali izpis računa); sicer odpre `NarocilaFragment`.
5. **Iskanje obračunanega računa (`izvediIskanjeObracunanegaRacuna`, vrstica 429) in poročilo ob napaki *Obračuna* (`izvediObracun`, vrstica 1670):**
   - V `foundItem` prenesti `r.getPlacano()` in `setPlacanoPresentInSoap(true)`.
   - Pri napaki dnevnega obračuna uporabiti `getOpenRacuniSmart(..., 1, ...)` in poleg zneska računa izpisati tudi morebitni plačani znesek.

---

### Faza 5: Uskladitev zaslona Mize (`MizeFragment`, `MizeAdapter`), `NarocilaFragment` in `ZdruziRacuneDialog`

1. **`MizeFragment.java` & `MizeAdapter.java`:**
   - V `loadOpenTablesData()` zamenjati `RosKasaSoapClient.getRacuniForMize(...)` z `RosKasaSoapClient.getOpenRacuniSmart(...)`:
     - na novem Web Servisu teče hitri `getRacuniSeznam`,
     - na starem Web Servisu brez `PLACANO` teče sedanji `getRacuniForMize` algoritem.
   - V `MizeFragment` (`isRacunPlacan`, `getRacunPlacanoZnesek`) uporabiti skupno kaskadno logiko `Globals.resolveEffectivePlacano(acc)` ter ločiti:
     - **v celoti plačano mizo** (`isPolnoPlacano` -> zelena `#2E7D32`, `14,50 € ✓`),
     - **delno plačano mizo** (`isDelnoPlacano` -> oranžna `#EF6C00`, `Pl: 5,00 / 14,50 €`).
   - Klik na polno ali delno plačano mizo odpre `PlacilaFragment` (kot doslej, saj je naročilo zaradi plačila že zaklenjeno).
2. **`NarocilaFragment.java` (vrstica 3383):**
   - Zamenjati `getRacuniForMize(...)` z `getOpenRacuniSmart(...)`.
3. **`ZdruziRacuneDialog.java`:**
   - Uporabiti `Globals.resolveEffectivePlacano(item)` (deluje enako v `SUPPORTED` in `LEGACY` načinu):
     - odprti računi s kakršnimkoli plačilom (`effectivePlacano != 0` / `hasAnyPayment()`) ali storno računi (`STORNO_RACUN_ID > 0` / `ZNESEK < 0`) so v dialogu onemogočeni za združevanje, z jasnim pripisom `"Že plačano: X,XX € — združitev ni možna"`.

---

## 5. Načrt testiranja in verifikacije

### 5.1 Matrika testnih primerov za oba tipa Web Servisa

| # | Scenarij | Novi WS (`SUPPORTED` — ima `PLACANO`) | Stari WS (`LEGACY` — nima `PLACANO`) | Pričakovani rezultat |
|---|---|---|---|---|
| **T1** | Neplačan odprt račun (`ZNESEK=15,00`, brez plačil) | `<PLACANO>0</PLACANO>` ali `<PLACANO xsi:nil="true"/>` | Ni značke `<PLACANO>`, `RACPLACI` prazen | Modra/rdeča miza in vrstica, dovoljen vnos naročil, *Split* in *Združi*, blokiran *Izpis računa* (`STATUS=1`). |
| **T2** | Delno plačan odprt račun (`ZNESEK=15,00`, plačano `5,00`) | `<PLACANO>5.00</PLACANO>` | Ni značke `<PLACANO>`, izračun iz `getRacuniForMize` (`RACPLACI`) ali `paidRacuniMap` = `5.00` | Oranžna miza in vrstica (`Plačano: 5,00 € (še 10,00 €)`), brez kljukice `✓`, blokiran *Izpis*, *Split* in *Združi*, klik/dvoklik odpre `PlacilaFragment`. |
| **T3** | V celoti plačan odprt račun (`ZNESEK=15,00`, plačano `15,00`, še neizpisan) | `<PLACANO>15.00</PLACANO>` | Ni značke `<PLACANO>`, izračun iz `getRacuniForMize` (`RACGLAVA.PLACANO` / `RACPLACI`) = `15.00` | Zelena miza in vrstica (`15,00 € ✓`, `Plačano: 15,00 € ✓`), dovoljen *Izpis računa* iz seznama. |
| **T4** | Račun s popustom `PLACILO_ID = 99` (bruto `20,00`, popust `5,00`, `ZNESEK=15,00`, gotovina `15,00`) | `<ZNESEK>15.00</ZNESEK>`, `<PLACANO>15.00</PLACANO>` | `getRacuniForMize` preskoči `placiloId == 99` in sešteje `15.00` | Pravilno prepoznan kot **v celoti plačan** (`15,00 >= 15,00`) v obeh načinih. |
| **T5** | Odprt storno račun po napaki tiskalnika (`STATUS=1`, `ZNESEK=-15,00`, `PLACANO=-15,00`) | `<ZNESEK>-15.00</ZNESEK>`, `<PLACANO>-15.00</PLACANO>` | Polni `RacunTp` prek `getRacuniForMize` / `getRacun` | Viden v odprtih računih, prepoznan kot pokrit in dovoljen za *Izpis računa*. |
| **T6** | Pregled izpisanih računov (`STATUS=2 / 4`) | Prikaz `Izpisan • Plačano: 15,00 €` | Prikaz `Izpisan` (brez lažnega `0,00 €` in brez težkega klica `getRacuni`) | Hiter izris arhiva brez napak na obeh strežnikih. |
| **T7** | Preklop URL-ja strežnika v nastavitvah (z novega na starega ali obratno) | Ponastavitev `SeznamPlacanoMode` na `UNKNOWN` -> ponovna zaznava `SUPPORTED` | Ponastavitev `SeznamPlacanoMode` na `UNKNOWN` -> ponovna zaznava `LEGACY` | Brez ponovnega zagona aplikacije pravilno preklopi algoritem. |

### 5.2 Gradnja in regresijsko preverjanje
- Zagon `./gradlew assembleDebug` brez prevajalniških napak.
- Preverjanje kodne tabele `.pas` datotek (čisti Windows-1250 / ANSI brez UTF-8 BOM).
- Preizkus celotnega toka naročilo -> delno plačilo -> polno plačilo -> izpis na obeh vrstah strežniškega odgovora.
