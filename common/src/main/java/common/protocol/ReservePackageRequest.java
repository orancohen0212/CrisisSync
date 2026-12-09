package common.protocol;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Serializable request payload for {@link MessageAction#RESERVE_PACKAGE}.
 * Matches ReservePackageRequest in ClassDiagram.puml.
 */
public final class ReservePackageRequest implements Serializable {
    private static final long serialVersionUID = 1L;

    private final int taskId;
    private final ArrayList<Integer> resourceIds;

    public ReservePackageRequest(int taskId, Collection<Integer> resourceIds) {
        Objects.requireNonNull(resourceIds, "resourceIds must not be null");
        this.taskId = taskId;
        this.resourceIds = new ArrayList<>(resourceIds);
    }

    public int getTaskId() {
        return taskId;
    }

    public List<Integer> getResourceIds() {
        return Collections.unmodifiableList(resourceIds);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof ReservePackageRequest that)) {
            return false;
        }
        return taskId == that.taskId && Objects.equals(resourceIds, that.resourceIds);
    }

    @Override
    public int hashCode() {
        return Objects.hash(taskId, resourceIds);
    }

    @Override
    public String toString() {
        return "ReservePackageRequest{taskId=" + taskId + ", resourceIds=" + resourceIds + '}';
    }
}
