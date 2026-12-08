package campusplan;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import campusplan.error.NotFoundException;
import campusplan.error.ValidationException;
import campusplan.domain.RoomClosure;

import campusplan.domain.CampusPlanData;
import campusplan.domain.Event;
import campusplan.domain.EventDraftRequest;
import campusplan.domain.EventStatus;
import campusplan.domain.Room;
import campusplan.domain.RoomFeature;
import campusplan.domain.Student;
import campusplan.domain.StudentAvailability;
import campusplan.domain.TimeInterval;
import campusplan.service.EventPlanningService;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class EventConfirmCancelTest {
    private static final LocalDate DAY = LocalDate.of(2026, 11, 2);
    private static final TimeInterval SLOT = new TimeInterval(DAY, LocalTime.of(10, 0), LocalTime.of(11, 0));

    private CampusPlanData data;
    private EventPlanningService service;
    private Event draft;

    @BeforeEach
    void setUp() {
        data = new CampusPlanData();
        for (String id : List.of("s1", "s2", "s3")) {
            data.getStudents().put(id, new Student(id, id, id + "@ucalgary.ca"));
            StudentAvailability availability = new StudentAvailability(id);
            availability.add(new TimeInterval(DAY, LocalTime.of(9, 0), LocalTime.of(12, 0)));
            data.getAvailability().put(id, availability);
        }
        data.getRooms().put("R1", new Room("R1", "Room 1", 10, Set.of(RoomFeature.PROJECTOR)));
        service = new EventPlanningService(data);
        draft = service.createDraft(new EventDraftRequest("Study group", List.of("s1", "s2", "s3"),
                DAY, DAY, 60, Set.of(RoomFeature.PROJECTOR), 2));
    }

    @Test
    void confirmSchedulesTheEvent() {
        service.confirm(draft.getId(), "R1", SLOT);
        assertEquals(EventStatus.SCHEDULED, draft.getStatus());
        assertEquals("R1", draft.getRoomId());
        assertEquals(SLOT, draft.getSlot());
    }

    private void assertStillDraft() {
        assertEquals(EventStatus.DRAFT, draft.getStatus());
        assertNull(draft.getRoomId());
        assertNull(draft.getSlot());
    }

    @Test
    void confirmFailsWhenRoomIsAlreadyBooked() {
        Event other = service.createDraft(new EventDraftRequest("Other", List.of("s1", "s2", "s3"),
                DAY, DAY, 60, Set.of(RoomFeature.PROJECTOR), 2));
        service.confirm(other.getId(), "R1", SLOT);   //someone else books the room first

        assertThrows(ValidationException.class, () -> service.confirm(draft.getId(), "R1", SLOT));
        assertStillDraft();
    }

    @Test
    void confirmFailsWhenEventIsNotADraft() {
        service.confirm(draft.getId(), "R1", SLOT);   //first confirm makes it SCHEDULED
        //a free, otherwise valid slot, so only the draft check can reject it
        TimeInterval later = new TimeInterval(DAY, LocalTime.of(11, 0), LocalTime.of(12, 0));

        assertThrows(ValidationException.class, () -> service.confirm(draft.getId(), "R1", later));
        assertEquals(EventStatus.SCHEDULED, draft.getStatus());
        assertEquals("R1", draft.getRoomId());
        assertEquals(SLOT, draft.getSlot());
    }

    @Test
    void confirmFailsWhenTooFewInviteesAreFree() {
        data.getRooms().put("R2", new Room("R2", "Room 2", 10, Set.of(RoomFeature.PROJECTOR)));
        Event other = service.createDraft(new EventDraftRequest("Other", List.of("s1", "s2", "s3"),
                DAY, DAY, 60, Set.of(RoomFeature.PROJECTOR), 2));
        service.confirm(other.getId(), "R2", SLOT);   //different room, so R1 is still free
        other.getResponses().put("s1", Event.ACCEPTED);
        other.getResponses().put("s2", Event.ACCEPTED);

        //s1 and s2 are busy at SLOT, so only s3 is eligible and the minimum is 2
        assertThrows(ValidationException.class, () -> service.confirm(draft.getId(), "R1", SLOT));
        assertStillDraft();
    }

    @Test
    void confirmFailsWhenRoomDoesNotExist() {
        //a missing room is a NotFoundException, not a broken rule
        assertThrows(NotFoundException.class, () -> service.confirm(draft.getId(), "R99", SLOT));
        assertStillDraft();
    }

    @Test
    void cancelFreesRoomAndKeepsResponses() {
        service.confirm(draft.getId(), "R1", SLOT);

        service.cancel(draft.getId(), true);
        assertEquals(EventStatus.CANCELLED, draft.getStatus());
        assertNull(draft.getRoomId());
        assertNull(draft.getSlot());
        assertEquals(Event.PENDING, draft.responseOf("s1"));   //responses are kept on record
    }

    @Test
    void cancelFailsWhenEventIsNotScheduled() {
        //draft was never confirmed, and confirmed is true, so only the status check can reject it
        assertThrows(ValidationException.class, () -> service.cancel(draft.getId(), true));
        assertStillDraft();
    }

    @Test
    void cancelFailsWhenNotConfirmed() {
        service.confirm(draft.getId(), "R1", SLOT);   //scheduled, so only the confirmation check can reject it

        assertThrows(ValidationException.class, () -> service.cancel(draft.getId(), false));
        assertEquals(EventStatus.SCHEDULED, draft.getStatus());
        assertEquals("R1", draft.getRoomId());
        assertEquals(SLOT, draft.getSlot());
    }

    @Test
    void cancelFailsWhenEventDoesNotExist() {
        //a missing event is a NotFoundException, not a broken rule
        assertThrows(NotFoundException.class, () -> service.cancel("EV-999", true));
    }

    @Test
    void cancelledRoomCanBeBookedAgain() {
        service.confirm(draft.getId(), "R1", SLOT);
        service.cancel(draft.getId(), true);

        Event other = service.createDraft(new EventDraftRequest("Other", List.of("s1", "s2", "s3"),
                DAY, DAY, 60, Set.of(RoomFeature.PROJECTOR), 2));
        service.confirm(other.getId(), "R1", SLOT);   //would throw if the cancelled event still held R1
        assertEquals(EventStatus.SCHEDULED, other.getStatus());
    }

    @Test
    void confirmFailsWhenRoomIsClosed() {
        data.getClosures().put("CL1", new RoomClosure("CL1", "R1", SLOT));   //R1 is closed at the slot

        assertThrows(ValidationException.class, () -> service.confirm(draft.getId(), "R1", SLOT));
        assertStillDraft();
    }

    @Test
    void scheduledEventInAClosedRoomNeedsReplan() {
        service.confirm(draft.getId(), "R1", SLOT);                          //scheduled first
        data.getClosures().put("CL1", new RoomClosure("CL1", "R1", SLOT));   //then the room closes

        assertTrue(service.needsReplan(draft));
        assertEquals(EventStatus.SCHEDULED, draft.getStatus());
        assertEquals("R1", draft.getRoomId());
        assertEquals(SLOT, draft.getSlot());
    }

    @Test
    void flagClearsWhenTheClosureIsRemoved() {
        service.confirm(draft.getId(), "R1", SLOT);
        data.getClosures().put("CL1", new RoomClosure("CL1", "R1", SLOT));
        data.getClosures().remove("CL1");                                    //the closure is removed

        assertFalse(service.needsReplan(draft));
    }

    @Test
    void listsOnlyTheScheduledEventsInClosedRooms() {
        service.confirm(draft.getId(), "R1", SLOT);                          //this one will be flagged
        Event other = service.createDraft(new EventDraftRequest("Other", List.of("s1", "s2", "s3"),
                DAY, DAY, 60, Set.of(RoomFeature.PROJECTOR), 2));            //this one stays a DRAFT
        data.getClosures().put("CL1", new RoomClosure("CL1", "R1", SLOT));

        List<Event> flagged = service.eventsNeedingReplan();

        assertEquals(1, flagged.size());
        assertEquals(draft, flagged.get(0));
    }

    @Test
    void oneClosureRemovedWhileAnotherStillOverlapsStaysFlagged() {
        service.confirm(draft.getId(), "R1", SLOT);
        data.getClosures().put("CL1", new RoomClosure("CL1", "R1", SLOT));
        data.getClosures().put("CL2", new RoomClosure("CL2", "R1",
                new TimeInterval(DAY, LocalTime.of(10, 30), LocalTime.of(11, 30))));

        data.getClosures().remove("CL1");   //CL2 still overlaps the event

        assertTrue(service.needsReplan(draft));
    }

    @Test
    void draftAndCancelledEventsAreNeverFlagged() {
        Event other = service.createDraft(new EventDraftRequest("Other", List.of("s1", "s2", "s3"),
                DAY, DAY, 60, Set.of(RoomFeature.PROJECTOR), 2));
        service.confirm(other.getId(), "R1", SLOT);
        service.cancel(other.getId(), true);                                 //other is now CANCELLED
        data.getClosures().put("CL1", new RoomClosure("CL1", "R1", SLOT));

        assertFalse(service.needsReplan(draft));   //still a DRAFT
        assertFalse(service.needsReplan(other));   //CANCELLED
    }

    @Test
    void closureThatOnlyTouchesTheEventDoesNotFlagIt() {
        service.confirm(draft.getId(), "R1", SLOT);   //10:00 to 11:00
        data.getClosures().put("CL1", new RoomClosure("CL1", "R1",
                new TimeInterval(DAY, LocalTime.of(11, 0), LocalTime.of(12, 0))));

        assertFalse(service.needsReplan(draft));
    }
}