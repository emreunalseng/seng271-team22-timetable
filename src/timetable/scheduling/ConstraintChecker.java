package timetable.scheduling;

import java.util.ArrayList;

import timetable.model.Room;
import timetable.model.Session;
import timetable.model.SpecialRequest;
import timetable.model.TimeSlot;

/**
 * ConstraintChecker checks the 11 hard constraints (HC-01 ... HC-11).
 *
 * How it works:
 *  - Every rule has its own small method, for example checkInstructorConflict().
 *  - A check method returns TRUE if the rule is OK (no problem).
 *  - A check method returns FALSE if the rule is broken.
 *    In this case it also saves the rule code (for example "HC-01") and a short
 *    reason. We can read them with getProblemCode() and getProblemReason().
 *
 * We split the rules in two groups:
 *  - TIME rules (about the day and hour): HC-04, HC-08, HC-01, HC-03, HC-07, HC-10
 *  - ROOM rules (about the room):         HC-11, HC-06, HC-05, HC-09, HC-02
 * checkTimeRules() and checkRoomRules() run a whole group.
 *
 * The same checker can be used for the automatic scheduling and for a manual change.
 */
public class ConstraintChecker {

    // A gap of this many idle hours in a year group's day is normal (for example the lunch hour).
    // A bigger gap gives the warning SC-03.
    private static final int MAX_OK_GAP = 1;

    private Timetable timetable;                 // all sessions (to look for conflicts)
    private ArrayList<SpecialRequest> requests;  // all special requests
    private String problemCode;                  // the code of the last broken rule
    private String problemReason;                // the reason of the last broken rule

    // Creates a checker.
    public ConstraintChecker(Timetable timetable, ArrayList<SpecialRequest> requests) {
        this.timetable = timetable;
        this.requests = requests;
        this.problemCode = "";
        this.problemReason = "";
    }

    // ---------- Reading the last problem ----------

    // Returns the code of the last broken rule. Example: "HC-01".
    public String getProblemCode() {
        return problemCode;
    }

    // Returns the reason of the last broken rule.
    public String getProblemReason() {
        return problemReason;
    }

    // Saves the problem and returns false. All check methods use it when a rule is broken.
    private boolean fail(String code, String reason) {
        problemCode = code;
        problemReason = reason;
        return false;
    }

    // ---------- Groups of rules ----------

    // Checks all TIME rules for a session at a time. Returns true if all are OK.
    public boolean checkTimeRules(Session session, TimeSlot slot) {
        if (!checkWorkingHours(slot)) {
            return false;
        }
        if (!checkFixedTime(session, slot)) {
            return false;
        }
        if (!checkInstructorConflict(session, slot)) {
            return false;
        }
        if (!checkYearGroupConflict(session, slot)) {
            return false;
        }
        if (!checkInstructorAvailability(session, slot)) {
            return false;
        }
        if (!checkBlockedTime(session, slot)) {
            return false;
        }
        return true;
    }

    // Checks all ROOM rules for a session in a room at a time. Returns true if all are OK.
    public boolean checkRoomRules(Session session, TimeSlot slot, Room room) {
        if (!checkRequiredRoom(session, room)) {
            return false;
        }
        if (!checkRoomType(session, room)) {
            return false;
        }
        if (!checkRoomCapacity(session, room)) {
            return false;
        }
        if (!checkRoomAvailability(room, slot)) {
            return false;
        }
        if (!checkRoomConflict(session, slot, room)) {
            return false;
        }
        return true;
    }

    // ---------- The 11 hard constraints ----------

    // HC-01: An instructor cannot teach two sessions at the same time.
    public boolean checkInstructorConflict(Session session, TimeSlot slot) {
        for (int i = 0; i < timetable.getSessions().size(); i++) {
            Session other = timetable.getSessions().get(i);
            // Look only at OTHER sessions that are already placed.
            if (other != session && other.isScheduled()) {
                boolean sameInstructor = other.getInstructor().getId().equals(session.getInstructor().getId());
                if (sameInstructor && other.getTimeSlot().overlaps(slot)) {
                    return fail("HC-01", session.getInstructor().getName() + " already teaches "
                            + other.getId() + " at " + other.getTimeSlot());
                }
            }
        }
        return true;
    }

