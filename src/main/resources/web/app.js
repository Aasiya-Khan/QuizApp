// S10: the phone page's logic. Plain JavaScript (no framework) that talks to the same server's /api with fetch().
// The SERVER decides everything that matters (who is logged in, the deadline, the marking); this page only shows it.
// Kept in the phone's localStorage so a reload or a locked phone loses nothing:
//   quizapp.token      the login token (like the desktop app's, S6)
//   quizapp.student    {id, name}
//   quizapp.attempt    {studentId, quizId, attemptId, submitted}  the test in progress (or its result)
//   quizapp.away.<id>  {leftAt, backAt}  S12: the student left the test page; not reported to the server yet
//   quizapp.answers.N  the answers of attempt N (also saved on the server after every tap)
'use strict';

// ---------- small helpers ----------

const $ = (id) => document.getElementById(id);

// localStorage can be switched off (private browsing on some phones): then the page still works, just without restore.
const store = {
  get(key) { try { return JSON.parse(localStorage.getItem('quizapp.' + key)); } catch (e) { return null; } },
  set(key, value) { try { localStorage.setItem('quizapp.' + key, JSON.stringify(value)); } catch (e) { /* ignore */ } },
  del(key) { try { localStorage.removeItem('quizapp.' + key); } catch (e) { /* ignore */ } }
};

class ApiError extends Error {
  constructor(status, message) { super(message); this.status = status; }
}

// One request to the server. Errors come back as {"error": "..."} (S5); status 0 = no connection at all.
async function api(method, path, body) {
  const headers = { 'Content-Type': 'application/json' };
  const token = store.get('token');
  if (token) headers.Authorization = 'Bearer ' + token;
  let response;
  try {
    response = await fetch(path, { method, headers, cache: 'no-store',
                                   body: body === undefined ? undefined : JSON.stringify(body) });
  } catch (e) {
    throw new ApiError(0, 'No connection to the quiz server. Check the Wi-Fi or hotspot and try again.');
  }
  let data = null;
  try { data = await response.json(); } catch (e) { /* not JSON */ }
  if (!response.ok) {
    const error = new ApiError(response.status, (data && data.error) || ('Server error ' + response.status));
    if (response.status === 401 && path !== '/api/login') loggedOut(error.message);
    throw error;
  }
  return data;
}

// Messages at the bottom of the screen. textContent (never innerHTML) everywhere: text from the server is shown
// as text, so a question like "What does <b> do?" can't turn into HTML or run a script.
let noticeTimer = null;
function notice(text, ok) {
  const box = $('notice');
  box.textContent = text;
  box.className = ok ? 'notice ok' : 'notice';
  box.hidden = false;
  clearTimeout(noticeTimer);
  noticeTimer = setTimeout(() => { box.hidden = true; }, 6000);
}

function show(screenId) {
  for (const id of ['login-screen', 'list-screen', 'test-screen', 'result-screen']) $(id).hidden = id !== screenId;
  const student = store.get('student');
  $('who').textContent = student && screenId !== 'login-screen' ? student.name + ' (' + student.id + ')' : '';
  $('logout').hidden = screenId === 'login-screen';
  window.scrollTo(0, 0);
}

// ---------- the server's clock ----------
// The phone's clock may be wrong. Every answer from the server carries its time ("2026-12-21T10:00:00"), and we keep
// the DIFFERENCE between the two clocks, so countdowns use server time. The server still checks every deadline itself.

let clockOffset = 0;   // server time minus phone time, in milliseconds

function parseServerTime(text) {
  const m = /^(\d{4})-(\d\d)-(\d\d)T(\d\d):(\d\d):(\d\d)/.exec(text);
  return new Date(+m[1], m[2] - 1, +m[3], +m[4], +m[5], +m[6]).getTime();
}
function syncClock(serverNowText) { clockOffset = parseServerTime(serverNowText) - Date.now(); }
function serverNow() { return Date.now() + clockOffset; }

