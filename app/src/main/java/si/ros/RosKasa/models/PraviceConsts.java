package si.ros.RosKasa.models;

/**
 * Šifrant vseh 30 projektnih prioritet v tabeli PRIORITETE_PROJEKTOV (PROJEKT_ID = 5, Kasa).
 * Preverjanje poteka izključno prek Globals.isDovoljeno(...) / Globals.osebiDovoljeno(...)
 * na podlagi POZICIJA_ID (1-based) in niza OsebaTp.getPravice() (brez XXL obvoda).
 * Podrobna dokumentacija vseh pozicij je v docs/01_NAVODILA_INSTALACIJA.md (poglavje 6) in v Globals.osebiDovoljeno.
 */
public class PraviceConsts {
    public static final String SLahkoDelaSKaso = "Lahko dela s kaso"; // poz=20: LoginFragment (obvezna za PIN/NFC prijavo)
    public static final String SLahkoStorniraRacun = "Lahko stornira račun"; // poz=1: RacuniFragment (storno STATUS=2/4)
    public static final String SLahkoStorniraPozicijoRacuna = "Lahko stornira pozicijo računa"; // poz=2: v Delphi/Android nadomeščena s poz=9
    public static final String SStorniraPoslanoNarocilo = "Stornira poslano naročilo"; // poz=9: Globals.isStornoPoslanegaNarocilaDovoljen (+ OVERRIDESTORNOPOSLAN)
    public static final String SLahkoBrisePozicijePlacil = "Lahko briše pozicije plačil"; // poz=3: PlacilaFragment (btnBrisanje)
    public static final String SVidiVseRacune = "Vidi vse račune"; // poz=4: MizeFragment, RacuniFragment (vsi STATUS=1/2/4, brez IZPISANIVIDNIDO, Obračunani, VlogaOsebe>=4)
    public static final String SVidiVsaNarocila = "Vidi Vsa Narocila"; // poz=30: MizeFragment, RacuniFragment (vsi odprti STATUS=1), NarocilaFragment (vnos cene -1/-2)
    public static final String SLahkoPonovnoIzpiseRacun = "Lahko ponovno izpiše račun"; // poz=5: RacuniFragment (kopija STATUS>=2 nad MAXIZPISOVRACUNA, lastni Obračunani)
    public static final String SvezanaKnjigaRacunov = "Vezana knjiga računov (VKR)"; // poz=25: VKR (ni v mobilnem UI)
    public static final String SLahkoPozeneObracun = "Lahko požene obračun"; // poz=6: RacuniFragment.izvediObracun (+ OBRACUNANDROID=D na Androidu)
    public static final String SpreprecimEditStornoPozicij = "Preprečim urejanje pozicij pri stornaciji računa"; // poz=24: RacuniFragment/NarocilaFragment (omejitev: UREJAMSTORNO=0)
    public static final String SLahkoPreklopiCenik = "Lahko preklopi cenik"; // poz=7: Globals.isLahkoPreklopiCenik / NarocilaFragment (btnPreklopiCenik)
    public static final String SIzvedeFinancniPregled = "Izvede finančni pregled"; // poz=15: RacuniFragment.izvediPrintInkaso (lastni inkaso)
    public static final String SIzvedeKompletenFinancniPregled = "Izvede kompleten finančni pregled"; // poz=8: RacuniFragment.izvediPrintInkaso (celotni inkaso osebaId=0)
    public static final String SImaVpogledVTrenutneZaloge = "Ima vpogled v trenutne zaloge"; // poz=10: stacionarna / BO
    public static final String SImaVpogledVKoncneZaloge = "Ima vpogled v končne zaloge"; // poz=11: stacionarna / BO
    public static final String SImaVpogledVKronologijo = "Ima vpogled v kronologijo"; // poz=12: stacionarna / BO
    public static final String SIzvedeKontrolniObracun = "Izvede kontrolni obračun"; // poz=13: stacionarna / BO
    public static final String SRezerviranoStornoRETA = "Rezervirano (storno RETA)"; // poz=14: rezervirano
    public static final String SRezerviranoTiskRETA = "Rezervirano (tisk RETA)"; // poz=17: rezervirano
    public static final String SIzpisRacunaPopust = "Izpis računa-popust"; // poz=18: stacionarna / BO (mobilno krmili MOBILE_SETUP.POPUSTIZPIS)
    public static final String SPonovnoIzpiseLepRacun = "Ponovno izpiše lep račun"; // poz=19: stacionarna / BO
    public static final String SUporabaCRMSistema = "Uporaba CRM sistema"; // poz=29: PlacilaFragment (btnCrm ob CRMAKTIVEN=D)
    public static final String SRocnaIzbiraKarticeDobroimetja = "Ročna izbira kartice dobroimetja/malice"; // poz=21: stacionarna / BO
    public static final String SDovoljenRocenVnosCMPKARTICE = "Dovoljen ročen vnos CMP KARTICE"; // poz=26: stacionarna / CMP
    public static final String SKnjigovodskiStornoMinusKolicina = "Knjigovodski storno (minus količina)"; // poz=16: stacionarna / BO
    public static final String SDovolimRocnoOdpiranjePredala = "Dovolim ročno odpiranje predala"; // poz=22: stacionarna / BO
    public static final String SLahkoPlacaRacunZZneskom0 = "Lahko plača račun z zneskom 0"; // poz=23: mobilno krmili MOBINI CENA0DOVOLJENA=D
    public static final String SDovoljenIzpisRacunaZaPretekloObdobje = "DOVOLJEN izpis računa za preteklo obdobje"; // poz=27: stacionarna / BO
    public static final String SPreprecimOdpiranjeCenika = "Preprečim odpiranje cenika"; // poz=28: NarocilaFragment (omejitev: blokira btnCenikTipke na seznam cenika)
}
