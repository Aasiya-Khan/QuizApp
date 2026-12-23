// S9: the teacher dashboard's logic. Plain JavaScript + fetch, like the student page.
// The login is an HttpOnly cookie: this script never sees it; the browser sends it with every request by itself.
// Every change sends the header "X-QuizApp: 1" (the server refuses changes without it: protection against CSRF).
'use strict';

const $ = (id) => document.getElementById(id);

class ApiError extends Error {
  constructor(status, message) { super(message); this.status = status; }
}

async function api(method, path, body) {
  let response;
  try {
    response = await fetch(path, {
      method, cache: 'no-store', credentials: 'same-origin',
      headers: { 'Content-Type': 'application/json', 'X-QuizApp': '1' },
      body: body === undefined ? undefined : JSON.stringify(body)
    });
  } catch (e) {
    throw new ApiError(0, 'No connection to the LANtern server.');
  }
  let data = null;
  try { data = await response.json(); } catch (e) { /* not JSON */ }
  if (!response.ok) {
    const error = new ApiError(response.status, (data && data.error) || ('Server error ' + response.status));
    if (response.status === 401 && path !== '/api/teacher/login') {
      error.handled = true;   // session over: the login screen is the answer, no extra message
      showLogin();
    }
    throw error;
  }
  return data;
}

let noticeTimer = null;
function notice(text, ok) {
  const box = $('notice');
  box.textContent = text;   // textContent: never HTML (names and titles come from CSV files)
  box.className = ok ? 'notice ok' : 'notice';
  box.hidden = false;
  clearTimeout(noticeTimer);
  noticeTimer = setTimeout(() => { box.hidden = true; }, 8000);
}

// Runs an action and shows its error, so every button can be written as: run(async () => { ... })
async function run(action) {
  try { await action(); } catch (e) { if (!e.handled) notice(e.message); }
}

// A table cell or a small button, made with textContent.
function td(text, cls) {
  const c = document.createElement('td');
  c.textContent = text === null || text === undefined ? '' : String(text);
  if (cls) c.className = cls;
  return c;
}
function smallButton(text, onClick, danger) {
  const b = document.createElement('button');
  b.className = 'secondary small' + (danger ? ' danger' : '');
  b.textContent = text;
  b.addEventListener('click', onClick);
  return b;
}
function readFile(input) {
  return new Promise((resolve, reject) => {
    const file = input.files[0];
    if (!file) return reject(new ApiError(400, 'Please choose a CSV file.'));
    const reader = new FileReader();
    reader.onload = () => resolve(reader.result);
    reader.onerror = () => reject(new ApiError(400, 'Cannot read the file.'));
    reader.readAsText(file);
  });
}
// "2026-12-22 09:00" (server) <-> "2026-12-22T09:00" (datetime-local input)
const toInput = (s) => s.replace(' ', 'T');
const fromInput = (s) => s.replace('T', ' ');

// ---------- login ----------

function showLogin() {
  stopRefresh();
  closeLive();
  $('app').hidden = true;
  $('logout').hidden = true;
  $('login-screen').hidden = false;
  $('password').focus();
}

$('login-form').addEventListener('submit', (e) => {
  e.preventDefault();
  run(async () => {
    await api('POST', '/api/teacher/login', { password: $('password').value });
    $('password').value = '';
    showApp();
  });
});

$('logout').addEventListener('click', () => run(async () => {
  await api('POST', '/api/teacher/logout');
  showLogin();
}));

function showApp() {
  $('login-screen').hidden = true;
  $('app').hidden = false;
  $('logout').hidden = false;
  $('notice').hidden = true;
  openTab(currentTab);
}

// ---------- tabs ----------

let currentTab = 'results';
let refreshTimer = null;
function stopRefresh() { clearInterval(refreshTimer); refreshTimer = null; }

document.querySelectorAll('.tabs button').forEach((b) => b.addEventListener('click', () => openTab(b.dataset.tab)));

function openTab(name) {
  currentTab = name;
  stopRefresh();
  closeLive();
  document.querySelectorAll('.tabs button').forEach((b) => b.setAttribute('aria-selected', String(b.dataset.tab === name)));
  document.querySelectorAll('.tab').forEach((t) => { t.hidden = t.id !== 'tab-' + name; });
  if (name === 'results') {
    run(loadResultsTab);
    refreshTimer = setInterval(() => run(loadResults), 10000);   // new submissions appear by themselves
  } else if (name === 'live') {
    run(openLive);
  } else if (name === 'tests') {
    run(loadTests);
  } else if (name === 'class') {
    run(loadClass);
  }
}

