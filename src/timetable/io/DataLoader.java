package timetable.io;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;

import timetable.model.Course;
import timetable.model.Instructor;
import timetable.model.Room;
import timetable.model.SpecialRequest;
import timetable.model.TimeSlot;

/**
 * DataLoader reads the four input files and makes the objects of our program.
 *
 *   instructors.txt -> Instructor objects
 *   rooms.csv       -> Room objects
 *   courses.csv     -> Course objects
 *   constraints.txt -> SpecialRequest objects
 *
 * The loaded objects are kept inside the DataLoader, in simple ArrayLists.
 * If a line has bad data, we do NOT stop the program.
 * We skip that line and save a warning message in the "warnings" list.
 */
public class DataLoader {

    private String dataFolder;                   // the folder with the files, for example "data"
    private ArrayList<Course> courses;           // all loaded courses
    private ArrayList<Instructor> instructors;   // all loaded instructors
    private ArrayList<Room> rooms;               // all loaded rooms
    private ArrayList<SpecialRequest> requests;  // all loaded special requests
    private ArrayList<String> warnings;          // all warning and error messages

    // Creates a new DataLoader. All lists are empty at the start.
    public DataLoader(String dataFolder) {
        this.dataFolder = dataFolder;
        this.courses = new ArrayList<Course>();
        this.instructors = new ArrayList<Instructor>();
        this.rooms = new ArrayList<Room>();
        this.requests = new ArrayList<SpecialRequest>();
        this.warnings = new ArrayList<String>();
    }

    // ---------- Getters ----------

    public ArrayList<Course> getCourses() {
        return courses;
    }

    public ArrayList<Instructor> getInstructors() {
        return instructors;
    }

    public ArrayList<Room> getRooms() {
        return rooms;
    }

    public ArrayList<SpecialRequest> getRequests() {
        return requests;
    }

    public ArrayList<String> getWarnings() {
        return warnings;
    }

    // ---------- Main method ----------

    // Reads all files. Returns true if the data was loaded.
    // Returns false if a required file is missing. In this case, the old data is kept.
    // The order is important: a course needs its instructor, and a request needs
    // its course and its room. So we load instructors and rooms first.
    public boolean loadAll() {
        warnings.clear();

        // Step 1: check that the three required files exist.
        String[] requiredFiles = {"courses.csv", "instructors.txt", "rooms.csv"};
        boolean allFound = true;
        for (int i = 0; i < requiredFiles.length; i++) {
            File file = new File(dataFolder + "/" + requiredFiles[i]);
            if (!file.exists()) {
                warnings.add("ERROR: required file " + dataFolder + "/" + requiredFiles[i] + " was not found");
                allFound = false;
            }
        }
        if (!allFound) {
            return false;
        }

        // Step 2: remove the old data.
        courses.clear();
        instructors.clear();
        rooms.clear();
        requests.clear();

        // Step 3: read the files.
        loadInstructors();
        loadRooms();
        loadCourses();
        checkInstructorCourses();
        loadRequests();
        return true;
    }

    // ---------- Reading the files ----------

