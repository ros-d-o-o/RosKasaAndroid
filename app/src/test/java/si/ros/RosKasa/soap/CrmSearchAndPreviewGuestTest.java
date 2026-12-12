package si.ros.RosKasa.soap;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.ksoap2.SoapEnvelope;
import org.ksoap2.serialization.SoapObject;
import org.ksoap2.serialization.SoapSerializationEnvelope;
import org.kxml2.io.KXmlSerializer;

import java.io.StringWriter;
import java.math.BigDecimal;
import java.util.Collections;

import si.ros.RosKasa.Globals;
import si.ros.RosKasa.models.PlaciloTp;
import si.ros.RosKasa.models.PozicijaTp;
import si.ros.RosKasa.models.RacunTp;
import si.ros.RosKasa.print.PrintDataWS;
import si.ros.RosKasa.print.RacunPrintBuilder;

public class CrmSearchAndPreviewGuestTest {

    private static String serialize(SoapObject request) throws Exception {
        SoapSerializationEnvelope envelope = new SoapSerializationEnvelope(SoapEnvelope.VER11);
        envelope.dotNet = true;
        envelope.setOutputSoapObject(request);
        StringWriter sw = new StringWriter();
        KXmlSerializer serializer = new KXmlSerializer();
        serializer.setOutput(sw);
        envelope.write(serializer);
        serializer.flush();
        return sw.toString();
    }

    @Test
    public void searchGost_usesSearchParameterNotIsci() throws Exception {
        SoapObject req = RosKasaSoapClient.buildSearchGostRequest("  novak  ", "tok-123");
        String xml = serialize(req);

        assertTrue("SOAP zahteva mora vsebovati <search>novak</search>, dejansko: " + xml,
                xml.contains("search") && xml.contains(">novak<"));
        assertFalse("SOAP zahteva ne sme vsebovati napačnega parametra <isci>, dejansko: " + xml,
                xml.contains("<isci") || xml.contains(":isci"));
        assertTrue("SOAP zahteva mora vsebovati token", xml.contains("tok-123"));
    }

    @Test
    public void buildCaseInsensitiveSearchVariants_coversTitleUpperLowerAndSlovenianChars() {
        java.util.List<String> variants = RosKasaSoapClient.buildCaseInsensitiveSearchVariants("  černe-kolar janez ");
        assertTrue("Mora vsebovati original (trimmed)", variants.contains("černe-kolar janez"));
        assertTrue("Mora vsebovati Title Case s šumniki", variants.contains("Černe-Kolar Janez"));
        assertTrue("Mora vsebovati VELIKE ČRKE s šumniki", variants.contains("ČERNE-KOLAR JANEZ"));
        // Deduplikacija: brez podvojitev
        assertTrue("Ne sme vsebovati podvojenih različic",
                variants.size() == new java.util.HashSet<>(variants).size());
    }

    @Test
    public void receiptPreview_withHotelKreditPrintData_showsGuestRoomInfo() {
        RacunTp racun = new RacunTp();
        racun.setRacunId(70001);
        racun.setStatus(2);
        racun.setZnesek(new BigDecimal("12.50"));

        PozicijaTp poz = new PozicijaTp();
        poz.setNivo4Id(101);
        poz.setNaziv("Kava z mlekom");
        poz.setKolicina(1.0);
        poz.setCena(new BigDecimal("12.50"));
        poz.setZnesek(new BigDecimal("12.50"));
        racun.setRacPozic(Collections.singletonList(poz));

        PlaciloTp pl = new PlaciloTp();
        pl.setPlaciloId(5);
        pl.setDelniZnesek(new BigDecimal("12.50"));
        pl.setGostPrijavaId(4567);
        racun.setRacPlaci(Collections.singletonList(pl));

        PrintDataWS printData = new PrintDataWS();
        printData.initData();
        printData.setPrijavaId(4567);
        printData.setPrijavaImeGosta("HK 204/Novak Janez/Hotel Park");

        RacunPrintBuilder.ReceiptResult res =
                RacunPrintBuilder.buildReceipt(racun, Globals.getInstance(), 1, printData);

        String preview = res.getTextPreview();
        assertTrue("Predogled računa mora vsebovati podatke o gostu iz sobe, dejansko:\n" + preview,
                preview.contains("HK 204/Novak Janez/Hotel Park"));
    }
}