// 75 s -> "01:15", 2 h 3 min -> "2:03:00"
function formatDuration(ms) {
  const total = Math.max(0, Math.ceil(ms / 1000));
  const h = Math.floor(total / 3600), m = Math.floor(total % 3600 / 60), s = total % 60;
  const two = (n) => String(n).padStart(2, '0');
  return h > 0 ? h + ':' + two(m) + ':' + two(s) : two(m) + ':' + two(s);
}

// ---------- login / logout ----------

function showLogin() {
  stopListTimer();
  stopTestTimer();
  show('login-screen');
}

$('login-form').addEventListener('submit', async (event) => {
  event.preventDefault();   // stay on this page (a form would normally load a new page)
  const id = $('student-id').value.trim();
  if (!id) return;
  try {
    const r = await api('POST', '/api/login', { studentId: id });
    store.set('token', r.token);
    store.set('student', { id: r.studentId, name: r.name });
    $('notice').hidden = true;   // an old "ID not found" message must not stay on the next screen
    await resumeOrList();
  } catch (e) {
    notice(e.message);
  }
});

// The token is no longer valid (e.g. the teacher restarted hosting): log in again; the attempt resumes after login.
function loggedOut(message) {
  store.del('token');
  showLogin();
  notice(message + ' Please log in again.');
}

$('logout').addEventListener('click', () => {
  if (test && !test.submitting && !confirm('Log out? Your answers so far are saved on the server, and you can '
      + 'log in again to continue, but your time keeps running.')) return;
  const attempt = store.get('attempt');
  if (attempt) store.del('answers.' + attempt.attemptId);
  for (const key of ['token', 'student', 'attempt']) store.del(key);
  test = null;
  $('student-id').value = '';
  showLogin();
});

// After login or a reload: continue the test in progress, reopen its result, or show the list.
async function resumeOrList() {
  const student = store.get('student');
  const attempt = store.get('attempt');
  if (attempt && student && attempt.studentId === student.id) {
    if (attempt.submitted) return showSavedResult(attempt.attemptId);
    return startQuiz(attempt.quizId, true);
  }
  return showList();
}

// ---------- test list with live countdowns ----------

let quizzes = [];
let listTimer = null;
let listLoadedAt = 0;

async function showList() {
  stopTestTimer();
  stopListTimer();
  show('list-screen');
  listLoadedAt = Date.now();
  try {
    const [time, list] = await Promise.all([api('GET', '/api/time'), api('GET', '/api/quizzes')]);
    syncClock(time.now);
    quizzes = list;
    listLoadedAt = Date.now();
    renderList();
    listTimer = setInterval(updateCountdowns, 1000);
  } catch (e) {
    if (e.status !== 401) notice(e.message);
  }
}

function stopListTimer() { clearInterval(listTimer); listTimer = null; }

function renderList() {
  const ul = $('quiz-list');
  ul.replaceChildren();
  $('list-empty').hidden = quizzes.length > 0;
  for (const q of quizzes) {
    const li = document.createElement('li');
    li.className = 'card';
    const h = document.createElement('h2');
    h.textContent = q.title;
    const info = document.createElement('div');
    info.className = 'muted';
    info.textContent = (q.topic ? q.topic + ' · ' : '')
        + (q.duration_minutes >= 999999 ? 'no time limit' : q.duration_minutes + ' minutes');
    const status = document.createElement('p');
    status.className = 'status';
    const button = document.createElement('button');
    button.className = 'primary';
    button.textContent = 'Start';
    button.addEventListener('click', () => startQuiz(q.id, false));
    li.append(h, info, status, button);
    q.statusEl = status;
    q.buttonEl = button;
    ul.append(li);
  }
  updateCountdowns();
}