    // Reads instructors.txt. Line format: id,name,courses,unavailable,preferred
    // Example: I01,Dr. Kaya,SENG101;SENG203,Mon 09:00-12:00,MORNING
    public void loadInstructors() {
        ArrayList<String> lines = readLines("instructors.txt");
        if (lines == null) {
            return;
        }

        for (int i = 0; i < lines.size(); i++) {
            int lineNumber = i + 1;
            String line = lines.get(i).trim();

            // Skip empty lines and comment lines.
            if (line.equals("") || line.startsWith("#")) {
                continue;
            }

            String[] parts = line.split(",", -1);
            if (parts.length < 2) {
                addWarning("instructors.txt", lineNumber, "incomplete record (id and name are needed)");
                continue;
            }

            String id = parts[0].trim().toUpperCase();
            String name = parts[1].trim();
            String courseText = getPart(parts, 2);
            String unavailableText = getPart(parts, 3);
            String preferred = getPart(parts, 4).toUpperCase();

            if (id.equals("") || name.equals("")) {
                addWarning("instructors.txt", lineNumber, "id or name is empty");
                continue;
            }
            if (findInstructor(id) != null) {
                addWarning("instructors.txt", lineNumber, "duplicate instructor id \"" + id + "\"");
                continue;
            }
            if (preferred.equals("")) {
                preferred = Instructor.NO_PREFERENCE;
            }
            if (!preferred.equals(Instructor.MORNING) && !preferred.equals(Instructor.AFTERNOON)
                    && !preferred.equals(Instructor.NO_PREFERENCE)) {
                addWarning("instructors.txt", lineNumber,
                        "invalid preferred time \"" + preferred + "\" (use MORNING, AFTERNOON or NONE)");
                continue;
            }
            ArrayList<TimeSlot> unavailableSlots = readSlotList(unavailableText);
            if (unavailableSlots == null) {
                addWarning("instructors.txt", lineNumber, "invalid unavailable time \"" + unavailableText + "\"");
                continue;
            }

            // The data is good. Make the instructor.
            Instructor instructor = new Instructor(id, name);
            instructor.setPreferredTime(preferred);
            String[] codes = courseText.split(";");
            for (int j = 0; j < codes.length; j++) {
                String code = codes[j].trim().toUpperCase();
                if (!code.equals("")) {
                    instructor.addCourseCode(code);
                }
            }
            for (int j = 0; j < unavailableSlots.size(); j++) {
                instructor.addUnavailableSlot(unavailableSlots.get(j));
            }
            instructors.add(instructor);
        }
    }

    // Reads rooms.csv. Line format: roomCode,type,capacity,unavailable
    // Example: B202,LABORATORY,50,Fri 09:00-17:00
    public void loadRooms() {
        ArrayList<String> lines = readLines("rooms.csv");
        if (lines == null) {
            return;
        }

        for (int i = 0; i < lines.size(); i++) {
            int lineNumber = i + 1;
            String line = lines.get(i).trim();

            if (line.equals("") || line.startsWith("#")) {
                continue;
            }
            // Skip the header line (the first line with the column names).
            if (lineNumber == 1 && line.toLowerCase().startsWith("roomcode,")) {
                continue;
            }

            String[] parts = line.split(",", -1);
            if (parts.length < 3) {
                addWarning("rooms.csv", lineNumber, "incomplete record (roomCode, type and capacity are needed)");
                continue;
            }

            String id = parts[0].trim().toUpperCase();
            String type = parts[1].trim().toUpperCase();
            int capacity = readInt(parts[2]);
            String unavailableText = getPart(parts, 3);

            if (id.equals("")) {
                addWarning("rooms.csv", lineNumber, "room code is empty");
                continue;
            }
            if (findRoom(id) != null) {
                addWarning("rooms.csv", lineNumber, "duplicate room code \"" + id + "\"");
                continue;
            }
            if (!type.equals(Room.CLASSROOM) && !type.equals(Room.LABORATORY)) {
                addWarning("rooms.csv", lineNumber,
                        "invalid room type \"" + parts[1].trim() + "\" (use CLASSROOM or LABORATORY)");
                continue;
            }
            if (capacity < 1) {
                addWarning("rooms.csv", lineNumber, "invalid value \"" + parts[2].trim() + "\" for capacity");
                continue;
            }
            ArrayList<TimeSlot> unavailableSlots = readSlotList(unavailableText);
            if (unavailableSlots == null) {
                addWarning("rooms.csv", lineNumber, "invalid unavailable time \"" + unavailableText + "\"");
                continue;
            }

            Room room = new Room(id, type, capacity);
            for (int j = 0; j < unavailableSlots.size(); j++) {
                room.addUnavailableSlot(unavailableSlots.get(j));
            }
            rooms.add(room);
        }
    }

