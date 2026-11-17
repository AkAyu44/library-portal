// Lab 11: the token workbench — tasks A–F from the browser. Everything is rendered with textContent,
// never innerHTML: a pasted token is attacker-controlled text.
'use strict';

const meta = name => document.querySelector(`meta[name="${name}"]`).content;
const CSRF = { header: meta('_csrf_header'), token: meta('_csrf') };
const CLIENT_ID = meta('client-id');
const $ = id => document.getElementById(id);

function el(tag, attrs = {}, ...children) {
    const node = document.createElement(tag);
    for (const [k, v] of Object.entries(attrs)) {
        if (k === 'class') node.className = v; else node.setAttribute(k, v);
    }
    node.append(...children);
    return node;
}

async function api(path, { method = 'GET', body, headers = {} } = {}) {
    const init = { method, credentials: 'same-origin', headers: { Accept: 'application/json', ...headers } };
    if (method !== 'GET') init.headers[CSRF.header] = CSRF.token;
    if (body !== undefined) {
        init.body = JSON.stringify(body);
        init.headers['Content-Type'] = 'application/json';
    }
    const response = await fetch(path, init);
    let data = null;
    try { data = await response.json(); } catch { /* an empty or non-JSON body */ }
    return { status: response.status, data };
}

function table(target, header, rows, rowClass) {
    target.replaceChildren();
    const head = target.insertRow();
    header.forEach(h => head.append(el('th', {}, h)));
    for (const row of rows) {
        const tr = target.insertRow();
        const cls = rowClass && rowClass(row);
        if (cls) tr.className = cls;
        row.forEach(cell => {
            const td = tr.insertCell();
            if (cell instanceof Node) td.append(cell); else td.textContent = cell;
        });
    }
    return target;
}

const pill = (text, ok) => el('span', { class: `status ${ok ? '' : 'bad'}` }, text);
const statusPill = s => el('span', { class: `status st-${s.toLowerCase()}` }, s);
const checksRows = checks => checks.map(c => [c.name, statusPill(c.status), c.detail]);
const json = value => el('pre', { class: 'json' }, JSON.stringify(value, null, 2));
const checksTable = (header, checks) => el('div', { class: 'table-wrap' },
    table(el('table', { class: 'wb-table' }), header, checksRows(checks)));

// ---------------------------------------------------------------------------------- task A
async function inspect() {
    const out = $('inspect-out');
    out.replaceChildren('Inspecting…');
    const { data } = await api('api/lab11/inspect', { method: 'POST', body: { token: $('token-input').value } });
    out.replaceChildren();
    if (!data.decodable) {
        out.append(pill('NOT A JWT', false), checksTable(['Check', 'Result', 'Detail'], data.checks));
        return;
    }
    out.append(el('p', { class: 'token-parts' },
        el('span', { class: 'tp-header' }, data.parts[0]), '.',
        el('span', { class: 'tp-payload' }, data.parts[1]), '.',
        el('span', { class: 'tp-signature' }, data.parts[2] || '(empty)')));
    out.append(el('div', { class: 'wb-grid' },
        el('div', {}, el('h3', {}, 'Header'), json(data.header)),
        el('div', {}, el('h3', {}, 'Payload'), json(data.payload))));
    out.append(el('h3', {}, 'Claims'), el('div', { class: 'table-wrap' },
        table(el('table', { class: 'wb-table' }), ['Claim', 'Value', 'Meaning'],
            data.claims.map(c => [el('code', {}, c.claim), c.value, c.meaning]))));
    out.append(el('h3', {}, 'Signature and validation'),
        el('p', { class: 'wb-verdict' + (data.accepted ? '' : ' bad-verdict') },
            data.accepted ? 'ACCEPTED — every check passed' : 'REJECTED — decoding worked, trust did not'),
        checksTable(['Check', 'Result', 'Detail'], data.checks));
}

async function mint(defect) {
    const { status, data } = await api(`api/lab11/mint?person=alex&defect=${defect}`, { method: 'POST' });
    if (status === 200) { $('token-input').value = data.token; await inspect(); }
}

async function loadSample() {
    const { data } = await api('api/lab11/sample');
    $('token-input').value = data.token;
    await inspect();
}

// ---------------------------------------------------------------------------------- task B
async function runChecklist() {
    const { data } = await api('api/lab11/checklist');
    table($('checklist-table'), ['Check', 'Scenario', 'Expected', 'Actual', 'Why'],
        data.map(r => [r.check, r.scenario, r.expected, pill(r.actual, r.pass), r.detail]));
}

