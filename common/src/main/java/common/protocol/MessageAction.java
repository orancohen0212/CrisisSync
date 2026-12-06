package common.protocol;

/**
 * Action codes routed inside {@link ProtocolMessage} over OCSF.
 * Matches MessageAction in ClassDiagram.puml 1-to-1.
 *
 * <p>Assignment 2 Distributed Prototype uses the following 4 actions:
 * <ul>
 *   <li>{@link #GET_EQUIPMENT}    - Request/response for loading all rows of Equipment</li>
 *   <li>{@link #UPDATE_EQUIPMENT} - Request/response for optimistic equipment update/reservation</li>
 *   <li>{@link #BROADCAST_UPDATE} - Server push ({@code sendToAllClients}) after a committed DB update</li>
 *   <li>{@link #CONFLICT_ERROR}   - Direct server error reply to a client blocked by a Race Condition</li>
 * </ul>
 */
public enum MessageAction {
    // --- Active in Assignment 2 Prototype ---
    GET_EQUIPMENT,
    UPDATE_EQUIPMENT,
    BROADCAST_UPDATE,
    CONFLICT_ERROR,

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
    VIEW_REPORT
}
