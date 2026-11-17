"""Builds the report of laboratory work 11 (RWPSF 3305) from the project sources and docs/lab11.

Run from any directory:  python docs/lab11/build_report.py
Listings are read from the real source files, figures are the captures in docs/lab11/img
(shots.py for the browser, diagram.py for the flow diagram), numbers come from docs/lab11/out (probe.sh, mvn test).
"""
import re
import sys
from pathlib import Path

from docx.enum.table import WD_TABLE_ALIGNMENT
from docx.enum.text import WD_ALIGN_PARAGRAPH, WD_BREAK
from docx.oxml import OxmlElement
from docx.oxml.ns import qn
from docx.shared import Cm, Pt

sys.path.insert(0, r'C:\Users\kuatw\.claude\skills\lab-title-page')
from title_page import new_report  # noqa: E402

ROOT = Path(__file__).resolve().parents[2]
LAB = ROOT / 'docs' / 'lab11'
IMG, OUT = LAB / 'img', LAB / 'out'
JAVA = ROOT / 'src' / 'main' / 'java' / 'kz' / 'iitu' / 'library'
RES = ROOT / 'src' / 'main' / 'resources'
TITLE = 'Laboratory Work 11. Token-Based and Federated Security'

doc = new_report(
    discipline='RWPSF 3305 – Web Application Development with Spring Framework',
    lab=TITLE,
    subtitle='JWT · OAuth 2.1 · OpenID Connect · RBAC · ABAC',
    date='17 November 2026',
    extras=[('Lecturer', 'Yemberdiyeva Aknur, Senior Lector'),
            ('Repository', 'github.com/AkAyu44/library-portal, branch lab11')],
)
doc.core_properties.author = 'Kuat Bektursyn'
doc.core_properties.last_modified_by = 'Kuat Bektursyn'
doc.core_properties.title = TITLE

FIG, TAB, LST = {}, {}, {}


# ---------------------------------------------------------------- helpers (as in the lab 8 and lab 9 reports)
def shade(cell, hex_fill):
    pr = cell._tc.get_or_add_tcPr()
    shd = OxmlElement('w:shd')
    shd.set(qn('w:val'), 'clear')
    shd.set(qn('w:color'), 'auto')
    shd.set(qn('w:fill'), hex_fill)
    pr.append(shd)


def h1(text):
    doc.add_heading(text, 1)


def h2(text):
    doc.add_heading(text, 2)


def para(text):
    p = doc.add_paragraph(text)
    p.paragraph_format.space_after = Pt(6)
    return p


def rich(*parts):
    """parts: plain str, or ('b' | 'i' | 'c', text) for bold, italic, code."""
    p = doc.add_paragraph()
    for part in parts:
        if isinstance(part, str):
            p.add_run(part)
            continue
        kind, text = part
        r = p.add_run(text)
        r.bold = kind == 'b'
        r.italic = kind == 'i'
        if kind == 'c':
            r.font.name = 'Consolas'
            r.font.size = Pt(10.5)
    p.paragraph_format.space_after = Pt(6)
    return p


def code(text, key, caption, size=8.5):
    LST[key] = len(LST) + 1
    c = doc.add_paragraph()
    c.add_run(f'Listing {LST[key]}. ').bold = True
    c.add_run(caption).italic = True
    c.paragraph_format.space_after = Pt(2)
    c.paragraph_format.keep_with_next = True
    t = doc.add_table(rows=1, cols=1)
    t.alignment = WD_TABLE_ALIGNMENT.CENTER
    cell = t.rows[0].cells[0]
    shade(cell, 'F4F6FA')
    p = cell.paragraphs[0]
    lines = text.rstrip('\n').split('\n')
    for i, line in enumerate(lines):
        r = p.add_run(line)
        r.font.name = 'Consolas'
        r._element.get_or_add_rPr().get_or_add_rFonts().set(qn('w:eastAsia'), 'Consolas')
        r.font.size = Pt(size)
        if i < len(lines) - 1:
            r.add_break()
    p.paragraph_format.space_after = Pt(0)
    doc.add_paragraph().paragraph_format.space_after = Pt(2)


