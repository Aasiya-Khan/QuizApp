# QuizApp

Offline classroom test system. Students take timed multiple-choice quizzes on their laptops;
answers go to MySQL on the teacher's Mac over a local network (e.g. a phone hotspot). No internet needed.

**Stack:** Java 17 · Maven · MySQL 8 · Swing · JUnit 5
**Layers:** GUI (`gui/`) → Service (`service/`) → DAO (`dao/`) → MySQL. Models (`model/`) carry data between layers.

## Teacher's Mac (server)

1. Build the database (also resets the test data):
   ```
   mysql -u root -p < sql/schema.sql
   mysql -u root -p < sql/seed.sql
   ```
2. One time only: create the limited `student` account. Edit `sql/lan_setup.sql` and replace
   `CHANGE_ME` with a password (don't commit it), then:
   ```
   mysql -u root -p < sql/lan_setup.sql
   ```
3. One time only: allow MySQL through the firewall:
   System Preferences → Security & Privacy → Firewall → 🔒 unlock → Firewall Options → **+** →
   press ⌘⇧G, type `/usr/local/mysql/bin/mysqld` → Add → "Allow incoming connections".
   (macOS 13+: System Settings → Network → Firewall → Options.)
4. Join the hotspot and find the Mac's IP (give it to the students):
   ```
   ipconfig getifaddr en0
   ```
5. Results: `mysql -u root -p < sql/results.sql`

## Student laptop

Needs Java 17 or newer. Put these two files in one folder:
- `quizapp.jar`: built with `mvn package` (IntelliJ: Maven panel → Lifecycle → package), found in `target/`
- `db.properties`: copied from `db.properties.example`, with `db.user=student` and the student password

Start it from that folder:
```
java -jar quizapp.jar
```
Type the teacher's IP in **Server IP**, then your student ID.

## Developer (IntelliJ)

- `src/main/resources/db.properties` (git-ignored) with the root account; run `com.quizapp.Main`.
- Tests: right-click `src/test/java` → Run 'All Tests' (or `mvn test`).
- Progress and explanations of every step: `docs/LEARNING_LOG.md`.
