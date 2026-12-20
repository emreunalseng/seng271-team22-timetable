package timetable.io;

import timetable.model.Session;
import timetable.model.TimeSlot;

/**
 * ClassroomRequest makes the e-mail draft that the coordinator can send to the
 * Student Affairs Office when a session has NO ROOM.
 * The program NEVER sends the e-mail. It only makes the text (and the menu can save it in a file).
 */
public class ClassroomRequest {

    private Session session;          // the session that has no room
    private TimeSlot suggestedSlot;   // the time we suggest (null if no free time was found)

    // Creates a request for one session.
    public ClassroomRequest(Session session, TimeSlot suggestedSlot) {
        this.session = session;
        this.suggestedSlot = suggestedSlot;
    }

    // Returns the name of the room type of a session in simple words: "Laboratory" or "Classroom".
    public static String getRoomTypeName(Session session) {
        if (session.isLab()) {
            return "Laboratory";
        }
        return "Classroom";
    }

    // Returns the file name for this e-mail. Example: "classroom_request_SENG201.txt".
    public String getFileName() {
        return "classroom_request_" + session.getCourse().getCode() + ".txt";
    }

    // Makes the text of the e-mail.
    public String getEmailText() {
        String sessionKind = "Theory";
        if (session.isLab()) {
            sessionKind = "Laboratory";
        }

        String timeText = "Any time that is suitable for your office";
        if (suggestedSlot != null) {
            timeText = TimeSlot.getFullDayName(suggestedSlot.getDay()) + ", "
                    + TimeSlot.formatHour(suggestedSlot.getStartHour()) + "-"
                    + TimeSlot.formatHour(suggestedSlot.getEndHour());
        }

        String text = "Subject: Classroom Request - " + session.getCourse().getCode() + "\n";
        text = text + "\n";
        text = text + "Dear Student Affairs Office,\n";
        text = text + "\n";
        text = text + "We are preparing the department course timetable for the upcoming semester.\n";
        text = text + "A suitable classroom could not be assigned for the following session:\n";
        text = text + "\n";
        text = text + "Course: " + session.getCourse().getCode() + " - " + session.getCourse().getTitle()
                + " (" + sessionKind + ")\n";
        text = text + "Number of Students: " + session.getStudentCount() + "\n";
        text = text + "Required Room Type: " + getRoomTypeName(session) + "\n";
        text = text + "Preferred Time: " + timeText + "\n";
        text = text + "\n";
        text = text + "We kindly request your assistance in identifying an available room\n";
        text = text + "that meets these requirements.\n";
        text = text + "\n";
        text = text + "Best regards,\n";
        text = text + "Department Timetable Coordinator\n";
        return text;
    }
}