// ---------- live (S11) ----------
// The Live tab keeps a WebSocket open; the server pushes an event whenever a student logs in, starts, answers,
// submits or goes silent. On (re)connect the page loads the full snapshot first, so nothing missed while the
// connection was down is lost. Time left is counted here every second from the server's deadline.

let live = null;          // { quizId, offset, rows: [...] }  (offset = server time - this computer's time)
let socket = null;
let wantLive = false;     // false when the tab is closed: then a closed socket is not reopened
let reconnectDelay = 1000;
let reconnectTimer = null;
let liveTicker = null;

const LIVE_STATUS = {
  NOT_STARTED: ['Not started', 'status-muted'], LOGGED_IN: ['Logged in', 'status-muted'],
  WRITING: ['Writing', 'status-live'], DISCONNECTED: ['Disconnected', 'status-off'],
  TIME_UP: ['Time up · not submitted', 'status-off'], SUBMITTED: ['Submitted', 'status-done']
};

function parseServerTime(text) {
  const m = /^(\d{4})-(\d\d)-(\d\d)T(\d\d):(\d\d):(\d\d)/.exec(text);
  return new Date(+m[1], m[2] - 1, +m[3], +m[4], +m[5], +m[6]).getTime();
}

async function openLive() {
  wantLive = true;
  tests = await api('GET', '/api/teacher/quizzes');
  const select = $('live-test');
  const keep = select.value;
  select.replaceChildren();
  for (const t of tests) {
    const o = document.createElement('option');
    o.value = t.id;
    o.textContent = t.title + (t.topic ? ' (' + t.topic + ')' : '');
    select.append(o);
  }
  if (keep && tests.some((t) => String(t.id) === keep)) select.value = keep;
  if (!select.value) {
    $('live-counters').textContent = 'No tests yet: create one in the Tests tab.';
    return;
  }
  connectSocket();
  liveTicker = setInterval(renderLive, 1000);
}

function closeLive() {
  wantLive = false;
  clearTimeout(reconnectTimer);
  clearInterval(liveTicker);
  liveTicker = null;
  if (socket) { socket.onclose = null; socket.close(); socket = null; }
}

$('live-test').addEventListener('change', () => run(loadLiveSnapshot));

function setConnection(text, ok) {
  $('live-connection').textContent = text;
  $('live-connection').className = 'connection ' + (ok ? 'ok' : 'lost');
}

function connectSocket() {
  if (!wantLive) return;
  const ws = new WebSocket((location.protocol === 'https:' ? 'wss://' : 'ws://') + location.host + '/ws/teacher');
  socket = ws;
  ws.onopen = () => {
    reconnectDelay = 1000;
    setConnection('● Live', true);
    run(loadLiveSnapshot);   // the full state first: events from now on keep it up to date
  };
  ws.onmessage = (m) => applyEvent(JSON.parse(m.data));
  ws.onclose = (e) => {
    if (socket !== ws) return;
    socket = null;
    if (e.code === 4401) { showLogin(); return; }   // the teacher login ran out
    if (!wantLive) return;
    setConnection('Connection lost · reconnecting in ' + Math.round(reconnectDelay / 1000) + ' s…', false);
    reconnectTimer = setTimeout(connectSocket, reconnectDelay);
    reconnectDelay = Math.min(reconnectDelay * 2, 10000);   // 1, 2, 4, 8, 10, 10 … seconds
  };
}

async function loadLiveSnapshot() {
  const id = $('live-test').value;
  if (!id) return;
  const s = await api('GET', '/api/teacher/quizzes/' + id + '/live');
  live = { quizId: s.quizId, offset: parseServerTime(s.serverNow) - Date.now(), rows: s.rows };
  renderLive();
}

