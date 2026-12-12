package common.protocol;

/**
 * Action codes carried inside {@link il.ac.braude.ocsfplus.protocol.MessageEnvelope} over OCSF+.
 * Matches MessageAction in ClassDiagram.puml 1-to-1.
 *
 * <p>Response outcomes (including conflicts, missing resources, invalid requests, and errors) are
 * represented via {@link il.ac.braude.ocsfplus.protocol.ResponseStatus}
 * ({@code OK}, {@code CONFLICT}, {@code NOT_FOUND}, {@code BAD_REQUEST}, {@code ERROR}).
 *
 * <p>Assignment 2 Distributed Prototype uses:
 * <ul>
 *   <li>{@link #GET_EQUIPMENT}    - Request/response for loading all rows of Equipment</li>
 *   <li>{@link #UPDATE_EQUIPMENT} - Request/response for optimistic equipment update/reservation</li>
 *   <li>{@link #BROADCAST_UPDATE} - Server push ({@code ArrayList<Resource>}) after a committed update or unicast refresh on conflict</li>
 * </ul>
 */
public enum MessageAction {
    // --- Active in Assignment 2 Prototype ---
    GET_EQUIPMENT,
    UPDATE_EQUIPMENT,
    BROADCAST_UPDATE,

    // --- Full CrisisSync System (Assignment 3) ---
    LOGIN,
    MANAGE_USER,
    LOAD_INITIAL_DATASET,
    OPEN_EVENT,
    ADD_TASK,
    UPDATE_DEPENDENCIES,
    CANCEL_EVENT,
    CLOSE_EVENT,
    GET_EVENT_HISTORY,
    GET_EVENT_DETAILS,
    TRANSFER_EQUIPMENT,
    REPORT_MALFUNCTION,
    UPDATE_PERSONNEL_AVAILABILITY,
    RESERVE_PACKAGE,
    AUTO_ALLOCATE,
    REPLACE_RESOURCE,
    PREVIEW_CANCEL_TASK,
    CANCEL_TASK,
    REPORT_COMPLETION,
    GET_TASK_DETAILS,
    GENERATE_REPORT,
    VIEW_REPORT,
    TASKS_UPDATED,
    REPORT_READY
}
