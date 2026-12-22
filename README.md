# Department Course Timetable Management System

A Java console application that builds the weekly course timetable of the Software Engineering Department from input files, checks the scheduling constraints and reports the sessions it cannot place. This is the **Final** version of the project. The code is **Code v6**; it was developed in six steps, from Code v1 to Code v6.

## Demo Video
[Watch the demo video on YouTube](https://youtu.be/wMZajJln5E0) (4 minutes 34 seconds, narrated in Turkish). No sign-in is needed. The same video is also in this repository: [docs/video/demo-video.mp4](docs/video/demo-video.mp4).

## Team
| Name | GitHub |
| --- | --- |
| Arda AYDIN | [@the-forward](https://github.com/the-forward) |
| Emre ÜNAL | [@emreunalseng](https://github.com/emreunalseng) |

## Requirements
- Java 25 or later
- External libraries: none

## How to Compile and Run
From the repository root:

    javac -d out src/timetable/model/*.java src/timetable/io/*.java src/timetable/scheduling/*.java src/timetable/ui/*.java
    java -cp out timetable.ui.Main

The code is in four packages (`model`, `io`, `scheduling`, `ui`), so the main class is `timetable.ui.Main`. The commands work in PowerShell, cmd and bash. Start the program from the repository root, because it reads the folder `data/` from there.

### With VS Code
1. Install JDK 25 and the **Extension Pack for Java** (Microsoft).
2. **File > Open Folder** and choose the repository folder (not a single file). The folder `src` is used as the source folder; there is no Maven or Gradle.
3. Open `src/timetable/ui/Main.java` and click **Run** in the small "Run | Debug" text above the `main` method. The menu appears in the terminal; type the choices there.

Do not use the button of the "Code Runner" extension: it compiles only one file and cannot find the other packages.

| Problem | Solution |
| --- | --- |
| "release version 25 not supported" | Your JDK is older than 25. Install JDK 25. |
| There is no **Run** above `main` | Open the repository **folder** (File > Open Folder), not a single file, and wait until the status bar says "Java: Ready". |

## Input Files
| File | Format | Content |
| --- | --- | --- |
| data/courses.csv | CSV | Courses and curriculum |
| data/instructors.txt | TXT | Instructor availability |
| data/rooms.csv | CSV | Rooms and laboratories |
| data/constraints.txt | TXT | Special scheduling requests |

The file formats are described in Section 5 of the SRS. The files are read from Code v2 on.

## Using the Application
| Menu option | What it does | Code version |
| --- | --- | --- |
| 1 | Load input data | works in code-v2 |
| 2 | Generate timetable automatically | works in code-v3 |
| 3 | View timetable by year group | works in code-v4 |
| 4 | View all scheduled sessions | works in code-v4 |
| 5 | View unscheduled sessions and warnings | works in code-v4 |
| 6 | Modify / remove an assignment | works in code-v5 |
| 7 | Generate classroom request email | works in code-v6 |
| 8 | Save timetable to file | works in code-v6 |
| 0 | Exit | works in code-v1 |

The menu is shown again after every choice, a wrong choice gives the message `Invalid choice. Please type a number from 0 to 8.` and `0` closes the program. Option 1 reads the four files in `data/`, skips a line with bad data with a warning (file name, line number, reason) and shows the number of loaded records. Option 2 places every session on a free day, time and room and shows `[OK]` or `[FAIL]` for every session and a summary line; a session that cannot be placed gets the label `NO ROOM` or `CONSTRAINT` and a reason. Option 3 asks for a year group (1 to 4) and shows its weekly table, option 4 lists all scheduled sessions and option 5 lists the unscheduled sessions and the warnings. A broken soft constraint gives a `[WARN]` line. Option 6 moves or removes a placed session: a change that breaks a hard constraint is rejected and the old place is kept, and a warning needs a confirmation. Option 7 asks for a `NO ROOM` session and shows a classroom request e-mail draft with the course, the number of students, the room type and a suggested time in which the instructor and the year group are both free; the draft can be saved to a file and is never sent. Option 8 saves the weekly tables of the four year groups, the scheduled and unscheduled sessions and the warnings to a file.

## Outputs
Generated files are saved in output/:

| File | Made by | Content |
| --- | --- | --- |
| output/classroom_request_&lt;Course&gt;.txt | Option 7 | Classroom request e-mail draft for a `NO ROOM` session, for example `classroom_request_SENG201.txt` |
| output/timetable_summary.txt | Option 8 | Weekly tables of the four year groups, scheduled and unscheduled sessions, warnings |

The two files in this repository are sample outputs: they were made by the program with the files in `data/` (7 of 10 sessions scheduled, 2 `NO ROOM`, 1 `CONSTRAINT`).

## Repository Structure
    docs/requirements/   SRS versions
    docs/design/         SDD versions, diagram pictures and diagram source files (draw.io)
    docs/testing/        Test results
    docs/video/          Demo video
    docs/checkpoints/    Checkpoint reports
    docs/team-agreement.md   Team agreement
    docs/Final-Report.pdf    Final project report in one file
    data/                Input files
    src/                 Java source code (src/timetable/model, io, scheduling, ui)
    output/              Generated timetables and emails

## Versions
| Version | Tag | Date | Summary |
| --- | --- | --- | --- |
| Code v1 | code-v1 | 07.11.2026 | Project skeleton and main menu |
| Code v2 | code-v2 | 29.11.2026 | Input file processing and object management |
| Code v3 | code-v3 | 29.11.2026 | Initial automatic scheduling algorithm and conflict detection |
| Code v4 | code-v4 | 29.11.2026 | Working core scheduling functionality (Checkpoint 2) |
| Code v5 | code-v5 | 12.12.2026 | Additional constraints, special requests, timetable modification |
| Code v6 | code-v6 | 20.12.2026 | Output, classroom requests, manual testing |
| Final | final | 20.12.2026 | Final release: final documents, test results and sample outputs (Checkpoint 3) |

Every code version gets a Git tag and a release note on GitHub.

## Known Limitations
- The classroom request file name uses only the course code, so a second request for the same course replaces the first file.
- There are no automated unit tests (no JUnit). The 20 test cases and their results are in docs/testing/Test-Results.pdf.
- Option 2 starts again from the beginning and forgets manual changes. A removed session comes back only with option 2.
- The scheduling algorithm is greedy: it never moves a placed session, so a session can stay unscheduled even if another timetable exists (SDD, Section 6.5).

## Documents
- Final project report in one file: docs/Final-Report.pdf (short report, SRS Final, SDD Final and test results)
- SRS: docs/requirements/ (SRS-v1.pdf, SRS-v2.pdf, SRS-final.pdf)
- SDD: docs/design/ (SDD-v1.pdf, SDD-v2.pdf, SDD-final.pdf; class-diagram and flowchart as PNG and draw.io files)
- Checkpoint reports: docs/checkpoints/Checkpoint-1-Report.pdf, Checkpoint-2-Report.pdf
- Team agreement: docs/team-agreement.md
- Test results: docs/testing/Test-Results.pdf (20 test cases, run with Code v6)
- Demo video: https://youtu.be/wMZajJln5E0 (the same file: docs/video/demo-video.mp4)
