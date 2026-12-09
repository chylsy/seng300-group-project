package campusplan;

import campusplan.command.CommandHistory;
import campusplan.domain.CampusPlanData;
import campusplan.domain.Event;
import campusplan.domain.EventDraftRequest;
import campusplan.domain.Room;
import campusplan.domain.Student;
import campusplan.domain.TimeInterval;
import campusplan.error.ValidationException;
import campusplan.persistence.JsonDataStore;
import campusplan.service.AvailabilityEligibilityRule;
import campusplan.service.ClosureService;
import campusplan.service.EventPlanningService;
import campusplan.service.SchedulingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ReplanningHistoryTest {
    private static final LocalDate DAY = LocalDate.of(2026, 12, 8);
    private static final TimeInterval ORIGINAL = slot(10, 11);
    private static final TimeInterval LATER = slot(11, 12);
    private static final Map<String, String> RESPONSES =
            Map.of("S1", Event.ACCEPTED, "S2", Event.DECLINED);
    private static final Map<String, String> PENDING =
            Map.of("S1", Event.PENDING, "S2", Event.PENDING);

    private final CampusPlanData data = new CampusPlanData();
    private final CommandHistory history = new CommandHistory(data);
    private final EventPlanningService planning = new EventPlanningService(data, prefix -> "E1");
    private final ClosureService closures = new ClosureService(data, prefix -> "C1");

    @BeforeEach
    void setUp() {
        for (String id : List.of("R1", "R2")) {
            data.getRooms().put(id, new Room(id, "Room " + id, 4, Set.of()));
        }
        for (String id : List.of("S1", "S2")) {
            data.getStudents().put(id, new Student(id, "Student " + id, id + "@example.test"));
            data.getStudentAvailability(id).add(slot(10, 12));
        }
        planning.createDraft(new EventDraftRequest("Study", List.of("S1", "S2"), DAY, DAY, 60, Set.of(), 2));
        planning.confirm("E1", "R1", ORIGINAL);
        current().getResponses().putAll(RESPONSES);
    }

    @Test
    void timeChangeUndoRedoRestoresWholePlanAndHistory() {
        closures.addClosure("R1", ORIGINAL);
        replace("R2", LATER);
        assertPlan("R2", LATER, PENDING, 1);
        var previous = current().getReschedulingHistory().getFirst();
        assertEquals("R1", previous.roomId());
        assertTrue(previous.slot().sameInterval(ORIGINAL));
        assertEquals(RESPONSES, previous.responses());
        assertThrows(UnsupportedOperationException.class, () -> previous.responses().clear());
        assertThrows(UnsupportedOperationException.class, () -> current().getReschedulingHistory().clear());

        assertTrue(history.undo());
        assertPlan("R1", ORIGINAL, RESPONSES, 0);
        assertTrue(data.isRoomClosed(current().getRoomId(), current().getSlot()));
        assertFalse(history.undo());

        assertTrue(history.redo());
        assertPlan("R2", LATER, PENDING, 1);
        assertEquals(previous, current().getReschedulingHistory().getFirst());
        assertFalse(history.redo());
    }

    @Test
    void roomOnlyRetainsResponsesAndMultipleHistoryEntriesStayOrdered() {
        replace("R2", slot(10, 11));
        assertPlan("R2", ORIGINAL, RESPONSES, 1);
        replace("R2", LATER);
        assertPlan("R2", LATER, PENDING, 2);
        assertEquals(List.of("R1", "R2"), current().getReschedulingHistory().stream()
                .map(plan -> plan.roomId()).toList());

        assertTrue(history.undo());
        assertPlan("R2", ORIGINAL, RESPONSES, 1);
        replace("R1", LATER);
        assertPlan("R1", LATER, PENDING, 2);
        assertFalse(history.redo());
    }

    @Test
    void rejectionLeavesPlanAndRedoAvailable() {
        var scheduling = new SchedulingService(data, new AvailabilityEligibilityRule(data));
        assertTrue(scheduling.suggestReplacements("E1").getTop().stream()
                .anyMatch(option -> option.getRoomId().equals("R2") && option.getSlot().sameInterval(ORIGINAL)));
        replace("R1", LATER);
        assertTrue(history.undo());
        closures.addClosure("R2", ORIGINAL);

        assertThrows(ValidationException.class, () -> replace("R2", ORIGINAL));
        assertPlan("R1", ORIGINAL, RESPONSES, 0);
        assertTrue(history.redo());
        assertPlan("R1", LATER, PENDING, 1);
    }

    @Test
    void replacementSuggestionsOmitCurrentPlanAndClosedRooms() {
        closures.addClosure("R2", ORIGINAL);
        var result = new SchedulingService(data, new AvailabilityEligibilityRule(data)).suggestReplacements("E1");
        assertTrue(result.hasSuggestions());
        assertTrue(result.getTop().stream().noneMatch(option ->
                current().hasPlan(option.getRoomId(), option.getSlot())
                        || data.isRoomClosed(option.getRoomId(), option.getSlot())));
        assertPlan("R1", ORIGINAL, RESPONSES, 0);
    }

    @Test
    void savedHistoryAndCurrentResponsesSurviveRestart(@TempDir Path directory) {
        replace("R2", LATER);
        var store = new JsonDataStore(directory.resolve("data.json"));
        store.save(data);
        var loaded = store.load();
        assertFalse(new CommandHistory(loaded).undo());
        Event event = loaded.getEvents().get("E1");
        assertEquals(PENDING, event.getResponses());
        var previous = event.getReschedulingHistory().getFirst();
        assertEquals("R1", previous.roomId());
        assertTrue(previous.slot().sameInterval(ORIGINAL));
        assertEquals(RESPONSES, previous.responses());
    }

    @Test
    void p2BaselineLoadsWithEmptyReschedulingHistory() {
        var loaded = new JsonDataStore(Path.of("sample-data", "p2-baseline.json")).load();
        Event event = loaded.getEvents().get("EV-001");
        assertEquals("R002", event.getRoomId());
        assertTrue(event.getResponses().containsValue(Event.ACCEPTED));
        assertTrue(event.getReschedulingHistory().isEmpty());
    }

    private void replace(String room, TimeInterval interval) {
        history.run("Confirm replacement", () -> planning.confirmReplacement("E1", room, interval));
    }

    private Event current() {
        return planning.get("E1");
    }

    private void assertPlan(String room, TimeInterval interval, Map<String, String> responses, int entries) {
        assertEquals("E1", current().getId());
        assertEquals(room, current().getRoomId());
        assertTrue(current().getSlot().sameInterval(interval));
        assertEquals(responses, current().getResponses());
        assertEquals(entries, current().getReschedulingHistory().size());
    }

    private static TimeInterval slot(int start, int end) {
        return new TimeInterval(DAY, LocalTime.of(start, 0), LocalTime.of(end, 0));
    }
}
