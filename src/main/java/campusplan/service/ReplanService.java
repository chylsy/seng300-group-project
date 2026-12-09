package campusplan.service;

import campusplan.domain.CampusPlanData;
import campusplan.domain.Event;
import campusplan.domain.PreviewReplacement;
import campusplan.error.NotFoundException;
import campusplan.error.ValidationException;

public class ReplanService {

    private final CampusPlanData data;

    public ReplanService(CampusPlanData data) {
        this.data = data;
    }

    /**
     * Applies an approved replacement plan.
     */
    public void confirmReplacement(
            PreviewReplacement preview) {

        Event event =
                getEvent(preview.getEventId());

        event.reschedule(
                preview.getNewRoomId(),
                preview.getNewSlot());

        if (preview.isTimeChanged()) {
            resetResponses(event);
        }
    }

    /**
     * Resets all responses to PENDING after a
     * date or time change.
     */
    private void resetResponses(Event event) {

        for (String studentId :
                event.getResponses().keySet()) {

            event.getResponses().put(
                    studentId,
                    Event.PENDING);
        }
    }

    private Event getEvent(String eventId) {

        Event event =
                data.getEvents().get(eventId);

        if (event == null) {
            throw new NotFoundException(
                    "Event",
                    eventId);
        }

        return event;
    }
}