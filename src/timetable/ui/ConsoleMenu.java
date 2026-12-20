package timetable.ui;

import java.util.ArrayList;
import java.util.Scanner;

import timetable.io.ClassroomRequest;
import timetable.io.DataLoader;
import timetable.io.TimetableExporter;
import timetable.model.Room;
import timetable.model.Session;
import timetable.model.SpecialRequest;
import timetable.model.TimeSlot;
import timetable.scheduling.ConstraintChecker;
import timetable.scheduling.Scheduler;
import timetable.scheduling.Timetable;

/**
 * ConsoleMenu shows the main menu and does what the user chooses.
 * All options (1 to 8 and 0) work now.
 */
public class ConsoleMenu {

    // The folder that contains our input files.
    private static final String DATA_FOLDER = "data";

    // The folder where we save the output files. It is created if it does not exist.
    private static final String OUTPUT_FOLDER = "output";

    private Scanner scanner;             // reads what the user types
    private DataLoader dataLoader;       // reads the files and keeps the loaded data
    private TimetableExporter exporter;  // makes the texts of the timetable and writes files
    private boolean inputEnded;          // true if the keyboard input has ended (no more lines)
    private boolean dataLoaded;          // true after option 1 worked
    private Scheduler scheduler;         // made by option 2 (null before option 2)
    private Timetable timetable;         // the result of option 2 (null before option 2)
    private ConstraintChecker checker;   // the rule checker of the scheduler (null before option 2)

    // Creates the menu. The Scanner reads from the keyboard (System.in).
    public ConsoleMenu() {
        this.scanner = new Scanner(System.in);
        this.dataLoader = new DataLoader(DATA_FOLDER);
        this.exporter = new TimetableExporter();
        this.inputEnded = false;
        this.dataLoaded = false;
        this.scheduler = null;
        this.timetable = null;
        this.checker = null;
    }

    // Runs the menu again and again until the user chooses 0.
    public void start() {
        boolean running = true;

        while (running) {
            printMenu();
            int choice = readNumber("Select an option: ");

            // If there is no more input, we leave the program (like option 0).
            if (inputEnded) {
                System.out.println();
                choice = 0;
            }

            switch (choice) {
                case 1:
                    loadData();
                    break;
                case 2:
                    generateTimetable();
                    break;
                case 3:
                    viewYearTimetable();
                    break;
                case 4:
                    viewScheduledSessions();
                    break;
                case 5:
                    viewUnscheduledSessions();
                    break;
                case 6:
                    modifyAssignment();
                    break;
                case 7:
                    createClassroomRequest();
                    break;
                case 8:
                    saveTimetable();
                    break;
                case 0:
                    System.out.println("Goodbye!");
                    running = false;
                    break;
                default:
                    System.out.println("Invalid choice. Please type a number from 0 to 8.");
                    break;
            }
        }

        scanner.close();
    }

    // ---------- Menu and input ----------

    // Prints the main menu.
    private void printMenu() {
        System.out.println();
        System.out.println("==================================================");
        System.out.println("     DEPARTMENT COURSE TIMETABLE MANAGEMENT SYSTEM");
        System.out.println("                Software Engineering Department");
        System.out.println();
        System.out.println("==================================================");
        System.out.println(" 1. Load input data");
        System.out.println(" 2. Generate timetable automatically");
        System.out.println(" 3. View timetable by year group");
        System.out.println(" 4. View all scheduled sessions");
        System.out.println(" 5. View unscheduled sessions and warnings");
        System.out.println(" 6. Modify / remove an assignment");
        System.out.println(" 7. Generate classroom request email");
        System.out.println(" 8. Save timetable to file");
        System.out.println(" 0. Exit");
        System.out.println();
        System.out.println("--------------------------------------------------");
    }

    // Reads one line from the keyboard and removes the spaces at the start and the end.
    // If the keyboard input has ended (for example the user pressed Ctrl+Z), it returns ""
    // and remembers this in "inputEnded". So the program does not crash.
    private String readLine() {
        if (!scanner.hasNextLine()) {
            inputEnded = true;
            return "";
        }
        return scanner.nextLine().trim();
    }

