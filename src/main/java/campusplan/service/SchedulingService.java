package campusplan.service;
import campusplan.domain.CampusPlanData;
import campusplan.domain.Event;
import campusplan.domain.EventStatus;
import campusplan.domain.PreviewReplacement;
import campusplan.domain.SuggestionResult;
import campusplan.domain.TimeInterval;
import campusplan.error.NotFoundException;
import campusplan.error.ValidationException;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

//scheduling operations
public class SchedulingService {
    private final CampusPlanData data;
    private final EligibilityRule rule;
    private final SuggestionGenerator generator;

    public SchedulingService(CampusPlanData data,EligibilityRule rule) {
        this.data=Objects.requireNonNull(data,"data");
        this.rule=Objects.requireNonNull(rule,"rule");
        this.generator=new SuggestionGenerator(data,rule);
    }

    //top five room and time suggestions for an event
    public SuggestionResult suggest(String eventId) {
        String id=eventId ==null ?null :eventId.trim();
        Event event = id ==null ? null :data.getEvents().get(id);

        if (event ==null){
            throw new NotFoundException("Event",eventId);
        }
        if (event.getStatus()==EventStatus.CANCELLED) {
            throw new ValidationException("status","Cancelled events cannot be scheduled");
        }
        return generator.generate(event);
    }
    public SuggestionResult suggestReplacements(String eventId) {
        Event event = findScheduledEvent(eventId);
        return generator.generate(event, event.getRoomId(), event.getSlot());
    }

    //CR-02:shows what would change, changes nothing
    public PreviewReplacement replacementPreview(String eventId, String newRoomId, TimeInterval newSlot) {
        Event event = findScheduledEvent(eventId);
        if (newSlot == null) {
            throw new ValidationException("slot","A proposed time is required");
        }
        String roomId = newRoomId == null ? null : newRoomId.trim();
        if (roomId == null || !data.getRooms().containsKey(roomId)) {
            throw new NotFoundException("Room", newRoomId);
        }

        TimeInterval oldSlot = event.getSlot();
        boolean sameTime = sameSlot(oldSlot, newSlot);
        if (sameTime && roomId.equals(event.getRoomId())) {
            throw new ValidationException("plan","The proposal is the event's current room and time");
        }

        List<String> eligible = new ArrayList<>();
        List<String> losingEligibility = new ArrayList<>();
        for (String studentId : event.getInviteeIds()) {
            boolean eligibleNow = rule.ineligibleReason(event, studentId, oldSlot) == null;
            boolean eligibleAfter = rule.ineligibleReason(event, studentId, newSlot) == null;
            if (eligibleAfter) {
                eligible.add(studentId);
            } else if (eligibleNow) {
                losingEligibility.add(studentId);
            }
        }

        
        Map<String, String> responsesToReset = new LinkedHashMap<>();
        if (!sameTime) {
            for (String studentId : event.getInviteeIds()) {
                String response = event.responseOf(studentId);
                if (response != null && !Event.PENDING.equals(response)) {
                    responsesToReset.put(studentId, response);
                }
            }
        }

        return new PreviewReplacement(event.getId(), event.getRoomId(), oldSlot, roomId, newSlot,
                eligible, losingEligibility, responsesToReset);
    }
    
    private Event findScheduledEvent(String eventId) { 
        String id=eventId ==null ?null :eventId.trim();
        Event event = id ==null ? null :data.getEvents().get(id);

        if (event ==null){
            throw new NotFoundException("Event",eventId);
        }
        if (event.getStatus() != EventStatus.SCHEDULED) {
            throw new ValidationException("status","Only SCHEDULED events can be replanned");
        }
        return event;
    }

    static boolean sameSlot(TimeInterval a, TimeInterval b) { 
        if (a == null || b == null) {
            return a == b;
        }
        return a.getDate().equals(b.getDate())
                && a.getStart().equals(b.getStart())
                && a.getEnd().equals(b.getEnd());
    }

}