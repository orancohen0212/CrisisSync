package common.entity;

import java.io.Serializable;

/**
 * Base entity for all reservable resources (Equipment and Personnel).
 * Matches Resource in ClassDiagram.puml.
 */
public abstract class Resource implements Serializable {
    private static final long serialVersionUID = 1L;

    protected int resourceId;
    protected int currentStationId;
    protected String currentLocation;
    protected int version;

    protected Resource() {
    }

    protected Resource(int resourceId, int currentStationId, String currentLocation, int version) {
        this.resourceId = resourceId;
        this.currentStationId = currentStationId;
        this.currentLocation = currentLocation;
        this.version = version;
    }

    public abstract boolean isAvailable();

    public int getResourceId() {
        return resourceId;
    }

    public void setResourceId(int resourceId) {
        this.resourceId = resourceId;
    }

    public int getCurrentStationId() {
        return currentStationId;
    }

    public void setCurrentStationId(int currentStationId) {
        this.currentStationId = currentStationId;
    }

    public String getCurrentLocation() {
        return currentLocation;
    }

    public void setCurrentLocation(String currentLocation) {
        this.currentLocation = currentLocation;
    }

    public int getVersion() {
        return version;
    }

    public void setVersion(int version) {
        this.version = version;
    }
}
