package timetable.scheduling;

import java.util.ArrayList;

import timetable.model.Course;
import timetable.model.Room;
import timetable.model.Session;
import timetable.model.SpecialRequest;
import timetable.model.TimeSlot;

/**
 * Scheduler builds the timetable with a simple "greedy" algorithm.
 * Greedy means: for every session we choose ONE place and never move it again.
 *
 * Status (the working core algorithm):
 *   1. Make the sessions from the courses.
 *   2. For every session, look at EVERY day, start hour and room (in this order).
 *      The FIRST place that passes the hard rules of this version is used.
 *   3. If nothing works, the session stays unscheduled with the label
 *        NO ROOM     (a valid time exists, but no suitable room), or
 *        CONSTRAINT  (no valid time because of the hard rules).
 *
 * Planned for the next versions:
 *   code-v5: sessions with a MANDATORY fixed time first (placeFixedSession), and the place
 *            with the FEWEST soft-rule warnings instead of the first place.
 *   code-v6: findFreeTimeSlot() for the classroom request e-mail.
 *
 * This simple algorithm does not always find the best timetable.
 * A session can fail even if a better timetable exists (we never move placed sessions).
 */
public class Scheduler {

    private ArrayList<Course> courses;
    private ArrayList<Room> rooms;
    private ArrayList<SpecialRequest> requests;
    private Timetable timetable;
    private ConstraintChecker checker;

    // Creates a scheduler. It makes its own Timetable and ConstraintChecker.
    public Scheduler(ArrayList<Course> courses, ArrayList<Room> rooms, ArrayList<SpecialRequest> requests) {
        this.courses = courses;
        this.rooms = rooms;
        this.requests = requests;
        this.timetable = new Timetable();
        this.checker = new ConstraintChecker(timetable, requests);
    }

    // Returns the timetable (with all the results).
    public Timetable getTimetable() {
        return timetable;
    }

    // Returns the checker. The menu uses it to check manual changes and to read the warnings.
    public ConstraintChecker getChecker() {
        return checker;
    }

    // ---------- The algorithm ----------

    // Makes the timetable. You can call it again to start from the beginning.
    public void generate() {
        // Step 1: make the sessions.
        timetable.createSessions(courses);
        ArrayList<Session> sessions = timetable.getSessions();

        // Step 2: place the sessions one by one, in the order of courses.csv.
        for (int i = 0; i < sessions.size(); i++) {
            placeNormalSession(sessions.get(i));
        }
    }

    // Places a session that has a MANDATORY fixed time. Only this one time is tried.
    private void placeFixedSession(Session session) {
        // Planned for code-v5: this method is not implemented yet.
    }

    // Places a normal session. We look at the days, the hours and (inside findBestRoom) the rooms.
    // In this version the FIRST valid place is used.
    private void placeNormalSession(Session session) {
        int hours = session.getHours();
        boolean validTimeFound = false;   // did at least one time pass all time rules?
        String lastCode = "";             // the last time problem we saw
        String lastReason = "";

        // Loop 1: the days (Monday to Friday).
        for (int d = 0; d < TimeSlot.DAYS.length; d++) {

            // Loop 2: the start hours. The session must end by 17:00.
            for (int hour = TimeSlot.FIRST_HOUR; hour + hours <= TimeSlot.LAST_HOUR; hour++) {

                TimeSlot slot = new TimeSlot(TimeSlot.DAYS[d], hour, hour + hours);

                // The time rules first.
                if (!checker.checkTimeRules(session, slot)) {
                    lastCode = checker.getProblemCode();
                    lastReason = checker.getProblemReason();
                    continue;   // this time is not possible, go to the next time
                }
                validTimeFound = true;

                // Loop 3 (inside findBestRoom): the rooms.
                Room room = findBestRoom(session, slot);
                if (room == null) {
                    continue;   // the time is fine, but there is no room
                }

                // This place is possible. The first valid place is used.
                session.assign(slot, room);
                return;
            }
        }

        // Nothing worked. Why?
        if (validTimeFound) {
            markNoRoom(session);
        } else {
            session.markUnscheduled(Session.CONSTRAINT, lastCode,
                    "No valid day and time found. Last problem: " + lastReason);
        }
    }

    // Loop 3: the rooms. Returns the first room that passes all room rules.
    // Returns null if no room passes the room rules.
    private Room findBestRoom(Session session, TimeSlot slot) {
        for (int i = 0; i < rooms.size(); i++) {
            Room room = rooms.get(i);
            if (checker.checkRoomRules(session, slot, room)) {
                return room;
            }
        }
        return null;
    }

    // ---------- Helper for the classroom request (option 7) ----------

    // Finds the first time where the instructor and the year group are both free
    // (all TIME rules pass). Returns null if there is no such time.
    public TimeSlot findFreeTimeSlot(Session session) {
        // Planned for code-v6: this method is not implemented yet.
        return null;
    }

    // ---------- Reasons for NO ROOM ----------

    // Marks a session as NO ROOM and writes the best reason we can find.
    private void markNoRoom(Session session) {
        // Look at all rooms: is there a room of the right type? Is one big enough?
        String neededType = session.getRequiredRoomType();
        String typeName = "classroom";
        if (neededType.equals(Room.LABORATORY)) {
            typeName = "laboratory";
        }
        boolean typeExists = false;
        boolean bigEnough = false;
        for (int i = 0; i < rooms.size(); i++) {
            if (rooms.get(i).getType().equals(neededType)) {
                typeExists = true;
                if (rooms.get(i).canHold(session.getStudentCount())) {
                    bigEnough = true;
                }
            }
        }

        if (!typeExists) {
            session.markUnscheduled(Session.NO_ROOM, "HC-06", "There is no " + typeName);
        } else if (!bigEnough) {
            session.markUnscheduled(Session.NO_ROOM, "HC-05",
                    "No " + typeName + " with capacity >= " + session.getStudentCount());
        } else {
            session.markUnscheduled(Session.NO_ROOM, "HC-02",
                    "All suitable rooms are busy or closed at the possible times");
        }
    }
}