    // HC-02: A room cannot be used by two sessions at the same time.
    public boolean checkRoomConflict(Session session, TimeSlot slot, Room room) {
        for (int i = 0; i < timetable.getSessions().size(); i++) {
            Session other = timetable.getSessions().get(i);
            if (other != session && other.isScheduled()) {
                boolean sameRoom = other.getRoom().getId().equals(room.getId());
                if (sameRoom && other.getTimeSlot().overlaps(slot)) {
                    return fail("HC-02", "Room " + room.getId() + " is used by "
                            + other.getId() + " at " + other.getTimeSlot());
                }
            }
        }
        return true;
    }

    // HC-03: Sessions of the same year group cannot overlap.
    public boolean checkYearGroupConflict(Session session, TimeSlot slot) {
        for (int i = 0; i < timetable.getSessions().size(); i++) {
            Session other = timetable.getSessions().get(i);
            if (other != session && other.isScheduled()) {
                boolean sameYear = other.getYearGroup() == session.getYearGroup();
                if (sameYear && other.getTimeSlot().overlaps(slot)) {
                    return fail("HC-03", "Year " + session.getYearGroup() + " already has "
                            + other.getId() + " at " + other.getTimeSlot());
                }
            }
        }
        return true;
    }

    // HC-04: Sessions must be between 09:00 and 17:00, Monday to Friday.
    public boolean checkWorkingHours(TimeSlot slot) {
        if (!slot.isInWorkingHours()) {
            return fail("HC-04", slot + " is outside the working hours (Mon-Fri, 09:00-17:00)");
        }
        return true;
    }

    // HC-05: The room must have enough seats for the students.
    public boolean checkRoomCapacity(Session session, Room room) {
        if (!room.canHold(session.getStudentCount())) {
            return fail("HC-05", "Room " + room.getId() + " has " + room.getCapacity()
                    + " seats, but " + session.getStudentCount() + " students need a seat");
        }
        return true;
    }

    // HC-06: The room type must match the session (theory = classroom, lab = laboratory).
    public boolean checkRoomType(Session session, Room room) {
        if (!room.getType().equals(session.getRequiredRoomType())) {
            return fail("HC-06", "Room " + room.getId() + " is a " + room.getType()
                    + ", but " + session.getId() + " needs a " + session.getRequiredRoomType());
        }
        return true;
    }

    // HC-07: The instructor must be available. This includes the MANDATORY
    // INSTRUCTOR_UNAVAILABLE special requests of the course.
    public boolean checkInstructorAvailability(Session session, TimeSlot slot) {
        // The unavailable times of the instructor (from instructors.txt).
        if (!session.getInstructor().isAvailable(slot)) {
            return fail("HC-07", session.getInstructor().getName() + " is not available at " + slot);
        }
        // The mandatory requests "instructor unavailable" (from constraints.txt).
        for (int i = 0; i < requests.size(); i++) {
            SpecialRequest request = requests.get(i);
            if (request.isMandatory() && request.getType().equals(SpecialRequest.INSTRUCTOR_UNAVAILABLE)
                    && request.getTarget().equalsIgnoreCase(session.getCourse().getCode())
                    && request.getTimeSlot().overlaps(slot)) {
                return fail("HC-07", session.getInstructor().getName() + " is not available at "
                        + request.getTimeSlot() + " (special request)");
            }
        }
        return true;
    }

    // HC-08: A session with a MANDATORY fixed time must be at exactly that time.
    public boolean checkFixedTime(Session session, TimeSlot slot) {
        SpecialRequest request = findFixedTimeRequest(session);
        if (request == null) {
            return true;   // no fixed time, so every time is fine
        }
        TimeSlot fixed = request.getTimeSlot();
        if (!isSameTime(fixed, slot)) {
            return fail("HC-08", session.getId() + " must be at " + fixed);
        }
        return true;
    }

