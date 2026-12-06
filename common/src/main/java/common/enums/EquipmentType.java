package common.enums;

/**
 * Equipment categories supported by CrisisSync.
 * Enum constants match ClassDiagram.puml; dbValue matches the MySQL Equipment.equipment_type column.
 */
public enum EquipmentType {
    AMBULANCE("Ambulance"),
    FIRE_TRUCK("FireTruck"),
    BULLDOZER("Bulldozer"),
    DECONTAMINATION_TENT("DecontaminationTent"),
    GENERATOR("Generator");

    private final String dbValue;

    EquipmentType(String dbValue) {
        this.dbValue = dbValue;
    }

    /**
     * Returns the exact string value stored in MySQL (Equipment.equipment_type).
     */
    public String getDbValue() {
        return dbValue;
    }

    /**
     * Parses a database value (e.g. "FireTruck") or enum constant name (e.g. "FIRE_TRUCK").
     */
    public static EquipmentType fromDbValue(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("EquipmentType value must not be null or blank");
        }
        String trimmed = value.trim();
        for (EquipmentType type : values()) {
            if (type.dbValue.equalsIgnoreCase(trimmed) || type.name().equalsIgnoreCase(trimmed)) {
                return type;
            }
        }
        throw new IllegalArgumentException("Unknown EquipmentType: " + value);
    }

    @Override
    public String toString() {
        return dbValue;
    }
}
