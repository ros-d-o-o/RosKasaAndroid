package si.ros.RosKasa.ui;

import org.junit.Test;

import si.ros.RosKasa.models.RacunTp;

import static org.junit.Assert.assertEquals;

public class RacuniAutoSelectTest {

    @Test
    public void testOpenCurrentRacunIsSelected() {
        RacunTp cur = new RacunTp(62501, "Miza 4");
        cur.setStatus(1);
        cur.setRowDeleted(false);

        assertEquals(62501, RacuniFragment.resolveAutoSelectRacunId(cur, 62501, 62501));
        assertEquals(62501, RacuniFragment.resolveAutoSelectRacunId(cur, 0, 0));
    }

    @Test
    public void testUnsavedNegativeCurrentRacunReturnsZero() {
        RacunTp cur = new RacunTp(-1, "Miza 4");
        cur.setStatus(1);

        assertEquals(0, RacuniFragment.resolveAutoSelectRacunId(cur, 62501, 62501));
    }

    @Test
    public void testPrintedCurrentRacunReturnsZero() {
        RacunTp cur = new RacunTp(62501, "Miza 4");
        cur.setStatus(2);

        assertEquals(0, RacuniFragment.resolveAutoSelectRacunId(cur, 62501, 62501));
    }

    @Test
    public void testDeletedCurrentRacunReturnsZero() {
        RacunTp cur = new RacunTp(62501, "Miza 4");
        cur.setStatus(1);
        cur.setRowDeleted(true);

        assertEquals(0, RacuniFragment.resolveAutoSelectRacunId(cur, 62501, 62501));
    }

    @Test
    public void testFallsBackToGlobalAndPrefsWhenCurrentRacunIsNull() {
        assertEquals(62502, RacuniFragment.resolveAutoSelectRacunId(null, 62502, 62500));
        assertEquals(62500, RacuniFragment.resolveAutoSelectRacunId(null, 0, 62500));
        assertEquals(0, RacuniFragment.resolveAutoSelectRacunId(null, 0, 0));
        assertEquals(0, RacuniFragment.resolveAutoSelectRacunId(null, -5, -1));
    }
}
