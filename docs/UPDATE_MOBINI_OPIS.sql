-- ============================================================================
-- UPDATE_MOBINI_OPIS.sql
-- Namen: Samodejno polnjenje kljuca "opis" v JSON poljih MOBINI / MOBINI2
--        v tabelah GASTS.MOBILE_SETUP in GASTS.MOBILE izkljucno za parametre
--        ("naziv"), ki v posameznem zapisu ZE OBSTAJAJO in imajo kljuc "opis".
-- Baza:  Oracle 11g / 12c / 19c+ (kodna tabela EE8MSWIN1250, brez UTF-8 BOM)
--        NLS_LANG = SLOVENIAN_SLOVENIA.EE8MSWIN1250
-- ============================================================================
-- NAVODILO ZA ADMINISTRATORJA:
-- 1. Skripta samodejno preveri stolpce MOBINI in MOBINI2 v obeh tabelah:
--    GASTS.MOBILE_SETUP in GASTS.MOBILE (prek ALL_TAB_COLUMNS).
-- 2. c_only_if_empty = FALSE -> posodobi "opis" za vse najdene parametre.
--    c_only_if_empty = TRUE  -> napolni "opis" samo tam, kjer je prazen ("" ali null).
-- 3. c_dry_run = TRUE  -> samo izpise stevilo sprememb (brez UPDATE / COMMIT).
--    c_dry_run = FALSE -> dejansko izvede UPDATE (na koncu rocno COMMIT ali ROLLBACK).
-- ============================================================================

SET SERVEROUTPUT ON SIZE UNLIMITED;
SET DEFINE OFF;

DECLARE
  -- *** KONFIGURACIJA ***
  c_owner            CONSTANT VARCHAR2(64) := 'GASTS';
  c_only_if_empty    CONSTANT BOOLEAN      := FALSE; -- TRUE = polni samo prazen "opis"
  c_add_missing_opis CONSTANT BOOLEAN      := TRUE;  -- TRUE = doda kljuc "opis", ce manjka
  c_dry_run          CONSTANT BOOLEAN      := TRUE;  -- NAJPREJ TESTIRAJ s TRUE, nato FALSE!

  TYPE t_opis_map IS TABLE OF VARCHAR2(400) INDEX BY VARCHAR2(100);
  v_opisi t_opis_map;

  TYPE t_ref_cur IS REF CURSOR;
  v_cur            t_ref_cur;
  v_rowid          ROWID;
  v_json           CLOB;
  v_new            CLOB;
  v_key            VARCHAR2(100);
  v_opis           VARCHAR2(400);
  v_pattern        VARCHAR2(500);
  v_repl           VARCHAR2(600);
  v_rows_nonnull   NUMBER;
  v_rows_checked   NUMBER;
  v_rows_updated   NUMBER;
  v_keys_updated   NUMBER;
  v_tables_found   NUMBER := 0;