// ---------------------------------------------------------------------------------- task C
const EVENTS = [
    'The client exchanges the authorization code and its PKCE code_verifier at the token endpoint.',
    'The user authenticates and grants the requested consent.',
    'The client creates a code_verifier and derives a code_challenge.',
    'The authorization server returns tokens to the client.',
    'The client redirects the user to the authorization endpoint with state, redirect URI, scopes, and code_challenge.',
    'The authorization server redirects to the registered redirect URI with an authorization code.'];
const CORRECT_ORDER = [5, 3, 1, 6, 2, 4];

function buildOrder() {
    const t = $('order-table');
    EVENTS.forEach((text, i) => {
        const select = el('select', { 'aria-label': `position of event ${i + 1}` },
            el('option', { value: '' }, '–'), ...[1, 2, 3, 4, 5, 6].map(n => el('option', { value: n }, String(n))));
        const tr = t.insertRow();
        tr.insertCell().append(select);
        tr.insertCell().textContent = text;
    });
}

function checkOrder() {
    const picks = [...document.querySelectorAll('#order-table select')].map(s => Number(s.value));
    const right = picks.map((p, i) => p === CORRECT_ORDER[i]);
    document.querySelectorAll('#order-table tr').forEach((tr, i) => { tr.className = right[i] ? 'ok-row' : 'bad-row'; });
    $('order-out').replaceChildren(el('p', {}, right.every(Boolean)
        ? 'Correct: 5, 3, 1, 6, 2, 4 for the statements as printed.'
        : `${right.filter(Boolean).length} of 6 in the right place. Order of events: PKCE secret, redirect with state, login and consent, code, exchange, tokens.`));
}

const base64url = bytes => btoa(String.fromCharCode(...bytes))
    .replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
const randomString = n => base64url(crypto.getRandomValues(new Uint8Array(n)));
const s256 = async verifier => base64url(new Uint8Array(
    await crypto.subtle.digest('SHA-256', new TextEncoder().encode(verifier))));

async function startFlow() {
    const verifier = randomString(48);
    const challenge = await s256(verifier);
    const state = randomString(16);
    const nonce = randomString(16);
    const redirectUri = `${location.origin}/tokens/callback`;
    const flow = { clientId: CLIENT_ID, verifier, state, redirectUri, steps: [
        `1. code_verifier created in the browser (${verifier.slice(0, 8)}…), sent only at step 7`,
        `2. code_challenge = BASE64URL(SHA-256(verifier)) = ${challenge.slice(0, 12)}…`,
        '3. state and nonce created and kept in sessionStorage',
        '4. redirect to /oauth2/authorize?response_type=code&client_id=workbench&code_challenge=…&code_challenge_method=S256&state=…'] };
    sessionStorage.setItem('lab11.flow', JSON.stringify(flow));
    sessionStorage.removeItem('lab11.tokens');
    const query = new URLSearchParams({ response_type: 'code', client_id: CLIENT_ID, redirect_uri: redirectUri,
        scope: 'openid profile invoices:read', state, nonce, code_challenge: challenge, code_challenge_method: 'S256' });
    location.href = `/oauth2/authorize?${query}`;
}

function readStore(key) {
    try { return JSON.parse(sessionStorage.getItem(key)); } catch { return null; }
}

async function showFlow() {
    const flow = readStore('lab11.flow');
    const steps = $('flow-steps');
    steps.replaceChildren();
    (flow?.steps || []).forEach(s => steps.append(el('li', {}, s)));
    const tokens = readStore('lab11.tokens');
    const box = $('flow-tokens');
    box.replaceChildren();
    if (!tokens) return;
    $('token-input').value = tokens.access;
    const [access, id] = await Promise.all([tokens.access, tokens.id].map(token =>
        api('api/lab11/inspect', { method: 'POST', body: { token } })));
    box.append(table(el('table', { class: 'wb-table' }), ['', 'Access token', 'ID Token'], [
        ['Header typ', access.data.header.typ, id.data.header.typ],
        ['aud — meant for', String(access.data.payload.aud), String(id.data.payload.aud)],
        ['Answers', 'what may the bearer do? (scope, roles)', 'who signed in? (sub, name, nonce)'],
        ['Sent to', 'the resource server (API)', 'nobody: the client reads it'],
        ['Invoice API accepts it', access.data.accepted ? 'yes' : 'no', id.data.accepted ? 'yes' : 'no: wrong purpose and audience']]),
        el('p', { class: 'hint' }, 'The access token is now in the box of task A; the invoice API below accepts it.'));
}