function applyEvent(ev) {
  if (!live) return;
  const row = live.rows.find((r) => r.studentId === ev.studentId);
  if (!row) {                             // e.g. a student added to the class after the snapshot
    if (ev.quizId === live.quizId) run(loadLiveSnapshot);
    return;
  }
  if (ev.type === 'loggedIn') {
    if (row.status === 'NOT_STARTED') row.status = 'LOGGED_IN';
  } else if (ev.quizId !== live.quizId) {
    return;                               // about another test
  } else if (ev.type === 'started') {
    if (row.attemptId !== ev.attemptId) Object.assign(row, { flags: 0, awaySeconds: 0 });   // a new (reset) attempt
    Object.assign(row, { status: 'WRITING', attemptId: ev.attemptId, deadline: ev.deadline,
                         answered: row.answered || 0, score: null, total: null });
  } else if (ev.type === 'answered') {
    row.answered = ev.answered;
  } else if (ev.type === 'submitted') {
    Object.assign(row, { status: 'SUBMITTED', score: ev.score, total: ev.total, answered: null });
  } else if (ev.type === 'disconnected') {
    if (row.status === 'WRITING') row.status = 'DISCONNECTED';
  } else if (ev.type === 'reconnected') {
    if (row.status === 'DISCONNECTED') row.status = 'WRITING';
  } else if (ev.type === 'focus') {        // S12: totals so far for this attempt
    Object.assign(row, { flags: ev.flags, awaySeconds: ev.awaySeconds });
  }
  renderLive();
}

// ---------- S12: suspected cheating ----------
// flags = how many times the student left the test for more than 2 s; seconds = total time away.
function formatSeconds(seconds) {
  return seconds < 60 ? seconds + 's' : Math.floor(seconds / 60) + 'm ' + String(seconds % 60).padStart(2, '0') + 's';
}
function flagText(flags, seconds) {
  return '⚠ Suspected cheating (' + flags + (flags === 1 ? ' time' : ' times') + ', total ' + formatSeconds(seconds) + ')';
}
function flagCell(flags, seconds) {
  const c = td('');
  if (flags > 0) {
    const badge = document.createElement('span');
    badge.className = 'flag';
    badge.textContent = flagText(flags, seconds);
    c.append(badge);
  }
  return c;
}

function formatLeft(ms) {
  const t = Math.max(0, Math.ceil(ms / 1000));
  const two = (n) => String(n).padStart(2, '0');
  return t >= 3600 ? Math.floor(t / 3600) + ':' + two(Math.floor(t % 3600 / 60)) + ':' + two(t % 60)
                   : two(Math.floor(t / 60)) + ':' + two(t % 60);
}

function renderLive() {
  if (!live || currentTab !== 'live') return;
  const now = Date.now() + live.offset;
  const counts = {};
  const body = $('live-table').tBodies[0];
  body.replaceChildren();
  for (const r of live.rows) {
    let status = r.status;
    const left = r.deadline ? parseServerTime(r.deadline) - now : null;
    if ((status === 'WRITING' || status === 'DISCONNECTED') && left !== null && left < -30000) status = 'TIME_UP';
    counts[status] = (counts[status] || 0) + 1;
    const [label, cls] = LIVE_STATUS[status];
    const tr = document.createElement('tr');
    tr.append(td(r.studentId), td(r.name), td(label, cls),
      td(status === 'WRITING' || status === 'DISCONNECTED' ? formatLeft(left) : '', 'num'),
      td(r.answered === null || r.answered === undefined ? '' : r.answered, 'num'),
      td(r.score === null || r.score === undefined ? '' : r.score + ' / ' + r.total, 'num'),
      flagCell(r.flags || 0, r.awaySeconds || 0));
    body.append(tr);
  }
  const names = { WRITING: 'writing', DISCONNECTED: 'disconnected', SUBMITTED: 'submitted', TIME_UP: 'time up',
                  LOGGED_IN: 'logged in', NOT_STARTED: 'not started' };
  $('live-counters').textContent = Object.keys(names).map((k) => (counts[k] || 0) + ' ' + names[k]).join(' · ');
}

// ---------- results ----------

let tests = [];

async function loadResultsTab() {
  tests = await api('GET', '/api/teacher/quizzes');
  const select = $('results-test');
  const keep = select.value;
  select.replaceChildren();
  for (const t of tests) {
    const o = document.createElement('option');
    o.value = t.id;
    o.textContent = t.title + (t.topic ? ' (' + t.topic + ')' : '') + ' · ' + t.submitted + ' submitted';
    select.append(o);
  }
  if (keep && tests.some((t) => String(t.id) === keep)) select.value = keep;
  await loadResults();
}

$('results-test').addEventListener('change', () => run(loadResults));

