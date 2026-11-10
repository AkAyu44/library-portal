// Lab 10: the security workbench — runs the access matrix (task 3.4), the CSRF experiment (task 4)
// and the method-security call (task 3.2) from the current browser session.
'use strict';

const meta = name => document.querySelector(`meta[name="${name}"]`).content;
const CSRF = { token: meta('_csrf'), header: meta('_csrf_header'), parameter: meta('_csrf_parameter') };
const COLUMN = document.body.dataset.column;                 // anonymous | user | admin | reader …
const COLUMNS = ['anonymous', 'user', 'admin'];
const STORE = 'lab10.matrix';

// a book the form accepts (every field of BookForm is valid), so only security can refuse it
function bookForm(title, withToken) {
    const form = new URLSearchParams({
        title, author: 'Csrf Demo', year: '2020', genre: 'NOVEL', publishedOn: '2020-01-01', available: 'true'
    });
    if (withToken) form.append(CSRF.parameter, CSRF.token);
    return form;
}

const ROWS = [
    { key: 'root', label: 'GET /', request: () => ({ url: './' }) },
    { key: 'books', label: 'GET /books', request: () => ({ url: 'books' }) },
    { key: 'create', label: 'POST /books (create)', request: () => ({
        url: 'books', init: { method: 'POST', body: bookForm(`Matrix check ${new Date().toISOString()}`, true) } }) },
    { key: 'admin', label: 'GET /admin', request: () => ({ url: 'admin' }) },
    { key: 'nowhere', label: 'GET /nowhere (no rule)', request: () => ({ url: 'nowhere' }) },
];

/**
 * fetch() follows redirects, so a 302 is recognised by where it ended:
 * on /login — the authentication entry point; anywhere else — a normal redirect (PRG after a create).
 * X-Requested-With keeps these probes out of the saved-request cache of the login page.
 */
async function probe({ url, init = {} }) {
    const response = await fetch(url, {
        ...init, credentials: 'same-origin',
        headers: { 'X-Requested-With': 'XMLHttpRequest', ...(init.headers || {}) }
    });
    const path = new URL(response.url).pathname;
    if (response.redirected && path.endsWith('/login')) return { code: '302 → /login', tone: 'login' };
    if (response.redirected) return { code: `302 → ${path}`, tone: 'ok' };
    return { code: String(response.status), tone: response.ok ? 'ok' : 'deny' };
}

function load() {
    try { return JSON.parse(localStorage.getItem(STORE)) || {}; } catch { return {}; }
}

function save(data) {
    try { localStorage.setItem(STORE, JSON.stringify(data)); } catch { /* private mode: keep it on screen only */ }
}

function render(data) {
    const table = document.getElementById('matrix');
    const columns = COLUMNS.includes(COLUMN) ? COLUMNS : [...COLUMNS, COLUMN];
    table.replaceChildren();
    const head = table.insertRow();
    ['Request', ...columns].forEach(c => {
        const th = document.createElement('th');
        th.textContent = c === 'anonymous' ? 'Anonymous' : c;
        if (c === COLUMN) th.className = 'current';
        head.append(th);
    });
    for (const row of ROWS) {
        const tr = table.insertRow();
        tr.insertCell().textContent = row.label;
        for (const c of columns) {
            const cell = tr.insertCell();
            const result = data[c] && data[c][row.key];
            cell.textContent = result ? result.code : '—';
            if (result) cell.className = `res res-${result.tone}`;
        }
    }
}

async function runMatrix(button) {
    button.disabled = true;
    const data = load();
    data[COLUMN] = {};
    for (const row of ROWS) {
        try {
            data[COLUMN][row.key] = await probe(row.request());
        } catch (error) {
            data[COLUMN][row.key] = { code: 'error', tone: 'deny' };
        }
        render(data);
    }
    save(data);
    button.disabled = false;
}

async function runCsrf(withToken) {
    const out = document.getElementById('csrf-out');
    out.textContent = 'Sending…';
    const title = `${withToken ? 'Genuine' : 'Forged'} ${new Date().toISOString()}`;
    const result = await probe({ url: 'books', init: { method: 'POST', body: bookForm(title, withToken) } });
    const explain = {
        '403': withToken ? 'refused by authorization: your role may not create books (CSRF passed)'
                         : 'refused by CsrfFilter — no token, so the session cookie alone is not enough',
        '302 → /books': 'accepted: the book was created and the browser followed the redirect to /books',
        '302 → /login': 'the token passed, but an anonymous visitor is sent to the login page',
    };
    out.replaceChildren();
    const p = document.createElement('p');
    const status = document.createElement('span');
    status.className = `status ${result.tone === 'ok' ? '' : 'bad'}`;
    status.textContent = result.code;
    p.append(status, ` POST /books ${withToken ? 'with' : 'without'} _csrf — ${explain[result.code] || ''}`);
    out.append(p);
}

async function runMethod() {
    const out = document.getElementById('method-out');
    out.textContent = 'Calling…';
    const response = await fetch('api/lab10/method-security?bookId=999999', {
        method: 'POST', credentials: 'same-origin', headers: { [CSRF.header]: CSRF.token, Accept: 'application/json' }
    });
    out.replaceChildren();
    if (!response.ok) {
        out.textContent = `${response.status} ${response.statusText}`;
        return;
    }
    const report = await response.json();
    out.className = report.verdict.startsWith('REFUSED') ? 'wb-warn' : '';
    const verdict = document.createElement('p');
    verdict.className = 'wb-verdict';
    verdict.textContent = report.verdict;
    const list = document.createElement('ol');
    list.className = 'timeline';
    report.steps.forEach(s => { const li = document.createElement('li'); li.textContent = s; list.append(li); });
    out.append(verdict, list);
}

document.getElementById('run-matrix').addEventListener('click', e => runMatrix(e.currentTarget));
document.getElementById('clear-matrix').addEventListener('click', () => { save({}); render({}); });
document.querySelectorAll('[data-csrf]').forEach(b =>
    b.addEventListener('click', () => runCsrf(b.dataset.csrf === 'with')));
const methodButton = document.getElementById('run-method');
if (methodButton) methodButton.addEventListener('click', runMethod);
render(load());
