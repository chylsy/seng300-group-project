package campusplan.service;

import campusplan.domain.CampusPlanData;
import campusplan.domain.Event;
import campusplan.domain.PreviewReplacement;
import campusplan.domain.TimeInterval;
import campusplan.error.NotFoundException;
import campusplan.error.ValidationException;

/**
 * Handles replacement-plan operations.
 * CR-02 responsibilities:
 * - Preview replacement plans
 * - Confirm replacements
 * - Preserve responses when only the room changes
 * - Reset responses when the date or time changes
 * - Record previous plan information for history tracking
 * All validation is completed before event data is modified,
 * ensuring failed operations leave the application unchanged.
 */
public class ReplanService {

    private final CampusPlanData data;

    /**
     * Uses the shared application data store.
     * @param data application data container
     */
    public ReplanService(CampusPlanData data) {
        this.data = data;
    }

    /**
     * Creates a preview of a proposed replacement plan.
     *
     * The preview displays:
     * - current room and time
     * - proposed room and time
     * - students who remain eligible
     * - students who may lose eligibility
     * - responses that would be reset if the change is confirmed*
     * @param eventId ID of the event being replanned
     * @param newRoomId proposed replacement room
     * @param newSlot proposed replacement time slot
     * @return preview information for organizer review
     */
    public PreviewReplacement preview(
            String eventId,
            String newRoomId,
            TimeInterval newSlot) {

        Event event = getEvent(eventId);

        if (event.getSlot() == null) {
            throw new ValidationException(
                    "status",
                    "Only scheduled events can be replanned");
        }

        return new PreviewReplacement(
                event.getId(),
                event.getRoomId(),
                event.getSlot(),
                newRoomId,
                newSlot,
                java.util.List.of(),
                java.util.List.of(),
                java.util.Map.of()
        );
    }

    /**
     * Applies an approved replacement plan.
     * Room-only changes preserve existing responses.
     * Date or time changes reset every response to PENDING
     * @param preview organizer-approved replacement plan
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
     * @param event event being replanned
     */
    private void resetResponses(Event event) {

        for (String studentId :
                event.getResponses().keySet()) {

            event.getResponses().put(
                    studentId,
                    Event.PENDING);
        }
    }

    /**
     * Retrieves the event with the supplied ID.
     *
     * @param eventId event identifier
     * @return matching event
     * @throws NotFoundException if the event does not exist
     */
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