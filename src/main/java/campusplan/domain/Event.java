package campusplan.domain;
import campusplan.error.NotFoundException;
import campusplan.error.ValidationException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

//one planned event; starts as a DRAFT and is changed only through the service
public class Event {
    public static final String PENDING = "PENDING"; //every invitee starts here
    public static final String ACCEPTED = "ACCEPTED";
    public static final String DECLINED = "DECLINED";

    private final String id;               //never changes after creation
    private String title;
    private List<String> inviteeIds;
    private LocalDate windowStart;
    private LocalDate windowEnd;
    private int durationMinutes;
    private Set<RoomFeature> requiredFeatures;
    private int minAttendance;
    private EventStatus status;
    private final Map<String, String> responses = new HashMap<>(); //studentId -> answer, empty for now
    private final List<ReschedulingRecord> reschedulingHistory = new ArrayList<>();
    private String roomId;                 //null until scheduling picks a room
    private TimeInterval slot;             //null until scheduling picks a time

    //builds a new DRAFT from an already-validated request
    public Event(String id, EventDraftRequest request) {
        this.id = Objects.requireNonNull(id, "id");
        this.status = EventStatus.DRAFT;
        applyDraft(request);
    }

    //independent copy, used by CampusPlanData.deepCopy(); changing the copy never changes the original
    public Event(Event other) {
        this.id = other.id;
        this.title = other.title;
        this.inviteeIds = List.copyOf(other.inviteeIds);
        this.windowStart = other.windowStart;
        this.windowEnd = other.windowEnd;
        this.durationMinutes = other.durationMinutes;
        this.requiredFeatures = Set.copyOf(other.requiredFeatures);
        this.minAttendance = other.minAttendance;
        this.status = other.status;
        this.responses.putAll(other.responses); //new map with the same entries
        this.reschedulingHistory.addAll(other.reschedulingHistory);
        this.roomId = other.roomId;
        this.slot = other.slot;
    }

    //replaces the planning details with the request's values, id and status stay the same
    public void applyDraft(EventDraftRequest request) {
        this.title = request.getTitle().trim();
        this.inviteeIds = request.getInviteeIds();
        //students who stay keep their answer, removed students lose theirs, new students start PENDING
        responses.keySet().retainAll(inviteeIds);
        for (String studentId : inviteeIds) {
            responses.putIfAbsent(studentId, PENDING);
        }
        this.windowStart = request.getWindowStart();
        this.windowEnd = request.getWindowEnd();
        this.durationMinutes = request.getDurationMinutes();
        this.requiredFeatures = request.getRequiredFeatures();
        this.minAttendance = request.getMinAttendance();
    }

    //marks the event as cancelled and frees its room and time
    public void cancel() {
        this.roomId = null;
        this.slot = null;
        this.status = EventStatus.CANCELLED;
    }

    public String getId() { return id; }
    public String getTitle() { return title; }
    public List<String> getInviteeIds() { return inviteeIds; }
    public LocalDate getWindowStart() { return windowStart; }
    public LocalDate getWindowEnd() { return windowEnd; }
    public int getDurationMinutes() { return durationMinutes; }
    public Set<RoomFeature> getRequiredFeatures() { return requiredFeatures; }
    public int getMinAttendance() { return minAttendance; }
    public EventStatus getStatus() { return status; }
    public Map<String, String> getResponses() { return responses; }
    public String getRoomId() { return roomId; }
    public TimeInterval getSlot() { return slot; }

    public List<ReschedulingRecord> getReschedulingHistory() {
        return List.copyOf(reschedulingHistory);
    }

    public void replacePlan(String roomId, TimeInterval slot) {
        Validation.require(status == EventStatus.SCHEDULED, "status", "Only scheduled events can be replanned");
        Validation.require(roomId != null && !roomId.isBlank() && slot != null,
                "schedule", "A room and a time slot are required");
        Validation.require(!hasPlan(roomId, slot), "schedule", "Choose a different room or time");
        reschedulingHistory.add(new ReschedulingRecord(this.roomId, this.slot, responses));
        if (!this.slot.sameInterval(slot)) {
            responses.replaceAll((studentId, response) -> PENDING);
        }
        this.roomId = roomId;
        this.slot = slot;
    }

    public boolean hasPlan(String roomId, TimeInterval slot) {
        return Objects.equals(this.roomId, roomId) && this.slot != null && this.slot.sameInterval(slot);
    }

    public static Event withReschedulingHistory(Event event, List<ReschedulingRecord> history) {
        Event restored = new Event(event);
        restored.reschedulingHistory.clear();
        restored.reschedulingHistory.addAll(List.copyOf(history));
        return restored;
    }

    // check if event is draft
    public boolean isDraft() {
        return status == EventStatus.DRAFT;
    }

    //  get owner id
    public String responseOf(String studentId) {
        String answer = responses.get(studentId);
        if (answer == null){
            throw new NotFoundException("Student", studentId);
        }
        return answer;
    }

    //moves a DRAFT to SCHEDULED with the chosen room and time; the service checks the rules before calling this
    public void schedule(String roomId, TimeInterval slot) {
        if (status!=EventStatus.DRAFT) {
            throw new ValidationException("status", "Only DRAFT events can be scheduled");
        }
        if (roomId ==null || roomId.isBlank() || slot==null) {
            throw new ValidationException("schedule", "A room and a time slot are required");
        }
        this.roomId=roomId;
        this.slot=slot;
        this.status=EventStatus.SCHEDULED;
    }

    /**
     * Updates the room and time of a scheduled event.
     * Used when an organizer confirms a replacement plan.
     * @param roomId the replacement room assigned to the event
     * @param slot the replacement time interval
     * */
    public void reschedule(
            String roomId,
            TimeInterval slot) {

        if (status != EventStatus.SCHEDULED) {
            throw new ValidationException(
                    "status",
                    "Only scheduled events can be rescheduled");
        }

        this.roomId = roomId;
        this.slot = slot;
    }
}
