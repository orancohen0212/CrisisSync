package server.control;

import common.entity.Equipment;
import common.enums.EquipmentStatus;

import java.util.List;

/**
 * Test-only TEMPORARY ResourceControl, until the real one (Partner 1) is merged into main.
 * Then delete this class and use: new ResourceControl(new FakeResourceDAO())
 */
public class FakeResourceControl extends ResourceControl {

    private final FakeResourceDAO dao;

    public FakeResourceControl(FakeResourceDAO dao) {
        super(dao);      // ResourceControl's constructor needs a ResourceDAO
        this.dao = dao;
    }

    @Override
    public List<Equipment> getAllEquipment() {
        // return all the equipment from the fake database
        return dao.findAllEquipment();
    }

    @Override
    public boolean updateEquipmentStatus(int equipmentId, EquipmentStatus status, int stationId,
                                         int expectedVersion, int actorId) {
        // ask the fake database to update; true = exactly 1 row was updated (WINNER)
        return dao.updateEquipmentStatusOptimistic(equipmentId, status, stationId, expectedVersion) == 1;
    }
}