    // Reads courses.csv. Line format: code,title,year,instructor,theoryHours,labHours,students
    // Example: SENG101,Introduction to Software Engineering,1,Dr. Kaya,3,2,70
    // The instructor can be written as a name ("Dr. Kaya") or as an id ("I01").
    public void loadCourses() {
        ArrayList<String> lines = readLines("courses.csv");
        if (lines == null) {
            return;
        }

        for (int i = 0; i < lines.size(); i++) {
            int lineNumber = i + 1;
            String line = lines.get(i).trim();

            if (line.equals("") || line.startsWith("#")) {
                continue;
            }
            // Skip the header line.
            if (lineNumber == 1 && line.toLowerCase().startsWith("code,")) {
                continue;
            }

            String[] parts = line.split(",", -1);
            if (parts.length < 7) {
                addWarning("courses.csv", lineNumber, "incomplete record (7 fields are needed)");
                continue;
            }

            String code = parts[0].trim().toUpperCase();
            String title = parts[1].trim();
            int year = readInt(parts[2]);
            Instructor instructor = findInstructor(parts[3].trim());
            int theoryHours = readInt(parts[4]);
            int labHours = readInt(parts[5]);
            int students = readInt(parts[6]);

            if (code.equals("")) {
                addWarning("courses.csv", lineNumber, "course code is empty");
                continue;
            }
            if (findCourse(code) != null) {
                addWarning("courses.csv", lineNumber, "duplicate course code \"" + code + "\"");
                continue;
            }
            if (year < 1 || year > 4) {
                addWarning("courses.csv", lineNumber, "invalid value \"" + parts[2].trim() + "\" for year (use 1-4)");
                continue;
            }
            if (instructor == null) {
                addWarning("courses.csv", lineNumber, "instructor \"" + parts[3].trim() + "\" not found");
                continue;
            }
            if (theoryHours < 0 || theoryHours > 8) {
                addWarning("courses.csv", lineNumber,
                        "invalid value \"" + parts[4].trim() + "\" for theory hours (use 0-8)");
                continue;
            }
            if (labHours < 0 || labHours > 8) {
                addWarning("courses.csv", lineNumber,
                        "invalid value \"" + parts[5].trim() + "\" for lab hours (use 0-8)");
                continue;
            }
            if (theoryHours + labHours == 0) {
                addWarning("courses.csv", lineNumber, "the course has no theory and no lab hours");
                continue;
            }
            if (students < 1) {
                addWarning("courses.csv", lineNumber,
                        "invalid value \"" + parts[6].trim() + "\" for number of students");
                continue;
            }

            courses.add(new Course(code, title, year, instructor, theoryHours, labHours, students));
        }
    }