    // HC-09: A room cannot be used when it is not available (closed).
    public boolean checkRoomAvailability(Room room, TimeSlot slot) {
        if (!room.isAvailable(slot)) {
            return fail("HC-09", "Room " + room.getId() + " is not available at " + slot);
        }
        return true;
    }

    // HC-10: A year group cannot have a session in a time that is blocked by a MANDATORY request.
    public boolean checkBlockedTime(Session session, TimeSlot slot) {
        for (int i = 0; i < requests.size(); i++) {
            SpecialRequest request = requests.get(i);
            if (request.isMandatory() && request.getType().equals(SpecialRequest.BLOCKED_TIME)
                    && request.getTarget().equals("" + session.getYearGroup())
                    && request.getTimeSlot().overlaps(slot)) {
                return fail("HC-10", "Year " + session.getYearGroup() + " is blocked at " + request.getTimeSlot());
            }
        }
        return true;
    }

    // HC-11: A session with a MANDATORY room request can only use that room.
    public boolean checkRequiredRoom(Session session, Room room) {
        String requiredRoomId = getRequiredRoomId(session);
        if (requiredRoomId == null) {
            return true;   // no required room, so every room is fine
        }
        if (!requiredRoomId.equalsIgnoreCase(room.getId())) {
            return fail("HC-11", session.getId() + " must use room " + requiredRoomId
                    + ", not " + room.getId());
        }
        return true;
    }

    // ---------- Soft constraints (warnings) ----------
    //
    // A soft rule is only a wish. If it is broken, the session is still placed,
    // but the user sees a WARNING.
    // The soft check methods return an EMPTY text ("") if everything is fine,
    // or a warning text that starts with the rule code (for example "SC-02: ...").

    // Checks all soft rules for a session at a time and in a room.
    // Returns a list of warning texts. An empty list means: no warnings.
    public ArrayList<String> checkSoftRules(Session session, TimeSlot slot, Room room) {
        ArrayList<String> warnings = new ArrayList<String>();
        addWarning(warnings, checkTheoryBeforeLab(session, slot));
        addWarning(warnings, checkInstructorPreference(session, slot));
        addWarning(warnings, checkGaps(session, slot));
        addWarning(warnings, checkPreferredTime(session, slot));
        addWarning(warnings, checkPreferredRoom(session, room));
        return warnings;
    }

    // Finds all warnings of the whole timetable (for all placed sessions).
    public ArrayList<String> findAllWarnings() {
        ArrayList<String> warnings = new ArrayList<String>();
        ArrayList<Session> sessions = timetable.getSessions();

        for (int i = 0; i < sessions.size(); i++) {
            Session session = sessions.get(i);
            if (!session.isScheduled()) {
                continue;
            }
            TimeSlot slot = session.getTimeSlot();
            // SC-01 is checked only from the lab side, so a theory-lab pair gives one warning.
            if (session.isLab()) {
                addWarning(warnings, checkTheoryBeforeLab(session, slot));
            }
            addWarning(warnings, checkInstructorPreference(session, slot));
            addWarning(warnings, checkGaps(session, slot));   // the same gap is only added once
            addWarning(warnings, checkPreferredTime(session, slot));
            addWarning(warnings, checkPreferredRoom(session, session.getRoom()));
        }
        return warnings;
    }

    // Adds a warning to the list, but only if it is not empty and not in the list yet.
    private void addWarning(ArrayList<String> warnings, String text) {
        if (!text.equals("") && !warnings.contains(text)) {
            warnings.add(text);
        }
    }