def figure(name, caption, width=16.5):
    FIG[name] = len(FIG) + 1
    doc.add_picture(str(IMG / name), width=Cm(width))
    doc.paragraphs[-1].alignment = WD_ALIGN_PARAGRAPH.CENTER
    doc.paragraphs[-1].paragraph_format.keep_with_next = True
    c = doc.add_paragraph()
    c.alignment = WD_ALIGN_PARAGRAPH.CENTER
    c.add_run(f'Figure {FIG[name]}. ').bold = True
    c.add_run(caption).italic = True


def F(name):
    return f'figure {FIG[name]}'


def T(key):
    return f'table {TAB[key]}'


def L(key):
    return f'listing {LST[key]}'


def table(header, rows, key=None, caption=None, widths=None, font=10):
    if caption:
        TAB[key] = len(TAB) + 1
        c = doc.add_paragraph()
        c.add_run(f'Table {TAB[key]}. ').bold = True
        c.add_run(caption).italic = True
        c.paragraph_format.keep_with_next = True
    t = doc.add_table(rows=1, cols=len(header))
    t.style = 'Table Grid'
    t.alignment = WD_TABLE_ALIGNMENT.CENTER
    for i, h in enumerate(header):
        cell = t.rows[0].cells[i]
        r = cell.paragraphs[0].add_run(h)
        r.bold = True
        r.font.size = Pt(font)
        shade(cell, 'DCE3F0')
    for row in rows:
        cells = t.add_row().cells
        for i, val in enumerate(row):
            r = cells[i].paragraphs[0].add_run(str(val))
            r.font.size = Pt(font)
    if widths:
        for row in t.rows:
            for i, w in enumerate(widths):
                row.cells[i].width = Cm(w)
    doc.add_paragraph().paragraph_format.space_after = Pt(2)


def src(rel):
    return (JAVA / rel).read_text(encoding='utf8')


def res(rel):
    return (RES / rel).read_text(encoding='utf8')


def between(text, start, end=None, include_end=True):
    i = text.index(start)
    if end is None:
        return text[i:]
    j = text.index(end, i + len(start))
    return text[i:j + (len(end) if include_end else 0)]


def strip_package(text):
    return re.sub(r'^package .*?;\n\n(import .*?\n)+\n', '', text, flags=re.S)


def out(name):
    return (OUT / name).read_text(encoding='utf8', errors='replace')


def page_break():
    doc.add_paragraph().add_run().add_break(WD_BREAK.PAGE)


# ---------------------------------------------------------------- data from the real runs
import json  # noqa: E402

sample = json.loads(out('sample_inspect.json'))
negative = json.loads(out('negative.json'))
checklist = json.loads(out('checklist.json'))
invoice_api = out('invoice_api.txt')
oauth_txt = out('oauth.txt')
tests_log = out('raw_tests.log')
total_tests = re.findall(r'Tests run: (\d+), Failures: 0, Errors: 0, Skipped: 0$', tests_log, re.M)[-1]
lab11_tests = re.search(r'Tests run: (\d+), Failures: 0, Errors: 0, Skipped: 0, Time elapsed: [\d.]+ s -- in kz.iitu.library.Lab11TokenTests', tests_log).group(1)


def fig(name, caption, max_w=16.5, max_h=21.0):
    from PIL import Image
    with Image.open(IMG / name) as im:
        w, h = im.size
    figure(name, caption, width=min(max_w, max_h * w / h))


def qa(prefix, items):
    for i, (q, a) in enumerate(items, 1):
        p = doc.add_paragraph()
        p.add_run(f'{prefix}{i}. {q}').bold = True
        p.paragraph_format.keep_with_next = True
        p.paragraph_format.space_after = Pt(2)
        doc.add_paragraph(a).paragraph_format.space_after = Pt(8)


