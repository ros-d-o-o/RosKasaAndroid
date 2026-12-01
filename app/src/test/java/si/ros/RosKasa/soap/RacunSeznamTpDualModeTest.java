package si.ros.RosKasa.soap;

import org.junit.Before;
import org.junit.Test;
import org.ksoap2.serialization.SoapObject;

import java.math.BigDecimal;
import java.util.Arrays;

import si.ros.RosKasa.Globals;
import si.ros.RosKasa.models.PlaciloTp;
import si.ros.RosKasa.models.RacunSeznamItem;
import si.ros.RosKasa.models.RacunTp;

import static org.junit.Assert.*;

public class RacunSeznamTpDualModeTest {

    private static final String NEW_SERVER_URL = "https://new-ws.ros.si/Kasa.asmx";
    private static final String OLD_SERVER_URL = "https://legacy-ws.ros.si/Kasa.asmx";

    @Before
    public void setUp() {
        Globals g = Globals.getInstance();
        g.resetSeznamPlacanoMode();
        g.setCurrentRacun(null);
        g.removeRacunPlacano(101);
        g.removeRacunPlacano(102);
        g.removeRacunPlacano(103);
        g.removeRacunPlacano(104);
        g.removeRacunPlacano(105);
        g.removeRacunPlacano(201);
        g.removeRacunPlacano(202);
    }

    @Test
    public void testSupportedMode_UnpaidAndNilPlacano_T1() {
        Globals g = Globals.getInstance();

        // 1a. Eksplicitni 0.00
        SoapObject soapZero = new SoapObject(RosKasaSoapClient.NAMESPACE, "RacunSeznamTp");
        soapZero.addProperty("RACUN_ID", "101");
        soapZero.addProperty("STATUS", "1");
        soapZero.addProperty("MARKER", "Miza 1");
        soapZero.addProperty("ZNESEK", "15.00");
        soapZero.addProperty("PLACANO", "0.00");

        RacunSeznamItem itemZero = RosKasaSoapClient.parseRacunSeznamItem(soapZero, NEW_SERVER_URL);
        assertNotNull(itemZero);
        assertTrue(itemZero.isPlacanoPresentInSoap());
        assertEquals(Globals.SeznamPlacanoMode.SUPPORTED, g.getSeznamPlacanoMode(NEW_SERVER_URL));
        assertEquals(0, itemZero.getPlacano().compareTo(BigDecimal.ZERO));
        assertFalse(itemZero.hasAnyPayment());
        assertFalse(itemZero.isPlacan());
        assertFalse(itemZero.isDelnoPlacan());
        assertFalse(g.hasEffectivePayment(itemZero));
        assertFalse(g.isEffectivelyPlacan(itemZero));
        assertFalse(g.isEffectivelyDelnoPlacan(itemZero));

        // 1b. xsi:nil="true" (ksoap2 vrne prazen SoapObject "anyType{}")
        SoapObject soapNil = new SoapObject(RosKasaSoapClient.NAMESPACE, "RacunSeznamTp");
        soapNil.addProperty("RACUN_ID", "102");
        soapNil.addProperty("STATUS", "1");
        soapNil.addProperty("MARKER", "Miza 2");
        soapNil.addProperty("ZNESEK", "15.00");
        soapNil.addProperty("PLACANO", new SoapObject()); // simulira anyType{} za nillable="true"

        RacunSeznamItem itemNil = RosKasaSoapClient.parseRacunSeznamItem(soapNil, NEW_SERVER_URL);
        assertNotNull(itemNil);
        assertTrue("Tudi xsi:nil='true' pomeni, da je polje PLACANO prisotno v WSDL!", itemNil.isPlacanoPresentInSoap());
        assertEquals(0, itemNil.getPlacano().compareTo(BigDecimal.ZERO));
        assertFalse(g.isEffectivelyPlacan(itemNil));
        assertFalse(g.isEffectivelyDelnoPlacan(itemNil));
    }

    @Test
    public void testSupportedMode_PartialAndFullPayment_T2_T3() {
        Globals g = Globals.getInstance();

        // T2: Delno plačan odprt račun (ZNESEK = 15.00, PLACANO = 5.00)
        SoapObject soapPartial = new SoapObject(RosKasaSoapClient.NAMESPACE, "RacunSeznamTp");
        soapPartial.addProperty("RACUN_ID", "103");
        soapPartial.addProperty("STATUS", "1");
        soapPartial.addProperty("MARKER", "Miza 3");
        soapPartial.addProperty("ZNESEK", "15.00");
        soapPartial.addProperty("PLACANO", "5.00");

        RacunSeznamItem partial = RosKasaSoapClient.parseRacunSeznamItem(soapPartial, NEW_SERVER_URL);
        assertTrue(partial.isPlacanoPresentInSoap());
        assertTrue(partial.hasAnyPayment());
        assertFalse("Delno plačan račun NE sme biti označen kot v celoti plačan!", partial.isPlacan());
        assertTrue(partial.isDelnoPlacan());
        assertEquals(0, new BigDecimal("10.00").compareTo(partial.getPreostanekZaPlacilo()));
        assertTrue(g.hasEffectivePayment(partial));
        assertFalse(g.isEffectivelyPlacan(partial));
        assertTrue(g.isEffectivelyDelnoPlacan(partial));
        assertEquals(0, new BigDecimal("5.00").compareTo(g.getRacunPlacano(103)));

        // T3: V celoti plačan odprt račun (ZNESEK = 15.00, PLACANO = 15.00)
        SoapObject soapFull = new SoapObject(RosKasaSoapClient.NAMESPACE, "RacunSeznamTp");
        soapFull.addProperty("RACUN_ID", "104");
        soapFull.addProperty("STATUS", "1");
        soapFull.addProperty("MARKER", "Miza 4");
        soapFull.addProperty("ZNESEK", "15.00");
        soapFull.addProperty("PLACANO", "15.00");

        RacunSeznamItem full = RosKasaSoapClient.parseRacunSeznamItem(soapFull, NEW_SERVER_URL);
        assertTrue(full.isPlacan());
        assertFalse(full.isDelnoPlacan());
        assertTrue(g.isEffectivelyPlacan(full));
        assertFalse(g.isEffectivelyDelnoPlacan(full));
        assertEquals(0, BigDecimal.ZERO.compareTo(full.getPreostanekZaPlacilo()));
    }

