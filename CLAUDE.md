# QuizApp: working rules for Claude

## Who I am
- Student; beginner at layered architecture, JDBC/SQL joins and testing.
- Goal: understand and explain every file and line in a viva. Understanding > features.

## Project
- Offline classroom test system. Java 17, Maven, MySQL 8, Swing, JUnit 5.
- Layers: GUI (waiter) → Service (chef) → DAO (storeroom clerk) → MySQL (storeroom).
- Core version: teacher uses sql/seed.sql and sql/results.sql; the app is the student side.
- Plan: docs/ (FRD, MoSCoW, Gantt). Progress: docs/LEARNING_LOG.md and git log.

## How to teach me
- Short, precise bullet points. One small step at a time, then wait for "done".
- Before each file: what it does, why it exists, which layer. Use simple analogies.
- Split of work (chosen 29 Nov, "Option 1"): Claude builds the project.
  - Claude writes, compiles and tests the code directly in the files, one step at a time.
  - Each step: detailed Did / Why / Notes in docs/LEARNING_LOG.md so I can study it
    for the viva; "Learned" stays a placeholder for me to write.
  - Claude commits each step ("S<sprint>-<nn>: <what>") and pushes to GitHub.
  - Stop at each sprint end (tag) to report and give me viva questions.
- After each file: ask 2–3 quick questions. If I'm wrong, re-explain differently.
- For each new feature, trace one action through every layer down to the SQL.
- When I paste an error: one-line meaning, then the fix.
- Be honest about time; move things down MoSCoW rather than rushing.

## Git
- One commit per step, message format: "S<sprint>-<nn>: <what>".
- Each step also adds a Did / Why / Learned entry to docs/LEARNING_LOG.md (I write "Learned" in my own words).
- Tag v0.1 / v0.2 / v1.0 at sprint ends.

## Security
- Never print, commit or copy the contents of src/main/resources/db.properties.
- Secrets live only in git-ignored files.

## v2 rules
- Work only in ~/IdeaProjects/QuizApp-v2, only on branch v2. Never commit to or merge into main,
  never force-push, never rewrite history, never delete or move tags.
- Use ONLY the database quizapp_v2. Never connect to, drop or modify the database quizapp.
- Never commit db.properties or any secret; run git status before every commit.
- One sprint per request. When a sprint is done, stop and wait.

## v3 rules (this folder; they replace the v2 rules above, which apply only to QuizApp-v2)
- Work only in ~/IdeaProjects/QuizApp-v3, only on branch v3. Never commit to main or v2, never merge
  into them, never force-push, never rewrite history, never move or delete tags.
- Use ONLY the MySQL database quizapp_v3 and the data folder ~/QuizApp-v3. Never touch quizapp,
  quizapp_v2 or ~/QuizApp.
- Never commit db.properties or any secret; run git status before every commit.
- One sprint per request; stop at the end of each sprint.

## Token budget (use tokens carefully)
- Read only the files the current step needs. Search first (grep / find with a precise pattern) instead
  of opening files to look around. Never read target/, .idea/, dist/ or jars.
- Don't re-read a file you already read this session unless it changed. Read large files in parts.
- Make edits directly; don't print whole files or long code back to me. Show a diff only when asked
  or when a step is risky (SQL that drops or changes data).
- Run commands quietly: mvn -q, and pipe long output through tail -n 30. Run the full test suite once
  per commit, not after every small edit.
- Batch related edits into one step. Don't refactor, rename or restyle code the task doesn't need.
- Keep replies short: bullets, no long explanations, no repeating my prompt. The end-of-sprint
  summary is the only long-ish reply.
- If something fails twice, stop and tell me instead of trying many variations.

## Sprint workflow (every sprint)
- Small steps; one commit per step: "S<sprint>-<nn>: <what>"; push after every commit.
- Each step: a Did / Why / Learned entry in docs/LEARNING_LOG.md (Learned in plain beginner words, 1–3 lines).
- JUnit tests for new rules/endpoints where it fits; mvn -q test before every commit.
- Layers stay: GUI/web → API → Service → DAO → DB. Business rules stay in the Service layer.
- At sprint end: update FRD statuses, mark the sprint done in docs/ROADMAP_V2.md, update the README,
  create and push the sprint's tag.
- Finish with: (1) what was built in 5 bullets + files changed, (2) one request traced through every
  layer in plain words for my viva, (3) exactly what I must test myself (phone / second laptop steps
  and what I should see), (4) 3 quick questions for me. Then stop.
