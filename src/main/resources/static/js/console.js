// Lab 9: the API console — a catalogue of the endpoints of labs 1–9 and a small runner.
// Plain browser JavaScript, no build step; every URL is relative, so the page works on any host and port.
'use strict';

const q = (name, value, options) => ({ name, value, in: 'query', options });
const p = (name, value) => ({ name, value, in: 'path' });

const BOOK_JSON = JSON.stringify({
    title: 'Console book', author: 'Kuat Bektursyn', year: 2026, genre: 'PROGRAMMING',
    available: true, publishedOn: '2026-11-03', tags: ['java', 'spring']
}, null, 2);

const LABS = [
    { lab: 'Lab 1 · Spring Boot & REST', items: [
        { m: 'GET', path: '/api/hello', params: [q('name', 'IITU')], title: 'Greeting' },
        { m: 'GET', path: '/api/info', title: 'Application info' },
        { m: 'GET', path: '/api/wordcount', params: [q('text', 'Spring Boot is very interesting')], title: 'Variant 7: word count' },
    ]},
    { lab: 'Lab 2 · IoC container', items: [
        { m: 'GET', path: '/api/system/notify', params: [q('text', 'IITU')], title: 'Notifier chosen by @Primary' },
        { m: 'GET', path: '/api/system/notify/html', params: [q('text', 'Hello <world>')], title: 'Variant 8: HTML notifier' },
        { m: 'GET', path: '/api/system/lifecycle', title: 'Bean lifecycle' },
        { m: 'GET', path: '/api/system/scopes', title: 'Singleton vs prototype' },
    ]},
    { lab: 'Lab 3 · Configuration', items: [
        { m: 'GET', path: '/api/config', title: '@ConfigurationProperties' },
        { m: 'GET', path: '/api/system/cache', title: 'Variant 7: app.cache' },
        { m: 'GET', path: '/actuator/env/{name}', params: [p('name', 'app.mail.retry-count')], title: 'Property source of a key' },
        { m: 'GET', path: '/actuator/health', title: 'Health' },
    ]},
    { lab: 'Lab 4 · Spring AOP', items: [
        { m: 'GET', path: '/api/system/proxy', title: 'Proxy class of the service' },
        { m: 'GET', path: '/api/books/stats', title: 'Slow method (timing aspect)' },
        { m: 'GET', path: '/api/system/audit', title: 'Audit log' },
        { m: 'DELETE', path: '/api/books/bulk', params: [q('ids', '999,998'), q('viaProxy', 'true', ['true', 'false'])], title: 'Self-invocation vs proxy' },
    ]},
    { lab: 'Lab 5 · Spring MVC', items: [
        { m: 'GET', path: '/api/books', params: [q('author', 'Bloch'), q('page', '0'), q('size', '5')], title: 'Books' },
        { m: 'GET', path: '/api/books/{id}/citation', params: [p('id', '1')], title: 'Variant 6: citation (text/plain)' },
    ]},
    { lab: 'Lab 6 · Validation & errors', items: [
        { m: 'POST', path: '/api/books', body: '{"title":"","author":"R2D2","year":3000}', title: 'Invalid body → 400 with field errors' },
        { m: 'GET', path: '/api/books/{id}', params: [p('id', '999')], title: 'Missing book → 404 ProblemDetail' },
    ]},
    { lab: 'Lab 7 · REST API & DTOs', items: [
        { m: 'GET', path: '/api/books/{id}', params: [p('id', '1')], title: 'Variant 7: HATEOAS links' },
        { m: 'POST', path: '/api/books', body: BOOK_JSON, title: 'Create → 201 + Location' },
        { m: 'PUT', path: '/api/books/{id}', params: [p('id', '1')], body: BOOK_JSON, title: 'Replace' },
        { m: 'DELETE', path: '/api/books/{id}', params: [p('id', '999')], title: 'Delete → 204 / 404' },
        { m: 'GET', path: '/v3/api-docs', title: 'OpenAPI document' },
    ]},
    { lab: 'Lab 8 · Data access', items: [
        { m: 'GET', path: '/api/books', params: [q('page', '1'), q('size', '3'), q('sort', 'year,desc')], title: 'Paging and sorting' },
        { m: 'GET', path: '/api/books', params: [q('sort', 'nosuchfield')], title: 'Unknown sort → 400' },
        { m: 'GET', path: '/api/books/scroll', params: [q('size', '3'), q('afterYear', ''), q('afterId', '')], title: 'Variant 7: keyset window' },
        { m: 'POST', path: '/api/lab8/queries', title: 'Derived + JPQL queries, bulk update' },
        { m: 'GET', path: '/api/lab8/n-plus-one', title: 'N+1 vs fetch join' },
        { m: 'GET', path: '/api/lab8/paging', params: [q('page', '1'), q('size', '3')], title: 'Page vs Slice' },
        { m: 'GET', path: '/api/lab8/scroll', title: 'Offset vs keyset' },
    ]},
    { lab: 'Lab 9 · Transactions & Flyway', items: [
        { m: 'GET', path: '/api/lab9/accounts', title: 'Accounts with @Version' },
        { m: 'POST', path: '/api/lab9/transfer', params: [q('from', '1'), q('to', '2'), q('amount', '100.00'),
            q('mode', 'NORMAL', ['NORMAL', 'FAIL_AFTER_DEBIT', 'CHECKED_EXCEPTION', 'CHECKED_WITH_ROLLBACK_FOR'])], title: 'Task A: transfer & rollback' },
        { m: 'POST', path: '/api/lab9/propagation', params: [q('inner', 'REQUIRES_NEW', ['REQUIRED', 'REQUIRES_NEW'])], title: 'Task B: propagation' },
        { m: 'POST', path: '/api/lab9/propagation/mandatory', title: 'Task B: MANDATORY without a transaction' },
        { m: 'GET', path: '/api/lab9/audit', title: 'Task B: audit rows' },
        { m: 'POST', path: '/api/lab9/isolation', params: [q('level', 'REPEATABLE_READ', ['READ_COMMITTED', 'REPEATABLE_READ', 'SERIALIZABLE'])], title: 'Task C: isolation' },
        { m: 'POST', path: '/api/lab9/optimistic-lock', title: 'Task D: optimistic-lock conflict' },
        { m: 'PUT', path: '/api/lab9/accounts/{id}', params: [p('id', '1')], body: '{"ownerName":"Alice","version":0}', title: 'Task D: stale version → 409' },
        { m: 'GET', path: '/api/lab9/migrations', title: 'Task E: flyway_schema_history' },
        { m: 'POST', path: '/api/lab9/reset', title: 'Reset Alice and Bob' },
    ]},
    { lab: 'Lab 10 · Security', items: [
        { m: 'GET', path: '/api/lab10/me', title: 'Who am I + CSRF token' },
        { m: 'POST', path: '/api/lab10/method-security', params: [q('bookId', '999999')], title: 'Task 3.2: URL rule passes, @PreAuthorize decides' },
        { m: 'DELETE', path: '/api/books/{id}', params: [p('id', '999999')], title: 'Task 3.1: DELETE as USER → 403' },
        { m: 'GET', path: '/actuator/env/{name}', params: [p('name', 'app.owner')], title: 'Actuator: ADMIN only' },
    ]},
    { lab: 'Lab 11 · Tokens', items: [
        { m: 'GET', path: '/api/lab11/sample', title: 'Task A: unsigned sample JWT' },
        { m: 'GET', path: '/api/lab11/checklist', title: 'Task B: the six validation scenarios' },
        { m: 'POST', path: '/api/lab11/mint', params: [q('person', 'alex', ['alex', 'sam', 'riley', 'sally']),
            q('defect', 'VALID', ['VALID', 'EXPIRED', 'WRONG_ISSUER', 'WRONG_AUDIENCE', 'NO_SCOPE', 'ID_TOKEN', 'FOREIGN_KEY', 'TAMPERED', 'ALG_NONE', 'ALG_HS256'])], title: 'Mint a (defective) token' },
        { m: 'GET', path: '/api/lab11/rbac', title: 'Task D: RBAC policy and requests' },
        { m: 'GET', path: '/api/lab11/abac', title: 'Task E: the four ABAC cases' },
        { m: 'GET', path: '/api/lab11/invoices/{id}', params: [p('id', 'INV-1001')], title: 'Task F: no bearer token → 401' },
        { m: 'GET', path: '/api/lab11/negative-tests', title: 'Task F: negative test cases' },
        { m: 'GET', path: '/api/lab11/audit', title: 'Task F: audit log' },
    ]},
    { lab: 'Lab 13 · Cache, @Async, @Scheduled', items: [
        { m: 'GET', path: '/api/lab13/read/{bookId}', params: [p('bookId', '1')], title: 'Task 1: cached read — SQL count, 1 then 0' },
        { m: 'GET', path: '/api/reviews', params: [q('bookId', '1')], title: 'Task 1: reviews of a book (cached)' },
        { m: 'POST', path: '/api/reviews', body: '{"bookId":1,"reviewer":"Aigerim","rating":5,"text":"Clear and useful"}', title: 'Task 1+2: add (evicts), moderation runs async' },
        { m: 'POST', path: '/api/reviews/{id}/moderate', params: [p('id', '1'), q('mode', 'async', ['async', 'self'])], title: 'Task 2: async vs self-invocation' },
        { m: 'GET', path: '/api/lab13/cache', title: 'Task 1: the cache seen from outside' },
        { m: 'GET', path: '/api/lab13/executor', title: 'Task 2: the @Async pool' },
        { m: 'POST', path: '/api/lab13/flood', params: [q('tasks', '55'), q('seconds', '3')], title: 'Defence: 55 slow tasks at once' },
        { m: 'GET', path: '/api/lab13/scheduler', title: 'Task 3: weekly digest trigger and last run' },
        { m: 'GET', path: '/actuator/caches', title: 'Task 1: Actuator caches (ADMIN)' },
    ]},
    { lab: 'Lab 12 · Task API under test', items: [
        { m: 'GET', path: '/api/tasks', params: [q('completed', '', ['', 'true', 'false']), q('page', '0'), q('size', '5'),
            q('sort', 'id', ['id', 'title', 'completed', 'createdAt']), q('direction', 'asc', ['asc', 'desc'])], title: 'Challenge: paged, sorted, filtered list' },
        { m: 'GET', path: '/api/tasks/{id}', params: [p('id', '1')], title: 'Task 2: one task (404 when missing)' },
        { m: 'POST', path: '/api/tasks', body: '{"title":"Write the lab 12 report"}', title: 'Task 2: create → 201 + Location' },
        { m: 'POST', path: '/api/tasks', body: '{"title":" "}', title: 'Task 5: blank title → 400 with field errors' },
        { m: 'PATCH', path: '/api/tasks/{id}/completed', params: [p('id', '1'), q('value', 'true', ['true', 'false'])], title: 'Task 2: update the completion status' },
        { m: 'DELETE', path: '/api/tasks/{id}', params: [p('id', '999999')], title: 'Task 2: delete → 204 / 404' },
        { m: 'GET', path: '/api/tasks', params: [q('size', '500')], title: 'Challenge: size over the limit → 400' },
    ]},
];

