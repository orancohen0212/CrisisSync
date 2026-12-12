package server.control;

import common.entity.Equipment;
import common.enums.EquipmentStatus;
import common.enums.EquipmentType;
import server.dao.ResourceDAO;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Test-only fake database: a small Equipment table in memory, with the same version check as MySQL. */
public class FakeResourceDAO implements ResourceDAO {

    private final Map<Integer, Equipment> table = new LinkedHashMap<>();

    public FakeResourceDAO() {
        // id, type, status, station, engine hours, last update, version
        table.put(101, new Equipment(101, EquipmentType.AMBULANCE, EquipmentStatus.AVAILABLE, 1, 420, LocalDateTime.now(), 1));
        table.put(102, new Equipment(102, EquipmentType.FIRE_TRUCK, EquipmentStatus.AVAILABLE, 2, 890, LocalDateTime.now(), 1));
        table.put(103, new Equipment(103, EquipmentType.GENERATOR, EquipmentStatus.OUT_OF_SERVICE, 1, 150, LocalDateTime.now(), 1));
    }

    @Override
    public synchronized List<Equipment> findAllEquipment() {
        return new ArrayList<>(table.values());
    }

    @Override
    public synchronized int updateEquipmentStatusOptimistic(
            int equipmentId, EquipmentStatus status, int stationId, int expectedVersion) {
        Equipment e = table.get(equipmentId);
        if (e == null) {
            return 0; // no such equipment
        }

        // Rule 1: the version the station saw must still be the current version
        if (e.getVersion() != expectedVersion) {
            return 0; // version mismatch
        }

        // Rule 2: you can only RESERVE equipment that is AVAILABLE
        if (status == EquipmentStatus.RESERVED && e.getStatus() != EquipmentStatus.AVAILABLE) {
            return 0; // cannot reserve non-available equipment
        }

        // Update: new status, new station, last update = now, version + 1
        e.setStatus(status);
        e.setCurrentStationId(stationId);
        e.setLastStatusUpdate(LocalDateTime.now());
        e.setVersion(e.getVersion() + 1);

        return 1; // 1 row updated = WINNER
    }
}