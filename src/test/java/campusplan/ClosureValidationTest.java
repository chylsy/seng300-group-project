package campusplan;

import static org.junit.jupiter.api.Assertions.*;

import campusplan.domain.CampusPlanData;
import campusplan.domain.Room;
import campusplan.domain.TimeInterval;
import campusplan.domain.UuidIdGenerator;
import campusplan.error.ValidationException;
import campusplan.service.ClosureService;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/* Closures reuse the TimeInterval rules from FR-02 */
class ClosureValidationTest {

    private static final LocalDate DAY = LocalDate.of(2026, 12, 7);
    private CampusPlanData data;
    private ClosureService service;

    @BeforeEach
    void setUp() {

        data = new CampusPlanData();
        data.getRooms().put("R1", new Room("R1", "Room R1", 10, Set.of()));
        service = new ClosureService(data, new UuidIdGenerator());
    }

    /* Closure before opening hours is rejected and NOTHING is stored */
    @Test
    void rejectsClosureBeforeOpening() {

        assertThrows(ValidationException.class, () ->
            service.addClosure("R1", new TimeInterval(DAY, LocalTime.of(7, 0), LocalTime.of(9, 0))));
        assertTrue(data.getClosures().isEmpty());
    }

    /* Closure after closing hours is rejected and NOTHING is stored */
    @Test
    void rejectsClosureAfterClosing() {

        assertThrows(ValidationException.class, () ->
            service.addClosure("R1", new TimeInterval(DAY, LocalTime.of(21, 0), LocalTime.of(22, 30))));
        assertTrue(data.getClosures().isEmpty());
    }

    /* Closure off a 30 minute boundary is rejected */
    @Test
    void rejectsClosureOffHalfHour() {

        assertThrows(ValidationException.class, () ->
            service.addClosure("R1", new TimeInterval(DAY, LocalTime.of(10, 15), LocalTime.of(11, 0))));
        assertTrue(data.getClosures().isEmpty());
    }

    /* Closure where start is after end is rejected */
    @Test
    void rejectsClosureStartAfterEnd() {

        assertThrows(ValidationException.class, () ->
            service.addClosure("R1", new TimeInterval(DAY, LocalTime.of(12, 0), LocalTime.of(11, 0))));
        assertTrue(data.getClosures().isEmpty());
    }

    /* Closures touching opening and closing times are allowed
        Note: 08:00-08:30 and 21:30-22:00 are the edge cases */
    @Test
    void acceptsClosureAtOpeningAndClosingBoundaries() {

        service.addClosure("R1", new TimeInterval(DAY, LocalTime.of(8, 0), LocalTime.of(8, 30)));
        service.addClosure("R1", new TimeInterval(DAY, LocalTime.of(21, 30), LocalTime.of(22, 0)));
        assertEquals(2, data.getClosures().size());
    }
}