// Lab 10: every non-GET request needs the CSRF token of this session; a static page has no Thymeleaf
// to put it in, so it is read from /api/lab10/me and sent in the X-CSRF-TOKEN header
async function csrfHeader() {
    const response = await fetch('./api/lab10/me', { credentials: 'same-origin', headers: { Accept: 'application/json' } });
    const me = await response.json();
    return { [me.csrf.headerName]: me.csrf.token };
}

const list = document.getElementById('list');
const editor = document.getElementById('editor');
const output = document.getElementById('output');
const filter = document.getElementById('filter');

function el(tag, attrs = {}, ...children) {
    const node = document.createElement(tag);
    for (const [k, v] of Object.entries(attrs)) {
        if (k === 'class') node.className = v;
        else if (k.startsWith('on')) node.addEventListener(k.slice(2), v);
        else node.setAttribute(k, v);
    }
    for (const c of children) node.append(c);
    return node;
}

function renderList() {
    const term = filter.value.trim().toLowerCase();
    list.replaceChildren();
    LABS.forEach((group, gi) => {
        const items = group.items
            .map((item, ii) => ({ item, ii }))
            .filter(({ item }) => !term || `${group.lab} ${item.m} ${item.path} ${item.title}`.toLowerCase().includes(term));
        if (!items.length) return;
        list.append(el('h3', {}, group.lab));
        for (const { item, ii } of items) {
            const id = `${gi}-${ii}`;
            const button = el('button', { class: 'ep', type: 'button', 'data-id': id, onclick: () => select(gi, ii) },
                el('span', { class: `verb verb-${item.m}` }, item.m), item.title);
            if (location.hash === `#${id}`) button.classList.add('current');
            list.append(button);
        }
    });
}