// Every second: "Opens in 01:59" / "Open · closes in 1:45:12" / "Closed". When a test opens or closes, reload the
// list from the server (it decides the real status), at most every 5 s. Also every 30 s, to see newly imported tests.
function updateCountdowns() {
  const now = serverNow();
  let changed = false;
  for (const q of quizzes) {
    const opens = parseServerTime(q.opens_at), closes = parseServerTime(q.closes_at);
    let text, cls, canStart = false;
    if (q.alreadyAttempted) { text = 'Done ✓'; cls = 'done'; }
    else if (now < opens) { text = 'Opens in ' + formatDuration(opens - now); cls = 'upcoming'; }
    else if (now < closes) { text = 'Open · closes in ' + formatDuration(closes - now); cls = 'open'; canStart = true; }
    else { text = 'Closed'; cls = 'closed'; }
    const wasOpen = q.status === 'OPEN';
    if (!q.alreadyAttempted && canStart !== wasOpen) changed = true;
    q.statusEl.textContent = text;
    q.statusEl.className = 'status ' + cls;
    q.buttonEl.hidden = !canStart;
  }
  const age = Date.now() - listLoadedAt;
  if (age > 30000 || (changed && age > 5000)) showList();
}

// ---------- the test ----------

let test = null;        // {attemptId, quizId, title, questions, answers, endsAt, submitting}
let testTimer = null;
let saveTimer = null;
let saving = false;
let dirty = false;      // answers changed since the last successful save

// Start or resume (after a reload / lock / login): the server gives the same attempt, order and deadline again.
async function startQuiz(quizId, resuming) {
  stopListTimer();
  let r;
  try {
    r = await api('POST', '/api/quizzes/' + quizId + '/start');
  } catch (e) {
    if (e.status === 401) return;
    const attempt = store.get('attempt');
    store.del('attempt');
    if (resuming && attempt && e.status === 409 && /already submitted/i.test(e.message)) {
      return showSavedResult(attempt.attemptId);   // it was submitted, e.g. just before the page reloaded
    }
    notice(e.message);
    return showList();
  }
  const student = store.get('student');
  store.set('attempt', { studentId: student.id, quizId, attemptId: r.attemptId, submitted: false });
  syncClock(r.serverNow);
  // Time left = the server's deadline minus the server's "now", counted on from this moment on the phone.
  const endsAt = Date.now() + (parseServerTime(r.deadline) - parseServerTime(r.serverNow));
  // Answers: what the server saved, plus anything this phone chose but couldn't send yet (e.g. offline).
  const local = store.get('answers.' + r.attemptId) || {};
  const answers = Object.assign({}, r.savedAnswers || {}, local);
  test = { attemptId: r.attemptId, quizId, title: r.quiz.title, questions: r.questions, answers, endsAt,
           submitting: false };
  renderTest();
  show('test-screen');
  stopTestTimer();
  testTimer = setInterval(tick, 250);
  heartbeatTimer = setInterval(heartbeat, 10000);   // S11: "still here" for the teacher's Live page
  tick();
  reportAway();   // S12: the page was closed or reloaded while away? report that time now
  if (Object.keys(local).some((id) => (r.savedAnswers || {})[id] !== local[id])) scheduleSave();
  else setSaveState(Object.keys(answers).length ? 'Saved ✓' : '');
  if (resuming) notice('Welcome back: your test continues. The time kept running.', true);
}

function stopTestTimer() {
  clearInterval(testTimer);
  testTimer = null;
  clearInterval(heartbeatTimer);
  heartbeatTimer = null;
}

// S11: tells the server this student is still connected (the teacher sees "Disconnected" after 30 s of silence).
let heartbeatTimer = null;
function heartbeat() {
  if (test) api('POST', '/api/heartbeat').catch(() => { /* offline: the next one comes in 10 s */ });
}

function renderTest() {
  $('test-title').textContent = test.title;
  const ol = $('questions');
  ol.replaceChildren();
  test.questions.forEach((q, i) => {
    const li = document.createElement('li');
    li.className = 'question';
    const p = document.createElement('p');
    p.textContent = (i + 1) + '. ' + q.text;
    li.append(p);
    q.options.forEach((text, place) => {
      const letter = 'ABCD'[place];
      const b = document.createElement('button');
      b.className = 'option';
      b.setAttribute('aria-pressed', String(test.answers[q.id] === letter));
      const l = document.createElement('span');
      l.className = 'letter';
      l.textContent = letter;
      const t = document.createElement('span');
      t.textContent = text;
      b.append(l, t);
      b.addEventListener('click', () => choose(q.id, letter, li));
      li.append(b);
    });
    ol.append(li);
  });
  $('submit').disabled = false;
  updateProgress();
}