async function loadResults() {
  const id = $('results-test').value;
  const body = $('results-table').tBodies[0];
  if (!id) {
    body.replaceChildren();
    $('results-summary').textContent = 'No tests yet: create one in the Tests tab.';
    $('export-csv').hidden = true;
    $('export-difficulty').hidden = true;
    $('difficulty-table').tBodies[0].replaceChildren();
    return;
  }
  $('export-csv').hidden = false;
  $('export-csv').href = '/api/teacher/quizzes/' + id + '/results.csv';
  $('export-difficulty').hidden = false;
  $('export-difficulty').href = '/api/teacher/quizzes/' + id + '/difficulty.csv';
  await loadDifficulty(id);
  const rows = await api('GET', '/api/teacher/quizzes/' + id + '/results');
  body.replaceChildren();
  let submitted = 0, total = 0;
  for (const r of rows) {
    const tr = document.createElement('tr');
    const done = r.submittedAt !== null;
    if (done) { submitted++; total += r.total ? r.score / r.total : 0; }
    tr.append(td(r.studentId), td(r.name),
      td(done ? r.score + ' / ' + r.total : '', 'num'),
      td(done && r.total ? Math.round(100 * r.score / r.total) + '%' : '', 'num'),
      td(done ? 'Submitted ' + r.submittedAt.slice(11, 16) : 'Writing… (started ' + r.startedAt.slice(11, 16) + ')',
         done ? 'status-done' : 'status-live'));
    tr.append(resultFlagCell(r, tr));
    const actions = document.createElement('td');
    actions.append(smallButton('Reset', () => run(async () => {
      if (!confirm('Reset ' + r.name + "'s attempt? Their answers and score are deleted and they can start this test again.")) return;
      await api('DELETE', '/api/teacher/attempts/' + r.attemptId);
      notice('Attempt reset: ' + r.name + ' can start again.', true);
      await loadResults();
    }), true));
    tr.append(actions);
    body.append(tr);
  }
  $('results-summary').textContent = rows.length === 0 ? 'Nobody has started this test yet.'
      : rows.length + ' started · ' + submitted + ' submitted'
        + (submitted ? ' · class average ' + Math.round(100 * total / submitted) + '%' : '');
}

// S12: question difficulty for the chosen test, hardest first (the server sorts and labels).
async function loadDifficulty(id) {
  const rows = await api('GET', '/api/teacher/quizzes/' + id + '/difficulty');
  const body = $('difficulty-table').tBodies[0];
  body.replaceChildren();
  for (const d of rows) {
    const tr = document.createElement('tr');
    if (d.label === 'Hard') tr.className = 'hard';
    const level = { Hard: 'level-hard', Medium: 'level-medium', Easy: 'level-easy' }[d.label] || 'status-muted';
    tr.append(td('Q' + d.number, 'num'), td(d.text), td(d.answered, 'num'), td(d.correct, 'num'),
      td(d.percent === null ? '–' : d.percent + '%', 'num'), td(d.label === 'Hard' ? '⚠ Hard' : d.label, level));
    body.append(tr);
  }
}

// S12: the badge is a button; it opens (or closes) a row underneath with each time away.
// openFlags remembers which lists are open, so the 10-second refresh of this tab doesn't close them.
const openFlags = new Set();
function resultFlagCell(r, tr) {
  const c = td('');
  if (!r.flags) return c;
  const button = document.createElement('button');
  button.className = 'flag';
  button.textContent = flagText(r.flags, r.awaySeconds);
  let details = null;
  function setOpen(open) {
    button.setAttribute('aria-expanded', String(open));
    if (!open) { if (details) details.remove(); details = null; openFlags.delete(r.attemptId); return; }
    openFlags.add(r.attemptId);
    details = document.createElement('tr');
    details.className = 'flag-details';
    const cell = td('');
    cell.colSpan = 7;
    const list = document.createElement('ul');
    for (const e of r.timesAway) {
      const li = document.createElement('li');
      li.textContent = 'Left ' + e.leftAt.slice(11, 19) + ', back ' + e.backAt.slice(11, 19)
                       + ' · away ' + formatSeconds(e.secondsAway);
      list.append(li);
    }
    cell.append(list);
    details.append(cell);
    tr.after(details);
  }
  button.addEventListener('click', () => setOpen(!details));
  c.append(button);
  if (openFlags.has(r.attemptId)) queueMicrotask(() => setOpen(true));   // after tr is in the table
  else button.setAttribute('aria-expanded', 'false');
  return c;
}

// ---------- tests ----------

let editingId = null;           // null = the form creates a new test
let editingQuestions = false;   // true = the form changes the questions of test editingId, false = its details

// S14: the question editor. It only collects text: the typed questions become CSV text and go through the same
// requests as a CSV file, so every rule (empty, too long, correct = A-D) is checked in one place, ImportService.

