package campusplan;

import campusplan.domain.CampusPlanData;
import campusplan.domain.Event;
import campusplan.domain.EventDraftRequest;
import campusplan.domain.PreviewReplacement;
import campusplan.domain.TimeInterval;
import campusplan.service.ReplanService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ReplanServiceTest {

    private CampusPlanData data;
    private ReplanService service;
    private Event event;

    @BeforeEach
    void setUp() {

        data = new CampusPlanData();

        service =
                new ReplanService(data);

        EventDraftRequest request =
                new EventDraftRequest(
                        "Study Session",
                        List.of("S1", "S2"),
                        LocalDate.of(2026, 12, 1),
                        LocalDate.of(2026, 12, 1),
                        60,
                        Set.of(),
                        2);

        event =
                new Event(
                        "E1",
                        request);

        event.schedule(
                "R1",
                new TimeInterval(
                        LocalDate.of(2026, 12, 1),
                        LocalTime.of(10, 0),
                        LocalTime.of(11, 0)));

        data.getEvents().put(
                event.getId(),
                event);
    }

    @Test
    void previewReturnsCorrectInformation() {

        TimeInterval replacementSlot =
                new TimeInterval(
                        LocalDate.of(2026, 12, 1),
                        LocalTime.of(12, 0),
                        LocalTime.of(13, 0));

        PreviewReplacement preview =
                service.preview(
                        "E1",
                        "R2",
                        replacementSlot);

        assertEquals(
                "E1",
                preview.getEventId());

        assertEquals(
                "R1",
                preview.getOldRoomId());

        assertEquals(
                "R2",
                preview.getNewRoomId());

        assertEquals(
                replacementSlot,
                preview.getNewSlot());
    }

    @Test
    void roomOnlyChangeKeepsResponses() {

        event.getResponses().put(
                "S1",
                Event.ACCEPTED);

        PreviewReplacement preview =
                new PreviewReplacement(
                        "E1",
                        "R1",
                        event.getSlot(),
                        "R2",
                        event.getSlot(),
                        List.of(),
                        List.of(),
                        Map.of());

        service.confirmReplacement(
                preview);

        assertEquals(
                Event.ACCEPTED,
                event.responseOf("S1"));

        assertEquals(
                "R2",
                event.getRoomId());
    }

    @Test
    void timeChangeResetsResponses() {

        event.getResponses().put(
                "S1",
                Event.ACCEPTED);

        TimeInterval newSlot =
                new TimeInterval(
                        LocalDate.of(2026, 12, 1),
                        LocalTime.of(12, 0),
                        LocalTime.of(13, 0));

        PreviewReplacement preview =
                new PreviewReplacement(
                        "E1",
                        "R1",
                        event.getSlot(),
                        "R1",
                        newSlot,
                        List.of(),
                        List.of(),
                        Map.of());

        service.confirmReplacement(
                preview);

        assertEquals(
                Event.PENDING,
                event.responseOf("S1"));
    }

    @Test
    void unknownEventThrowsException() {

        assertThrows(
                campusplan.error.NotFoundException.class,
                () -> service.preview(
                        "BAD_ID",
                        "R1",
                        new TimeInterval(
                                LocalDate.of(2026, 12, 1),
                                LocalTime.of(10, 0),
                                LocalTime.of(11, 0))));
    }
}