function choose(questionId, letter, li) {
  if (!test || test.submitting) return;
  test.answers[questionId] = letter;
  store.set('answers.' + test.attemptId, test.answers);
  li.querySelectorAll('.option').forEach((b, place) =>
      b.setAttribute('aria-pressed', String('ABCD'[place] === letter)));
  updateProgress();
  scheduleSave();
}

function updateProgress() {
  $('progress').textContent = Object.keys(test.answers).length + ' / ' + test.questions.length + ' answered';
}

// The countdown. Date.now() keeps counting while the phone is locked, so after unlocking the time is right at once.
function tick() {
  if (!test) return;
  const left = test.endsAt - Date.now();
  $('timer').textContent = formatDuration(left) + ' left';
  $('timer').classList.toggle('low', left < 60000);
  if (left <= 0 && !test.submitting) submit(true);
}

// ---------- autosave (S10-01): all answers so far, sent after every tap ----------

function setSaveState(text, problem) {
  $('save-state').textContent = text;
  $('save-state').className = problem ? 'save-state problem' : 'save-state';
}

function scheduleSave() {
  dirty = true;
  setSaveState('Saving…');
  clearTimeout(saveTimer);
  saveTimer = setTimeout(saveNow, 300);   // quick taps are sent together
}

async function saveNow() {
  if (!test || !dirty || saving || test.submitting) return;
  saving = true;
  dirty = false;
  const attemptId = test.attemptId;
  try {
    await api('PUT', '/api/attempts/' + attemptId + '/answers', { answers: test.answers });
    if (!dirty) setSaveState('Saved ✓');
  } catch (e) {
    if (e.status === 0) {
      dirty = true;
      setSaveState('Not saved yet: will retry', true);
      clearTimeout(saveTimer);
      saveTimer = setTimeout(saveNow, 3000);
    } else {
      setSaveState(e.message, true);   // e.g. "Time is up": the server no longer accepts answers
    }
  } finally {
    saving = false;
    if (dirty && test && !test.submitting) scheduleSave();
  }
}

// ---------- submit ----------

$('submit').addEventListener('click', () => {
  if (!test) return;
  const missing = test.questions.length - Object.keys(test.answers).length;
  if (missing > 0 && !confirm(missing + ' question(s) not answered. Submit anyway?')) return;
  submit(false);
});

// auto = the time ran out. The server marks it; if it arrives late (phone was locked), the server marks only the
// answers it had saved before the deadline.
async function submit(auto) {
  if (!test || test.submitting) return;
  test.submitting = true;
  clearTimeout(saveTimer);
  $('submit').disabled = true;
  notice(auto ? 'Time is up: submitting your answers…' : 'Submitting…', true);
  const attemptId = test.attemptId;
  const late = Date.now() - test.endsAt > 30000;   // more than the server's 30 s grace: e.g. the phone was locked
  await reportAway();   // S12: before the submit; after it the server ignores reports (e.g. time ran out while away)
  try {
    finish(attemptId, await api('POST', '/api/attempts/' + attemptId + '/submit', { answers: test.answers }));
    if (late) notice('The time ran out while this page was asleep: the answers saved before the deadline were marked.', true);
  } catch (e) {
    if (e.status === 0) {          // no connection: keep everything and try again
      test.submitting = false;
      $('submit').disabled = false;
      notice('No connection. Your answers are kept on this phone. ' + (auto ? 'Retrying…' : 'Tap Submit again.'));
      if (auto) setTimeout(() => { if (test && !test.submitting) submit(true); }, 5000);
    } else if (e.status === 409 && /already submitted/i.test(e.message)) {
      showSavedResult(attemptId);  // the first Submit got through before the connection dropped: show that result
    } else if (e.status !== 401) {
      store.del('attempt');
      store.del('answers.' + attemptId);
      test = null;
      notice(e.message);           // e.g. "Time was up ... not accepted"
      showList();
    }
  }
}

function finish(attemptId, result) {
  stopTestTimer();
  test = null;
  const attempt = store.get('attempt');
  if (attempt) store.set('attempt', Object.assign(attempt, { submitted: true }));
  store.del('answers.' + attemptId);
  store.del('away.' + attemptId);
  $('notice').hidden = true;
  showResult(result);
}