// ---------------------------------------------------------------------------------- tasks D and E
async function loadRbac() {
    const { data } = await api('api/lab11/rbac');
    table($('rbac-policy'), ['Role', 'Permissions'], Object.entries(data.policy).map(([r, p]) => [r, p.join(', ')]));
    table($('rbac-table'), ['User', 'Role', 'Action', 'Decision', 'Determined by'],
        data.requests.map(r => [r.user, r.role, r.action, pill(r.decision, r.decision === 'ALLOW'), r.reason]));
}

async function askRbac(event) {
    event.preventDefault();
    const f = new FormData(event.target);
    const { data } = await api(`api/lab11/rbac/check?role=${f.get('role')}&permission=${encodeURIComponent(f.get('permission'))}`);
    $('rbac-out').replaceChildren(pill(data.decision, data.decision === 'ALLOW'), ` ${data.reason}`);
}

async function loadAbac() {
    const { data } = await api('api/lab11/abac');
    table($('abac-table'), ['#', 'User dept.', 'Invoice', 'Managed', 'Decision', 'Why'],
        data.map(r => [r.case, r.department, r.invoice, r.managed ? 'Yes' : 'No',
            pill(r.decision, r.decision === 'ALLOW'), r.reason]));
}

async function askAbac(event) {
    event.preventDefault();
    const f = new FormData(event.target);
    const q = new URLSearchParams({ subjectDepartment: f.get('subjectDepartment'),
        resourceDepartment: f.get('resourceDepartment'), classification: f.get('classification'),
        deviceManaged: f.has('deviceManaged') });
    if (f.has('useHour')) q.set('hour', f.get('hour'));
    const { data } = await api(`api/lab11/abac/check?${q}`);
    $('abac-out').replaceChildren(
        el('p', {}, pill(data.decision, data.decision === 'ALLOW'), ` ${data.reason} · ${data.policyVersion}`),
        checksTable(['Condition', 'Result', 'Detail'], data.conditions));
}

// ---------------------------------------------------------------------------------- task F
async function sendInvoice(event) {
    event.preventDefault();
    const f = new FormData(event.target);
    const headers = { 'X-Device-Managed': String(f.has('managed')) };
    const token = $('token-input').value.trim();
    if (f.has('useToken') && token) headers.Authorization = `Bearer ${token}`;
    const { status, data } = await api(`api/lab11/invoices/${f.get('invoice')}`, { headers });
    $('invoice-out').replaceChildren(
        el('p', {}, pill(`HTTP ${status}`, status === 200), ` ${data.decision}: ${data.reason}`),
        checksTable(['Stage', 'Result', 'Detail'], data.checks), data.invoice ? json(data.invoice) : '');
    loadAudit();
}

async function runNegative() {
    const { data } = await api('api/lab11/negative-tests');
    table($('negative-table'), ['Case', 'Invoice', 'Expected', 'Actual', 'Reason'],
        data.map(r => [r.case, r.invoice, r.expected, pill(r.actual, r.pass), r.reason]));
    loadAudit();
}

async function loadAudit() {
    const { data } = await api('api/lab11/audit');
    table($('audit-table'), ['Time (UTC)', 'Subject', 'Action', 'Resource', 'Decision', 'Policy', 'jti', 'Reason'],
        (data || []).slice(0, 15).map(e => [e.at.replace('T', ' ').slice(0, 19), e.subject, e.action, e.resource,
            pill(e.decision, e.decision === 'ALLOW'), e.policyVersion, e.tokenId.slice(0, 8), e.reason]));
}

// ---------------------------------------------------------------------------------- wiring
$('load-sample').addEventListener('click', loadSample);
$('inspect').addEventListener('click', inspect);
$('run-checklist').addEventListener('click', runChecklist);
$('check-order').addEventListener('click', checkOrder);
$('rbac-form').addEventListener('submit', askRbac);
$('abac-form').addEventListener('submit', askAbac);
$('invoice-form').addEventListener('submit', sendInvoice);
$('refresh-audit').addEventListener('click', loadAudit);
$('clear-flow').addEventListener('click', () => {
    sessionStorage.removeItem('lab11.flow');
    sessionStorage.removeItem('lab11.tokens');
    showFlow();
});
for (const [id, handler] of [['mint-valid', () => mint('VALID')], ['mint-tampered', () => mint('TAMPERED')],
    ['start-flow', startFlow], ['run-negative', runNegative]]) {
    const button = $(id);
    if (button) button.addEventListener('click', handler);
}

buildOrder();
loadRbac();
loadAbac();
loadAudit();
showFlow();