# ---------------------------------------------------------------- 1. aim
h1('1. Aim of the work and what was built')
para('The handout is a paper exercise: read a sample JWT, mark a validation checklist, order an OAuth flow, and decide '
     'RBAC and ABAC cases. I answered all of it in this report (tasks A to F, the flow diagram and the conclusion). '
     'Since Library Portal is the project that carries every lab of the course, I also built the same material into the '
     'running site, so each answer here is backed by a result produced by the application and not only by reasoning.')
para('What was added on the branch lab11, cut from lab10: a Token workbench page (/tokens) with one section per task; '
     'a small authorization server (/oauth2/authorize, /oauth2/token, /oauth2/jwks and the OpenID discovery document) that '
     'implements the Authorization Code flow with PKCE; a token validator that performs the checks of task B; the RBAC and ABAC '
     'policies of tasks D and E as code; and the protected endpoint GET /api/lab11/invoices/{id} of task F with an audit log. '
     f'Forty-two new tests were added; the whole suite is now {total_tests} tests, all passing. '
     'The workbench is reachable from the start page, the navigation bar and the API console, as in labs 9 and 10.')
para('Safety rules of the handout were kept: the only token taken from outside is the synthetic sample of task A. '
     'Every other token is minted by the application with a key that exists only in its memory, and the workbench never '
     'sends a token to another host.')

h2('Environment and deviations from the handout')
table(['Item', 'Handout', 'This work and why'], [
    ['Equipment', 'text editor, optional Python 3', 'The same answers are given as a running Spring Boot 4.1.1 application '
     '(JDK 25, PostgreSQL from the earlier labs); Python is used only to build this report.'],
    ['JWT library', 'not specified', 'No library. Signing and verification use java.security (RS256 = SHA256withRSA) so the '
     'three parts and every check are visible in the code. A production API would use the resource server of Spring Security '
     '(Nimbus) instead of a hand-written validator.'],
    ['Keys', 'sample kid training-key-01', 'The server creates an RSA-2048 pair at start-up (kid library-key-01). Restarting '
     'invalidates every token. A real server keeps its key in a keystore or KMS.'],
    ['Sample token', 'unsigned teaching sample', 'Loaded unchanged into the workbench with a placeholder signature. '
     'It is refused, which is the point of task A.'],
    ['People and roles', 'Alex, Sam, Riley', 'A synthetic directory with the same three, plus Sally from sales for ABAC case 2. '
     'The login accounts of lab 10 are mapped onto them: user is Alex, reader is Sam, admin is Riley.'],
    ['device_managed', 'environment attribute', 'A real system gets it from a device-posture service. Here the request header '
     'X-Device-Managed stands in for that service; a missing header counts as «not managed».'],
    ['Audit log', 'what to record', 'Kept in memory, newest 100 records. A production log would go to a database or a log pipeline.'],
], key='env', caption='Deviations from the handout', widths=[3.0, 4.0, 9.5], font=9)

# ---------------------------------------------------------------- 2. task A
h1('2. Task A. Inspect a sample JWT')
para('The sample from the handout, as loaded into the workbench (the signature part is a fixed placeholder, because the '
     'handout token is deliberately unsigned):')
code('{ "alg": "RS256", "typ": "JWT", "kid": "training-key-01" }\n\n'
     '{ "iss": "https://identity.example.edu", "sub": "user-1042", "aud": "https://api.example.edu",\n'
     '  "iat": 1794301200, "exp": 1794304800, "scope": "invoices:read profile",\n'
     '  "roles": ["finance-analyst"], "department": "finance" }', 'sample', 'The header and the payload of the sample token')
fig('01_task_a_sample.png', 'Task A in the workbench: the sample is split into its three parts, the claims are explained, '
    'and the validation then refuses it.')
