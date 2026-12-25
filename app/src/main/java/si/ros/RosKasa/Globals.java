package si.ros.RosKasa;

import android.content.Context;
import android.util.Log;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.PrintWriter;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.math.BigDecimal;
import si.ros.RosKasa.models.MobileSetupTp;
import si.ros.RosKasa.ui.CenikListAdapter;
import si.ros.RosKasa.models.HitraTipkaTp;
import si.ros.RosKasa.models.RacunSeznamItem;
import si.ros.RosKasa.models.RacunTp;
import si.ros.RosKasa.models.PozicijaTp;
import si.ros.RosKasa.models.NacPlacTp;
import si.ros.RosKasa.models.PlaciloTp;
import si.ros.RosKasa.models.CenikVrVrTp;
import si.ros.RosKasa.models.DodatekTp;
import si.ros.RosKasa.models.MizaTp;
import si.ros.RosKasa.models.OsebaTp;
import si.ros.RosKasa.models.PrioritetaProjektaTp;
import si.ros.RosKasa.models.TarifaTp;
import si.ros.RosKasa.models.StornoRazlogTp;
import si.ros.RosKasa.models.LojalnostnaTp;

public class Globals {
    private static final String TAG = "Globals";
    private static volatile Globals instance;

    // Cache za statične šifrante (cenik in hitre tipke)
    private final List<CenikListAdapter.CenikItem> cachedCenik = new ArrayList<>();
    private final List<CenikListAdapter.CenikItem> cachedSortedCenik = new ArrayList<>();
    private boolean cachedSortedCenikValid = false;
    private boolean cachedSortedCenikCena2 = false;
    private boolean cachedSortedCenikAllow0 = false;
    private boolean cachedSortedCenikCena0Dov = false;
    private int cachedSortedCenikModelCena2 = 1;
    public enum SeznamPlacanoMode {
        UNKNOWN,
        SUPPORTED,
        LEGACY
    }

    private final List<RacunSeznamItem> cachedOpenAccounts = new ArrayList<>();
    private volatile SeznamPlacanoMode seznamPlacanoMode = SeznamPlacanoMode.UNKNOWN;
    private volatile String seznamPlacanoServerUrl = "";
    private String praznikiCheckedDate = "";
    private final List<HitraTipkaTp> cachedHitreTipke = new ArrayList<>();
    private final List<CenikVrVrTp> cachedCenikVrVr = new ArrayList<>();
    private final List<DodatekTp> cachedDodatki = new ArrayList<>();
    private final java.util.Map<String, BigDecimal> cachedCenikVrCene = new java.util.HashMap<>();
    private final List<StornoRazlogTp> cachedStornoRazlogi = new ArrayList<>();
    private final List<LojalnostnaTp> cachedLojalnostna = new ArrayList<>();
    private final Map<Integer, String> nivo4NazivLookup = new java.util.concurrent.ConcurrentHashMap<>();

    // Šifranti iz MobileSetup
    private final List<OsebaTp> cachedOsebje = new ArrayList<>();
    private final List<PrioritetaProjektaTp> cachedPrioritete = new ArrayList<>();
    private final List<TarifaTp> cachedTarife = new ArrayList<>();
    private final List<MizaTp> cachedMize = new ArrayList<>();
    private final List<Integer> cachedRajoni = new ArrayList<>();

    // Trenutno prijavljena oseba (natakar)
    private OsebaTp tekocaOseba;
    private int tekocaOsebaId = 0;
    private String tekocaOsebaNaziv = "";
    private int vlogaOsebe = 1;
    private int maxPopOseba = 0;

    // Payment methods cache (getNacPlac2) in seznam dovoljenih plačilnih sredstev (MOBILE_SETUP_PLACILA)
    private final List<NacPlacTp> cachedPlacila = new ArrayList<>();
    private final List<Integer> placilnaSredstva = new ArrayList<>();

    // Device & Session
    private int mobileId = 1;
    private String serverUrl = "";
    private String token = "";
    private String fault = "";
    private String casGetAppConfig = "";
    private String napakaZagona = "";

    // Active Bill / State
    private int activeRacunId = 0;
    private RacunTp currentRacun;
    private static final java.util.concurrent.atomic.AtomicInteger localNegativeRacunCounter = new java.util.concurrent.atomic.AtomicInteger(-1);

    public static int getNextNegativeRacunId() {
        return localNegativeRacunCounter.getAndDecrement();
    }

    public static String preveriMarker(String pvstop) {
        if (pvstop == null) return "";
        StringBuilder sb = new StringBuilder();
        for (char c : pvstop.toCharArray()) {
            if (Character.isLetterOrDigit(c) || Character.isWhitespace(c)) {
                sb.append(c);
            }
        }
        return sb.toString().trim();
    }

    // NFC Settings
    private boolean pNfc = false; // [MOBILE_SETUP.NFCPRIJAVA] Omogoči prijavo natakarja z NFC kartico na Android napravi (D)
    private boolean pnfcprijava = false; // [MOBILE_SETUP.NFCPRIJAVA] Aktivno stanje prijave z NFC kartico (MOBILE_SETUP.NFCPRIJAVA; izklopi ANDROIDNFCIZKLOP=D)
    private boolean androidNfcIzklop = false; // Izklop NFC prijave na Android napravi

    // General Setup Parameters
    private Integer fiskalizacija; // [MOBILE_SETUP.FISKALIZACIJA] Določa, ali se računi davčno potrjujejo
    private String davcnaZaFurs = ""; // [MOBILE_SETUP.DAVCNA_ZAFURS] Davčna številka podjetja za FURS potrjevanje
    private boolean pogrinjki = false; // [MOBILE_SETUP.VNOSPOGRINJKOV] Omogoči vnos števila pogrinjkov (gostov) pri odprtju računa (D)
    private boolean barvamTipke = false; // [MOBILE_SETUP.HTCOLOR] Vklop barvnega označevanja hitrih tipk (D)
    private String aktivenStyle = ""; // [MOBILE_SETUP.HTSTYLENAME] Barvna tema/stil hitrih tipk (npr. Style1)
    private Integer fPosId; // [MOBILE_SETUP.F_POS_ID] Oznaka elektronske naprave na davčno potrjenem računu (FURS)
    private Integer fPoslovniProstorId; // [MOBILE_SETUP.F_POSLOVNI_PROSTOR_ID] Oznaka poslovnega prostora na davčno potrjenem računu (FURS)
    private String nazivMobile = ""; // [MOBILE_SETUP.NAZIV] Naziv prodajnega mesta/blagajne v aplikaciji
    private int tipkePosId = 512200; // Nastavlja se v MobileSetup polju (v MOBINI uporabi POMTIPKE_POS_ID)
    private int pomTipkePosId = 512200; // Nadomestni ID kompleta hitrih tipk
    private Integer tocilnicaId; // [MOBILE_SETUP.TOCILNICA_ID] Stroškovno mesto (točilnica) za knjiženje računov, cenik, zaloge in kronologijo
    private Integer tekociStrm; // [MOBILE_SETUP.TOCILNICA_ID] Tekoče stroškovno mesto (polni se iz TOCILNICA_ID)
    private Integer kuhinjaId; // [MOBILE_SETUP.KUHINJA_ID] Kuhinja, kamor se usmerjajo naročila hrane
    private String printerRacuni = ""; // Prepis tiskalnika računov prek MOBINI (RosKasa Android)
    private String nazivPodjetja = ""; // [MOBILE_SETUP.NAZIVPODJETJA] Naziv podjetja v glavi izpisanega računa
    private String naslovPodjetja = ""; // [MOBILE_SETUP.NASLOVPODJETJA] Naslov sedeža podjetja v glavi računa
    private String ddvStevilka = ""; // [MOBILE_SETUP.DDVPODJETJA] ID za DDV podjetja v glavi računa
    private String nazivProdajnegaMesta = ""; // [MOBILE_SETUP.NAZIVPRODAJNEGAMESTA] Naziv prodajnega mesta v glavi računa
    private String nazivObratPE = ""; // [MOBILE_SETUP.OBRATPRODAJNEGAMESTA] Naziv obrata / poslovne enote v glavi računa
    private String naslovProdajnega = ""; // [MOBILE_SETUP.NASLOVPRODAJNEGA] Naslov prodajnega mesta v glavi računa

    // Discounts & Payments
    private boolean pPopustIzpisPozicije = true; // [MOBILE_SETUP.POPUSTIZPIS] Izpis popusta na posamezni poziciji računa (D = da, N = ne)
    private boolean pLojalnostPopust = false; // [POPUSTLOJALNOST] Vklop popusta na kartico lojalnosti
    private boolean pPopust99 = true; // [MOBILE_SETUP.POPUST99] Prikaže (D) ali skrije (N) gumb za skupni popust na celoten račun
    private boolean kreditnaKarticaPlacilo = false; // [MOBILE_SETUP.KKARTICEVPLACILIH] Prikaže plačilo s kreditnimi karticami v izboru plačil (D)
    private String nazivStregelVasJe = ""; // [MOBILE_SETUP.NAZIVSTREGELVASJE] Napis pred imenom natakarja na računu
    private String nazivZahvala1 = ""; // [MOBILE_SETUP.NAZIVZAHVALA1] 1. vrstica pozdrava/zahvale na dnu računa
    private String nazivZahvala2 = ""; // [MOBILE_SETUP.NAZIVZAHVALA2] 2. vrstica pozdrava/zahvale na dnu računa
    private String nazivZahvala3 = ""; // [MOBILE_SETUP.NAZIVZAHVALA3] 3. vrstica pozdrava/zahvale na dnu računa
    private String nazivZahvala4 = ""; // [MOBILE_SETUP.NAZIVZAHVALA4] 4. vrstica pozdrava/zahvale na dnu računa
    private int hisDestinacija = 0; // [MOBILE_SETUP.HIS_DESTINACIJA] Hotelska destinacija pri plačilu na sobo
    private int hisObrat = 0; // [MOBILE_SETUP.HIS_OBRAT] Hotelski obrat pri plačilu na sobo (tudi fallback obrat za kronologijo)

    // Printer Settings & ESC Codes
    private int printerSteviloZnakov = 42; // [MOBILE_SETUP.SET_TISKALNIKOV] Širina papirja v znakih (vrednost 48 se samodejno zniža na 42)
    private String escAlignCenter = "";
    private String escAlignLeft = "";
    private String escAlignRight = "";
    private String escBoldOff = "";
    private String escBoldOn = "";
    private String escCpi16 = "";
    private String escCpi20 = "";
    private String escCut = "";
    private String escEol = "";
    private String escInitPrint = "";
    private String escInverseOff = "";
    private String escInverseOn = "";
    private String escNewLine = "";
    private String escReset = "";
    private String escUnderlineOff = "";
    private String escUnderlineOn = "";
    private String escWidth2xOff = "";
    private String escWidth2xOn = "";
    private String escPredal = ""; // ESC koda za odpiranje denarnega predala

    // Complete MOBINI Parameters (All 240 variables from Globals.pas MobIniRead)
    private boolean upostevamZgorajSpodaj = false; // Upoštevanje zgornje/spodnje meje ali postavitve
    private boolean cenikLokalno = false; // Lokalno predpomnjenje cenika na napravi
    private int cenikStDniObnova = 3; // Število dni do samodejne osvežitve cenika
    private boolean bazenProdajaSkPaket = false; // Prodaja serijske bazenske karte kot paket
    private boolean tiskanjeInicialke = false; // Izpis inicialk natakarja na računu namesto polnega imena
    private int davkiFiskalMetoda = 0; // Metoda izračuna davkov za fiskalizacijo
    private boolean rajoni = false; // Vklop delitve miz po rajonih
    private int rajonDefault = 0; // Privzeto izbran rajon miz ob zagonu
    private int selectedRajon = -1; // -1 = še ni izbran v tej seji (uporabi rajonDefault)
    private boolean printAlignLeft = false; // Leva poravnava pri tiskanju računa
    private boolean placilaEnabled = true; // Omogočen zavihek in izvedba plačil
    private int zamudaMinute = 0; // Časovni interval obračuna zamudnine (bazeni/Metra)
    private int valutId = 0; // Valú Terminal ID za mobilno plačevanje Valú
    private boolean kronologIzklop = false; // Izklop zapisovanja v kronologijo
    private boolean debugL0 = true; // Osnovno beleženje delovanja (Debug nivo 0)
    private boolean debugL1 = false; // Razširjeno beleženje napak (Debug nivo 1)
    private boolean debugL2 = false; // Podrobno beleženje klicev (Debug nivo 2)
    private boolean debugL3 = false; // Najpodrobnejše beleženje (Debug nivo 3)
    private boolean wsReconnect = false; // Samodejna ponovna vzpostavitev Web Service povezave
    private boolean obroki = false; // Pregled obrokov hotelskih gostov (Zajtrk/Kosilo/Večerja)
    private boolean obracunBrezIzpisa = false; // Izvedba obračuna brez tiskanja potrdila
    private boolean printOff = false; // Izklop vseh izpisov na tiskalnik
    private boolean racuniSoLahkoFakture = false; // Omogoči izdajo faktur na blagajni
    private int stdNiValuta = 0; // Privzeto število dni valute za fakture
    private String klavzulaFaktura = ""; // Besedilo zakonske klavzule na fakturi
    private String klavzulaFakturaDavek0 = ""; // Klavzula na fakturi pri stopnji DDV 0 %
    private String placilaFaktura = ""; // Načini plačila, ki se obravnavajo kot faktura
    private String reportFormat = "txt"; // [REPORTFORMAT] Oblika izpisa obračunov in poročil (Delphi privzeto 'txt')
    private boolean reprezentancaPoFirmah = false; // Filtriranje partnerjev reprezentance po firmi
    private boolean lokatorji = false; // Uporaba lokatorjev miz/gostov za naročila
    private boolean barcodeProdaja = false; // Prodaja artiklov s čitalnikom črtnih kod
    private boolean barcodeNivo4 = false; // Prodaja artiklov po črtni kodi Nivo 4
    private boolean printamSlipNaRacun = true; // Tiskanje POS slipa na isti trak za računom
    private boolean skrijGumbiZklop = false; // Skrij gumb za izhod/izklop aplikacije
    private boolean akcije = false; // Vklop avtomatskih akcij in kuponov
    private boolean akcijeMize = true; // [AKCIJE_MIZE] Prikaz gumba Kupon akcija na zavihku Mize (ko je AKCIJE=D)
    private boolean akcijePlacila = true; // [AKCIJE_PLACILA] Prikaz gumba Kupon za popust na zavihku Plačila (ko je AKCIJE=D)
    private boolean inkasoAnalitika = false; // Analitični izpis inkasa po osebah in plačilih
    private boolean autoPrintRacun = false; // [AVTOMATSKIIZPISRACUNA] Avtomatski izpis računa ob polnem plačilu
    private boolean pLogout = false; // [ODJAVA] Prikaz gumba Odjava in odjava ob zaklepu
    private boolean pLogoutPoIzpisu = false; // [ODJAVAPOIZPISU] Avtomatska odjava po izpisu računa
    private boolean pLogoutPoNarocilu = false; // [ODJAVAPONAROCILU] Avtomatska odjava po oddaji naročila
    private boolean pOdjavaDialog = false; // [ODJAVADIALOG] Potrditveno okno pri odjavi operaterja
    private boolean pinLogin = true; // Prikaz tipkovnice za prijavo s PIN kodo
    private int logoutCas = 0; // Čas neaktivnosti do samodejne odjave (s)
    private boolean printamNarocila = false; // [PRINTBLOK] Lokalno tiskanje naročilnih blokov na mobilnem tiskalniku
    private boolean printBlokInNarocilo = false; // Tiskanje naročila na lokalni blok IN kuhinjo/šank
    private boolean printamNarocilaNikamor = false; // [PRINTBLOKNIKAMOR] Popoln izklop tiskanja naročil
    private boolean nePrintamNarT1 = false; // Ne tiskaj naročil za tiskalnik 1
    private boolean nePrintamNarT2 = false; // Ne tiskaj naročil za tiskalnik 2
    private boolean nePrintamNarT3 = false; // Ne tiskaj naročil za tiskalnik 3
    private boolean nePrintamNarT4 = false; // Ne tiskaj naročil za tiskalnik 4
    private int printBlokPavza = 0; // Pavza med tiskanjem bloka in računa (ms)
    private boolean printBrezTiskalnika = false; // Delovanje blagajne brez fizičnega tiskalnika
    private boolean printamVoucher = false; // [PRINTVOUCHER] Tiskanje voucherja / izdajnega bloka za artikle
    private int nivo4IdVoucher = 0; // Šifra Nivo 4 artikla za izpis voucherja
    private int napitnineProcentKuh = 0; // Odstotek napitnine namenjen kuhinji
    private boolean napitnine = false; // Vklop vnosa in obračuna napitnin
    private boolean vraciloNum = false; // Vnos prejetega zneska in izračun vračila gotovine
    private boolean croFisk = false; // Vklop hrvaške fiskalizacije
    private boolean croNapitnine = false; // Vklop vnosa napitnin za hrvaško fiskalizacijo
    private boolean sortPlacila = false; // Sortiranje seznama načinov plačil
    private String dpoVr1 = ""; // Vrstica 1 za račun v imenu druge pravne osebe (DPO)
    private String dpoVr2 = ""; // Vrstica 2 za drugo pravno osebo (DPO)
    private String dpoVr3 = ""; // Vrstica 3 za drugo pravno osebo (DPO)
    private String dpoVr4 = ""; // Vrstica 4 za drugo pravno osebo (DPO)
    private String dpoVr5 = ""; // Vrstica 5 za drugo pravno osebo (DPO)
    private String dpoVr6 = ""; // Vrstica 6 za drugo pravno osebo (DPO)
    private boolean pCheckPinPotekel = false; // [CHECKPINPOTEKEL] Preverjanje poteka veljavnosti PIN kode
    private boolean niStornoIzpisanegaNarocila = false; // [NISTORNONAROCILA] Prepoved storna že izpisanega naročila
    private boolean overrideStornoPoslanoNarocilo = false; // [OVERRIDESTORNOPOSLAN] Dovoli urejanje poslanih pozicij (brez prioritete)
    private boolean stornoRazlogVr = false; // Obvezen vnos razloga pri stornu vrstice (pozicije)
    private boolean stornoOsebaStorniral = false; // Ohrani izvirnega izdajatelja na storno računu
    private boolean stornoPosVirtual = false; // Virtualni storno kartičnega plačila brez POS terminala
    private boolean stornoPosOverride = false; // Obvod kontrol pri stornu POS transakcije
    private boolean novaVrsticaNarocila = false; // Vsak dodan artikel v novo vrstico naročila
    private boolean editKolicinaAdd = false; // Urejanje količine prišteva k obstoječi
    private boolean pluAktiven = false; // Iskanje in dodajanje artiklov po PLU kodi
    private boolean podatkiNaNapravi = false; // Lokalno shranjevanje podatkov na napravi
    private boolean izpisOpombaRacun = true; // Izpis opombe računa na papir
    private boolean zamenjavaMarkerMize = false; // Dovoli zamenjavo mize / markerja odprtega računa
    private boolean opombeTabelaOff = false; // Izklop prednastavljene tabele opomb
    private boolean zamenjavaMarkerEdit = false; // Dovoli prosto urejanje besedila markerja pri zamenjavi
    private boolean vnosCeneZaVseIni = true; // [VNOSCENEZAVSE] Dovoli ročni vnos/popravek cene artiklov
    private boolean vnosCeneZaVse = true; // Dovoli ročni vnos/popravek cene artiklov
    private boolean hodNarocila = false; // Uporaba hodov pri naročanju jedi
    private String tekociHod = "";
    private boolean printamStornoNarocila = false; // Tiskanje storno bona ob brisanju naročila
    private boolean mizeInRacuni = false; // Združen pogled miz in odprtih računov
    private boolean printNarocilaLokalno = false; // Lokalno tiskanje naročil na Windows tiskalnik
    private boolean lestvicaEpHt = true; // Prikaz lestvice enot prodaje na hitrih tipkah
    private boolean lestvicaEp = false; // Prikaz lestvice enot prodaje pri deljeni prodaji
    private boolean dnCenik = false; // Izbira cenika po delovnem nalogu
    private boolean cena0Cenik = false; // Prikaz artiklov s ceno 0 v ceniku
    private boolean cena0Dovoljena = false; // Dovoljeno dodajanje artikla s ceno 0
    private boolean popust99Proporcialno = false; // Popust 99 od neto zneska (ZNESEK - ZNESEK_POPUST)
    private int placiloHk = 0; // ID plačila za Hotel Kredit kontrolo
    private int bonNivo4Id = 0; // Šifra Nivo 4 artikla za prodajo bonov
    private double procentNivelacije = 30.0; // Največji dovoljen odstotek nivelacije cene (Delphi privzeto 30)
    private int modelCena2 = 1; // Način prikaza artiklov ob aktivni Ceni 2
    private boolean cena2Vikend = false; // Avtomatski preklop na Ceno 2 ob vikendih
    private boolean cena2PreklopOff = false; // Izklop ročnega preklopa na Ceno 2
    private boolean odpriVseRacune = false; // [VIDNIVSIRACUNI] Prikaz vseh odprtih računov (zastarelo - glej prioritete)
    private boolean razlogStorno = false; // Obvezen vnos razloga pri stornu računa
    private boolean crmAktiven = false; // Vklop CRM modula na blagajni
    private boolean skupineNaSobo = false; // Knjiženje plačila na sobo prek skupine
    private int stKopijSlip = 0; // Število kopij bančnega POS slipa
    private boolean kkRocno = false; // Ročni vnos plačila s kreditno kartico
    private int kredKarticaKupecId = 0; // Privzeti ID kupca/kreditorja za kreditne kartice
    private int kredKarticaKupecIdDiners = 0; // ID kupca/kreditorja za kartico Diners
    private int kKarticaKupecIdRocno = 0; // Privzeti ID kupca pri ročnem vnosu kartice
    private int kKarticaTippartnerRocno = 4; // Alias za KKARTICATIPPARTNERROCNO (RosKasa Android)
    private int hotkey3 = 0; // [HOTKEY3PLACILOID] ID plačila za hitro tipko plačila št. 3
    private int hotkey4 = 0; // [HOTKEY4PLACILOID] ID plačila za hitro tipko plačila št. 4
    private int hotkey5 = 0; // [HOTKEY5PLACILOID] ID plačila za hitro tipko plačila št. 5
    private boolean tipkaGotovina = true; // Prikaz hitre tipke GOTOVINA
    private int praznikiObrat = 0; // Šifra obrata za koledar praznikov
    private boolean prazniki = false; // Upoštevanje praznikov za preklop na Ceno 2
    private boolean tiskamText = false; // Tiskanje računa v čistem tekstovnem načinu
    private boolean izpisRacunaParalel = false; // Vzporedno tiskanje računa
    private boolean threadIzpis = false; // Izpis računov v ločeni niti (thread)
    private boolean threadNarocilo = false; // Pošiljanje naročil v ločeni niti (thread)
    private boolean threadOdprtiIzpisani = false; // Nalaganje odprtih/izpisanih računov v ločeni niti
    private boolean threadVse = false; // Izvajanje vseh glavnih operacij v ločenih nitih
    private boolean threadStorno = false; // Izvajanje storna v ločeni niti (thread)
    private boolean threadT = false; // Splošni vklop pomožnih niti (ThreadT)
    private boolean obracunDovoljen = true; // Dovoli zagon obračuna na blagajni (Delphi Globals.pas:357 privzeto True; izklopi le OBRACUNDOVOLJEN=N)
    private double turBoniMinZnesek = 0.0; // Minimalni znesek za koriščenje turističnega bona
    private boolean bazenCenaSerijskeKarteCenik = false; // Cena serijske bazenske karte iz cenika
    private boolean cena2Aktivna = false;
    private boolean errLog = false; // Beleženje napak v lokalni dnevnik
    private boolean partnerFurs = false; // Pošiljanje davčne št. kupca (partnerja) na FURS
    private boolean petekWend = false; // Štetje petka kot vikend za Ceno 2
    private boolean turBoniAktivni = false; // Vklop plačevanja s turističnimi boni
    private boolean tbDonatorOn = false; // Vklop vnosa donatorja pri turističnih bonih
    private boolean boldNazivPodjetja = true; // Krepki tisk naziva podjetja na računu
    private boolean fiskalnoEnako = true; // Samo enaka fiskalna plačila na enem računu
    private String turBoniNivo1Ok = ""; // Dovoljeni Nivo 1 oddelki za turistične bone
    private List<Integer> turBoniNivo1Dovoljeni = new ArrayList<>(); // [TURBONINIVO1OK] Dovoljeni Nivo 1 oddelki za turistične bone
    private String langApp = ""; // Jezik uporabniškega vmesnika aplikacije
    private boolean hotelKredit0 = false; // Dovoljeno plačilo Hotel Kredit pri stanju 0
    private boolean boniVkMd5 = false; // Obvezno MD5 preverjanje varnostne kode bona
    private int boniVkDolzina = 0; // Dolžina varnostne kode bona
    private int boniIdDolzina = 0; // Dolžina številke (ID) darilnega bona
    private String placilaNizPogoj = ""; // Plačila z dodatnim vnosom podatkov (HIT)
    private int maxIzpisovRacuna = 1; // Največje dovoljeno število izpisov/kopij računa
    private int intervalIzpisani = 0; // Časovni interval prikaza izpisanih računov (min)
    private String cenaPolnjenje = ""; // Deljena prodaja pijač glede na polnjenje
    private String hisObrati = ""; // Dovoljeni hotelski obrati za plačilo na sobo
    private int izpisaniVidniDo = 0; // Čas vidnosti izpisanih računov za natakarja (min)
    private int maxDniNazaj = 365; // Največje število dni nazaj za iskanje računov
    private int narociloStornoDo = 0; // Časovna omejitev storna poslanega naročila (min)
    private boolean htPlaciloPotrdi = false; // Potrditev plačila pri hitri tipki
    private String placilaFiksniKupec = ""; // Dovoljeni ID-ji plačil s fiksnim kupcem v oknu plačil
    private List<Integer> placilaFiksniKupecIds = new ArrayList<>(); // [PLACILA_FIKSNI_KUPEC] Dovoljeni ID-ji plačil s fiksnim kupcem v oknu plačil
    private String placilaPodpis = ""; // Plačila, ki zahtevajo podpis gosta
    private List<Integer> placilaPodpisId = new ArrayList<>(); // [PLACILAPODPIS] Plačila, ki zahtevajo podpis gosta
    private boolean brezVirtualKeyboard = false; // Izklop virtualne zaslonske tipkovnice (Windows)
    private boolean windowsDoubleClick = false; // Izbira artikla v ceniku z dvojnim klikom (Windows)
    private boolean ekran1280 = false; // Fiksna velikost okna aplikacije 1280x720 (Windows)
    private boolean posiceBrezSlip = false; // ICEPOS način brez slipa (RS232 DLL / trigger)
    private boolean posicePrint = false; // Tiskanje potrdil prek POSICE vmesnika
    private boolean stornoPosice = false; // Dovoli storno transakcije prek ICEPOS
    private boolean icePos = false; // Vklop starejšega ICE5500 POS terminala
    private boolean ecrPay = false; // Vklop kartičnega plačevanja prek ECR terminala
    private boolean ecrPay262 = false; // Uporaba ECR protokola verzije 2.62
    private boolean ecrPrint = false; // Tiskanje bančnega slipa prek blagajne (ECR)
    private boolean ecrStorno = false; // Omogočen storno transakcije na ECR terminalu
    private boolean ecrDebug = false; // Debug beleženje za ECR POS terminal
    private boolean ecrZaba = false; // Specifičen ECR način za Zagrebačko banko (ZABA)
    private boolean ecrRefund = false; // Omogočena refundacija (dobropis) na ECR terminalu
    private String ecrIp = ""; // IP naslov ECR POS terminala
    private int ecrRrnMesto = 0; // Položaj RRN številke v ECR sporočilu
    private String ecrPort = ""; // Omrežni TCP port ECR POS terminala
    private boolean sixPay = false; // Vklop kartičnega plačevanja prek SixPay/Worldline POS
    private boolean sixCdll = false; // Uporaba C DLL knjižnice (TimApi.dll) za SixPay
    private boolean sixNapitnine = false; // Omogočena napitnina na SixPay POS terminalu
    private String sixCdllPath = ""; // Pot do mape s knjižnico TimApi.dll
    private String sixCdllPathInit = ""; // [SIXCDLLPATH] Pot do mape s knjižnico TimApi.dll
    private boolean sixPayStorno = false; // Dovoli storno transakcije na SixPay terminalu
    private boolean sixPayThread = false; // Izvajanje SixPay komunikacije v ločeni niti
    private boolean sixPayReset = false; // Samodejni reset SixPay terminala
    private boolean six2Active = false; // Aktivacija drugega (TIM v2) SixPay vmesnika
    private boolean sixPayPrint = false; // Tiskanje SixPay bančnega slipa na blagajni
    private String sixTerminalIdIp = ""; // IP naslov in port SixPay POS terminala
    private String sixPosId = ""; // Oznaka blagajne (POS ID) za SixPay
    private int sixUserId = 0; // Uporabniški ID za SixPay terminal
    private boolean eDenar = false; // Vklop sistema e-denar (zapestnice/kartice)
    private boolean webNarocila = false; // Vklop sprejemanja spletnih (WEB) naročil
    private String brisiPlacilaZaWindows = ""; // Skrij izbrane načine plačil na Windows blagajni
    private boolean bazeni = false; // Vklop modula za prodajo bazenskih kart
    private boolean metraAktivna = true; // Vklop komunikacije z Metra bazenskim sistemom
    private boolean metraQrKoda = false; // Tiskanje Metra vstopnic s QR kodo
    private boolean metraCitalec = false; // Uporaba RFID čitalca za Metra sistem
    private String metraWbcCode = ""; // Metra WBC koda medija/vstopnice
    private String metraAreaCode = ""; // Metra koda območja za prikaz zasedenosti
    private String metraUrl = ""; // URL naslov lokalnega Metra API vmesnika
    private String metraPos = ""; // Številka prodajnega mesta (POS) v Metra sistemu
    private String metraDevice = ""; // Metra ID naprave (čitalca)
    private String metraIssueCount = ""; // Metra števec izdaj (Issue Count)
    private String metraUserData = ""; // Dodatni uporabniški podatek za Metra API
    private String metraTimeout = ""; // Časovna omejitev (timeout) za Metra API (ms)
    private String metraUser = ""; // Uporabniška oznaka za Metra API
    private boolean metraHexToDec = false; // Pretvorba HEX kode kartice v DEC za Metro
    private boolean metraStornoKontrola = false; // Kontrola aktivnosti RFID medija pred stornom
    private boolean metraLog = false; // Beleženje XML komunikacije z Metra sistemom
    private boolean pHidPrijavaIni = false; // [HIDPRIJAVA] Prijava v blagajno z USB HID RFID čitalnikom
    private boolean pHidPrijava = false; // [HIDPRIJAVA] Prijava v blagajno z USB HID RFID čitalnikom
    private boolean pHidPrijavaIniFs = false; // [HIDPRIJAVAFS] HID RFID prijava v celozaslonskem načinu (Full Screen)
    private boolean winSpoolPrint = false; // [WINDOWSPRINTER] Tiskanje prek Windows tiskalniškega gonilnika
    private boolean blueToothPrint = true; // [WINDOWSPRINTER] Tiskanje prek Bluetooth tiskalnika (izklopi se pri WINDOWSPRINTER=D)
    private boolean tenzorGat = false; // Vklop Tenzor GAT kontrolnega vmesnika
    private String tenzorIp = ""; // IP naslov Tenzor GAT strežnika/čitalca
    private String tenzorMid = "MIF"; // Tenzor oznaka tipa medija (MID)
    private String tenzorPort = ""; // Omrežni port Tenzor GAT sistema
    private String tenzorZamudnina = ""; // Nastavitev obračuna zamudnine za Tenzor
    private boolean tenzorLog = false; // Beleženje komunikacije s Tenzor sistemom
    private int tipQrKode = 0; // Tip izpisa QR kode za Windows tiskalnik
    private int kbpsLimit = 0; // Omejitev hitrosti prenosa (Kbps)
    private boolean androidNet2x = false; // Dvojno preverjanje omrežne povezave (Android)
    private String androidNetTcp = "8.8.8.8"; // IP naslov za TCP preverjanje omrežja (Android)
    private int timerEnableEkran = 10000; // Varnostni čas za odklep zaslona po akciji (ms)
    private int timeOutConnect = 10000; // Timeout za vzpostavitev povezave s strežnikom (ms)
    private int timeOutSend = 20000; // Timeout za pošiljanje zahteve na strežnik (ms)
    private int timeOutReceive = 30000; // Timeout za prejem odgovora s strežnika (ms)
    private int androidNetTcpPort = 53; // TCP port za preverjanje omrežja (Android)
    private int htFontAndroid = 0; // Velikost pisave na hitrih tipkah (Android)
    private boolean tiskanjePavza = true; // Pavza s potrditvijo za trganje papirja pri tiskanju (privzeto true po navodilu)
    private String zadnjiSlipText = "";
    private int zadnjiSlipRacunId = 0;
    private boolean obracunAndroid = false; // Dovoli izvedbo obračuna na Android napravi
    private boolean payTenA = false; // Vklop Payten / NLB SoftPOS plačil (Android)
    private String payTenARosPackage = "si.ros.RosKasa"; // Android paket povratne ROS aplikacije za Payten
    private String payTenAActivityMain = "com.payten.nlb.slovenia"; // Glavni Android paket Payten aplikacije
    private String payTenAActivities = "com.payten.nlb.slovenia.activities.SplashActivity"; // Splash/zagonska aktivnost Payten aplikacije
    private String payTenAPin = ""; // PIN koda za Payten aplikacijo
    private boolean payTenAStorno = false; // Omogočen storno plačila prek Payten aplikacije
    private int payTenAPlaciloId = 0;
    private int zadnjiPayTenARacunId = 0;
    private int zadnjaPayTenAPozicijaId = 0;
    private boolean payTenIntransaction = false;

