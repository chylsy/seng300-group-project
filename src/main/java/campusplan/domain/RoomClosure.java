package campusplan.domain;

import java.util.Objects;

//one period when a room is closed; never changes after creation, so copies can share it
public class RoomClosure{
    private final String id;
    private final String roomId;
    private final TimeInterval interval;

    public RoomClosure(String id, String roomId, TimeInterval interval) {
        this.id =Objects.requireNonNull(id,"id");
        this.roomId=Objects.requireNonNull(roomId,"roomId");
        this.interval=Objects.requireNonNull(interval,"interval");
    }

    public String getId(){
        return id;
    }
    public String getRoomId(){
        return roomId;
    }
    public TimeInterval getInterval() {
        return interval;
    }

    //true if this closure overlaps the slot in that room (touching times do not overlap)
    public boolean blocks(String otherRoomId, TimeInterval slot){
        return roomId.equals(otherRoomId) && interval.overlaps(slot);
    }

    //true if it is the same room, date, start and end
    public boolean sameAs(String otherRoomId, TimeInterval other){
        return roomId.equals(otherRoomId)
                && interval.getDate().equals(other.getDate())
                && interval.getStart().equals(other.getStart())
                && interval.getEnd().equals(other.getEnd());
    }
}