expiry_detail = sample['checks'][5]['detail']
qa('A', [
    ('What are the three parts of a compact signed JWT?',
     'The header, the payload and the signature, each Base64URL-encoded and joined with dots: header.payload.signature. '
     'The header says how the token is signed (alg, kid) and what it is (typ). The payload holds the claims. The signature '
     'is computed over the first two parts with the private key of the issuer.'),
    ('Which claim identifies the issuer? Which identifies the subject?',
     'iss, here https://identity.example.edu, is the issuer. sub, here user-1042, is the subject.'),
    ('What is the intended audience of this token?',
     'aud is https://api.example.edu, so the token is meant for that API only. Any other API has to reject it, even '
     'if the signature is good.'),
    ('What permissions are represented by the scope claim?',
     'invoices:read and profile: the client may read invoices and basic profile data on behalf of the user. The scope limits '
     'what the client may do. It is not a list of everything the user could do.'),
    ('Which information is a role, and which is an attribute?',
     'roles = ["finance-analyst"] is a role, a named bundle of permissions that RBAC maps to what the user may do. '
     'department = "finance" is an attribute, a property of the user that ABAC compares with properties of the resource. '
     'The scope is a third thing: the permission granted to the client for this token.'),
    ('Why can this sample not be accepted as proof of identity or access?',
     'Nothing in it can be verified, and the workbench shows several separate reasons. The signature is a placeholder, '
     'and the kid training-key-01 is not a key of any trusted issuer. The issuer is not the identity provider this API is '
     'configured with. The audience is another API. The token expired at 1794304800 (10 November 2026, 10:00 UTC); '
     f'the check reports «{expiry_detail}». Its typ is JWT, not at+jwt, so it is not marked as an access token. '
     'The text is also only encoded, so anybody could have written it by hand in a minute.'),
])
table(['Check', 'Result for the sample', 'Why'],
      [[c['name'], c['status'], c['detail']] for c in sample['checks']],
      key='sample_checks', caption='The sample token sent through the validator of the application', widths=[3.6, 2.6, 10.3], font=9)

# ---------------------------------------------------------------- 3. task B
h1('3. Task B. Token validation checklist')
para('For each scenario a token with exactly one defect is built by the application and sent through the same validator '
     'that protects the invoice API. «Validation» says whether that check passes for the described case; the last column is what '
     'the API does.')
rows_b = [[r['check'], r['scenario'], 'FAIL', r['expected'], f'{r["actual"]}: {r["detail"]}'] for r in checklist]
table(['Check', 'Scenario', 'Validation', 'Expected result', 'Measured in the workbench'], rows_b,
      key='checklist', caption='Task B: the six scenarios, measured', widths=[2.3, 4.0, 1.8, 2.0, 6.4], font=8.5)
fig('02_task_b_checklist.png', 'The same table in the workbench; every row ends in a refusal.')
rich(('b', 'Why successful Base64URL decoding does not establish authenticity. '),
     'Base64URL is an encoding, not encryption and not a seal: it has no key, so anyone can produce it and anyone can undo it. '
     'Decoding therefore shows what the token claims, and says nothing about who wrote it. A forger can change roles to billing-admin, '
     'encode the result and attach any signature, and the text still decodes without an error. Authenticity comes only from '
     'checking the signature against a key the API already trusts, together with the issuer, audience, expiry and purpose checks. '
     'The workbench shows this with a token whose payload was edited after signing (figure 3).')
fig('10_tampered.png', 'A tampered token: the roles claim now reads billing-admin, the decoding works, and the signature check fails.')

# ---------------------------------------------------------------- 4. task C
h1('4. Task C. OAuth 2.1 and OpenID Connect flow')
h2('4.1 Order of the events')
table(['Statement (as printed in the handout)', 'Position'], [
    ['The client exchanges the authorization code and its PKCE code_verifier at the token endpoint.', '5'],
    ['The user authenticates and grants the requested consent.', '3'],
    ['The client creates a code_verifier and derives a code_challenge.', '1'],
    ['The authorization server returns tokens to the client.', '6'],
    ['The client redirects the user to the authorization endpoint with state, redirect URI, scopes, and code_challenge.', '2'],
    ['The authorization server redirects to the registered redirect URI with an authorization code.', '4'],
], key='order', caption='Task C: the statements numbered 1 to 6 in time order', widths=[14.0, 2.5], font=10)
para('In time order: the client creates the verifier and challenge (1), redirects the user (2), the user signs in and consents (3), '
     'the server redirects back with a code (4), the client exchanges code and verifier (5), and the server returns tokens (6). '
     'Written beside the statements as printed this gives 5, 3, 1, 6, 2, 4, and the workbench checks the same numbers in its exercise.')