    // SIX / TapOn Payment Terminal Toggles
    private boolean sixTap = false; // Vklop Worldline TapOn / SixTap kartičnih plačil (Android)
    private boolean sixTapManualLast = false; // [SIXTAP_MANUAL_LAST] Ročna poizvedba zadnje TapOn transakcije (tipka Tap On)
    private boolean sixTapAutoLast = false; // [SIXTAP_AUTO_LAST] Samodejna poizvedba zadnje TapOn transakcije
    private boolean sixTapStatus = false; // Prikaz statusa Worldline TapOn (RosKasa Android)
    private int sixTapPlaciloId = 0;
    private boolean sixTapPrint = false; // Tiskanje bančnega slipa za računom (SixTap)
    private boolean sixTapStorno = false; // Dovoli storno kartičnega plačila prek SixTap/TapOn
    private boolean sixTapDebug = false; // Podrobno beleženje Worldline TapOn komunikacije
    private boolean sixTapStornoZadnji = false; // Dovoli SixTap storno samo za zadnjo transakcijo
    private String sixTapWpiVersion = "2.2"; // Verzija Worldline WPI protokola za TapOn
    private String sixTapFormat = ""; // Format zapisa sporočil za SixTap/TapOn
    private String zadnjiWpiSessionId = "";
    private int zadnjiSixRacunId = 0;
    private int zadnjaSixPozicijaId = 0;
    private boolean sixtapintransaction = false;
    private boolean recoverTapOn = false; // Vklop samodejnega reševanja prekinjenih TapOn transakcij
    private boolean tapOnRecoverIntent = false; // Novi intent mehanizem za TapOn recovery
    private boolean tapOnRecoverLogout = false; // Odjava operaterja po TapOn recovery dogodku
    private boolean napitninaPos = true; // Vnos napitnine na SoftPOS / POS aplikaciji
    private boolean napitninaRos = false; // Vnos napitnine v aplikaciji RosKasa
    private String pPrinterBtOptiPos = ""; // [PRINTEROPTIPOS32] Ime vgrajenega Bluetooth tiskalnika (OptiPos/Sunmi)
    private boolean forceTabletScreen = false; // Vsili tablični prikaz zaslona na telefonu
    private String brisiPlacilaZaAndroid = ""; // Skrij izbrane načine plačil na Android blagajni
    private int korekcijaGumbMize = 0; // Korekcija širine/roba gumbov miz na Androidu

    // Gemini AI glasovno naročanje (MOBINI: AI_*)
    private boolean aiEnabled = false; // Vklop AI glasovnega naročanja pri mizi
    private String aiGeminiApiKey = ""; // Google Gemini API ključ za glasovno naročanje
    private String aiGeminiModel = "gemini-3.8-flash"; // Model Gemini za stari REST način (vad | push)
    private String aiGeminiLiveModel = "gemini-4-live"; // Model Gemini za novi Live WebSocket način (live_ws)
    private String aiLiveAudioMode = "vad"; // Način zajema zvoka za AI glasovno naročanje (vad | push | live_ws)
    private boolean aiLiveAudioOutput = false; // Vklop nativnega glasovnega odziva v Live načinu (privzeto N = tihi način)
    private boolean aiLiveProactiveAudio = false; // Proactive Audio v Live načinu (v1alpha; privzeto N za stabilen v1beta)
    private int aiVadSilenceMs = 700; // Dolžina tišine za konec stavka pri AI (ms)
    private String aiLang = "auto"; // Jezik za AI glasovno prepoznavo naročil (auto | sl | en)
    private boolean aiTtsEnabled = true; // Glasovni odziv (TTS) AI asistenta (stari REST način)

    private final Map<String, String> mobIniValues = new HashMap<>();

    private Globals() {}

    public static Globals getInstance() {
        if (instance == null) {
            synchronized (Globals.class) {
                if (instance == null) {
                    instance = new Globals();
                }
            }
        }
        return instance;
    }

    /**
     * Converts ROS ESC string like "27-33-8" into control characters
     */
    public static String pretvoriROSESC(String vhodnistring) {
        if (vhodnistring == null || vhodnistring.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        String[] parts = vhodnistring.split("-");
        for (String part : parts) {
            String p = part.trim();
            if (!p.isEmpty()) {
                try {
                    int code = Integer.parseInt(p);
                    sb.append((char) code);
                } catch (NumberFormatException ignored) {}
            }
        }
        return sb.toString();
    }

    private Context appContext;
    private boolean logirajAktivnost = true; // Beleženje aktivnosti uporabnika v kronologijo

    // Merjenje zagona aplikacije in verzija APK za kronologijo
    private long appStartTimeMs = 0L;
    private String appStartDatumUra = "";
    private String appStartTimeFormatted = "";
    private String appVersionInfo = "";
    private boolean startupKronologijaLogged = false;

    public synchronized void markAppStartupBegin(Context context) {
        if (this.appStartTimeMs > 0L) {
            return; // Merimo samo ob prvem zagonu procesa, ne ob rotaciji / ponovnem kreiranju Activity
        }
        Date now = new Date();
        this.appStartTimeMs = now.getTime();
        this.appStartDatumUra = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.getDefault()).format(now);
        this.appStartTimeFormatted = new SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(now);
        this.startupKronologijaLogged = false;
        this.appVersionInfo = resolveAppVersionInfo(context != null ? context : this.appContext);
    }

