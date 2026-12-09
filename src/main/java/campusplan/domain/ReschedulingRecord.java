package campusplan.domain;

import java.util.Map;
import java.util.Objects;

public record ReschedulingRecord(String roomId, TimeInterval slot, Map<String, String> responses) {
    public ReschedulingRecord {
        Objects.requireNonNull(roomId, "roomId");
        Objects.requireNonNull(slot, "slot");
        responses = Map.copyOf(responses);
    }
}