h2('4.2 The flow, run for real')
para('The workbench starts the flow as a client called workbench. The user signs in with the ordinary login form of lab 10, '
     'sees the consent page, and the client finishes the exchange on its redirect URI. The server enforces what OAuth 2.1 '
     'requires: PKCE with S256 on every request, an exact redirect URI match, a state value, and a code that works once for 60 seconds.')
fig('05_consent.png', 'Step 3: the consent page of the authorization server, after the login form.', max_h=11.0)
fig('05b_callback.png', 'Steps 4 to 8 on the redirect URI: state is compared, the code is exchanged, and a second use of the same code is refused.', max_h=11.0)
fig('06_flow_done.png', 'The result: the two tokens side by side. Only the access token is accepted by the invoice API.', max_h=14.0)
fig('04_authorize_refused.png', 'A request with an unregistered redirect_uri is refused on the page of the server and is not redirected anywhere.', max_h=10.0)
code(oauth_txt.strip(), 'oauth', 'Direct requests to the endpoints: the token endpoint without a session or CSRF token, '
     'and an authorization request without PKCE')
h2('4.3 Short answers')
qa('C', [
    ('What problem does PKCE help mitigate?',
     'Interception or injection of the authorization code. The code travels through the browser, where another app or '
     'a malicious page may read it. Without PKCE, whoever holds the code can exchange it for tokens. With PKCE the exchange also needs '
     'the code_verifier, whose hash was sent at the start, so a stolen code is useless to anyone who did not create the verifier. '
     'This is why public clients (browsers, mobile apps) cannot do without it, and why OAuth 2.1 requires it for every client.'),
    ('What is the purpose of the state parameter?',
     'The client creates a random value, stores it, and receives it back unchanged with the redirect. If the returned state '
     'differs, the response does not belong to a request this browser started, so it may be a forged redirect (CSRF on the callback) and is discarded. '
     'The workbench does this check in step 6 of figure 6.'),
    ('What is the main difference between an OAuth access token and an OIDC ID Token?',
     'The audience and the purpose. An access token is meant for the resource server and says what the bearer may do (scope, roles). '
     'An ID Token is meant for the client and says who signed in (sub, name, nonce, auth_time). In this application the access token has '
     'typ at+jwt and aud library-invoices-api; the ID Token has typ JWT and aud workbench, and the invoice API refuses it.'),
    ('Which component issues tokens? Which validates and enforces access to an API?',
     'The authorization server (the identity provider) issues them. The resource server, the API, validates them and enforces access. '
     'The API does not log users in; it only trusts what the issuer signed.'),
])

# ---------------------------------------------------------------- 5. task D
h1('5. Task D. RBAC policy exercise')
table(['User', 'Assigned role', 'Requested action', 'Decision', 'Permission that decides'], [
    ['Alex', 'viewer', 'invoices:read', 'ALLOW', 'viewer holds invoices:read'],
    ['Alex', 'viewer', 'invoices:update', 'DENY', 'viewer holds only invoices:read; no role of Alex has invoices:update'],
    ['Sam', 'finance-analyst', 'reports:read', 'ALLOW', 'finance-analyst holds invoices:read, reports:read'],
    ['Riley', 'billing-admin', 'users:manage', 'ALLOW', 'billing-admin holds invoices:read, invoices:update, users:manage'],
], key='rbac', caption='Task D: the four requests', widths=[1.8, 3.0, 3.0, 1.8, 6.9], font=9)
para('The same four decisions come from the code of Rbac.java and are covered by a parameterized test; the workbench shows them in figure 8 together with the policy table.')
rich(('b', 'Advantage. '), 'The policy is short and easy to read and audit: to know what a person may do, look at their roles. '
     'Giving or removing access means adding or removing a role, and one review of the three role definitions covers all users.')