    private static String resolveAppVersionInfo(Context context) {
        if (context == null) return "unknown";
        try {
            android.content.pm.PackageInfo pInfo = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
            String vName = pInfo.versionName != null ? pInfo.versionName : "";
            long vCode;
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                vCode = pInfo.getLongVersionCode();
            } else {
                vCode = pInfo.versionCode;
            }
            return vName + " (" + vCode + ")";
        } catch (Exception e) {
            return "unknown";
        }
    }

    public String getAppVersionInfo() {
        if (this.appVersionInfo == null || this.appVersionInfo.isEmpty()) {
            this.appVersionInfo = resolveAppVersionInfo(this.appContext);
        }
        return this.appVersionInfo;
    }

    public synchronized boolean isStartupKronologijaLogged() {
        return this.startupKronologijaLogged;
    }

    /**
     * Ko je zagon končan in smo povezani na web service, v kronologijo zapiše:
     * 1) START aplikacije (z dejanskim časom začetka zagona in verzijo APK)
     * 2) ZAGON KONČAN (s trajanjem zagona, verzijo APK in načinom nalaganja šifrantov)
     */
    public synchronized void logStartupCompletedIfPending(String sifrantiSource) {
        if (this.startupKronologijaLogged) return;
        if (this.kronologIzklop || !this.logirajAktivnost) return;
        if (this.serverUrl == null || this.serverUrl.trim().isEmpty() || this.token == null || this.token.trim().isEmpty()) {
            return;
        }
        if (this.appStartTimeMs <= 0L) {
            markAppStartupBegin(this.appContext);
        }

        this.startupKronologijaLogged = true;
        long elapsedMs = Math.max(0L, System.currentTimeMillis() - this.appStartTimeMs);
        String ver = getAppVersionInfo();
        String src = (sifrantiSource != null && !sifrantiSource.isEmpty()) ? sifrantiSource : "WS";

        vpisiKronologijoSCasom(
                this.serverUrl,
                this.token,
                String.valueOf(this.mobileId),
                "START aplikacije RosKasa APK v" + ver,
                this.tekocaOsebaId,
                this.tocilnicaId,
                this.appStartDatumUra,
                this.appStartTimeFormatted
        );

        vpisiKronologijo(
                "ZAGON KONCAN RosKasa v" + ver
                        + " trajanje=" + elapsedMs + "ms"
                        + " (CENIKLOKALNO=" + (this.cenikLokalno ? "D" : "N")
                        + ", sifranti=" + src + ")"
        );
    }

    public interface KronologijaObserver {
        void onZapis(String finalOpis, int osebaId, int obratId);
    }

    private volatile KronologijaObserver kronologijaObserver;

    public void setKronologijaObserver(KronologijaObserver observer) {
        this.kronologijaObserver = observer;
    }

    public void vpisiKronologijoSCasom(String serverUrl, String token, String mobileId, String opisOperacije,
                                       Integer osebaId, Integer obratId, String customDatumUra, String customTimeStr) {
        if (this.kronologIzklop) return;
        if (!this.logirajAktivnost) return;

        String sUrl = (serverUrl != null && !serverUrl.isEmpty()) ? serverUrl : this.serverUrl;
        String tok = (token != null && !token.isEmpty()) ? token : this.token;
        String mob = (mobileId != null && !mobileId.isEmpty()) ? mobileId : String.valueOf(this.mobileId);
        int osId = (osebaId != null && osebaId != 0) ? osebaId : this.tekocaOsebaId;
        int obId = (obratId != null && obratId != 0) ? obratId : (this.tocilnicaId != null && this.tocilnicaId != 0 ? this.tocilnicaId : this.hisObrat);

        String finalOpis = opisOperacije != null ? opisOperacije : "";
        if (!finalOpis.startsWith("MAID:")) {
            finalOpis = finalOpis.replace("RACUN_ID=", "R:");
            String trimmed = finalOpis.length() > 900 ? finalOpis.substring(0, 900) : finalOpis;
            String timeStr = (customTimeStr != null && !customTimeStr.isEmpty())
                    ? customTimeStr
                    : new SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(new Date());
            finalOpis = "MAID:" + mob + " " + trimmed + " RosKasa/" + timeStr;
        }

        KronologijaObserver obs = this.kronologijaObserver;
        if (obs != null) {
            obs.onZapis(finalOpis, osId, obId);
        }

        String datumUra = (customDatumUra != null && !customDatumUra.trim().isEmpty())
                ? customDatumUra.trim()
                : new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.getDefault()).format(new Date());

        if (this.appContext != null) {
            si.ros.RosKasa.cache.KronologijaQueueManager.enqueue(
                    this.appContext,
                    datumUra,
                    finalOpis,
                    osId,
                    obId,
                    mob
            );
            si.ros.RosKasa.cache.KronologijaQueueManager.flushAsync(
                    this.appContext,
                    sUrl != null ? sUrl : "",
                    tok != null ? tok : ""
            );
        } else {
            si.ros.RosKasa.soap.RosKasaSoapClient.vpisKronologijeAsyncDirect(
                    sUrl != null ? sUrl : "",
                    tok != null ? tok : "",
                    mob,
                    finalOpis,
                    osId,
                    obId,
                    datumUra
            );
        }
    }

    public void initContext(Context context) {
        if (context != null) {
            this.appContext = context.getApplicationContext();
        }
    }

    public Context getAppContext() {
        return this.appContext;
    }

    public boolean isLogirajAktivnost() {
        return logirajAktivnost;
    }

    public void setLogirajAktivnost(boolean logirajAktivnost) {
        this.logirajAktivnost = logirajAktivnost;
    }

    /**
     * Shrani kronološki zapis v lokalni pomnilnik (na disk), da v primeru sesutja ne izgubimo zapisov.
     * Ustreza Delphi proceduri frmKasaMobile.KronologNaDisk.
     */
    public synchronized void kronologNaDisk(String opis) {
        try {
            File logDir = null;
            if (this.appContext != null) {
                logDir = this.appContext.getFilesDir();
            }
            if (logDir == null) {
                return;
            }
            File logFile = new File(logDir, "kronologija.log");
            if (logFile.exists() && logFile.length() > 5 * 1024 * 1024) {
                File bakFile = new File(logDir, "kronologija.log.bak");
                if (bakFile.exists()) bakFile.delete();
                logFile.renameTo(bakFile);
            }
            try (FileWriter fw = new FileWriter(logFile, true);
                 BufferedWriter bw = new BufferedWriter(fw);
                 PrintWriter out = new PrintWriter(bw)) {
                out.println(opis);
            }
        } catch (Exception ignored) {}
    }

    /**
     * Ponovno pošiljanje lokalno shranjene offline kronologije (kronologija_pending.json) na strežnik.
     * Zapisi se z diska brišejo šele po potrjenem prenosu na strežnik.
     */
    public void posljiOfflineKronologijo() {
        if (this.kronologIzklop || !this.logirajAktivnost) return;
        if (this.appContext == null) return;
        si.ros.RosKasa.cache.KronologijaQueueManager.flushAsync(this.appContext, this.serverUrl, this.token);
    }

    /**
     * Vpisi operacijo ali napako v kronologijo (najprej shrani v lokalno čakalno vrsto, nato prenese na strežnik).
     */
    public void vpisiKronologijo(String serverUrl, String token, String mobileId, String opisOperacije, Integer osebaId, Integer obratId) {
        vpisiKronologijoSCasom(serverUrl, token, mobileId, opisOperacije, osebaId, obratId, null, null);
    }

    public void vpisiKronologijoDebugL1(String serverUrl, String token, String mobileId, String opisOperacije, Integer osebaId, Integer obratId) {
        if (this.kronologIzklop) return;
        if (!this.debugL1) return;
        vpisiKronologijo(serverUrl, token, mobileId, opisOperacije, osebaId, obratId);
    }

    public void vpisiKronologijoDebugL2(String serverUrl, String token, String mobileId, String opisOperacije, Integer osebaId, Integer obratId) {
        if (this.kronologIzklop) return;
        if (!this.debugL2) return;
        vpisiKronologijo(serverUrl, token, mobileId, opisOperacije, osebaId, obratId);
    }

    public void vpisiKronologijoDebugL2(String opisOperacije) {
        if (this.kronologIzklop) return;
        if (!this.debugL2) return;
        vpisiKronologijo(opisOperacije);
    }

    public void vpisiKronologijoDebugL0(String serverUrl, String token, String mobileId, String opisOperacije, Integer osebaId, Integer obratId) {
        if (this.kronologIzklop) return;
        if (!this.debugL0) return;
        vpisiKronologijo(serverUrl, token, mobileId, opisOperacije, osebaId, obratId);
    }

    public void vpisiKronologijo(String opisOperacije) {
        vpisiKronologijo(this.serverUrl, this.token, String.valueOf(this.mobileId), opisOperacije, this.tekocaOsebaId, this.tocilnicaId);
    }

    /**
     * Standardiziran vpis strežniške / omrežne napake v kronologijo z oznako "OnNapaka"
     * (skladno z legacy Delphi TfrmKasaMobile.OnNapaka za spremljanje stabilnosti povezave po lokacijah).
     * Rezultat v OPIS_OPERACIJE: "MAID:<MOBILE_ID> OnNapaka <kontekst>: <opis> RosKasa/<ura>"
     */
    public void vpisiOnNapakaKronologija(String kontekst, Throwable t) {
        String errText = si.ros.RosKasa.soap.RosKasaSoapClient.formatServerException(t);
        vpisiOnNapakaKronologija(kontekst, errText);
    }

    public void vpisiOnNapakaKronologija(String kontekst, String sporocilo) {
        String ctx = (kontekst != null && !kontekst.trim().isEmpty()) ? kontekst.trim() : "";
        String msg = (sporocilo != null && !sporocilo.trim().isEmpty()) ? sporocilo.trim() : "Neznana napaka";
        String opis;
        if (msg.startsWith("OnNapaka")) {
            opis = msg;
        } else {
            opis = ctx.isEmpty() ? ("OnNapaka " + msg) : ("OnNapaka " + ctx + ": " + msg);
        }
        vpisiKronologijo(opis);
    }

    /**
     * Standardiziran vpis lokalne napake ali izjeme v kronologijo.
     * Če gre za strežniško/SOAP izjemo, ki jo je RosKasaSoapClient že zabeležil kot "OnNapaka",
     * zapisa ne podvajamo; če gre za še nezabeleženo omrežno izjemo, jo zapišemo kot "OnNapaka".
     */
    public void vpisiNapakoKronologija(String kontekst, Throwable t) {
        if (t != null && si.ros.RosKasa.soap.RosKasaSoapClient.isServerExceptionLogged(t)) {
            return;
        }
        if (t != null && si.ros.RosKasa.soap.RosKasaSoapClient.isNetworkOrServerException(t)
                && (kontekst == null || !kontekst.toLowerCase(Locale.ROOT).contains("bluetooth"))) {
            si.ros.RosKasa.soap.RosKasaSoapClient.markExceptionAsLogged(t);
            vpisiOnNapakaKronologija(kontekst, t);
            return;
        }
        String errText;
        if (t == null) {
            errText = "Neznana napaka";
        } else {
            String msg = t.getMessage();
            errText = (msg != null && !msg.trim().isEmpty())
                    ? (t.getClass().getSimpleName() + ": " + msg.trim())
                    : t.getClass().getSimpleName();
        }
        vpisiNapakoKronologija(kontekst, errText);
    }

    public void vpisiNapakoKronologija(String kontekst, String sporocilo) {
        String ctx = (kontekst != null && !kontekst.trim().isEmpty()) ? kontekst.trim() : "";
        String msg = (sporocilo != null && !sporocilo.trim().isEmpty()) ? sporocilo.trim() : "Neznana napaka";
        String opis = ctx.isEmpty() ? ("Napaka: " + msg) : ("Napaka " + ctx + ": " + msg);
        vpisiKronologijo(opis);
    }

    public void vpisiKronologijoDebugL1(String opisOperacije) {
        if (this.kronologIzklop) return;
        if (!this.debugL1) return;
        vpisiKronologijo(opisOperacije);
    }

    public void vpisiKronologijoDebugL0(String opisOperacije) {
        if (this.kronologIzklop) return;
        if (!this.debugL0) return;
        vpisiKronologijo(opisOperacije);
    }

    public boolean isPaytenDebugEnabled() {
        return !this.kronologIzklop && this.debugL1;
    }

    public boolean isSixTapDebugEnabled() {
        return !this.kronologIzklop && (this.debugL1 || this.sixTapDebug);
    }

    public void vpisiKronologijoPaytenDebug(String opisOperacije) {
        if (!isPaytenDebugEnabled()) return;
        vpisiKronologijo(opisOperacije);
    }

    public void vpisiKronologijoSixTapDebug(String opisOperacije) {
        if (!isSixTapDebugEnabled()) return;
        vpisiKronologijo(opisOperacije);
    }

    /**
     * Loads startup parameters from MobileSetupTp into Globals instance
     */
    public synchronized void loadFromMobileSetup(MobileSetupTp setup, int initialMobileId) {
        if (setup == null) return;

        // Rule: if MOBILE_ID = 0 then MOBILE_ID := 1
        this.mobileId = (initialMobileId == 0) ? 1 : initialMobileId;
        if (setup.getMobileId() != 0) {
            this.mobileId = setup.getMobileId();
        }

        if (setup.getMobileSetupPlacila() != null && !setup.getMobileSetupPlacila().isEmpty()) {
            this.placilnaSredstva.clear();
            this.placilnaSredstva.addAll(setup.getMobileSetupPlacila());
        }

        if (setup.getOsebe() != null && !setup.getOsebe().isEmpty()) {
            this.cachedOsebje.clear();
            this.cachedOsebje.addAll(setup.getOsebe());
            if (this.tekocaOseba != null && this.tekocaOsebaId > 0) {
                for (OsebaTp o : this.cachedOsebje) {
                    if (o != null && o.getOsebaId() == this.tekocaOsebaId) {
                        this.tekocaOseba = o;
                        break;
                    }
                }
            }
        }

        if (setup.getPrioriteteProjektov() != null && !setup.getPrioriteteProjektov().isEmpty()) {
            this.cachedPrioritete.clear();
            this.cachedPrioritete.addAll(setup.getPrioriteteProjektov());
        }

        if (setup.getTarife() != null && !setup.getTarife().isEmpty()) {
            this.cachedTarife.clear();
            this.cachedTarife.addAll(setup.getTarife());
        }

        if (setup.getMobileSetupMize() != null && !setup.getMobileSetupMize().isEmpty()) {
            this.cachedMize.clear();
            this.cachedMize.addAll(setup.getMobileSetupMize());
            this.cachedRajoni.clear();
            this.cachedRajoni.addAll(setup.getRajoniList());
        }

        // Pred zaporednim branjem MOBINI0 (mobile_setup_id=0) -> MOBINI (aktivni mobile_setup) -> MOBINI2 (mobile)
        // ponastavi privzete vrednosti po Delphi Globals.pas:
        // - ObracunDovoljen = True (ni obvezen v MOBINI; izklopi ga šele OBRACUNDOVOLJEN=N)
        // - ObracunAndroid  = False (na Androidu privzeto izklopljen; vklopi ga šele OBRACUNANDROID=D)
        this.obracunDovoljen = true;
        this.obracunAndroid = false;
        this.obracunBrezIzpisa = false;

        // Sequential reading of MOBINI:
        // 1. MOBINI0 = MOBILE_SETUP za MOBILE_SETUP_ID = 0
        // 2. MOBINI  = aktivni MOBILE_SETUP
        // 3. MOBINI2 = MOBILE (za konkretni MOBILE_ID)
        if (setup.getMobIni0() != null && !setup.getMobIni0().isEmpty()) {
            mobIniRead(setup.getMobIni0());
        }

        if (setup.getMobIni() != null && !setup.getMobIni().isEmpty()) {
            mobIniRead(setup.getMobIni());
        }

        if (setup.getMobIni2() != null && !setup.getMobIni2().isEmpty()) {
            mobIniRead(setup.getMobIni2());
        }

        // Check TIPKE_POS_ID bounds rule
        if (setup.getTipkePosId() != 0) {
            this.tipkePosId = setup.getTipkePosId();
        }
        if (this.tipkePosId < 0 || this.tipkePosId > 1000000) {
            this.tipkePosId = this.pomTipkePosId;
        }

        // NFC setup
        if (setup.getNfcPrijava() != null) {
            if ("D".equalsIgnoreCase(setup.getNfcPrijava())) {
                this.pNfc = true;
                this.pnfcprijava = true;
            } else {
                this.pNfc = false;
                this.pnfcprijava = false;
            }
        }

        // General settings
        if (setup.getFiskalizacija() != null) this.fiskalizacija = setup.getFiskalizacija();
        if (setup.getDavcnaZaFurs() != null) this.davcnaZaFurs = setup.getDavcnaZaFurs();
        if ("D".equalsIgnoreCase(setup.getVnosPogrinjkov())) this.pogrinjki = true;
        if ("D".equalsIgnoreCase(setup.getHtColor())) this.barvamTipke = true;
        if (setup.getHtStyleName() != null) this.aktivenStyle = setup.getHtStyleName();
        if (setup.getfPosId() != null) this.fPosId = setup.getfPosId();
        if (setup.getfPoslovniProstorId() != null) this.fPoslovniProstorId = setup.getfPoslovniProstorId();
        if (setup.getNaziv() != null) this.nazivMobile = setup.getNaziv();
        if (setup.getTocilnicaId() != null) {
            this.tocilnicaId = setup.getTocilnicaId();
            this.tekociStrm = setup.getTocilnicaId();
        }
        if (setup.getPrinterRacuni() != null && !setup.getPrinterRacuni().trim().isEmpty()) {
            this.printerRacuni = setup.getPrinterRacuni().trim();
        }
        if (setup.getNazivPodjetja() != null) this.nazivPodjetja = setup.getNazivPodjetja();
        if (setup.getNaslovPodjetja() != null) this.naslovPodjetja = setup.getNaslovPodjetja();
        if (setup.getDdvPodjetja() != null) this.ddvStevilka = setup.getDdvPodjetja();
        if (setup.getNazivProdajnegaMesta() != null) this.nazivProdajnegaMesta = setup.getNazivProdajnegaMesta();
        if (setup.getObratProdajnegaMesta() != null) this.nazivObratPE = setup.getObratProdajnegaMesta();
        if (setup.getNaslovProdajnega() != null) this.naslovProdajnega = setup.getNaslovProdajnega();

        // Discounts
        this.pPopustIzpisPozicije = !"N".equalsIgnoreCase(setup.getPopustIzpis());
        this.pLojalnostPopust = "D".equalsIgnoreCase(setup.getPopustLojalnost());
        this.pPopust99 = !"N".equalsIgnoreCase(setup.getPopust99());
        this.kreditnaKarticaPlacilo = "D".equalsIgnoreCase(setup.getkKarticeVPlacilih());

        if (setup.getNazivStregelVasJe() != null) this.nazivStregelVasJe = setup.getNazivStregelVasJe();
        if (setup.getNazivZahvala1() != null) this.nazivZahvala1 = setup.getNazivZahvala1();
        if (setup.getNazivZahvala2() != null) this.nazivZahvala2 = setup.getNazivZahvala2();
        if (setup.getNazivZahvala3() != null) this.nazivZahvala3 = setup.getNazivZahvala3();
        if (setup.getNazivZahvala4() != null) this.nazivZahvala4 = setup.getNazivZahvala4();

        this.hisDestinacija = setup.getHisDestinacija();
        this.hisObrat = setup.getHisObrat();
        if (setup.getKuhinjaId() != null) this.kuhinjaId = setup.getKuhinjaId();

        // Printer ESC Codes
        if (setup.getSteviloZnakov() != null && !setup.getSteviloZnakov().isEmpty()) {
            try {
                this.printerSteviloZnakov = Integer.parseInt(setup.getSteviloZnakov());
            } catch (Exception ignored) {}
        }
        // Rule: if printerSteviloZnakov = 48 -> set to 42
        if (this.printerSteviloZnakov == 48) {
            this.printerSteviloZnakov = 42;
        }

        if (setup.getEscAlignCenter() != null) this.escAlignCenter = pretvoriROSESC(setup.getEscAlignCenter());
        if (setup.getEscWidth2xOff() != null) this.escWidth2xOff = pretvoriROSESC(setup.getEscWidth2xOff());
        if (setup.getEscWidth2xOn() != null) this.escWidth2xOn = pretvoriROSESC(setup.getEscWidth2xOn());
        if (setup.getEscAlignLeft() != null) this.escAlignLeft = pretvoriROSESC(setup.getEscAlignLeft());
        if (setup.getEscAlignRight() != null) this.escAlignRight = pretvoriROSESC(setup.getEscAlignRight());
        if (setup.getEscBoldOff() != null) this.escBoldOff = pretvoriROSESC(setup.getEscBoldOff());
        if (setup.getEscBoldOn() != null) this.escBoldOn = pretvoriROSESC(setup.getEscBoldOn());
        if (setup.getEscCpi16() != null) this.escCpi16 = pretvoriROSESC(setup.getEscCpi16());
        if (setup.getEscCpi20() != null) this.escCpi20 = pretvoriROSESC(setup.getEscCpi20());
        if (setup.getEscCut() != null) this.escCut = pretvoriROSESC(setup.getEscCut());
        if (setup.getEscEol() != null) this.escEol = pretvoriROSESC(setup.getEscEol());
        if (setup.getEscInitPrint() != null) this.escInitPrint = pretvoriROSESC(setup.getEscInitPrint());
        if (setup.getEscInverseOff() != null) this.escInverseOff = pretvoriROSESC(setup.getEscInverseOff());
        if (setup.getEscInverseOn() != null) this.escInverseOn = pretvoriROSESC(setup.getEscInverseOn());
        if (setup.getEscNewLine() != null) this.escNewLine = pretvoriROSESC(setup.getEscNewLine());
        if (setup.getEscReset() != null) this.escReset = pretvoriROSESC(setup.getEscReset());
        if (setup.getEscUnderlineOff() != null) this.escUnderlineOff = pretvoriROSESC(setup.getEscUnderlineOff());
        if (setup.getEscUnderlineOn() != null) this.escUnderlineOn = pretvoriROSESC(setup.getEscUnderlineOn());
    }

    /**
     * Parses INI or JSON (objects or arrays of objects with naziv/vrednost) MOBINI string into Globals
     */
    public synchronized void mobIniRead(String rawIni) {
        if (rawIni == null || rawIni.trim().isEmpty()) return;

        Map<String, String> kvPairs = new HashMap<>();

        String trimmed = rawIni.trim();
        boolean parsedAsJson = false;
        if (trimmed.startsWith("[")) {
            try {
                JSONArray arr = new JSONArray(trimmed);
                parseJsonArrayIntoKvPairs(arr, kvPairs);
                parsedAsJson = true;
            } catch (Exception e) {
                Log.w(TAG, "MOBINI JSONArray parse warning: " + e.getMessage());
                extractFallbackJsonNazivVrednost(trimmed, kvPairs);
            }
        } else if (trimmed.startsWith("{")) {
            try {
                JSONObject json = new JSONObject(trimmed);
                parseJsonObjectIntoKvPairs(json, kvPairs);
                parsedAsJson = true;
            } catch (Exception e) {
                Log.w(TAG, "MOBINI JSONObject parse warning: " + e.getMessage());
                extractFallbackJsonNazivVrednost(trimmed, kvPairs);
            }
        }

        // Complement with INI line parsing (e.g. KEY=VALUE) only when input is not JSON
        if (!parsedAsJson && !trimmed.startsWith("{") && !trimmed.startsWith("[")) {
            String[] lines = rawIni.split("\r?\n");
            for (String line : lines) {
                String l = line.trim();
                if (l.isEmpty() || l.startsWith(";") || l.startsWith("#") || l.startsWith("[")) continue;
                int idx = l.indexOf('=');
                if (idx > 0) {
                    String k = l.substring(0, idx).trim().toUpperCase(Locale.ROOT);
                    String v = l.substring(idx + 1).trim();
                    kvPairs.put(k, v);
                }
            }
        }

        // Odstrani narekovaje iz vseh vrednosti (npr. SIXTAP='D' -> SIXTAP=D)
        // in preskoči prazne vrednosti (""), enako kot Delphi MobIniRead (`if temps <> '' then ...`),
        // da prazna vrednost v MOBINI / MOBINI2 ne prepiše privzetih vrednosti ali nastavitev iz MOBINI0 / MOBINI.
        for (Map.Entry<String, String> entry : new HashMap<>(kvPairs).entrySet()) {
            String val = entry.getValue();
            if (val != null) {
                val = val.trim();
                if ((val.startsWith("'") && val.endsWith("'")) || (val.startsWith("\"") && val.endsWith("\""))) {
                    if (val.length() >= 2) {
                        val = val.substring(1, val.length() - 1).trim();
                    }
                }
            }
            if (val == null || val.isEmpty()) {
                kvPairs.remove(entry.getKey());
            } else {
                kvPairs.put(entry.getKey(), val);
            }
        }

        // Store into mobIniValues map
        mobIniValues.putAll(kvPairs);

        // Map parsed KV pairs to typed Globals fields (All 240 fields from Globals.pas)
        if (kvPairs.containsKey("UPOSTEVAMZGORAJSPODAJ")) this.upostevamZgorajSpodaj = "D".equalsIgnoreCase(kvPairs.get("UPOSTEVAMZGORAJSPODAJ"));
        if (kvPairs.containsKey("CENIKLOKALNO")) this.cenikLokalno = "D".equalsIgnoreCase(kvPairs.get("CENIKLOKALNO"));
        if (kvPairs.containsKey("CENIKSTDNIOBNOVA")) { try { this.cenikStDniObnova = Integer.parseInt(kvPairs.get("CENIKSTDNIOBNOVA")); } catch (Exception ignored) {} }
        if (kvPairs.containsKey("POMTIPKE_POS_ID")) { try { this.pomTipkePosId = Integer.parseInt(kvPairs.get("POMTIPKE_POS_ID")); } catch (Exception ignored) {} }
        if (kvPairs.containsKey("BAZENPRODAJASKPAKET")) this.bazenProdajaSkPaket = "D".equalsIgnoreCase(kvPairs.get("BAZENPRODAJASKPAKET"));
        if (kvPairs.containsKey("TISKANJEINICIALKE")) this.tiskanjeInicialke = "D".equalsIgnoreCase(kvPairs.get("TISKANJEINICIALKE"));
        if (kvPairs.containsKey("DAVKIFISKALMETODA")) { try { this.davkiFiskalMetoda = Integer.parseInt(kvPairs.get("DAVKIFISKALMETODA")); } catch (Exception ignored) {} }
        if (kvPairs.containsKey("RAJONI")) this.rajoni = "D".equalsIgnoreCase(kvPairs.get("RAJONI"));
        if (kvPairs.containsKey("RAJONDEFAULT")) { try { this.rajonDefault = Integer.parseInt(kvPairs.get("RAJONDEFAULT")); } catch (Exception ignored) {} }
        if (kvPairs.containsKey("PRINTALIGNLEFT")) this.printAlignLeft = "D".equalsIgnoreCase(kvPairs.get("PRINTALIGNLEFT"));
        if (kvPairs.containsKey("PLACILAENABLED")) this.placilaEnabled = "D".equalsIgnoreCase(kvPairs.get("PLACILAENABLED"));
        if (kvPairs.containsKey("ZAMUDAMINUTE")) { try { this.zamudaMinute = Integer.parseInt(kvPairs.get("ZAMUDAMINUTE")); } catch (Exception ignored) {} }
        if (kvPairs.containsKey("VALUTID")) { try { this.valutId = Integer.parseInt(kvPairs.get("VALUTID")); } catch (Exception ignored) {} }
        if (kvPairs.containsKey("KRONOLOGIZKLOP")) this.kronologIzklop = "D".equalsIgnoreCase(kvPairs.get("KRONOLOGIZKLOP"));
        if (kvPairs.containsKey("LOGIRAJAKTIVNOST")) this.logirajAktivnost = !"N".equalsIgnoreCase(kvPairs.get("LOGIRAJAKTIVNOST"));
        if (kvPairs.containsKey("DEBUGL0")) this.debugL0 = "D".equalsIgnoreCase(kvPairs.get("DEBUGL0"));
        if (kvPairs.containsKey("DEBUGL1")) this.debugL1 = "D".equalsIgnoreCase(kvPairs.get("DEBUGL1"));
        if (kvPairs.containsKey("DEBUGL2")) this.debugL2 = "D".equalsIgnoreCase(kvPairs.get("DEBUGL2"));
        if (kvPairs.containsKey("DEBUGL3")) this.debugL3 = "D".equalsIgnoreCase(kvPairs.get("DEBUGL3"));
        if (kvPairs.containsKey("WSRECONNECT")) this.wsReconnect = "D".equalsIgnoreCase(kvPairs.get("WSRECONNECT"));
        if (kvPairs.containsKey("OBROKI")) this.obroki = "D".equalsIgnoreCase(kvPairs.get("OBROKI"));
        if (kvPairs.containsKey("OBRACUNBREZIZPISA")) this.obracunBrezIzpisa = "D".equalsIgnoreCase(kvPairs.get("OBRACUNBREZIZPISA"));
        if (kvPairs.containsKey("PRINTOFF")) this.printOff = "D".equalsIgnoreCase(kvPairs.get("PRINTOFF"));
        if (kvPairs.containsKey("RACUNISOLAHKOFAKTURE")) this.racuniSoLahkoFakture = "D".equalsIgnoreCase(kvPairs.get("RACUNISOLAHKOFAKTURE"));
        if (kvPairs.containsKey("STDNIVALUTA")) { try { this.stdNiValuta = Integer.parseInt(kvPairs.get("STDNIVALUTA")); } catch (Exception ignored) {} }
        if (kvPairs.containsKey("KLAVZULAFAKTURA")) this.klavzulaFaktura = kvPairs.get("KLAVZULAFAKTURA");
        if (kvPairs.containsKey("KLAVZULAFAKTURADAVEK0")) this.klavzulaFakturaDavek0 = kvPairs.get("KLAVZULAFAKTURADAVEK0");
        if (kvPairs.containsKey("PLACILAFAKTURA")) this.placilaFaktura = kvPairs.get("PLACILAFAKTURA");
        if (kvPairs.containsKey("REPORTFORMAT")) { String rf = kvPairs.get("REPORTFORMAT"); this.reportFormat = (rf != null) ? rf.toLowerCase() : ""; }
        if (kvPairs.containsKey("REPREZENTANCAPOFIRMAH")) this.reprezentancaPoFirmah = "D".equalsIgnoreCase(kvPairs.get("REPREZENTANCAPOFIRMAH"));
        if (kvPairs.containsKey("LOKATORJI")) this.lokatorji = "D".equalsIgnoreCase(kvPairs.get("LOKATORJI"));
        if (kvPairs.containsKey("BARCODEPRODAJA")) this.barcodeProdaja = "D".equalsIgnoreCase(kvPairs.get("BARCODEPRODAJA"));
        if (kvPairs.containsKey("BARCODENIVO4")) this.barcodeNivo4 = "D".equalsIgnoreCase(kvPairs.get("BARCODENIVO4"));
        if (kvPairs.containsKey("PRINTAMSLIPNARACUN")) this.printamSlipNaRacun = "D".equalsIgnoreCase(kvPairs.get("PRINTAMSLIPNARACUN"));
        if (kvPairs.containsKey("SKRIJGUMBIZKLOP")) this.skrijGumbiZklop = "D".equalsIgnoreCase(kvPairs.get("SKRIJGUMBIZKLOP"));
        if (kvPairs.containsKey("AKCIJE")) this.akcije = "D".equalsIgnoreCase(kvPairs.get("AKCIJE"));
        if (kvPairs.containsKey("AKCIJE_MIZE")) {
            String v = kvPairs.get("AKCIJE_MIZE");
            this.akcijeMize = !"N".equalsIgnoreCase(v) && !"0".equals(v) && !"FALSE".equalsIgnoreCase(v);
        }
        if (kvPairs.containsKey("AKCIJEMIZE")) {
            String v = kvPairs.get("AKCIJEMIZE");
            this.akcijeMize = !"N".equalsIgnoreCase(v) && !"0".equals(v) && !"FALSE".equalsIgnoreCase(v);
        }
        if (kvPairs.containsKey("AKCIJE_PLACILA")) {
            String v = kvPairs.get("AKCIJE_PLACILA");
            this.akcijePlacila = !"N".equalsIgnoreCase(v) && !"0".equals(v) && !"FALSE".equalsIgnoreCase(v);
        }
        if (kvPairs.containsKey("AKCIJEPLACILA")) {
            String v = kvPairs.get("AKCIJEPLACILA");
            this.akcijePlacila = !"N".equalsIgnoreCase(v) && !"0".equals(v) && !"FALSE".equalsIgnoreCase(v);
        }
        if (kvPairs.containsKey("INKASOANALITIKA")) this.inkasoAnalitika = "D".equalsIgnoreCase(kvPairs.get("INKASOANALITIKA"));
        if (kvPairs.containsKey("AVTOMATSKIIZPISRACUNA")) this.autoPrintRacun = "D".equalsIgnoreCase(kvPairs.get("AVTOMATSKIIZPISRACUNA"));
        if (kvPairs.containsKey("ODJAVA")) this.pLogout = "D".equalsIgnoreCase(kvPairs.get("ODJAVA"));
        if (kvPairs.containsKey("ODJAVAPOIZPISU")) this.pLogoutPoIzpisu = "D".equalsIgnoreCase(kvPairs.get("ODJAVAPOIZPISU"));
        if (kvPairs.containsKey("ODJAVAPONAROCILU")) this.pLogoutPoNarocilu = "D".equalsIgnoreCase(kvPairs.get("ODJAVAPONAROCILU"));
        if (kvPairs.containsKey("ODJAVADIALOG")) this.pOdjavaDialog = "D".equalsIgnoreCase(kvPairs.get("ODJAVADIALOG"));
        if (kvPairs.containsKey("PINLOGIN")) this.pinLogin = "D".equalsIgnoreCase(kvPairs.get("PINLOGIN"));
        if (kvPairs.containsKey("LOGOUTCAS")) { try { int sec = Integer.parseInt(kvPairs.get("LOGOUTCAS")); this.logoutCas = (sec != 0) ? sec * 6000 : 0; } catch (Exception ignored) {} }
        if (kvPairs.containsKey("PRINTBLOK")) this.printamNarocila = "D".equalsIgnoreCase(kvPairs.get("PRINTBLOK"));
        if (kvPairs.containsKey("PRINTBLOKINNAROCILO")) this.printBlokInNarocilo = "D".equalsIgnoreCase(kvPairs.get("PRINTBLOKINNAROCILO"));
        if (kvPairs.containsKey("PRINTBLOKNIKAMOR")) this.printamNarocilaNikamor = "D".equalsIgnoreCase(kvPairs.get("PRINTBLOKNIKAMOR"));
        if (kvPairs.containsKey("NEPRINTAMNART1")) this.nePrintamNarT1 = "D".equalsIgnoreCase(kvPairs.get("NEPRINTAMNART1"));
        if (kvPairs.containsKey("NEPRINTAMNART2")) this.nePrintamNarT2 = "D".equalsIgnoreCase(kvPairs.get("NEPRINTAMNART2"));
        if (kvPairs.containsKey("NEPRINTAMNART3")) this.nePrintamNarT3 = "D".equalsIgnoreCase(kvPairs.get("NEPRINTAMNART3"));
        if (kvPairs.containsKey("NEPRINTAMNART4")) this.nePrintamNarT4 = "D".equalsIgnoreCase(kvPairs.get("NEPRINTAMNART4"));
        if (kvPairs.containsKey("PRINTBLOKPAVZA")) { try { this.printBlokPavza = Integer.parseInt(kvPairs.get("PRINTBLOKPAVZA")); } catch (Exception ignored) {} }
        if (kvPairs.containsKey("PRINTBREZTISKALNIKA")) this.printBrezTiskalnika = "D".equalsIgnoreCase(kvPairs.get("PRINTBREZTISKALNIKA"));
        if (kvPairs.containsKey("ESCPREDAL")) this.escPredal = pretvoriROSESC(kvPairs.get("ESCPREDAL"));
        if (kvPairs.containsKey("PRINTVOUCHER")) this.printamVoucher = "D".equalsIgnoreCase(kvPairs.get("PRINTVOUCHER"));
        if (kvPairs.containsKey("NIVO4IDVOUCHER")) { try { this.nivo4IdVoucher = Integer.parseInt(kvPairs.get("NIVO4IDVOUCHER")); } catch (Exception ignored) {} }
        if (kvPairs.containsKey("NAPITNINEPROCENTKUH")) { try { this.napitnineProcentKuh = Integer.parseInt(kvPairs.get("NAPITNINEPROCENTKUH")); } catch (Exception ignored) {} }
        if (kvPairs.containsKey("NAPITNINE")) this.napitnine = "D".equalsIgnoreCase(kvPairs.get("NAPITNINE"));
        if (kvPairs.containsKey("VRACILONUM")) this.vraciloNum = "D".equalsIgnoreCase(kvPairs.get("VRACILONUM"));
        if (kvPairs.containsKey("CROFISK")) this.croFisk = "D".equalsIgnoreCase(kvPairs.get("CROFISK"));
        if (kvPairs.containsKey("CRONAPITNINE")) this.croNapitnine = "D".equalsIgnoreCase(kvPairs.get("CRONAPITNINE"));
        if (kvPairs.containsKey("SORTPLACILA")) this.sortPlacila = "D".equalsIgnoreCase(kvPairs.get("SORTPLACILA"));
        if (kvPairs.containsKey("DPO_VR1")) this.dpoVr1 = kvPairs.get("DPO_VR1");
        if (kvPairs.containsKey("DPO_VR2")) this.dpoVr2 = kvPairs.get("DPO_VR2");
        if (kvPairs.containsKey("DPO_VR3")) this.dpoVr3 = kvPairs.get("DPO_VR3");
        if (kvPairs.containsKey("DPO_VR4")) this.dpoVr4 = kvPairs.get("DPO_VR4");
        if (kvPairs.containsKey("DPO_VR5")) this.dpoVr5 = kvPairs.get("DPO_VR5");
        if (kvPairs.containsKey("DPO_VR6")) this.dpoVr6 = kvPairs.get("DPO_VR6");
        if (kvPairs.containsKey("CHECKPINPOTEKEL")) this.pCheckPinPotekel = "D".equalsIgnoreCase(kvPairs.get("CHECKPINPOTEKEL"));
        if (kvPairs.containsKey("NISTORNONAROCILA")) this.niStornoIzpisanegaNarocila = "D".equalsIgnoreCase(kvPairs.get("NISTORNONAROCILA"));
        if (kvPairs.containsKey("OVERRIDESTORNOPOSLAN")) this.overrideStornoPoslanoNarocilo = "D".equalsIgnoreCase(kvPairs.get("OVERRIDESTORNOPOSLAN"));
        if (kvPairs.containsKey("OVERRIDESTORNOPOSLANONAROCILO")) this.overrideStornoPoslanoNarocilo = "D".equalsIgnoreCase(kvPairs.get("OVERRIDESTORNOPOSLANONAROCILO"));
        if (kvPairs.containsKey("STORNORAZLOGVR")) this.stornoRazlogVr = "D".equalsIgnoreCase(kvPairs.get("STORNORAZLOGVR"));
        if (kvPairs.containsKey("STORNOOSEBASTORNIRAL")) this.stornoOsebaStorniral = "D".equalsIgnoreCase(kvPairs.get("STORNOOSEBASTORNIRAL"));
        if (kvPairs.containsKey("STORNOPOSVIRTUAL")) this.stornoPosVirtual = "D".equalsIgnoreCase(kvPairs.get("STORNOPOSVIRTUAL"));
        if (kvPairs.containsKey("STORNOPOSOVERRIDE")) this.stornoPosOverride = "D".equalsIgnoreCase(kvPairs.get("STORNOPOSOVERRIDE"));
        if (kvPairs.containsKey("NOVAVRSTICANAROCILA")) this.novaVrsticaNarocila = "D".equalsIgnoreCase(kvPairs.get("NOVAVRSTICANAROCILA"));
        if (kvPairs.containsKey("EDITKOLICINAADD")) this.editKolicinaAdd = "D".equalsIgnoreCase(kvPairs.get("EDITKOLICINAADD"));
        if (kvPairs.containsKey("PLUAKTIVEN")) this.pluAktiven = "D".equalsIgnoreCase(kvPairs.get("PLUAKTIVEN"));
        if (kvPairs.containsKey("PODATKINANAPRAVI")) this.podatkiNaNapravi = "D".equalsIgnoreCase(kvPairs.get("PODATKINANAPRAVI"));
        if (kvPairs.containsKey("IZPISOPOMBARACUN")) this.izpisOpombaRacun = "D".equalsIgnoreCase(kvPairs.get("IZPISOPOMBARACUN"));
        if (kvPairs.containsKey("ZAMENJAVAMARKERMIZE")) this.zamenjavaMarkerMize = "D".equalsIgnoreCase(kvPairs.get("ZAMENJAVAMARKERMIZE"));
        if (kvPairs.containsKey("OPOMBETABELAOFF")) this.opombeTabelaOff = "D".equalsIgnoreCase(kvPairs.get("OPOMBETABELAOFF"));
        if (kvPairs.containsKey("ZAMENJAVAMARKEREDIT")) this.zamenjavaMarkerEdit = "D".equalsIgnoreCase(kvPairs.get("ZAMENJAVAMARKEREDIT"));
        if (kvPairs.containsKey("VNOSCENEZAVSE")) {
            String v = kvPairs.get("VNOSCENEZAVSE");
            if ("N".equalsIgnoreCase(v)) {
                this.vnosCeneZaVseIni = false;
                this.vnosCeneZaVse = false;
            }
        }
        if (kvPairs.containsKey("HODNAROCILA")) this.hodNarocila = "D".equalsIgnoreCase(kvPairs.get("HODNAROCILA"));
        if (kvPairs.containsKey("PRINTAMSTORNONAROCILA")) this.printamStornoNarocila = "D".equalsIgnoreCase(kvPairs.get("PRINTAMSTORNONAROCILA"));
        if (kvPairs.containsKey("MIZEINRACUNI")) this.mizeInRacuni = "D".equalsIgnoreCase(kvPairs.get("MIZEINRACUNI"));
        if (kvPairs.containsKey("PRINTNAROCILALOKALNO")) this.printNarocilaLokalno = "D".equalsIgnoreCase(kvPairs.get("PRINTNAROCILALOKALNO"));
        if (kvPairs.containsKey("LESTVICAEPHT")) this.lestvicaEpHt = "D".equalsIgnoreCase(kvPairs.get("LESTVICAEPHT"));
        if (kvPairs.containsKey("LESTVICAEP")) this.lestvicaEp = "D".equalsIgnoreCase(kvPairs.get("LESTVICAEP"));
        if (kvPairs.containsKey("DNCENIK")) this.dnCenik = "D".equalsIgnoreCase(kvPairs.get("DNCENIK"));
        if (kvPairs.containsKey("CENA0CENIK")) this.cena0Cenik = "D".equalsIgnoreCase(kvPairs.get("CENA0CENIK"));
        if (kvPairs.containsKey("CENA0DOVOLJENA")) this.cena0Dovoljena = "D".equalsIgnoreCase(kvPairs.get("CENA0DOVOLJENA"));
        if (kvPairs.containsKey("POPUST99PROPORCIALNO")) this.popust99Proporcialno = "D".equalsIgnoreCase(kvPairs.get("POPUST99PROPORCIALNO"));
        if (kvPairs.containsKey("PLACILOHK")) { try { this.placiloHk = Integer.parseInt(kvPairs.get("PLACILOHK")); } catch (Exception ignored) {} }
        if (kvPairs.containsKey("BONNIVO4ID")) { try { this.bonNivo4Id = Integer.parseInt(kvPairs.get("BONNIVO4ID")); } catch (Exception ignored) {} }
        if (kvPairs.containsKey("PROCENTNIVELACIJE")) {
            String pnVal = kvPairs.get("PROCENTNIVELACIJE");
            if (pnVal != null && !pnVal.trim().isEmpty()) {
                try { this.procentNivelacije = Double.parseDouble(pnVal.trim().replace(',', '.')); } catch (Exception ignored) {}
            }
        }
        if (kvPairs.containsKey("MODELCENA2")) { try { this.modelCena2 = Integer.parseInt(kvPairs.get("MODELCENA2")); } catch (Exception ignored) {} }
        if (kvPairs.containsKey("CENA2VIKEND")) this.cena2Vikend = "D".equalsIgnoreCase(kvPairs.get("CENA2VIKEND"));
        if (kvPairs.containsKey("CENA2PREKLOPOFF")) this.cena2PreklopOff = "D".equalsIgnoreCase(kvPairs.get("CENA2PREKLOPOFF"));
        if (kvPairs.containsKey("VIDNIVSIRACUNI")) this.odpriVseRacune = "D".equalsIgnoreCase(kvPairs.get("VIDNIVSIRACUNI"));
        if (kvPairs.containsKey("RAZLOGSTORNO")) this.razlogStorno = "D".equalsIgnoreCase(kvPairs.get("RAZLOGSTORNO"));
        if (kvPairs.containsKey("CRMAKTIVEN")) this.crmAktiven = "D".equalsIgnoreCase(kvPairs.get("CRMAKTIVEN"));
        if (kvPairs.containsKey("SKUPINENASOBO")) this.skupineNaSobo = "D".equalsIgnoreCase(kvPairs.get("SKUPINENASOBO"));
        if (kvPairs.containsKey("STKOPIJSLIP")) { try { this.stKopijSlip = Integer.parseInt(kvPairs.get("STKOPIJSLIP")); } catch (Exception ignored) {} }
        if (kvPairs.containsKey("KKROCNO")) this.kkRocno = "D".equalsIgnoreCase(kvPairs.get("KKROCNO"));
        if (kvPairs.containsKey("KREDKARTICA_KUPECID")) { try { this.kredKarticaKupecId = Integer.parseInt(kvPairs.get("KREDKARTICA_KUPECID")); } catch (Exception ignored) {} }
        if (kvPairs.containsKey("KREDKARTICA_KUPECID_DINERS")) { try { this.kredKarticaKupecIdDiners = Integer.parseInt(kvPairs.get("KREDKARTICA_KUPECID_DINERS")); } catch (Exception ignored) {} }
        if (kvPairs.containsKey("KKARTICA_KUPECID_ROCNO")) { try { this.kKarticaKupecIdRocno = Integer.parseInt(kvPairs.get("KKARTICA_KUPECID_ROCNO")); } catch (Exception ignored) {} }
        if (kvPairs.containsKey("KKARTICATIPPARTNERROCNO")) { try { this.kKarticaTippartnerRocno = Integer.parseInt(kvPairs.get("KKARTICATIPPARTNERROCNO")); } catch (Exception ignored) {} }
        if (kvPairs.containsKey("KKARTICA_TIPPARTNER_ROCNO")) { try { this.kKarticaTippartnerRocno = Integer.parseInt(kvPairs.get("KKARTICA_TIPPARTNER_ROCNO")); } catch (Exception ignored) {} }
        if (kvPairs.containsKey("HOTKEY3PLACILOID")) { try { this.hotkey3 = Integer.parseInt(kvPairs.get("HOTKEY3PLACILOID")); } catch (Exception ignored) {} }
        if (kvPairs.containsKey("HOTKEY4PLACILOID")) { try { this.hotkey4 = Integer.parseInt(kvPairs.get("HOTKEY4PLACILOID")); } catch (Exception ignored) {} }
        if (kvPairs.containsKey("HOTKEY5PLACILOID")) { try { this.hotkey5 = Integer.parseInt(kvPairs.get("HOTKEY5PLACILOID")); } catch (Exception ignored) {} }
        if (kvPairs.containsKey("TIPKAGOTOVINA")) {
            String tgVal = kvPairs.get("TIPKAGOTOVINA");
            if (tgVal != null && !tgVal.trim().isEmpty()) {
                this.tipkaGotovina = "D".equalsIgnoreCase(tgVal.trim());
            }
        }
        if (kvPairs.containsKey("PRAZNIKIOBRAT")) { try { this.praznikiObrat = Integer.parseInt(kvPairs.get("PRAZNIKIOBRAT")); } catch (Exception ignored) {} }
        if (kvPairs.containsKey("PRAZNIKI")) this.prazniki = "D".equalsIgnoreCase(kvPairs.get("PRAZNIKI"));
        if (kvPairs.containsKey("TISKAMTEXT")) this.tiskamText = "D".equalsIgnoreCase(kvPairs.get("TISKAMTEXT"));
        if (kvPairs.containsKey("IZPISRACUNAPARALEL")) this.izpisRacunaParalel = "D".equalsIgnoreCase(kvPairs.get("IZPISRACUNAPARALEL"));
        if (kvPairs.containsKey("THREADIZPIS")) this.threadIzpis = "D".equalsIgnoreCase(kvPairs.get("THREADIZPIS"));
        if (kvPairs.containsKey("THREADNAROCILO")) this.threadNarocilo = "D".equalsIgnoreCase(kvPairs.get("THREADNAROCILO"));
        if (kvPairs.containsKey("THREADODPRTIIZPISANI")) this.threadOdprtiIzpisani = "D".equalsIgnoreCase(kvPairs.get("THREADODPRTIIZPISANI"));
        if (kvPairs.containsKey("THREADVSE")) this.threadVse = "D".equalsIgnoreCase(kvPairs.get("THREADVSE"));
        if (kvPairs.containsKey("THREADSTORNO")) this.threadStorno = "D".equalsIgnoreCase(kvPairs.get("THREADSTORNO"));
        if (kvPairs.containsKey("THREADT")) this.threadT = "D".equalsIgnoreCase(kvPairs.get("THREADT"));
        if (kvPairs.containsKey("OBRACUNDOVOLJEN")) this.obracunDovoljen = "D".equalsIgnoreCase(kvPairs.get("OBRACUNDOVOLJEN"));
        if (kvPairs.containsKey("TURBONIMINZNESEK")) { try { this.turBoniMinZnesek = Double.parseDouble(kvPairs.get("TURBONIMINZNESEK")); } catch (Exception ignored) {} }
        if (kvPairs.containsKey("BAZENCENASERIJSKEKARTECENIK")) this.bazenCenaSerijskeKarteCenik = "D".equalsIgnoreCase(kvPairs.get("BAZENCENASERIJSKEKARTECENIK"));
        if (kvPairs.containsKey("ERRLOG")) this.errLog = "D".equalsIgnoreCase(kvPairs.get("ERRLOG"));
        if (kvPairs.containsKey("PARTNERFURS")) this.partnerFurs = "D".equalsIgnoreCase(kvPairs.get("PARTNERFURS"));
        if (kvPairs.containsKey("PETEKWEND")) this.petekWend = "D".equalsIgnoreCase(kvPairs.get("PETEKWEND"));
        if (kvPairs.containsKey("TURBONIAKTIVNI")) this.turBoniAktivni = "D".equalsIgnoreCase(kvPairs.get("TURBONIAKTIVNI"));
        if (kvPairs.containsKey("TBDONATORON")) this.tbDonatorOn = "D".equalsIgnoreCase(kvPairs.get("TBDONATORON"));
        if (kvPairs.containsKey("BOLDNAZIVPODJETJA")) this.boldNazivPodjetja = "D".equalsIgnoreCase(kvPairs.get("BOLDNAZIVPODJETJA"));
        if (kvPairs.containsKey("FISKALNOENAKO")) this.fiskalnoEnako = "D".equalsIgnoreCase(kvPairs.get("FISKALNOENAKO"));
        if (kvPairs.containsKey("TURBONINIVO1OK")) {
            this.turBoniNivo1Ok = kvPairs.get("TURBONINIVO1OK");
            parseIntegerList(this.turBoniNivo1Ok, this.turBoniNivo1Dovoljeni);
        }
        if (kvPairs.containsKey("LANGAPP")) {
            String l = kvPairs.get("LANGAPP");
            this.langApp = (l != null) ? l.toLowerCase() : "";
        }
        if (kvPairs.containsKey("HOTELKREDIT0")) this.hotelKredit0 = "D".equalsIgnoreCase(kvPairs.get("HOTELKREDIT0"));
        if (kvPairs.containsKey("BONIVKMD5")) this.boniVkMd5 = "D".equalsIgnoreCase(kvPairs.get("BONIVKMD5"));
        if (kvPairs.containsKey("BONIVKDOLZINA")) { try { this.boniVkDolzina = Integer.parseInt(kvPairs.get("BONIVKDOLZINA")); } catch (Exception ignored) {} }
        if (kvPairs.containsKey("BONIIDDOLZINA")) { try { this.boniIdDolzina = Integer.parseInt(kvPairs.get("BONIIDDOLZINA")); } catch (Exception ignored) {} }
        if (kvPairs.containsKey("PLACILANIZPOGOJ")) this.placilaNizPogoj = kvPairs.get("PLACILANIZPOGOJ");
        if (kvPairs.containsKey("MAXIZPISOVRACUNA")) { try { this.maxIzpisovRacuna = Integer.parseInt(kvPairs.get("MAXIZPISOVRACUNA")); } catch (Exception ignored) {} }
        if (kvPairs.containsKey("INTERVALIZPISANI")) { try { this.intervalIzpisani = Integer.parseInt(kvPairs.get("INTERVALIZPISANI")); } catch (Exception ignored) {} }
        if (kvPairs.containsKey("CENAPOLNJENJE")) this.cenaPolnjenje = kvPairs.get("CENAPOLNJENJE");
        if (kvPairs.containsKey("HISOBRATI")) this.hisObrati = kvPairs.get("HISOBRATI");
        if (kvPairs.containsKey("IZPISANIVIDNIDO")) { try { this.izpisaniVidniDo = Integer.parseInt(kvPairs.get("IZPISANIVIDNIDO")); } catch (Exception ignored) {} }
        if (kvPairs.containsKey("MAXDNINAZAJ")) { try { int v = Integer.parseInt(kvPairs.get("MAXDNINAZAJ")); if (v > 0) this.maxDniNazaj = v; } catch (Exception ignored) {} }
        if (kvPairs.containsKey("NAROCILOSTORNODO")) { try { this.narociloStornoDo = Integer.parseInt(kvPairs.get("NAROCILOSTORNODO")); } catch (Exception ignored) {} }
        if (kvPairs.containsKey("HTPLACILOPOTRDI")) this.htPlaciloPotrdi = "D".equalsIgnoreCase(kvPairs.get("HTPLACILOPOTRDI"));
        if (kvPairs.containsKey("PLACILA_FIKSNI_KUPEC")) {
            this.placilaFiksniKupec = kvPairs.get("PLACILA_FIKSNI_KUPEC");
            parseIntegerList(this.placilaFiksniKupec, this.placilaFiksniKupecIds);
        }
        if (kvPairs.containsKey("PLACILAPODPIS")) {
            this.placilaPodpis = kvPairs.get("PLACILAPODPIS");
            parseIntegerList(this.placilaPodpis, this.placilaPodpisId);
        }
        if (kvPairs.containsKey("BREZVIRTUALKEYBOARD")) this.brezVirtualKeyboard = "D".equalsIgnoreCase(kvPairs.get("BREZVIRTUALKEYBOARD"));
        if (kvPairs.containsKey("WINDOWSDOUBLECLICK")) this.windowsDoubleClick = "D".equalsIgnoreCase(kvPairs.get("WINDOWSDOUBLECLICK"));
        if (kvPairs.containsKey("EKRAN1280")) this.ekran1280 = "D".equalsIgnoreCase(kvPairs.get("EKRAN1280"));
        if (kvPairs.containsKey("POSICEBREZSLIP")) this.posiceBrezSlip = "D".equalsIgnoreCase(kvPairs.get("POSICEBREZSLIP"));
        if (kvPairs.containsKey("POSICEPRINT")) this.posicePrint = "D".equalsIgnoreCase(kvPairs.get("POSICEPRINT"));
        if (kvPairs.containsKey("STORNOPOSICE")) this.stornoPosice = "D".equalsIgnoreCase(kvPairs.get("STORNOPOSICE"));
        if (kvPairs.containsKey("ICEPOS")) this.icePos = "D".equalsIgnoreCase(kvPairs.get("ICEPOS"));
        if (kvPairs.containsKey("ECRPAY")) this.ecrPay = "D".equalsIgnoreCase(kvPairs.get("ECRPAY"));
        if (kvPairs.containsKey("ECRPAY262")) this.ecrPay262 = "D".equalsIgnoreCase(kvPairs.get("ECRPAY262"));
        if (kvPairs.containsKey("ECRPRINT")) this.ecrPrint = "D".equalsIgnoreCase(kvPairs.get("ECRPRINT"));
        if (kvPairs.containsKey("ECRSTORNO")) this.ecrStorno = "D".equalsIgnoreCase(kvPairs.get("ECRSTORNO"));
        if (kvPairs.containsKey("ECRDEBUG")) this.ecrDebug = "D".equalsIgnoreCase(kvPairs.get("ECRDEBUG"));
        if (kvPairs.containsKey("ECRZABA")) this.ecrZaba = "D".equalsIgnoreCase(kvPairs.get("ECRZABA"));
        if (kvPairs.containsKey("ECRREFUND")) this.ecrRefund = "D".equalsIgnoreCase(kvPairs.get("ECRREFUND"));
        if (kvPairs.containsKey("ECRIP")) this.ecrIp = kvPairs.get("ECRIP");
        if (kvPairs.containsKey("ECRRRNMESTO")) { try { this.ecrRrnMesto = Integer.parseInt(kvPairs.get("ECRRRNMESTO")); } catch (Exception ignored) {} }
        if (kvPairs.containsKey("ECRPORT")) this.ecrPort = kvPairs.get("ECRPORT");
        if (kvPairs.containsKey("SIXPAY")) this.sixPay = "D".equalsIgnoreCase(kvPairs.get("SIXPAY"));
        if (kvPairs.containsKey("SIXCDLL")) this.sixCdll = "D".equalsIgnoreCase(kvPairs.get("SIXCDLL"));
        if (kvPairs.containsKey("SIXNAPITNINE")) this.sixNapitnine = "D".equalsIgnoreCase(kvPairs.get("SIXNAPITNINE"));
        if (kvPairs.containsKey("SIXCDLLPATH")) {
            this.sixCdllPath = kvPairs.get("SIXCDLLPATH");
            this.sixCdllPathInit = this.sixCdllPath;
        }
        if (kvPairs.containsKey("SIXPAYSTORNO")) this.sixPayStorno = "D".equalsIgnoreCase(kvPairs.get("SIXPAYSTORNO"));
        if (kvPairs.containsKey("SIXPAYTHREAD")) this.sixPayThread = "D".equalsIgnoreCase(kvPairs.get("SIXPAYTHREAD"));
        if (kvPairs.containsKey("SIXPAYRESET")) this.sixPayReset = "D".equalsIgnoreCase(kvPairs.get("SIXPAYRESET"));
        if (kvPairs.containsKey("SIX2ACTIVE")) this.six2Active = "D".equalsIgnoreCase(kvPairs.get("SIX2ACTIVE"));
        if (kvPairs.containsKey("SIXPAYPRINT")) this.sixPayPrint = "D".equalsIgnoreCase(kvPairs.get("SIXPAYPRINT"));
        if (kvPairs.containsKey("SIXTERMINALIDIP")) this.sixTerminalIdIp = kvPairs.get("SIXTERMINALIDIP");
        if (kvPairs.containsKey("SIXPOSID")) {
            this.sixPosId = kvPairs.get("SIXPOSID");
            if (this.sixPosId != null && this.sixPosId.length() > 6) {
                this.sixPosId = this.sixPosId.substring(0, 6);
            }
        }
        if (kvPairs.containsKey("SIXUSERID")) { try { this.sixUserId = Integer.parseInt(kvPairs.get("SIXUSERID")); } catch (Exception ignored) {} }
        if (this.sixPay || this.ecrPay) this.icePos = false;
        if (kvPairs.containsKey("EDENAR")) this.eDenar = "D".equalsIgnoreCase(kvPairs.get("EDENAR"));
        if (kvPairs.containsKey("WEBNAROCILA")) this.webNarocila = "D".equalsIgnoreCase(kvPairs.get("WEBNAROCILA"));
        if (kvPairs.containsKey("BRISIPLACILAZAWINDOWS")) this.brisiPlacilaZaWindows = kvPairs.get("BRISIPLACILAZAWINDOWS");
        if (kvPairs.containsKey("BAZENI")) {
            this.bazeni = "D".equalsIgnoreCase(kvPairs.get("BAZENI"));
            if (this.bazeni) this.metraAktivna = true;
        }
        if (kvPairs.containsKey("METRAAKTIVNA")) {
            String m = kvPairs.get("METRAAKTIVNA");
            if ("N".equalsIgnoreCase(m)) this.metraAktivna = false;
        }
        if (kvPairs.containsKey("METRAQRKODA")) this.metraQrKoda = "D".equalsIgnoreCase(kvPairs.get("METRAQRKODA"));
        if (kvPairs.containsKey("METRACITALEC")) this.metraCitalec = "D".equalsIgnoreCase(kvPairs.get("METRACITALEC"));
        if (kvPairs.containsKey("METRAWBCCODE")) this.metraWbcCode = kvPairs.get("METRAWBCCODE");
        if (kvPairs.containsKey("METRAAREACODE")) this.metraAreaCode = kvPairs.get("METRAAREACODE");
        if (kvPairs.containsKey("METRAURL")) this.metraUrl = kvPairs.get("METRAURL");
        if (kvPairs.containsKey("METRAPOS")) this.metraPos = kvPairs.get("METRAPOS");
        if (kvPairs.containsKey("METRADEVICE")) this.metraDevice = kvPairs.get("METRADEVICE");
        if (kvPairs.containsKey("METRAISSUECOUNT")) this.metraIssueCount = kvPairs.get("METRAISSUECOUNT");
        if (kvPairs.containsKey("METRAUSERDATA")) this.metraUserData = kvPairs.get("METRAUSERDATA");
        if (kvPairs.containsKey("METRATIMEOUT")) this.metraTimeout = kvPairs.get("METRATIMEOUT");
        if (kvPairs.containsKey("METRAUSER")) this.metraUser = kvPairs.get("METRAUSER");
        if (kvPairs.containsKey("METRAHEXTODEC")) this.metraHexToDec = "D".equalsIgnoreCase(kvPairs.get("METRAHEXTODEC"));
        if (kvPairs.containsKey("METRASTORNOKONTROLA")) this.metraStornoKontrola = "D".equalsIgnoreCase(kvPairs.get("METRASTORNOKONTROLA"));
        if (kvPairs.containsKey("METRALOG")) this.metraLog = "D".equalsIgnoreCase(kvPairs.get("METRALOG"));
        if (kvPairs.containsKey("HIDPRIJAVA")) this.pHidPrijavaIni = "D".equalsIgnoreCase(kvPairs.get("HIDPRIJAVA"));
        this.pHidPrijava = this.pHidPrijavaIni;
        if (kvPairs.containsKey("HIDPRIJAVAFS")) this.pHidPrijavaIniFs = "D".equalsIgnoreCase(kvPairs.get("HIDPRIJAVAFS"));
        if (this.pHidPrijavaIniFs && !this.pHidPrijavaIni) this.pHidPrijava = true;

        if (kvPairs.containsKey("WINDOWSPRINTER")) {
            this.winSpoolPrint = "D".equalsIgnoreCase(kvPairs.get("WINDOWSPRINTER"));
            this.blueToothPrint = !this.winSpoolPrint;
        } else {
            this.blueToothPrint = true;
        }

        if (kvPairs.containsKey("TENZORGAT")) this.tenzorGat = "D".equalsIgnoreCase(kvPairs.get("TENZORGAT"));
        if (kvPairs.containsKey("TENZORIP")) this.tenzorIp = kvPairs.get("TENZORIP");
        if (kvPairs.containsKey("TENZORMID")) this.tenzorMid = kvPairs.get("TENZORMID");
        if (kvPairs.containsKey("TENZORPORT")) this.tenzorPort = kvPairs.get("TENZORPORT");
        if (kvPairs.containsKey("TENZORZAMUDNINA")) this.tenzorZamudnina = kvPairs.get("TENZORZAMUDNINA");
        if (kvPairs.containsKey("TENZORLOG")) this.tenzorLog = "D".equalsIgnoreCase(kvPairs.get("TENZORLOG"));
        if (kvPairs.containsKey("TIPQRKODE")) { try { this.tipQrKode = Integer.parseInt(kvPairs.get("TIPQRKODE")); } catch (Exception ignored) {} }
        if (kvPairs.containsKey("KBPSLIMIT")) { try { this.kbpsLimit = Integer.parseInt(kvPairs.get("KBPSLIMIT")); } catch (Exception ignored) {} }
        if (kvPairs.containsKey("ANDROIDNET2X")) this.androidNet2x = "D".equalsIgnoreCase(kvPairs.get("ANDROIDNET2X"));
        if (kvPairs.containsKey("ANDROIDNETTCP")) this.androidNetTcp = kvPairs.get("ANDROIDNETTCP");
        if (kvPairs.containsKey("TIMERENABLEEKRAN")) { try { this.timerEnableEkran = Integer.parseInt(kvPairs.get("TIMERENABLEEKRAN")); } catch (Exception ignored) {} }
        if (kvPairs.containsKey("TIMEOUTCONNECT")) { try { this.timeOutConnect = Integer.parseInt(kvPairs.get("TIMEOUTCONNECT")); } catch (Exception ignored) {} }
        if (kvPairs.containsKey("TIMEOUTSEND")) { try { this.timeOutSend = Integer.parseInt(kvPairs.get("TIMEOUTSEND")); } catch (Exception ignored) {} }
        if (kvPairs.containsKey("TIMEOUTRECEIVE")) { try { this.timeOutReceive = Integer.parseInt(kvPairs.get("TIMEOUTRECEIVE")); } catch (Exception ignored) {} }
        if (kvPairs.containsKey("ANDROIDNETTCPPORT")) { try { this.androidNetTcpPort = Integer.parseInt(kvPairs.get("ANDROIDNETTCPPORT")); } catch (Exception ignored) {} }
        if (kvPairs.containsKey("ANDROIDNFCIZKLOP")) {
            this.androidNfcIzklop = "D".equalsIgnoreCase(kvPairs.get("ANDROIDNFCIZKLOP"));
            if (this.androidNfcIzklop) {
                this.pnfcprijava = false;
                this.pNfc = false;
            }
        }
        if (kvPairs.containsKey("HTFONTANDROID")) { try { this.htFontAndroid = Integer.parseInt(kvPairs.get("HTFONTANDROID")); } catch (Exception ignored) {} }
        if (kvPairs.containsKey("TISKANJEPAVZA")) {
            String tp = kvPairs.get("TISKANJEPAVZA");
            this.tiskanjePavza = !"N".equalsIgnoreCase(tp) && !"0".equals(tp) && !"FALSE".equalsIgnoreCase(tp);
        }
        if (kvPairs.containsKey("OBRACUNANDROID")) this.obracunAndroid = "D".equalsIgnoreCase(kvPairs.get("OBRACUNANDROID"));
        if (kvPairs.containsKey("PAYTENA")) {
            this.payTenA = "D".equalsIgnoreCase(kvPairs.get("PAYTENA"));
            if (this.payTenA) {
                this.sixTap = false;
            }
        }
        if (kvPairs.containsKey("PAYTENAROSPACKAGE")) this.payTenARosPackage = kvPairs.get("PAYTENAROSPACKAGE");
        if (kvPairs.containsKey("PAYTENAACTIVITYMAIN")) this.payTenAActivityMain = kvPairs.get("PAYTENAACTIVITYMAIN");
        if (kvPairs.containsKey("PAYTENAACTIVITIES")) this.payTenAActivities = kvPairs.get("PAYTENAACTIVITIES");
        if (kvPairs.containsKey("PAYTENAPIN")) this.payTenAPin = kvPairs.get("PAYTENAPIN");
        if (kvPairs.containsKey("PAYTENASTORNO")) this.payTenAStorno = "D".equalsIgnoreCase(kvPairs.get("PAYTENASTORNO"));

        if (kvPairs.containsKey("SIXTAP")) {
            this.sixTap = "D".equalsIgnoreCase(kvPairs.get("SIXTAP"));
            if (this.sixTap) {
                this.icePos = false;
                this.sixPay = false;
                this.payTenA = false;
                // Skladno z Delphi: če je SIXTAP='D' in privzeta WPI verzija 2.2, vklopimo recovery/last-transaction preverjanje
                // (razen če ga RECOVERTAPON='N' spodaj izrecno izklopi)
                if (this.sixTapWpiVersion != null && this.sixTapWpiVersion.contains("2.")) {
                    this.recoverTapOn = true;
                }
            }
        }
        if (kvPairs.containsKey("SIXTAP_STATUS")) this.sixTapStatus = "D".equalsIgnoreCase(kvPairs.get("SIXTAP_STATUS"));
        if (kvPairs.containsKey("SIXTAPSTATUS")) this.sixTapStatus = "D".equalsIgnoreCase(kvPairs.get("SIXTAPSTATUS"));
        if (kvPairs.containsKey("SIXTAP_MANUAL_LAST")) this.sixTapManualLast = "D".equalsIgnoreCase(kvPairs.get("SIXTAP_MANUAL_LAST"));
        if (kvPairs.containsKey("SIXTAP_AUTO_LAST")) this.sixTapAutoLast = "D".equalsIgnoreCase(kvPairs.get("SIXTAP_AUTO_LAST"));
        if (kvPairs.containsKey("SIXTAPPRINT")) this.sixTapPrint = "D".equalsIgnoreCase(kvPairs.get("SIXTAPPRINT"));
        if (kvPairs.containsKey("SIXTAPSTORNO")) this.sixTapStorno = "D".equalsIgnoreCase(kvPairs.get("SIXTAPSTORNO"));
        if (kvPairs.containsKey("SIXTAP_DEBUG")) this.sixTapDebug = "D".equalsIgnoreCase(kvPairs.get("SIXTAP_DEBUG"));
        if (kvPairs.containsKey("SIXTAPSTORNOZADNJI")) this.sixTapStornoZadnji = "D".equalsIgnoreCase(kvPairs.get("SIXTAPSTORNOZADNJI"));
        if (kvPairs.containsKey("SIXTAPWPI_VERSION")) {
            this.sixTapWpiVersion = kvPairs.get("SIXTAPWPI_VERSION");
            if (this.sixTapWpiVersion != null && this.sixTapWpiVersion.contains("2.")) {
                this.recoverTapOn = true;
            }
        }
        if (kvPairs.containsKey("SIXTAP_FORMAT")) this.sixTapFormat = kvPairs.get("SIXTAP_FORMAT");
        if (kvPairs.containsKey("RECOVERTAPON")) {
            this.recoverTapOn = "D".equalsIgnoreCase(kvPairs.get("RECOVERTAPON"));
            if (this.recoverTapOn) {
                this.sixTapWpiVersion = "2.2";
            }
        }
        if (kvPairs.containsKey("TAPONRECOVERINTENT")) this.tapOnRecoverIntent = "D".equalsIgnoreCase(kvPairs.get("TAPONRECOVERINTENT"));
        if (kvPairs.containsKey("TAPONRECOVERLOGOUT")) this.tapOnRecoverLogout = "D".equalsIgnoreCase(kvPairs.get("TAPONRECOVERLOGOUT"));
        if (kvPairs.containsKey("NAPITNINAPOS")) this.napitninaPos = "D".equalsIgnoreCase(kvPairs.get("NAPITNINAPOS"));
        if (kvPairs.containsKey("PRINTEROPTIPOS32")) this.pPrinterBtOptiPos = kvPairs.get("PRINTEROPTIPOS32");
        if (kvPairs.containsKey("FORCETABLETSCREEN")) this.forceTabletScreen = "D".equalsIgnoreCase(kvPairs.get("FORCETABLETSCREEN"));
        if (kvPairs.containsKey("BRISIPLACILAZAANDROID")) this.brisiPlacilaZaAndroid = kvPairs.get("BRISIPLACILAZAANDROID");
        if (kvPairs.containsKey("POPUSTLOJALNOST")) this.pLojalnostPopust = "D".equalsIgnoreCase(kvPairs.get("POPUSTLOJALNOST"));
        if (kvPairs.containsKey("NAPITNINAROS")) {
            this.napitninaRos = "D".equalsIgnoreCase(kvPairs.get("NAPITNINAROS"));
            if (this.napitninaRos) this.napitninaPos = false;
        }
        if (kvPairs.containsKey("KOREKCIJAGUMBMIZE")) { try { this.korekcijaGumbMize = Integer.parseInt(kvPairs.get("KOREKCIJAGUMBMIZE")); } catch (Exception ignored) {} }
        if (kvPairs.containsKey("PRINTER_RACUNI") && !kvPairs.get("PRINTER_RACUNI").trim().isEmpty()) this.printerRacuni = kvPairs.get("PRINTER_RACUNI").trim();
        if (kvPairs.containsKey("PRINTER_RACUN") && !kvPairs.get("PRINTER_RACUN").trim().isEmpty()) this.printerRacuni = kvPairs.get("PRINTER_RACUN").trim();
        if (kvPairs.containsKey("PRINTERRACUNI") && !kvPairs.get("PRINTERRACUNI").trim().isEmpty()) this.printerRacuni = kvPairs.get("PRINTERRACUNI").trim();
        if (kvPairs.containsKey("PRINTERRACUN") && !kvPairs.get("PRINTERRACUN").trim().isEmpty()) this.printerRacuni = kvPairs.get("PRINTERRACUN").trim();

        // Gemini AI glasovno naročanje (MOBINI)
        if (kvPairs.containsKey("AI_ENABLED")) {
            String v = kvPairs.get("AI_ENABLED");
            this.aiEnabled = "D".equalsIgnoreCase(v) || "1".equals(v) || "TRUE".equalsIgnoreCase(v);
        }
        if (kvPairs.containsKey("AI_GEMINI_API_KEY") && !kvPairs.get("AI_GEMINI_API_KEY").trim().isEmpty()) {
            this.aiGeminiApiKey = kvPairs.get("AI_GEMINI_API_KEY").trim();
        }
        if (kvPairs.containsKey("AI_GEMINI_MODEL") && !kvPairs.get("AI_GEMINI_MODEL").trim().isEmpty()) {
            this.aiGeminiModel = kvPairs.get("AI_GEMINI_MODEL").trim();
        }
        if (kvPairs.containsKey("AI_GEMINI_LIVE_MODEL") && !kvPairs.get("AI_GEMINI_LIVE_MODEL").trim().isEmpty()) {
            this.aiGeminiLiveModel = kvPairs.get("AI_GEMINI_LIVE_MODEL").trim();
        }
        if (kvPairs.containsKey("AI_LIVE_AUDIO_MODE") && !kvPairs.get("AI_LIVE_AUDIO_MODE").trim().isEmpty()) {
            this.aiLiveAudioMode = kvPairs.get("AI_LIVE_AUDIO_MODE").trim().toLowerCase(Locale.US);
        }
        if (kvPairs.containsKey("AI_LIVE_AUDIO_OUTPUT")) {
            String v = kvPairs.get("AI_LIVE_AUDIO_OUTPUT");
            this.aiLiveAudioOutput = "D".equalsIgnoreCase(v) || "1".equals(v) || "TRUE".equalsIgnoreCase(v);
        }
        if (kvPairs.containsKey("AI_LIVE_PROACTIVE_AUDIO")) {
            String v = kvPairs.get("AI_LIVE_PROACTIVE_AUDIO");
            this.aiLiveProactiveAudio = "D".equalsIgnoreCase(v) || "1".equals(v) || "TRUE".equalsIgnoreCase(v);
        }
        if (kvPairs.containsKey("AI_VAD_SILENCE_MS")) {
            try {
                int ms = Integer.parseInt(kvPairs.get("AI_VAD_SILENCE_MS").trim());
                if (ms >= 350 && ms <= 5000) this.aiVadSilenceMs = ms;
            } catch (Exception ignored) {}
        }
        if (kvPairs.containsKey("AI_LANG") && !kvPairs.get("AI_LANG").trim().isEmpty()) {
            this.aiLang = kvPairs.get("AI_LANG").trim().toLowerCase(Locale.US);
        }
        if (kvPairs.containsKey("AI_TTS_ENABLED")) {
            String v = kvPairs.get("AI_TTS_ENABLED");
            this.aiTtsEnabled = "D".equalsIgnoreCase(v) || "1".equals(v) || "TRUE".equalsIgnoreCase(v);
        }
    }

    private static void extractFallbackJsonNazivVrednost(String rawJson, Map<String, String> kvPairs) {
        if (rawJson == null || kvPairs == null) return;
        java.util.regex.Pattern p = java.util.regex.Pattern.compile(
                "\"naziv\"\\s*:\\s*\"([^\"]+)\"[\\s\\S]*?\"vrednost\"\\s*:\\s*\"([^\"]*)\"",
                java.util.regex.Pattern.CASE_INSENSITIVE);
        java.util.regex.Matcher m = p.matcher(rawJson);
        while (m.find()) {
            String k = m.group(1) != null ? m.group(1).trim().toUpperCase(Locale.ROOT) : "";
            String v = m.group(2) != null ? m.group(2).trim() : "";
            if (!k.isEmpty() && !v.isEmpty()) {
                kvPairs.put(k, v);
            }
        }
    }

    private static void parseJsonArrayIntoKvPairs(JSONArray arr, Map<String, String> kvPairs) {
        if (arr == null) return;
        for (int i = 0; i < arr.length(); i++) {
            try {
                Object item = arr.get(i);
                if (item instanceof JSONObject) {
                    JSONObject obj = (JSONObject) item;
                    if (obj.has("naziv") && obj.has("vrednost")) {
                        String key = obj.optString("naziv", "");
                        String val = obj.optString("vrednost", "");
                        if (!key.isEmpty()) {
                            kvPairs.put(key.toUpperCase(), val);
                        }
                    } else if (obj.has("key") && obj.has("value")) {
                        String key = obj.optString("key", "");
                        String val = obj.optString("value", "");
                        if (!key.isEmpty()) {
                            kvPairs.put(key.toUpperCase(), val);
                        }
                    } else {
                        parseJsonObjectIntoKvPairs(obj, kvPairs);
                    }
                }
            } catch (Exception ignored) {}
        }
    }

    private static void parseJsonObjectIntoKvPairs(JSONObject json, Map<String, String> kvPairs) {
        if (json == null) return;
        if (json.has("naziv") && json.has("vrednost")) {
            String key = json.optString("naziv", "");
            String val = json.optString("vrednost", "");
            if (!key.isEmpty()) {
                kvPairs.put(key.toUpperCase(), val);
            }
        }
        Iterator<String> keys = json.keys();
        while (keys.hasNext()) {
            String key = keys.next();
            Object val = json.opt(key);
            if (val instanceof JSONArray) {
                parseJsonArrayIntoKvPairs((JSONArray) val, kvPairs);
            } else if (val instanceof JSONObject) {
                parseJsonObjectIntoKvPairs((JSONObject) val, kvPairs);
            } else if (val != null) {
                kvPairs.put(key.toUpperCase(), val.toString());
            }
        }
    }

    private static void parseIntegerList(String raw, List<Integer> targetList) {
        if (raw == null || targetList == null) return;
        targetList.clear();
        String[] parts = raw.split(",");
        for (String p : parts) {
            String t = p.trim();
            if (!t.isEmpty()) {
                try {
                    targetList.add(Integer.parseInt(t));
                } catch (Exception ignored) {}
            }
        }
    }

    // Getters and Setters
    public int getMobileId() { return mobileId; }
    public void setMobileId(int mobileId) { this.mobileId = (mobileId == 0) ? 1 : mobileId; }

    public String getServerUrl() { return serverUrl; }
    public void setServerUrl(String serverUrl) { this.serverUrl = serverUrl; }

    public String getToken() { return token; }
    public void setToken(String token) { this.token = token; }

    public String getFault() { return fault; }
    public void setFault(String fault) { this.fault = fault; }

    public String getCasGetAppConfig() { return casGetAppConfig; }
    public void setCasGetAppConfig(String casGetAppConfig) { this.casGetAppConfig = casGetAppConfig; }

    public String getNapakaZagona() { return napakaZagona; }
    public void setNapakaZagona(String napakaZagona) { this.napakaZagona = napakaZagona; }

    public boolean ispNfc() { return pNfc; }
    public void setpNfc(boolean pNfc) { this.pNfc = pNfc; }

    public boolean isPnfcprijava() { return pnfcprijava; }
    public void setPnfcprijava(boolean pnfcprijava) { this.pnfcprijava = pnfcprijava; }
    public boolean isAndroidNfcIzklop() { return androidNfcIzklop; }

    /**
     * Preverjanje omrežne povezave (skladno z Delphi CheckPovezava).
     */
    public static boolean isNetworkAvailable(Context context) {
        if (context == null) return true;
        try {
            android.net.ConnectivityManager cm = (android.net.ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return true;
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                android.net.Network activeNet = cm.getActiveNetwork();
                if (activeNet == null) return false;
                android.net.NetworkCapabilities caps = cm.getNetworkCapabilities(activeNet);
                return caps != null && (caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI)
                        || caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_CELLULAR)
                        || caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_ETHERNET));
            } else {
                android.net.NetworkInfo info = cm.getActiveNetworkInfo();
                return info != null && info.isConnected();
            }
        } catch (Exception e) {
            return true;
        }
    }

    public Integer getFiskalizacija() { return fiskalizacija; }
    public void setFiskalizacija(Integer fiskalizacija) { this.fiskalizacija = fiskalizacija; }

    public String getDavcnaZaFurs() { return davcnaZaFurs; }
    public void setDavcnaZaFurs(String davcnaZaFurs) { this.davcnaZaFurs = davcnaZaFurs; }

    public boolean isPogrinjki() { return pogrinjki; }
    public void setPogrinjki(boolean pogrinjki) { this.pogrinjki = pogrinjki; }

    public boolean isBarvamTipke() { return barvamTipke; }
    public void setBarvamTipke(boolean barvamTipke) { this.barvamTipke = barvamTipke; }

    public String getAktivenStyle() { return aktivenStyle; }
    public void setAktivenStyle(String aktivenStyle) { this.aktivenStyle = aktivenStyle; }

    public Integer getfPosId() { return (fPosId != null && fPosId > 0) ? fPosId : 500; }
    public Integer getPosId() { return getfPosId(); }
    public void setfPosId(Integer fPosId) { this.fPosId = fPosId; }

    public Integer getfPoslovniProstorId() { return fPoslovniProstorId; }
    public void setfPoslovniProstorId(Integer fPoslovniProstorId) { this.fPoslovniProstorId = fPoslovniProstorId; }

    public String getNazivMobile() { return nazivMobile; }
    public void setNazivMobile(String nazivMobile) { this.nazivMobile = nazivMobile; }

    public int getTipkePosId() { return tipkePosId; }
    public void setTipkePosId(int tipkePosId) {
        if (tipkePosId < 0 || tipkePosId > 1000000) {
            this.tipkePosId = this.pomTipkePosId;
        } else {
            this.tipkePosId = tipkePosId;
        }
    }

    public int getPomTipkePosId() { return pomTipkePosId; }
    public void setPomTipkePosId(int pomTipkePosId) { this.pomTipkePosId = pomTipkePosId; }

    public Integer getTocilnicaId() { return tocilnicaId; }
    public void setTocilnicaId(Integer tocilnicaId) {
        this.tocilnicaId = tocilnicaId;
        this.tekociStrm = tocilnicaId;
    }

    public Integer getTekociStrm() { return tekociStrm; }
    public void setTekociStrm(Integer tekociStrm) { this.tekociStrm = tekociStrm; }

    public Integer getKuhinjaId() { return kuhinjaId; }
    public void setKuhinjaId(Integer kuhinjaId) { this.kuhinjaId = kuhinjaId; }

    public String getPrinterRacuni() { return printerRacuni; }
    public void setPrinterRacuni(String printerRacuni) { this.printerRacuni = printerRacuni; }

    public String getNazivPodjetja() { return nazivPodjetja; }
    public void setNazivPodjetja(String nazivPodjetja) { this.nazivPodjetja = nazivPodjetja; }

    public String getNaslovPodjetja() { return naslovPodjetja; }
    public void setNaslovPodjetja(String naslovPodjetja) { this.naslovPodjetja = naslovPodjetja; }

    public String getDdvStevilka() { return ddvStevilka; }
    public void setDdvStevilka(String ddvStevilka) { this.ddvStevilka = ddvStevilka; }

    public String getNazivProdajnegaMesta() { return nazivProdajnegaMesta; }
    public void setNazivProdajnegaMesta(String nazivProdajnegaMesta) { this.nazivProdajnegaMesta = nazivProdajnegaMesta; }

    public String getNazivObratPE() { return nazivObratPE; }
    public void setNazivObratPE(String nazivObratPE) { this.nazivObratPE = nazivObratPE; }

    public String getNaslovProdajnega() { return naslovProdajnega; }
    public void setNaslovProdajnega(String naslovProdajnega) { this.naslovProdajnega = naslovProdajnega; }

    public boolean ispPopustIzpisPozicije() { return pPopustIzpisPozicije; }
    public void setpPopustIzpisPozicije(boolean pPopustIzpisPozicije) { this.pPopustIzpisPozicije = pPopustIzpisPozicije; }

    public boolean ispLojalnostPopust() { return pLojalnostPopust; }
    public void setpLojalnostPopust(boolean pLojalnostPopust) { this.pLojalnostPopust = pLojalnostPopust; }

    public boolean ispPopust99() { return pPopust99; }
    public void setpPopust99(boolean pPopust99) { this.pPopust99 = pPopust99; }

    public boolean isKreditnaKarticaPlacilo() { return kreditnaKarticaPlacilo; }
    public void setKreditnaKarticaPlacilo(boolean kreditnaKarticaPlacilo) { this.kreditnaKarticaPlacilo = kreditnaKarticaPlacilo; }

    public String getNazivStregelVasJe() { return nazivStregelVasJe; }
    public void setNazivStregelVasJe(String nazivStregelVasJe) { this.nazivStregelVasJe = nazivStregelVasJe; }

    public String getNazivZahvala1() { return nazivZahvala1; }
    public void setNazivZahvala1(String nazivZahvala1) { this.nazivZahvala1 = nazivZahvala1; }

    public String getNazivZahvala2() { return nazivZahvala2; }
    public void setNazivZahvala2(String nazivZahvala2) { this.nazivZahvala2 = nazivZahvala2; }

    public String getNazivZahvala3() { return nazivZahvala3; }
    public void setNazivZahvala3(String nazivZahvala3) { this.nazivZahvala3 = nazivZahvala3; }

    public String getNazivZahvala4() { return nazivZahvala4; }
    public void setNazivZahvala4(String nazivZahvala4) { this.nazivZahvala4 = nazivZahvala4; }

    public int getHisDestinacija() { return hisDestinacija; }
    public void setHisDestinacija(int hisDestinacija) { this.hisDestinacija = hisDestinacija; }

    public int getHisObrat() { return hisObrat; }
    public void setHisObrat(int hisObrat) { this.hisObrat = hisObrat; }

    public int getPrinterSteviloZnakov() { return printerSteviloZnakov; }
    public void setPrinterSteviloZnakov(int printerSteviloZnakov) {
        this.printerSteviloZnakov = (printerSteviloZnakov == 48) ? 42 : printerSteviloZnakov;
    }

    public String getEscAlignCenter() { return escAlignCenter; }
    public void setEscAlignCenter(String val) { this.escAlignCenter = val; }
    public String getEscAlignLeft() { return escAlignLeft; }
    public void setEscAlignLeft(String val) { this.escAlignLeft = val; }
    public String getEscAlignRight() { return escAlignRight; }
    public void setEscAlignRight(String val) { this.escAlignRight = val; }
    public String getEscBoldOff() { return escBoldOff; }
    public void setEscBoldOff(String val) { this.escBoldOff = val; }
    public String getEscBoldOn() { return escBoldOn; }
    public void setEscBoldOn(String val) { this.escBoldOn = val; }
    public String getEscCpi16() { return escCpi16; }
    public void setEscCpi16(String val) { this.escCpi16 = val; }
    public String getEscCpi20() { return escCpi20; }
    public void setEscCpi20(String val) { this.escCpi20 = val; }
    public String getEscCut() { return escCut; }
    public void setEscCut(String val) { this.escCut = val; }
    public String getEscEol() { return escEol; }
    public void setEscEol(String val) { this.escEol = val; }
    public String getEscInitPrint() { return escInitPrint; }
    public void setEscInitPrint(String val) { this.escInitPrint = val; }
    public String getEscInverseOff() { return escInverseOff; }
    public void setEscInverseOff(String val) { this.escInverseOff = val; }
    public String getEscInverseOn() { return escInverseOn; }
    public void setEscInverseOn(String val) { this.escInverseOn = val; }
    public String getEscNewLine() { return escNewLine; }
    public void setEscNewLine(String val) { this.escNewLine = val; }
    public String getEscReset() { return escReset; }
    public void setEscReset(String val) { this.escReset = val; }
    public String getEscUnderlineOff() { return escUnderlineOff; }
    public void setEscUnderlineOff(String val) { this.escUnderlineOff = val; }
    public String getEscUnderlineOn() { return escUnderlineOn; }
    public void setEscUnderlineOn(String val) { this.escUnderlineOn = val; }
    public String getEscWidth2xOff() { return escWidth2xOff; }
    public void setEscWidth2xOff(String val) { this.escWidth2xOff = val; }
    public String getEscWidth2xOn() { return escWidth2xOn; }
    public void setEscWidth2xOn(String val) { this.escWidth2xOn = val; }
    public String getEscPredal() { return escPredal; }
    public void setEscPredal(String val) { this.escPredal = val; }

    public boolean isUpostevamZgorajSpodaj() { return upostevamZgorajSpodaj; }
    public boolean isCenikLokalno() { return cenikLokalno; }
    public int getCenikStDniObnova() { return cenikStDniObnova; }
    public boolean isBazenProdajaSkPaket() { return bazenProdajaSkPaket; }
    public boolean isTiskanjeInicialke() { return tiskanjeInicialke; }
    public int getDavkiFiskalMetoda() { return davkiFiskalMetoda; }
    public boolean isRajoni() { return rajoni; }
    public int getRajonDefault() { return rajonDefault; }
    public int getSelectedRajon() { return selectedRajon; }
    public void setSelectedRajon(int selectedRajon) { this.selectedRajon = selectedRajon; }
    public boolean isPrintAlignLeft() { return printAlignLeft; }
    public boolean isPlacilaEnabled() { return placilaEnabled; }
    public int getZamudaMinute() { return zamudaMinute; }
    public int getValutId() { return valutId; }
    public boolean isKronologIzklop() { return kronologIzklop; }
    public boolean isDebugL0() { return debugL0; }
    public void setDebugL0(boolean debugL0) { this.debugL0 = debugL0; }
    public boolean isDebugL1() { return debugL1; }
    public boolean isDebugL2() { return debugL2; }
    public boolean isDebugL3() { return debugL3; }
    public boolean isWsReconnect() { return wsReconnect; }
    public boolean isObroki() { return obroki; }
    public boolean isObracunBrezIzpisa() { return obracunBrezIzpisa; }
    public boolean isPrintOff() { return printOff; }
    public boolean isRacuniSoLahkoFakture() { return racuniSoLahkoFakture; }
    public int getStdNiValuta() { return stdNiValuta; }
    public String getKlavzulaFaktura() { return klavzulaFaktura; }
    public String getKlavzulaFakturaDavek0() { return klavzulaFakturaDavek0; }
    public String getPlacilaFaktura() { return placilaFaktura; }
    public String getReportFormat() { return reportFormat; }
    public boolean isReprezentancaPoFirmah() { return reprezentancaPoFirmah; }
    public boolean isLokatorji() { return lokatorji; }
    public boolean isBarcodeProdaja() { return barcodeProdaja; }
    public boolean isBarcodeNivo4() { return barcodeNivo4; }
    public boolean isPrintamSlipNaRacun() { return printamSlipNaRacun; }
    public boolean isSkrijGumbiZklop() { return skrijGumbiZklop; }
    public boolean isAkcije() { return akcije; }
    public boolean isAkcijeMize() { return akcijeMize; }
    public void setAkcijeMize(boolean akcijeMize) { this.akcijeMize = akcijeMize; }
    public boolean isAkcijePlacila() { return akcijePlacila; }
    public void setAkcijePlacila(boolean akcijePlacila) { this.akcijePlacila = akcijePlacila; }
    public boolean isAkcijeMizeVisible() { return akcije && akcijeMize; }
    public boolean isAkcijePlacilaVisible() { return akcije && akcijePlacila; }
    public boolean isInkasoAnalitika() { return inkasoAnalitika; }
    public boolean isAutoPrintRacun() { return autoPrintRacun; }
    public boolean ispLogout() { return pLogout; }
    public boolean ispLogoutPoIzpisu() { return pLogoutPoIzpisu; }
    public boolean ispLogoutPoNarocilu() { return pLogoutPoNarocilu; }
    public boolean ispOdjavaDialog() { return pOdjavaDialog; }
    public boolean isPinLogin() { return pinLogin; }
    public int getLogoutCas() { return logoutCas; }
    public boolean isPrintamNarocila() { return printamNarocila; }
    public boolean isPrintBlok() { return printamNarocila; }
    public void setPrintBlok(boolean val) { this.printamNarocila = val; }
    public void setPrintamNarocila(boolean val) { this.printamNarocila = val; }
    public boolean isPrintBlokInNarocilo() { return printBlokInNarocilo; }
    public boolean isPrintamNarocilaNikamor() { return printamNarocilaNikamor; }
    public boolean isNePrintamNarT1() { return nePrintamNarT1; }
    public boolean isNePrintamNarT2() { return nePrintamNarT2; }
    public boolean isNePrintamNarT3() { return nePrintamNarT3; }
    public boolean isNePrintamNarT4() { return nePrintamNarT4; }
    public int getPrintBlokPavza() { return printBlokPavza; }
    public boolean isPrintBrezTiskalnika() { return printBrezTiskalnika; }

    // Gemini AI getters / setters
    public boolean isAiEnabled() { return aiEnabled; }
    public void setAiEnabled(boolean aiEnabled) { this.aiEnabled = aiEnabled; }
    public String getAiGeminiApiKey() { return aiGeminiApiKey != null ? aiGeminiApiKey : ""; }
    public void setAiGeminiApiKey(String aiGeminiApiKey) { this.aiGeminiApiKey = aiGeminiApiKey != null ? aiGeminiApiKey.trim() : ""; }
    public String getMaskedAiGeminiApiKey() {
        String key = getAiGeminiApiKey();
        if (key.isEmpty()) return "";
        if (key.length() <= 8) return "••••";
        return key.substring(0, 4) + "••••" + key.substring(key.length() - 4);
    }
    public String getAiGeminiModel() { return (aiGeminiModel != null && !aiGeminiModel.isEmpty()) ? aiGeminiModel : "gemini-3.8-flash"; }
    public void setAiGeminiModel(String aiGeminiModel) { this.aiGeminiModel = (aiGeminiModel != null && !aiGeminiModel.trim().isEmpty()) ? aiGeminiModel.trim() : "gemini-3.8-flash"; }
    public String getAiGeminiLiveModel() { return (aiGeminiLiveModel != null && !aiGeminiLiveModel.isEmpty()) ? aiGeminiLiveModel : "gemini-4-live"; }
    public void setAiGeminiLiveModel(String aiGeminiLiveModel) { this.aiGeminiLiveModel = (aiGeminiLiveModel != null && !aiGeminiLiveModel.trim().isEmpty()) ? aiGeminiLiveModel.trim() : "gemini-4-live"; }
    public String getAiLiveAudioMode() { return (aiLiveAudioMode != null && !aiLiveAudioMode.isEmpty()) ? aiLiveAudioMode : "vad"; }
    public void setAiLiveAudioMode(String aiLiveAudioMode) { this.aiLiveAudioMode = aiLiveAudioMode != null ? aiLiveAudioMode.trim().toLowerCase(Locale.US) : "vad"; }
    public boolean isAiLiveWsMode() { return "live_ws".equalsIgnoreCase(getAiLiveAudioMode()); }
    public boolean isAiLiveAudioOutput() { return aiLiveAudioOutput; }
    public void setAiLiveAudioOutput(boolean aiLiveAudioOutput) { this.aiLiveAudioOutput = aiLiveAudioOutput; }
    public boolean isAiLiveProactiveAudio() { return aiLiveProactiveAudio; }
    public void setAiLiveProactiveAudio(boolean aiLiveProactiveAudio) { this.aiLiveProactiveAudio = aiLiveProactiveAudio; }
    public int getAiVadSilenceMs() { return aiVadSilenceMs; }
    public void setAiVadSilenceMs(int aiVadSilenceMs) { this.aiVadSilenceMs = Math.max(350, Math.min(5000, aiVadSilenceMs)); }
    public String getAiLang() { return (aiLang != null && !aiLang.isEmpty()) ? aiLang : "auto"; }
    public void setAiLang(String aiLang) { this.aiLang = aiLang != null ? aiLang.trim().toLowerCase(Locale.US) : "auto"; }
    public boolean isAiTtsEnabled() { return aiTtsEnabled; }
    public void setAiTtsEnabled(boolean aiTtsEnabled) { this.aiTtsEnabled = aiTtsEnabled; }
    public boolean isPrintamVoucher() { return printamVoucher; }
    public void setPrintamVoucher(boolean val) { this.printamVoucher = val; }
    public int getNivo4IdVoucher() { return nivo4IdVoucher; }
    public int getNapitnineProcentKuh() { return napitnineProcentKuh; }
    public boolean isNapitnine() { return napitnine; }
    public boolean isVraciloNum() { return vraciloNum; }
    public boolean isCroFisk() { return croFisk; }
    public boolean isCroNapitnine() { return croNapitnine; }
    public boolean isSortPlacila() { return sortPlacila; }
    public String getDpoVr1() { return dpoVr1; }
    public String getDpoVr2() { return dpoVr2; }
    public String getDpoVr3() { return dpoVr3; }
    public String getDpoVr4() { return dpoVr4; }
    public String getDpoVr5() { return dpoVr5; }
    public String getDpoVr6() { return dpoVr6; }
    public boolean ispCheckPinPotekel() { return pCheckPinPotekel; }
    public boolean isNiStornoIzpisanegaNarocila() { return niStornoIzpisanegaNarocila; }
    public boolean isOverrideStornoPoslanoNarocilo() { return overrideStornoPoslanoNarocilo; }
    public boolean isStornoRazlogVr() { return stornoRazlogVr; }
    public boolean isStornoOsebaStorniral() { return stornoOsebaStorniral; }
    public boolean isStornoPosVirtual() { return stornoPosVirtual; }
    public boolean isStornoPosOverride() { return stornoPosOverride; }
    public boolean isNovaVrsticaNarocila() { return novaVrsticaNarocila; }
    public boolean isEditKolicinaAdd() { return editKolicinaAdd; }
    public boolean isPluAktiven() { return pluAktiven; }
    public boolean isPodatkiNaNapravi() { return podatkiNaNapravi; }
    public boolean isIzpisOpombaRacun() { return izpisOpombaRacun; }
    public boolean isZamenjavaMarkerMize() { return zamenjavaMarkerMize; }
    public boolean isOpombeTabelaOff() { return opombeTabelaOff; }
    public boolean isZamenjavaMarkerEdit() { return zamenjavaMarkerEdit; }
    public boolean isVnosCeneZaVseIni() { return vnosCeneZaVseIni; }
    public boolean isVnosCeneZaVse() { return vnosCeneZaVse; }
    public boolean isHodNarocila() { return hodNarocila; }
    public String getTekociHod() { return tekociHod != null ? tekociHod : ""; }
    public void setTekociHod(String tekociHod) { this.tekociHod = tekociHod != null ? tekociHod : ""; }
    public boolean isPrintamStornoNarocila() { return printamStornoNarocila; }
    public boolean isMizeInRacuni() { return mizeInRacuni; }
    public boolean isPrintNarocilaLokalno() { return printNarocilaLokalno; }
    public boolean isLestvicaEpHt() { return lestvicaEpHt; }
    public boolean isLestvicaEp() { return lestvicaEp; }
    public boolean isDnCenik() { return dnCenik; }
    public boolean isCena0Cenik() { return cena0Cenik; }
    public boolean isCena0Dovoljena() { return cena0Dovoljena; }
    public boolean isPopust99Proporcialno() { return popust99Proporcialno; }
    public int getPlaciloHk() { return placiloHk; }
    public int getBonNivo4Id() { return bonNivo4Id; }
    public double getProcentNivelacije() { return procentNivelacije; }
    public int getModelCena2() { return modelCena2; }
    public boolean isCena2Vikend() { return cena2Vikend; }
    public boolean isCena2Aktivna() { return cena2Aktivna; }
    public void setCena2Aktivna(boolean cena2Aktivna) { this.cena2Aktivna = cena2Aktivna; }
    public synchronized boolean isLahkoPreklopiCenik() {
        return isDovoljeno(si.ros.RosKasa.models.PraviceConsts.SLahkoPreklopiCenik);
    }
    public boolean isCena2PreklopOff() { return cena2PreklopOff; }
    public boolean isOdpriVseRacune() { return odpriVseRacune; }
    public boolean isRazlogStorno() { return razlogStorno; }
    public boolean isCrmAktiven() { return crmAktiven; }
    public boolean isSkupineNaSobo() { return skupineNaSobo; }
    public int getStKopijSlip() { return stKopijSlip; }
    public boolean isKkRocno() { return kkRocno; }
    public int getKredKarticaKupecId() { return kredKarticaKupecId; }
    public int getKredKarticaKupecIdDiners() { return kredKarticaKupecIdDiners; }
    public int getkKarticaKupecIdRocno() { return kKarticaKupecIdRocno; }
    public int getkKarticaTippartnerRocno() { return kKarticaTippartnerRocno; }

    public synchronized boolean hasCachedCenik() { return !cachedCenik.isEmpty(); }
    public synchronized List<CenikListAdapter.CenikItem> getCachedCenik() { return new ArrayList<>(cachedCenik); }
    public synchronized void setCachedCenik(List<CenikListAdapter.CenikItem> items) {
        cachedCenik.clear();
        cachedSortedCenik.clear();
        cachedSortedCenikValid = false;
        if (items != null) {
            cachedCenik.addAll(items);
            for (CenikListAdapter.CenikItem ci : items) {
                if (ci != null && ci.nivo4Id > 0 && ci.naziv != null && !ci.naziv.trim().isEmpty()) {
                    nivo4NazivLookup.put(ci.nivo4Id, ci.naziv.trim());
                }
            }
        }
    }

    public synchronized List<CenikListAdapter.CenikItem> getCachedSortedCenikIfValid(boolean cena2Active, boolean allowCena0) {
        if (cachedSortedCenikValid
                && cachedSortedCenikCena2 == cena2Active
                && cachedSortedCenikAllow0 == allowCena0
                && cachedSortedCenikCena0Dov == this.cena0Dovoljena
                && cachedSortedCenikModelCena2 == this.modelCena2) {
            return new ArrayList<>(cachedSortedCenik);
        }
        return null;
    }

    public synchronized void setCachedSortedCenik(List<CenikListAdapter.CenikItem> sorted, boolean cena2Active, boolean allowCena0) {
        cachedSortedCenik.clear();
        if (sorted != null) cachedSortedCenik.addAll(sorted);
        cachedSortedCenikCena2 = cena2Active;
        cachedSortedCenikAllow0 = allowCena0;
        cachedSortedCenikCena0Dov = this.cena0Dovoljena;
        cachedSortedCenikModelCena2 = this.modelCena2;
        cachedSortedCenikValid = true;
    }

    public synchronized void invalidateSortedCenikCache() {
        cachedSortedCenik.clear();
        cachedSortedCenikValid = false;
    }

    public synchronized List<RacunSeznamItem> getCachedOpenAccounts() {
        return new ArrayList<>(cachedOpenAccounts);
    }

    public synchronized void setCachedOpenAccounts(List<RacunSeznamItem> accounts) {
        java.util.Map<Integer, String[]> prevDateTimeMap = new java.util.HashMap<>();
        for (RacunSeznamItem prev : cachedOpenAccounts) {
            if (prev != null && prev.getRacunId() > 0 && (!prev.getDatum().isEmpty() || !prev.getUra().isEmpty())) {
                prevDateTimeMap.put(prev.getRacunId(), new String[]{prev.getDatum(), prev.getUra()});
            }
        }
        cachedOpenAccounts.clear();
        if (accounts != null) {
            for (RacunSeznamItem item : accounts) {
                if (item != null) {
                    if (item.getDatum().isEmpty() && item.getUra().isEmpty()) {
                        String[] dt = prevDateTimeMap.get(item.getRacunId());
                        if (dt != null) {
                            item.setDatum(dt[0]);
                            item.setUra(dt[1]);
                        }
                    }
                    cachedOpenAccounts.add(item);
                }
            }
        }
    }

    public synchronized boolean isPraznikiCheckedToday() {
        String today = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
        return today.equals(praznikiCheckedDate);
    }

    public synchronized void markPraznikiCheckedToday() {
        praznikiCheckedDate = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
    }

    public synchronized void resetPraznikiChecked() {
        praznikiCheckedDate = "";
    }

    public synchronized boolean hasCachedHitreTipke() { return !cachedHitreTipke.isEmpty(); }
    public synchronized List<HitraTipkaTp> getCachedHitreTipke() { return new ArrayList<>(cachedHitreTipke); }
    public synchronized void setCachedHitreTipke(List<HitraTipkaTp> items) {
        cachedHitreTipke.clear();
        if (items != null) {
            cachedHitreTipke.addAll(items);
            for (HitraTipkaTp ht : items) {
                if (ht != null && ht.getNivo4Id() != null && ht.getNivo4Id() > 0 && ht.getNaziv() != null && !ht.getNaziv().trim().isEmpty()) {
                    nivo4NazivLookup.putIfAbsent(ht.getNivo4Id(), ht.getNaziv().trim());
                }
            }
        }
    }

    public synchronized void clearCenikCache() {
        cachedCenik.clear();
        cachedSortedCenik.clear();
        cachedSortedCenikValid = false;
        cachedHitreTipke.clear();
        nivo4NazivLookup.clear();
        resetSeznamPlacanoMode();
    }

    public void registerNazivForNivo4(int nivo4Id, String naziv) {
        if (nivo4Id > 0 && naziv != null && !naziv.trim().isEmpty() && !naziv.startsWith("Artikel #")) {
            nivo4NazivLookup.put(nivo4Id, naziv.trim());
        }
    }

    public String findNazivByNivo4Id(int nivo4Id) {
        if (nivo4Id <= 0) return "";
        String found = nivo4NazivLookup.get(nivo4Id);
        if (found != null && !found.trim().isEmpty()) {
            return found;
        }
        for (CenikListAdapter.CenikItem ci : cachedCenik) {
            if (ci.nivo4Id == nivo4Id && ci.naziv != null && !ci.naziv.trim().isEmpty()) {
                nivo4NazivLookup.put(nivo4Id, ci.naziv.trim());
                return ci.naziv.trim();
            }
        }
        for (HitraTipkaTp ht : cachedHitreTipke) {
            if (ht.getNivo4Id() != null && ht.getNivo4Id() == nivo4Id && ht.getNaziv() != null && !ht.getNaziv().trim().isEmpty()) {
                nivo4NazivLookup.put(nivo4Id, ht.getNaziv().trim());
                return ht.getNaziv().trim();
            }
        }
        if (currentRacun != null && currentRacun.getRacPozic() != null) {
            for (PozicijaTp p : currentRacun.getRacPozic()) {
                if (p != null && p.getNivo4Id() != null && p.getNivo4Id() == nivo4Id) {
                    String pNaziv = p.getNazivRaw();
                    if (pNaziv != null && !pNaziv.trim().isEmpty() && !pNaziv.startsWith("Artikel #")) {
                        nivo4NazivLookup.put(nivo4Id, pNaziv.trim());
                        return pNaziv.trim();
                    }
                }
            }
        }
        return "";
    }

    public synchronized boolean hasCachedPlacila() { return !cachedPlacila.isEmpty(); }
    public synchronized List<NacPlacTp> getCachedPlacila() { return new ArrayList<>(cachedPlacila); }
    public synchronized List<Integer> getPlacilnaSredstva() { return new ArrayList<>(placilnaSredstva); }
    public synchronized void setPlacilnaSredstva(List<Integer> list) {
        this.placilnaSredstva.clear();
        if (list != null) this.placilnaSredstva.addAll(list);
    }

    public synchronized void filterAndSetCachedPlacila(List<NacPlacTp> rawPlacila) {
        cachedPlacila.clear();
        if (rawPlacila == null || rawPlacila.isEmpty()) return;

        // Izloči plačila določena v BRISIPLACILAZAANDROID (seznam ločen z vejico, podpičjem ali presledkom)
        java.util.Set<Integer> excludeIds = new java.util.HashSet<>();
        if (brisiPlacilaZaAndroid != null && !brisiPlacilaZaAndroid.trim().isEmpty()) {
            String[] parts = brisiPlacilaZaAndroid.split("[,;\\s]+");
            for (String p : parts) {
                try {
                    if (!p.trim().isEmpty()) {
                        excludeIds.add(Integer.parseInt(p.trim()));
                    }
                } catch (Exception ignored) {}
            }
        }

        if (placilnaSredstva != null && !placilnaSredstva.isEmpty()) {
            for (Integer psId : placilnaSredstva) {
                if (psId == null || excludeIds.contains(psId)) continue;
                for (NacPlacTp np : rawPlacila) {
                    if (np.getPlaciloId() == psId) {
                        cachedPlacila.add(np);
                        break;
                    }
                }
            }
        } else {
            for (NacPlacTp np : rawPlacila) {
                if (np != null && !excludeIds.contains(np.getPlaciloId())) {
                    cachedPlacila.add(np);
                }
            }
        }

        // Delphi sintetično plačilo 399 za ročno kreditno kartico (če je aktivno)
        if (kreditnaKarticaPlacilo && isKkRocno() && !excludeIds.contains(399)) {
            boolean alreadyHas399 = false;
            for (NacPlacTp np : cachedPlacila) {
                if (np.getPlaciloId() == 399) {
                    alreadyHas399 = true;
                    break;
                }
            }
            if (!alreadyHas399) {
                NacPlacTp kk = new NacPlacTp(399, "KREDIT. KARTICA", 3);
                kk.setInkaso(1);
                kk.setFiskalno(1);
                kk.setVrsta(1);
                kk.setStoritevId(getkKarticaTippartnerRocno());
                kk.setStKopij(1);
                cachedPlacila.add(kk);
            }
        }

        if (sortPlacila) {
            cachedPlacila.sort((a, b) -> {
                String na = (a != null && a.getNaziv() != null) ? a.getNaziv() : "";
                String nb = (b != null && b.getNaziv() != null) ? b.getNaziv() : "";
                return na.compareToIgnoreCase(nb);
            });
        }
    }

    public synchronized int placilometoda(int placiloId) {
        if (isPosIntentActive()) {
            if ((sixTapPlaciloId > 0 && placiloId == sixTapPlaciloId) ||
                (payTenAPlaciloId > 0 && placiloId == payTenAPlaciloId)) {
                return 14;
            }
        }
        for (NacPlacTp np : cachedPlacila) {
            if (np != null && np.getPlaciloId() == placiloId) {
                int m = np.getMetoda();
                if (isPosIntentActive()) {
                    if (m == 14) return 14;
                    String naz = np.getNaziv() != null ? np.getNaziv().toUpperCase() : "";
                    if (naz.contains("POS") || naz.contains("KARTIC") || naz.contains("KREDITN")) {
                        return 14;
                    }
                } else if (m == 14) {
                    return 2;
                }
                return m;
            }
        }
        if (placiloId == 14) return 14;
        if (placiloId == 3 || placiloId == 399) return 3;
        if (placiloId == 6 || placiloId == 8) return 6;
        if (placiloId == 4) return 4;
        if (placiloId == 5) return 5;
        if (placiloId == 2) {
            return isPosIntentActive() ? 14 : 2;
        }
        return 1; // Privzeto 1 (Gotovina)
    }

    public synchronized NacPlacTp getPlaciloByMetoda(int metoda) {
        if (cachedPlacila != null && !cachedPlacila.isEmpty()) {
            // 1. Točno ujemanje po metodi
            for (NacPlacTp np : cachedPlacila) {
                if (np != null && np.getMetoda() == metoda) {
                    return np;
                }
            }
            // 2. Če je metoda 14 (Intent plačilo), a specifične metode 14 ni v bazi:
            if (metoda == 14) {
                if (sixTapPlaciloId > 0) {
                    NacPlacTp np = getPlaciloById(sixTapPlaciloId);
                    if (np != null) return np;
                }
                if (payTenAPlaciloId > 0) {
                    NacPlacTp np = getPlaciloById(payTenAPlaciloId);
                    if (np != null) return np;
                }
                for (NacPlacTp np : cachedPlacila) {
                    if (np != null) {
                        String naz = np.getNaziv().toUpperCase();
                        if (naz.contains("POS") || naz.contains("KARTIC") || naz.contains("KREDITN")) {
                            return np;
                        }
                    }
                }
            }
            // 3. Fallback po privzetih ID-jih za standardne metode
            if (metoda == 1) {
                NacPlacTp np = getPlaciloById(1);
                if (np != null) return np;
            } else if (metoda == 3) {
                NacPlacTp np = getPlaciloById(3);
                if (np != null) return np;
                np = getPlaciloById(399);
                if (np != null) return np;
            } else if (metoda == 6) {
                NacPlacTp np = getPlaciloById(8);
                if (np != null) return np;
            } else if (metoda == 4) {
                NacPlacTp np = getPlaciloById(4);
                if (np != null) return np;
            } else if (metoda == 5) {
                NacPlacTp np = getPlaciloById(5);
                if (np != null) return np;
            }
        }

        // Sintetični fallback objekti (če cachedPlacila še niso na voljo)
        if (metoda == 1) {
            NacPlacTp np = new NacPlacTp(1, "GOTOVINA", 1);
            np.setFiskalno(1);
            return np;
        } else if (metoda == 14) {
            int pid = sixTapPlaciloId > 0 ? sixTapPlaciloId : (payTenAPlaciloId > 0 ? payTenAPlaciloId : 2);
            NacPlacTp np = new NacPlacTp(pid, "KREDITNA K POS", 14);
            np.setFiskalno(1);
            return np;
        } else if (metoda == 3) {
            NacPlacTp np = new NacPlacTp(3, "KRED. K ROCNO", 3);
            np.setFiskalno(1);
            return np;
        } else if (metoda == 6) {
            NacPlacTp np = new NacPlacTp(8, "GOST HOTELA", 6);
            np.setFiskalno(0);
            return np;
        } else if (metoda == 4) {
            NacPlacTp np = new NacPlacTp(4, "DOBAVNICA", 4);
            np.setFiskalno(0);
            return np;
        } else if (metoda == 5) {
            NacPlacTp np = new NacPlacTp(5, "REPREZENTANCA", 5);
            np.setFiskalno(0);
            return np;
        }
        return new NacPlacTp(metoda, "Plačilo #" + metoda, metoda);
    }

    public synchronized NacPlacTp findPlaciloByNameContains(String namePart) {
        if (cachedPlacila != null && namePart != null) {
            String q = namePart.trim().toUpperCase();
            for (NacPlacTp np : cachedPlacila) {
                if (np != null && np.getNaziv().toUpperCase().contains(q)) {
                    return np;
                }
            }
        }
        return null;
    }

    public boolean isPosIntentActive() {
        return payTenA || sixTap;
    }

    public synchronized NacPlacTp getPlaciloById(int placiloId) {
        for (NacPlacTp np : cachedPlacila) {
            if (np.getPlaciloId() == placiloId) {
                return np;
            }
        }
        return null;
    }

    public synchronized int stKopijPlacila(RacunTp racun) {
        int maxKopije = 1;
        if (racun != null && racun.getRacPlaci() != null) {
            for (PlaciloTp pl : racun.getRacPlaci()) {
                if (pl != null && !pl.isRowDeleted() && pl.getPlaciloId() != 99) {
                    NacPlacTp np = getPlaciloById(pl.getPlaciloId());
                    if (np != null && np.getStKopij() != null && np.getStKopij() > maxKopije) {
                        maxKopije = np.getStKopij();
                    }
                }
            }
        }
        return maxKopije;
    }
    public int getHotkey3() { return hotkey3; }
    public void setHotkey3(int hotkey3) { this.hotkey3 = hotkey3; }
    public int getHotkey4() { return hotkey4; }
    public void setHotkey4(int hotkey4) { this.hotkey4 = hotkey4; }
    public int getHotkey5() { return hotkey5; }
    public void setHotkey5(int hotkey5) { this.hotkey5 = hotkey5; }
    public boolean isTipkaGotovina() { return tipkaGotovina; }
    public void setTipkaGotovina(boolean tipkaGotovina) { this.tipkaGotovina = tipkaGotovina; }
    public int getPraznikiObrat() { return praznikiObrat; }
    public boolean isPrazniki() { return prazniki; }
    public boolean isTiskamText() { return tiskamText; }
    public boolean isIzpisRacunaParalel() { return izpisRacunaParalel; }
    public boolean isThreadIzpis() { return threadIzpis; }
    public boolean isThreadNarocilo() { return threadNarocilo; }
    public boolean isThreadOdprtiIzpisani() { return threadOdprtiIzpisani; }
    public boolean isThreadVse() { return threadVse; }
    public boolean isThreadStorno() { return threadStorno; }
    public boolean isThreadT() { return threadT; }
    public boolean isObracunDovoljen() { return obracunDovoljen; }
    public double getTurBoniMinZnesek() { return turBoniMinZnesek; }
    public boolean isBazenCenaSerijskeKarteCenik() { return bazenCenaSerijskeKarteCenik; }
    public boolean isErrLog() { return errLog; }
    public boolean isPartnerFurs() { return partnerFurs; }
    public boolean isPetekWend() { return petekWend; }
    public boolean isTurBoniAktivni() { return turBoniAktivni; }
    public boolean isTbDonatorOn() { return tbDonatorOn; }
    public boolean isBoldNazivPodjetja() { return boldNazivPodjetja; }
    public boolean isFiskalnoEnako() { return fiskalnoEnako; }
    public void setFiskalnoEnako(boolean fiskalnoEnako) { this.fiskalnoEnako = fiskalnoEnako; }
    public String getTurBoniNivo1Ok() { return turBoniNivo1Ok; }
    public List<Integer> getTurBoniNivo1Dovoljeni() { return turBoniNivo1Dovoljeni; }
    public String getLangApp() { return langApp; }
    public boolean isHotelKredit0() { return hotelKredit0; }
    public boolean isBoniVkMd5() { return boniVkMd5; }
    public int getBoniVkDolzina() { return boniVkDolzina; }
    public int getBoniIdDolzina() { return boniIdDolzina; }
    public String getPlacilaNizPogoj() { return placilaNizPogoj; }
    public int getMaxIzpisovRacuna() { return maxIzpisovRacuna; }
    public int getIntervalIzpisani() { return intervalIzpisani; }
    public String getCenaPolnjenje() { return cenaPolnjenje; }
    public String getHisObrati() { return hisObrati; }
    public int getIzpisaniVidniDo() { return izpisaniVidniDo; }
    public int getMaxDniNazaj() { return maxDniNazaj > 0 ? maxDniNazaj : 365; }
    public int getNarociloStornoDo() { return narociloStornoDo; }
    public boolean isHtPlaciloPotrdi() { return htPlaciloPotrdi; }
    public String getPlacilaFiksniKupec() { return placilaFiksniKupec; }
    public boolean isPlaciloFiksniKupec(int placiloId) { return placilaFiksniKupecIds.contains(placiloId); }
    public String getPlacilaPodpis() { return placilaPodpis; }
    public List<Integer> getPlacilaPodpisId() { return placilaPodpisId; }
    public boolean isBrezVirtualKeyboard() { return brezVirtualKeyboard; }
    public boolean isWindowsDoubleClick() { return windowsDoubleClick; }
    public boolean isEkran1280() { return ekran1280; }
    public boolean isPosiceBrezSlip() { return posiceBrezSlip; }
    public boolean isPosicePrint() { return posicePrint; }
    public boolean isStornoPosice() { return stornoPosice; }
    public boolean isIcePos() { return icePos; }
    public boolean isEcrPay() { return ecrPay; }
    public boolean isEcrPay262() { return ecrPay262; }
    public boolean isEcrPrint() { return ecrPrint; }
    public boolean isEcrStorno() { return ecrStorno; }
    public boolean isEcrDebug() { return ecrDebug; }
    public boolean isEcrZaba() { return ecrZaba; }
    public boolean isEcrRefund() { return ecrRefund; }
    public String getEcrIp() { return ecrIp; }
    public int getEcrRrnMesto() { return ecrRrnMesto; }
    public String getEcrPort() { return ecrPort; }
    public boolean isSixPay() { return sixPay; }
    public boolean isSixCdll() { return sixCdll; }
    public boolean isSixNapitnine() { return sixNapitnine; }
    public String getSixCdllPath() { return sixCdllPath; }
    public String getSixCdllPathInit() { return sixCdllPathInit; }
    public boolean isSixPayStorno() { return sixPayStorno; }
    public boolean isSixPayThread() { return sixPayThread; }
    public boolean isSixPayReset() { return sixPayReset; }
    public boolean isSix2Active() { return six2Active; }
    public boolean isSixPayPrint() { return sixPayPrint; }
    public String getSixTerminalIdIp() { return sixTerminalIdIp; }
    public String getSixPosId() { return sixPosId; }
    public int getSixUserId() { return sixUserId; }
    public boolean iseDenar() { return eDenar; }
    public boolean isWebNarocila() { return webNarocila; }
    public String getBrisiPlacilaZaWindows() { return brisiPlacilaZaWindows; }
    public boolean isBazeni() { return bazeni; }
    public boolean isMetraAktivna() { return metraAktivna; }
    public boolean isMetraQrKoda() { return metraQrKoda; }
    public boolean isMetraCitalec() { return metraCitalec; }
    public String getMetraWbcCode() { return metraWbcCode; }
    public String getMetraAreaCode() { return metraAreaCode; }
    public String getMetraUrl() { return metraUrl; }
    public String getMetraPos() { return metraPos; }
    public String getMetraDevice() { return metraDevice; }
    public String getMetraIssueCount() { return metraIssueCount; }
    public String getMetraUserData() { return metraUserData; }
    public String getMetraTimeout() { return metraTimeout; }
    public String getMetraUser() { return metraUser; }
    public boolean isMetraHexToDec() { return metraHexToDec; }
    public boolean isMetraStornoKontrola() { return metraStornoKontrola; }
    public boolean isMetraLog() { return metraLog; }
    public boolean ispHidPrijavaIni() { return pHidPrijavaIni; }
    public boolean ispHidPrijava() { return pHidPrijava; }
    public boolean ispHidPrijavaIniFs() { return pHidPrijavaIniFs; }
    public boolean isWinSpoolPrint() { return winSpoolPrint; }
    public boolean isBlueToothPrint() { return blueToothPrint; }
    public boolean isTenzorGat() { return tenzorGat; }
    public String getTenzorIp() { return tenzorIp; }
    public String getTenzorMid() { return tenzorMid; }
    public String getTenzorPort() { return tenzorPort; }
    public String getTenzorZamudnina() { return tenzorZamudnina; }
    public boolean isTenzorLog() { return tenzorLog; }
    public int getTipQrKode() { return tipQrKode; }
    public int getKbpsLimit() { return kbpsLimit; }
    public boolean isAndroidNet2x() { return androidNet2x; }
    public String getAndroidNetTcp() { return androidNetTcp; }
    public int getTimerEnableEkran() { return timerEnableEkran; }
    public int getTimeOutConnect() { return timeOutConnect; }
    public int getTimeOutSend() { return timeOutSend; }
    public int getTimeOutReceive() { return timeOutReceive; }
    public int getAndroidNetTcpPort() { return androidNetTcpPort; }
    public int getHtFontAndroid() { return htFontAndroid; }
    public boolean isTiskanjePavza() { return tiskanjePavza; }
    public void setTiskanjePavza(boolean val) { this.tiskanjePavza = val; }
    public String getZadnjiSlipText() { return zadnjiSlipText != null ? zadnjiSlipText : ""; }
    public void setZadnjiSlipText(String slip) { this.zadnjiSlipText = slip != null ? slip : ""; }
    public int getZadnjiSlipRacunId() { return zadnjiSlipRacunId; }
    public void setZadnjiSlipRacunId(int racunId) { this.zadnjiSlipRacunId = racunId; }
    public void setZadnjiSlip(int racunId, String slip) {
        this.zadnjiSlipRacunId = racunId;
        this.zadnjiSlipText = slip != null ? slip : "";
    }
    public void clearZadnjiSlip() {
        this.zadnjiSlipRacunId = 0;
        this.zadnjiSlipText = "";
    }
    public boolean isObracunAndroid() { return obracunAndroid; }
    public boolean isPayTenA() { return payTenA; }
    public void setPayTenA(boolean payTenA) {
        this.payTenA = payTenA;
        if (payTenA) this.sixTap = false;
    }
    public String getPayTenARosPackage() { return payTenARosPackage; }
    public void setPayTenARosPackage(String pkg) { this.payTenARosPackage = pkg; }
    public String getPayTenAActivityMain() { return payTenAActivityMain; }
    public void setPayTenAActivityMain(String act) { this.payTenAActivityMain = act; }
    public String getPayTenAActivities() { return payTenAActivities; }
    public void setPayTenAActivities(String act) { this.payTenAActivities = act; }
    public String getPayTenAPin() { return payTenAPin; }
    public void setPayTenAPin(String pin) { this.payTenAPin = pin; }
    public boolean isPayTenAStorno() { return payTenAStorno; }
    public void setPayTenAStorno(boolean storno) { this.payTenAStorno = storno; }
    public int getPayTenAPlaciloId() { return payTenAPlaciloId; }
    public void setPayTenAPlaciloId(int id) { this.payTenAPlaciloId = id; }
    public int getZadnjiPayTenARacunId() { return zadnjiPayTenARacunId; }
    public void setZadnjiPayTenARacunId(int id) { this.zadnjiPayTenARacunId = id; }
    public int getZadnjaPayTenAPozicijaId() { return zadnjaPayTenAPozicijaId; }
    public void setZadnjaPayTenAPozicijaId(int id) { this.zadnjaPayTenAPozicijaId = id; }
    public boolean isPayTenIntransaction() { return payTenIntransaction; }
    public void setPayTenIntransaction(boolean inTrans) { this.payTenIntransaction = inTrans; }

    public boolean isSixTap() { return sixTap; }
    public void setSixTap(boolean sixTap) {
        this.sixTap = sixTap;
        if (sixTap) this.payTenA = false;
    }
    public boolean isSixTapManualLast() { return sixTapManualLast; }
    public void setSixTapManualLast(boolean val) { this.sixTapManualLast = val; }
    public boolean isSixTapAutoLast() { return sixTapAutoLast; }
    public void setSixTapAutoLast(boolean val) { this.sixTapAutoLast = val; }
    public boolean isSixTapStatus() { return sixTapStatus; }
    public void setSixTapStatus(boolean val) { this.sixTapStatus = val; }
    public int getSixTapPlaciloId() { return sixTapPlaciloId; }
    public void setSixTapPlaciloId(int id) { this.sixTapPlaciloId = id; }
    public boolean isSixTapPrint() { return sixTapPrint; }
    public void setSixTapPrint(boolean val) { this.sixTapPrint = val; }
    public boolean isSixTapStorno() { return sixTapStorno; }
    public void setSixTapStorno(boolean val) { this.sixTapStorno = val; }
    public boolean isSixTapDebug() { return sixTapDebug; }
    public void setSixTapDebug(boolean val) { this.sixTapDebug = val; }
    public boolean isSixTapStornoZadnji() { return sixTapStornoZadnji; }
    public void setSixTapStornoZadnji(boolean val) { this.sixTapStornoZadnji = val; }
    public String getSixTapWpiVersion() { return sixTapWpiVersion; }
    public void setSixTapWpiVersion(String ver) { this.sixTapWpiVersion = ver; }
    public String getSixTapFormat() { return sixTapFormat; }
    public void setSixTapFormat(String fmt) { this.sixTapFormat = fmt; }
    public String getZadnjiWpiSessionId() { return zadnjiWpiSessionId; }
    public void setZadnjiWpiSessionId(String sessionId) { this.zadnjiWpiSessionId = sessionId; }
    public int getZadnjiSixRacunId() { return zadnjiSixRacunId; }
    public void setZadnjiSixRacunId(int id) { this.zadnjiSixRacunId = id; }
    public int getZadnjaSixPozicijaId() { return zadnjaSixPozicijaId; }
    public void setZadnjaSixPozicijaId(int id) { this.zadnjaSixPozicijaId = id; }
    public boolean isSixtapintransaction() { return sixtapintransaction; }
    public void setSixtapintransaction(boolean inTrans) { this.sixtapintransaction = inTrans; }
    public boolean isRecoverTapOn() { return recoverTapOn; }
    public boolean isTapOnRecoverIntent() { return tapOnRecoverIntent; }
    public boolean isTapOnRecoverLogout() { return tapOnRecoverLogout; }
    public boolean isNapitninaPos() { return napitninaPos; }
    public String getpPrinterBtOptiPos() { return pPrinterBtOptiPos; }
    public boolean isForceTabletScreen() { return forceTabletScreen; }
    public String getBrisiPlacilaZaAndroid() { return brisiPlacilaZaAndroid; }
    public boolean isNapitninaRos() { return napitninaRos; }
    public int getKorekcijaGumbMize() { return korekcijaGumbMize; }

    public int getActiveRacunId() { return activeRacunId; }
    public void setActiveRacunId(int activeRacunId) { this.activeRacunId = activeRacunId; }

    private final java.util.concurrent.ConcurrentHashMap<Integer, BigDecimal> paidRacuniMap = new java.util.concurrent.ConcurrentHashMap<>();

    public synchronized SeznamPlacanoMode getSeznamPlacanoMode(String serverUrl) {
        String norm = normalizeServerUrlKey(serverUrl);
        if (!norm.equals(seznamPlacanoServerUrl)) {
            seznamPlacanoServerUrl = norm;
            seznamPlacanoMode = SeznamPlacanoMode.UNKNOWN;
        }
        return seznamPlacanoMode;
    }

    public synchronized void updateSeznamPlacanoMode(String serverUrl, SeznamPlacanoMode mode) {
        seznamPlacanoServerUrl = normalizeServerUrlKey(serverUrl);
        seznamPlacanoMode = mode != null ? mode : SeznamPlacanoMode.UNKNOWN;
    }

    public synchronized void resetSeznamPlacanoMode() {
        seznamPlacanoMode = SeznamPlacanoMode.UNKNOWN;
    }

    private static String normalizeServerUrlKey(String serverUrl) {
        return serverUrl != null ? serverUrl.trim().toLowerCase(Locale.ROOT) : "";
    }

    public void setRacunPlacano(int racunId, BigDecimal placano) {
        if (racunId > 0) {
            if (placano != null && placano.compareTo(BigDecimal.ZERO) != 0) {
                paidRacuniMap.put(racunId, placano);
            } else {
                paidRacuniMap.remove(racunId);
            }
            synchronized (this) {
                for (RacunSeznamItem item : cachedOpenAccounts) {
                    if (item != null && item.getRacunId() == racunId) {
                        item.setPlacano(placano != null ? placano : BigDecimal.ZERO);
                    }
                }
            }
        }
    }

    public BigDecimal getRacunPlacano(int racunId) {
        if (racunId <= 0) return BigDecimal.ZERO;
        BigDecimal val = paidRacuniMap.get(racunId);
        return val != null ? val : BigDecimal.ZERO;
    }

    public boolean isRacunPlacan(int racunId, BigDecimal znesek) {
        if (racunId <= 0) return false;
        BigDecimal p = paidRacuniMap.get(racunId);
        if (p != null && p.compareTo(BigDecimal.ZERO) != 0) {
            if (znesek != null && znesek.compareTo(BigDecimal.ZERO) > 0) {
                return p.compareTo(znesek) >= 0;
            } else if (znesek != null && znesek.compareTo(BigDecimal.ZERO) < 0) {
                return p.compareTo(znesek) <= 0;
            }
            return p.compareTo(BigDecimal.ZERO) > 0;
        }
        return false;
    }

    public void removeRacunPlacano(int racunId) {
        if (racunId > 0) {
            paidRacuniMap.remove(racunId);
            synchronized (this) {
                for (RacunSeznamItem item : cachedOpenAccounts) {
                    if (item != null && item.getRacunId() == racunId) {
                        item.setPlacano(BigDecimal.ZERO);
                    }
                }
            }
        }
    }

    /**
     * Enotno razreševanje efektivnega zneska PLACANO za element seznama:
     * - SUPPORTED način (placanoPresentInSoap == true): uporabi vrednost iz SOAP odgovora.
     * - LEGACY način (stari Web Service brez polja PLACANO v RacunSeznamTp): uporabi sedanji
     *   kaskadni algoritem (DELNI_ZNESEK -> paidRacuniMap -> currentRacun + RACPLACI != 99).
     */
    public BigDecimal resolveEffectivePlacano(RacunSeznamItem acc) {
        if (acc == null) return BigDecimal.ZERO;
        if (acc.isPlacanoPresentInSoap()) {
            return acc.getPlacano() != null ? acc.getPlacano() : BigDecimal.ZERO;
        }
        if (acc.getPlacano() != null && acc.getPlacano().compareTo(BigDecimal.ZERO) != 0) {
            return acc.getPlacano();
        }
        BigDecimal cached = getRacunPlacano(acc.getRacunId());
        if (cached != null && cached.compareTo(BigDecimal.ZERO) != 0) {
            return cached;
        }
        RacunTp cur = this.currentRacun;
        if (cur != null && cur.getRacunId() > 0 && cur.getRacunId() == acc.getRacunId()) {
            if (cur.getPlacano() != null && cur.getPlacano().compareTo(BigDecimal.ZERO) != 0) {
                return cur.getPlacano();
            }
            if (cur.getRacPlaci() != null) {
                BigDecimal sumPl = BigDecimal.ZERO;
                for (PlaciloTp pl : cur.getRacPlaci()) {
                    if (pl != null && !pl.isRowDeleted() && pl.getPlaciloId() > 0 && pl.getPlaciloId() != 99) {
                        if (pl.getDelniZnesek() != null && pl.getDelniZnesek().compareTo(BigDecimal.ZERO) != 0) {
                            sumPl = sumPl.add(pl.getDelniZnesek());
                        } else if (pl.getZnesek() != null && pl.getZnesek().compareTo(BigDecimal.ZERO) != 0) {
                            sumPl = sumPl.add(pl.getZnesek());
                        }
                    }
                }
                if (sumPl.compareTo(BigDecimal.ZERO) != 0) {
                    return sumPl;
                }
            }
        }
        return BigDecimal.ZERO;
    }

    public boolean hasEffectivePayment(RacunSeznamItem acc) {
        if (acc == null) return false;
        if (Boolean.TRUE.equals(acc.getIsLocked())) return true;
        BigDecimal eff = resolveEffectivePlacano(acc);
        if (eff.compareTo(BigDecimal.ZERO) != 0) return true;
        if (!acc.isPlacanoPresentInSoap()) {
            RacunTp cur = this.currentRacun;
            if (cur != null && cur.getRacunId() > 0 && cur.getRacunId() == acc.getRacunId() && cur.getRacPlaci() != null) {
                for (PlaciloTp pl : cur.getRacPlaci()) {
                    if (pl != null && !pl.isRowDeleted() && pl.getPlaciloId() > 0 && pl.getPlaciloId() != 99) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    public boolean isEffectivelyPlacan(RacunSeznamItem acc) {
        if (acc == null) return false;
        BigDecimal eff = resolveEffectivePlacano(acc);
        BigDecimal zn = acc.getZnesek();
        if (eff.compareTo(BigDecimal.ZERO) != 0) {
            if (zn != null && zn.compareTo(BigDecimal.ZERO) > 0) {
                return eff.compareTo(zn) >= 0;
            } else if (zn != null && zn.compareTo(BigDecimal.ZERO) < 0) {
                return eff.compareTo(zn) <= 0;
            }
            return eff.compareTo(BigDecimal.ZERO) > 0;
        }
        return Boolean.TRUE.equals(acc.getIsLocked()) && !acc.isPlacanoPresentInSoap();
    }

    public boolean isEffectivelyDelnoPlacan(RacunSeznamItem acc) {
        return hasEffectivePayment(acc) && !isEffectivelyPlacan(acc);
    }

    public RacunTp getCurrentRacun() { return currentRacun; }
    public void setCurrentRacun(RacunTp currentRacun) {
        this.currentRacun = currentRacun;
        if (currentRacun != null && currentRacun.getRacunId() > 0) {
            if (currentRacun.getStatus() >= 2 || currentRacun.isRowDeleted()) {
                removeRacunPlacano(currentRacun.getRacunId());
                synchronized (this) {
                    for (int i = cachedOpenAccounts.size() - 1; i >= 0; i--) {
                        RacunSeznamItem item = cachedOpenAccounts.get(i);
                        if (item != null && item.getRacunId() == currentRacun.getRacunId()) {
                            cachedOpenAccounts.remove(i);
                        }
                    }
                }
            } else {
                if (currentRacun.getPlacano() != null && currentRacun.getPlacano().compareTo(BigDecimal.ZERO) != 0) {
                    setRacunPlacano(currentRacun.getRacunId(), currentRacun.getPlacano());
                } else {
                    removeRacunPlacano(currentRacun.getRacunId());
                }
                synchronized (this) {
                    RacunSeznamItem found = null;
                    for (RacunSeznamItem item : cachedOpenAccounts) {
                        if (item != null && item.getRacunId() == currentRacun.getRacunId()) {
                            found = item;
                            break;
                        }
                    }
                    if (found == null && currentRacun.getStatus() == 1) {
                        found = new RacunSeznamItem();
                        found.setRacunId(currentRacun.getRacunId());
                        cachedOpenAccounts.add(found);
                    }
                    if (found != null) {
                        found.setStatus(currentRacun.getStatus());
                        found.setMarker(currentRacun.getMarker());
                        found.setKasiral(currentRacun.getKasiral());
                        found.setZnesek(currentRacun.getZnesek());
                        found.setPlacano(currentRacun.getPlacano());
                        found.setPlacanoPresentInSoap(true);
                        found.setStornoRacunId(currentRacun.getStornoRacunId());
                        found.setStornoOriginal(currentRacun.getStornoOriginal());
                        if (currentRacun.getDatum() != null && !currentRacun.getDatum().isEmpty()) {
                            found.setDatum(currentRacun.getDatum());
                        }
                        if (currentRacun.getUra() != null && !currentRacun.getUra().isEmpty()) {
                            found.setUra(currentRacun.getUra());
                        }
                    }
                }
            }
        }
    }

    public String getMobIniValue(String key) {
        if (key == null) return null;
        return mobIniValues.get(key.toUpperCase());
    }

    // Cache za CenikVrVr (sestavine paketov)
    public List<CenikVrVrTp> getCachedCenikVrVr() {
        return new ArrayList<>(cachedCenikVrVr);
    }

    public void setCachedCenikVrVr(List<CenikVrVrTp> items) {
        cachedCenikVrVr.clear();
        if (items != null) {
            cachedCenikVrVr.addAll(items);
        }
    }

    public boolean hasCachedCenikVrVr() {
        return !cachedCenikVrVr.isEmpty();
    }

    public List<CenikVrVrTp> findCenikVrVrByPaketNivo4Id(int paketNivo4Id) {
        List<CenikVrVrTp> res = new ArrayList<>();
        for (CenikVrVrTp item : cachedCenikVrVr) {
            if (item.getCenikvrnivo4Id() == paketNivo4Id) {
                res.add(item);
            }
        }
        return res;
    }

    // Cache za Dodatke (opombe naročila)
    public List<DodatekTp> getCachedDodatki() {
        return new ArrayList<>(cachedDodatki);
    }

    public void setCachedDodatki(List<DodatekTp> items) {
        cachedDodatki.clear();
        if (items != null) {
            cachedDodatki.addAll(items);
        }
    }

    public boolean hasCachedDodatki() {
        return !cachedDodatki.isEmpty();
    }

    public String findDodatekTextById(int dodatekId) {
        if (dodatekId <= 0) return "";
        for (DodatekTp d : cachedDodatki) {
            if (d != null && d.getDodatekId() == dodatekId && d.getDodatekText() != null) {
                return d.getDodatekText().trim();
            }
        }
        return "";
    }

    // Cache za CENIKVRCENE (DNCENIK)
    public synchronized void setCachedCenikVrCene(java.util.Map<String, BigDecimal> map) {
        cachedCenikVrCene.clear();
        if (map != null) {
            cachedCenikVrCene.putAll(map);
        }
    }

    public synchronized java.util.Map<String, BigDecimal> getCachedCenikVrCene() {
        return new java.util.HashMap<>(cachedCenikVrCene);
    }

    public synchronized BigDecimal findDnCena(String dnId, int nivo4Id) {
        if (!dnCenik || dnId == null || dnId.trim().isEmpty() || "0".equals(dnId.trim()) || nivo4Id <= 0) {
            return null;
        }
        return cachedCenikVrCene.get(dnId.trim() + "_" + nivo4Id);
    }

    /**
     * Formula CenaPolnjenje (skladno z Delphi):
     * Ko je ep != 1 in polnjenje != 0:
     * - CenaPolnjenje = 'D' -> osnovnaCena / polnjenje
     * - CenaPolnjenje != 'D' -> deli s polnjenje samo, če (ep != polnjenje) && (em == 1)
     */
    public BigDecimal izracunajCenoPolnjenje(BigDecimal osnovnaCena, double ep, double polnjenje, int em) {
        if (osnovnaCena == null) return BigDecimal.ZERO;
        if (Math.abs(ep - 1.0) > 1e-6 && polnjenje > 0) {
            if ("D".equalsIgnoreCase(cenaPolnjenje)) {
                return osnovnaCena.divide(BigDecimal.valueOf(polnjenje), 4, java.math.RoundingMode.HALF_UP);
            } else if (Math.abs(ep - polnjenje) > 1e-6 && em == 1) {
                return osnovnaCena.divide(BigDecimal.valueOf(polnjenje), 4, java.math.RoundingMode.HALF_UP);
            }
        }
        return osnovnaCena;
    }

    /**
     * Določi _NeNarocaj po pravilih iz Delphi:
     * _NeNarocaj = true samo če velja (PrintamNarocila && !PrintBlokInNarocilo) ali PrintamNarocilaNikamor
     * ali je izklopljen kanal NePrintamNarT1..4 glede na tblCenik.IZPIS_NAROCILA.
     */
    public boolean izracunajNeNarocaj(int izpisNarocila) {
        if (printamNarocilaNikamor) return true;
        if (printamNarocila && !printBlokInNarocilo) return true;
        if (izpisNarocila == 1 && nePrintamNarT1) return true;
        if (izpisNarocila == 2 && nePrintamNarT2) return true;
        if (izpisNarocila == 3 && nePrintamNarT3) return true;
        if (izpisNarocila == 4 && nePrintamNarT4) return true;
        return false;
    }

    /**
     * Razporedi popust 99 na vse aktivne postavke racuna po formuli iz Delphi PopustNaRacun.
     * Podpira % popust, proporcionalni € popust (Popust99Proporcialno) in neto izračun davka.
     */
    public BigDecimal popustNaRacun(RacunTp racun, BigDecimal procent, BigDecimal znesek) {
        if (racun == null || racun.getRacPozic() == null) return BigDecimal.ZERO;
        BigDecimal skupniPopust = BigDecimal.ZERO;

        List<PozicijaTp> aktivne = new ArrayList<>();
        BigDecimal skupajBruto = BigDecimal.ZERO;
        for (PozicijaTp p : racun.getRacPozic()) {
            if (p != null && !p.isRowDeleted()) {
                aktivne.add(p);
                BigDecimal pKol = BigDecimal.valueOf(p.getKolicina());
                BigDecimal pEp = (p.getEnotaProdajeId() != null && p.getEnotaProdajeId().compareTo(BigDecimal.ZERO) > 0) ? p.getEnotaProdajeId() : BigDecimal.ONE;
                BigDecimal polna = p.getCena().multiply(pKol).multiply(pEp).setScale(2, java.math.RoundingMode.HALF_UP);
                skupajBruto = skupajBruto.add(polna);
            }
        }
        if (aktivne.isEmpty()) return BigDecimal.ZERO;

        BigDecimal preostaliZnesekPopusta = (znesek != null && znesek.compareTo(BigDecimal.ZERO) > 0) ? znesek : BigDecimal.ZERO;

        for (int i = 0; i < aktivne.size(); i++) {
            PozicijaTp p = aktivne.get(i);
            BigDecimal pKol = BigDecimal.valueOf(p.getKolicina());
            BigDecimal pEp = (p.getEnotaProdajeId() != null && p.getEnotaProdajeId().compareTo(BigDecimal.ZERO) > 0) ? p.getEnotaProdajeId() : BigDecimal.ONE;
            BigDecimal polnaVrednost = p.getCena().multiply(pKol).multiply(pEp).setScale(2, java.math.RoundingMode.HALF_UP);

            BigDecimal postojeciPopust = p.getZnesekPopust() != null ? p.getZnesekPopust() : BigDecimal.ZERO;
            BigDecimal vrsticaPopust = BigDecimal.ZERO;
            BigDecimal noviZnesekPopust = postojeciPopust;
            if (procent != null && procent.compareTo(BigDecimal.ZERO) > 0) {
                if (popust99Proporcialno) {
                    // Delphi PopustNaRacun (POPUST99PROPORCIALNO=D): osnova = ZNESEK - ZNESEK_POPUST
                    BigDecimal osnova = polnaVrednost.subtract(postojeciPopust);
                    if (osnova.compareTo(BigDecimal.ZERO) < 0) osnova = BigDecimal.ZERO;
                    vrsticaPopust = osnova.multiply(procent).divide(BigDecimal.valueOf(100), 2, java.math.RoundingMode.HALF_UP);
                    noviZnesekPopust = postojeciPopust.add(vrsticaPopust);
                    if (polnaVrednost.compareTo(BigDecimal.ZERO) > 0) {
                        BigDecimal pomProcent = vrsticaPopust.multiply(BigDecimal.valueOf(100)).divide(polnaVrednost, 2, java.math.RoundingMode.HALF_UP);
                        p.setCenaNabavna(p.getCenaNabavna() != null ? p.getCenaNabavna().add(pomProcent) : pomProcent);
                    }
                } else {
                    vrsticaPopust = polnaVrednost.multiply(procent).divide(BigDecimal.valueOf(100), 2, java.math.RoundingMode.HALF_UP);
                    noviZnesekPopust = postojeciPopust.add(vrsticaPopust);
                    p.setCenaNabavna(p.getCenaNabavna() != null ? p.getCenaNabavna().add(procent) : procent);
                }
            } else if (znesek != null && znesek.compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal lojObst = p.getZnesekLojalnost() != null ? p.getZnesekLojalnost().abs() : BigDecimal.ZERO;
                BigDecimal razpolozljivo = polnaVrednost.subtract(postojeciPopust).subtract(lojObst);
                if (razpolozljivo.compareTo(BigDecimal.ZERO) < 0) {
                    razpolozljivo = BigDecimal.ZERO;
                }
                if (i == aktivne.size() - 1) {
                    vrsticaPopust = preostaliZnesekPopusta;
                } else if (skupajBruto.compareTo(BigDecimal.ZERO) > 0) {
                    vrsticaPopust = znesek.multiply(polnaVrednost).divide(skupajBruto, 2, java.math.RoundingMode.HALF_UP);
                    if (vrsticaPopust.compareTo(preostaliZnesekPopusta) > 0) {
                        vrsticaPopust = preostaliZnesekPopusta;
                    }
                }
                if (vrsticaPopust.compareTo(razpolozljivo) > 0) {
                    vrsticaPopust = razpolozljivo;
                }
                preostaliZnesekPopusta = preostaliZnesekPopusta.subtract(vrsticaPopust);
                noviZnesekPopust = postojeciPopust.add(vrsticaPopust);
                if (polnaVrednost.compareTo(BigDecimal.ZERO) > 0 && noviZnesekPopust.compareTo(BigDecimal.ZERO) > 0) {
                    BigDecimal eqProc = noviZnesekPopust.multiply(BigDecimal.valueOf(100)).divide(polnaVrednost, 2, java.math.RoundingMode.HALF_UP);
                    p.setCenaNabavna(eqProc);
                }
            }

            p.setZnesekPopust(noviZnesekPopust);
            // ZNESEK ostane polnaVrednost (kolicina * ep * cena), popust pa je zabelezen v ZNESEK_POPUST in CENA_NABAVNA.
            p.setZnesek(polnaVrednost);

            // Neto izračun davka (od bruto - popust - lojalnost)
            BigDecimal loj = p.getZnesekLojalnost() != null ? p.getZnesekLojalnost().abs() : BigDecimal.ZERO;
            BigDecimal neto = polnaVrednost.subtract(noviZnesekPopust).subtract(loj);
            if (p.getStopnjaDavka() > 0 && neto.compareTo(BigDecimal.ZERO) > 0) {
                double davekProc = p.getStopnjaDavka();
                BigDecimal zd = neto.multiply(BigDecimal.valueOf(davekProc)).divide(BigDecimal.valueOf(100.0 + davekProc), 4, java.math.RoundingMode.HALF_UP);
                p.setZnesekDavka(zd);
            } else if (neto.compareTo(BigDecimal.ZERO) <= 0) {
                p.setZnesekDavka(BigDecimal.ZERO);
            }

            skupniPopust = skupniPopust.add(vrsticaPopust);
        }

        // Če je pri zneskovnem popustu na zadnji postavki ostal preostanek (ker je bila zadnja postavka manjša),
        // ga razporedi nazaj po predhodnih aktivnih postavkah z razpoložljivo osnovo.
        if (preostaliZnesekPopusta.compareTo(BigDecimal.ZERO) > 0) {
            for (int i = aktivne.size() - 1; i >= 0 && preostaliZnesekPopusta.compareTo(BigDecimal.ZERO) > 0; i--) {
                PozicijaTp p = aktivne.get(i);
                BigDecimal polna = p.getZnesek() != null ? p.getZnesek() : BigDecimal.ZERO;
                BigDecimal obstPop = p.getZnesekPopust() != null ? p.getZnesekPopust() : BigDecimal.ZERO;
                BigDecimal loj = p.getZnesekLojalnost() != null ? p.getZnesekLojalnost().abs() : BigDecimal.ZERO;
                BigDecimal prosto = polna.subtract(obstPop).subtract(loj);
                if (prosto.compareTo(BigDecimal.ZERO) > 0) {
                    BigDecimal dodaj = preostaliZnesekPopusta.compareTo(prosto) <= 0 ? preostaliZnesekPopusta : prosto;
                    BigDecimal novPop = obstPop.add(dodaj);
                    p.setZnesekPopust(novPop);
                    if (polna.compareTo(BigDecimal.ZERO) > 0) {
                        p.setCenaNabavna(novPop.multiply(BigDecimal.valueOf(100)).divide(polna, 2, java.math.RoundingMode.HALF_UP));
                    }
                    BigDecimal neto = polna.subtract(novPop).subtract(loj);
                    if (p.getStopnjaDavka() > 0 && neto.compareTo(BigDecimal.ZERO) > 0) {
                        double dp = p.getStopnjaDavka();
                        p.setZnesekDavka(neto.multiply(BigDecimal.valueOf(dp)).divide(BigDecimal.valueOf(100.0 + dp), 4, java.math.RoundingMode.HALF_UP));
                    } else if (neto.compareTo(BigDecimal.ZERO) <= 0) {
                        p.setZnesekDavka(BigDecimal.ZERO);
                    }
                    preostaliZnesekPopusta = preostaliZnesekPopusta.subtract(dodaj);
                    skupniPopust = skupniPopust.add(dodaj);
                }
            }
        }

        racun.posodobiZnesekIzNarocila();
        racun.preracunajVsote();
        return skupniPopust.setScale(2, java.math.RoundingMode.HALF_UP);
    }

    /**
     * Enotna kanonična metoda za dodajanje Popusta 99 na račun (ročni Popust 99 v Plačilih in Naročilih,
     * akcijski popust kupon TIP_AKCIJE = 3, plačilna metoda 26 = popust kupon, rabat partnerja in CRM popust).
     *
     * Na enem mestu izvede:
     * 1. Pripravo __OriginalObject pred spremembo.
     * 2. Razporeditev popusta (% ali €) na postavke RACPOZIC (popustNaRacun) in izračun RACGLAVA.ZNESEK.
     * 3. Kreiranje zapisa PlaciloTp z PLACILO_ID = 99, ZNESEK = dejanski popust (RACPLACI.ZNESEK > 0),
     *    DELNI_ZNESEK = 0, STATUS = odstotek (2 decimalki) ter izbirnimi AKCIJA_ID, KUPON_ID in BON_ID.
     * 4. Normalizacijo glave računa in zastavice _NeNarocaj na že oddanih postavkah.
     *
     * @return Ustvarjeni PlaciloTp (PLACILO_ID = 99) ali null, če je izračunani popust <= 0.
     */
    public PlaciloTp dodajPopust99NaRacun(RacunTp racun,
                                          BigDecimal procent,
                                          BigDecimal znesek,
                                          Integer akcijaId,
                                          String kuponId,
                                          String bonId,
                                          int fallbackFPosId) {
        if (racun == null || racun.getRacPozic() == null || racun.getRacPozic().isEmpty()) {
            return null;
        }
        if (racun.getOriginalObject() == null) {
            racun.setOriginalObject(racun.deepCopy());
        }

        BigDecimal origNetoPredPopustom = racun.izracunajSumoNarocila();
        BigDecimal origPopust99Znesek = popust99NaRacunuZnesek(racun);
        BigDecimal placanoRac = racun.getPlacano() != null ? racun.getPlacano() : BigDecimal.ZERO;

        BigDecimal totalPopust = popustNaRacun(racun, procent, znesek);
        if (totalPopust == null || totalPopust.compareTo(BigDecimal.ZERO) <= 0) {
            return null;
        }
        totalPopust = totalPopust.setScale(2, java.math.RoundingMode.HALF_UP);

        BigDecimal statusProcent;
        if (procent != null && procent.compareTo(BigDecimal.ZERO) > 0) {
            statusProcent = procent.setScale(2, java.math.RoundingMode.HALF_UP);
        } else {
            BigDecimal osnova = popust99Proporcialno
                    ? origNetoPredPopustom.subtract(placanoRac)
                    : origNetoPredPopustom.add(origPopust99Znesek).subtract(placanoRac);
            if (osnova.compareTo(BigDecimal.ZERO) <= 0) {
                osnova = origNetoPredPopustom;
            }
            statusProcent = osnova.compareTo(BigDecimal.ZERO) > 0
                    ? totalPopust.multiply(BigDecimal.valueOf(100)).divide(osnova, 2, java.math.RoundingMode.HALF_UP)
                    : BigDecimal.ZERO;
            if (statusProcent.compareTo(BigDecimal.valueOf(100)) > 0) {
                statusProcent = BigDecimal.valueOf(100).setScale(2, java.math.RoundingMode.HALF_UP);
            }
        }

        if (racun.getRacPlaci() == null) {
            racun.setRacPlaci(new ArrayList<>());
        }
        int nextPozId = -1;
        for (PlaciloTp p : racun.getRacPlaci()) {
            if (p != null && p.getPozicijaId() <= nextPozId) {
                nextPozId = p.getPozicijaId() - 1;
            }
        }

        PlaciloTp pl99 = new PlaciloTp(racun.getRacunId(), 99, totalPopust);
        pl99.setPlaciloId(99);
        pl99.setZnesek(totalPopust);
        pl99.setDelniZnesek(BigDecimal.ZERO); // popusti.md & Delphi: pri PLACILO_ID=99 je DELNI_ZNESEK=0, popust je v ZNESEK
        pl99.setStatus(statusProcent);
        pl99.setPozicijaId(nextPozId);
        pl99.setVerzijaZapisa(0);
        pl99.setRowDeleted(false);
        pl99.setOriginalObject(null);
        if (akcijaId != null && akcijaId > 0) {
            pl99.setAkcijaId(akcijaId);
        }
        if (kuponId != null && !kuponId.trim().isEmpty()) {
            pl99.setKuponId(kuponId.trim());
        }
        if (bonId != null && !bonId.trim().isEmpty()) {
            pl99.setBonId(bonId.trim());
        }

        int tocId = (racun.getTocilnicaId() != null && racun.getTocilnicaId() > 0)
                ? racun.getTocilnicaId()
                : (this.tocilnicaId != null && this.tocilnicaId > 0 ? this.tocilnicaId : 0);
        pl99.setTocilnicaId(tocId);

        if (racun.getRacunId() > 0) {
            for (PozicijaTp p : racun.getRacPozic()) {
                if (p != null) p.setNeNarocaj(true);
            }
        }
        if (racun.getStatus() <= 0) {
            racun.setStatus(1);
        }
        int resolvedFPosId = fallbackFPosId > 0
                ? fallbackFPosId
                : (racun.getfPosId() != null && racun.getfPosId() > 0
                    ? racun.getfPosId()
                    : (this.fPosId != null && this.fPosId > 0 ? this.fPosId : 0));
        racun.setfPosId(resolvedFPosId);
        int resolvedProstorId = (racun.getfPoslovniProstorId() != null && racun.getfPoslovniProstorId() > 0)
                ? racun.getfPoslovniProstorId()
                : (this.fPoslovniProstorId != null && this.fPoslovniProstorId > 0 ? this.fPoslovniProstorId : 0);
        racun.setfPoslovniProstorId(resolvedProstorId);
        if (tocId > 0) {
            racun.setTocilnicaId(tocId);
        }
        if (racun.getKasiral() == null || racun.getKasiral() <= 0) {
            racun.setKasiral(getTekocaOsebaId());
        }
        if (racun.getTipRacuna() == null || racun.getTipRacuna() <= 0) {
            racun.setTipRacuna(1);
        }
        if (racun.getStPogrinjkov() == null || racun.getStPogrinjkov() <= 0) {
            racun.setStPogrinjkov(1);
        }
        if (racun.getStKopij() == null) {
            racun.setStKopij(0);
        }

        racun.getRacPlaci().add(pl99);
        racun.posodobiZnesekIzNarocila();
        racun.preracunajVsote();
        return pl99;
    }

    /**
     * Delphi Popust99NaRacunuZnesek: vsota ZNESEK_POPUST na aktivnih postavkah računa.
     */
    public BigDecimal popust99NaRacunuZnesek(RacunTp racun) {
        BigDecimal sum = BigDecimal.ZERO;
        if (racun == null || racun.getRacPozic() == null) return sum;
        for (PozicijaTp p : racun.getRacPozic()) {
            if (p != null && !p.isRowDeleted() && p.getZnesekPopust() != null) {
                sum = sum.add(p.getZnesekPopust().abs());
            }
        }
        return sum;
    }

    /**
     * Enotni izračun skupnega popusta računa (za prikaz v UI in izpis na računu):
     * Sešteje ZNESEK_POPUST in ZNESEK_LOJALNOST na aktivnih postavkah RACPOZIC (skladno z Delphi PrintAll.pas).
     * Zapise PLACILO_ID = 99 v RACPLACI uporabi zgolj kot fallback, če na postavkah ZNESEK_POPUST ni bil podan
     * (nikoli ne prišteva p99 dvojno k že razporejenemu ZNESEK_POPUST na postavkah!).
     */
    public BigDecimal izracunajSkupniPopustRacuna(RacunTp racun) {
        if (racun == null) return BigDecimal.ZERO;
        BigDecimal pozicPopust = BigDecimal.ZERO;
        BigDecimal pozicLojalnost = BigDecimal.ZERO;
        if (racun.getRacPozic() != null) {
            for (PozicijaTp p : racun.getRacPozic()) {
                if (p != null && !p.isRowDeleted()) {
                    if (p.getZnesekPopust() != null) {
                        pozicPopust = pozicPopust.add(p.getZnesekPopust().abs());
                    }
                    if (p.getZnesekLojalnost() != null) {
                        pozicLojalnost = pozicLojalnost.add(p.getZnesekLojalnost().abs());
                    }
                }
            }
        }
        if (pozicPopust.compareTo(BigDecimal.ZERO) == 0 && racun.getRacPlaci() != null) {
            BigDecimal pl99Sum = BigDecimal.ZERO;
            for (PlaciloTp pl : racun.getRacPlaci()) {
                if (pl != null && !pl.isRowDeleted() && pl.getPlaciloId() == 99) {
                    BigDecimal p99 = (pl.getZnesek() != null && pl.getZnesek().compareTo(BigDecimal.ZERO) != 0)
                            ? pl.getZnesek().abs()
                            : (pl.getDelniZnesek() != null ? pl.getDelniZnesek().abs() : BigDecimal.ZERO);
                    pl99Sum = pl99Sum.add(p99);
                }
            }
            pozicPopust = pl99Sum;
        }
        return pozicPopust.add(pozicLojalnost);
    }

    /**
     * Enotno preverjanje, ali je na računu že prisoten pozicijski popust ali Popust 99.
     */
    public boolean imaPopustNaRacunu(RacunTp racun) {
        if (racun == null) return false;
        if (racun.getRacPozic() != null) {
            for (PozicijaTp p : racun.getRacPozic()) {
                if (p != null && !p.isRowDeleted()
                        && p.getZnesekPopust() != null
                        && p.getZnesekPopust().compareTo(BigDecimal.ZERO) > 0) {
                    return true;
                }
            }
        }
        if (racun.getRacPlaci() != null) {
            for (PlaciloTp pl : racun.getRacPlaci()) {
                if (pl != null && !pl.isRowDeleted() && pl.getPlaciloId() == 99) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Enotno preverjanje, ali je način plačila fiskalen (NACPLAC.FISKALNO == 1).
     */
    public boolean isPlaciloFiskalno(int plId) {
        if (plId == 99) return false;
        NacPlacTp np = getPlaciloById(plId);
        if (np != null && np.getFiskalno() != null) {
            return np.getFiskalno() == 1;
        }
        return plId == 1 || plId == 2 || plId == 3 || plId == 399;
    }

    /**
     * Preveri, ali račun vsebuje vsaj eno aktivno fiskalno plačilo (brez Popusta 99).
     */
    public boolean imaFiskalnoPlaciloNaRacunu(RacunTp racun) {
        if (racun == null || racun.getRacPlaci() == null) return false;
        for (PlaciloTp p : racun.getRacPlaci()) {
            if (p != null && !p.isRowDeleted() && p.getPlaciloId() != 99 && isPlaciloFiskalno(p.getPlaciloId())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Enotni izračun začetnega datuma (OD_DATUM) za getRacuniSeznam.
     */
    public String calculateOdDatum(int dniNazaj) {
        java.util.Calendar cal = java.util.Calendar.getInstance();
        cal.add(java.util.Calendar.DAY_OF_MONTH, -Math.max(1, dniNazaj));
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd'T'00:00:00", Locale.getDefault());
        return sdf.format(cal.getTime());
    }

    /**
     * Izračuna začetni datum/uro za omejitev vidnosti izpisanih računov v minutah
     * (Delphi FormKasaMobile.pas:21794: IncMinute(Now, -IzpisaniVidniDo) za natakarje brez SVidiVseRacune).
     */
    public String calculateOdDatumMinut(int minutNazaj) {
        java.util.Calendar cal = java.util.Calendar.getInstance();
        cal.add(java.util.Calendar.MINUTE, -Math.max(1, minutNazaj));
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.getDefault());
        return sdf.format(cal.getTime());
    }

    /**
     * Enotna uskladitev vrnjenega računa s strežnika (setRacun / getRacun / akcijaSetLojalnost)
     * z lokalnim stanjem pred klicem:
     * - ohrani RACPOZIC / RACPLACI / PLACANO / FISKALIZACIJA, če jih strežnik ni vrnil,
     * - pri zapisih PLACILO_ID = 99 ohrani/rekonstruira RACPLACI.ZNESEK, AKCIJA_ID, KUPON_ID, BON_ID in STATUS,
     *   da kasnejši setRacun ob plačilu nikoli ne pošlje praznega ZNESEK v bazo,
     * - dopolni nazive artiklov iz predpomnilnika cenika in preračuna RACGLAVA.ZNESEK ter PLACANO,
     * - po želji osveži enonivojski __OriginalObject posnetek.
     */
    public RacunTp uskladiVrnjenRacun(RacunTp returned, RacunTp previous, boolean refreshOriginalSnapshots) {
        if (returned == null) return previous;

        if ((returned.getRacPozic() == null || returned.getRacPozic().isEmpty())
                && previous != null && previous.getRacPozic() != null && !previous.getRacPozic().isEmpty()) {
            returned.setRacPozic(previous.getRacPozic());
        }
        if (returned.getRacPlaci() == null) {
            returned.setRacPlaci(new ArrayList<>());
        }
        if (returned.getRacPlaci().isEmpty()
                && previous != null && previous.getRacPlaci() != null && !previous.getRacPlaci().isEmpty()) {
            // Če je imel previous aktivna plačila/popuste, strežnik pa je vrnil prazen seznam (npr. status-only), ohrani
            boolean prevHadActive = false;
            for (PlaciloTp p : previous.getRacPlaci()) {
                if (p != null && !p.isRowDeleted()) {
                    prevHadActive = true;
                    break;
                }
            }
            if (prevHadActive) {
                returned.setRacPlaci(previous.getRacPlaci());
            }
        }

        // Uskladitev zapisov PLACILO_ID = 99 (Popust 99 / Popust kupon TIP 3 / Metoda 26):
        // zagotovi, da RACPLACI.ZNESEK ni nikoli 0 ali izgubljen v lokalnem modelu in __OriginalObject.
        List<PlaciloTp> prev99List = new ArrayList<>();
        if (previous != null && previous.getRacPlaci() != null) {
            for (PlaciloTp pp : previous.getRacPlaci()) {
                if (pp != null && !pp.isRowDeleted() && pp.getPlaciloId() == 99) {
                    prev99List.add(pp);
                }
            }
        }
        List<PlaciloTp> ret99List = new ArrayList<>();
        for (PlaciloTp rp : returned.getRacPlaci()) {
            if (rp != null && !rp.isRowDeleted() && rp.getPlaciloId() == 99) {
                ret99List.add(rp);
            }
        }
        for (int idx = 0; idx < ret99List.size(); idx++) {
            PlaciloTp rp = ret99List.get(idx);
            rp.setDelniZnesek(BigDecimal.ZERO);
            PlaciloTp match = null;
            for (PlaciloTp pp : prev99List) {
                if (rp.getPozicijaId() > 0 && pp.getPozicijaId() == rp.getPozicijaId()) {
                    match = pp;
                    break;
                }
                if (!rp.getKuponId().isEmpty() && rp.getKuponId().equalsIgnoreCase(pp.getKuponId())) {
                    match = pp;
                    break;
                }
            }
            if (match == null && idx < prev99List.size()) {
                match = prev99List.get(idx);
            }
            if (match != null) {
                if ((rp.getZnesek() == null || rp.getZnesek().compareTo(BigDecimal.ZERO) == 0)
                        && match.getZnesek() != null && match.getZnesek().compareTo(BigDecimal.ZERO) != 0) {
                    rp.setZnesek(match.getZnesek());
                }
                if ((rp.getStatus() == null || rp.getStatus().compareTo(BigDecimal.ZERO) == 0)
                        && match.getStatus() != null && match.getStatus().compareTo(BigDecimal.ZERO) != 0) {
                    rp.setStatus(match.getStatus());
                }
                if ((rp.getAkcijaId() == null || rp.getAkcijaId() == 0)
                        && match.getAkcijaId() != null && match.getAkcijaId() > 0) {
                    rp.setAkcijaId(match.getAkcijaId());
                }
                if (rp.getKuponId().isEmpty() && !match.getKuponId().isEmpty()) {
                    rp.setKuponId(match.getKuponId());
                }
                if (rp.getBonId().isEmpty() && !match.getBonId().isEmpty()) {
                    rp.setBonId(match.getBonId());
                }
            }
            if ((rp.getZnesek() == null || rp.getZnesek().compareTo(BigDecimal.ZERO) == 0) && ret99List.size() == 1) {
                BigDecimal sumPozPop = popust99NaRacunuZnesek(returned);
                if (sumPozPop.compareTo(BigDecimal.ZERO) > 0) {
                    rp.setZnesek(sumPozPop.setScale(2, java.math.RoundingMode.HALF_UP));
                }
            }
        }

        if (returned.getRacPlaci().isEmpty()
                && (returned.getPlacano() == null || returned.getPlacano().compareTo(BigDecimal.ZERO) == 0)
                && previous != null && previous.getPlacano() != null && previous.getPlacano().compareTo(BigDecimal.ZERO) > 0) {
            returned.setPlacano(previous.getPlacano());
        }
        if (returned.getFiskalizacija() == null && previous != null && previous.getFiskalizacija() != null) {
            returned.setFiskalizacija(previous.getFiskalizacija());
        }

        if (returned.getRacPozic() != null && !returned.getRacPozic().isEmpty()) {
            for (PozicijaTp p : returned.getRacPozic()) {
                if (p != null && (p.getNaziv() == null || p.getNaziv().trim().isEmpty())
                        && p.getNivo4Id() != null && p.getNivo4Id() > 0) {
                    String lookupName = findNazivByNivo4Id(p.getNivo4Id());
                    if (lookupName != null && !lookupName.trim().isEmpty()) {
                        p.setNaziv(lookupName.trim());
                    }
                }
            }
            returned.posodobiZnesekIzNarocila();
        } else if ((returned.getZnesek() == null || returned.getZnesek().compareTo(BigDecimal.ZERO) == 0)
                && previous != null && previous.getZnesek() != null && previous.getZnesek().compareTo(BigDecimal.ZERO) != 0) {
            returned.setZnesek(previous.getZnesek());
        }

        returned.preracunajVsote();

        if (refreshOriginalSnapshots && returned.getRacunId() > 0) {
            if (returned.getRacPozic() != null) {
                for (PozicijaTp p : returned.getRacPozic()) {
                    if (p != null) {
                        PozicijaTp pSnap = p.deepCopy();
                        pSnap.setOriginalObject(null);
                        p.setOriginalObject(pSnap);
                    }
                }
            }
            if (returned.getRacPlaci() != null) {
                for (PlaciloTp pl : returned.getRacPlaci()) {
                    if (pl != null) {
                        PlaciloTp plSnap = pl.deepCopy();
                        plSnap.setOriginalObject(null);
                        pl.setOriginalObject(plSnap);
                    }
                }
            }
            RacunTp origSnap = returned.deepCopy();
            origSnap.setOriginalObject(null);
            returned.setOriginalObject(origSnap);
        }

        return returned;
    }

    /**
     * Razveljavi popust 99 na postavkah racuna (Delphi BrisiPopustNaRacun).
     */
    public void brisiPopustNaRacun(RacunTp racun, BigDecimal procent, BigDecimal znesek) {
        if (racun == null || racun.getRacPozic() == null) return;

        for (PozicijaTp p : racun.getRacPozic()) {
            if (p != null && !p.isRowDeleted()) {
                BigDecimal pKol = BigDecimal.valueOf(p.getKolicina());
                BigDecimal pEp = (p.getEnotaProdajeId() != null && p.getEnotaProdajeId().compareTo(BigDecimal.ZERO) > 0) ? p.getEnotaProdajeId() : BigDecimal.ONE;
                BigDecimal polnaVrednost = p.getCena().multiply(pKol).multiply(pEp).setScale(2, java.math.RoundingMode.HALF_UP);

                p.setZnesekPopust(BigDecimal.ZERO);
                p.setCenaNabavna(BigDecimal.ZERO);
                p.setZnesek(polnaVrednost);

                if (p.getStopnjaDavka() > 0 && polnaVrednost.compareTo(BigDecimal.ZERO) > 0) {
                    double davekProc = p.getStopnjaDavka();
                    BigDecimal zd = polnaVrednost.multiply(BigDecimal.valueOf(davekProc)).divide(BigDecimal.valueOf(100.0 + davekProc), 4, java.math.RoundingMode.HALF_UP);
                    p.setZnesekDavka(zd);
                }
            }
        }

        racun.posodobiZnesekIzNarocila();
        racun.preracunajVsote();
    }

    public synchronized List<OsebaTp> getCachedOsebje() {
        return new ArrayList<>(cachedOsebje);
    }

    public synchronized List<PrioritetaProjektaTp> getCachedPrioritete() {
        return new ArrayList<>(cachedPrioritete);
    }

    public synchronized List<TarifaTp> getCachedTarife() {
        return new ArrayList<>(cachedTarife);
    }

    public synchronized List<MizaTp> getCachedMize() {
        return new ArrayList<>(cachedMize);
    }

    public synchronized List<Integer> getCachedRajoni() {
        return new ArrayList<>(cachedRajoni);
    }

    public synchronized void setCachedSifranti(List<OsebaTp> osebe, List<PrioritetaProjektaTp> prioritete, List<TarifaTp> tarife, List<MizaTp> mize) {
        if (osebe != null) {
            this.cachedOsebje.clear();
            this.cachedOsebje.addAll(osebe);
            if (this.tekocaOseba != null && this.tekocaOsebaId > 0) {
                for (OsebaTp o : this.cachedOsebje) {
                    if (o != null && o.getOsebaId() == this.tekocaOsebaId) {
                        this.tekocaOseba = o;
                        break;
                    }
                }
            }
        }
        if (prioritete != null) {
            this.cachedPrioritete.clear();
            this.cachedPrioritete.addAll(prioritete);
        }
        if (tarife != null) {
            this.cachedTarife.clear();
            this.cachedTarife.addAll(tarife);
        }
        if (mize != null) {
            this.cachedMize.clear();
            this.cachedMize.addAll(mize);
            java.util.Set<Integer> unique = new java.util.TreeSet<>();
            for (MizaTp m : mize) {
                if (m.getRajon() != null && m.getRajon() > 0) unique.add(m.getRajon());
            }
            this.cachedRajoni.clear();
            this.cachedRajoni.addAll(unique);
        }
    }

    public synchronized OsebaTp getTekocaOseba() {
        return tekocaOseba;
    }

    public synchronized int getTekocaOsebaId() {
        return tekocaOsebaId;
    }

    public synchronized String getTekocaOsebaNaziv() {
        return tekocaOsebaNaziv != null ? tekocaOsebaNaziv : "";
    }

    public synchronized int getVlogaOsebe() {
        if (isDovoljeno(si.ros.RosKasa.models.PraviceConsts.SVidiVseRacune) || odpriVseRacune) {
            return Math.max(4, vlogaOsebe);
        }
        return Math.min(3, vlogaOsebe);
    }

    public synchronized int getMaxPopOseba() {
        return maxPopOseba;
    }

    public synchronized void setTekocaOseba(OsebaTp oseba) {
        this.tekocaOseba = oseba;
        if (oseba != null) {
            this.tekocaOsebaId = oseba.getOsebaId();
            this.tekocaOsebaNaziv = oseba.getNaziv();
            this.vlogaOsebe = oseba.getVlogaOsebe();
            this.maxPopOseba = (oseba.getPrioriteta() != null) ? oseba.getPrioriteta() : 0;
        } else {
            this.tekocaOsebaId = 0;
            this.tekocaOsebaNaziv = "";
            this.vlogaOsebe = 1;
            this.maxPopOseba = 0;
        }
    }

    public synchronized OsebaTp najdiOseboZaPin(String pin) {
        if (pin == null || pin.trim().isEmpty()) return null;
        String trimmed = pin.trim();
        for (OsebaTp o : cachedOsebje) {
            if (o.getPin() != null && trimmed.equals(o.getPin().trim())) {
                return o;
            }
        }
        return null;
    }

    public synchronized OsebaTp najdiOseboZaKartico(String cardCode) {
        if (cardCode == null || cardCode.trim().isEmpty()) return null;
        for (OsebaTp o : cachedOsebje) {
            if (o.ujemaSeKartica(cardCode)) {
                return o;
            }
        }
        return null;
    }

    public synchronized OsebaTp najdiOseboById(int osebaId) {
        if (osebaId <= 0) return null;
        for (OsebaTp o : cachedOsebje) {
            if (o.getOsebaId() == osebaId) {
                return o;
            }
        }
        return null;
    }

    public synchronized TarifaTp najdiTarifoZaId(int tarifaId) {
        for (TarifaTp t : cachedTarife) {
            if (t.getTarifaId() == tarifaId) {
                return t;
            }
        }
        return null;
    }

    public synchronized MizaTp najdiMizoZaNaziv(String naziv) {
        if (naziv == null || naziv.trim().isEmpty()) return null;
        String trimmed = naziv.trim();
        for (MizaTp m : cachedMize) {
            if (trimmed.equalsIgnoreCase(m.getNaziv())) {
                return m;
            }
        }
        return null;
    }

    private boolean isPravicaCaptionMatch(String p1, String p2) {
        if (p1 == null || p2 == null) return false;
        String s1 = p1.trim();
        String s2 = p2.trim();
        if (s1.equalsIgnoreCase(s2)) return true;
        String n1 = java.text.Normalizer.normalize(s1, java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(java.util.Locale.ROOT);
        String n2 = java.text.Normalizer.normalize(s2, java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(java.util.Locale.ROOT);
        return n1.equalsIgnoreCase(n2);
    }

    /**
     * Centralno preverjanje projektnih prioritet osebe (100-% usklajeno z Delphi TdmGisOrder.OsebiDovoljeno,
     * glej tudi docs/01_NAVODILA_INSTALACIJA.md, poglavji 5 in 6, ter PraviceConsts.java).
     *
     * PRAVILA PREVERJANJA PRIORITET IN PRIVILEGIJEV V ROSKASA:
     * 1. Brez XXL / ADMIN obvoda:
     *    Polje OSEBJE.PRIVILEGIJI ("XXL") ali ODDELEK ("ADMIN") NE zaobide tabele prioritet.
     *    Vsaka pravica (vključno z negativnimi omejitvami poz=24 in poz=28) se bere izključno iz
     *    PRIORITETE_PROJEKTOV (1-based POZICIJA_ID) -> OsebaTp.getPravice().charAt(pozicijaId - 1) == '1'.
     * 2. OSEBJE.PRIORITETA -> getMaxPopOseba() (0..100 %):
     *    Najvišji dovoljeni % ročnega popusta operaterja (Popust99Dialog v NarocilaFragment/PlacilaFragment
     *    in % popusta na postavki v RacpozicEditDialog). Vrednost 0 pomeni 0 % (ročni popust ni dovoljen).
     * 3. VlogaOsebe -> getVlogaOsebe():
     *    Nivo >= 4 se prizna le, če ima oseba dejansko pravico SVidiVseRacune (poz=4) ali VIDNIVSIRACUNI=D.
     * 4. Hierarhija branja MOBINI (loadFromMobileSetup + RosKasaSoapClient.getAppConfig):
     *    1) MOBINI0 = MOBILE_SETUP.MOBINI za MOBILE_SETUP_ID = 0 (<MOBINI0> oz. getAppConfig(0, token)),
     *    2) MOBINI  = MOBILE_SETUP.MOBINI za aktivni MOBILE_SETUP,
     *    3) MOBINI2 = MOBILE.MOBINI za konkretni MOBILE_ID (npr. mobile_id = 6).
     *    Prazne vrednosti ("vrednost": "") se preskočijo in nikoli ne prepišejo predhodnega nivoja.
     *
     * REFERENČNA MAPA AKTIVNIH PRIORITET (PRIORITETE_PROJEKTOV, PROJEKT_ID = 5):
     * - poz=1  SLahkoStorniraRacun              -> RacuniFragment (storno zaključenega računa STATUS=2/4)
     * - poz=2  SLahkoStorniraPozicijoRacuna     -> nadomeščena s poz=9 (neoddane pozicije POZICIJA_ID<=0 lahko briše vsak)
     * - poz=3  SLahkoBrisePozicijePlacil        -> PlacilaFragment (btnBrisanje plačil/popustov)
     * - poz=4  SVidiVseRacune                   -> MizeFragment, NarocilaFragment, RacuniFragment (vsi računi 1/2/4, brez IZPISANIVIDNIDO v min, vsi Obračunani)
     * - poz=5  SLahkoPonovnoIzpiseRacun         -> RacuniFragment (ponovni izpis kopije STATUS>=2 nad MAXIZPISOVRACUNA, lastni Obračunani)
     * - poz=6  SLahkoPozeneObracun              -> RacuniFragment.izvediObracun (+ OBRACUNANDROID=D na Androidu; OBRACUNDOVOLJEN privzeto true, izklopi le =N)
     * - poz=7  SLahkoPreklopiCenik              -> Globals.isLahkoPreklopiCenik, NarocilaFragment (btnPreklopiCenik Cena 1/2)
     * - poz=8  SIzvedeKompletenFinancniPregled  -> RacuniFragment.izvediPrintInkaso (celotni inkaso obrata, osebaId=0)
     * - poz=9  SStorniraPoslanoNarocilo         -> Globals.isStornoPoslanegaNarocilaDovoljen, NarocilaFragment, RacpozicEditDialog (briši / -1 / manjša kol.), RacuniFragment (+ OVERRIDESTORNOPOSLAN=D)
     * - poz=15 SIzvedeFinancniPregled           -> RacuniFragment.izvediPrintInkaso (lastni inkaso operaterja)
     * - poz=20 SLahkoDelaSKaso                  -> LoginFragment.potrdiPrijavoOsebe (obvezna pravica za PIN/NFC prijavo)
     * - poz=24 SpreprecimEditStornoPozicij      -> RacuniFragment / NarocilaFragment (omejitev: nov račun iz storna zaklenjen z UREJAMSTORNO=0)
     * - poz=28 SPreprecimOdpiranjeCenika        -> NarocilaFragment (omejitev: blokira preklop btnCenikTipke na prosti seznam cenika)
     * - poz=29 SUporabaCRMSistema               -> PlacilaFragment (btnCrm skupaj s CRMAKTIVEN=D)
     * - poz=30 SVidiVsaNarocila                 -> MizeFragment, RacuniFragment (vsa odprta naročila STATUS=1), NarocilaFragment (vnos cene pri -1/-2)
     * - Ostale pozicije (10..14, 16..19, 21..23, 25..27) so rezervirane za stacionarno blagajno / BackOffice / VKR.
     */
    public synchronized boolean osebiDovoljeno(int osebaId, String pravicaCaption) {
        if (pravicaCaption == null || pravicaCaption.trim().isEmpty()) return false;
        OsebaTp oseba = null;
        for (OsebaTp o : cachedOsebje) {
            if (o != null && o.getOsebaId() == osebaId) {
                oseba = o;
                break;
            }
        }
        if (oseba == null && tekocaOseba != null && tekocaOseba.getOsebaId() == osebaId) {
            oseba = tekocaOseba;
        }
        if (oseba == null) return false;

        // Strogo preverjanje v PRIORITETE_PROJEKTOV + OsebaTp.Pravice (100-% enako kot Delphi TdmGisOrder.OsebiDovoljeno, brez XXL obvoda)
        int pozicijaId = -1;
        for (PrioritetaProjektaTp p : cachedPrioritete) {
            if (p != null && p.getCaption() != null && isPravicaCaptionMatch(pravicaCaption, p.getCaption())) {
                pozicijaId = p.getPozicijaId();
                break;
            }
        }
        if (pozicijaId <= 0) return false;

        // V Delphi: if pomString[pomPozicija_ID] = '1' (1-based indeks)
        // V Javi: pravice.charAt(pozicijaId - 1) == '1'
        int idx = pozicijaId - 1;
        String pravice = oseba.getPravice();
        if (pravice != null && idx >= 0 && idx < pravice.length()) {
            return pravice.charAt(idx) == '1';
        }
        return false;
    }

    public synchronized boolean isDovoljeno(String pravicaCaption) {
        return osebiDovoljeno(this.tekocaOsebaId, pravicaCaption);
    }

    /**
     * Delphi FormKasaMobile.pas:4686-4691:
     *   if dmGisOrder.OsebiDovoljeno(TekocaOseba, SStorniraPoslanoNarocilo) then
     *     NiStornoIzpisanegaNarocila := false
     *   else
     *     NiStornoIzpisanegaNarocila := true;
     *   if OVERRIDESTORNOPOSLANONAROCILO then
     *     NiStornoIzpisanegaNarocila := false;
     *
     * NISTORNONAROCILA=D v MOBINI torej NE sme blokirati osebe, ki IMA pravico SStorniraPoslanoNarocilo!
     */
    public synchronized boolean isStornoPoslanegaNarocilaDovoljen() {
        if (overrideStornoPoslanoNarocilo) {
            return true;
        }
        return isDovoljeno(si.ros.RosKasa.models.PraviceConsts.SStorniraPoslanoNarocilo);
    }

    /**
     * Določi KUPEC_ID za POS kartično plačilo (SixTap / PayTen) po Delphi pravilih:
     * 1. Če katerikoli izmed podatkov o kartici/slipu vsebuje "DINERS" in je KREDKARTICA_KUPECID_DINERS > 0 -> KREDKARTICA_KUPECID_DINERS
     * 2. Sicer če je KREDKARTICA_KUPECID > 0 -> KREDKARTICA_KUPECID
     * 3. Sicer fallback na NACPLAC.KUPEC_ID
     */
    public int resolvePosKupecId(int placiloId, String... cardHints) {
        if (kredKarticaKupecIdDiners > 0 && cardHints != null) {
            for (String hint : cardHints) {
                if (hint != null && hint.toUpperCase(java.util.Locale.ROOT).contains("DINERS")) {
                    return kredKarticaKupecIdDiners;
                }
            }
        }
        if (kredKarticaKupecId > 0) {
            return kredKarticaKupecId;
        }
        NacPlacTp np = getPlaciloById(placiloId);
        if (np != null && np.getKupecId() != null && np.getKupecId() > 0) {
            return np.getKupecId().intValue();
        }
        return 0;
    }

    public synchronized boolean hasCachedStornoRazlogi() {
        return !cachedStornoRazlogi.isEmpty();
    }

    public synchronized List<StornoRazlogTp> getCachedStornoRazlogi() {
        if (cachedStornoRazlogi.isEmpty()) {
            return getDefaultStornoRazlogi();
        }
        return new ArrayList<>(cachedStornoRazlogi);
    }

    public synchronized void setCachedStornoRazlogi(List<StornoRazlogTp> razlogi) {
        cachedStornoRazlogi.clear();
        if (razlogi != null) {
            cachedStornoRazlogi.addAll(razlogi);
        }
    }

    public static List<StornoRazlogTp> getDefaultStornoRazlogi() {
        List<StornoRazlogTp> list = new ArrayList<>();
        list.add(new StornoRazlogTp(1, "NAPAKA VNOSA"));
        list.add(new StornoRazlogTp(2, "GOST JE ODŠEL"));
        list.add(new StornoRazlogTp(3, "GOST JE ZAVRNIL RAČUN"));
        list.add(new StornoRazlogTp(4, "NAPAČNO PLAČILNO SREDSTVO"));
        list.add(new StornoRazlogTp(5, "NAPAKA PRI IZDAJI RAČUNA - PLAČILO"));
        list.add(new StornoRazlogTp(6, "STORNO HOTEL KREDIT"));
        list.add(new StornoRazlogTp(7, "NAPAKA PRI IZDAJI RAČUNA - ARTIKEL"));
        list.add(new StornoRazlogTp(10, "LOKALNO"));
        return list;
    }

    public synchronized boolean hasCachedLojalnostna() {
        return !cachedLojalnostna.isEmpty();
    }

    public synchronized List<LojalnostnaTp> getCachedLojalnostna() {
        return new ArrayList<>(cachedLojalnostna);
    }

    public synchronized void setCachedLojalnostna(List<LojalnostnaTp> list) {
        cachedLojalnostna.clear();
        if (list != null) {
            cachedLojalnostna.addAll(list);
        }
    }
}
