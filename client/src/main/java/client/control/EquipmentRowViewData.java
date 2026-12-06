package client.control;

import common.entity.Equipment;
import common.enums.EquipmentStatus;
import common.enums.EquipmentType;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Immutable view model displayed as a row in {@code LogisticsUI}'s JavaFX {@code TableView}.
 * Matches EquipmentRowViewData in ClassDiagram.puml.
 *
 * <p>Built by {@code ResourceClientControl} from {@link Equipment} entities so that
 * {@code client.boundary} screens never import {@code common.entity} (Dependency Inversion / ECB).
 */
public final class EquipmentRowViewData {
    private final int equipmentId;
    private final EquipmentType equipmentType;
    private final EquipmentStatus status;
    private final int engineHours;
    private final LocalDateTime lastStatusUpdate;
    private final int stationId;
    private final int version;

    public EquipmentRowViewData(
            int equipmentId,
            EquipmentType equipmentType,
            EquipmentStatus status,
            int engineHours,
            LocalDateTime lastStatusUpdate,
            int stationId,
            int version) {
        this.equipmentId = equipmentId;
        this.equipmentType = equipmentType;
        this.status = status;
        this.engineHours = engineHours;
        this.lastStatusUpdate = lastStatusUpdate;
        this.stationId = stationId;
        this.version = version;
    }

    /**
     * Converts a domain {@link Equipment} entity into a boundary-safe view model.
     */
    public static EquipmentRowViewData fromEntity(Equipment equipment) {
        Objects.requireNonNull(equipment, "equipment must not be null");
        return new EquipmentRowViewData(
                equipment.getEquipmentId(),
                equipment.getEquipmentType(),
                equipment.getStatus(),
                equipment.getEngineHours(),
                equipment.getLastStatusUpdate(),
                equipment.getCurrentStationId(),
                equipment.getVersion());
    }

    public int getEquipmentId() {
        return equipmentId;
    }

    public EquipmentType getEquipmentType() {
        return equipmentType;
    }

    public EquipmentStatus getStatus() {
        return status;
    }

    public int getEngineHours() {
        return engineHours;
    }

    public LocalDateTime getLastStatusUpdate() {
        return lastStatusUpdate;
    }

    public int getStationId() {
        return stationId;
    }

    public int getVersion() {
        return version;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof EquipmentRowViewData that)) {
            return false;
        }
        return equipmentId == that.equipmentId
                && engineHours == that.engineHours
                && stationId == that.stationId
                && version == that.version
                && equipmentType == that.equipmentType
                && status == that.status
                && Objects.equals(lastStatusUpdate, that.lastStatusUpdate);
    }

    @Override
    public int hashCode() {
        return Objects.hash(
                equipmentId,
                equipmentType,
                status,
                engineHours,
                lastStatusUpdate,
                stationId,
                version);
    }

    @Override
    public String toString() {
        return "EquipmentRowViewData{"
                + "equipmentId=" + equipmentId
                + ", equipmentType=" + equipmentType
                + ", status=" + status
                + ", stationId=" + stationId
                + ", engineHours=" + engineHours
                + ", lastStatusUpdate=" + lastStatusUpdate
                + ", version=" + version
                + '}';
    }
}
