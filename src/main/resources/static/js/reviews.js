// Lab 13: the reviews workbench — cache (task 1), @Async (task 2) and the scheduler (task 3) behind buttons.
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
    const ms = Math.round(performance.now() - started);
    $('last-call').textContent = `${method} ${path} → ${response.status} ${response.statusText} · ${ms} ms`;
    return { response, data, ms };
}

function line(kind, text) {
    return el('p', { class: kind === 'error' ? 'alert' : 'status' }, text);
}

function problemText({ data, response }) {
    if (data && data.errors) return Object.entries(data.errors).map(([f, m]) => `${f}: ${m}`).join('; ');
    return (data && (data.detail || data.title)) || `${response.status} ${response.statusText}`;
}

const bookId = () => $('book-id').value;

async function loadReviews() {
    const result = await call('GET', `api/reviews?bookId=${encodeURIComponent(bookId())}`);
    const body = $('reviews').tBodies[0];
    if (!result.response.ok) { body.replaceChildren(el('tr', {}, el('td', { colspan: '6' }, problemText(result)))); return; }
    const rows = result.data.reviews.map(review => el('tr', {},
        el('td', {}, String(review.id)),
        el('td', {}, review.reviewer),
        el('td', {}, String(review.rating)),
        el('td', {}, review.text),
        el('td', {}, el('span', { class: 'pill' }, review.status)),
        el('td', {}, rowActions(review))));
    body.replaceChildren(...(rows.length ? rows : [el('tr', {}, el('td', { colspan: '6' }, 'No visible reviews'))]));
}

function rowActions(review) {
    const pick = el('button', { type: 'button', class: 'btn-small' }, 'Use id');
    pick.addEventListener('click', () => { $('review-id').value = review.id; });
    const remove = el('button', { type: 'button', class: 'btn-small btn-ghost' }, 'Delete');
    remove.addEventListener('click', async () => {
        await call('DELETE', `api/reviews/${review.id}`);
        await loadReviews();
    });
    return el('span', {}, pick, ' ', remove);
}

// ---- task 1: the same read twice, and what it cost
$('read-form').addEventListener('submit', async event => {
    event.preventDefault();
    const result = await call('GET', `api/lab13/read/${encodeURIComponent(bookId())}`);
    if (!result.response.ok) { $('read-result').replaceChildren(line('error', problemText(result))); return; }
    const d = result.data;
    $('read-result').replaceChildren(line('ok',
        `${d.sqlStatements} SQL statement(s) · ${d.source} · ${d.elapsedMicros} µs · ${d.reviews} review(s), average ${d.averageRating}`));
    await loadReviews();
});

$('add-form').addEventListener('submit', async event => {
    event.preventDefault();
    const result = await call('POST', 'api/reviews', {
        bookId: Number(bookId()), reviewer: $('reviewer').value, rating: Number($('rating').value), text: $('text').value
    });
    $('read-result').replaceChildren(result.response.ok
        ? line('ok', `Created review ${result.data.id} (${result.data.status}) in ${result.ms} ms; the moderation runs on an async- thread`)
        : line('error', problemText(result)));
    await loadReviews();
});

$('cache-btn').addEventListener('click', async () => {
    const result = await call('GET', 'api/lab13/cache');
    $('cache-out').textContent = JSON.stringify(result.data, null, 2);
});

// ---- task 2: async versus self-invocation, and the pool
$('moderate-form').addEventListener('submit', async event => {
    event.preventDefault();
    const id = $('review-id').value;
    if (!id) { $('moderate-result').replaceChildren(line('error', 'Pick a review id from the table first')); return; }
    const result = await call('POST', `api/reviews/${encodeURIComponent(id)}/moderate?mode=${$('mode').value}`);
    $('moderate-result').replaceChildren(result.response.ok || result.response.status === 202
        ? line('ok', `${result.response.status} in ${result.ms} ms — ${JSON.stringify(result.data)}`)
        : line('error', problemText(result)));
    await loadReviews();
});

$('flood-btn').addEventListener('click', async () => {
    const result = await call('POST', 'api/lab13/flood?tasks=55&seconds=3');
    $('executor-out').textContent = JSON.stringify(result.data, null, 2);
});

$('executor-btn').addEventListener('click', async () => {
    const result = await call('GET', 'api/lab13/executor');
    $('executor-out').textContent = JSON.stringify(result.data, null, 2);
});

// ---- task 3
$('scheduler-btn').addEventListener('click', async () => {
    const result = await call('GET', 'api/lab13/scheduler');
    $('scheduler-out').textContent = JSON.stringify(result.data, null, 2);
});

loadReviews();