    // SC-01: The theory session should be before the lab session of the same course.
    // A LAB_BEFORE_THEORY request switches this rule off for the course.
    public String checkTheoryBeforeLab(Session session, TimeSlot slot) {
        if (session.getCourse().isLabMayPrecedeTheory()) {
            return "";
        }
        Session partner = timetable.findPartner(session);
        if (partner == null || !partner.isScheduled()) {
            return "";   // no other session, or it is not placed, so nothing to compare
        }

        if (session.isLab()) {
            // This is the lab. The theory must end before the lab starts.
            if (!partner.getTimeSlot().isBefore(slot)) {
                return "SC-01: " + session.getId() + " (" + slot + ") should be after "
                        + partner.getId() + " (" + partner.getTimeSlot() + ")";
            }
        } else {
            // This is the theory. It must end before the lab starts.
            if (!slot.isBefore(partner.getTimeSlot())) {
                return "SC-01: " + session.getId() + " (" + slot + ") should be before "
                        + partner.getId() + " (" + partner.getTimeSlot() + ")";
            }
        }
        return "";
    }

    // SC-02: The session should be at a time that the instructor prefers.
    public String checkInstructorPreference(Session session, TimeSlot slot) {
        if (!session.getInstructor().prefers(slot)) {
            return "SC-02: " + session.getInstructor().getName() + " prefers "
                    + session.getInstructor().getPreferredTime() + ", but " + session.getId()
                    + " is at " + slot;
        }
        return "";
    }

    // SC-03: A year group should not have a big idle gap between two sessions on the same day.
    // We look at the session in its new place together with the other sessions of the same year and day.
    public String checkGaps(Session session, TimeSlot slot) {
        // busy[9] is true if the year group has a session from 09:00 to 10:00, and so on.
        boolean[] busy = new boolean[TimeSlot.LAST_HOUR + 1];

        // Mark the hours of this session.
        for (int hour = slot.getStartHour(); hour < slot.getEndHour(); hour++) {
            busy[hour] = true;
        }
        // Mark the hours of the other sessions of the same year group on the same day.
        for (int i = 0; i < timetable.getSessions().size(); i++) {
            Session other = timetable.getSessions().get(i);
            if (other != session && other.isScheduled()
                    && other.getYearGroup() == session.getYearGroup()
                    && other.getTimeSlot().getDay().equals(slot.getDay())) {
                for (int hour = other.getTimeSlot().getStartHour(); hour < other.getTimeSlot().getEndHour(); hour++) {
                    busy[hour] = true;
                }
            }
        }

        // Find the first and the last busy hour of the day.
        int firstBusy = -1;
        int lastBusy = -1;
        for (int hour = TimeSlot.FIRST_HOUR; hour < TimeSlot.LAST_HOUR; hour++) {
            if (busy[hour]) {
                if (firstBusy == -1) {
                    firstBusy = hour;
                }
                lastBusy = hour;
            }
        }

        // Between them, find the longest row of free hours.
        int biggestGapStart = -1;
        int biggestGapLength = 0;
        int gapStart = -1;
        int gapLength = 0;
        for (int hour = firstBusy; hour <= lastBusy; hour++) {
            if (busy[hour]) {
                gapLength = 0;
            } else {
                if (gapLength == 0) {
                    gapStart = hour;
                }
                gapLength++;
                if (gapLength > biggestGapLength) {
                    biggestGapLength = gapLength;
                    biggestGapStart = gapStart;
                }
            }
        }

        if (biggestGapLength > MAX_OK_GAP) {
            return "SC-03: Year " + session.getYearGroup() + " has a " + biggestGapLength + "-hour gap on "
                    + slot.getDay() + " (" + TimeSlot.formatHour(biggestGapStart) + "-"
                    + TimeSlot.formatHour(biggestGapStart + biggestGapLength) + ")";
        }
        return "";
    }

