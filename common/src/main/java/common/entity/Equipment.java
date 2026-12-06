package common.entity;

import common.enums.EquipmentStatus;
import common.enums.EquipmentType;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Equipment domain entity mapped to the MySQL {@code Equipment} table and exchanged over OCSF.
 * Matches Equipment (extends Resource) in ClassDiagram.puml.
 *
 * <p>Column mapping:
 * <ul>
 *   <li>{@code equipment_id}       &lt;-&gt; {@link #getEquipmentId()} / {@link #resourceId}</li>
 *   <li>{@code equipment_type}     &lt;-&gt; {@link #equipmentType}</li>
 *   <li>{@code status}             &lt;-&gt; {@link #status}</li>
 *   <li>{@code current_station_id} &lt;-&gt; {@link #currentStationId}</li>
 *   <li>{@code engine_hours}       &lt;-&gt; {@link #engineHours}</li>
 *   <li>{@code last_status_update} &lt;-&gt; {@link #lastStatusUpdate}</li>
 *   <li>{@code version}            &lt;-&gt; {@link #version} (Optimistic Locking counter)</li>
 * </ul>
 */
public class Equipment extends Resource {
    private static final long serialVersionUID = 1L;

    private EquipmentType equipmentType;
    private EquipmentStatus status;
    private int engineHours;
    private LocalDateTime lastStatusUpdate;

    public Equipment() {
    }

    public Equipment(
            int equipmentId,
            EquipmentType equipmentType,
            EquipmentStatus status,
            int currentStationId,
            int engineHours,
            LocalDateTime lastStatusUpdate,
            int version) {
        super(equipmentId, currentStationId, null, version);
        this.equipmentType = equipmentType;
        this.status = status;
        this.engineHours = engineHours;
        this.lastStatusUpdate = lastStatusUpdate;
    }

    /**
     * Convenience factory for building the payload of an {@code UPDATE_EQUIPMENT} request.
     *
     * @param equipmentId     target equipment_id
     * @param newStatus       requested new status
     * @param newStationId    requested new current_station_id
     * @param expectedVersion version last observed by the client (for Optimistic Locking)
     * @return lightweight Equipment payload carrying update parameters
     */
    public static Equipment forUpdateRequest(
            int equipmentId,
            EquipmentStatus newStatus,
            int newStationId,
            int expectedVersion) {
        Objects.requireNonNull(newStatus, "newStatus must not be null");
        return new Equipment(equipmentId, null, newStatus, newStationId, 0, null, expectedVersion);
    }

    @Override
    public boolean isAvailable() {
        return status == EquipmentStatus.AVAILABLE;
    }

    public int getEquipmentId() {
        return resourceId;
    }

    public void setEquipmentId(int equipmentId) {
        this.resourceId = equipmentId;
    }

    public EquipmentType getEquipmentType() {
        return equipmentType;
    }

    public void setEquipmentType(EquipmentType equipmentType) {
        this.equipmentType = equipmentType;
    }

    public EquipmentStatus getStatus() {
        return status;
    }

    public void setStatus(EquipmentStatus status) {
        this.status = status;
    }

    public int getEngineHours() {
        return engineHours;
    }

    public void setEngineHours(int engineHours) {
        this.engineHours = engineHours;
    }

    public LocalDateTime getLastStatusUpdate() {
        return lastStatusUpdate;
    }

    public void setLastStatusUpdate(LocalDateTime lastStatusUpdate) {
        this.lastStatusUpdate = lastStatusUpdate;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Equipment other)) {
            return false;
        }
        return resourceId == other.resourceId
                && currentStationId == other.currentStationId
                && engineHours == other.engineHours
                && version == other.version
                && equipmentType == other.equipmentType
                && status == other.status
                && Objects.equals(currentLocation, other.currentLocation)
                && Objects.equals(lastStatusUpdate, other.lastStatusUpdate);
    }

    @Override
    public int hashCode() {
        return Objects.hash(
                resourceId,
                equipmentType,
                status,
                currentStationId,
                currentLocation,
                engineHours,
                lastStatusUpdate,
                version);
    }

    @Override
    public String toString() {
        return "Equipment{"
                + "equipmentId=" + resourceId
                + ", equipmentType=" + equipmentType
                + ", status=" + status
                + ", currentStationId=" + currentStationId
                + ", engineHours=" + engineHours
                + ", lastStatusUpdate=" + lastStatusUpdate
                + ", version=" + version
                + '}';
    }
}
