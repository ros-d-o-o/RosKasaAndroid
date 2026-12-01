package si.ros.RosKasa.soap;

import org.junit.Test;

import java.net.ConnectException;
import java.net.NoRouteToHostException;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.List;

import javax.net.ssl.SSLException;

import si.ros.RosKasa.Globals;

import static org.junit.Assert.*;

public class KronologijaOnNapakaTest {

    @Test
    public void testFormatServerExceptionVariants() {
        // 1. SocketTimeoutException brez sporočila (pogost primer pri Socket.read timeoutu v Androidu)
        SocketTimeoutException steNull = new SocketTimeoutException();
        String fmtTimeoutNull = RosKasaSoapClient.formatServerException(steNull);
        assertTrue(fmtTimeoutNull.contains("[TIMEOUT]"));
        assertTrue(fmtTimeoutNull.contains("SocketTimeoutException"));
        assertTrue(fmtTimeoutNull.contains("timeout"));

        // 2. SocketTimeoutException s sporočilom
        SocketTimeoutException steMsg = new SocketTimeoutException("failed to connect to /192.168.1.10 (port 80) after 15000ms");
        String fmtTimeoutMsg = RosKasaSoapClient.formatServerException(steMsg);
        assertTrue(fmtTimeoutMsg.startsWith("[TIMEOUT] SocketTimeoutException:"));

        // 3. UnknownHostException (DNS / ni povezave na internet)
        UnknownHostException uhe = new UnknownHostException("Unable to resolve host \"kasa.ros.si\"");
        String fmtDns = RosKasaSoapClient.formatServerException(uhe);
        assertTrue(fmtDns.startsWith("[DNS / NI POVEZAVE] UnknownHostException:"));

        // 4. ConnectException / NoRouteToHostException (strežnik ni dosegljiv)
        ConnectException ce = new ConnectException("Failed to connect to /10.0.0.5:8080");
        String fmtConn = RosKasaSoapClient.formatServerException(ce);
        assertTrue(fmtConn.startsWith("[STREZNIK NI DOSEGLJIV] ConnectException:"));

        NoRouteToHostException nrthe = new NoRouteToHostException("No route to host");
        assertTrue(RosKasaSoapClient.formatServerException(nrthe).startsWith("[STREZNIK NI DOSEGLJIV] NoRouteToHostException:"));

        // 5. Prekinjena povezava & SSL
        SocketException se = new SocketException("Connection reset");
        assertTrue(RosKasaSoapClient.formatServerException(se).contains("SocketException: Connection reset"));

        SSLException ssle = new SSLException("SSL handshake aborted");
        assertTrue(RosKasaSoapClient.formatServerException(ssle).startsWith("[SSL NAPAKA] SSLException:"));
    }

    @Test
    public void testOnNapakaPrefixAndDeduplication() {
        final List<String> capturedKronologija = new ArrayList<>();
        Globals testGlobals = Globals.getInstance();
        testGlobals.setMobileId(7);
        testGlobals.setServerUrl("");
        testGlobals.setToken("");
        testGlobals.setKronologijaObserver((finalOpis, osebaId, obratId) -> capturedKronologija.add(finalOpis));

        try {
            // 1. Neposredni klic vpisiOnNapakaKronologija
            SocketTimeoutException timeoutEx = new SocketTimeoutException("Read timed out");
            testGlobals.vpisiOnNapakaKronologija("SOAP setRacun R:555", timeoutEx);
            assertEquals(1, capturedKronologija.size());
            String logged = capturedKronologija.get(0);
            assertTrue("Mora vsebovati MAID:7 OnNapaka", logged.startsWith("MAID:7 OnNapaka SOAP setRacun R:555:"));
            assertTrue("Mora vsebovati OnNapaka", logged.contains("OnNapaka"));
            assertTrue("Mora vsebovati [TIMEOUT]", logged.contains("[TIMEOUT]"));
            assertTrue("Mora imeti časovni žig RosKasa/", logged.contains(" RosKasa/"));

            // 2. Deduplikacija: če je ista izjema že označena kot zabeležena v RosKasaSoapClient,
            // naknadni UI catch blok (vpisiNapakoKronologija) ne podvoji zapisa
            RosKasaSoapClient.markExceptionAsLogged(timeoutEx);
            assertTrue(RosKasaSoapClient.isServerExceptionLogged(timeoutEx));
            testGlobals.vpisiNapakoKronologija("Narocila hitro placilo", timeoutEx);
            assertEquals("Zapis se ne sme podvojiti!", 1, capturedKronologija.size());

            // 3. Nezabeležena omrežna izjema v vpisiNapakoKronologija se samodejno nadgradi v OnNapaka
            ConnectException connEx = new ConnectException("Connection refused");
            testGlobals.vpisiNapakoKronologija("Mize getRacuniForMize", connEx);
            assertEquals(2, capturedKronologija.size());
            assertTrue(capturedKronologija.get(1).contains("OnNapaka Mize getRacuniForMize: [STREZNIK NI DOSEGLJIV] ConnectException: Connection refused"));

            // 4. Lokalna Bluetooth napaka ostane navadna "Napaka" (brez OnNapaka), da ne kvari statistike povezave do strežnika
            java.io.IOException btEx = new java.io.IOException("bt socket closed, read return: -1");
            testGlobals.vpisiNapakoKronologija("Bluetooth povezava", btEx);
            assertEquals(3, capturedKronologija.size());
            assertFalse(capturedKronologija.get(2).contains("OnNapaka"));
            assertTrue(capturedKronologija.get(2).contains("Napaka Bluetooth povezava:"));
        } finally {
            testGlobals.setKronologijaObserver(null);
        }
    }
}
