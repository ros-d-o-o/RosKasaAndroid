package si.ros.RosKasa.payment;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import si.ros.RosKasa.Globals;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class PosKronologijaDebugTest {

    private final List<String> captured = new ArrayList<>();

    @Before
    public void setUp() {
        Globals g = Globals.getInstance();
        g.setLogirajAktivnost(true);
        g.mobIniRead("KRONOLOGIZKLOP=N\nDEBUGL1=N\nSIXTAP_DEBUG=N");
        captured.clear();
        g.setKronologijaObserver((finalOpis, osebaId, obratId) -> captured.add(finalOpis));
    }

    @After
    public void tearDown() {
        Globals g = Globals.getInstance();
        g.setKronologijaObserver(null);
        g.mobIniRead("KRONOLOGIZKLOP=N\nDEBUGL1=N\nSIXTAP_DEBUG=N");
    }

    @Test
    public void testNormalModeSuppressesPosDebugAndLogsKeyEvents() {
        Globals g = Globals.getInstance();
        assertFalse(g.isPaytenDebugEnabled());
        assertFalse(g.isSixTapDebugEnabled());

        g.vpisiKronologijo("PAYTEN SEND R:100 Poz:0 Op:purchase Z:12.50 (1250c)");
        g.vpisiKronologijoPaytenDebug("PAYTEN REQUEST JSON R:100 JSON:{\"request\":{}}");
        g.vpisiKronologijoSixTapDebug("SIXTAP REQUEST JSON R:100 WPI_REQUEST:{}");

        assertEquals(1, captured.size());
        assertTrue(captured.get(0).contains("PAYTEN SEND R:100"));
    }

    @Test
    public void testDebugL1EnablesBothPaytenAndSixTapVerboseLogs() {
        Globals g = Globals.getInstance();
        g.mobIniRead("DEBUGL1=D\nSIXTAP_DEBUG=N");

        assertTrue(g.isPaytenDebugEnabled());
        assertTrue(g.isSixTapDebugEnabled());

        g.vpisiKronologijoPaytenDebug("PAYTEN REQUEST JSON R:101");
        g.vpisiKronologijoSixTapDebug("SIXTAP REQUEST JSON R:101");

        assertEquals(2, captured.size());
        assertTrue(captured.get(0).contains("PAYTEN REQUEST JSON R:101"));
        assertTrue(captured.get(1).contains("SIXTAP REQUEST JSON R:101"));
    }

    @Test
    public void testSixTapDebugAloneEnablesOnlySixTapVerboseLogs() {
        Globals g = Globals.getInstance();
        g.mobIniRead("DEBUGL1=N\nSIXTAP_DEBUG=D");

        assertFalse(g.isPaytenDebugEnabled());
        assertTrue(g.isSixTapDebugEnabled());

        g.vpisiKronologijoPaytenDebug("PAYTEN REQUEST JSON R:102");
        g.vpisiKronologijoSixTapDebug("SIXTAP REQUEST JSON R:102");

        assertEquals(1, captured.size());
        assertTrue(captured.get(0).contains("SIXTAP REQUEST JSON R:102"));
    }

    @Test
    public void testKronologIzklopDisablesAllPosDebugLogs() {
        Globals g = Globals.getInstance();
        g.mobIniRead("KRONOLOGIZKLOP=D\nDEBUGL1=D\nSIXTAP_DEBUG=D");

        assertFalse(g.isPaytenDebugEnabled());
        assertFalse(g.isSixTapDebugEnabled());

        g.vpisiKronologijo("PAYTEN SEND R:103");
        g.vpisiKronologijoPaytenDebug("PAYTEN REQUEST JSON R:103");
        g.vpisiKronologijoSixTapDebug("SIXTAP REQUEST JSON R:103");

        assertTrue(captured.isEmpty());
    }
}