// ---------- result ----------

async function showSavedResult(attemptId) {
  try {
    showResult(await api('GET', '/api/attempts/' + attemptId + '/result'));
  } catch (e) {
    store.del('attempt');
    if (e.status !== 401) showList();   // e.g. the server was restarted and no longer has this result
  }
}

function showResult(r) {
  stopTestTimer();
  show('result-screen');
  $('score').textContent = r.score + ' / ' + r.total + '  (' + r.percent + '%)';
  $('meter-fill').style.width = '0';
  requestAnimationFrame(() => requestAnimationFrame(() => { $('meter-fill').style.width = r.percent + '%'; }));
  $('result-message').textContent = r.message;
  $('answers-note').textContent = r.answersNote || '';
  const ol = $('review');
  ol.replaceChildren();
  for (const item of r.review) {
    const li = document.createElement('li');
    li.className = item.correct ? 'right' : 'wrong';
    const head = document.createElement('div');
    const mark = document.createElement('span');
    mark.className = 'mark';
    mark.textContent = item.correct ? '✓ ' : '✗ ';
    head.append(mark, document.createTextNode(item.number + '. ' + item.question));
    const yours = document.createElement('div');
    yours.className = 'muted';
    yours.textContent = 'Your answer: ' + (item.yourLetter ? item.yourLetter + ') ' + item.yourText : '(none)');
    li.append(head, yours);
    if (item.correctLetter) {
      const right = document.createElement('div');
      right.className = 'muted';
      right.textContent = 'Correct: ' + item.correctLetter + ') ' + item.correctText;
      li.append(right);
    }
    ol.append(li);
  }
}

$('back-to-list').addEventListener('click', () => {
  store.del('attempt');
  showList();
});

// ---------- S12: leaving the test ----------
// Students MAY leave the page (another app, another tab, the phone locked). The page notes WHEN, and reports it when
// they are back: POST /api/attempts/{id}/focus-events {leftAt, backAt, sentAt} (this phone's clock, ms).
// The server puts it on its own clock and ignores 2 seconds or less. Kept in localStorage, so closing or reloading
// the page doesn't lose it: it is reported when the test is opened again (or at the latest before the submit).

function markAway() {
  if (!test || test.submitting) return;
  const key = 'away.' + test.attemptId;
  if (!store.get(key)) store.set(key, { leftAt: Date.now() });
}

// Reports run one after the other (a chain of promises), so a submit can wait until the last one has arrived.
let awayReport = Promise.resolve();
function reportAway() {
  awayReport = awayReport.then(sendAway);
  return awayReport;
}

async function sendAway() {
  if (!test) return;
  const attemptId = test.attemptId;
  const key = 'away.' + attemptId;
  const away = store.get(key);
  if (!away) return;
  const backAt = away.backAt || Date.now();
  store.del(key);
  try {
    const r = await api('POST', '/api/attempts/' + attemptId + '/focus-events',
                        { leftAt: away.leftAt, backAt, sentAt: Date.now() });
    if (r && r.recorded) notice('Leaving the test is recorded.');
  } catch (e) {
    if (e.status === 0) store.set(key, { leftAt: away.leftAt, backAt });   // offline: try again next time
  }
}

// ---------- phone events ----------

// Unlocked / tab shown again: check the time at once (submit if it ran out) and send unsaved answers.
// S12: hidden = the student left the test page; visible again = back (reported first).
document.addEventListener('visibilitychange', () => {
  if (document.visibilityState === 'hidden') { markAway(); return; }
  if (document.visibilityState !== 'visible') return;
  if (test) { reportAway(); tick(); saveNow(); heartbeat(); }
  else if (!$('list-screen').hidden) showList();
});
window.addEventListener('online', () => { if (test) saveNow(); });
window.addEventListener('pagehide', markAway);   // S12: the page is closed or replaced while the test runs

// ---------- start ----------

if (store.get('token')) {
  resumeOrList();
} else {
  showLogin();
}