function select(gi, ii) {
    const item = LABS[gi].items[ii];
    history.replaceState(null, '', `#${gi}-${ii}`);
    list.querySelectorAll('.ep').forEach(b => b.classList.toggle('current', b.dataset.id === `${gi}-${ii}`));
    output.replaceChildren();

    const fields = (item.params || []).map(param => {
        const input = param.options
            ? el('select', { name: param.name }, ...param.options.map(o => el('option', o === param.value ? { selected: '' } : {}, o)))
            : el('input', { name: param.name, value: param.value });
        input.dataset.in = param.in;
        return el('label', {}, `${param.name} (${param.in})`, input);
    });
    const body = item.body !== undefined ? el('textarea', { name: 'body', spellcheck: 'false' }, item.body) : null;
    const run = el('button', { type: 'submit' }, `Send ${item.m}`);
    const form = el('form', { onsubmit: e => { e.preventDefault(); send(item, form); } },
        el('p', { class: 'console-url' }, el('span', { class: `verb verb-${item.m}` }, item.m), item.path),
        el('h2', {}, item.title),
        fields.length ? el('div', { class: 'params' }, ...fields) : '',
        body ? el('label', {}, 'JSON body', body) : '',
        run);
    editor.replaceChildren(form);
}

function buildUrl(item, form) {
    let path = item.path;
    const query = new URLSearchParams();
    form.querySelectorAll('[data-in]').forEach(input => {
        if (input.dataset.in === 'path') path = path.replace(`{${input.name}}`, encodeURIComponent(input.value));
        else if (input.value !== '') query.append(input.name, input.value);
    });
    const qs = query.toString();
    return '.' + path + (qs ? `?${qs}` : '');
}

