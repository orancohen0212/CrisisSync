package client.boundary;

import client.control.EquipmentRowViewData;
import common.enums.EquipmentStatus;
import common.enums.EquipmentType;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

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

    @Test
    void mergeMonotonicRowsPreventsStaleVersionRollback() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 13, 12, 0);
        EquipmentRowViewData current101 = new EquipmentRowViewData(
                101, EquipmentType.AMBULANCE, EquipmentStatus.RESERVED, 420, now, 2, 2);
        EquipmentRowViewData current102 = new EquipmentRowViewData(
                102, EquipmentType.FIRE_TRUCK, EquipmentStatus.AVAILABLE, 890, now, 1, 1);

        // Stale snapshot has #101 rolled back to v1, while #102 advanced to v2.
        EquipmentRowViewData stale101 = new EquipmentRowViewData(
                101, EquipmentType.AMBULANCE, EquipmentStatus.AVAILABLE, 420, now, 1, 1);
        EquipmentRowViewData newer102 = new EquipmentRowViewData(
                102, EquipmentType.FIRE_TRUCK, EquipmentStatus.RESERVED, 890, now, 3, 2);

        List<EquipmentRowViewData> merged = LogisticsUI.mergeMonotonicRows(
                List.of(current101, current102),
                List.of(stale101, newer102));

        assertEquals(2, merged.size());
        assertEquals(2, merged.get(0).getVersion());
        assertEquals(EquipmentStatus.RESERVED, merged.get(0).getStatus());
        assertEquals(2, merged.get(1).getVersion());
        assertEquals(EquipmentStatus.RESERVED, merged.get(1).getStatus());
    }
}
