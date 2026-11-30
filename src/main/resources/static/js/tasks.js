// Lab 12: the tasks workbench — a thin client of /api/tasks (create, complete, delete, page, sort).
// Everything is rendered with textContent, never innerHTML.
'use strict';

const meta = name => document.querySelector(`meta[name="${name}"]`).content;
const CSRF = { token: meta('_csrf'), header: meta('_csrf_header') };
const $ = id => document.getElementById(id);

function el(tag, attrs = {}, ...children) {
    const node = document.createElement(tag);
    for (const [key, value] of Object.entries(attrs)) node.setAttribute(key, value);
    node.append(...children);
    return node;
}

async function call(method, path, body) {
    const headers = { Accept: 'application/json' };
    if (method !== 'GET') headers[CSRF.header] = CSRF.token;
    if (body) headers['Content-Type'] = 'application/json';
    const started = performance.now();
    const response = await fetch(path, {
        method, headers, credentials: 'same-origin', body: body ? JSON.stringify(body) : undefined
    });
    const text = await response.text();
    let data = null;
    try { data = text ? JSON.parse(text) : null; } catch { /* not JSON */ }
    $('last-call').textContent =
        `${method} ${path} → ${response.status} ${response.statusText} · ${Math.round(performance.now() - started)} ms`;
    return { response, data };
}

function show(kind, text) {
    $('message').replaceChildren(el('p', { class: kind === 'error' ? 'alert' : 'status' }, text));
}

function problemText({ data, response }) {
    if (data && data.errors) return Object.entries(data.errors).map(([f, m]) => `${f}: ${m}`).join('; ');
    return (data && (data.detail || data.title)) || `${response.status} ${response.statusText}`;
}

function query() {
    const params = new URLSearchParams({
        page: $('page').value, size: $('size').value, sort: $('sort').value, direction: $('direction').value
    });
    if ($('completed').value) params.set('completed', $('completed').value);
    return `api/tasks?${params}`;
}

async function load() {
    const result = await call('GET', query());
    if (!result.response.ok) { show('error', problemText(result)); return; }
    const { items, page, totalElements, totalPages } = result.data;
    $('summary').textContent = `page ${page + 1} of ${Math.max(totalPages, 1)} · ${totalElements} tasks`;
    const rows = items.map(task => el('tr', {},
        el('td', {}, String(task.id)),
        el('td', {}, task.title),
        el('td', {}, el('span', { class: 'pill' }, task.completed ? 'completed' : 'open')),
        el('td', {}, task.createdAt.replace('T', ' ').slice(0, 19)),
        el('td', {}, actions(task))));
    $('tasks').tBodies[0].replaceChildren(...rows);
    if (items.length === 0) {
        $('tasks').tBodies[0].replaceChildren(el('tr', {}, el('td', { colspan: '5' }, 'No tasks on this page')));
    }
}

function actions(task) {
    const toggle = el('button', { type: 'button', class: 'btn-small' }, task.completed ? 'Reopen' : 'Complete');
    toggle.addEventListener('click', async () => {
        const result = await call('PATCH', `api/tasks/${task.id}/completed?value=${!task.completed}`);
        if (!result.response.ok) show('error', problemText(result));
        await load();
    });
    const remove = el('button', { type: 'button', class: 'btn-small btn-ghost' }, 'Delete');
    remove.addEventListener('click', async () => {
        const result = await call('DELETE', `api/tasks/${task.id}`);
        show(result.response.ok ? 'ok' : 'error',
            result.response.ok ? `Task ${task.id} deleted (204)` : problemText(result));
        await load();
    });
    return el('span', {}, toggle, ' ', remove);
}

$('create').addEventListener('submit', async event => {
    event.preventDefault();
    const result = await call('POST', 'api/tasks', { title: $('title').value });
    if (result.response.ok) {
        show('ok', `Created task ${result.data.id} (201, Location: ${result.response.headers.get('location')})`);
        $('title').value = '';
        await load();
    } else {
        show('error', problemText(result));
    }
});

$('query').addEventListener('submit', event => { event.preventDefault(); load(); });
load();
