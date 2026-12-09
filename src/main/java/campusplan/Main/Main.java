package campusplan.Main;

import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Scanner;
import java.util.Set;
import campusplan.command.CommandHistory;
import campusplan.domain.CampusPlanData;
import campusplan.domain.Event;
import campusplan.domain.EventDraftRequest;
import campusplan.domain.IdGenerator;
import campusplan.domain.Room;
import campusplan.domain.RoomClosure;
import campusplan.domain.RoomFeature;
import campusplan.domain.PreviewReplacement;
import campusplan.domain.Student;
import campusplan.domain.Suggestion;
import campusplan.domain.SuggestionResult;
import campusplan.domain.TimeInterval;
import campusplan.domain.UuidIdGenerator;
import campusplan.error.CampusPlanException;
import campusplan.error.DuplicateEmailException;
import campusplan.error.NotFoundException;
import campusplan.error.ValidationException;
import campusplan.persistence.JsonDataStore;
import campusplan.service.AvailabilityEligibilityRule;
import campusplan.service.AvailabilityService;
import campusplan.service.EventPlanningService;
import campusplan.service.EventRosterService;
import campusplan.service.RoomCatalogService;
import campusplan.service.SchedulingService;
import campusplan.service.StorageService;
import campusplan.service.StudentService;
import campusplan.service.AttendanceService;
import campusplan.domain.ReschedulingRecord;
import campusplan.service.ClosureService;

public class Main {
    private final CommandHistory history;
    private final Scanner scanner;
    private final StudentService studentService;
    private final RoomCatalogService roomCatalogService;
    private final AvailabilityService availabilityService;
    private final EventPlanningService eventPlanningService;
    private final SchedulingService schedulingService;
    private final AttendanceService attendanceService;
    private final EventRosterService eventRosterService;
    private final ClosureService closureService;

    /** Where the app's data is saved between runs (as per FR-03) */
    private static final Path DATA_FILE = Path.of("data", "campusplan.json");

    /** Sample data offered when there's no saved data yet */
    private static final Path SEED_FILE = Path.of("sample-data", "seed.json");

    private final StorageService storage;

    public Main(CampusPlanData data, IdGenerator ids, StorageService storage) {
        history = new CommandHistory(data);
        scanner = new Scanner(System.in);
        this.storage = storage;
        studentService = new StudentService(data, ids);
        roomCatalogService = new RoomCatalogService(data);
        availabilityService = new AvailabilityService(data);
        eventPlanningService = new EventPlanningService(data);
        schedulingService = new SchedulingService(data, new AvailabilityEligibilityRule(data));
        attendanceService = new AttendanceService(data);
        eventRosterService = new EventRosterService(data);
        closureService = new ClosureService(data, ids);
    }

    public static void main(String[] args) {
        StorageService storage = new StorageService(new JsonDataStore(DATA_FILE));

        CampusPlanData data;
        try {
            data = storage.startApp();
        } catch (CampusPlanException e) {
            // Corrupt or unreadable file: report it and stop, so the file is never
            // overwritten.
            System.out.println("Could not load saved data from " + DATA_FILE + ": " + e.getMessage());
            System.out.println("The file was left unchanged. Fix, move or back it up, then restart.");
            return;
        }

        IdGenerator ids = new UuidIdGenerator();
        Main app = new Main(data, ids, storage);
        app.offerSeedIfEmpty();
        app.run();
    }
