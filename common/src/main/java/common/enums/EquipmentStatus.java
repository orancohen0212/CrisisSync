package common.enums;

/**
 * Operational availability states of an equipment item.
 * Enum constants match ClassDiagram.puml; dbValue matches the MySQL Equipment.status column.
 */
public enum EquipmentStatus {
    AVAILABLE("Available"),
    RESERVED("Reserved"),
    OUT_OF_SERVICE("OutOfService");

    private final String dbValue;

    EquipmentStatus(String dbValue) {
        this.dbValue = dbValue;
    }

    /**
     * Returns the exact string value stored in MySQL (Equipment.status).
     */
    public String getDbValue() {
        return dbValue;
    }

    /**
     * Parses a database value (e.g. "OutOfService") or enum constant name (e.g. "OUT_OF_SERVICE").
     */
    public static EquipmentStatus fromDbValue(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("EquipmentStatus value must not be null or blank");
        }
        String trimmed = value.trim();
        for (EquipmentStatus status : values()) {
            if (status.dbValue.equalsIgnoreCase(trimmed) || status.name().equalsIgnoreCase(trimmed)) {
                return status;
            }
        }
        throw new IllegalArgumentException("Unknown EquipmentStatus: " + value);
    }

    @Override
    public String toString() {
        return dbValue;
    }
}
