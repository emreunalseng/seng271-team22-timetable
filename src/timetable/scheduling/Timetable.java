package timetable.scheduling;

import java.util.ArrayList;

import timetable.model.Course;
import timetable.model.Session;

/**
 * Timetable keeps ALL sessions of the department in one list.
 * Every session knows its own result (time, room, status, problem),
 * so the Timetable only has to keep the list and answer simple questions like:
 *   - Which sessions are placed?
 *   - Which sessions are not placed?
 *   - Which session is in this year group at this day and hour?
 */
public class Timetable {

    private ArrayList<Session> sessions;   // all sessions (placed and not placed)

    // Creates an empty timetable.
    public Timetable() {
        this.sessions = new ArrayList<Session>();
    }

    // ---------- Making the sessions ----------

    // Makes the sessions from the courses. The old sessions are removed first.
    // A course with theory hours gives a THEORY session (-T).
    // A course with lab hours gives a LAB session (-L).
    public void createSessions(ArrayList<Course> courses) {
        sessions.clear();
        for (int i = 0; i < courses.size(); i++) {
            Course course = courses.get(i);
            if (course.hasTheory()) {
                sessions.add(new Session(course, Session.THEORY));
            }
            if (course.hasLab()) {
                sessions.add(new Session(course, Session.LAB));
            }
        }
    }

    // ---------- Getting sessions ----------

    // Returns all sessions.
    public ArrayList<Session> getSessions() {
        return sessions;
    }

    // Returns only the sessions that have a time and a room.
    public ArrayList<Session> getScheduledSessions() {
        ArrayList<Session> result = new ArrayList<Session>();
        for (int i = 0; i < sessions.size(); i++) {
            if (sessions.get(i).isScheduled()) {
                result.add(sessions.get(i));
            }
        }
        return result;
    }

    // Returns only the sessions that do NOT have a time and a room.
    public ArrayList<Session> getUnscheduledSessions() {
        ArrayList<Session> result = new ArrayList<Session>();
        for (int i = 0; i < sessions.size(); i++) {
            if (!sessions.get(i).isScheduled()) {
                result.add(sessions.get(i));
            }
        }
        return result;
    }

    // Returns the sessions of one year group (placed and not placed).
    public ArrayList<Session> getSessionsOfYear(int year) {
        ArrayList<Session> result = new ArrayList<Session>();
        for (int i = 0; i < sessions.size(); i++) {
            if (sessions.get(i).getYearGroup() == year) {
                result.add(sessions.get(i));
            }
        }
        return result;
    }

    // Finds a session by its name, for example "SENG101-L". Returns null if there is no such session.
    public Session findSession(String sessionId) {
        for (int i = 0; i < sessions.size(); i++) {
            if (sessions.get(i).getId().equalsIgnoreCase(sessionId)) {
                return sessions.get(i);
            }
        }
        return null;
    }

    // Finds the other session of the same course: the lab of a theory session, or the theory of a lab session.
    // Returns null if the course has only one session.
    public Session findPartner(Session session) {
        for (int i = 0; i < sessions.size(); i++) {
            Session other = sessions.get(i);
            if (other != session && other.getCourse() == session.getCourse()) {
                return other;
            }
        }
        return null;
    }

    // Returns the placed session of a year group that is running at this day and hour.
    // Example: findSessionAt(2, "Mon", 10) asks "What does year 2 have on Monday from 10:00 to 11:00?"
    // Returns null if year 2 has nothing at that time.
    // (Rule HC-03 says a year group has no overlapping sessions, so there is at most one.)
    public Session findSessionAt(int year, String day, int hour) {
        for (int i = 0; i < sessions.size(); i++) {
            Session session = sessions.get(i);
            if (session.isScheduled() && session.getYearGroup() == year) {
                if (session.getTimeSlot().getDay().equals(day)
                        && session.getTimeSlot().getStartHour() <= hour
                        && hour < session.getTimeSlot().getEndHour()) {
                    return session;
                }
            }
        }
        return null;
    }
}
