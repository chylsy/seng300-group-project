package campusplan;

import static org.junit.jupiter.api.Assertions.*;

import campusplan.command.CommandHistory;
import campusplan.domain.CampusPlanData;
import campusplan.domain.Event;
import campusplan.domain.EventDraftRequest;
import campusplan.domain.EventStatus;
import campusplan.domain.Room;
import campusplan.domain.RoomClosure;
import campusplan.domain.Student;
import campusplan.domain.TimeInterval;
import campusplan.domain.UuidIdGenerator;
import campusplan.error.NotFoundException;
import campusplan.error.ValidationException;
import campusplan.service.ClosureService;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ClosureServiceTest {
    private static final LocalDate DAY = LocalDate.of(2026, 12, 7);
    private CampusPlanData data;
    private ClosureService service;

    private static TimeInterval at(int from, int to) {
        return new TimeInterval(DAY, LocalTime.of(from, 0), LocalTime.of(to, 0));
    }

    @BeforeEach
    void setUp(){
        data=new CampusPlanData();
        data.getRooms().put("R1", new Room("R1", "Room R1", 10, Set.of()));
        service=new ClosureService(data, new UuidIdGenerator());
    }

    //AC-09-R1
    @Test
    void addedClosureIsStoredAndListed() {
        RoomClosure closure=service.addClosure("R1", at(9, 11));
        assertEquals(1, data.getClosures().size());
        assertEquals(List.of(closure), service.listAll());
        assertEquals("R1", closure.getRoomId());
    }

    //AC-09-R2
    @Test
    void duplicateClosureIsRejectedAndNothingChanges() {
        service.addClosure("R1", at(9, 11));
        assertThrows(ValidationException.class, () -> service.addClosure("R1", at(9, 11)));
        assertEquals(1, data.getClosures().size());
    }

    //AC-09-R3
    @Test
    void overlappingClosuresAreAllowed() {
        service.addClosure("R1", at(9, 11));
        service.addClosure("R1", at(10, 12));
        assertEquals(2, data.getClosures().size());
    }

    //AC-09-R4
    @Test
    void unknownRoomIsRejected() {
        assertThrows(NotFoundException.class, () -> service.addClosure("NOPE", at(9, 11)));
        assertTrue(data.getClosures().isEmpty());
    }

    //AC-09-R5
    @Test
    void slotTouchingAClosureIsNotClosed() {
        service.addClosure("R1", at(14, 15));
        assertFalse(service.isClosed("R1", at(13, 14)));
        assertFalse(service.isClosed("R1", at(15, 16)));
    }

    //AC-09-R6
    @Test
    void overlappingSlotIsClosed() {
        service.addClosure("R1", at(14, 15));
        assertTrue(service.isClosed("R1", at(13, 15)));
        assertTrue(service.isClosed("R1", at(14, 15)));
        assertFalse(service.isClosed("R2", at(14, 15)));   // other room is unaffected
    }

    //AC-09-R7
    @Test
    void overlappingClosuresActAsUnion() {
        RoomClosure first = service.addClosure("R1", at(9, 11));
        service.addClosure("R1", at(10, 12));
        service.removeClosure(first.getId());
        assertTrue(service.isClosed("R1", at(10,11)));
        assertFalse(service.isClosed("R1", at(9,10)));
    }

    //AC-09-R8
    @Test
    void removeClosureWorksAndUnknownIdIsRejected(){
        RoomClosure closure =service.addClosure("R1", at(9, 11));
        service.removeClosure(closure.getId());
        assertTrue(data.getClosures().isEmpty());

        assertThrows(NotFoundException.class, ()-> service.removeClosure(closure.getId()));
        assertThrows(NotFoundException.class,()-> service.removeClosure(null));
    }

    //AC-09-R9
    @Test
    void deepCopyKeepsClosures() {
        service.addClosure("R1", at(9, 11));
        CampusPlanData copy = data.deepCopy();
        assertEquals(1, copy.getClosures().size());
        assertTrue(copy.isRoomClosed("R1", at(10, 11)));
    }

    //AC-09-R10
    @Test
    void addingClosureLeavesScheduledEventAndResponsesUnchanged() {
        data.getStudents().put("S1",new Student("S1", "Ann", "ann@x.com"));
        data.getStudents().put("S2", new Student("S2", "Bob", "bob@x.com"));
        Event event = new Event("E1", new EventDraftRequest("Study", List.of("S1", "S2"), DAY, DAY, 120, Set.of(), 2));
        event.schedule("R1",at(9,11));
        event.getResponses().put("S1",Event.ACCEPTED);
        data.getEvents().put("E1",event);

        service.addClosure("R1", at(9, 11));

        assertEquals(EventStatus.SCHEDULED, event.getStatus());
        assertEquals("R1", event.getRoomId());
        assertEquals(at(9,11).toString(), event.getSlot().toString());
        assertEquals(Event.ACCEPTED, event.getResponses().get("S1"));
        assertEquals(Event.PENDING, event.getResponses().get("S2"));
    }

    //AC-09-R11
    @Test
    void undoAddClosureRemovesItAndRedoRestoresIt() {
        CommandHistory history=new CommandHistory(data);
        history.run("Add closure", ()-> service.addClosure("R1", at(9, 11)));
        assertEquals(1, data.getClosures().size());

        assertTrue(history.undo());
        assertTrue(data.getClosures().isEmpty());

        assertTrue(history.redo());
        assertEquals(1, data.getClosures().size());
        assertTrue(data.isRoomClosed("R1", at(9, 11)));
    }

    //AC-09-R12
    @Test
    void undoRemoveClosureRestoresIt(){
        RoomClosure closure=service.addClosure("R1",at(9, 11));
        CommandHistory history =new CommandHistory(data);
        history.run("Remove closure",()-> service.removeClosure(closure.getId()));
        assertTrue(data.getClosures().isEmpty());

        assertTrue(history.undo());
        assertEquals(1, data.getClosures().size());
        assertTrue(data.isRoomClosed("R1", at(9,11)));
    }

    //AC-09-R13
    @Test
    void failedAddClosureChangesNothing() {
        CommandHistory history = new CommandHistory(data);
        assertThrows(NotFoundException.class, ()-> history.run("Add closure", () -> service.addClosure("NOPE", at(9, 11))));
        assertTrue(data.getClosures().isEmpty());
        assertFalse(history.undo()); //failed operations do not enter history
    }

}