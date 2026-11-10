"""Builds the report of laboratory work 10 (RWPSF 3305) from the project sources and docs/lab10.

Run from any directory:  python docs/lab10/build_report.py
Listings are read from the real source files, figures are the captures in docs/lab10/img
(shots.py for the browser, render_logs.py for the console), numbers come from docs/lab10/out (probe.sh).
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
LAB = ROOT / 'docs' / 'lab10'
IMG, OUT = LAB / 'img', LAB / 'out'
JAVA = ROOT / 'src' / 'main' / 'java' / 'kz' / 'iitu' / 'library'
RES = ROOT / 'src' / 'main' / 'resources'
TITLE = 'Laboratory Work 10. The Security Subsystem'

doc = new_report(
    discipline='RWPSF 3305 – Web Application Development with Spring Framework',
    lab=TITLE,
    subtitle='Spring Security · Login form · Users in the database · BCrypt · Role-based access · CSRF protection',
    date='10 November 2026',
    extras=[('Lecturer', 'Yemberdiyeva Aknur, Senior Lector'),
            ('Individual variant', 'No. 7, remember-me with a persistent token table'),
            ('Repository', 'github.com/AkAyu44/library-portal, branch lab10')],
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
security = strip_package(src('security/SecurityConfiguration.java'))
uds = strip_package(src('security/DatabaseUserDetailsService.java'))
v6 = res('db/migration/V6__security.sql')
v7 = res('db/migration/V7__remember_me.sql')
book_service = src('service/BookService.java')
lab10 = src('api/Lab10Controller.java')
layout = res('templates/fragments/layout.html')
stage1 = out('stage1_default.log')
generated = re.search(r'Using generated security password: (\S+)', stage1).group(1)

hash_runs = re.findall(r'^(user123|admin123)\s+(\$2a\$10\$\S+)', out('hash_generator.txt'), re.M)
h_user1, h_admin1, h_user2, h_admin2 = (h for _, h in hash_runs)

matrix_txt = out('matrix.txt')


def column(name):
    block = between(matrix_txt, f'### {name}\n', '###', include_end=False)
    rows = {}
    for line in block.strip().splitlines():
        label, result = line[:22].strip(), line[22:].strip()
        status, _, where = result.partition(' ')
        rows[label] = f'302 → {where.replace("http://localhost:8080", "")}' if status == '302' else status
    return rows


anon, usr, adm = column('anonymous'), column('user'), column('admin')
csrf_txt = out('csrf.txt')
token8 = re.search(r'with the token taken from the page \(_csrf=(.{8})', csrf_txt).group(1)
tests_log = out('raw_tests.log')
total_tests = re.findall(r'Tests run: (\d+), Failures: 0, Errors: 0, Skipped: 0$', tests_log, re.M)[-1]
rm_txt = out('remember_me.txt')
max_age = re.search(r'Max-Age=(\d+)', rm_txt).group(1)

# ---------------------------------------------------------------- 1. aim
h1('1. Aim of the work and repository')
para('To close the Library Portal application, which has been open since lab 1: the catalogue now asks who you are, '
     'users and roles come from PostgreSQL tables, every password is stored as a BCrypt hash, an ordinary user cannot '
     'reach the administrator pages, and a form submitted without its CSRF token is refused.')
para('The work continues the same project as labs 1–9, on a new branch lab10 cut from lab09. The repository is '
     'github.com/AkAyu44/library-portal, branch lab10. My individual variant is No. 7, remember-me with a persistent '
     'token table.')
para('As in lab 9, every task has a direct link on the start page, and the lab also adds a more convenient interface: '
     'the Security workbench (/security). It shows who is signed in and how, runs the access matrix of task 3.4 for the '
     'current session and keeps the three columns, sends the CSRF experiment of task 4 with and without the token, calls '
     'the method-security example of task 3.2 and shows the remember-me token of variant 7. The administrator page '
     '(/admin) lists app_user with the hashes and can disable a user, which is the enabled = false experiment of task 2.4. '
     'The API console of lab 9 now sends the CSRF header itself, so its POST, PUT and DELETE requests keep working.')

h2('Environment and deviations from the handout')
table(['Item', 'Handout', 'This work and why'], [
    ['Spring versions', 'JDK 25; Spring version not stated',
     'Spring Boot 4.1.1, Spring Security 7.1.1, thymeleaf-extras-springsecurity6 3.1.5 (managed by Boot). '
     'The listings of the handout compile unchanged.'],
    ['Security migration', 'V5__security.sql', 'V6__security.sql: V5 is already the lab 9 index. Variant 7 adds V7.'],
    ['Users', 'user, admin', 'Plus reader with the same password as user, so two hashes of one password sit side by side.'],
    ['Rules', 'catalogue, /admin', 'The chain also covers the endpoints of labs 1–9 (/api/**, /transactions, Swagger, '
     'Actuator). /books/new is ADMIN, since it only opens the create form.'],
    ['Anonymous API call', 'redirect to the login page', '401 for /api/**: a JSON client cannot fill in an HTML form.'],
    ['Login page', 'generated page (variant 1 is a custom page)', 'An own template in the design of the project, with '
     'the remember-me checkbox of variant 7. The generated page is shown in task 1.2.'],
    ['Logout target', '/?logout', '/login?logout: the start page is a static file and cannot show a message.'],
    ['curl in listing 8', 'title, genre, year', 'author and publishedOn added: BookForm requires them (lab 6), and '
     'without them the request would fail validation and hide the security result.'],
    ['Authorities', 'ROLE_USER, ROLE_ADMIN', 'Spring Security 7 adds FACTOR_PASSWORD to the Authentication after a '
     'password login. It is not a role and does not affect hasRole().'],
], key='env', caption='Deviations from the handout', widths=[3.2, 4, 9.3], font=9)

# ---------------------------------------------------------------- 2. task 1
h1('2. Task 1. Spring Security and the login form')
h2('2.1 The starter alone')
para('After adding spring-boot-starter-security and thymeleaf-extras-springsecurity6 to pom.xml I started the '
     'application without writing any configuration. Table 2 records what it did.')
table(['What to check', 'What I observed'], [
    ['What happens when you open /books?', 'A 302 redirect to /login and the generated “Please sign in” page '
     '(figure 1). Every URL is closed, including the catalogue and the API.'],
    ['What is the username, and where is the password?', 'The username is user. The password is a random UUID printed '
     'once in the startup log; it changes on every start.'],
    ['What does curl -i localhost:8080/api/books return now?', '401 Unauthorized with WWW-Authenticate: Basic '
     'realm="Realm". The default chain has both form login and HTTP Basic; for a request that does not ask for HTML '
     '(curl sends Accept: */*) it chooses the Basic entry point.'],
    ['What is in the log line «Using generated security password»?', f'Using generated security password: {generated}, '
     'logged at WARN by UserDetailsServiceAutoConfiguration, with the note that it is for development use only.'],
], key='t12', caption='Task 1.2: the application before any configuration', widths=[5.5, 11], font=9.5)
figure('01_default_login.png', 'GET /books with only the starter: the generated login page')
figure('13_default_password.png', 'The startup log: the generated password of the default user')
figure('14_default_curl.png', 'The same application: a page request is redirected, an API request gets 401')

h2('2.2 My own SecurityFilterChain')
para('Next I replaced the defaults with a SecurityFilterChain bean of my own (listing 2 of the handout) and a '
     'temporary InMemoryUserDetailsManager with user / {noop}user123. Logging in as user opened /books; logging out with '
     'a POST to /logout redirected to /?logout, and /books then redirected to the login page again. Figure 4 shows the '
     'whole sequence made with curl. The session id changed at login: Spring Security replaces the session on '
     'authentication to stop session fixation.')
para('A URL that no rule mentions (/nowhere, and at that stage also /api/books) reached anyRequest().denyAll(). For the '
     'signed-in user the answer was 403. For an anonymous visitor it was a redirect to the login page: denyAll refuses '
     'everyone, and ExceptionTranslationFilter turns a refusal of an anonymous user into a login prompt. The first '
     'logout attempt also returned 403, because I took the token from /books, a page whose only form is a GET filter '
     'form without a _csrf field. With the token of the /books/new form the logout worked.')
figure('15_inmemory_curl.png', 'Task 1.4: login, the catalogue, a URL with no rule, logout')
para('The in-memory manager and the {noop} password were removed in task 2. Listing 1 is the final chain of the '
     'project after tasks 2, 3 and the variant.')
code(security, 'chain', 'SecurityConfiguration.java: the final SecurityFilterChain, PasswordEncoder and remember-me '
     'token repository', size=7.5)

# ---------------------------------------------------------------- 3. task 2
h1('3. Task 2. Users in the database and BCrypt')
para('The schema is owned by Flyway since lab 9, so the users and roles come in a new migration, V6__security.sql '
     '(listing 2). Before writing it I generated the hashes with a small main, '
     'PasswordHashGenerator, and ran it twice (figure 5). Each run prints a different hash for the same password, '
     'and both still match it.')
code(v6, 'v6', 'V6__security.sql: users, roles and BCrypt hashes, no plaintext anywhere')
figure('16_hash_generator.png', 'Task 2.2: the same two passwords hashed twice give four different hashes')
para('The entity AppUser maps app_user, with the roles as an @ElementCollection over user_role. '
     'DatabaseUserDetailsService (listing 3) loads it by username and returns a UserDetails with the stored hash, the '
     'authorities with the ROLE_ prefix added, and the disabled flag. The PasswordEncoder bean is a '
     'BCryptPasswordEncoder (end of listing 1). These two beans replace the in-memory manager of task 1; '
     'Spring Boot sees a UserDetailsService bean and stops generating a password.')
code(uds, 'uds', 'DatabaseUserDetailsService.java: «who is this?»')
figure('17_app_user_select.png', 'Task 2.4: select username, password_hash from app_user')
figure('08_admin_users.png', 'The administrator page: the same table, with the prefix, the salt and the hash marked')
table(['Question', 'My answer', 'How I checked it'], [
    ['select username, password_hash from app_user;', 'Three rows. Every password_hash starts with $2a$10$ and is 60 '
     'characters long; no row contains a password.', 'psql (figure 6) and the /admin page (figure 7).'],
    ['Are the two hashes of the same password identical?', f'No. user and reader both have user123, but their hashes are '
     f'{h_user1[:20]}… and {h_user2[:20]}…', 'The table above, and two runs of PasswordHashGenerator (figure 5).'],
    ['How long is a BCrypt hash, and what is the $2a$10$ prefix?', '60 characters. $2a$ is the BCrypt version, 10 is '
     'the cost factor (2^10 rounds of the key setup), then 22 characters of salt and 31 of hash.',
     'length(password_hash) in psql; the colours on /admin.'],
    ['What happens if you set enabled = false for one user?', 'The correct password no longer signs the user in: the '
     'provider throws DisabledException and the login page says the account is disabled. A wrong password and an '
     'unknown user both get the same «Invalid username or password».', 'update app_user set enabled = false where '
     "username = 'reader', then a login (figure 8); the Disable button on /admin does the same."],
], key='t24', caption='Task 2.4: the evidence', widths=[4.2, 7, 5.3], font=9)
figure('18_enabled_false.png', 'Task 2.4: a disabled user, a wrong password and an unknown user')

# ---------------------------------------------------------------- 4. task 3
h1('4. Task 3. Roles')
h2('4.1 URL rules')
para('The rules in listing 1 have three levels. Anonymous visitors get the start page, the login page, static '
     'resources and the security workbench. A USER reads the catalogue (GET /books/**, GET /api/books/**) and uses the '
     'demonstrations of labs 1–9. An ADMIN also creates, edits and deletes books and opens /admin and Actuator. The order '
     'matters because the first match wins: /books/new comes before GET /books/**, otherwise a USER would get the create '
     'form; GET /books/** comes before /books/**, otherwise reading would need ADMIN; anyRequest().denyAll() is last, '
     'so a URL somebody forgets is closed.')
para('The administrator area is AdminController at /admin with one page listing the users (figure 7). An anonymous '
     'request for a protected page is redirected to the login page (figure 9); user gets 403 on /admin (figure 10). The '
     '403 page is a template, error/403.html, rendered by Spring Boot for the status that AccessDeniedHandlerImpl sends.')
figure('02_anonymous_books_redirect.png', 'An anonymous GET /books ends on the login page (302 → /login)')
figure('06_user_admin_403.png', 'user requests /admin: 403')

h2('4.2 The rule on the method')
para('A URL rule protects one path, while a service method can be reached by several. BookService.delete is called by '
     'the page controller (POST /books/{id}/delete), by the REST controller (DELETE /api/books/{id}) and by deleteBulk. '
     'With @EnableMethodSecurity switched on, @PreAuthorize("hasRole(\'ADMIN\')") on the method travels with it '
     '(listing 4). deleteBulk carries the same annotation for a reason from lab 4: with viaProxy=false it calls '
     'this.delete(), which bypasses the proxy and with it the annotation on delete.')
code(between(book_service, '    /**\n     * Lab 7: a second DELETE', '    public boolean delete(long id) {') + '        ...\n    }',
     'del', 'BookService.java: the method rule')
para('To show a case the URL rule misses, Lab10Controller has POST /api/lab10/method-security (listing 5). It sits '
     'under /api/**, where any USER is let in, and calls BookService.delete(999999). For user the URL rule passes and '
     '@PreAuthorize refuses with AuthorizationDeniedException; for admin the call is allowed and finds nothing to delete '
     '(figures 15 and 12). Without the annotation on the service this USER would have deleted a book.')
code(between(lab10, '    @Operation(summary = "Lab 10, task 3.2', None).rstrip().rstrip('}').rstrip(), 'm',
     'Lab10Controller.java: a second controller that reaches the same service', size=7.5)

h2('4.3 The view')
para('The navbar fragment shared by all pages shows the name and the authorities of the signed-in user, hides New book '
     'and Administration from anyone without ADMIN, and logs out with a POST form (listing 6). The static pages '
     '(index.html, console.html) have no Thymeleaf, so session.js reads GET /api/lab10/me and draws the same chip. '
     'Hiding a link only spares the user a button that would fail: the endpoint is still protected on the server, as '
     'the matrix below shows for POST /books.')
code(between(layout, '    <!-- Lab 10: hiding a link', '       th:text="#{nav.new}">New book</a>') + '\n    ...\n'
     + between(layout, '    <!-- Lab 10, task 3.3', '</span>\n    <a sec:authorize="isAnonymous()"', include_end=False).rstrip(),
     'view', 'fragments/layout.html: the view knows who is looking at it')
figure('05_books_as_user.png', 'The catalogue as user: the name in the navbar, no New book link')

h2('4.4 The access matrix')
para('I filled the matrix twice: with curl (probe.sh, figure 13) and in the browser on the Security workbench, one '
     'session after another (figure 12). Each POST carried a valid CSRF token, so only authorisation decided.')
rows = ['GET /', 'GET /books', 'POST /books (create)', 'GET /admin', 'GET /nowhere']
table(['Request', 'Anonymous', 'user', 'admin'],
      [[r if r != 'GET /nowhere' else 'GET /nowhere (no rule)', anon[r], usr[r], adm[r]] for r in rows],
      key='m', caption='Task 3.4: the access matrix (from docs/lab10/out/matrix.txt)', widths=[5, 3.8, 3.8, 3.8])
figure('09_workbench_admin_matrix.png', 'The Security workbench: the matrix of three sessions, CSRF and the method rule as admin')
figure('19_matrix_curl.png', 'The same matrix with curl, plus the 401 of the API and the 403 of DELETE /api/books for user')
para('The two refusals differ by who asks. ExceptionTranslationFilter catches the AccessDeniedException thrown by '
     'AuthorizationFilter. If the current Authentication is anonymous, it saves the request and calls the authentication '
     'entry point, which redirects to /login (or answers 401 for /api/**). If the user is authenticated, signing in again '
     'would not help, so it calls the AccessDeniedHandler, which sends 403. That is why the anonymous column has '
     'redirects and the user column has 403 for the same requests.')

# ---------------------------------------------------------------- 5. task 4
h1('5. Task 4. CSRF')
para(f'Every POST form rendered with th:action has a hidden field that Thymeleaf adds through the CsrfRequestDataValue'
     f'Processor of Spring Security. Its name is _csrf; on the /books/new page of the curl session its value started '
     f'with {token8}. The value is different on every page load (figure 14, two loads): Spring Security 7 XOR-masks '
     'the one token stored in the session with fresh random bytes, so the page never shows the same secret twice. '
     'Every masked copy still verifies.')
table(['Call', 'Result', 'Why'], [
    ['1. POST /login admin/admin123, keep the cookie', '302 → /, new JSESSIONID', 'The login form token was sent; the '
     'session id is replaced at login.'],
    ['2. POST /books with the session, no token', '403', 'CsrfFilter found no token. The request never reached '
     'authorisation or the controller.'],
    ['3. The same POST with _csrf from the page', '302 → /books', 'The token matched the one in the session; the book '
     'was created (Post/Redirect/Get of lab 6).'],
    ['4. The same POST with a token of another session', '403', 'A token is valid only for the session it was issued to.'],
], key='csrf', caption='Task 4.2: the same request with and without the token', widths=[5.5, 3.5, 7.5], font=9.5)
figure('20_csrf_curl.png', 'Task 4.2: the three calls of listing 8 and a token from another session')
figure('07_workbench_user.png', 'The workbench as user: the method rule refuses, the POST without the token gets 403')
para('Why another site cannot just read the token: the browser sends the session cookie with a cross-site request '
     'automatically, but the same-origin policy forbids a page from another origin to read the response of '
     'localhost:8080. The attacker can make the victim submit a form, but cannot see the page that contains the token, '
     'and without CORS headers it cannot read /api/lab10/me either.')

# ---------------------------------------------------------------- 6. variant 7
h1('6. Individual variant 7. Remember-me with a persistent token table')
para('Remember-me keeps a user signed in after the session is gone. I used the persistent-token form: '
     'rememberMe().tokenRepository(...) in listing 1 with a JdbcTokenRepositoryImpl, and the persistent_logins table '
     'created by Flyway in V7 (listing 7). The login page has the remember-me checkbox; its name is the parameter '
     'RememberMeServices reads.')
code(v7, 'v7', 'V7__remember_me.sql: one row per remembered browser')
para(f'After a login with the box ticked the response sets a second cookie, remember-me, HttpOnly, with '
     f'Max-Age={max_age} (14 days) and an Expires date two weeks ahead (figure 17). Its value is Base64 of '
     '«series:token». The row in persistent_logins holds the same series and token and the time of last use.')
para('To show it working I removed JSESSIONID and sent only the remember-me cookie, as a browser does after a restart. '
     'RememberMeAuthenticationFilter found the series, compared the token, loaded the user through the same '
     'DatabaseUserDetailsService and created a RememberMeAuthenticationToken: /books answered 200 without a password, '
     'and /api/lab10/me reported «authentication»: «RememberMeAuthenticationToken». The token column then changed while '
     'the series stayed, and the browser got a new cookie. If an old token arrives with a known series, the cookie was '
     'copied and used by someone else first; Spring Security then deletes every token of that user '
     '(CookieTheftException). Logout deleted the row and cleared the cookie. Figure 16 shows the same in the browser.')
para('One more detail: a remember-me login has only ROLE_USER, without the FACTOR_PASSWORD authority a password login '
     'gets. The application could use that difference to ask for the password again before a sensitive action. The admin '
     'page lists the remembered browsers and can revoke them; disabling a user revokes them as well.')
figure('11_remember_me_login.png', 'Variant 7: JSESSIONID deleted, the remember-me cookie alone signs user back in')
figure('21_remember_me_curl.png', 'Variant 7 with curl: the cookie and its lifetime, the rotated token, logout')

# ---------------------------------------------------------------- 7. interface
h1('7. The convenient interface')
para('Every task of the lab is available from the start page as a direct link (figure 18, the Lab 10 card), and from '
     'these pages:')
table(['Page', 'What it does'], [
    ['/login', 'Own login page with error and logout messages, the remember-me checkbox and the demo accounts.'],
    ['/security', 'The Security workbench: who is looking and how they signed in, the access matrix for the current '
     'session (kept in the browser so three sessions fill three columns), CSRF with and without the token, the '
     'method-security call and the remember-me state.'],
    ['/admin', 'ADMIN only: app_user with the hashes, roles and enabled flag, Enable/Disable buttons, and the '
     'remembered browsers with a Revoke button.'],
    ['Navbar on every page', 'The signed-in user, their authorities and the Sign out form; Sign in for a visitor.'],
    ['/console.html', 'The API console of lab 9 with a Lab 10 group; it fetches the token from /api/lab10/me and sends '
     'it as X-CSRF-TOKEN with every POST, PUT and DELETE.'],
], key='ui', caption='Interfaces added in lab 10', widths=[3.5, 13], font=9.5)
figure('12_start_page.png', 'The start page: the Security workbench card and the user chip on a static page')

# ---------------------------------------------------------------- 8. tests
h1('8. Tests')
para(f'Lab10SecurityTests builds MockMvc with the real filter chain and nothing else and checks ten things: the '
     'anonymous redirect, 401 for the API, 403 for user on /admin, POST /books and /nowhere, the admin rights, '
     '@PreAuthorize on a direct service call, the BCrypt hashes in app_user, a real form login against the database '
     '(and the identical failure for a wrong password and an unknown user), enabled = false, the CSRF token, and '
     'remember-me with a cookie alone. The 55 tests of labs 1–9 now run with @LegacyLabAdmin: a mock administrator and '
     'a CSRF token on every MockMvc request, because they check transactions and queries, not security. The lab 9 test '
     f'of the migration history now expects V1..V7. All {total_tests} tests pass (figure 19).')
figure('22_tests.png', f'./mvnw test: {total_tests} tests against PostgreSQL')

# ---------------------------------------------------------------- 9. answers
h1('9. Answers to the defence questions')
QA = [
    ('Where does Spring Security run relative to your controllers? What follows from that?',
     'In front of them. It is a chain of servlet filters (DelegatingFilterProxy → FilterChainProxy → my '
     'SecurityFilterChain) that runs before the DispatcherServlet. A refused request never reaches a controller, a '
     '@ControllerAdvice or an aspect, so a 403 or a login redirect cannot be produced or caught there, and POST /login '
     'and POST /logout need no controller at all. Method security is the exception: it runs on the service proxy.'),
    ('What did the application do before you wrote any configuration, and why?',
     'It closed every URL. /books redirected to a generated login page, curl to /api/books got 401 with a Basic '
     'challenge, and the log printed a random password for the user «user». The starter brings '
     'SecurityAutoConfiguration, which publishes a default SecurityFilterChain (any request authenticated, form login '
     'and HTTP Basic), and UserDetailsServiceAutoConfiguration, which creates one in-memory user because no '
     'UserDetailsService bean exists. Secure by default: adding the dependency must not leave anything open.'),
    ('Read your authorisation rules in order. Which one matches GET /books/42?',
     'The permitAll lines do not match, nor do /security and /books/new. The next rule, '
     'requestMatchers(HttpMethod.GET, "/books/**").hasAnyRole("USER", "ADMIN"), matches, and evaluation stops there.'),
    ('Why is the last line denyAll() and not permitAll()?',
     'So that a mistake fails closed. A new controller added later without a rule is refused (/nowhere in the matrix) '
     'until somebody decides who may use it. With permitAll() the same mistake would publish the endpoint to everyone, '
     'and nobody would notice because it works.'),
    ('What is the difference between hasRole("ADMIN") and hasAuthority("ADMIN")? Which did you use?',
     'hasRole adds the ROLE_ prefix and checks for the authority ROLE_ADMIN; hasAuthority checks the exact string ADMIN. '
     'I used hasRole and hasAnyRole. The table stores USER and ADMIN without the prefix, and '
     'DatabaseUserDetailsService adds ROLE_ when it builds the authorities. hasAuthority("ADMIN") here would give a '
     'permanent 403.'),
    ('Which two beans did you have to supply for database login? What does each one answer?',
     'A UserDetailsService (DatabaseUserDetailsService) answers «who is this?»: it returns the username, the stored hash, '
     'the authorities and the enabled flag. A PasswordEncoder (BCryptPasswordEncoder) answers «is this the right '
     'password?» by hashing the typed password with the salt from the stored hash and comparing. DaoAuthenticationProvider '
     'uses both.'),
    ('Show the app_user table. What is stored in password_hash, and what is not?',
     'A BCrypt string such as $2a$10$tSXKEs…: the algorithm version, the cost, a 22-character salt and the 31-character '
     'hash. The password itself is not stored, in any form that can be turned back: BCrypt is one-way, and the only way '
     'to check a password is to hash it again.'),
    ('Why do two users with the same password have different hashes?',
     'BCrypt draws a random 16-byte salt for every encode and mixes it into the hash. user and reader both have user123, '
     'but different salts, so different hashes. An attacker with the table cannot see who shares a password and cannot '
     'use one precomputed table for all users.'),
    ('What does the 10 in $2a$10$ mean? How would you choose it for a real system?',
     'The cost factor: the key setup runs 2^10 = 1024 rounds. Each step up doubles the time for the server and for an '
     'attacker guessing passwords. I would measure on the production hardware and pick the largest cost that keeps one '
     'check near a quarter to half a second, then raise it as hardware gets faster (Spring can rehash on login with '
     'upgradeEncoding).'),
    ('Why is SHA-256 a bad choice here, even though it is a cryptographic hash?',
     'It is designed to be fast. A GPU computes billions of SHA-256 hashes per second, so a leaked table of short '
     'human passwords falls to a dictionary attack quickly, and plain SHA-256 has no salt or cost of its own. Password '
     'storage needs a slow, salted, tunable function: BCrypt, scrypt, Argon2 or PBKDF2.'),
    ('Why must a wrong username and a wrong password give the same answer?',
     'Otherwise the login form tells an attacker which usernames exist, and they can then guess passwords only for real '
     'accounts. Spring hides UsernameNotFoundException behind the same BadCredentialsException (figure 8 shows the same '
     'message for both), and DaoAuthenticationProvider even hashes a dummy password for an unknown user so the response '
     'time does not give it away.'),
    ('An anonymous user is redirected and user gets 403. Which filter decides, and on what condition?',
     'AuthorizationFilter refuses both with AccessDeniedException; ExceptionTranslationFilter decides the answer. If the '
     'Authentication is anonymous (or remember-me for a rule that needs a full login), it starts authentication: the '
     'entry point redirects to /login, or answers 401 for /api/**. Otherwise it calls the AccessDeniedHandler, which '
     'returns 403.'),
    ('Why did you also put @PreAuthorize on the service? Describe a case the URL rule would miss.',
     'Because the rule then protects the operation, not one path to it. POST /api/lab10/method-security is under /api/**, '
     'which admits any USER, and it calls BookService.delete; without the annotation a USER would delete a book through '
     'it (figure 15). The same applies to a scheduled job, a message listener or a new controller written next year. In '
     'this project deleteBulk also needs its own annotation, because with viaProxy=false it calls this.delete() past the '
     'proxy.'),
    ('Is sec:authorize in the template a security control? Explain your answer.',
     'No. It only decides what HTML is rendered. Anyone can send the request by hand: user still gets 403 for POST /books '
     'from curl although the New book link is hidden. It improves the interface; the URL rule and @PreAuthorize do the '
     'protecting.'),
    ('Show the _csrf field. Who put it there, and where is the matching value stored?',
     'Thymeleaf adds it to every form with th:action and method="post", through the RequestDataValueProcessor that '
     'Spring Security registers. The token comes from CsrfFilter, which loads it from the CsrfTokenRepository; by default '
     'that is HttpSessionCsrfTokenRepository, so the real value lives in the HTTP session on the server. The page shows a '
     'masked copy that changes on each load.'),
    ('What happened to the POST without the token? Which exception, and which handler?',
     'It got 403. CsrfFilter found no token (MissingCsrfTokenException; a wrong one gives InvalidCsrfTokenException, both '
     'are AccessDeniedException) and passed it straight to the AccessDeniedHandler, AccessDeniedHandlerImpl, which sent '
     '403. Spring Boot rendered my error/403.html for it. The controller never ran.'),
    ('Why can a page on another site not read the token out of your page?',
     'The same-origin policy. The other site can make the browser send a request with my cookies, but it cannot read the '
     'response from localhost:8080, so it never sees the HTML with the token or the JSON of /api/lab10/me. Without the '
     'token its forged form is refused.'),
    ('Which HTTP methods are CSRF-checked by default? Why not GET?',
     'POST, PUT, PATCH and DELETE. GET, HEAD, OPTIONS and TRACE are skipped because they must not change state. That is '
     'also why logout is a POST form: as a GET link, any image tag on another site could sign the user out.'),
    ('When would it be legitimate to disable CSRF, and why is «it is a REST API» not enough on its own?',
     'When the browser does not send the credential automatically: a stateless API authenticated by a token in the '
     'Authorization header, which another site cannot make the browser attach. «REST API» alone is not enough: if the '
     'API uses the session cookie, as /api/** does here for the console, a forged request carries that cookie as well, '
     'so CSRF protection is still needed.'),
    ('Your project now stores a password hash. Name two other things in it that must never reach Git.',
     'The database password from application.yml (springlab here, a teaching value; in a real system it comes from an '
     'environment variable or a secret store) and a fixed remember-me key, if one were configured: anyone with it could '
     'forge tokens. API keys, private keys and real users\' data belong to the same list.'),
    ('Name three OWASP Top 10:2025 categories that today\'s work addresses, and one that it does not.',
     'A01 Broken Access Control: URL and method rules, denyAll by default. A04 Cryptographic Failures: BCrypt instead of '
     'plaintext. A07 Authentication Failures: identical login errors, disabled accounts, session fixation protection, a '
     'rotating remember-me token. CSRF was part of A01 in the 2021 list. Not addressed: A03 Software Supply Chain '
     'Failures, since nothing checks the dependencies for known vulnerabilities; nor is there any brute-force limit on '
     'the login form.'),
]
for i, (question, answer) in enumerate(QA, 1):
    p = doc.add_paragraph()
    p.add_run(f'{i}. {question}').bold = True
    p.paragraph_format.keep_with_next = True
    p.paragraph_format.space_after = Pt(2)
    doc.add_paragraph(answer).paragraph_format.space_after = Pt(8)

# ---------------------------------------------------------------- 10. conclusion
h1('10. Conclusion')
para('In this work I closed the application with my own SecurityFilterChain, moved the users into PostgreSQL with '
     'BCrypt hashes, separated anonymous, user and administrator access at the URL and the method level, checked CSRF '
     'protection by breaking it, and added remember-me with a persistent token table.')
para('In somebody else\'s security configuration I would check four things first. The last rule should be denyAll(), '
     'and the specific rules must come before the general ones, since one broad rule early in the list opens everything '
     'after it. Next, whether every service operation that changes data has its own @PreAuthorize, because a URL rule '
     'protects only one path to it. Then how passwords are stored: a slow salted hash, no {noop}, a column long enough '
     'for it. Finally, whether csrf().disable() appears anywhere, and if so, whether the browser really sends no cookie '
     'to those endpoints.')

target = LAB / 'RWPSF_Lab10_IT1-2409IS_Bektursyn.docx'
doc.save(target)
print(target, 'figures:', len(FIG), 'tables:', len(TAB), 'listings:', len(LST))
