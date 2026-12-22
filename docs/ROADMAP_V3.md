# QuizApp v3 roadmap

## Vision
v2 made the class run itself: one installer, host a class, students join from a laptop or a phone, the server marks.
v3 makes the results **trustworthy** and **useful**: the teacher can see who left the test page during an attempt,
a student can't run one attempt on two devices at once, and for every question the teacher can see how hard it was,
so weak questions and weak topics stand out.

## Conventions
- Branch `v3` (made from `v2.0`). `main` (v1) and `v2` stay frozen. Database `quizapp_v3`, data folder `~/QuizApp-v3`,
  app name "QuizApp v3": v2 and v3 can be installed side by side.
- Layers stay: GUI / web page → API → Service (all rules) → DAO → DB.
- FR-IDs continue `docs/FRD_V2.md`: v3 starts at **FR-46**.
- Status: ☐ planned · ◐ in progress · ☑ done. MoSCoW: **M**ust · **S**hould · **C**ould.

## Sprint overview
| Sprint | Name | Tag | Status |
|---|---|---|---|
| S12 | Exam integrity + difficulty tracking | v3.0 | ☐ |

Before S12: `S12-00` isolated v3's data (database, data folder, installer name). S4-05 (no time limit) was already
in v3's history from v2, so nothing had to be carried over.

---

## S12 · Exam integrity + difficulty tracking → `v3.0`
- **Goal:** the teacher can trust each score and learn from each test.
- **Features:**
  - **Integrity:** the phone page (`visibilitychange` / `blur`) and the desktop app (window loses focus) report
    "left the test" events to the server; the Service counts them per attempt. The Live tab, the results table and
    the CSV show the count. A second device can't open the same running attempt.
  - **Difficulty:** the server stores each submitted answer (new table `attempt_answers`: attempt, question, chosen
    option, correct or not). A SQL `JOIN` + `GROUP BY` gives per question: answered, % correct, the most-chosen wrong
    option. The dashboard gets a **Questions** view per test, with too easy (≥ 90 % correct) and too hard (≤ 30 %)
    flags, and a CSV export.
- **FR-IDs:**

| FR | Requirement | MoSCoW | Status |
|---|---|---|---|
| FR-46 | The server records when a student leaves the test page or window during an attempt (time + count). | M | ☐ |
| FR-47 | The teacher sees the leave count live (Live tab) and in the results table and CSV. | M | ☐ |
| FR-48 | One running attempt is answered from one device only; a second device is refused with a clear message. | S | ☐ |
| FR-49 | The server stores every submitted answer per question (`attempt_answers`). | M | ☐ |
| FR-50 | The teacher sees per question: answered, % correct, most-chosen wrong option. | M | ☐ |
| FR-51 | Questions are flagged too easy / too hard; the per-question table exports as CSV. | S | ☐ |
| FR-52 | Difficulty per topic across all tests (average % correct). | C | ☐ |

- **Tests:** JUnit for the leave-event rules (only during an open attempt, counted once per leave), the one-device
  rule, the per-question statistics (fake data with known answers), and the CSV; browser test on a phone (switch
  app → count goes up on the teacher's Live tab).
- **Out of scope (v3):** blocking other apps or the screen (a browser can't), webcam proctoring, IRT statistics.
- **Sprint end:** FRD statuses, this roadmap ☑, README, tag `v3.0`.
