package timetable.io;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;

import timetable.model.Session;
import timetable.model.TimeSlot;
import timetable.scheduling.Timetable;

/**
 * TimetableExporter makes the texts of the timetable (the weekly table and the lists)
 * and writes texts to files.
 *
 * The menu prints the same texts on the screen. So the screen and the file always look the same.
 * The "make..." methods return a text. They do not print anything.
 */
public class TimetableExporter {

    // The name of the summary file (option 8).
    public static final String SUMMARY_FILE_NAME = "timetable_summary.txt";

    // The line between the rows of the weekly table (one column for the time, five for the days).
    private static final String TABLE_LINE =
            "+-------------+------------------+------------------+------------------+------------------+------------------+";

    // ---------- Making the texts ----------

    // Makes the weekly table of one year group, with the session details under it.
    public String makeYearText(Timetable timetable, int year) {
        String text = "=== WEEKLY TIMETABLE - YEAR " + year + " ===\n\n";

        // The table head: "Time" and the five days.
        text = text + TABLE_LINE + "\n";
        String head = "| " + pad("Time", 11) + " |";
        for (int d = 0; d < TimeSlot.DAYS.length; d++) {
            head = head + " " + pad(TimeSlot.DAYS[d], 16) + " |";
        }
        text = text + head + "\n" + TABLE_LINE + "\n";

        // One row for every hour of the day.
        for (int hour = TimeSlot.FIRST_HOUR; hour < TimeSlot.LAST_HOUR; hour++) {
            String timeText = TimeSlot.formatHour(hour) + "-" + TimeSlot.formatHour(hour + 1);
            String row = "| " + pad(timeText, 11) + " |";

            // One cell for every day.
            for (int d = 0; d < TimeSlot.DAYS.length; d++) {
                Session session = timetable.findSessionAt(year, TimeSlot.DAYS[d], hour);
                String cellText = "";
                if (session != null) {
                    cellText = session.getId() + " " + session.getRoom().getId();
                }
                row = row + " " + pad(cellText, 16) + " |";
            }
            text = text + row + "\n";
        }
        text = text + TABLE_LINE + "\n";
        text = text + "T = Theory, L = Laboratory\n";

        // Details of the placed sessions of this year group.
        ArrayList<Session> yearSessions = timetable.getSessionsOfYear(year);
        text = text + "\nSession details:\n";
        int placedCount = 0;
        for (int i = 0; i < yearSessions.size(); i++) {
            Session session = yearSessions.get(i);
            if (session.isScheduled()) {
                text = text + "   " + session.getId() + " " + session.getCourse().getTitle()
                        + " | " + session.getInstructor().getName()
                        + " | " + session.getTimeSlot() + " | " + session.getRoom().getId() + "\n";
                placedCount++;
            }
        }
        if (placedCount == 0) {
            text = text + "   (no session is scheduled for this year group)\n";
        }

        // The sessions of this year group that are not placed.
        for (int i = 0; i < yearSessions.size(); i++) {
            Session session = yearSessions.get(i);
            if (!session.isScheduled()) {
                text = text + "Not scheduled for Year " + year + ": " + session.getId()
                        + " (" + session.getHours() + " h) -> see option 5\n";
            }
        }
        return text;
    }

    // Makes the list of all placed sessions.
    public String makeScheduledList(Timetable timetable) {
        ArrayList<Session> scheduled = timetable.getScheduledSessions();
        String text = "=== SCHEDULED SESSIONS ===\n";

        if (scheduled.size() == 0) {
            return text + "No session is scheduled.\n";
        }
        for (int i = 0; i < scheduled.size(); i++) {
            Session session = scheduled.get(i);
            text = text + (i + 1) + ". " + session.getId()
                    + " | Year " + session.getYearGroup()
                    + " | " + session.getInstructor().getName()
                    + " | " + session.getTimeSlot()
                    + " | " + session.getRoom().getId()
                    + " | " + session.getStudentCount() + " students\n";
        }
        text = text + "Total: " + scheduled.size() + " scheduled sessions.\n";
        return text;
    }

