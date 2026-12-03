package campusplan.service;

import campusplan.domain.CampusPlanData;
import campusplan.domain.IdGenerator;
import campusplan.domain.RoomClosure;
import campusplan.domain.TimeInterval;
import campusplan.error.NotFoundException;
import campusplan.error.ValidationException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

//adds, removes and lists room closures
public class ClosureService{
    private final CampusPlanData data;
    private final IdGenerator ids;

    public ClosureService(CampusPlanData data, IdGenerator ids) {
        this.data=Objects.requireNonNull(data,"data");
        this.ids=Objects.requireNonNull(ids,"ids");
    }

    public RoomClosure addClosure(String roomId, TimeInterval interval){
        String id =roomId ==null ?null:roomId.trim();
        if (id==null ||!data.getRooms().containsKey(id)) {
            throw new NotFoundException("Room", roomId);
        }
        validate(id,interval);
        RoomClosure closure = new RoomClosure(ids.next("CL"), id,interval);
        data.getClosures().put(closure.getId(), closure);   //change data last
        return closure;
    }

    public void removeClosure(String closureId) {
        String id=closureId == null ? null :closureId.trim();
        if (id==null ||data.getClosures().remove(id) == null){

            throw new NotFoundException("Closure", closureId);
        }
    }

    public List<RoomClosure> listAll() {
        List<RoomClosure> list = new ArrayList<>();
        for (RoomClosure closure : data.getClosures().values()) {
            list.add(closure);
        }
        list.sort((a, b) -> compareClosures(a, b));
        return list;
    }

    //decides which closure comes first: room, then date, then start time, then id
    private int compareClosures(RoomClosure a,RoomClosure b) {
        int roomResult=a.getRoomId().compareTo(b.getRoomId());
        if (roomResult!=0){
            return roomResult;
        }

        int dateResult=a.getInterval().getDate().compareTo(b.getInterval().getDate());
        if (dateResult!=0){
            return dateResult;
        }

        int startResult = a.getInterval().getStart().compareTo(b.getInterval().getStart());
        if (startResult!=0) {
            return startResult;
        }

        return a.getId().compareTo(b.getId());
    }

    public boolean isClosed(String roomId, TimeInterval slot){
        return data.isRoomClosed(roomId, slot);
    }

    //checks the closure rules without changing anything
    private void validate(String roomId, TimeInterval interval) {
        if (interval==null) {
            throw new ValidationException("interval", "A closure needs a date, start and end time");
        }
        for (RoomClosure existing :data.getClosures().values()) {
            if (existing.sameAs(roomId, interval)) {
                throw new ValidationException("closure", "That room already has this closure");
            }

        }
    }
}