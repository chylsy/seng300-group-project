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
import campusplan.domain.RoomClosure;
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

    /** Missing storage starts empty and offers the documented seed-data load. */
    private void offerSeedIfEmpty() {

        if (!storage.getData().isEmpty()) {

            System.out.println("Loaded saved data from " + DATA_FILE + ".");
            return;
        }

        System.out.println("No saved data found.");
        System.out.print("Load sample data from " + SEED_FILE + "? (y/n): ");
        if (scanner.nextLine().trim().equalsIgnoreCase("y")) {

            try {

                storage.loadSeed(SEED_FILE);
                System.out.println("Sample data loaded.");
            } catch (CampusPlanException e) {

                System.out.println("Could not load sample data: " + e.getMessage());
            }
        }
    }

    public void run() {
        boolean running = true;

        while (running) {
            displayMenu();

            System.out.print("Select an option: ");
            String choice = scanner.nextLine().trim();

            try {
                switch (choice) {
                    case "1":
                        manageStudents();
                        break;
                    case "2":
                        viewRooms();
                        break;
                    case "3":
                        manageAvailability();
                        break;
                    case "4":
                        manageDraftEvents();
                        break;
                    case "6":
                        manageEventRoster();
                        break;
                    case "7":
                        manageClosures();
                        break;
                    case "5":
                        saveData();
                        break;
                    case "u":
                        System.out.println(history.undo() ? "Change undone." : "Nothing to undo.");
                        break;
                    case "r":
                        System.out.println(history.redo() ? "Change reapplied." : "Nothing to redo.");
                        break;
                    case "0":
                        running = false;
                        offerSaveOnExit();
                        System.out.println("Exiting CampusPlan.");
                        break;
                    default:
                        System.out.println("Invalid option. Try again.");
                }
            } catch (CampusPlanException e) {
                // Safety net: a rejected operation prints its message instead of crashing.
                System.out.println("Error: " + e.getMessage());
            }
        }
    }

    private void displayMenu() {
        System.out.println("\n=== CampusPlan ===");
        System.out.println("1. Manage students");
        System.out.println("2. View rooms");
        System.out.println("3. Manage availability");
        System.out.println("4. Manage draft events");
        System.out.println("6. Event list and roster (FR-07)");
        System.out.println("7. Manage room closures");
        System.out.println("5. Save data");
        System.out.println("u. Undo last change");
        System.out.println("r. Redo last undone change");
        System.out.println("0. Exit");
    }

    // ==================== STUDENTS ====================

    private void manageStudents() {
        boolean managing = true;

        while (managing) {
            System.out.println("\n=== Student Management ===");
            System.out.println("1. Create student");
            System.out.println("2. View all students");
            System.out.println("3. Search students");
            System.out.println("4. Edit student");
            System.out.println("5. Find student by ID");
            System.out.println("0. Back to main menu");
            System.out.print("Select an option: ");

            String choice = scanner.nextLine().trim();

            switch (choice) {
                case "1":
                    createStudent();
                    break;
                case "2":
                    viewStudents();
                    break;
                case "3":
                    searchStudents();
                    break;
                case "4":
                    editStudent();
                    break;
                case "5":
                    findStudent();
                    break;
                case "0":
                    managing = false;
                    break;
                default:
                    System.out.println("Invalid option. Try again.");
            }
        }
    }

    private void createStudent() {
        try {
            System.out.print("Enter student name: ");
            String name = scanner.nextLine();

            System.out.print("Enter student email: ");
            String email = scanner.nextLine();

            Student student = history.run("Create student", () -> studentService.create(name, email));

            System.out.println("Student created successfully:");
            System.out.println(student);
        } catch (DuplicateEmailException | IllegalArgumentException e) {
            System.out.println("Could not create student: " + e.getMessage());
        }
    }

    private void viewStudents() {
        List<Student> students = studentService.listAll();

        System.out.println("\n=== All Students ===");

        if (students.isEmpty()) {
            System.out.println("No students found.");
            return;
        }

        for (Student student : students) {
            System.out.println(student);
        }
    }

    private void searchStudents() {
        System.out.print("Enter a name or email to search: ");
        String text = scanner.nextLine();

        List<Student> students = studentService.search(text);

        System.out.println("\n=== Search Results ===");

        if (students.isEmpty()) {
            System.out.println("No matching students found.");
            return;
        }

        for (Student student : students) {
            System.out.println(student);
        }
    }

    private void editStudent() {
        try {
            System.out.print("Enter student ID: ");
            String id = scanner.nextLine();

            System.out.print("Enter new name: ");
            String name = scanner.nextLine();

            System.out.print("Enter new email: ");
            String email = scanner.nextLine();

            Student student = history.run("Edit student", () -> studentService.edit(id, name, email));

            System.out.println("Student updated successfully:");
            System.out.println(student);
        } catch (DuplicateEmailException | NotFoundException | IllegalArgumentException e) {
            System.out.println("Could not edit student: " + e.getMessage());
        }
    }

    private void findStudent() {
        try {
            System.out.print("Enter student ID: ");
            String id = scanner.nextLine();

            Student student = studentService.get(id);
            System.out.println(student);
        } catch (NotFoundException e) {
            System.out.println("Could not find student: " + e.getMessage());
        }
    }

    // ==================== ROOMS ====================

    private void viewRooms() {
        boolean viewing = true;

        while (viewing) {
            System.out.println("\n=== Room Catalogue ===");
            System.out.println("1. View all rooms");
            System.out.println("2. Filter rooms by minimum capacity");
            System.out.println("3. Filter rooms by capacity and features");
            System.out.println("0. Back to main menu");
            System.out.print("Select an option: ");

            String choice = scanner.nextLine().trim();

            switch (choice) {
                case "1":
                    displayRooms(roomCatalogService.listAll());
                    break;
                case "2":
                    filterRoomsByCapacity();
                    break;
                case "3":
                    filterRoomsByCapacityAndFeatures();
                    break;
                case "0":
                    viewing = false;
                    break;
                default:
                    System.out.println("Invalid option. Try again.");
            }
        }
    }

    private void filterRoomsByCapacity() {
        try {
            System.out.print("Enter minimum capacity: ");
            int minCapacity = Integer.parseInt(scanner.nextLine().trim());

            displayRooms(roomCatalogService.filter(minCapacity, Set.of()));
        } catch (NumberFormatException e) {
            System.out.println("Please enter a valid whole number.");
        } catch (IllegalArgumentException e) {
            System.out.println("Invalid capacity: " + e.getMessage());
        }
    }

    private void filterRoomsByCapacityAndFeatures() {
        try {
            System.out.print("Enter minimum capacity: ");
            int minCapacity = Integer.parseInt(scanner.nextLine().trim());

            System.out.println("\nAvailable room features:");
            for (RoomFeature feature : RoomFeature.values()) {
                System.out.println("- " + feature);
            }

            System.out.println("Enter required features separated by commas.");
            System.out.println("Leave blank for no feature filter.");
            System.out.print("Features: ");

            Set<RoomFeature> requiredFeatures = readRoomFeatures(scanner.nextLine().trim());

            displayRooms(
                    roomCatalogService.filter(minCapacity, requiredFeatures));
        } catch (NumberFormatException e) {
            System.out.println("Please enter a valid whole number for capacity.");
        } catch (IllegalArgumentException e) {
            System.out.println("Invalid input: " + e.getMessage());
        }
    }

    private Set<RoomFeature> readRoomFeatures(String input) {
        Set<RoomFeature> features = EnumSet.noneOf(RoomFeature.class);

        if (!input.isBlank()) {
            for (String featureName : input.split(",")) {
                features.add(
                        RoomFeature.valueOf(featureName.trim().toUpperCase()));
            }
        }

        return features;
    }

    private void displayRooms(List<Room> rooms) {
        System.out.println("\n=== Rooms ===");

        if (rooms.isEmpty()) {
            System.out.println("No rooms found matching your criteria.");
            return;
        }

        for (Room room : rooms) {
            System.out.println(room);
        }
    }

    // ==================== ROOM CLOSURES ====================
    private void manageClosures(){
        boolean managing =true;
        while (managing) {
            System.out.println("\n=== Manage Room Closures ===");
            System.out.println("1. Add closure");
            System.out.println("2. Remove closure");
            System.out.println("3. List closures");
            System.out.println("0. Back to main menu");
            System.out.print("Select an option: ");
            switch (scanner.nextLine().trim()) {
                case "1":
                    addClosure();
                    break;
                case "2":
                    removeClosure();
                    break;
                case "3":
                    listClosures();
                    break;
                case "0":
                    managing=false;
                    break;
                default: System.out.println("Invalid option. Try again.");
            }
        }
    }

    private void addClosure() {
        try {
            System.out.print("Enter room ID: ");
            String roomId=scanner.nextLine().trim();
            TimeInterval interval=readTimeInterval();
            RoomClosure closure = history.run("Add closure",() -> closureService.addClosure(roomId, interval));
            System.out.println("Closure added: " + describeClosure(closure));
        }
        catch (IllegalArgumentException|CampusPlanException e){
            System.out.println("Could not add closure: "+e.getMessage());
        }
    }

    private void removeClosure() {
        try {
            System.out.print("Enter closure ID: ");
            String id=scanner.nextLine().trim();
            history.run("Remove closure",() -> closureService.removeClosure(id));
            System.out.println("Closure removed.");
        }
        catch (CampusPlanException e){
            System.out.println("Could not remove closure: "+e.getMessage());
        }
    }

    private void listClosures() {
        List<RoomClosure> closures=closureService.listAll();
        System.out.println("\n=== Room Closures ===");
        if (closures.isEmpty()){
            System.out.println("No closures recorded.");
            return;
        }
        for (RoomClosure c:closures){
            System.out.println(describeClosure(c));
        }
    }

    private String describeClosure(RoomClosure c){
        return c.getId()+" | room " +c.getRoomId()+ " | "+describeSlot(c.getInterval());
    }


    // ==================== AVAILABILITY ====================

    private void manageAvailability() {
        boolean managing = true;

        while (managing) {
            System.out.println("\n=== Manage Availability ===");
            System.out.println("1. Add availability");
            System.out.println("2. Remove availability");
            System.out.println("3. Check availability for a time interval");
            System.out.println("0. Back to main menu");
            System.out.print("Select an option: ");

            String choice = scanner.nextLine().trim();

            switch (choice) {
                case "1":
                    addAvailability();
                    break;
                case "2":
                    removeAvailability();
                    break;
                case "3":
                    checkAvailability();
                    break;
                case "0":
                    managing = false;
                    break;
                default:
                    System.out.println("Invalid option. Try again.");
            }
        }
    }

    private void addAvailability() {
        try {
            System.out.print("Enter student ID: ");
            String studentId = scanner.nextLine().trim();

            studentService.get(studentId);
            TimeInterval interval = readTimeInterval();

            history.run("Add availability", () -> availabilityService.addAvailability(studentId, interval));

            System.out.println("Availability added successfully.");
        } catch (IllegalArgumentException | NotFoundException | ValidationException e) {
            System.out.println("Could not add availability: " + e.getMessage());
        }
    }

    private void removeAvailability() {
        try {
            System.out.print("Enter student ID: ");
            String studentId = scanner.nextLine().trim();

            studentService.get(studentId);
            TimeInterval interval = readTimeInterval();

            history.run("Remove availability", () -> availabilityService.removeAvailability(studentId, interval));

            System.out.println("Availability removed successfully.");
        } catch (IllegalArgumentException | NotFoundException | ValidationException e) {
            System.out.println("Could not remove availability: " + e.getMessage());
        }
    }

    private void checkAvailability() {
        try {
            System.out.print("Enter student ID: ");
            String studentId = scanner.nextLine().trim();

            studentService.get(studentId);
            TimeInterval interval = readTimeInterval();

            boolean available = availabilityService.isAvailable(studentId, interval);

            if (available) {
                System.out.println("The student is available for this interval.");
            } else {
                System.out.println("The student is not available for this interval.");
            }
        } catch (IllegalArgumentException | NotFoundException | ValidationException e) {
            System.out.println("Could not check availability: " + e.getMessage());
        }
    }

    private TimeInterval readTimeInterval() {
        try {
            System.out.print("Enter date (YYYY-MM-DD): ");
            LocalDate date = LocalDate.parse(scanner.nextLine().trim());

            System.out.print("Enter start time (HH:MM): ");
            LocalTime start = LocalTime.parse(scanner.nextLine().trim());

            System.out.print("Enter end time (HH:MM): ");
            LocalTime end = LocalTime.parse(scanner.nextLine().trim());

            if (!end.isAfter(start)) {
                throw new IllegalArgumentException(
                        "End time must be after start time.");
            }

            return new TimeInterval(date, start, end);

        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException(
                    "Invalid date or time. Use YYYY-MM-DD for the date and HH:MM for times.");
        }
    }

    // ==================== DRAFT EVENTS ====================

    private void manageDraftEvents() {
        boolean managing = true;

        while (managing) {
            System.out.println("\n=== Manage Draft Events ===");
            System.out.println("1. Create draft event");
            System.out.println("2. View all events");
            System.out.println("3. Find event by ID");
            System.out.println("4. Edit draft event");
            System.out.println("5. Get scheduling suggestions");
            System.out.println("6. Confirm event (choose room and time)");
            System.out.println("7. Cancel event");
            System.out.println("h. View rescheduling history");
            System.out.println("8. Record attendance response");
            System.out.println("9. View responses");
            System.out.println("10. View events needing replan");
            System.out.println("11. Replan a scheduled event");
            System.out.println("0. Back to main menu");
            System.out.print("Select an option: ");

            String choice = scanner.nextLine().trim();

            switch (choice) {
                case "1":
                    createDraftEvent();
                    break;
                case "2":
                    viewEvents();
                    break;
                case "3":
                    findEvent();
                    break;
                case "4":
                    editDraftEvent();
                    break;
                case "5":
                    showSuggestions();
                    break;
                case "6":
                    confirmEvent();
                    break;
                case "7":
                    cancelEvent();
                    break;
                case "h":
                    showReschedulingHistory();
                    break;
                case "8":
                    recordResponse();
                    break;

                case "9":
                    viewResponses();
                    break;
                case "10":
                    viewEventsNeedingReplan();
                    break;
                case "11":
                    replanEvent();
                    break;
                case "0":
                    managing = false;
                    break;
                default:
                    System.out.println("Invalid option. Try again.");
            }
        }
    }

    private void createDraftEvent() {
        try {
            EventDraftRequest request = readEventDraftRequest();
            Event event = history.run("Create draft", () -> eventPlanningService.createDraft(request));

            System.out.println("Draft event created successfully:");
            displayEvent(event);
        } catch (RuntimeException e) {
            System.out.println("Could not create draft event: " + e.getMessage());
        }
    }

    private void viewEvents() {
        List<Event> events = eventPlanningService.listAll();

        System.out.println("\n=== Events ===");

        if (events.isEmpty()) {
            System.out.println("No events found.");
            return;
        }

        for (Event event : events) {
            displayEvent(event);
        }
    }

    private void findEvent() {
        System.out.print("Enter event ID (for example, EV-001): ");
        String id = scanner.nextLine().trim();

        try {
            displayEvent(eventPlanningService.get(id));
        } catch (RuntimeException e) {
            System.out.println("Could not find event: " + e.getMessage());
        }
    }

    private void editDraftEvent() {
        System.out.print("Enter the ID of the draft event to edit: ");
        String id = scanner.nextLine().trim();

        try {
            Event existingEvent = eventPlanningService.get(id);

            System.out.println("Current event:");
            displayEvent(existingEvent);
            System.out.println("\nEnter the updated event details.");

            EventDraftRequest request = readEventDraftRequest();
            Event updatedEvent = history.run("Edit draft", () -> eventPlanningService.editDraft(id, request));

            System.out.println("Draft event updated successfully:");
            displayEvent(updatedEvent);
        } catch (RuntimeException e) {
            System.out.println("Could not edit draft event: " + e.getMessage());
        }
    }
    private void showReschedulingHistory() {
        System.out.print("Event ID: ");
        String eventId = scanner.nextLine().trim();
        try {
            Event event = eventPlanningService.get(eventId);
            List<ReschedulingRecord> plans = event.getReschedulingHistory();
            if (plans.isEmpty()) {
                System.out.println("No rescheduling history.");
                return;
            }
            for (ReschedulingRecord plan : plans) {
                System.out.println("Previous plan: " + plan.roomId() + ", " + describeSlot(plan.slot()));
                for (String id : event.getInviteeIds()) {
                    System.out.println("  " + describeStudent(id) + ": " + plan.responses().get(id));
                }
            }
        } catch (CampusPlanException e) {
            System.out.println("Could not view history: " + e.getMessage());
        }
    }


    private void showSuggestions() {
        System.out.print("Enter the ID of the event to get suggestions for: ");
        String id = scanner.nextLine().trim();

        try {
            SuggestionResult result = schedulingService.suggest(id);
            List<Suggestion> top = result.getTop();

            System.out.println("\n=== Suggestions for " + id + " ===");
            if (top.isEmpty()) {
                System.out.println("No suggestion meets the room and attendance requirements.");
            }

            int number = 1;
            for (Suggestion s : top) {
                System.out.println("\n" + number++ + ". Room " + s.getRoomId() + ", " + describeSlot(s.getSlot()));
                System.out.println("   Eligible (" + s.getEligibleIds().size() + "): "
                        + describeStudents(s.getEligibleIds()));
                if (s.getIneligibleReasons().isEmpty()) {
                    System.out.println("   Ineligible: none");
                } else {
                    System.out.println("   Ineligible:");
                    s.getIneligibleReasons().forEach((studentId, reason) -> System.out
                            .println("   - " + describeStudent(studentId) + ": " + reason));
                }
            }

            System.out.println("\nRejected for room constraints: " + result.getRejectedForRoom());
            System.out.println("Rejected for insufficient attendance: " + result.getRejectedForAttendance());
        } catch (CampusPlanException e) {
            System.out.println("Could not get suggestions: " + e.getMessage());
        }
    }
    // CR02: preview of a replacement plan before confirmation
    private void replanEvent() {
        System.out.print("Enter the ID of the scheduled event to replan: ");
        String id = scanner.nextLine().trim();

        try {
            SuggestionResult result = schedulingService.suggestReplacements(id);
            List<Suggestion> top = result.getTop();

            System.out.println("\n=== Replacement options for " + id + " ===");
            if (top.isEmpty()) {
                System.out.println("No other room and time meets the room and attendance requirements.");
                System.out.println("REJECTED: room constraints: " + result.getRejectedForRoom());
                System.out.println("REJECTED: insufficient attendance: " + result.getRejectedForAttendance());
                keepOrCancel(id);
                return;
            }

            int number = 1;
            for (Suggestion s : top) {
                printSuggestion(number++, s);
            }
            System.out.println("\nREJECTED: room constraints: " + result.getRejectedForRoom());
            System.out.println("REJECTED: insufficient attendance: " + result.getRejectedForAttendance());

            int pick = readInteger("\nChoose an option to preview (1-" + top.size() + "), or 0 to go back: ");
            if (pick == 0) {
                System.out.println("Nothing was changed.");
                return;
            }
            if (pick < 1 || pick > top.size()) {
                System.out.println("INVALID OPTION: nothing is changed.");
                return;
            }

            Suggestion chosen = top.get(pick - 1);
            PreviewReplacement preview =
                    schedulingService.replacementPreview(id, chosen.getRoomId(), chosen.getSlot());
            printPreview(preview);

            System.out.print("\nConfirm this replacement? (y/n): ");
            if (scanner.nextLine().trim().equalsIgnoreCase("y")) {

                history.run("Confirm replacement", () ->
                        eventPlanningService.confirmReplacement(id, chosen.getRoomId(), chosen.getSlot()));
                System.out.println("Replacement confirmed. Use u/r on the main menu to undo or redo.");
            } else {
                System.out.println("Preview CANCELLED. Nothing was changed.");
            }
        } catch (RuntimeException e) {
            System.out.println("could not replan event: " + e.getMessage());
        }
    }

    // if no replacement is valid
    private void keepOrCancel(String id) {
        System.out.println("\n1. Keep the event as it is");
        System.out.println("2. Cancel event");
        System.out.print("Select an option: ");
        if (!scanner.nextLine().trim().equals("2")) {
            System.out.println("The event is kept unchanged.");
            return;
        }
        System.out.print("Cancel this event? (y/n): ");
        boolean confirmed = scanner.nextLine().trim().equalsIgnoreCase("y");
        Event event = history.run("Cancel event", () -> eventPlanningService.cancel(id, confirmed));
        System.out.println("Event cancelled successfully:");
        displayEvent(event);
    }

    private void printSuggestion(int number, Suggestion s) {
        System.out.println("\n" + number + ". Room " + s.getRoomId() + ", " + describeSlot(s.getSlot()));
        System.out.println("   Eligible (" + s.getEligibleIds().size() + "): " + describeStudents(s.getEligibleIds()));
        if (s.getIneligibleReasons().isEmpty()) {
            System.out.println("   Ineligible: none");
        } else {
            System.out.println("   Ineligible:");
            s.getIneligibleReasons().forEach((studentId, reason) ->
                    System.out.println("   - " + describeStudent(studentId) + ": " + reason));
        }
    }

    private void printPreview(PreviewReplacement p) {
        System.out.println("\n---- Replacement preview for " + p.getEventId() + " ----");
        System.out.println("Current:  Room " + p.getOldRoomId() + ", " + describeSlot(p.getOldSlot()));
        System.out.println("Proposed: Room " + p.getNewRoomId() + ", " + describeSlot(p.getNewSlot()));
        System.out.println("Eligible (" + p.getEligibleIds().size() + "): "
                + (p.getEligibleIds().isEmpty() ? "none" : describeStudents(p.getEligibleIds())));
        System.out.println("Losing eligibility: "
                + (p.getLosingEligibilityIds().isEmpty() ? "none" : describeStudents(p.getLosingEligibilityIds())));
        if (!p.isTimeChanged()) {
            System.out.println("Room only change: all responses are kept.");
        } else if (p.getResponsesToReset().isEmpty()) {
            System.out.println("Date or time changes: all responses are PENDING.");
        } else {
            System.out.println("Date or time changes: responses will reset to PENDING:");
            p.getResponsesToReset().forEach((studentId, response) ->
                    System.out.println("   - " + describeStudent(studentId) + ": " + response + " -> PENDING"));
        }
    }


    private String describeStudent(String studentId) {
        try {
            return studentService.get(studentId).getName();
        } catch (NotFoundException e) {
            return studentId;
        }
    }

    private String describeSlot(TimeInterval slot) {
        return slot.getDate() + " " + slot.getStart() + "-" + slot.getEnd();
    }

    private String describeStudents(List<String> studentIds) {
        List<String> names = new ArrayList<>();
        for (String studentId : studentIds) {
            names.add(describeStudent(studentId));
        }
        return String.join(", ", names);
    }

    private void confirmEvent() {
        System.out.print("Enter the ID of the event to confirm: ");
        String id = scanner.nextLine().trim();

        System.out.print("Enter the room ID: ");
        String roomId = scanner.nextLine().trim();

        try {
            TimeInterval slot = readTimeInterval();
            Event event = history.run("Confirm event", () -> eventPlanningService.confirm(id, roomId, slot));
            
            System.out.println("Event confirmed:");
            displayEvent(event);
        } catch (RuntimeException e) {
            System.out.println("Could not confirm event: " + e.getMessage());
        }
    }

    private void cancelEvent() {
        System.out.print("Enter the ID of the event to cancel: ");
        String id = scanner.nextLine().trim();

        try {
            System.out.print("Cancel this event? (y/n): ");
            boolean confirmed = scanner.nextLine().trim().equalsIgnoreCase("y");

            Event event = history.run("Cancel event", () -> eventPlanningService.cancel(id, confirmed));

            System.out.println("Event cancelled:");
            displayEvent(event);
        } catch (RuntimeException e) {
            System.out.println("Could not cancel event: " + e.getMessage());
        }
    }

    private void recordResponse() {

        try {

            System.out.print("Event ID: ");
            String eventId = scanner.nextLine().trim();

            System.out.print("Student ID: ");
            String studentId = scanner.nextLine().trim();

            System.out.print(
                    "Response (PENDING, ACCEPTED, DECLINED): ");

            String response = scanner.nextLine().trim().toUpperCase();

            history.run("Record attendance response", () -> attendanceService.recordResponse(eventId, studentId, response));
            
            System.out.println(
                    "Response recorded successfully.");

        } catch (RuntimeException e) {
            System.out.println(
                    "Could not record response: "
                            + e.getMessage());
        }
    }

    private void viewResponses() {

        System.out.print("Event ID: ");
        String eventId = scanner.nextLine().trim();

        try {

            Event event = eventPlanningService.get(eventId);

            System.out.println(
                    "\nResponses for "
                            + event.getTitle());

            event.getResponses().forEach(
                    (studentId, response) -> System.out.println(
                            describeStudent(studentId)
                                    + ": "
                                    + response));

        } catch (RuntimeException e) {
            System.out.println(
                    "Could not view responses: "
                            + e.getMessage());
        }
    }

    private EventDraftRequest readEventDraftRequest() {
        System.out.print("Enter event title: ");
        String title = scanner.nextLine().trim();

        System.out.println("Enter invitee student IDs separated by commas.");
        System.out.print("Invitee IDs: ");
        String inviteeInput = scanner.nextLine().trim();

        List<String> inviteeIds = new ArrayList<>();

        if (!inviteeInput.isBlank()) {
            for (String id : inviteeInput.split(",")) {
                String trimmedId = id.trim();

                if (!trimmedId.isEmpty()) {
                    inviteeIds.add(trimmedId);
                }
            }
        }

        LocalDate windowStart = readDate("Enter event window start date (YYYY-MM-DD): ");

        LocalDate windowEnd = readDate("Enter event window end date (YYYY-MM-DD): ");

        int durationMinutes = readInteger(
                "Enter duration in minutes (30-180, in 30-minute increments): ");

        System.out.println("\nAvailable room features:");
        for (RoomFeature feature : RoomFeature.values()) {
            System.out.println("- " + feature);
        }

        System.out.println(
                "Enter required features separated by commas, or leave blank for none.");
        System.out.print("Required features: ");

        Set<RoomFeature> requiredFeatures = readRoomFeatures(scanner.nextLine().trim());

        int minAttendance = readInteger("Enter minimum attendance: ");

        return new EventDraftRequest(
                title,
                inviteeIds,
                windowStart,
                windowEnd,
                durationMinutes,
                requiredFeatures,
                minAttendance);
    }

    private LocalDate readDate(String prompt) {
        System.out.print(prompt);

        try {
            return LocalDate.parse(scanner.nextLine().trim());
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException(
                    "Invalid date. Use YYYY-MM-DD.");
        }
    }

    private int readInteger(String prompt) {
        System.out.print(prompt);

        try {
            return Integer.parseInt(scanner.nextLine().trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(
                    "Please enter a valid whole number.");
        }
    }

    private void viewEventsNeedingReplan() {
        List<Event> flagged = eventPlanningService.eventsNeedingReplan();

        System.out.println("\n=== Events needing replan ===");
        if (flagged.isEmpty()) {
            System.out.println("No events need replanning.");
            return;
        }

        for (Event event : flagged) {
            displayEvent(event);
        }
    }

    private void displayEvent(Event event) {
        System.out.println("\nEvent ID: " + event.getId());
        System.out.println("Title: " + event.getTitle());
        System.out.println("Status: " + event.getStatus());
        System.out.println("Invitee IDs: " + event.getInviteeIds());
        System.out.println(
                "Date window: " + event.getWindowStart()
                        + " to " + event.getWindowEnd());
        System.out.println(
                "Duration: " + event.getDurationMinutes() + " minutes");
        System.out.println(
                "Required room features: " + event.getRequiredFeatures());
        System.out.println(
                "Minimum attendance: " + event.getMinAttendance());
        System.out.println(
                "Room ID: " + (event.getRoomId() == null
                        ? "Not assigned"
                        : event.getRoomId()));
        System.out.println(
                "Scheduled slot: " + (event.getSlot() == null
                        ? "Not scheduled"
                        : event.getSlot()));

        if (eventPlanningService.needsReplan(event)) {
            System.out.println("Replan status: NEEDS_REPLAN (its room is closed at this time)");
        }
    }

    // ==================== EVENT ROSTER (FR-07) ====================

    private void manageEventRoster() {
        boolean managing = true;

        while (managing) {
            System.out.println("\n=== Event List & Roster ===");
            System.out.println("1. List all events");
            System.out.println("2. List events by status");
            System.out.println("3. Show event details");
            System.out.println("4. Export event roster as CSV");
            System.out.println("0. Back to main menu");
            System.out.print("Select an option: ");

            String choice = scanner.nextLine().trim();

            switch (choice) {
                case "1":
                    listAllEvents();
                    break;
                case "2":
                    listEventsByStatus();
                    break;
                case "3":
                    showEventDetail();
                    break;
                case "4":
                    exportRosterCsv();
                    break;
                case "0":
                    managing = false;
                    break;
                default:
                    System.out.println("Invalid option. Try again.");
            }
        }
    }

    private void listAllEvents() {
        java.util.List<Event> events = eventRosterService.listAll();
        System.out.println("\n=== All Events (sorted by date) ===");
        if (events.isEmpty()) {
            System.out.println("No events found.");
            return;
        }
        for (Event event : events) {
            printEventSummary(event);
        }
    }

    private void listEventsByStatus() {
        System.out.println("Select status: 1=DRAFT  2=SCHEDULED  3=CANCELLED");
        System.out.print("Status: ");
        String choice = scanner.nextLine().trim();
        campusplan.domain.EventStatus status;
        switch (choice) {
            case "1":
                status = campusplan.domain.EventStatus.DRAFT;
                break;
            case "2":
                status = campusplan.domain.EventStatus.SCHEDULED;
                break;
            case "3":
                status = campusplan.domain.EventStatus.CANCELLED;
                break;
            default:
                System.out.println("Invalid status choice.");
                return;
        }
        java.util.List<Event> events = eventRosterService.listByStatus(status);
        System.out.println("\n=== Events with status " + status + " ===");
        if (events.isEmpty()) {
            System.out.println("No events found.");
            return;
        }
        for (Event event : events) {
            printEventSummary(event);
        }
    }

    private void showEventDetail() {
        System.out.print("Enter event ID: ");
        String id = scanner.nextLine().trim();
        try {
            Event event = eventRosterService.get(id);
            displayEvent(event);
            // also print responses
            System.out.println("Responses:");
            if (event.getResponses().isEmpty()) {
                System.out.println("  (none)");
            } else {
                event.getResponses().forEach((sid, resp) -> System.out.println("  " + sid + " -> " + resp));
            }
        } catch (CampusPlanException e) {
            System.out.println("Error: " + e.getMessage());
        }
    }

    private void exportRosterCsv() {
        System.out.print("Enter event ID: ");
        String id = scanner.nextLine().trim();
        try {
            String csv = eventRosterService.exportRosterCsv(id);
            System.out.println("\n--- CSV Roster (copy or redirect to file) ---");
            System.out.print(csv);
            System.out.println("--- End of CSV ---");
        } catch (CampusPlanException e) {
            System.out.println("Error: " + e.getMessage());
        }
    }

    /** Prints a compact one-line summary of an event. */
    private void printEventSummary(Event event) {
        String slot = event.getSlot() == null ? "not scheduled"
                : event.getSlot().getDate() + " "
                        + event.getSlot().getStart() + "-" + event.getSlot().getEnd();
        System.out.printf("  [%s] %s | %s | %s%n",
                event.getId(),
                event.getTitle(),
                event.getStatus(),
                slot);
    }

    // ==================== SAVE ====================

    private void saveData() {
        try {
            storage.save();
            System.out.println("Saved to " + DATA_FILE + ".");
        } catch (CampusPlanException e) {
            System.out.println("Save failed: " + e.getMessage());
            System.out.println("The previous saved file was kept.");
        }
    }

    private void offerSaveOnExit() {
        System.out.print("Save before exiting? (y/n): ");
        if (scanner.nextLine().trim().equalsIgnoreCase("y")) {
            saveData();
        }
    }
}