    @Test
    public void testOpenNegativeStornoReceipt_T5() {
        Globals g = Globals.getInstance();

        SoapObject soapStorno = new SoapObject(RosKasaSoapClient.NAMESPACE, "RacunSeznamTp");
        soapStorno.addProperty("RACUN_ID", "105");
        soapStorno.addProperty("STATUS", "1");
        soapStorno.addProperty("STORNO_RACUN_ID", "99");
        soapStorno.addProperty("ZNESEK", "-15.00");
        soapStorno.addProperty("PLACANO", "-15.00");

        RacunSeznamItem storno = RosKasaSoapClient.parseRacunSeznamItem(soapStorno, NEW_SERVER_URL);
        assertTrue(storno.isPlacanoPresentInSoap());
        assertTrue(storno.hasAnyPayment());
        assertTrue("Odprt storno račun z ZNESEK=-15 in PLACANO=-15 mora biti prepoznan kot pokrit!", storno.isPlacan());
        assertFalse(storno.isDelnoPlacan());
        assertTrue(g.isEffectivelyPlacan(storno));
    }

    @Test
    public void testLegacyMode_PreservesCurrentAlgorithmAndPaidRacuniMap_T2_T4_T6_T7() {
        Globals g = Globals.getInstance();

        // Predhodno zabeleženo delno plačilo po sedanjem modelu (npr. getRacuniForMize ali setCurrentRacun)
        g.setRacunPlacano(201, new BigDecimal("6.00"));

        // Stari Web Service vrne RacunSeznamTp BREZ polja PLACANO
        SoapObject legacySoap = new SoapObject(RosKasaSoapClient.NAMESPACE, "RacunSeznamTp");
        legacySoap.addProperty("RACUN_ID", "201");
        legacySoap.addProperty("STATUS", "1");
        legacySoap.addProperty("MARKER", "Miza 7");
        legacySoap.addProperty("ZNESEK", "20.00");

        RacunSeznamItem legacyItem = RosKasaSoapClient.parseRacunSeznamItem(legacySoap, OLD_SERVER_URL);
        assertNotNull(legacyItem);
        assertFalse("Stari WS nima polja PLACANO!", legacyItem.isPlacanoPresentInSoap());
        assertEquals(Globals.SeznamPlacanoMode.LEGACY, g.getSeznamPlacanoMode(OLD_SERVER_URL));

        // Kritično: paidRacuniMap NE sme biti pobrisan in mora vrniti 6.00 po sedanjem algoritmu!
        assertEquals(0, new BigDecimal("6.00").compareTo(g.getRacunPlacano(201)));
        assertEquals(0, new BigDecimal("6.00").compareTo(g.resolveEffectivePlacano(legacyItem)));
        assertTrue(g.hasEffectivePayment(legacyItem));
        assertTrue(g.isEffectivelyDelnoPlacan(legacyItem));
        assertFalse(g.isEffectivelyPlacan(legacyItem));

        // Preverimo še kaskado iz currentRacun + RACPLACI (s popustom 99, ki se ne šteje v plačano - T4)
        RacunTp cur = new RacunTp();
        cur.setRacunId(202);
        cur.setStatus(1);
        cur.setZnesek(new BigDecimal("15.00")); // že znižan za popust 99 (5.00 €)

        PlaciloTp popust99 = new PlaciloTp();
        popust99.setPlaciloId(99);
        popust99.setZnesek(new BigDecimal("5.00"));
        popust99.setDelniZnesek(BigDecimal.ZERO);

        PlaciloTp gotovina = new PlaciloTp();
        gotovina.setPlaciloId(1);
        gotovina.setZnesek(new BigDecimal("15.00"));
        gotovina.setDelniZnesek(new BigDecimal("15.00"));

        cur.setRacPlaci(Arrays.asList(popust99, gotovina));
        cur.preracunajPlacano();
        g.setCurrentRacun(cur);

        SoapObject legacySoap2 = new SoapObject(RosKasaSoapClient.NAMESPACE, "RacunSeznamTp");
        legacySoap2.addProperty("RACUN_ID", "202");
        legacySoap2.addProperty("STATUS", "1");
        legacySoap2.addProperty("ZNESEK", "15.00");

        RacunSeznamItem legacyItem2 = RosKasaSoapClient.parseRacunSeznamItem(legacySoap2, OLD_SERVER_URL);
        assertFalse(legacyItem2.isPlacanoPresentInSoap());
        assertEquals(0, new BigDecimal("15.00").compareTo(g.resolveEffectivePlacano(legacyItem2)));
        assertTrue(g.isEffectivelyPlacan(legacyItem2));
        assertFalse(g.isEffectivelyDelnoPlacan(legacyItem2));

        // T7: Preklop na nov URL samodejno ponastavi način na UNKNOWN
        assertEquals(Globals.SeznamPlacanoMode.UNKNOWN, g.getSeznamPlacanoMode(NEW_SERVER_URL));
    }
}
