package si.ros.RosKasa.ui;

import org.junit.Test;

import si.ros.RosKasa.Globals;
import si.ros.RosKasa.soap.RosKasaSoapClient;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class ChangeServerUrlTest {

    @Test
    public void servicePasswordIsCaseInsensitiveAndTrimmed() {
        assertTrue(ChangeServerUrlDialog.isServicePasswordValid("ROS2024"));
        assertTrue(ChangeServerUrlDialog.isServicePasswordValid("ros2024"));
        assertTrue(ChangeServerUrlDialog.isServicePasswordValid("Ros2024"));
        assertTrue(ChangeServerUrlDialog.isServicePasswordValid("  rOs2024  "));

        assertFalse(ChangeServerUrlDialog.isServicePasswordValid(null));
        assertFalse(ChangeServerUrlDialog.isServicePasswordValid(""));
        assertFalse(ChangeServerUrlDialog.isServicePasswordValid("   "));
        assertFalse(ChangeServerUrlDialog.isServicePasswordValid("ROS2023"));
        assertFalse(ChangeServerUrlDialog.isServicePasswordValid("ROS 2024"));
        assertFalse(ChangeServerUrlDialog.isServicePasswordValid("1234"));
    }

    @Test
    public void verifyServerUrlRejectsEmptyOrInvalidWithoutMutatingGlobals() {
        String previousUrl = "https://original.example.invalid/ora/r16f/asmx/kasa.asmx";
        Globals.getInstance().setServerUrl(previousUrl);

        try {
            RosKasaSoapClient.verifyServerUrl("   ", "tok123", 6);
            fail("Expected exception for empty URL");
        } catch (Exception expected) {
            assertEquals(previousUrl, Globals.getInstance().getServerUrl());
        }

        try {
            RosKasaSoapClient.verifyServerUrl("http://127.0.0.1:1/r16f/asmx/kasa.asmx", "tok123", 6);
            fail("Expected exception for unreachable URL");
        } catch (Exception expected) {
            assertEquals(previousUrl, Globals.getInstance().getServerUrl());
        }
    }
}
