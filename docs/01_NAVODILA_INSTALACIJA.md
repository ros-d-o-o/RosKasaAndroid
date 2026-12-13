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

## 5. Nadaljnja dokumentacija v mapi `docs/`
- **Vsi parametri `MOBINI`:** [NAVODILA_KASA_MOBINI.MD](./NAVODILA_KASA_MOBINI.MD) in `Nastavitev_parametrov_kasa_2026_Verzija2.docx`
- **Hitre tipke in uporaba:** [HitreTipke.md](./HitreTipke.md)
- **Arhitektura in status modulov:** [Arhitektura_in_Status.md](./Arhitektura_in_Status.md)
- **Regresijsko testiranje:** `..\tests\regression\NAVODILA_REGRESIJSKI_TESTI.md`
