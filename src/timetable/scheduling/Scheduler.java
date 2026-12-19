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
 * The steps:
 *   1. Make the sessions from the courses.
 *   2. FIRST process the sessions with a MANDATORY fixed time (only that time is tried).
 *   3. THEN process all other sessions:
 *        a) If the session has a PREFERRED time, try that time first.
 *        b) Otherwise look at EVERY day, start hour and room (in this order).
 *           Only places that pass all HARD rules are possible.
 *           Among them we take the one with the FEWEST soft-rule warnings.
 *           If two places have the same number of warnings, the first one wins.
 *   4. If nothing works, the session stays unscheduled with the label
 *        NO ROOM     (a valid time exists, but no suitable room), or
 *        CONSTRAINT  (no valid time because of the hard rules).
 *
 * This simple algorithm does not always find the best timetable.
 * A session can fail even if a better timetable exists (we never move placed sessions).
 */
public class Scheduler {

    // The three possible results when we try one time for one session.
    private static final int PLACED = 0;         // the session got a time and a room
    private static final int TIME_PROBLEM = 1;   // the time breaks a time rule
    private static final int ROOM_PROBLEM = 2;   // the time is fine, but no room is possible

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
        // Step 0: LAB_BEFORE_THEORY requests switch off the rule SC-01 for a course.
        applyLabBeforeTheoryRequests();

        // Step 1: make the sessions.
        timetable.createSessions(courses);
        ArrayList<Session> sessions = timetable.getSessions();

        // Step 2: sessions with a MANDATORY fixed time first.
        for (int i = 0; i < sessions.size(); i++) {
            Session session = sessions.get(i);
            if (checker.findFixedTimeRequest(session) != null) {
                placeFixedSession(session);
            }
        }

        // Step 3: all other sessions (the ones with no result yet).
        for (int i = 0; i < sessions.size(); i++) {
            Session session = sessions.get(i);
            if (session.getStatus().equals(Session.NOT_SCHEDULED)) {
                placeNormalSession(session);
            }
        }
    }

    // For every LAB_BEFORE_THEORY request, the lab of that course may be before the theory.
    private void applyLabBeforeTheoryRequests() {
        for (int i = 0; i < requests.size(); i++) {
            SpecialRequest request = requests.get(i);
            if (request.getType().equals(SpecialRequest.LAB_BEFORE_THEORY)) {
                for (int j = 0; j < courses.size(); j++) {
                    if (courses.get(j).getCode().equalsIgnoreCase(request.getTarget())) {
                        courses.get(j).setLabMayPrecedeTheory(true);
                    }
                }
            }
        }
    }

    // Places a session that has a MANDATORY fixed time. Only this one time is tried.
    private void placeFixedSession(Session session) {
        TimeSlot fixed = checker.findFixedTimeRequest(session).getTimeSlot();
        // We make a copy of the time, so the request and the session do not share one object.
        TimeSlot slot = new TimeSlot(fixed.getDay(), fixed.getStartHour(), fixed.getEndHour());

        int result = tryPlaceAt(session, slot);
        if (result == TIME_PROBLEM) {
            // A hard rule (for example HC-07) does not allow the fixed time.
            session.markUnscheduled(Session.CONSTRAINT, checker.getProblemCode(),
                    "Fixed time " + slot + " is not possible: " + checker.getProblemReason());
        } else if (result == ROOM_PROBLEM) {
            markNoRoom(session);
        }
    }

    // Places a normal session. We look at the days, the hours and (inside findBestRoom) the rooms.
    private void placeNormalSession(Session session) {
        int hours = session.getHours();

        // First try the PREFERRED time, if the session has one.
        SpecialRequest preferredRequest = checker.findPreferredTimeRequest(session);
        if (preferredRequest != null) {
            TimeSlot preferred = preferredRequest.getTimeSlot();
            TimeSlot preferredSlot = new TimeSlot(preferred.getDay(), preferred.getStartHour(), preferred.getEndHour());
            if (tryPlaceAt(session, preferredSlot) == PLACED) {
                return;
            }
        }

        TimeSlot bestSlot = null;         // the best place we found until now
        Room bestRoom = null;
        int bestWarnings = 0;             // how many warnings the best place has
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

                // This place is possible. Is it better than the best place until now?
                int warningCount = checker.checkSoftRules(session, slot, room).size();
                if (bestSlot == null || warningCount < bestWarnings) {
                    bestSlot = slot;
                    bestRoom = room;
                    bestWarnings = warningCount;
                }
            }
        }

        // Use the best place, if we found one.
        if (bestSlot != null) {
            session.assign(bestSlot, bestRoom);
            return;
        }

        // Nothing worked. Why?
        if (validTimeFound) {
            markNoRoom(session);
        } else {
            session.markUnscheduled(Session.CONSTRAINT, lastCode,
                    "No valid day and time found. Last problem: " + lastReason);
        }
    }

    // Tries to place a session at ONE time. Returns PLACED, TIME_PROBLEM or ROOM_PROBLEM.
    private int tryPlaceAt(Session session, TimeSlot slot) {
        // First the time rules.
        if (!checker.checkTimeRules(session, slot)) {
            return TIME_PROBLEM;
        }
        // Then look for a room.
        Room room = findBestRoom(session, slot);
        if (room == null) {
            return ROOM_PROBLEM;
        }
        // Everything is OK: place the session.
        session.assign(slot, room);
        return PLACED;
    }

    // Loop 3: the rooms. Returns the room that passes all room rules and has the fewest warnings
    // (so the PREFERRED room of the session wins). If two rooms are equal, the first one wins.
    // Returns null if no room passes the room rules.
    private Room findBestRoom(Session session, TimeSlot slot) {
        Room bestRoom = null;
        int bestWarnings = 0;

        for (int i = 0; i < rooms.size(); i++) {
            Room room = rooms.get(i);
            if (checker.checkRoomRules(session, slot, room)) {
                int warningCount = checker.checkSoftRules(session, slot, room).size();
                if (bestRoom == null || warningCount < bestWarnings) {
                    bestRoom = room;
                    bestWarnings = warningCount;
                }
            }
        }
        return bestRoom;
    }

    // ---------- Helper for the classroom request (option 7) ----------

    // Finds the first time where the instructor and the year group are both free
    // (all TIME rules pass). Returns null if there is no such time.
    public TimeSlot findFreeTimeSlot(Session session) {
        int hours = session.getHours();
        for (int d = 0; d < TimeSlot.DAYS.length; d++) {
            for (int hour = TimeSlot.FIRST_HOUR; hour + hours <= TimeSlot.LAST_HOUR; hour++) {
                TimeSlot slot = new TimeSlot(TimeSlot.DAYS[d], hour, hour + hours);
                if (checker.checkTimeRules(session, slot)) {
                    return slot;
                }
            }
        }
        return null;
    }

    // ---------- Reasons for NO ROOM ----------

    // Marks a session as NO ROOM and writes the best reason we can find.
    private void markNoRoom(Session session) {
        // A mandatory room request is the reason, if there is one.
        String requiredRoomId = checker.getRequiredRoomId(session);
        if (requiredRoomId != null) {
            session.markUnscheduled(Session.NO_ROOM, "HC-11",
                    "Required room " + requiredRoomId + " cannot be used (wrong type, too small, closed or busy)");
            return;
        }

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