    // SC-05 (time): PREFERRED requests about time.
    //   FIXED_TIME             -> the session should be exactly at that time
    //   INSTRUCTOR_UNAVAILABLE -> the instructor should not teach at that time
    //   BLOCKED_TIME           -> the year group should have no session at that time
    public String checkPreferredTime(Session session, TimeSlot slot) {
        for (int i = 0; i < requests.size(); i++) {
            SpecialRequest request = requests.get(i);
            if (request.isMandatory()) {
                continue;   // mandatory requests are hard rules, not warnings
            }

            if (request.getType().equals(SpecialRequest.FIXED_TIME)
                    && request.getTarget().equalsIgnoreCase(session.getId())
                    && !isSameTime(request.getTimeSlot(), slot)) {
                return "SC-05: " + session.getId() + " is at " + slot + ", but the preferred time is "
                        + request.getTimeSlot();
            }
            if (request.getType().equals(SpecialRequest.INSTRUCTOR_UNAVAILABLE)
                    && request.getTarget().equalsIgnoreCase(session.getCourse().getCode())
                    && request.getTimeSlot().overlaps(slot)) {
                return "SC-05: " + session.getId() + " is at " + slot + ", but "
                        + session.getInstructor().getName() + " prefers not to teach at " + request.getTimeSlot();
            }
            if (request.getType().equals(SpecialRequest.BLOCKED_TIME)
                    && request.getTarget().equals("" + session.getYearGroup())
                    && request.getTimeSlot().overlaps(slot)) {
                return "SC-05: " + session.getId() + " is at " + slot + ", but year " + session.getYearGroup()
                        + " prefers no session at " + request.getTimeSlot();
            }
        }
        return "";
    }

    // SC-05 (room): a PREFERRED REQUIRED_ROOM request. The session should use that room.
    public String checkPreferredRoom(Session session, Room room) {
        String preferredRoomId = getPreferredRoomId(session);
        if (preferredRoomId != null && !preferredRoomId.equalsIgnoreCase(room.getId())) {
            return "SC-05: " + session.getId() + " is in room " + room.getId()
                    + ", but the preferred room is " + preferredRoomId;
        }
        return "";
    }

    // Returns true if two time slots are exactly the same (same day, start and end).
    private boolean isSameTime(TimeSlot a, TimeSlot b) {
        return a.getDay().equals(b.getDay())
                && a.getStartHour() == b.getStartHour()
                && a.getEndHour() == b.getEndHour();
    }

    // ---------- Looking for special requests ----------

    // Returns the MANDATORY FIXED_TIME request of a session. Returns null if there is none.
    public SpecialRequest findFixedTimeRequest(Session session) {
        for (int i = 0; i < requests.size(); i++) {
            SpecialRequest request = requests.get(i);
            if (request.isMandatory() && request.getType().equals(SpecialRequest.FIXED_TIME)
                    && request.getTarget().equalsIgnoreCase(session.getId())) {
                return request;
            }
        }
        return null;
    }

    // Returns the PREFERRED FIXED_TIME request of a session. Returns null if there is none.
    public SpecialRequest findPreferredTimeRequest(Session session) {
        for (int i = 0; i < requests.size(); i++) {
            SpecialRequest request = requests.get(i);
            if (!request.isMandatory() && request.getType().equals(SpecialRequest.FIXED_TIME)
                    && request.getTarget().equalsIgnoreCase(session.getId())) {
                return request;
            }
        }
        return null;
    }

    // Returns the room code of the PREFERRED REQUIRED_ROOM request of a session.
    // Returns null if there is none.
    public String getPreferredRoomId(Session session) {
        for (int i = 0; i < requests.size(); i++) {
            SpecialRequest request = requests.get(i);
            if (!request.isMandatory() && request.getType().equals(SpecialRequest.REQUIRED_ROOM)
                    && request.getTarget().equalsIgnoreCase(session.getId())) {
                return request.getRoomId();
            }
        }
        return null;
    }

    // Returns the room code of the MANDATORY REQUIRED_ROOM request of a session.
    // Returns null if there is none.
    public String getRequiredRoomId(Session session) {
        for (int i = 0; i < requests.size(); i++) {
            SpecialRequest request = requests.get(i);
            if (request.isMandatory() && request.getType().equals(SpecialRequest.REQUIRED_ROOM)
                    && request.getTarget().equalsIgnoreCase(session.getId())) {
                return request.getRoomId();
            }
        }
        return null;
    }
}
