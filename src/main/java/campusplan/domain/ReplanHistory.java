package campusplan.domain;

import java.util.Map;

public final class ReplanHistory {

    private final String oldRoomId;
    private final TimeInterval oldSlot;
    private final Map<String,String> oldResponses;

    public ReplanHistory(
            String oldRoomId,
            TimeInterval oldSlot,
            Map<String,String> oldResponses) {

        this.oldRoomId = oldRoomId;
        this.oldSlot = oldSlot;
        this.oldResponses = Map.copyOf(oldResponses);
    }

    public String getOldRoomId() {
        return oldRoomId;
    }

    public TimeInterval getOldSlot() {
        return oldSlot;
    }

    public Map<String,String> getOldResponses() {
        return oldResponses;
    }
}