    // Shows a question and reads a number. Returns -1 if the user did not type a number.
    private int readNumber(String question) {
        System.out.print(question);
        String text = readLine();

        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    // Shows a question and reads an hour. "13:00" and "13" both give 13.
    // Returns -1 if the text is not an hour.
    private int readHour(String question) {
        System.out.print(question);
        String text = readLine();

        String[] parts = text.split(":");
        if (parts.length > 2) {
            return -1;
        }
        if (parts.length == 2 && !parts[1].equals("00")) {
            return -1;   // we only use full hours
        }

        try {
            int hour = Integer.parseInt(parts[0]);
            if (hour < 0) {
                return -1;
            }
            return hour;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    // Shows a question and returns true if the user types "y" (or "Y").
    private boolean askYesNo(String question) {
        System.out.print(question);
        String text = readLine();
        return text.equalsIgnoreCase("y");
    }

    // Prints a message and returns false if the timetable is not made yet (option 2).
    private boolean isTimetableReady() {
        if (timetable == null) {
            System.out.println("Please generate the timetable first (option 2).");
            return false;
        }
        return true;
    }

    // ---------- Option 1 ----------

    // Option 1: reads the input files and shows what was loaded.
    private void loadData() {
        System.out.println();
        System.out.println("=== LOAD INPUT DATA ===");

        boolean loaded = dataLoader.loadAll();

        if (loaded) {
            dataLoaded = true;
            // The old timetable used the old data, so we remove it.
            scheduler = null;
            timetable = null;
            checker = null;
            System.out.println("Reading " + DATA_FOLDER + "/courses.csv ........ "
                    + dataLoader.getCourses().size() + " courses loaded");
            System.out.println("Reading " + DATA_FOLDER + "/instructors.txt .... "
                    + dataLoader.getInstructors().size() + " instructors loaded");
            System.out.println("Reading " + DATA_FOLDER + "/rooms.csv .......... "
                    + dataLoader.getRooms().size() + " rooms loaded");
            printRequestCount();
        }

        // Show all warnings and errors.
        ArrayList<String> warnings = dataLoader.getWarnings();
        if (warnings.size() > 0) {
            System.out.println();
            System.out.println("WARNINGS AND ERRORS:");
            for (int i = 0; i < warnings.size(); i++) {
                System.out.println("   " + warnings.get(i));
            }
        }

        System.out.println();
        if (loaded) {
            System.out.println("Data loaded with " + warnings.size() + " warnings.");
        } else {
            System.out.println("Data was NOT loaded. Please check the files and try again.");
        }
        System.out.println("Press Enter to return to the main menu...");
        readLine();
    }

    // Prints how many special requests were loaded, for example "3 requests loaded (2 mandatory, 1 preferred)".
    private void printRequestCount() {
        ArrayList<SpecialRequest> requests = dataLoader.getRequests();
        int mandatoryCount = 0;
        int preferredCount = 0;

        for (int i = 0; i < requests.size(); i++) {
            if (requests.get(i).isMandatory()) {
                mandatoryCount++;
            } else {
                preferredCount++;
            }
        }

        System.out.println("Reading " + DATA_FOLDER + "/constraints.txt .... " + requests.size()
                + " requests loaded (" + mandatoryCount + " mandatory, " + preferredCount + " preferred)");
    }

    // ---------- Option 2 ----------

    // Option 2: runs the scheduler and shows the result of every session, the warnings and a summary.
    private void generateTimetable() {
        if (!dataLoaded) {
            System.out.println("Please load the input data first (option 1).");
            return;
        }

        scheduler = new Scheduler(dataLoader.getCourses(), dataLoader.getRooms(), dataLoader.getRequests());
        scheduler.generate();
        timetable = scheduler.getTimetable();
        checker = scheduler.getChecker();

        System.out.println();
        System.out.println("=== AUTOMATIC TIMETABLE GENERATION ===");
        ArrayList<Session> sessions = timetable.getSessions();
        for (int i = 0; i < sessions.size(); i++) {
            if (sessions.get(i).isScheduled()) {
                System.out.println("   [OK]   " + sessions.get(i));
            } else {
                System.out.println("   [FAIL] " + sessions.get(i));
            }
        }

        // The soft-constraint warnings.
        ArrayList<String> warnings = checker.findAllWarnings();
        for (int i = 0; i < warnings.size(); i++) {
            System.out.println("   [WARN] " + warnings.get(i));
        }

        System.out.println();
        System.out.println("--------------------------------------------------");
        System.out.println("SUMMARY Total sessions: " + sessions.size()
                + " | Scheduled: " + timetable.getScheduledSessions().size()
                + " | Unscheduled: " + timetable.getUnscheduledSessions().size()
                + " | Warnings: " + warnings.size());
        System.out.println("--------------------------------------------------");
    }

    // ---------- Option 3 ----------

    // Option 3: shows the weekly table of one year group.
    private void viewYearTimetable() {
        if (!isTimetableReady()) {
            return;
        }

        int year = readNumber("Which year group (1-4)? ");
        if (year < 1 || year > 4) {
            System.out.println("Invalid year group. Please type a number from 1 to 4.");
            return;
        }

        System.out.println();
        System.out.println(exporter.makeYearText(timetable, year));
    }

    // ---------- Option 4 ----------

    // Option 4: lists all sessions that have a time and a room.
    private void viewScheduledSessions() {
        if (!isTimetableReady()) {
            return;
        }

        System.out.println();
        System.out.println(exporter.makeScheduledList(timetable));
    }

    // ---------- Option 5 ----------

    // Option 5: lists all sessions that do NOT have a time and a room, and the soft-constraint warnings.
    private void viewUnscheduledSessions() {
        if (!isTimetableReady()) {
            return;
        }

        System.out.println();
        System.out.println(exporter.makeUnscheduledList(timetable));
        System.out.println(exporter.makeWarningList(checker.findAllWarnings()));
    }

    // ---------- Option 6 ----------

    // Option 6: the user chooses a placed session and then moves it or removes it.
    private void modifyAssignment() {
        if (!isTimetableReady()) {
            return;
        }

        System.out.println();
        System.out.println("=== MODIFY / REMOVE AN ASSIGNMENT ===");

        ArrayList<Session> scheduled = timetable.getScheduledSessions();
        if (scheduled.size() == 0) {
            System.out.println("No session is scheduled, so there is nothing to modify.");
            return;
        }

        System.out.println("Scheduled sessions:");
        for (int i = 0; i < scheduled.size(); i++) {
            System.out.println("   " + scheduled.get(i));
        }

        System.out.print("Session to modify: ");
        String sessionId = readLine();
        Session session = timetable.findSession(sessionId);
        if (session == null || !session.isScheduled()) {
            System.out.println("\"" + sessionId + "\" is not in the list of scheduled sessions.");
            return;
        }

        System.out.println("Current assignment: " + session.getTimeSlot() + ", " + session.getRoom().getId());
        System.out.println("What do you want to do?");
        System.out.println(" 1. Move it to a new day, time and room");
        System.out.println(" 2. Remove the assignment");
        System.out.println(" 0. Cancel");
        int action = readNumber("Your choice: ");

        if (action == 1) {
            moveSession(session);
        } else if (action == 2) {
            removeSession(session);
        } else {
            System.out.println("Cancelled. Nothing was changed.");
        }
    }

    // Asks for a new day, time and room, and tries the change. The user can try again after a problem.
    private void moveSession(Session session) {
        boolean tryAgain = true;

        while (tryAgain) {
            System.out.print("New day (Mon-Fri): ");
            String day = TimeSlot.fixDay(readLine());
            int startHour = readHour("New start time (for example 13:00): ");
            System.out.print("New room: ");
            Room newRoom = dataLoader.findRoom(readLine());

            if (TimeSlot.getDayIndex(day) == -1) {
                System.out.println("Invalid day. Please type Mon, Tue, Wed, Thu or Fri.");
            } else if (startHour == -1) {
                System.out.println("Invalid start time. Please type an hour like 13:00.");
            } else if (newRoom == null) {
                System.out.println("Room not found. Please type a room code like B202.");
            } else {
                // The new session has the same length as before.
                TimeSlot newSlot = new TimeSlot(day, startHour, startHour + session.getHours());
                boolean changed = tryChange(session, newSlot, newRoom);
                if (changed) {
                    return;
                }
            }
            tryAgain = askYesNo("Try another option? (y/n): ");
        }
        System.out.println("The current assignment is kept.");
    }

    // Checks a change and applies it if it is allowed. Returns true if the change was applied.
    //
    // How it works:
    //   1. Remember the old time and room.
    //   2. Take the session out of the timetable for a moment, so it cannot clash with itself.
    //   3. Check the HARD rules. If one is broken: put the old time and room back and stop.
    //   4. Check the SOFT rules. If there are warnings: show them and ask the user.
    //   5. Apply the change, or put the old time and room back.
    private boolean tryChange(Session session, TimeSlot newSlot, Room newRoom) {
        // 1. Remember the old assignment.
        TimeSlot oldSlot = session.getTimeSlot();
        Room oldRoom = session.getRoom();

        // 2. Take the session out of the timetable for a moment.
        session.markUnscheduled(Session.NOT_SCHEDULED, "", "");

        // 3. Check the hard rules (the same rules as the automatic scheduling).
        System.out.println("Checking hard constraints...");
        boolean hardOk = checker.checkTimeRules(session, newSlot);
        if (hardOk) {
            hardOk = checker.checkRoomRules(session, newSlot, newRoom);
        }
        if (!hardOk) {
            System.out.println("   [X] " + checker.getProblemCode() + " " + checker.getProblemReason());
            session.assign(oldSlot, oldRoom);   // put the old assignment back
            System.out.println("Modification REJECTED. The current assignment is kept.");
            return false;
        }
        System.out.println("   [OK] All hard constraints satisfied.");

        // 4. Check the soft rules.
        ArrayList<String> warnings = checker.checkSoftRules(session, newSlot, newRoom);
        for (int i = 0; i < warnings.size(); i++) {
            System.out.println("   [!] " + warnings.get(i));
        }
        boolean apply = true;
        if (warnings.size() > 0) {
            apply = askYesNo("Apply the change anyway? (y/n): ");
        }

        // 5. Apply the change, or put the old assignment back.
        if (apply) {
            session.assign(newSlot, newRoom);
            System.out.println("Assignment updated: " + session);
            return true;
        }
        session.assign(oldSlot, oldRoom);
        System.out.println("The change was not applied. The current assignment is kept.");
        return false;
    }

    // Removes the assignment of a session (after the user says yes).
    private void removeSession(Session session) {
        if (askYesNo("Remove " + session.getId() + " from the timetable? (y/n): ")) {
            session.remove();
            System.out.println(session.getId() + " is now REMOVED. You can see it in option 5.");
        } else {
            System.out.println("Nothing was changed.");
        }
    }

    // ---------- Option 7 ----------

    // Option 7: makes an e-mail draft for a session that has NO ROOM.
    private void createClassroomRequest() {
        if (!isTimetableReady()) {
            return;
        }

        System.out.println();
        System.out.println("=== CLASSROOM REQUEST ===");

        // Collect the sessions with the problem type NO ROOM.
        ArrayList<Session> noRoomSessions = new ArrayList<Session>();
        ArrayList<Session> allSessions = timetable.getSessions();
        for (int i = 0; i < allSessions.size(); i++) {
            if (allSessions.get(i).getStatus().equals(Session.NO_ROOM)) {
                noRoomSessions.add(allSessions.get(i));
            }
        }
        if (noRoomSessions.size() == 0) {
            System.out.println("There is no session without a suitable room.");
            return;
        }

        System.out.println("Sessions without a suitable room:");
        for (int i = 0; i < noRoomSessions.size(); i++) {
            Session session = noRoomSessions.get(i);
            System.out.println("   " + (i + 1) + ". " + session.getId() + " (Year " + session.getYearGroup()
                    + ", " + session.getStudentCount() + " students, " + ClassroomRequest.getRoomTypeName(session)
                    + ", " + session.getHours() + " h)");
        }

        int number = readNumber("Select a session: ");
        if (number < 1 || number > noRoomSessions.size()) {
            System.out.println("Invalid number. Please choose a number from the list.");
            return;
        }
        Session session = noRoomSessions.get(number - 1);

        // Find a time where the instructor and the year group are both free.
        TimeSlot suggestedSlot = scheduler.findFreeTimeSlot(session);
        if (suggestedSlot == null) {
            System.out.println("No time found where the year group and the instructor are both free.");
        } else {
            System.out.println("Suggested time (year group and instructor both free): " + suggestedSlot);
        }

        ClassroomRequest request = new ClassroomRequest(session, suggestedSlot);
        System.out.println();
        System.out.println("------------------- EMAIL DRAFT -------------------");
        System.out.println(request.getEmailText());
        System.out.println("---------------------------------------------------");

        if (askYesNo("Save this email to a file? (y/n): ")) {
            boolean saved = exporter.writeTextFile(OUTPUT_FOLDER, request.getFileName(), request.getEmailText());
            if (saved) {
                System.out.println("Saved to " + OUTPUT_FOLDER + "/" + request.getFileName());
            } else {
                System.out.println("Error: the file could not be saved.");
            }
        } else {
            System.out.println("The email was not saved.");
        }
    }

    // ---------- Option 8 ----------

    // Option 8: saves the whole timetable in one text file.
    private void saveTimetable() {
        if (!isTimetableReady()) {
            return;
        }

        boolean saved = exporter.saveSummary(timetable, checker.findAllWarnings(), OUTPUT_FOLDER);
        if (saved) {
            System.out.println("Saved to " + OUTPUT_FOLDER + "/" + TimetableExporter.SUMMARY_FILE_NAME);
        } else {
            System.out.println("Error: the file could not be saved.");
        }
    }
}
