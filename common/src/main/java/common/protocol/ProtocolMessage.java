package common.protocol;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * Envelope exchanged between {@code CrisisSyncClient} and {@code CrisisSyncServer} over OCSF.
 * Matches ProtocolMessage in ClassDiagram.puml.
 *
 * <p>Assignment 2 Prototype payload contract:
 * <ul>
 *   <li>{@code GET_EQUIPMENT} request: {@code payload = null}</li>
 *   <li>{@code GET_EQUIPMENT} response: {@code success = true}, {@code payload = ArrayList<Equipment>}</li>
 *   <li>{@code UPDATE_EQUIPMENT} request: {@code payload = Equipment} (created via {@code Equipment.forUpdateRequest(...)})</li>
 *   <li>{@code UPDATE_EQUIPMENT} response (winner only): {@code success = true}, {@code payload = Equipment} (or {@code ArrayList<Equipment>})</li>
 *   <li>{@code BROADCAST_UPDATE} push (all clients): {@code success = true}, {@code payload = ArrayList<Equipment>}</li>
 *   <li>{@code CONFLICT_ERROR} response (loser only): {@code success = false}, {@code errorMessage = reason}, {@code payload = ArrayList<Equipment>} (latest DB state)</li>
 * </ul>
 */
public class ProtocolMessage implements Serializable {
    private static final long serialVersionUID = 1L;

    private String messageId;
    private MessageAction action;
    private Serializable payload;
    private boolean success;
    private String errorMessage;
    private int senderUserId;
    private LocalDateTime timestamp;

    public ProtocolMessage() {
        this.messageId = UUID.randomUUID().toString();
        this.timestamp = LocalDateTime.now();
    }

    public ProtocolMessage(
            String messageId,
            MessageAction action,
            Serializable payload,
            boolean success,
            String errorMessage,
            int senderUserId,
            LocalDateTime timestamp) {
        this.messageId = messageId != null ? messageId : UUID.randomUUID().toString();
        this.action = Objects.requireNonNull(action, "action must not be null");
        this.payload = payload;
        this.success = success;
        this.errorMessage = errorMessage;
        this.senderUserId = senderUserId;
        this.timestamp = timestamp != null ? timestamp : LocalDateTime.now();
    }

    /**
     * Creates a client-to-server request message.
     */
    public static ProtocolMessage request(MessageAction action, Serializable payload, int senderUserId) {
        return new ProtocolMessage(
                UUID.randomUUID().toString(),
                action,
                payload,
                true,
                null,
                senderUserId,
                LocalDateTime.now());
    }

    /**
     * Creates a successful server-to-client response message.
     */
    public static ProtocolMessage success(MessageAction action, Serializable payload) {
        return new ProtocolMessage(
                UUID.randomUUID().toString(),
                action,
                payload,
                true,
                null,
                0,
                LocalDateTime.now());
    }

    /**
     * Creates a server-to-all-clients live broadcast push message.
     */
    public static ProtocolMessage broadcast(Serializable payload) {
        return new ProtocolMessage(
                UUID.randomUUID().toString(),
                MessageAction.BROADCAST_UPDATE,
                payload,
                true,
                null,
                0,
                LocalDateTime.now());
    }

    /**
     * Creates a direct Race Condition conflict reply sent only to the blocked client.
     * Include the latest equipment list as {@code latestPayload} so the client stays synced with MySQL.
     */
    public static ProtocolMessage conflict(String errorMessage, Serializable latestPayload) {
        return new ProtocolMessage(
                UUID.randomUUID().toString(),
                MessageAction.CONFLICT_ERROR,
                latestPayload,
                false,
                errorMessage,
                0,
                LocalDateTime.now());
    }

    /**
     * Creates a general server error reply for the specified action.
     */
    public static ProtocolMessage error(MessageAction action, String errorMessage) {
        return new ProtocolMessage(
                UUID.randomUUID().toString(),
                action,
                null,
                false,
                errorMessage,
                0,
                LocalDateTime.now());
    }

    public String getMessageId() {
        return messageId;
    }

    public void setMessageId(String messageId) {
        this.messageId = messageId;
    }

    public MessageAction getAction() {
        return action;
    }

    public void setAction(MessageAction action) {
        this.action = action;
    }

    public Serializable getPayload() {
        return payload;
    }

    public void setPayload(Serializable payload) {
        this.payload = payload;
    }

    public boolean isSuccess() {
        return success;
    }

    public void setSuccess(boolean success) {
        this.success = success;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }

    public int getSenderUserId() {
        return senderUserId;
    }

    public void setSenderUserId(int senderUserId) {
        this.senderUserId = senderUserId;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(LocalDateTime timestamp) {
        this.timestamp = timestamp;
    }

    @Override
    public String toString() {
        return "ProtocolMessage{"
                + "messageId='" + messageId + '\''
                + ", action=" + action
                + ", success=" + success
                + ", errorMessage='" + errorMessage + '\''
                + ", senderUserId=" + senderUserId
                + ", timestamp=" + timestamp
                + '}';
    }
}