rich(('b', 'Limitation. '), 'A role says nothing about the context of a request. The role viewer of Alex allows invoices:read on every invoice, '
     'including those of other departments and confidential ones, because the policy has no way to mention a department, a '
     'classification or a device. Fixing that with more roles (viewer-finance, viewer-sales, viewer-finance-confidential and so on) '
     'makes the number of roles grow quickly. Task E solves this with attributes.')
fig('03_task_d_e_policies.png', 'RBAC in the workbench: the policy, the four requests, and a free question to the policy (invoices:update for a viewer is denied).', max_h=12.0)

# ---------------------------------------------------------------- 6. task E
h1('6. Task E. ABAC policy exercise')
table(['Case', 'User dept.', 'Invoice dept. / classification', 'Managed device?', 'Decision', 'Condition that causes the denial'], [
    ['1', 'finance', 'finance / internal', 'Yes', 'ALLOW', 'none: all three conditions are true'],
    ['2', 'sales', 'finance / internal', 'Yes', 'DENY', 'subject.department (sales) is not resource.department (finance)'],
    ['3', 'finance', 'finance / confidential', 'Yes', 'DENY', "resource.classification is 'confidential', not 'internal' or 'public'"],
    ['4', 'finance', 'finance / public', 'No', 'DENY', 'environment.device_managed is false'],
], key='abac', caption='Task E: the four cases', widths=[1.1, 1.8, 3.4, 2.1, 1.7, 6.4], font=9)
para('Each denial has exactly one cause here. The policy is an AND of three conditions, so a single false condition is enough, '
     'and the application reports every condition separately (the condition table in figure 9).')
rich(('b', 'Extension. '), 'I added the attribute environment.time_window: access only between 08:00 and 20:00. The policy then becomes version '
     'invoice-policy-v2 and the report adds a fourth condition. A request at 14:00 passes and one at 03:00 is denied (figure 9). '
     'Other good candidates are the resource owner (a user may always read invoices they created) and the strength of authentication '
     '(a recent MFA login for confidential data).')
fig('03b_task_e.png', 'ABAC in the workbench: the four cases and a free evaluation with the time-window extension at 03:00.', max_h=12.0)

# ---------------------------------------------------------------- 7. task F
h1('7. Task F. Designing a secure API access decision')
para('Scenario: a university finance API exposes GET /invoices/{id}. The decision process below is implemented in '
     'InvoiceAccess.java for GET /api/lab11/invoices/{id}. Tokens are checked first, then RBAC says whether the action is allowed '
     'at all, and ABAC says whether this particular invoice may be read. I chose both models because RBAC is cheap and clear for the '
     'coarse question and ABAC answers the context question that RBAC cannot.')
h2('7.1 Checks the resource server performs before returning invoice data')
table(['#', 'Check', 'What is verified', 'Failure answer'], [
    ['1', 'Bearer token', 'Authorization: Bearer <token> is present', '401'],
    ['2', 'Structure and algorithm', 'three Base64URL parts; alg is RS256 (the server decides: none and HMAC are refused)', '401'],
    ['3', 'Signature', 'verified with the public key of the issuer (kid known)', '401'],
    ['4', 'Issuer', 'iss equals the configured identity provider', '401'],
    ['5', 'Audience', 'aud contains this API', '401'],
    ['6', 'Time', 'exp is in the future, nbf (if present) is not in the future', '401'],
    ['7', 'Token purpose', 'typ is at+jwt: an access token, not an ID Token', '401'],
    ['8', 'Scope', 'scope contains invoices:read', '403 insufficient_scope'],
    ['9', 'RBAC', 'one of the roles claim holds invoices:read', '403'],
    ['10', 'ABAC', 'department, classification and device_managed conditions', '403'],
], key='checks', caption='Task F.1: the decision process, in the order the code runs it', widths=[0.8, 3.3, 9.6, 2.8], font=9)
para('401 means the API does not know who is calling or does not trust the token, 403 means it knows and the answer is no. '
     'The first failure ends the request, and the invoice is not read before the last check passes. An unknown invoice id answers 404 only after RBAC, '
     'so a caller without rights cannot probe which invoices exist.')