    // Makes the list of all sessions that are not placed, with the problem type and the reason.
    public String makeUnscheduledList(Timetable timetable) {
        ArrayList<Session> unscheduled = timetable.getUnscheduledSessions();
        String text = "=== UNSCHEDULED SESSIONS ===\n";

        if (unscheduled.size() == 0) {
            return text + "All sessions are scheduled.\n";
        }

        int noRoomCount = 0;
        for (int i = 0; i < unscheduled.size(); i++) {
            Session session = unscheduled.get(i);
            text = text + (i + 1) + ". " + session.getId()
                    + " | Year " + session.getYearGroup()
                    + " | " + session.getHours() + " h"
                    + " | " + session.getStudentCount() + " students\n";
            text = text + "   Problem type: " + session.getStatus() + "\n";
            if (session.getProblemCode().equals("")) {
                text = text + "   Reason: " + session.getReason() + "\n";
            } else {
                text = text + "   Reason: " + session.getProblemCode() + " - " + session.getReason() + "\n";
            }
            if (session.getStatus().equals(Session.NO_ROOM)) {
                noRoomCount++;
            }
        }

        text = text + "Total: " + unscheduled.size() + " unscheduled sessions (" + noRoomCount + " NO ROOM, "
                + (unscheduled.size() - noRoomCount) + " other).\n";
        if (noRoomCount > 0) {
            text = text + "-> NO ROOM sessions can be solved with a classroom request (option 7).\n";
        }
        if (unscheduled.size() - noRoomCount > 0) {
            text = text + "-> The other sessions must be solved by the coordinator (change the data, or use option 6).\n";
        }
        return text;
    }

    // Makes the list of the soft-constraint warnings.
    public String makeWarningList(ArrayList<String> warnings) {
        String text = "=== SOFT-CONSTRAINT WARNINGS ===\n";
        if (warnings.size() == 0) {
            return text + "No warnings.\n";
        }
        for (int i = 0; i < warnings.size(); i++) {
            text = text + "- " + warnings.get(i) + "\n";
        }
        return text;
    }

    // ---------- Writing files ----------

    // Saves the whole timetable in ONE text file: the weekly tables of the four year groups,
    // the list of scheduled sessions, the list of unscheduled sessions and the warnings.
    // Returns true if the file was saved.
    public boolean saveSummary(Timetable timetable, ArrayList<String> warnings, String folder) {
        String text = "DEPARTMENT COURSE TIMETABLE - SUMMARY\n";
        text = text + "Software Engineering Department\n\n";

        for (int year = 1; year <= 4; year++) {
            text = text + makeYearText(timetable, year) + "\n";
        }
        text = text + makeScheduledList(timetable) + "\n";
        text = text + makeUnscheduledList(timetable) + "\n";
        text = text + makeWarningList(warnings) + "\n";
        text = text + "SUMMARY Total sessions: " + timetable.getSessions().size()
                + " | Scheduled: " + timetable.getScheduledSessions().size()
                + " | Unscheduled: " + timetable.getUnscheduledSessions().size()
                + " | Warnings: " + warnings.size() + "\n";

        return writeTextFile(folder, SUMMARY_FILE_NAME, text);
    }

    // Writes a text into a file. The folder is created if it does not exist.
    // Returns true if the file was saved, and false if there was a problem (the program does not crash).
    public boolean writeTextFile(String folder, String fileName, String text) {
        File directory = new File(folder);
        if (!directory.exists()) {
            directory.mkdirs();
        }

        try {
            BufferedWriter writer = new BufferedWriter(
                    new FileWriter(folder + "/" + fileName, StandardCharsets.UTF_8));
            writer.write(text);
            writer.close();
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    // ---------- Small helper ----------

    // Makes a text exactly "width" characters long by adding spaces at the end.
    // Example: pad("Mon", 5) gives "Mon  ". A text that is too long is cut.
    private String pad(String text, int width) {
        if (text.length() > width) {
            return text.substring(0, width);
        }
        String result = text;
        while (result.length() < width) {
            result = result + " ";
        }
        return result;
    }
}
