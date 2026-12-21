# QuizApp v2: functional requirements (FR-21 … FR-45)

The v1 FRD is not in this repository; v2 starts at FR-21 (see the note in `ROADMAP_V2.md`). Status at `v2.0`:
all ☑. "Checked by" names the JUnit tests and the manual / browser checks described in `LEARNING_LOG.md`.

| FR | Requirement | Sprint | Status | Checked by |
|---|---|---|---|---|
| FR-21 | The server answers a health check over HTTP. | S5 | ☑ | `PhoneApiTest`; curl from the phone |
| FR-22 | The server lists quizzes with their status, without questions or answers. | S5 | ☑ | `QuizDtoTest` |
| FR-23 | Errors come back as `{"error": "..."}`, never as stack traces. | S5 | ☑ | `ApiErrorsTest` |
| FR-24 | The student logs in with a student ID and gets a session token. | S6 | ☑ | `StudentSessionsTest`, `ApiClientTest` |
| FR-25 | The student starts a quiz over HTTP, and all v1 rules are still enforced by the server. | S6 | ☑ | `QuizServiceTest`, `StudentSessionsTest` |
| FR-26 | Marking happens on the server. Correct answers never reach the client before the window closes. | S6 | ☑ | `StudentSessionsTest`, `ApiClientTest` |
| FR-27 | A student can reopen their result. | S6 | ☑ | `StudentSessionsTest`; phone reload check |
| FR-28 | The student app holds no database credentials. | S6 | ☑ | jar inspection; `check-no-secrets.sh` |
| FR-29 | The app runs with a built-in database and no MySQL. | S7 | ☑ | `H2SchemaTest`; host smoke test with H2 |
| FR-30 | The teacher can host a class from the app. | S7 | ☑ | host smoke test over the LAN IP |
| FR-31 | The teacher password is stored salted and hashed. | S7 | ☑ | `PasswordHasherTest` |
| FR-32 | The teacher imports a class list and tests from CSV, all-or-nothing, with clear errors. | S7 | ☑ | `ImportServiceTest` |
| FR-33 | Installers for macOS and Windows bundle Java and contain no secrets. | S7 | ☑ | GitHub Actions + `check-no-secrets.sh` |
| FR-34 | The host announces the class on the local network. | S8 | ☑ | `DiscoveryTest`; real broadcast on the hotspot |
| FR-35 | The student picks the class from a list, with manual IP as a fallback. | S8 | ☑ | `DiscoveryTest` (finder) |
| FR-36 | The host shows a QR code that opens the server's page. | S8 | ☑ | `QrCodeTest` (decoded back to the URL) |
| FR-37 | The teacher logs in to a web dashboard. | S9 | ☑ | `TeacherSessionsTest`, `TeacherApiTest`; browser test |
| FR-38 | The teacher views and exports results. | S9 | ☑ | `TeacherServiceTest`; browser test (CSV) |
| FR-39 | The teacher creates, edits and deletes tests and uploads questions. | S9 | ☑ | `TeacherServiceTest`; browser test |
| FR-40 | The teacher manages the class list and resets an attempt. | S9 | ☑ | `TeacherServiceTest`; browser test |
| FR-41 | Students take tests in a phone browser. | S10 | ☑ | `PhoneApiTest`; browser test at phone size |
| FR-42 | A reload or lock does not lose the attempt or give extra time. | S10 | ☑ | `AutosaveTest`; "locked phone" browser test |
| FR-43 | The page is usable on small screens. | S10 | ☑ | browser test (390 px, 48 px targets, no sideways scroll) |
| FR-44 | The teacher sees each student's status live. | S11 | ☑ | `LiveMonitorTest`, `TeacherApiTest` (WebSocket); Live browser test |
| FR-45 | The live view recovers after a dropped connection. | S11 | ☑ | Live browser test (socket closed, missed submit shown after reconnect) |

## Non-functional notes
- **Security:** no database access from student devices; server-side marking; PBKDF2 teacher password; HttpOnly +
  SameSite cookie, CSRF header, WebSocket origin check, per-device lockout; no HTML injection; CSV formula guard.
- **Reliability:** all-or-nothing imports (transactions); answers autosaved; one attempt per student (UNIQUE key).
- **Limits:** plain HTTP; in-memory sessions; unsigned installers (see README "Known limits").
