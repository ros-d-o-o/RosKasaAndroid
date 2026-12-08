package si.ros.RosKasa.soap;

import org.junit.Test;
import org.ksoap2.SoapEnvelope;
import org.ksoap2.serialization.SoapObject;
import org.ksoap2.serialization.SoapSerializationEnvelope;
import org.kxml2.io.KXmlSerializer;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;

import si.ros.RosKasa.models.PozicijaTp;
import si.ros.RosKasa.models.RacunSeznamItem;
import si.ros.RosKasa.models.RacunTp;

import static org.junit.Assert.*;

public class SetRacunEmptyArraysAndSortTest {

    @Test
    public void testEmptyDeletedRacunSerializesNonNullEmptyArraysInSoapXml() throws Exception {
        RacunTp orig = new RacunTp(62190, "Miza 9");
        orig.setStatus(1);
        orig.setVerzijaZapisa(2);
        orig.setZnesek(BigDecimal.ZERO);
        orig.setPlacano(BigDecimal.ZERO);
        orig.setRowDeleted(false);

        RacunTp racun = orig.deepCopy();
        racun.setOriginalObject(orig);
        racun.setRowDeleted(true);

        SoapObject request = new SoapObject(RosKasaSoapClient.NAMESPACE, "setRacun");
        request.addProperty("racun", RosKasaSoapClient.buildSoapRacunTp(racun, 0));
        request.addProperty("mobileId", 6);
        request.addProperty("token", "test-token");

        SoapSerializationEnvelope envelope = RosKasaSoapClient.createEnvelope(request);

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        KXmlSerializer serializer = new KXmlSerializer();
        serializer.setOutput(baos, "UTF-8");
        envelope.write(serializer);
        serializer.flush();

        String xml = new String(baos.toByteArray(), StandardCharsets.UTF_8);

        // Preveri, da sta RACPLACI in RACPOZIC prisotna v XML kot tipizirana prazna ArrayOf* objekta brez xsi:nil="true"
        // (kar .NET ASMX XmlSerializer deserializira v "RACPLACI": [] in "RACPOZIC": [] — enako kot Win kasa!)
        assertTrue("XML mora vsebovati inicializiran RACPLACI ArrayOfPlaciloTp: " + xml,
                xml.contains("RACPLACI") && xml.contains("ArrayOfPlaciloTp"));
        assertTrue("XML mora vsebovati inicializiran RACPOZIC ArrayOfPozicijaTp: " + xml,
                xml.contains("RACPOZIC") && xml.contains("ArrayOfPozicijaTp"));
        assertTrue("XML mora vsebovati RowDeleted=true: " + xml,
                xml.contains("<RowDeleted") && xml.contains(">true</RowDeleted>"));
        assertFalse("RACPLACI ne sme imeti nil=true: " + xml,
                xml.contains("RACPLACI i:nil=\"true\"") || xml.contains("RACPLACI xsi:nil=\"true\""));
        assertFalse("RACPOZIC ne sme imeti nil=true: " + xml,
                xml.contains("RACPOZIC i:nil=\"true\"") || xml.contains("RACPOZIC xsi:nil=\"true\""));
    }

    @Test
    public void testAllItemsRowDeletedResetsZnesekToZero() {
        RacunTp racun = new RacunTp(62190, "Miza 9");
        racun.setZnesek(new BigDecimal("12.50"));

        PozicijaTp p1 = new PozicijaTp();
        p1.setPozicijaId(101);
        p1.setRacunId(62190);
        p1.setNivo4Id(315100008);
        p1.setNaziv("Kava");
        p1.setKolicina(1.0);
        p1.setCena(new BigDecimal("2.50"));
        p1.setStopnjaDavka(9.5);

        PozicijaTp p2 = new PozicijaTp();
        p2.setPozicijaId(102);
        p2.setRacunId(62190);
        p2.setNivo4Id(315100009);
        p2.setNaziv("Pica");
        p2.setKolicina(1.0);
        p2.setCena(new BigDecimal("10.00"));
        p2.setStopnjaDavka(9.5);
        racun.getRacPozic().add(p1);
        racun.getRacPozic().add(p2);

        p1.setRowDeleted(true);
        racun.posodobiZnesekIzNarocila();
        assertEquals(0, racun.getZnesek().compareTo(new BigDecimal("10.00")));

        p2.setRowDeleted(true);
        racun.posodobiZnesekIzNarocila();
        assertEquals("Ko so vse postavke RowDeleted=true, mora biti ZNESEK 0.00!",
                0, racun.getZnesek().compareTo(BigDecimal.ZERO));
    }

    @Test
    public void testParseRacunTpIgnoresNilOriginalObject() {
        SoapObject soap = new SoapObject(RosKasaSoapClient.NAMESPACE, "RacunTp");
        soap.addProperty("RACUN_ID", "62190");
        soap.addProperty("STATUS", "1");
        soap.addProperty("MARKER", "Miza 9");
        soap.addProperty("ZNESEK", "0.00");
        soap.addProperty("__OriginalObject", new SoapObject()); // simulira <__OriginalObject xsi:nil="true" />

        RacunTp parsed = RosKasaSoapClient.parseRacunTp(soap);
        assertNotNull(parsed);
        assertEquals(62190, parsed.getRacunId());
        assertNull("xsi:nil='true' na __OriginalObject mora ostati null!", parsed.getOriginalObject());
    }

    @Test
    public void testSortableTimestampCombinesDatumAndUra() {
        RacunSeznamItem item = new RacunSeznamItem();
        item.setRacunId(62190);
        item.setDatum("2026-12-08T00:00:00Z");
        item.setUra("1899-12-30T16:35:23Z");
        assertEquals("2026-12-08 16:35:23", item.getSortableTimestamp());
    }
}
