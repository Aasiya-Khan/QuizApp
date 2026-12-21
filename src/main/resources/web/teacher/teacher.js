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
    throw new ApiError(0, 'No connection to the QuizApp server.');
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
  document.querySelectorAll('.tabs button').forEach((b) => b.setAttribute('aria-selected', String(b.dataset.tab === name)));
  document.querySelectorAll('.tab').forEach((t) => { t.hidden = t.id !== 'tab-' + name; });
  if (name === 'results') {
    run(loadResultsTab);
    refreshTimer = setInterval(() => run(loadResults), 10000);   // new submissions appear by themselves
  } else if (name === 'tests') {
    run(loadTests);
  } else if (name === 'class') {
    run(loadClass);
  }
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
    return;
  }
  $('export-csv').hidden = false;
  $('export-csv').href = '/api/teacher/quizzes/' + id + '/results.csv';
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

// ---------- tests ----------

let editingId = null;   // null = the form creates a new test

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
      smallButton('New questions…', () => chooseQuestions(t)),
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
  editingId = t.id;
  $('test-form-title').textContent = 'Edit "' + t.title + '"';
  $('t-title').value = t.title;
  $('t-topic').value = t.topic || '';
  $('t-opens').value = toInput(t.opens);
  $('t-closes').value = toInput(t.closes);
  $('t-duration').value = t.durationMinutes;
  $('t-file-label').hidden = true;      // questions are changed with "New questions…"
  $('t-save').textContent = 'Save changes';
  $('t-cancel').hidden = false;
  $('t-title').focus();
}

function resetForm() {
  editingId = null;
  $('test-form').reset();
  $('test-form-title').textContent = 'New test';
  $('t-file-label').hidden = false;
  $('t-save').textContent = 'Create test';
  $('t-cancel').hidden = true;
}
$('t-cancel').addEventListener('click', resetForm);

$('test-form').addEventListener('submit', (e) => {
  e.preventDefault();
  run(async () => {
    const t = { title: $('t-title').value, topic: $('t-topic').value, opens: fromInput($('t-opens').value),
                closes: fromInput($('t-closes').value), duration: $('t-duration').value };
    if (editingId === null) {
      t.csv = await readFile($('t-file'));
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

let questionsFor = null;
function chooseQuestions(t) {
  questionsFor = t;
  $('questions-file').value = '';
  $('questions-file').click();
}
$('questions-file').addEventListener('change', () => run(async () => {
  const csv = await readFile($('questions-file'));
  if (!confirm('Replace all questions of "' + questionsFor.title + '" with this file?')) return;
  const r = await api('PUT', '/api/teacher/quizzes/' + questionsFor.id + '/questions', { csv });
  notice(r.questions + ' questions saved for "' + questionsFor.title + '".', true);
  await loadTests();
}));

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