h2('7.2 Claims and attributes the chosen policy needs')
table(['Source', 'Name', 'Used for'], [
    ['Token header', 'alg, kid, typ', 'algorithm allow-list, key lookup, token purpose'],
    ['Token claims', 'iss, aud, exp, nbf', 'issuer, audience and validity checks'],
    ['Token claims', 'scope', 'what the client may do (invoices:read)'],
    ['Token claims', 'sub, jti', 'who, and which token (for the audit log)'],
    ['Token claims', 'roles', 'RBAC: viewer, finance-analyst, billing-admin'],
    ['Token claims', 'department', 'ABAC subject attribute'],
    ['Resource', 'department, classification', 'ABAC resource attributes, looked up by the API from its own data'],
    ['Environment', 'device_managed', 'ABAC environment attribute, from the device-posture signal and never from the token the user controls'],
], key='attrs', caption='Task F.2: what the policy reads', widths=[2.8, 4.2, 9.5], font=9)
h2('7.3 Negative test cases')
para('Ten cases were run against the real decision process (the workbench button «Run them», and curl in listing 3). '
     'Two of them are named below as the task asks, and the rest apply the same idea to each check:')
rows_n = [[r['case'], r['invoice'], r['expected'], r['actual'], r['reason']] for r in negative]
table(['Case', 'Invoice', 'Expected', 'Actual', 'Reason given by the API'], rows_n,
      key='negative', caption='Task F.3: negative cases and one positive control', widths=[3.9, 1.7, 1.5, 1.4, 8.0], font=8.5)
rich(('b', 'Negative case 1: an expired or altered token. '), 'Expected 401 with WWW-Authenticate: Bearer error="invalid_token"; no invoice data, and the audit log shows the subject «unverified».')
rich(('b', 'Negative case 2: a valid token of a sales user for a finance invoice. '), 'Expected 403 from ABAC (department mismatch), although the token is genuine and RBAC allows invoices:read.')
fig('09a_negative_tests.png', 'The ten cases in the workbench: every actual status equals the expected one.', max_h=12.0)
code(invoice_api.strip(), 'curl', 'The same requests with curl, tokens minted for the occasion', size=7.5)
fig('07_invoice_200.png', 'Positive control: a valid token, an internal invoice of the own department of the user and a managed device. Each stage is listed.', max_h=11.0)
fig('08_invoice_403.png', 'The same token for INV-1004 from an unmanaged device: token checks and RBAC pass, ABAC refuses.', max_h=11.0)
h2('7.4 What the audit log records, and what it must not')
para('Every decision, allowed or refused, produces one record: the time, the subject (sub from a verified token, «unverified» or «anonymous» '
     'when the token was not verified), the action, the resource, the decision, the reason, the policy version and the jti of the token. '
     'The jti ties the record to one token without being usable as a credential. The bearer token itself and its signature are '
     'never stored, because anybody who reads the log could replay it until it expires. The claims of a token that failed verification '
     'are not copied either, since an attacker controls them. A test checks that neither the token nor its signature part appears in '
     'the log.')
fig('09b_audit_log.png', 'The audit log after the negative tests: decisions, policy version and jti, and no token.', max_h=12.0)

# ---------------------------------------------------------------- 8. implementation
h1('8. Implementation notes')
table(['File (package kz.iitu.library.token)', 'Role'], [
    ['Jwt, TokenKeys, TokenIssuer', 'compact JWT parsing, RSA keys and JWKS, minting of valid and defective tokens'],
    ['TokenValidator, ValidationReport, Check', 'the checks of task B, each reported separately'],
    ['AuthorizationServer, OAuthController', 'authorization code with PKCE, token endpoint, JWKS, OIDC discovery'],
    ['Rbac, Abac, Directory, Invoices', 'policies of tasks D and E and the synthetic data'],
    ['InvoiceAccess, AuditTrail, Lab11Controller', 'decision process of task F, audit log, JSON for the workbench'],
    ['templates/tokens, templates/oauth, static/js/tokens*.js', 'the workbench, the consent page and the callback'],
], key='files', caption='What was added', widths=[7.0, 9.5], font=9)
code(between(strip_package(src('token/TokenValidator.java')), 'private Check algorithm', 'private Check issuer', include_end=False).strip(),
     'validator', 'TokenValidator: the algorithm allow-list and the signature check')
