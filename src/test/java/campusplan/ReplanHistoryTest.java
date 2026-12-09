package campusplan;

import campusplan.domain.ReplanHistory;
import campusplan.domain.TimeInterval;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ReplanHistoryTest {

    @Test
    void constructorStoresValues() {

        TimeInterval slot =
                new TimeInterval(
                        LocalDate.of(2026, 12, 1),
                        LocalTime.of(10, 0),
                        LocalTime.of(11, 0));

        Map<String, String> responses =
                Map.of(
                        "S1", "ACCEPTED",
                        "S2", "DECLINED");

        ReplanHistory history =
                new ReplanHistory(
                        "R1",
                        slot,
                        responses);

        assertEquals(
                "R1",
                history.getOldRoomId());

        assertEquals(
                slot,
                history.getOldSlot());

        assertEquals(
                responses,
                history.getOldResponses());
    }

    @Test
    void responsesAreCopied() {

        Map<String, String> responses =
                new java.util.HashMap<>();

        responses.put(
                "S1",
                "ACCEPTED");

        ReplanHistory history =
                new ReplanHistory(
                        "R1",
                        new TimeInterval(
                                LocalDate.of(2026, 12, 1),
                                LocalTime.of(10, 0),
                                LocalTime.of(11, 0)),
                        responses);

        responses.put(
                "S2",
                "DECLINED");

        assertFalse(
                history.getOldResponses()
                        .containsKey("S2"));
    }
}