async function send(item, form) {
    const url = buildUrl(item, form);
    const init = { method: item.m, headers: { Accept: 'application/json, application/problem+json, text/plain, */*' } };
    const body = form.querySelector('textarea');
    if (body) {
        init.body = body.value;
        init.headers['Content-Type'] = 'application/json';
    }
    if (item.m !== 'GET') {
        Object.assign(init.headers, await csrfHeader());
    }
    output.replaceChildren(el('p', { class: 'muted' }, 'Sending…'));
    const started = performance.now();
    try {
        const response = await fetch(url, init);
        const ms = Math.round(performance.now() - started);
        const text = await response.text();
        showResponse(item, url, response, ms, text);
    } catch (error) {
        output.replaceChildren(el('p', { class: 'alert' }, `Request failed: ${error.message}`));
    }
}

function showResponse(item, url, response, ms, text) {
    const status = el('span', { class: response.ok ? 'status' : 'status bad' }, `${response.status} ${response.statusText}`);
    const meta = el('p', {}, status, ` ${item.m} ${decodeURI(url.slice(1))} · ${ms} ms · ${response.headers.get('content-type') || 'no body'}`);
    const location = response.headers.get('location');
    const parts = [meta];
    if (location) parts.push(el('p', {}, 'Location: ', el('code', {}, location)));

    let data = null;
    try { data = text ? JSON.parse(text) : null; } catch { /* not JSON: shown as text */ }
    // a LabReport (lab 9) is shown as a verdict with a timeline, like on the workbench page
    if (data && data.verdict && Array.isArray(data.steps)) {
        parts.push(el('p', { class: 'wb-verdict' }, data.verdict),
            el('ol', { class: 'timeline' }, ...data.steps.map(s => el('li', {}, s))));
    }
    parts.push(el('pre', {}, data !== null ? JSON.stringify(data, null, 2) : (text || '(empty body)')));
    output.replaceChildren(...parts);
}

filter.addEventListener('input', renderList);
renderList();
const [gi, ii] = location.hash.slice(1).split('-').map(Number);
if (LABS[gi] && LABS[gi].items[ii]) select(gi, ii);
