package server.control;

import common.entity.Equipment;
import common.enums.EquipmentStatus;
import server.dao.ResourceDAO;

import java.sql.SQLException;
import java.util.List;
import java.util.Objects;

/**
 * Server-side domain controller implementing {@link EquipmentService}.
 * Matches {@code ResourceControl} in ClassDiagram.puml.
 *
 * <p>Bridges {@code CrisisSyncServer} (Partner 2) and {@link ResourceDAO} (Partner 1),
 * translating Optimistic Locking row counts ({@code 1} vs. {@code 0}) into boolean
 * success / conflict outcomes.
 */
public class ResourceControl implements EquipmentService {

    private final ResourceDAO resourceDAO;

    public ResourceControl(ResourceDAO resourceDAO) {
        this.resourceDAO = Objects.requireNonNull(resourceDAO, "resourceDAO must not be null");
    }

    @Override
    public List<Equipment> getAllEquipment() {
        try {
            return resourceDAO.findAllEquipment();
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to load equipment list from database", e);
        }
    }

    @Override
    public boolean updateEquipmentStatus(
            int equipmentId,
            EquipmentStatus status,
            int stationId,
            int expectedVersion,
            int actorId) {
        if (equipmentId <= 0) {
            throw new IllegalArgumentException("equipmentId must be positive: " + equipmentId);
        }
        Objects.requireNonNull(status, "status must not be null");
        if (stationId <= 0) {
            throw new IllegalArgumentException("stationId must be positive: " + stationId);
        }
        if (expectedVersion <= 0) {
            throw new IllegalArgumentException("expectedVersion must be positive: " + expectedVersion);
        }

        try {
            int affectedRows = resourceDAO.updateEquipmentStatusOptimistic(
                    equipmentId, status, stationId, expectedVersion);
            return affectedRows == 1;
        } catch (SQLException e) {
            throw new IllegalStateException(
                    "Failed to update equipment #" + equipmentId + " (actorId=" + actorId + ")", e);
        }
    }
}