const QUESTION_HEADER = 'question,option_a,option_b,option_c,option_d,correct';
let unchangedCsv = '';   // the editor's content when it was last filled: different now = unsaved typing

// A cell with a comma, a quote or a line break goes in "quotes"; a quote inside it is doubled.
const csvCell = (text) => /[",\r\n]/.test(text) ? '"' + text.replace(/"/g, '""') + '"' : text;
const rowCsv = (row) => [...row.querySelectorAll('textarea, select')].map((field) => csvCell(field.value)).join(',');
const editorCsv = () => [QUESTION_HEADER, ...[...$('q-rows').children].map(rowCsv)].join('\n') + '\n';

function field(labelText, element, value) {
  const label = document.createElement('label');
  element.value = value || '';
  label.append(labelText, element);
  return label;
}
function textArea(rows) {
  const t = document.createElement('textarea');
  t.rows = rows;
  return t;
}

// Adds one question; q = { questionText, optionA … optionD, correctOption } or nothing for an empty one.
function addQuestion(q = {}) {
  const row = document.createElement('div');
  row.className = 'question';
  const head = document.createElement('div');
  head.className = 'question-head';
  head.append(document.createElement('strong'), smallButton('Remove', () => {
    row.remove();
    if (!$('q-rows').children.length) addQuestion();
    numberQuestions();
  }, true));
  head.lastChild.type = 'button';   // inside a form, a button without a type would submit it
  const options = document.createElement('div');
  options.className = 'grid';
  for (const letter of 'ABCD') options.append(field('Option ' + letter, textArea(1), q['option' + letter]));
  const correct = document.createElement('select');
  correct.add(new Option('Choose…', ''));
  for (const letter of 'ABCD') correct.add(new Option(letter, letter));
  row.append(head, field('Question', textArea(2), q.questionText), options,
    field('Correct option', correct, q.correctOption));
  $('q-rows').append(row);
  numberQuestions();
  return row;
}

// "Question 2 (line 3)": the server's messages name the CSV line; a line break inside a question moves the next ones.
function numberQuestions() {
  let line = 2;   // line 1 is the header
  [...$('q-rows').children].forEach((row, i) => {
    row.querySelector('strong').textContent = 'Question ' + (i + 1) + ' (line ' + line + ')';
    row.querySelector('button').setAttribute('aria-label', 'Remove question ' + (i + 1));
    line += rowCsv(row).split('\n').length;
  });
}

function setQuestions(questions) {
  $('q-rows').replaceChildren();
  questions.forEach((q) => addQuestion(q));
  if (!questions.length) addQuestion();
  unchangedCsv = editorCsv();
}

function showSource() {
  $('q-editor').hidden = !$('q-type').checked;
  $('t-file-label').hidden = $('q-type').checked;
}

// The CSV text to send: typed in the editor or read from the chosen file.
const questionsCsv = async () => $('q-type').checked ? editorCsv() : readFile($('t-file'));

const mayDiscard = () => editorCsv() === unchangedCsv || confirm('Discard the questions you typed and did not save?');

$('q-type').addEventListener('change', showSource);
$('q-import').addEventListener('change', showSource);
$('q-rows').addEventListener('input', numberQuestions);
$('q-add').addEventListener('click', () => addQuestion().querySelector('textarea').focus());

async function loadTests() {
  tests = await api('GET', '/api/teacher/quizzes');
  const body = $('tests-table').tBodies[0];
  body.replaceChildren();
  for (const t of tests) {
    const tr = document.createElement('tr');
    tr.append(td(t.title), td(t.topic), td(t.opens), td(t.closes),
      td(t.durationMinutes >= 999999 ? 'no limit' : t.durationMinutes, 'num'), td(t.questions, 'num'),
      td(t.started + ' / ' + t.submitted, 'num'));
    const actions = document.createElement('td');
    actions.append(
      smallButton('Edit', () => startEdit(t)),
      smallButton('Edit questions', () => run(() => startQuestions(t))),
      smallButton('Delete', () => run(async () => {
        if (!confirm('Delete "' + t.title + '"' + (t.started ? ' and the results of ' + t.started + ' student(s)' : '')
            + '? This cannot be undone.')) return;
        await api('DELETE', '/api/teacher/quizzes/' + t.id);
        notice('Test deleted.', true);
        if (editingId === t.id) resetForm();
        await loadTests();
      }), true));
    tr.append(actions);
    body.append(tr);
  }
  if (tests.length === 0) {
    const tr = document.createElement('tr');
    const c = td('No tests yet. Create one below.');
    c.colSpan = 8;
    tr.append(c);
    body.append(tr);
  }
}

function startEdit(t) {
  if (!mayDiscard()) return;
  resetForm();
  editingId = t.id;
  $('test-form-title').textContent = 'Edit "' + t.title + '"';
  $('t-title').value = t.title;
  $('t-topic').value = t.topic || '';
  $('t-opens').value = toInput(t.opens);
  $('t-closes').value = toInput(t.closes);
  $('t-duration').value = t.durationMinutes;
  $('t-questions').hidden = true;       // questions are changed with "Edit questions"
  $('t-save').textContent = 'Save changes';
  $('t-cancel').hidden = false;
  $('t-title').focus();
}

// S14: loads the saved questions into the editor; "Save questions" replaces all of them. Whether that is still
// allowed (nobody has started) is decided by the server when saving.
async function startQuestions(t) {
  const questions = await api('GET', '/api/teacher/quizzes/' + t.id + '/questions');
  if (!mayDiscard()) return;
  resetForm();
  editingId = t.id;
  editingQuestions = true;
  $('test-form-title').textContent = 'Edit questions of "' + t.title + '"';
  $('t-details').hidden = true;
  $('t-details').disabled = true;       // disabled: the empty required fields don't block the form
  setQuestions(questions);
  $('t-save').textContent = 'Save questions';
  $('t-cancel').hidden = false;
  $('q-rows').querySelector('textarea').focus();
}

function resetForm() {
  editingId = null;
  editingQuestions = false;
  $('t-details').hidden = false;
  $('t-details').disabled = false;
  $('test-form').reset();
  $('test-form-title').textContent = 'New test';
  $('t-questions').hidden = false;
  showSource();
  setQuestions([]);
  $('t-save').textContent = 'Create test';
  $('t-cancel').hidden = true;
}
$('t-cancel').addEventListener('click', () => { if (mayDiscard()) resetForm(); });
resetForm();   // starts with one empty question

$('test-form').addEventListener('submit', (e) => {
  e.preventDefault();
  run(async () => {
    if (editingQuestions) return saveQuestions();
    const t = { title: $('t-title').value, topic: $('t-topic').value, opens: fromInput($('t-opens').value),
                closes: fromInput($('t-closes').value), duration: $('t-duration').value };
    if (editingId === null) {
      t.csv = await questionsCsv();
      await api('POST', '/api/teacher/quizzes', t);
      notice('Test "' + t.title + '" created.', true);
    } else {
      await api('PUT', '/api/teacher/quizzes/' + editingId, t);
      notice('Test "' + t.title + '" saved.', true);
    }
    resetForm();
    await loadTests();
  });
});

async function saveQuestions() {
  const csv = await questionsCsv();
  if ($('q-import').checked && !confirm('Replace all questions of this test with the ones in the file?')) return;
  const r = await api('PUT', '/api/teacher/quizzes/' + editingId + '/questions', { csv });
  notice(r.questions + ' questions saved.', true);
  resetForm();
  await loadTests();
}

// ---------- class ----------

async function loadClass() {
  const students = await api('GET', '/api/teacher/students');
  const body = $('class-table').tBodies[0];
  body.replaceChildren();
  for (const s of students) {
    const tr = document.createElement('tr');
    tr.append(td(s.studentId), td(s.name));
    const actions = document.createElement('td');
    actions.append(smallButton('Remove', () => run(async () => {
      if (!confirm('Remove ' + s.name + ' (' + s.studentId + ') from the class? Their results are deleted too.')) return;
      await api('DELETE', '/api/teacher/students/' + encodeURIComponent(s.studentId));
      notice(s.name + ' removed.', true);
      await loadClass();
    }), true));
    tr.append(actions);
    body.append(tr);
  }
  $('class-summary').textContent = students.length + ' students';
}

$('student-form').addEventListener('submit', (e) => {
  e.preventDefault();
  run(async () => {
    const s = await api('POST', '/api/teacher/students', { studentId: $('s-id').value, name: $('s-name').value });
    notice(s.name + ' added.', true);
    $('student-form').reset();
    await loadClass();
  });
});

$('class-file').addEventListener('change', () => run(async () => {
  const csv = await readFile($('class-file'));
  $('class-file').value = '';
  const r = await api('POST', '/api/teacher/students/import', { csv });
  notice(r.message, true);
  await loadClass();
}));

// ---------- start: already logged in (cookie still valid)? ----------

api('GET', '/api/teacher/me').then(showApp).catch(() => showLogin());
