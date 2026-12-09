package campusplan.domain;

import java.util.Map;

/**
 * Stores the original state of an event before a replacement
 * plan is confirmed.
 *
 * P3 / CR-02:
 * The application must preserve the previous room, schedule,
 * and attendance responses so the organizer can review the
 * event's history and support future undo/redo operations.
 *
 * This object is immutable after creation.
 */
public final class ReplanHistory {

    private final String oldRoomId;
    private final TimeInterval oldSlot;
    private final Map<String,String> oldResponses;

    /**
     * Creates a snapshot of an event before it is replanned.
     * @param oldRoomId the original room assigned to the event
     * @param oldSlot the original scheduled time interval
     * @param oldResponses the attendance responses before replanning
     */
    public ReplanHistory(
            String oldRoomId,
            TimeInterval oldSlot,
            Map<String,String> oldResponses) {

        this.oldRoomId = oldRoomId;
        this.oldSlot = oldSlot;
        this.oldResponses = Map.copyOf(oldResponses);
    }

    /**
     * @return the room assigned before replanning
     */
    public String getOldRoomId() {
        return oldRoomId;
    }

    /**
     * @return the original scheduled time slot
     */
    public TimeInterval getOldSlot() {
        return oldSlot;
    }

    /**
     * @return the attendance responses recorded before replanning
     */
    public Map<String,String> getOldResponses() {
        return oldResponses;
    }
}