BEGIN
  -- Slovar vseh 270 MOBINI parametrov in njihovih kratkih opisov za "opis"
  v_opisi('AI_ENABLED') := 'Vklop AI glasovnega naroèanja pri mizi';
  v_opisi('AI_GEMINI_API_KEY') := 'Google Gemini API kljuè za glasovno naroèanje';
  v_opisi('AI_GEMINI_MODEL') := 'Model Gemini za prepoznavo glasovnih naroèil';
  v_opisi('AI_LANG') := 'Jezik za AI glasovno prepoznavo naroèil';
  v_opisi('AI_GEMINI_LIVE_MODEL') := 'Model Gemini za Live WebSocket naèin (privzeto gemini-4-live)';
  v_opisi('AI_LIVE_AUDIO_MODE') := 'Naèin AI zajema zvoka: vad | push (stari REST) | live_ws (novi Live API)';
  v_opisi('AI_LIVE_AUDIO_OUTPUT') := 'Vklop nativnega glasovnega odziva v Live naèinu (N=tihi naèin, D=govor)';
  v_opisi('AI_LIVE_PROACTIVE_AUDIO') := 'Proactive Audio v Live naèinu (ignorira šum in govor v ozadju)';
  v_opisi('AI_TTS_ENABLED') := 'Glasovni odziv (TTS) AI asistenta';
  v_opisi('AI_VAD_SILENCE_MS') := 'Dolžina tišine za konec stavka pri AI (ms)';
  v_opisi('AKCIJE') := 'Vklop avtomatskih akcij in kuponov';
  v_opisi('ANDROIDNET2X') := 'Dvojno preverjanje omrežne povezave (Android)';
  v_opisi('ANDROIDNETTCP') := 'IP naslov za TCP preverjanje omrežja (Android)';
  v_opisi('ANDROIDNETTCPPORT') := 'TCP port za preverjanje omrežja (Android)';
  v_opisi('ANDROIDNFCIZKLOP') := 'Izklop NFC prijave na Android napravi';
  v_opisi('AVTOMATSKIIZPISRACUNA') := 'Avtomatski izpis raèuna ob polnem plaèilu';
  v_opisi('BARCODENIVO4') := 'Prodaja artiklov po èrtni kodi Nivo 4';
  v_opisi('BARCODEPRODAJA') := 'Prodaja artiklov s èitalnikom èrtnih kod';
  v_opisi('BAZENCENASERIJSKEKARTECENIK') := 'Cena serijske bazenske karte iz cenika';
  v_opisi('BAZENI') := 'Vklop modula za prodajo bazenskih kart';
  v_opisi('BAZENPRODAJASKPAKET') := 'Prodaja serijske bazenske karte kot paket';
  v_opisi('BOLDNAZIVPODJETJA') := 'Krepki tisk naziva podjetja na raèunu';
  v_opisi('BONIIDDOLZINA') := 'Dolžina številke (ID) darilnega bona';
  v_opisi('BONIVKBREZ') := 'Korišèenje bona brez varnostne kode';
  v_opisi('BONIVKDOLZINA') := 'Dolžina varnostne kode bona';
  v_opisi('BONIVKMD5') := 'Obvezno MD5 preverjanje varnostne kode bona';
  v_opisi('BONNIVO4ID') := 'Šifra Nivo 4 artikla za prodajo bonov';
  v_opisi('BREZVIRTUALKEYBOARD') := 'Izklop virtualne zaslonske tipkovnice (Windows)';
  v_opisi('BRISIPLACILAZAANDROID') := 'Skrij izbrane naèine plaèil na Android blagajni';
  v_opisi('BRISIPLACILAZAWINDOWS') := 'Skrij izbrane naèine plaèil na Windows blagajni';
  v_opisi('CENA0CENIK') := 'Prikaz artiklov s ceno 0 v ceniku';
  v_opisi('CENA0DOVOLJENA') := 'Dovoljeno dodajanje artikla s ceno 0';
  v_opisi('CENA2PREKLOPOFF') := 'Izklop roènega preklopa na Ceno 2';
  v_opisi('CENA2VIKEND') := 'Avtomatski preklop na Ceno 2 ob vikendih';
  v_opisi('CENAPOLNJENJE') := 'Deljena prodaja pijaè glede na polnjenje';
  v_opisi('CENIKLOKALNO') := 'Lokalno predpomnjenje cenika na napravi';
  v_opisi('CENIKSTDNIOBNOVA') := 'Število dni do samodejne osvežitve cenika';
  v_opisi('CHECKPINPOTEKEL') := 'Preverjanje poteka veljavnosti PIN kode';
  v_opisi('CRMAKTIVEN') := 'Vklop CRM modula na blagajni';
  v_opisi('CROFISK') := 'Vklop hrvaške fiskalizacije';
  v_opisi('CRONAPITNINE') := 'Vklop vnosa napitnin za hrvaško fiskalizacijo';
  v_opisi('DATUMNAZAJDNI') := 'Privzeto število dni nazaj pri pregledu raèunov';
  v_opisi('DAVKIFISKALMETODA') := 'Metoda izraèuna davkov za fiskalizacijo';
  v_opisi('DEBUGL0') := 'Osnovno beleženje delovanja (Debug nivo 0)';
  v_opisi('DEBUGL1') := 'Razširjeno beleženje napak (Debug nivo 1)';
  v_opisi('DEBUGL2') := 'Podrobno beleženje klicev (Debug nivo 2)';
  v_opisi('DEBUGL3') := 'Najpodrobnejše beleženje (Debug nivo 3)';
  v_opisi('DNCENIK') := 'Izbira cenika po delovnem nalogu';
  v_opisi('DPO_VR1') := 'Vrstica 1 za raèun v imenu druge pravne osebe (DPO)';
  v_opisi('DPO_VR2') := 'Vrstica 2 za drugo pravno osebo (DPO)';
  v_opisi('DPO_VR3') := 'Vrstica 3 za drugo pravno osebo (DPO)';
  v_opisi('DPO_VR4') := 'Vrstica 4 za drugo pravno osebo (DPO)';
  v_opisi('DPO_VR5') := 'Vrstica 5 za drugo pravno osebo (DPO)';
  v_opisi('DPO_VR6') := 'Vrstica 6 za drugo pravno osebo (DPO)';
  v_opisi('ECRDEBUG') := 'Debug beleženje za ECR POS terminal';
  v_opisi('ECRIP') := 'IP naslov ECR POS terminala';
  v_opisi('ECRPAY') := 'Vklop kartiènega plaèevanja prek ECR terminala';
  v_opisi('ECRPAY262') := 'Uporaba ECR protokola verzije 2.62';
  v_opisi('ECRPORT') := 'Omrežni TCP port ECR POS terminala';
  v_opisi('ECRPRINT') := 'Tiskanje banènega slipa prek blagajne (ECR)';
  v_opisi('ECRREFUND') := 'Omogoèena refundacija (dobropis) na ECR terminalu';
  v_opisi('ECRRRNMESTO') := 'Položaj RRN številke v ECR sporoèilu';
  v_opisi('ECRSTORNO') := 'Omogoèen storno transakcije na ECR terminalu';
  v_opisi('ECRZABA') := 'Specifièen ECR naèin za Zagrebaèko banko (ZABA)';
  v_opisi('EDENAR') := 'Vklop sistema e-denar (zapestnice/kartice)';
  v_opisi('EDITKOLICINAADD') := 'Urejanje kolièine prišteva k obstojeèi';
  v_opisi('EKRAN1280') := 'Fiksna velikost okna aplikacije 1280x720 (Windows)';
  v_opisi('ERRLOG') := 'Beleženje napak v lokalni dnevnik';
  v_opisi('ESCPREDAL') := 'ESC koda za odpiranje denarnega predala';
  v_opisi('FISKALNOENAKO') := 'Samo enaka fiskalna plaèila na enem raèunu';
  v_opisi('FORCETABLETSCREEN') := 'Vsili tablièni prikaz zaslona na telefonu';
  v_opisi('HIDPRIJAVA') := 'Prijava v blagajno z USB HID RFID èitalnikom';
  v_opisi('HIDPRIJAVAFS') := 'HID RFID prijava v celozaslonskem naèinu (Full Screen)';
  v_opisi('HISOBRATI') := 'Dovoljeni hotelski obrati za plaèilo na sobo';
  v_opisi('HITRETIPKE5X5') := 'Prikaz mreže hitrih tipk 5x5 (Windows)';
  v_opisi('HODNAROCILA') := 'Uporaba hodov pri naroèanju jedi';
  v_opisi('HOTELKREDIT0') := 'Dovoljeno plaèilo Hotel Kredit pri stanju 0';
  v_opisi('HOTKEY3PLACILOID') := 'ID plaèila za hitro tipko plaèila št. 3';
  v_opisi('HOTKEY4PLACILOID') := 'ID plaèila za hitro tipko plaèila št. 4';
  v_opisi('HOTKEY5PLACILOID') := 'ID plaèila za hitro tipko plaèila št. 5';
  v_opisi('HTFONTANDROID') := 'Velikost pisave na hitrih tipkah (Android)';
  v_opisi('HTPLACILOPOTRDI') := 'Potrditev plaèila pri hitri tipki';
  v_opisi('ICEPOS') := 'Vklop starejšega ICE5500 POS terminala';
  v_opisi('INKASOANALITIKA') := 'Analitièni izpis inkasa po osebah in plaèilih';
  v_opisi('INTERVALIZPISANI') := 'Èasovni interval prikaza izpisanih raèunov (min)';
  v_opisi('IZPISANIVIDNIDO') := 'Èas vidnosti izpisanih raèunov za natakarja (min)';
  v_opisi('IZPISOPOMBARACUN') := 'Izpis opombe raèuna na papir';
  v_opisi('IZPISRACUNAPARALEL') := 'Vzporedno tiskanje raèuna';
  v_opisi('KBPSLIMIT') := 'Omejitev hitrosti prenosa (Kbps)';
  v_opisi('KKARTICATIPPARTNERROCNO') := 'Tip partnerja za roèni vnos kreditne kartice';
  v_opisi('KKARTICA_KUPECID_ROCNO') := 'Privzeti ID kupca pri roènem vnosu kartice';
  v_opisi('KKARTICA_TIPPARTNER_ROCNO') := 'Alias za KKARTICATIPPARTNERROCNO (RosKasa Android)';
  v_opisi('KKROCNO') := 'Roèni vnos plaèila s kreditno kartico';
  v_opisi('KLAVZULAFAKTURA') := 'Besedilo zakonske klavzule na fakturi';
  v_opisi('KLAVZULAFAKTURADAVEK0') := 'Klavzula na fakturi pri stopnji DDV 0 %';
  v_opisi('KOREKCIJAGUMBMIZE') := 'Korekcija širine/roba gumbov miz na Androidu';
  v_opisi('KREDKARTICA_KUPECID') := 'Privzeti ID kupca/kreditorja za kreditne kartice';
  v_opisi('KREDKARTICA_KUPECID_DINERS') := 'ID kupca/kreditorja za kartico Diners';
  v_opisi('KRONOLOGIZKLOP') := 'Izklop zapisovanja v kronologijo';
  v_opisi('LANGAPP') := 'Jezik uporabniškega vmesnika aplikacije';
  v_opisi('LESTVICAEP') := 'Prikaz lestvice enot prodaje pri deljeni prodaji';
  v_opisi('LESTVICAEPHT') := 'Prikaz lestvice enot prodaje na hitrih tipkah';
  v_opisi('LOGIRAJAKTIVNOST') := 'Beleženje aktivnosti uporabnika v kronologijo';
  v_opisi('LOGOUTCAS') := 'Èas neaktivnosti do samodejne odjave (s)';
  v_opisi('LOKATORJI') := 'Uporaba lokatorjev miz/gostov za naroèila';
  v_opisi('MAXDNINAZAJ') := 'Najveèje število dni nazaj za iskanje raèunov';
  v_opisi('MAXIZPISOVRACUNA') := 'Najveèje dovoljeno število izpisov/kopij raèuna';
  v_opisi('METRAAKTIVNA') := 'Vklop komunikacije z Metra bazenskim sistemom';
  v_opisi('METRAAREACODE') := 'Metra koda obmoèja za prikaz zasedenosti';
  v_opisi('METRACITALEC') := 'Uporaba RFID èitalca za Metra sistem';
  v_opisi('METRADEVICE') := 'Metra ID naprave (èitalca)';
  v_opisi('METRAHEXTODEC') := 'Pretvorba HEX kode kartice v DEC za Metro';
  v_opisi('METRAISSUECOUNT') := 'Metra števec izdaj (Issue Count)';
  v_opisi('METRALOG') := 'Beleženje XML komunikacije z Metra sistemom';
  v_opisi('METRAPOS') := 'Številka prodajnega mesta (POS) v Metra sistemu';
  v_opisi('METRAQRKODA') := 'Tiskanje Metra vstopnic s QR kodo';
  v_opisi('METRASTORNOKONTROLA') := 'Kontrola aktivnosti RFID medija pred stornom';
  v_opisi('METRATIMEOUT') := 'Èasovna omejitev (timeout) za Metra API (ms)';
  v_opisi('METRAURL') := 'URL naslov lokalnega Metra API vmesnika';
  v_opisi('METRAUSER') := 'Uporabniška oznaka za Metra API';
  v_opisi('METRAUSERDATA') := 'Dodatni uporabniški podatek za Metra API';
  v_opisi('METRAWBCCODE') := 'Metra WBC koda medija/vstopnice';
  v_opisi('MIZEINRACUNI') := 'Združen pogled miz in odprtih raèunov';
  v_opisi('MODELCENA2') := 'Naèin prikaza artiklov ob aktivni Ceni 2';
  v_opisi('NAPITNINAPOS') := 'Vnos napitnine na SoftPOS / POS aplikaciji';
  v_opisi('NAPITNINAROS') := 'Vnos napitnine v aplikaciji RosKasa';
  v_opisi('NAPITNINE') := 'Vklop vnosa in obraèuna napitnin';
  v_opisi('NAPITNINEPROCENTKUH') := 'Odstotek napitnine namenjen kuhinji';
  v_opisi('NAROCILOSTORNODO') := 'Èasovna omejitev storna poslanega naroèila (min)';
  v_opisi('NEPRINTAMNART1') := 'Ne tiskaj naroèil za tiskalnik 1';
  v_opisi('NEPRINTAMNART2') := 'Ne tiskaj naroèil za tiskalnik 2';
  v_opisi('NEPRINTAMNART3') := 'Ne tiskaj naroèil za tiskalnik 3';
  v_opisi('NEPRINTAMNART4') := 'Ne tiskaj naroèil za tiskalnik 4';
  v_opisi('NISTORNONAROCILA') := 'Prepoved storna že izpisanega naroèila';
  v_opisi('NIVO4IDVOUCHER') := 'Šifra Nivo 4 artikla za izpis voucherja';
  v_opisi('NOVAVRSTICANAROCILA') := 'Vsak dodan artikel v novo vrstico naroèila';
  v_opisi('OBRACUNANDROID') := 'Dovoli izvedbo obraèuna na Android napravi';
  v_opisi('OBRACUNBREZIZPISA') := 'Izvedba obraèuna brez tiskanja potrdila';
  v_opisi('OBRACUNDOVOLJEN') := 'Dovoli zagon obraèuna na blagajni';
  v_opisi('OBROKI') := 'Pregled obrokov hotelskih gostov (Zajtrk/Kosilo/Veèerja)';
  v_opisi('ODJAVA') := 'Prikaz gumba Odjava in odjava ob zaklepu';
  v_opisi('ODJAVADIALOG') := 'Potrditveno okno pri odjavi operaterja';
  v_opisi('ODJAVAPOIZPISU') := 'Avtomatska odjava po izpisu raèuna';
  v_opisi('ODJAVAPONAROCILU') := 'Avtomatska odjava po oddaji naroèila';
  v_opisi('OPOMBETABELAOFF') := 'Izklop prednastavljene tabele opomb';
  v_opisi('OVERRIDESTORNOPOSLAN') := 'Dovoli urejanje poslanih pozicij (brez prioritete)';
  v_opisi('OVERRIDESTORNOPOSLANONAROCILO') := 'Alias za OVERRIDESTORNOPOSLAN (RosKasa Android)';
  v_opisi('PARTNERFURS') := 'Pošiljanje davène št. kupca (partnerja) na FURS';
  v_opisi('PAYTENA') := 'Vklop Payten / NLB SoftPOS plaèil (Android)';
  v_opisi('PAYTENAACTIVITIES') := 'Splash/zagonska aktivnost Payten aplikacije';
  v_opisi('PAYTENAACTIVITYMAIN') := 'Glavni Android paket Payten aplikacije';
  v_opisi('PAYTENAPIN') := 'PIN koda za Payten aplikacijo';
  v_opisi('PAYTENAROSPACKAGE') := 'Android paket povratne ROS aplikacije za Payten';
  v_opisi('PAYTENASTORNO') := 'Omogoèen storno plaèila prek Payten aplikacije';
  v_opisi('PETEKWEND') := 'Štetje petka kot vikend za Ceno 2';
  v_opisi('PINLOGIN') := 'Prikaz tipkovnice za prijavo s PIN kodo';
  v_opisi('PLACILAENABLED') := 'Omogoèen zavihek in izvedba plaèil';
  v_opisi('PLACILAFAKTURA') := 'Naèini plaèila, ki se obravnavajo kot faktura';
  v_opisi('PLACILANIZPOGOJ') := 'Plaèila z dodatnim vnosom podatkov (HIT)';
  v_opisi('PLACILAPODPIS') := 'Plaèila, ki zahtevajo podpis gosta';
  v_opisi('PLACILA_FIKSNI_KUPEC') := 'Dovoljeni ID-ji plaèil s fiksnim kupcem v oknu plaèil';
  v_opisi('PLACILOHK') := 'ID plaèila za Hotel Kredit kontrolo';
  v_opisi('PLUAKTIVEN') := 'Iskanje in dodajanje artiklov po PLU kodi';
  v_opisi('PODATKINANAPRAVI') := 'Lokalno shranjevanje podatkov na napravi';
  v_opisi('POMTIPKE_POS_ID') := 'Nadomestni ID kompleta hitrih tipk';
  v_opisi('POPUST99PROPORCIALNO') := 'Popust 99 od neto zneska (ZNESEK - ZNESEK_POPUST)';
  v_opisi('POPUSTLOJALNOST') := 'Vklop popusta na kartico lojalnosti';
  v_opisi('POSICEBREZSLIP') := 'ICEPOS naèin brez slipa (RS232 DLL / trigger)';
  v_opisi('POSICEPRINT') := 'Tiskanje potrdil prek POSICE vmesnika';
  v_opisi('PRAZNIKI') := 'Upoštevanje praznikov za preklop na Ceno 2';
  v_opisi('PRAZNIKIOBRAT') := 'Šifra obrata za koledar praznikov';
  v_opisi('PRINTALIGNLEFT') := 'Leva poravnava pri tiskanju raèuna';
  v_opisi('PRINTAMSLIPNARACUN') := 'Tiskanje POS slipa na isti trak za raèunom';
  v_opisi('PRINTAMSTORNONAROCILA') := 'Tiskanje storno bona ob brisanju naroèila';
  v_opisi('PRINTBLOK') := 'Lokalno tiskanje naroèilnih blokov na mobilnem tiskalniku';
  v_opisi('PRINTBLOKINNAROCILO') := 'Tiskanje naroèila na lokalni blok IN kuhinjo/šank';
  v_opisi('PRINTBLOKNIKAMOR') := 'Popoln izklop tiskanja naroèil';
  v_opisi('PRINTBLOKPAVZA') := 'Pavza med tiskanjem bloka in raèuna (ms)';
  v_opisi('PRINTBREZTISKALNIKA') := 'Delovanje blagajne brez fiziènega tiskalnika';
  v_opisi('PRINTEROPTIPOS32') := 'Ime vgrajenega Bluetooth tiskalnika (OptiPos/Sunmi)';
  v_opisi('PRINTERRACUN') := 'Alias za PRINTER_RACUNI (RosKasa Android)';
  v_opisi('PRINTERRACUNI') := 'Alias za PRINTER_RACUNI (RosKasa Android)';
  v_opisi('PRINTER_RACUN') := 'Alias za PRINTER_RACUNI (RosKasa Android)';
  v_opisi('PRINTER_RACUNI') := 'Prepis tiskalnika raèunov prek MOBINI (RosKasa Android)';
  v_opisi('PRINTNAROCILALOKALNO') := 'Lokalno tiskanje naroèil na Windows tiskalnik';
  v_opisi('PRINTOFF') := 'Izklop vseh izpisov na tiskalnik';
  v_opisi('PRINTVOUCHER') := 'Tiskanje voucherja / izdajnega bloka za artikle';
  v_opisi('PROCENTNIVELACIJE') := 'Najveèji dovoljen odstotek nivelacije cene';
  v_opisi('QRKODAWEBLINK') := 'Spletni naslov za dodatno QR kodo na dnu raèuna';
  v_opisi('QRKODAWEBLINKNASLOV') := 'Naslov nad dodatno QR kodo na raèunu';
  v_opisi('RACUNISOLAHKOFAKTURE') := 'Omogoèi izdajo faktur na blagajni';
  v_opisi('RAJONDEFAULT') := 'Privzeto izbran rajon miz ob zagonu';
  v_opisi('RAJONI') := 'Vklop delitve miz po rajonih';
  v_opisi('RAZLOGSTORNO') := 'Obvezen vnos razloga pri stornu raèuna';
  v_opisi('RECOVERTAPON') := 'Vklop samodejnega reševanja prekinjenih TapOn transakcij';
  v_opisi('REPORTFORMAT') := 'Oblika izpisa obraèunov in poroèil';
  v_opisi('REPREZENTANCAPOFIRMAH') := 'Filtriranje partnerjev reprezentance po firmi';
  v_opisi('SIX2ACTIVE') := 'Aktivacija drugega (TIM v2) SixPay vmesnika';
  v_opisi('SIXCDLL') := 'Uporaba C DLL knjižnice (TimApi.dll) za SixPay';
  v_opisi('SIXCDLLPATH') := 'Pot do mape s knjižnico TimApi.dll';
  v_opisi('SIXNAPITNINE') := 'Omogoèena napitnina na SixPay POS terminalu';
  v_opisi('SIXPAY') := 'Vklop kartiènega plaèevanja prek SixPay/Worldline POS';
  v_opisi('SIXPAYPRINT') := 'Tiskanje SixPay banènega slipa na blagajni';
  v_opisi('SIXPAYRESET') := 'Samodejni reset SixPay terminala';
  v_opisi('SIXPAYSTORNO') := 'Dovoli storno transakcije na SixPay terminalu';
  v_opisi('SIXPAYTHREAD') := 'Izvajanje SixPay komunikacije v loèeni niti';
  v_opisi('SIXPOSID') := 'Oznaka blagajne (POS ID) za SixPay';
  v_opisi('SIXTAP') := 'Vklop Worldline TapOn / SixTap kartiènih plaèil (Android)';
  v_opisi('SIXTAPPRINT') := 'Tiskanje banènega slipa za raèunom (SixTap)';
  v_opisi('SIXTAPSTATUS') := 'Alias za SIXTAP_STATUS (RosKasa Android)';
  v_opisi('SIXTAPSTORNO') := 'Dovoli storno kartiènega plaèila prek SixTap/TapOn';
  v_opisi('SIXTAPSTORNOZADNJI') := 'Dovoli SixTap storno samo za zadnjo transakcijo';
  v_opisi('SIXTAPWPI_VERSION') := 'Verzija Worldline WPI protokola za TapOn';
  v_opisi('SIXTAP_AUTO_LAST') := 'Samodejna poizvedba zadnje TapOn transakcije';
  v_opisi('SIXTAP_DEBUG') := 'Podrobno beleženje Worldline TapOn komunikacije';
  v_opisi('SIXTAP_FORMAT') := 'Format zapisa sporoèil za SixTap/TapOn';
  v_opisi('SIXTAP_MANUAL_LAST') := 'Roèna poizvedba zadnje TapOn transakcije (tipka Tap On)';
  v_opisi('SIXTAP_STATUS') := 'Prikaz statusa Worldline TapOn (RosKasa Android)';
  v_opisi('SIXTERMINALIDIP') := 'IP naslov in port SixPay POS terminala';
  v_opisi('SIXUSERID') := 'Uporabniški ID za SixPay terminal';
  v_opisi('SKRIJGUMBIZKLOP') := 'Skrij gumb za izhod/izklop aplikacije';
  v_opisi('SKUPINENASOBO') := 'Knjiženje plaèila na sobo prek skupine';
  v_opisi('SLIPPOSICE') := 'Zastarelo - izpis slipa za POSICE (ni v globals.pas)';
  v_opisi('SORTPLACILA') := 'Sortiranje seznama naèinov plaèil';
  v_opisi('STDNIVALUTA') := 'Privzeto število dni valute za fakture';
  v_opisi('STKOPIJSLIP') := 'Število kopij banènega POS slipa';
  v_opisi('STORNOOSEBASTORNIRAL') := 'Ohrani izvirnega izdajatelja na storno raèunu';
  v_opisi('STORNOPOSICE') := 'Dovoli storno transakcije prek ICEPOS';
  v_opisi('STORNOPOSOVERRIDE') := 'Obvod kontrol pri stornu POS transakcije';
  v_opisi('STORNOPOSVIRTUAL') := 'Virtualni storno kartiènega plaèila brez POS terminala';
  v_opisi('STORNORAZLOGVR') := 'Obvezen vnos razloga pri stornu vrstice (pozicije)';
  v_opisi('TABFUNKCIJE') := 'Zastarelo - prikaz zavihka funkcij (ni v globals.pas)';
  v_opisi('TAPONRECOVERINTENT') := 'Novi intent mehanizem za TapOn recovery';
  v_opisi('TAPONRECOVERLOGOUT') := 'Odjava operaterja po TapOn recovery dogodku';
  v_opisi('TBDONATORON') := 'Vklop vnosa donatorja pri turistiènih bonih';
  v_opisi('TENZORGAT') := 'Vklop Tenzor GAT kontrolnega vmesnika';
  v_opisi('TENZORIP') := 'IP naslov Tenzor GAT strežnika/èitalca';
  v_opisi('TENZORLOG') := 'Beleženje komunikacije s Tenzor sistemom';
  v_opisi('TENZORMID') := 'Tenzor oznaka tipa medija (MID)';
  v_opisi('TENZORPORT') := 'Omrežni port Tenzor GAT sistema';
  v_opisi('TENZORZAMUDNINA') := 'Nastavitev obraèuna zamudnine za Tenzor';
  v_opisi('THREADIZPIS') := 'Izpis raèunov v loèeni niti (thread)';
  v_opisi('THREADNAROCILO') := 'Pošiljanje naroèil v loèeni niti (thread)';
  v_opisi('THREADODPRTIIZPISANI') := 'Nalaganje odprtih/izpisanih raèunov v loèeni niti';
  v_opisi('THREADSTORNO') := 'Izvajanje storna v loèeni niti (thread)';
  v_opisi('THREADT') := 'Splošni vklop pomožnih niti (ThreadT)';
  v_opisi('THREADVSE') := 'Izvajanje vseh glavnih operacij v loèenih nitih';
  v_opisi('TIMEOUTCONNECT') := 'Timeout za vzpostavitev povezave s strežnikom (ms)';
  v_opisi('TIMEOUTRECEIVE') := 'Timeout za prejem odgovora s strežnika (ms)';
  v_opisi('TIMEOUTSEND') := 'Timeout za pošiljanje zahteve na strežnik (ms)';
  v_opisi('TIMERENABLEEKRAN') := 'Varnostni èas za odklep zaslona po akciji (ms)';
  v_opisi('TIPKAGOTOVINA') := 'Prikaz hitre tipke GOTOVINA';
  v_opisi('TIPKE_POS_ID') := 'Nastavlja se v MobileSetup polju (v MOBINI uporabi POMTIPKE_POS_ID)';
  v_opisi('TIPQRKODE') := 'Tip izpisa QR kode za Windows tiskalnik';
  v_opisi('TISKAMTEXT') := 'Tiskanje raèuna v èistem tekstovnem naèinu';
  v_opisi('TISKANJEINICIALKE') := 'Izpis inicialk natakarja na raèunu namesto polnega imena';
  v_opisi('TISKANJEPAVZA') := 'Pavza s potrditvijo za trganje papirja pri tiskanju';
  v_opisi('TURBONIAKTIVNI') := 'Vklop plaèevanja s turistiènimi boni';
  v_opisi('TURBONIMINZNESEK') := 'Minimalni znesek za korišèenje turistiènega bona';
  v_opisi('TURBONINIVO1OK') := 'Dovoljeni Nivo 1 oddelki za turistiène bone';
  v_opisi('UPOSTEVAMZGORAJSPODAJ') := 'Upoštevanje zgornje/spodnje meje ali postavitve';
  v_opisi('VALUTID') := 'Valú Terminal ID za mobilno plaèevanje Valú';
  v_opisi('VIDNIVSIRACUNI') := 'Prikaz vseh odprtih raèunov (zastarelo - glej prioritete)';
  v_opisi('VKR') := 'Zastarelo v MOBINI - nastavlja se v Prioritetah (VKR)';
  v_opisi('VNOSCENEZAVSE') := 'Dovoli roèni vnos/popravek cene artiklov';
  v_opisi('VRACILONUM') := 'Vnos prejetega zneska in izraèun vraèila gotovine';
  v_opisi('WEBNAROCILA') := 'Vklop sprejemanja spletnih (WEB) naroèil';
  v_opisi('WINDOWSDOUBLECLICK') := 'Izbira artikla v ceniku z dvojnim klikom (Windows)';
  v_opisi('WINDOWSPRINTER') := 'Tiskanje prek Windows tiskalniškega gonilnika';
  v_opisi('WSRECONNECT') := 'Samodejna ponovna vzpostavitev Web Service povezave';
  v_opisi('ZAMENJAVAMARKEREDIT') := 'Dovoli prosto urejanje besedila markerja pri zamenjavi';
  v_opisi('ZAMENJAVAMARKERMIZE') := 'Dovoli zamenjavo mize / markerja odprtega raèuna';
  v_opisi('ZAMUDAMINUTE') := 'Èasovni interval obraèuna zamudnine (bazeni/Metra)';

  -- Samodejno obdelaj vse obstojece MOBINI / MOBINI2 stolpce v MOBILE_SETUP in MOBILE
  FOR t IN (
    SELECT owner, table_name, column_name, data_type
      FROM all_tab_columns
     WHERE owner = UPPER(c_owner)
       AND table_name IN ('MOBILE_SETUP', 'MOBILE')
       AND column_name IN ('MOBINI', 'MOBINI2')
     ORDER BY CASE table_name WHEN 'MOBILE_SETUP' THEN 1 ELSE 2 END, column_name
  ) LOOP
    v_tables_found := v_tables_found + 1;
    v_rows_nonnull := 0;
    v_rows_checked := 0;
    v_rows_updated := 0;
    v_keys_updated := 0;

    EXECUTE IMMEDIATE
      'SELECT COUNT(*) FROM ' || t.owner || '.' || t.table_name || ' WHERE ' || t.column_name || ' IS NOT NULL'
      INTO v_rows_nonnull;

    OPEN v_cur FOR
      'SELECT ROWID, ' || t.column_name || ' FROM ' || t.owner || '.' || t.table_name ||
      ' WHERE ' || t.column_name || ' IS NOT NULL AND INSTR(LOWER(' || t.column_name || '), ''"naziv"'') > 0';

    LOOP
      FETCH v_cur INTO v_rowid, v_json;
      EXIT WHEN v_cur%NOTFOUND;
      v_rows_checked := v_rows_checked + 1;
      v_new := v_json;

      v_key := v_opisi.FIRST;
      WHILE v_key IS NOT NULL LOOP
        IF INSTR(UPPER(v_new), '"' || v_key || '"') > 0 THEN
          v_opis := v_opisi(v_key);

          IF REGEXP_LIKE(v_new, '"naziv"[[:space:]]*:[[:space:]]*"' || v_key || '"[^}]*"opis"[[:space:]]*:', 'in') THEN
            -- Objekt ZE ima kljuc "opis" -> posodobi vrednost
            IF c_only_if_empty THEN
              v_pattern := '("naziv"[[:space:]]*:[[:space:]]*"' || v_key || '"[^}]*"opis"[[:space:]]*:[[:space:]]*)("[[:space:]]*"|null)';
            ELSE
              v_pattern := '("naziv"[[:space:]]*:[[:space:]]*"' || v_key || '"[^}]*"opis"[[:space:]]*:[[:space:]]*)("[^"]*"|null)';
            END IF;
            v_repl := '\1"' || v_opis || '"';
          ELSIF c_add_missing_opis THEN
            -- Objekt NIMA kljuca "opis" -> dodaj , "opis": "..." pred zaklepajem }
            v_pattern := '("naziv"[[:space:]]*:[[:space:]]*"' || v_key || '"[^}]*?)([[:space:]]*})';
            v_repl := '\1, "opis": "' || v_opis || '"\2';
          ELSE
            v_pattern := NULL;
          END IF;

          IF v_pattern IS NOT NULL THEN
            DECLARE
              v_before CLOB := v_new;
            BEGIN
              v_new := REGEXP_REPLACE(v_new, v_pattern, v_repl, 1, 0, 'in');
              IF DBMS_LOB.COMPARE(v_before, v_new) <> 0 THEN
                v_keys_updated := v_keys_updated + 1;
              END IF;
            END;
          END IF;
        END IF;
        v_key := v_opisi.NEXT(v_key);
      END LOOP;

      IF DBMS_LOB.COMPARE(v_json, v_new) <> 0 THEN
        v_rows_updated := v_rows_updated + 1;
        IF NOT c_dry_run THEN
          EXECUTE IMMEDIATE
            'UPDATE ' || t.owner || '.' || t.table_name || ' SET ' || t.column_name || ' = :1 WHERE ROWID = :2'
            USING v_new, v_rowid;
        END IF;
      END IF;
    END LOOP;
    CLOSE v_cur;

    DBMS_OUTPUT.PUT_LINE('------------------------------------------------------------');
    DBMS_OUTPUT.PUT_LINE('Tabela/stolpec     : ' || t.owner || '.' || t.table_name || '.' || t.column_name || ' (' || t.data_type || ')');
    DBMS_OUTPUT.PUT_LINE('Nacin              : ' || CASE WHEN c_dry_run THEN 'DRY-RUN (brez zapisa)' ELSE 'UPDATE IZVEDEN (potreben COMMIT)' END);
    DBMS_OUTPUT.PUT_LINE('Vrstic NOT NULL    : ' || v_rows_nonnull);
    DBMS_OUTPUT.PUT_LINE('Vrstic z "naziv"   : ' || v_rows_checked);
    DBMS_OUTPUT.PUT_LINE('Spremenjenih vrstic: ' || v_rows_updated);
    DBMS_OUTPUT.PUT_LINE('Posodobljenih opis.: ' || v_keys_updated);
  END LOOP;

  IF v_tables_found = 0 THEN
    DBMS_OUTPUT.PUT_LINE('OPOZORILO: V shemi ' || c_owner || ' ni najdenih stolpcev MOBINI/MOBINI2 v MOBILE_SETUP ali MOBILE!');
  END IF;
END;
/

-- Po preverjanju izpisa v DBMS Output nastavi c_dry_run := FALSE, ponovno pozeni in izvedi:
-- COMMIT;