    // Reads constraints.txt. Line format: PRIORITY | TYPE | TARGET | VALUE | NOTE
    // Example: MANDATORY | FIXED_TIME | SENG301-T | Wed 13:00-16:00 | Wednesday afternoon
    // This file is optional. If it is missing, we only show a warning.
    public void loadRequests() {
        File file = new File(dataFolder + "/constraints.txt");
        if (!file.exists()) {
            warnings.add("Warning: constraints.txt was not found, so there are no special requests");
            return;
        }
        ArrayList<String> lines = readLines("constraints.txt");
        if (lines == null) {
            return;
        }

        for (int i = 0; i < lines.size(); i++) {
            int lineNumber = i + 1;
            String line = lines.get(i).trim();

            if (line.equals("") || line.startsWith("#")) {
                continue;
            }

            String[] parts = line.split("\\|", -1);
            if (parts.length < 4) {
                addWarning("constraints.txt", lineNumber, "incomplete record (PRIORITY | TYPE | TARGET | VALUE)");
                continue;
            }

            String priority = parts[0].trim().toUpperCase();
            String type = parts[1].trim().toUpperCase();
            String target = parts[2].trim().toUpperCase();
            String value = parts[3].trim();
            String note = getPart(parts, 4);

            if (!priority.equals(SpecialRequest.MANDATORY) && !priority.equals(SpecialRequest.PREFERRED)) {
                addWarning("constraints.txt", lineNumber,
                        "invalid priority \"" + parts[0].trim() + "\" (use MANDATORY or PREFERRED)");
                continue;
            }

            SpecialRequest request = new SpecialRequest(priority, type, target);

            if (type.equals(SpecialRequest.FIXED_TIME)) {
                // The target is a session, the value is a time. The time must be as long as the session.
                int hours = getSessionHours(target);
                if (hours == 0) {
                    addWarning("constraints.txt", lineNumber, "session \"" + target + "\" not found");
                    continue;
                }
                TimeSlot slot = readTimeSlot(value);
                if (slot == null) {
                    addWarning("constraints.txt", lineNumber, "invalid time \"" + value + "\"");
                    continue;
                }
                if (slot.getLength() != hours) {
                    addWarning("constraints.txt", lineNumber,
                            "the time is " + slot.getLength() + " hours, but " + target + " needs " + hours + " hours");
                    continue;
                }
                request.setTimeSlot(slot);

            } else if (type.equals(SpecialRequest.REQUIRED_ROOM)) {
                // The target is a session, the value is a room code.
                if (getSessionHours(target) == 0) {
                    addWarning("constraints.txt", lineNumber, "session \"" + target + "\" not found");
                    continue;
                }
                Room room = findRoom(value);
                if (room == null) {
                    addWarning("constraints.txt", lineNumber, "room \"" + value + "\" not found");
                    continue;
                }
                request.setRoomId(room.getId());

            } else if (type.equals(SpecialRequest.INSTRUCTOR_UNAVAILABLE)) {
                // The target is a course, the value is a time.
                if (findCourse(target) == null) {
                    addWarning("constraints.txt", lineNumber, "course \"" + target + "\" not found");
                    continue;
                }
                TimeSlot slot = readTimeSlot(value);
                if (slot == null) {
                    addWarning("constraints.txt", lineNumber, "invalid time \"" + value + "\"");
                    continue;
                }
                request.setTimeSlot(slot);

            } else if (type.equals(SpecialRequest.LAB_BEFORE_THEORY)) {
                // The target is a course. There is no value.
                if (findCourse(target) == null) {
                    addWarning("constraints.txt", lineNumber, "course \"" + target + "\" not found");
                    continue;
                }

            } else if (type.equals(SpecialRequest.BLOCKED_TIME)) {
                // The target is a year group, the value is a time.
                int year = readInt(target);
                if (year < 1 || year > 4) {
                    addWarning("constraints.txt", lineNumber, "invalid year \"" + target + "\" (use 1-4)");
                    continue;
                }
                TimeSlot slot = readTimeSlot(value);
                if (slot == null) {
                    addWarning("constraints.txt", lineNumber, "invalid time \"" + value + "\"");
                    continue;
                }
                request.setTimeSlot(slot);

            } else {
                addWarning("constraints.txt", lineNumber, "unknown request type \"" + parts[1].trim() + "\"");
                continue;
            }

            request.setNote(note);
            requests.add(request);
        }
    }

    // ---------- Finding objects ----------

    // Finds an instructor by id or by name. Returns null if there is no such instructor.
    public Instructor findInstructor(String idOrName) {
        for (int i = 0; i < instructors.size(); i++) {
            Instructor instructor = instructors.get(i);
            if (instructor.getId().equalsIgnoreCase(idOrName) || instructor.getName().equalsIgnoreCase(idOrName)) {
                return instructor;
            }
        }
        return null;
    }

    // Finds a course by its code. Returns null if there is no such course.
    public Course findCourse(String code) {
        for (int i = 0; i < courses.size(); i++) {
            if (courses.get(i).getCode().equalsIgnoreCase(code)) {
                return courses.get(i);
            }
        }
        return null;
    }

    // Finds a room by its code. Returns null if there is no such room.
    public Room findRoom(String roomId) {
        for (int i = 0; i < rooms.size(); i++) {
            if (rooms.get(i).getId().equalsIgnoreCase(roomId)) {
                return rooms.get(i);
            }
        }
        return null;
    }

    // ---------- Small helper methods ----------

    // Reads a file and returns all its lines in a list.
    // Returns null if the file cannot be read.
    private ArrayList<String> readLines(String fileName) {
        ArrayList<String> lines = new ArrayList<String>();
        String path = dataFolder + "/" + fileName;

        try {
            // UTF_8 makes sure that special letters (for example Turkish letters) are read correctly.
            BufferedReader reader = new BufferedReader(new FileReader(path, StandardCharsets.UTF_8));
            String line = reader.readLine();
            while (line != null) {
                lines.add(line);
                line = reader.readLine();
            }
            reader.close();
        } catch (IOException e) {
            warnings.add("ERROR: cannot read the file " + path);
            return null;
        }

        // Some editors put a hidden mark (BOM) at the start of the file. We remove it.
        if (lines.size() > 0 && lines.get(0).startsWith("﻿")) {
            lines.set(0, lines.get(0).substring(1));
        }
        return lines;
    }

