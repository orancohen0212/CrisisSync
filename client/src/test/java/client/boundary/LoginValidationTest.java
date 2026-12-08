package client.boundary;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pure-Java validation tests for {@link LoginUI} and {@link LogisticsUI} input rules
 * (no JavaFX toolkit initialization required).
 */
class LoginValidationTest {

    @Test
    void validIpAndPortPassValidation() {
        assertNull(LoginUI.validateConnectionInputs("10.0.0.5", "5555"));
        assertNull(LoginUI.validateConnectionInputs("  192.168.1.20  ", " 65535 "));
        assertNull(LoginUI.validateConnectionInputs("crisissync-server.local", "1"));
    }

    @Test
    void emptyOrBlankIpFailsValidation() {
        assertNotNull(LoginUI.validateConnectionInputs(null, "5555"));
        assertNotNull(LoginUI.validateConnectionInputs("", "5555"));
        assertNotNull(LoginUI.validateConnectionInputs("   ", "5555"));
    }

    @Test
    void invalidPortFailsValidation() {
        assertNotNull(LoginUI.validateConnectionInputs("10.0.0.5", null));
        assertNotNull(LoginUI.validateConnectionInputs("10.0.0.5", ""));
        assertNotNull(LoginUI.validateConnectionInputs("10.0.0.5", "abc"));
        assertNotNull(LoginUI.validateConnectionInputs("10.0.0.5", "0"));
        assertNotNull(LoginUI.validateConnectionInputs("10.0.0.5", "-5"));
        assertNotNull(LoginUI.validateConnectionInputs("10.0.0.5", "65536"));
    }

    @Test
    void stationIdValidationAcceptsOnlyPositiveIntegers() {
        assertNull(LogisticsUI.validateStationId("1"));
        assertNull(LogisticsUI.validateStationId(" 42 "));

        assertNotNull(LogisticsUI.validateStationId(null));
        assertNotNull(LogisticsUI.validateStationId(""));
        assertNotNull(LogisticsUI.validateStationId("0"));
        assertNotNull(LogisticsUI.validateStationId("-3"));
        assertNotNull(LogisticsUI.validateStationId("station2"));
    }
}
