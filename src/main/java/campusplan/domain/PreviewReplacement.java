package campusplan.domain;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

//shows the read only summary of replacement plan before confirmation. 
public final class PreviewReplacement {
    private final String eventId;
    private final String oldRoomId;
    private final TimeInterval oldSlot;
    private final String newRoomId;
    private final TimeInterval newSlot;
    private final List<String> eligibleIds;
    private final List<String> losingEligibilityIds;
    private final Map<String, String> responsesToReset; 
    
    public PreviewReplacement(String eventId, String oldRoomId, TimeInterval oldSlot,
                              String newRoomId, TimeInterval newSlot,
                              List<String> eligibleIds, List<String> losingEligibilityIds,
                              Map<String, String> responsesToReset) {
        this.eventId = eventId;
        this.oldRoomId = oldRoomId;
        this.oldSlot = oldSlot;
        this.newRoomId = newRoomId;
        this.newSlot = newSlot;
        this.eligibleIds = List.copyOf(eligibleIds);
        this.losingEligibilityIds = List.copyOf(losingEligibilityIds);
        this.responsesToReset = Collections.unmodifiableMap(new LinkedHashMap<>(responsesToReset));
    }
    public String getEventId() { return eventId; }
    public String getOldRoomId() { return oldRoomId; }
    public TimeInterval getOldSlot() { return oldSlot; }
    public String getNewRoomId() { return newRoomId; }
    public TimeInterval getNewSlot() { return newSlot; }
    public List<String> getEligibleIds() { return eligibleIds; }
    public List<String> getLosingEligibilityIds() { return losingEligibilityIds; }
    public Map<String, String> getResponsesToReset() { return responsesToReset; }

    //resets responses to PENDING if true
    public boolean isTimeChanged() {
        return !oldSlot.getDate().equals(newSlot.getDate())
                || !oldSlot.getStart().equals(newSlot.getStart())
                || !oldSlot.getEnd().equals(newSlot.getEnd());
}
    }
