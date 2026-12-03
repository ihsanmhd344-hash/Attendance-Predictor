# Attendance Predictor

A Java Swing desktop application that answers one question every student asks: **"How many classes can I still miss?"**

Enter each subject once (classes attended, total held, classes remaining) and the app instantly shows your attendance percentage, a colour-coded status, and predictions for the rest of the semester.

## Features

- Add, delete and track multiple subjects (Theory and Lab)
- Different attendance requirements: **75% for Theory**, **80% for Lab**
- Colour-coded status for every subject
  - **SAFE**: at least 5% above the requirement
  - **WARNING**: at or just above the requirement
  - **DANGER**: below the requirement
- **Can miss now**: how many classes you can skip without dropping below the requirement
- **Remaining-class planner**: how many of the remaining classes you must attend, and how many you can miss
- **Recovery advice**: how many classes in a row you need to attend to reach the requirement
- **What-if simulator**: see your new percentage if you skip the next *N* classes
- **Mark Present / Mark Absent** buttons to update a subject quickly
- Overall attendance and weakest-subject summary
- Data is saved automatically to `attendance.csv`, so it is still there next time you open the app
- One-click sample data to try the app

## Requirements

- Java Development Kit (JDK) 8 or later

## How to Run

```bash
git clone <your-repository-url>
cd <repository-folder>

javac AttendancePredictor.java
java AttendancePredictor
```

## How to Use

1. Fill in the **Add subject** form: name, type (Theory or Lab), classes attended, total classes held, and classes remaining. Click **Add Subject**.
2. Click a row in the table to select a subject. Its predictions appear in the **Prediction** panel.
3. Use **Mark Present** or **Mark Absent** after each class to keep the numbers up to date.
4. In the **Prediction** panel, enter a number and click **Simulate** to see what skipping that many classes would do.
5. Click **Delete** to remove the selected subject.

Not sure where to start? Click **Load sample data**.

## How the Predictions Work

Let `r` be the required fraction (0.75 for Theory, 0.80 for Lab).

| Value | Formula |
|---|---|
| Attendance % | `attended × 100 / total` |
| Can miss now | `floor(attended / r − total)`, never below 0 |
| Must attend of remaining | `ceil(r × (total + remaining) − attended)`, never below 0 |
| Can still miss (of remaining) | `remaining − mustAttend`, or "not possible" if `mustAttend > remaining` |
| Classes in a row needed | `ceil((r × total − attended) / (1 − r))` when below the requirement |
| What-if after skipping *n* | `attended × 100 / (total + n)` |

## Object-Oriented Design

The project demonstrates core OOP concepts:

- **Inheritance**: `LabSubject` extends `Subject`
- **Method overriding**: `LabSubject` overrides `getRequiredPercent()` (80%) and `getType()`
- **Encapsulation**: attendance logic lives inside the model classes, separate from the user interface
- **Polymorphism**: the UI works with `Subject` references, whether Theory or Lab

```
Subject                      LabSubject extends Subject
├── getRequiredPercent()     ├── getRequiredPercent()  -> 80
├── getType()                ├── getType()             -> "Lab"
├── markPresent() / markAbsent()
├── getPercentage()
├── safeAbsencesNow()
├── mustAttendOfRemaining()
├── canStillMiss()
├── classesInARowNeeded()
├── whatIfSkip(n)
└── getStatus()
```

## Project Structure

```
.
├── AttendancePredictor.java   # Model classes and Swing user interface
├── attendance.csv             # Created automatically when you add data
└── README.md
```

## Data Storage

Subjects are stored in `attendance.csv` in the folder where you run the program, one per line:

```
Type,Name,Attended,Total,Remaining
```

Commas in subject names are replaced with spaces when saving. Delete the file to reset the app.

## Built With

- Java
- Swing (`javax.swing`) for the graphical interface

## Author

Muhammed Ihsan K

## License

Add a license of your choice (for example MIT) before publishing.
