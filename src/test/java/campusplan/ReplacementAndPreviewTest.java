package campusplan;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import campusplan.domain.CampusPlanData;
import campusplan.domain.Event;
import campusplan.domain.EventDraftRequest;
import campusplan.domain.PreviewReplacement;
import campusplan.domain.Room;
import campusplan.domain.Student;
import campusplan.domain.StudentAvailability;
import campusplan.domain.Suggestion;
import campusplan.domain.SuggestionResult;
import campusplan.domain.TimeInterval;
import campusplan.error.NotFoundException;
import campusplan.error.ValidationException;
import campusplan.service.AvailabilityEligibilityRule;
import campusplan.service.EventPlanningService;
import campusplan.service.SchedulingService;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/* rules:
-  suggestReplacements and previewReplacement changes no data
 - alternatives use the event's original invitees, duration, features, minimum attendance and date window
 - current room/time is excluded, current room reservation does not conflict with itself
 - the preview lists eligible students, students losing eligibility & responses that would reset
  */

class ReplacementAndPreviewTest {
    private static final LocalDate DAY = LocalDate.of(2026, 11, 2);
    private static final List<String> INVITEES = List.of("s1", "s2", "s3", "s4");

    private CampusPlanData data;
    private EventPlanningService service;
    private SchedulingService scheduling;
    private Event meeting;   
    //event scheduled in R1 at 12:00-13:00, invitees s1, s2, s3, s4, minimum attendance 3

    @BeforeEach
    void setUp() {
        data = new CampusPlanData();
        for (String id : INVITEES) {
            data.getStudents().put(id, new Student(id, id, id + "@ucalgary.ca"));
        }
        data.getRooms().put("R1", new Room("R1", "Room 1", 10, Set.of()));
        service = new EventPlanningService(data);
        scheduling = new SchedulingService(data, new AvailabilityEligibilityRule(data));
    }

    //helpers
    private static TimeInterval slot(int startHour, int startMinute, int endHour, int endMinute) {
        return new TimeInterval(DAY, LocalTime.of(startHour, startMinute), LocalTime.of(endHour, endMinute));
    }

    private void free(String studentId, TimeInterval interval) {
        data.getAvailability().computeIfAbsent(studentId, StudentAvailability::new).add(interval);
    }

    private void addRoom(String id) {
        data.getRooms().put(id, new Room(id, "Room " + id, 10, Set.of()));
    }

    private Event draft(String title, List<String> invitees, int minAttendance) {
        return service.createDraft(new EventDraftRequest(title, invitees, DAY, DAY, 60, Set.of(), minAttendance));
    }

   
    private void scheduleMeeting(TimeInterval availability) {
        for (String id : INVITEES) {
            free(id, availability);
        }
        meeting = draft("Project meeting", INVITEES, 3);
        service.confirm(meeting.getId(), "R1", slot(12, 0, 13, 0));
    }

    //check that only SCHEDULED events can be replanned
    private Event unscheduledDraft() {
        free("s1", slot(12, 0, 13, 0));
        free("s2", slot(12, 0, 13, 0));
        return draft("Draft", List.of("s1", "s2"), 2);
    }

    private static boolean sameSlot(TimeInterval a, TimeInterval b) {
        return a.getDate().equals(b.getDate()) && a.getStart().equals(b.getStart()) && a.getEnd().equals(b.getEnd());
    }

    private static Suggestion find(SuggestionResult result, String roomId, TimeInterval at) {
        for (Suggestion s : result.getTop()) {
            if (s.getRoomId().equals(roomId) && sameSlot(s.getSlot(), at)) {
                return s;
            }
        }
        return null;
    }

    //PreviewReplacement tests
    //AC-10-07 to AC-10-12

    @Test
    void timeChangeListsEveryResponseThatWouldReset() {
        scheduleMeeting(slot(12, 0, 14, 0));
        meeting.getResponses().put("s1", Event.ACCEPTED);
        meeting.getResponses().put("s2", "DECLINED");
        PreviewReplacement preview = scheduling.replacementPreview(meeting.getId(), "R1", slot(13, 0, 14, 0));

        assertTrue(preview.isTimeChanged());
        Map<String, String> expected = new LinkedHashMap<>();
        expected.put("s1", Event.ACCEPTED);
        expected.put("s2", "DECLINED");
        assertEquals(expected, preview.getResponsesToReset());  
    }

    @Test
    void roomOnlyChangeKeepsEveryResponse() {
        addRoom("R2");
        scheduleMeeting(slot(12, 0, 14, 0));
        meeting.getResponses().put("s1", Event.ACCEPTED);

        PreviewReplacement preview = scheduling.replacementPreview(meeting.getId(), "R2", slot(12, 0, 13, 0));

        assertFalse(preview.isTimeChanged());
        assertTrue(preview.getResponsesToReset().isEmpty());
    }

