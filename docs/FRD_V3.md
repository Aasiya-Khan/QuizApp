# LANtern (QuizApp v3): functional requirements (FR-46 …)

v3 continues `docs/FRD_V2.md` (FR-21 … FR-45, all ☑ and still working: the whole v2 test suite still passes).
Status after S14. "Checked by" names the JUnit tests and the manual checks in `README.md` / `LEARNING_LOG.md`.

| FR | Requirement | Sprint | Status | Checked by |
|---|---|---|---|---|
| FR-46 | The server records each time a student leaves the test (desktop window or phone page) for more than 2 s, on the server's clock; 2 s or less is ignored; only the student's own attempt; nothing after submit; time counted only until the deadline. | S12 | ☑ | `FocusEventTest` (8), `PhoneApiTest.focusEventsOverHttp`, `ApiClientTest.focusEventFromTheDesktopApp` |
| FR-47 | The teacher sees "⚠ Suspected cheating (N times, total Xs)" live, in the results (each time on click) and in the CSV. | S12 | ☑ | `TeacherServiceTest.suspectedCheatingFlagsInResultsCsvAndLive`, `TeacherApiTest.flagsAndDifficultyReachTheTeacher`; browser check on a real phone still to do (README test steps) |
| FR-48 | One running attempt is answered from one device only. | — | ☐ | moved to a later sprint |
| FR-49 | Every submitted answer is stored per question, in the same transaction as the score. | S12 | ☑ | `DifficultyTest.submitStoresEachAnswerInOriginalLettersWithRightOrWrong`, `TeacherServiceTest.questionDifficultyFromStoredAnswers` |
| FR-50 | Per question: answered, correct, % correct (SQL `GROUP BY`), hardest first. | S12 | ☑ | `TeacherServiceTest.questionDifficultyFromStoredAnswers` (H2), `DifficultyTest` |
| FR-51 | Easy ≥ 80% / Medium 50–79% / Hard < 50%, Hard highlighted; second CSV file. | S12 | ☑ | `DifficultyTest.labelsAtTheBorders`, `TeacherApiTest` (difficulty.csv) |
| FR-52 | Difficulty per topic across all tests. | — | ☐ | later (Could) |
| FR-53 | The desktop test opens full screen; on return the student sees "Leaving the test is recorded." | S12 | ☑ | manual check on the desktop app still to do (not covered by JUnit) |
| FR-54 | The teacher types the questions of a new test on the dashboard (text, options A–D, correct option; add and remove), or imports a CSV; both get the same checks. | S14 | ☑ | `ImportServiceTest`, `TeacherApiTest.questionsForTheEditorLoadSaveAndLockAfterTheFirstStart` (quoting); browser test in headless Chrome |
| FR-55 | The teacher loads a test's questions, changes them and saves; refused once a student has started. | S14 | ☑ | `TeacherApiTest.questionsForTheEditorLoadSaveAndLockAfterTheFirstStart`, `TeacherServiceTest.questionsCanBeReplacedOnlyBeforeAnyoneStarted`; browser test in headless Chrome |