    // Saves a warning for a bad line.
    // Example: "Warning: bad data in courses.csv on line 8: invalid value "three" (record skipped)"
    private void addWarning(String fileName, int lineNumber, String message) {
        warnings.add("Warning: bad data in " + fileName + " on line " + lineNumber + ": " + message
                + " (record skipped)");
    }

    // Changes text into a whole number. Returns -1 if the text is not a valid number.
    private int readInt(String text) {
        try {
            int number = Integer.parseInt(text.trim());
            if (number < 0) {
                return -1;
            }
            return number;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    // Returns the part at the given position. Returns "" if the line is too short.
    private String getPart(String[] parts, int index) {
        if (index < parts.length) {
            return parts[index].trim();
        }
        return "";
    }

    // Changes a clock text into an hour number. Example: "09:00" -> 9.
    // Returns -1 if the text is wrong. We only accept full hours (minutes must be 00).
    private int readHour(String text) {
        String[] parts = text.trim().split(":");
        if (parts.length != 2 || !parts[1].equals("00")) {
            return -1;
        }
        return readInt(parts[0]);
    }

    // Changes text into a TimeSlot. Returns null if the text is wrong.
    // Examples: "Mon 09:00-12:00" is Monday from 9 to 12. "Fri" is the whole Friday (9 to 17).
    private TimeSlot readTimeSlot(String text) {
        String[] parts = text.trim().split("\\s+");
        String day = TimeSlot.fixDay(parts[0]);
        if (TimeSlot.getDayIndex(day) == -1) {
            return null;
        }
        // Only a day: the whole day.
        if (parts.length == 1) {
            return new TimeSlot(day, TimeSlot.FIRST_HOUR, TimeSlot.LAST_HOUR);
        }
        if (parts.length != 2) {
            return null;
        }
        String[] hours = parts[1].split("-");
        if (hours.length != 2) {
            return null;
        }
        int startHour = readHour(hours[0]);
        int endHour = readHour(hours[1]);
        if (startHour == -1 || endHour == -1) {
            return null;
        }
        TimeSlot slot = new TimeSlot(day, startHour, endHour);
        if (!slot.isInWorkingHours()) {
            return null;
        }
        return slot;
    }

    // Changes a list of times into a list of TimeSlots. The times are separated by ";".
    // Example: "Mon 09:00-12:00;Fri". An empty text gives an empty list.
    // Returns null if one of the times is wrong.
    private ArrayList<TimeSlot> readSlotList(String text) {
        ArrayList<TimeSlot> slots = new ArrayList<TimeSlot>();
        if (text.trim().equals("")) {
            return slots;
        }
        String[] items = text.split(";");
        for (int i = 0; i < items.length; i++) {
            TimeSlot slot = readTimeSlot(items[i]);
            if (slot == null) {
                return null;
            }
            slots.add(slot);
        }
        return slots;
    }

    // Returns the hours of a session. Example: "SENG101-T" gives the theory hours of SENG101.
    // Returns 0 if the session does not exist.
    private int getSessionHours(String sessionId) {
        int dash = sessionId.lastIndexOf("-");
        if (dash == -1) {
            return 0;
        }
        Course course = findCourse(sessionId.substring(0, dash));
        if (course == null) {
            return 0;
        }
        String type = sessionId.substring(dash + 1);
        if (type.equals("T")) {
            return course.getTheoryHours();
        }
        if (type.equals("L")) {
            return course.getLabHours();
        }
        return 0;
    }

    // After all files are read, checks that every course in instructors.txt is in courses.csv.
    private void checkInstructorCourses() {
        for (int i = 0; i < instructors.size(); i++) {
            Instructor instructor = instructors.get(i);
            for (int j = 0; j < instructor.getCourseCodes().size(); j++) {
                String code = instructor.getCourseCodes().get(j);
                if (findCourse(code) == null) {
                    warnings.add("Warning: bad data in instructors.txt: course \"" + code + "\" of "
                            + instructor.getName() + " is not in courses.csv");
                }
            }
        }
    }
}