    @Test
    void previewListsEligibleStudentsAndStudentsLosingEligibility() {
        scheduleMeeting(slot(12, 0, 13, 0));
        free("s1", slot(13, 0, 14, 0));
        free("s2", slot(13, 0, 14, 0));
        free("s3", slot(13, 0, 14, 0));

        PreviewReplacement preview = scheduling.replacementPreview(meeting.getId(), "R1", slot(13, 0, 14, 0));

        assertEquals(List.of("s1", "s2", "s3"), preview.getEligibleIds());
        assertEquals(List.of("s4"), preview.getLosingEligibilityIds());
    }

    @Test
    void previewShowsTheOldPlanAndProposedPlan() {
        addRoom("R2");
        scheduleMeeting(slot(12, 0, 14, 0));

        PreviewReplacement preview = scheduling.replacementPreview(meeting.getId(), "R2", slot(13, 0, 14, 0));

        assertEquals(meeting.getId(), preview.getEventId());
        assertEquals("R1", preview.getOldRoomId());
        assertTrue(sameSlot(slot(12, 0, 13, 0), preview.getOldSlot()));
        assertEquals("R2", preview.getNewRoomId());
        assertTrue(sameSlot(slot(13, 0, 14, 0), preview.getNewSlot()));
    }

    @Test
    void previewChangesNoData() {
        scheduleMeeting(slot(12, 0, 14, 0));
        meeting.getResponses().put("s1", Event.ACCEPTED);
        Map<String, String> responsesBefore = new LinkedHashMap<>(meeting.getResponses());
        int eventsBefore = data.getEvents().size();

        scheduling.replacementPreview(meeting.getId(), "R1", slot(13, 0, 14, 0));

        assertEquals("R1", meeting.getRoomId());
        assertTrue(sameSlot(slot(12, 0, 13, 0), meeting.getSlot()));
        assertEquals(responsesBefore, meeting.getResponses());
        assertEquals(eventsBefore, data.getEvents().size());
    }

    @Test
    void previewOfTheCurrentPlanIsRejected() {
        scheduleMeeting(slot(12, 0, 14, 0));

        assertThrows(ValidationException.class,
                () -> scheduling.replacementPreview(meeting.getId(), "R1", slot(12, 0, 13, 0)));
    }

    @Test
    void previewWithAnUnknownRoomIsRejected() {
        scheduleMeeting(slot(12, 0, 14, 0));

        assertThrows(NotFoundException.class,
                () -> scheduling.replacementPreview(meeting.getId(), "R9", slot(13, 0, 14, 0)));
    }


    // replacement suggestions tests
    //AC-10-01 to AC-10-06
    @Test
    void currentRoomAndTimeIsExcluded() {
        addRoom("R2");
        scheduleMeeting(slot(12, 0, 13, 0));

        SuggestionResult result = scheduling.suggestReplacements(meeting.getId());

        assertEquals(1, result.getTop().size());
        assertNull(find(result, "R1", slot(12, 0, 13, 0)));
        assertNotNull(find(result, "R2", slot(12, 0, 13, 0)));
    }

    @Test
    void sameRoomButADifferentTimeIsOfferedEvenIfItOverlapsOldSlot() {
        scheduleMeeting(slot(12, 0, 14, 0));

        SuggestionResult result = scheduling.suggestReplacements(meeting.getId());

        assertEquals(2, result.getTop().size());
        assertNotNull(find(result, "R1", slot(12, 30, 13, 30)));
        assertNotNull(find(result, "R1", slot(13, 0, 14, 0)));
    }

    @Test
    void noAlternativeGivesAnEmptyResultAndTheCurrentPlanIsNotCounted() {
        scheduleMeeting(slot(12, 0, 13, 0));

        SuggestionResult result = scheduling.suggestReplacements(meeting.getId());

        assertTrue(result.getTop().isEmpty());
        assertEquals(0, result.getRejectedForRoom());
        assertEquals(26, result.getRejectedForAttendance());
    }

    @Test
    void unknownEventIsRejected() {
        assertThrows(NotFoundException.class, () -> scheduling.suggestReplacements("EV-NOPE"));
    }

    @Test
    void draftEventCannotBeReplanned() {
        Event draftOnly = unscheduledDraft();

        assertThrows(ValidationException.class, () -> scheduling.suggestReplacements(draftOnly.getId()));
    }

    @Test
    void cancelledEventCannotBeReplanned() {
        scheduleMeeting(slot(12, 0, 14, 0));
        service.cancel(meeting.getId(), true);

        assertThrows(ValidationException.class, () -> scheduling.suggestReplacements(meeting.getId()));
    }


    
}