code(between(strip_package(src('token/AuthorizationServer.java')), 'public Map<String, Object> exchange', '/** code_challenge', include_end=False).strip(),
     'exchange', 'AuthorizationServer.exchange: a code is removed on first use, then bound to client, redirect URI and the PKCE verifier')
security_text = (JAVA / 'security' / 'SecurityConfiguration.java').read_text(encoding='utf8')
code(between(security_text, '// Lab 11: the token workbench', '.anyRequest().denyAll()', include_end=False).strip(),
     'rules', 'SecurityConfiguration: the lab 11 rules sit above the denyAll() that closes everything else')
para(f'Tests: Lab11TokenTests has {lab11_tests} cases (every defect of task B, the RBAC and ABAC tables, the status of each negative case, the audit log, '
     'the RFC 7636 example for the S256 challenge, single use of a code, wrong verifier and wrong redirect URI). '
     f'The full suite ran with {total_tests} tests and no failures.')

# ---------------------------------------------------------------- 9. diagram
h1('9. Flow diagram')
fig('00_flow_diagram.png', 'Client, authorization server and resource server, with the user and the key lookup. '
    'Steps 1 to 5 are the code flow of task C, steps 6 to 8 are the API call of task F.', max_h=14.0)

# ---------------------------------------------------------------- 10. conclusion
CONCLUSION = [
    'RBAC and ABAC answer different questions. RBAC says what a kind of user may do: it is compact, easy to review and easy to '
    'change by moving a person between roles, but it cannot see the context, so Alex could read any invoice his role allowed. '
    'ABAC decides from attributes of the user, the resource and the environment, which is what separated sales from finance, '
    'internal from confidential and managed from unmanaged devices. Its cost is a harder policy to read and test, and a need to '
    'trust the source of each attribute. In the invoice API I used both: roles for the action, attributes for the specific invoice.',
    'The token controls that matter most are the ones the API performs itself. It must verify the signature with a trusted key and '
    'choose the algorithm itself, so alg none and HMAC tricks fail. It must check the issuer, the audience, the expiry and the '
    'token purpose, and then the scope. Decoding a token proves nothing: the tampered token in this lab was readable and was refused. '
    'The ID Token stays with the client, the access token goes to the API, and the audit log records the decision without the token.',
]
words = sum(len(p.split()) for p in CONCLUSION)
assert 150 <= words <= 250, words
h1('10. Conclusion')
for text in CONCLUSION:
    para(text)

# ---------------------------------------------------------------- 11. rubric
h1('11. Where each rubric criterion is covered')
table(['Criterion', 'Points', 'Where'], [
    ['JWT structure and validation', '20', 'Task A (A1 to A6, table 2), task B (table 3, figures 2 and 3)'],
    ['OAuth/OIDC understanding', '20', 'Task C: order (table 4), real flow (figures 4 to 7), four short answers'],
    ['RBAC decisions', '15', 'Task D: table 5 with the deciding permission, advantage and limitation'],
    ['ABAC decisions', '15', 'Task E: table 6 with the failing condition per case, the extension'],
    ['Secure API design', '20', 'Task F: ten checks, claims and attributes, negative cases, audit log, running endpoint'],
    ['Clarity and conclusion', '10', 'Flow diagram (section 9) and the conclusion (section 10)'],
], key='rubric', caption='Rubric and the sections that answer it', widths=[5.0, 1.6, 9.9], font=9)

target = LAB / 'RWPSF_Lab11_IT1-2409IS_Bektursyn.docx'
doc.save(target)
print(target, 'figures:', len(FIG), 'tables:', len(TAB), 'listings:', len(LST), 'conclusion words:', words)
