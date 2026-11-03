"""Builds the report of laboratory work 9 (RWPSF 3305) from the project sources and docs/lab09.

Run from any directory:  python docs/lab09/build_report.py
Listings are read from the real source files, figures are the captures in docs/lab09/img
(browser screenshots and log excerpts rendered by render_logs.py), numbers come from docs/lab09/out.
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
LAB = ROOT / 'docs' / 'lab09'
IMG, OUT = LAB / 'img', LAB / 'out'
JAVA = ROOT / 'src' / 'main' / 'java' / 'kz' / 'iitu' / 'library'
RES = ROOT / 'src' / 'main' / 'resources'
TITLE = 'Laboratory Work 9. Spring Transaction Management and Database Schema Versioning'

doc = new_report(
    discipline='RWPSF 3305 – Web Application Development with Spring Framework',
    lab=TITLE,
    subtitle='Declarative transactions · Propagation · Isolation · Optimistic locking · Flyway/Liquibase',
    date='3 November 2026',
    extras=[('Lecturer', 'Yemberdiyeva Aknur, Senior Lector'),
            ('Database / migration tool', 'PostgreSQL 16.14 / Flyway 12.4.0'),
            ('Repository', 'github.com/AkAyu44/library-portal, branch lab09')],
)
doc.core_properties.author = 'Kuat Bektursyn'
doc.core_properties.last_modified_by = 'Kuat Bektursyn'
doc.core_properties.title = TITLE

FIG, TAB, LST = {}, {}, {}


# ---------------------------------------------------------------- helpers (as in the lab 8 report)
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


def page_break():
    doc.add_paragraph().add_run().add_break(WD_BREAK.PAGE)


account = strip_package(src('domain/Account.java'))
transfer = src('service/TransferService.java')
audit = src('service/TransferAuditService.java')
isolation = src('transaction/IsolationLab.java')
optimistic = src('transaction/OptimisticLockLab.java')
accounts_svc = src('service/AccountService.java')
handler = src('api/ApiExceptionHandler.java')
yml = res('application.yml')
pom = (ROOT / 'pom.xml').read_text(encoding='utf8')
tests_log = (OUT / 'raw_tests.log').read_text(encoding='utf8', errors='replace')
total_tests = re.findall(r'Tests run: (\d+), Failures: 0, Errors: 0, Skipped: 0$', tests_log, re.M)[-1]

# ---------------------------------------------------------------- 1. aim
h1('1. Aim of the work and repository')
para('To implement and test transaction management in the Spring application of the previous labs, observe rollback '
     'and concurrency behaviour on a real database, and put the database schema under version control with Flyway.')
para('Lab 9 continues the Library Portal project of labs 1–8. Until now Hibernate created the tables from the '
     'entities (ddl-auto: create-drop). In this lab Flyway takes over the whole schema: the accounts table of the '
     'handout and the catalogue tables of lab 8 are versioned migrations, and Hibernate only validates the entities '
     'against them. The accounts are reader deposit accounts of the library (fines and paid services), so the bank-style '
     'transfer of the handout fits the domain of the project.')
para('Besides the endpoints for every task (/api/lab9/*, linked from the start page as before), the lab adds two '
     'interfaces that are easier to use than raw links: the Transactions workbench (/transactions), where every '
     'experiment runs from a button and shows its result as a timeline, and the API console (/console.html), which runs '
     'any endpoint of labs 1–9 with editable parameters, including POST, PUT and DELETE requests.')
para('Code: github.com/AkAyu44/library-portal, branch lab09 (created from lab08).')

# ---------------------------------------------------------------- 2. environment
h1('2. Environment and deviations from the handout')
table(['Item', 'Handout', 'This work'], [
    ['Java / build', 'Java 17+, Maven or Gradle', 'Java 25.0.2, Maven 3.9 (wrapper)'],
    ['Spring Boot', '3.x', '4.1.1 (Spring Framework 7, Hibernate ORM 7.4.5) — the version of the whole project'],
    ['Database', 'H2 is acceptable', 'PostgreSQL 16.14, local server on :5432 (database springlab; tests use springlab_test)'],
    ['Migration tool', 'Flyway or Liquibase, one of them', 'Flyway 12.4.0 (spring-boot-starter-flyway + flyway-database-postgresql)'],
    ['ddl-auto', 'validate', 'validate in every profile; Flyway runs before the EntityManagerFactory is built'],
    ['Concurrency', 'two transactions or two threads', 'two transactions on two connections (REQUIRES_NEW), one thread, fixed order'],
], key='env', caption='Environment', widths=[3, 5, 9], font=9.5)
para('Deviations. (1) PostgreSQL instead of H2: the project has used PostgreSQL since lab 8, and the isolation task '
     'is more meaningful on it, because PostgreSQL implements REPEATABLE READ as snapshot isolation and reports '
     'serialization failures. (2) Spring Boot 4 instead of 3: in Boot 4 Flyway support lives in its own module, so '
     'the dependency is spring-boot-starter-flyway; Flyway 10+ also needs flyway-database-postgresql. (3) Besides '
     'V1 and V2 from the handout there are V3 (the lab 8 catalogue moved under Flyway), V4 (the audit table for task B) '
     'and V5 (the index of task E). (4) The concurrent transactions run in one thread: T2 is started with '
     'PROPAGATION_REQUIRES_NEW while T1 is suspended, so it really is a second transaction on a second connection, and '
     'the order of the steps is the same on every run. (5) Tasks C and D work on a temporary "probe" account that is '
     'created before the experiment and deleted after it, so Alice and Bob keep the balances of task A.')

# ---------------------------------------------------------------- 3. setup
h1('3. Project setup and migrations')
code(between(pom, '        <!-- Lab 9: Flyway', '</dependency>\n        <dependency>\n            <groupId>org.flywaydb</groupId>')
     + '\n            <artifactId>flyway-database-postgresql</artifactId>\n        </dependency>',
     'pom', 'pom.xml — the dependencies added in lab 9 (Web, Data JPA, PostgreSQL and Test were already there)')
code(between(yml, '  jpa:', 'locations: classpath:db/migration'), 'yml',
     'application.yml — ddl-auto: validate and the Flyway location')
code((RES / 'db/migration/V1__create_accounts.sql').read_text(encoding='utf8') + '\n'
     + (RES / 'db/migration/V2__add_status.sql').read_text(encoding='utf8'), 'v12',
     'V1__create_accounts.sql and V2__add_status.sql — exactly the statements of section 5')
table(['File', 'What it does'], [
    ['V1__create_accounts.sql', 'accounts(id, owner_name, balance, version) + Alice 1000.00, Bob 500.00'],
    ['V2__add_status.sql', 'status VARCHAR(20) NOT NULL DEFAULT \'ACTIVE\''],
    ['V3__create_catalogue.sql', 'author, tag, book, book_tag of lab 8 — the DDL Hibernate used to print, now owned by Flyway'],
    ['V4__create_transfer_audit.sql', 'transfer_audit(id, message, propagation, created_at) for task B'],
    ['V5__index_accounts_owner_name.sql', 'idx_accounts_owner_name, added after V1–V4 had been applied (task E)'],
], key='mig', caption='Migrations in src/main/resources/db/migration', widths=[6, 11], font=9.5)
code(between(account, '@Entity', 'balance = balance.add(amount);\n    }'), 'account',
     'domain/Account.java — the entity of section 6; @Version enables optimistic locking')
para('AccountRepository extends JpaRepository<Account, Long>. Two extra methods serve task C: balanceOf(id) is a '
     'scalar JPQL query (select a.balance ...), which always goes to the database, whereas findById would answer a '
     'second read from the persistence context and hide the isolation level; addToBalance(id, delta) is an UPDATE '
     'without loading the entity.')

# ---------------------------------------------------------------- 4. task A
page_break()
h1('4. Task A. Declarative transactions and rollback')
code(between(strip_package(transfer), '    /** The method of section 7. */', 'rejected after the debit (checked, rollbackFor)");\n    }'),
     'transfer', 'service/TransferService.java — the transfer and the three failing variants')
para('All four cases were run from the workbench with 100.00 from Alice to Bob (5000.00 for case 2). The balances '
     'before and after are read in separate transactions, so they show what was committed.')
figure('02_task_a_normal.png', 'Case 1: transfer 100.00 — Alice 1000.00 → 900.00, Bob 500.00 → 600.00, committed')
figure('03_task_a_insufficient.png', 'Case 2: 5000.00 is more than Alice has — IllegalStateException, neither balance changed')
figure('04_task_a_fail_after_debit.png', 'Case 3: RuntimeException after the debit and before the credit — rolled back')
figure('21_tx_fail_after_debit.png', 'Case 3 in the log: the UPDATE of Alice was sent to PostgreSQL (flush), then '
                                     'JpaTransactionManager rolled the transaction back', width=16)
figure('05_task_a_checked.png', 'Case 4: the same failure as a checked exception — the debit was committed without the '
                                'credit, 100.00 disappeared')
figure('22_tx_checked.png', 'Case 4 in the log: a checked exception leaves the method, yet the manager commits', width=16)
figure('06_task_a_rollback_for.png', 'Case 4 with rollbackFor = TransferRejectedException — rolled back')
table(['Case', 'Exception', 'Alice', 'Bob', 'Outcome'], [
    ['1. transfer 100.00', '—', '1000.00 → 900.00', '500.00 → 600.00', 'commit'],
    ['2. transfer 5000.00', 'IllegalStateException (unchecked)', '900.00 → 900.00', '600.00 → 600.00', 'rollback'],
    ['3. failure after the debit', 'SimulatedFailureException (unchecked)', '900.00 → 900.00', '600.00 → 600.00', 'rollback'],
    ['4. checked, default rules', 'TransferRejectedException (checked)', '900.00 → 800.00', '600.00 → 600.00', 'commit of the debit only'],
    ['4. checked, rollbackFor', 'TransferRejectedException (checked)', '800.00 → 800.00', '600.00 → 600.00', 'rollback'],
], key='a', caption='Task A — observed balances (from figures 2–7)', widths=[3.6, 4.4, 3, 3, 3], font=9)
rich(('b', 'Checked exceptions and rollbackFor. '),
     'By default Spring rolls back only for RuntimeException and Error. A checked exception is treated as a business '
     'outcome the caller is expected to handle, so the transaction commits whatever was done before the exception. '
     'In case 4 that is the debit alone: the money left Alice and never reached Bob. rollbackFor = '
     'TransferRejectedException.class (or rollbackFor = Exception.class) adds the checked type to the rollback rules; '
     'noRollbackFor works the other way, for a runtime exception that should not undo the work.')

# ---------------------------------------------------------------- 5. task B
page_break()
h1('5. Task B. Propagation')
code(between(strip_package(audit), '    /** Joins the caller', 'audits.save(new TransferAudit(message, "REQUIRES_NEW"));\n    }'),
     'audit', 'service/TransferAuditService.java — the inner methods, in a separate bean so the call goes through the proxy')
code(between(strip_package(transfer), '    /**\n     * Task B: the outer method.', '(" + inner + ")");\n    }'),
     'outer', 'service/TransferService.java — the outer method fails after the inner method has returned')
figure('07_task_b_required.png', 'Inner REQUIRED: after the outer rollback the audit row is gone (0 rows with the marker)')
figure('24_tx_required.png', 'REQUIRED in the log: the audit INSERT "participates in existing transaction" and is rolled '
                             'back with the transfer', width=16)
figure('08_task_b_requires_new.png', 'Inner REQUIRES_NEW: the transfer is rolled back, the audit row remains (1 row)')
figure('25_tx_requires_new.png', 'REQUIRES_NEW in the log: the outer transaction is suspended, the inner one commits, '
                                 'then the outer one rolls back', width=16)
para('Observation. With REQUIRED the inner method joins the transaction of the caller: there is one physical '
     'transaction, and the rollback after the exception removes both the transfer and the audit row. With REQUIRES_NEW '
     'Spring suspends the outer transaction, opens a new one on another connection, and commits it when the inner method '
     'returns. When the outer method fails a moment later, there is nothing left to undo in the inner transaction, so '
     'the audit row stays. This is the usual way to keep an audit or error log of an operation that failed.')
para('The optional MANDATORY case was also run (POST /api/lab9/propagation/mandatory): called without a transaction, '
     'recordMandatory threw IllegalTransactionStateException "No existing transaction found for transaction marked with '
     'propagation \'mandatory\'".')
table(['Propagation', 'Behaviour', 'When it fits'], [
    ['SUPPORTS', 'joins a transaction if there is one, otherwise runs without', 'read methods that may be called from both kinds of code'],
    ['MANDATORY', 'requires an existing transaction, throws otherwise', 'repository-like helpers that must never run on their own (shown above)'],
    ['NOT_SUPPORTED', 'suspends the current transaction and runs without one', 'a slow call to an external system that must not hold locks'],
    ['NEVER', 'throws if a transaction exists', 'code that must not be called inside a transaction, e.g. a long batch'],
    ['NESTED', 'savepoint inside the current transaction; rollback to it keeps the outer work',
     'optional sub-steps; works with DataSourceTransactionManager (JDBC savepoints), JpaTransactionManager does not support it by default'],
], key='prop', caption='The other propagation settings (optional extension)', widths=[3, 6.5, 7.5], font=9)

# ---------------------------------------------------------------- 6. task C
page_break()
h1('6. Task C. Isolation and concurrent access')
code(between(strip_package(isolation), '            t1.executeWithoutResult(status -> {', '                }\n            });'),
     'iso', 'transaction/IsolationLab.java — T1 at the level under test, T2 with REQUIRES_NEW on its own connection')
figure('09_task_c_read_committed.png', 'READ COMMITTED on PostgreSQL: the second read sees T2\'s commit (100.00 → 150.00)')
figure('10_task_c_repeatable_read.png', 'REPEATABLE READ on PostgreSQL: the second read still returns 100.00; the UPDATE '
                                        'of the same row fails with "could not serialize access"')
figure('26_tx_isolation_rr.png', 'REPEATABLE READ in the log: T2 is a suspended-and-new transaction, T1 is rolled back', width=15)
table(['Step', 'READ_COMMITTED', 'REPEATABLE_READ', 'SERIALIZABLE'], [
    ['level reported by PostgreSQL', 'read committed', 'repeatable read', 'serializable'],
    ['T1 first read', '100.00', '100.00', '100.00'],
    ['T2: +50.00, commit', 'committed', 'committed', 'committed'],
    ['T1 second read', '150.00 (changed)', '100.00 (same)', '100.00 (same)'],
    ['T1 UPDATE of the same row', 'accepted, final 151.00', 'refused (40001), final 150.00', 'refused (40001), final 150.00'],
], key='iso', caption='Task C — observed on PostgreSQL 16.14 (out/40_isolation_*.json)', widths=[4.5, 4, 4.3, 4.2], font=9)
para('Analysis. The database is PostgreSQL 16.14, and the level actually applied was checked inside T1 with '
     '"show transaction_isolation". At READ COMMITTED every statement sees the data committed before it started, so the '
     'second read returned the new value — a non-repeatable read. At REPEATABLE READ PostgreSQL takes a snapshot at the '
     'first statement and keeps it for the whole transaction: the second read returned the old value, and when T1 tried '
     'to update a row that another transaction had changed after the snapshot, PostgreSQL refused with '
     'SQLSTATE 40001 (Spring: CannotAcquireLockException). The transaction then has to be retried as a whole. '
     'SERIALIZABLE behaved the same in this scenario.')
para('Other databases behave differently, as the handout warns. MySQL InnoDB at REPEATABLE READ also reads from a '
     'snapshot, but a plain UPDATE works on the latest committed row and succeeds, so a lost update is possible there. '
     'H2 2.x implements REPEATABLE READ with its MVCC store and does not raise the same error. Oracle has no REPEATABLE '
     'READ at all (only READ COMMITTED and SERIALIZABLE). So the result above is a property of PostgreSQL, not of Spring.')

# ---------------------------------------------------------------- 7. task D
page_break()
h1('7. Task D. Optimistic locking')
code(between(strip_package(optimistic), '            plain.executeWithoutResult(status -> {', '            });'),
     'opt', 'transaction/OptimisticLockLab.java — two persistence contexts, the stale one flushes last')
figure('11_task_d_optimistic.png', 'The conflict: the stale copy (version 0) cannot be written after T2 committed version 1')
figure('27_tx_optimistic.png', 'In the log: "update accounts ... where id=? and version=?" affects 0 rows, the participating '
                               'transaction is marked rollback-only and rolled back', width=15)
para('Steps observed: (1) T1 loads copy B — balance 100.00, version 0; (2) T2, a separate transaction with its own '
     'EntityManager, loads copy A, credits 10.00 and commits — version 1; (3) T1 credits 20.00 to its stale copy and '
     'flushes. Hibernate sends UPDATE accounts SET ..., version = 1 WHERE id = ? AND version = 0; no row has version 0 '
     'any more, the update count is 0, and Spring raises ObjectOptimisticLockingFailureException. The database keeps '
     'balance 110.00, version 1.')
para('Why the second update must not silently overwrite the first: T1 computed its new balance (120.00) from data that '
     'was already out of date. Writing it would erase T2\'s +10.00 — a lost update — and nobody would notice, because '
     'both transactions "succeeded". @Version turns the hidden overwrite into an explicit error.')
para('Safe responses. The experiment shows the first one: reload the current row and apply the change again '
     '(balance 130.00, version 2). That is safe here because a credit is recomputed from fresh data and does not depend '
     'on what the user saw. When the change depends on what a person saw on the screen, the right response is to report '
     'the conflict and let them decide. The workbench and the REST API do that: the rename form sends the version it was '
     'shown in a hidden field, and a stale version gets a conflict message instead of an overwrite '
     f'({F("11_task_d_optimistic.png")} shows the experiment; the form and the 409 are below). An automatic retry is '
     'acceptable only for operations that are safe to repeat.')
code(between(strip_package(accounts_svc), '    @Transactional\n    public Account rename', 'return account;\n    }'),
     'rename', 'service/AccountService.java — the version from the client is compared before the change')
code(between(handler, '    /**\n     * Lab 9, task D', 'return problem;\n    }'), 'h409',
     'api/ApiExceptionHandler.java — an optimistic-lock failure becomes 409 Conflict (RFC 9457 problem detail)')
figure('12_task_d_form_conflict.png', 'The workbench form: the account was renamed elsewhere (version 11 → 12); saving '
                                      'with version 11 is refused and nothing is overwritten')
figure('14_console_put_409.png', 'PUT /api/lab9/accounts/1 with a stale version → 409 application/problem+json (API console)')

# ---------------------------------------------------------------- 8. task E
page_break()
h1('8. Task E. Schema versioning with Flyway')
para('Both databases were emptied (drop schema public cascade) before the first start, so Flyway saw an empty schema.')
figure('16_flyway_first_start.png', 'First start on an empty database: the history table is created, V1–V4 are applied', width=16)
figure('17_flyway_restart.png', 'Restart: 4 migrations validated, "Schema public is up to date. No migration necessary."', width=16)
figure('19_flyway_v5.png', 'A new migration V5 (index on owner_name) was added: only V5 is applied', width=16)
figure('20_psql_history.png', 'flyway_schema_history in psql: five successful migrations with their checksums; '
                              '\\d accounts shows the status column (V2) and idx_accounts_owner_name (V5)', width=16)
figure('01_workbench.png', 'The same history on the workbench page (Task E panel), read from flyway_schema_history', width=14)
para('Why an applied migration must not be edited. Flyway stores the checksum of every applied script. To show what '
     'happens, one row was added to the already applied V1 and the application was started again; Flyway refused to '
     'start it (figure below). The file was then restored byte for byte, and the checksum matched again (-596643003 '
     'before and after). Even if the check were switched off, an edited V1 would never run on databases where V1 was '
     'already applied, while a new database would get the new version: the schemas would silently differ between '
     'environments. A change to the schema is always a new version (here V5), and the history stays reproducible.')
figure('18_flyway_checksum_mismatch.png', 'Editing the applied V1: "Migration checksum mismatch for migration version 1", '
                                          'the application does not start', width=14)
para('Tests use the same migrations: a FlywayMigrationStrategy in the test sources runs clean() and migrate() for '
     'every test context on the springlab_test database (clean is enabled only there), and the test '
     'migrationsAreApplied checks that versions 1–5 are present and successful.')

# ---------------------------------------------------------------- 9. interfaces
page_break()
h1('9. A more convenient interface')
para('The start page keeps the direct links to every endpoint, now with cards for labs 8 and 9. Above them there are '
     'three entry points that are easier to use: the Transactions workbench '
     f'({F("01_workbench.png")}), the API console and Swagger UI.')
figure('15_start_page.png', 'Start page: the convenient interfaces on top, the direct links of labs 1–9 below', width=13)
figure('13_console_isolation.png',
       'API console (/console.html): endpoints of labs 1–9 grouped by lab, parameters in fields, any HTTP method, status, '
       'time and a readable response; a LabReport is shown as a verdict with a timeline')
table(['Interface', 'File', 'What it gives'], [
    ['Transactions workbench, /transactions', 'web/TransactionPageController, templates/transactions/workbench.html',
     'accounts with balances and @Version, the transfer form with four test cases, buttons for tasks B–D, rename forms '
     'with the version, the Flyway history and the audit rows; Post/Redirect/Get, so a refresh never repeats a transfer'],
    ['API console, /console.html', 'static/console.html, static/js/console.js',
     'every endpoint of labs 1–9, including POST/PUT/DELETE that a link cannot send; filter, editable query/path '
     'parameters and JSON body, status code, time, Location header'],
    ['Navigation', 'fragments/layout.html, messages*.properties',
     'the links "Transactions" and "API console" in the navbar of every page, in English and Russian'],
], key='ui', caption='The new interfaces', widths=[4, 5.5, 7.5], font=9)

# ---------------------------------------------------------------- 10. tests
h1('10. Automated checks')
figure('28_tests.png', f'./mvnw test — {total_tests} tests, 0 failures (14 new ones in Lab9TransactionTests), '
                       'against PostgreSQL springlab_test', width=14)
table(['Test (Lab9TransactionTests)', 'What it proves'], [
    ['transferMovesMoney', 'A.1: Alice 900.00, Bob 600.00'],
    ['insufficientFundsChangesNothing', 'A.2: IllegalStateException, balances unchanged'],
    ['runtimeExceptionRollsBack', 'A.3: the flushed debit is rolled back'],
    ['checkedExceptionCommitsByDefault', 'A.4: the debit is committed without the credit'],
    ['rollbackForRollsBackCheckedException', 'A.4: rollbackFor rolls the checked case back'],
    ['requiredAuditIsRolledBack / requiresNewAuditSurvives', 'B: 0 audit rows with REQUIRED, 1 with REQUIRES_NEW'],
    ['mandatoryNeedsATransaction', 'B, extension: IllegalTransactionStateException'],
    ['readCommittedSeesTheChange / repeatableReadKeepsTheSnapshot', 'C: 150.00 vs 100.00 on the second read, 40001 on the UPDATE'],
    ['staleCopyFails', 'D: two detached copies, the second save throws, balance 110.00, version 1'],
    ['optimisticLockExperiment', 'D: the experiment reports the conflict and the re-apply (130.00, version 2)'],
    ['staleVersionIs409', 'D: PUT with the old version → 409 "Concurrent modification"'],
    ['migrationsAreApplied', 'E: flyway_schema_history has versions 1–5, all successful'],
], widths=[7, 10], font=9)
para('These tests are not @Transactional, unlike the lab 8 tests: a test transaction around them would hide the commits '
     'and rollbacks being checked. Each test resets Alice and Bob to 1000.00 and 500.00 first.')

# ---------------------------------------------------------------- 11. questions
page_break()
h1('11. Answers to the questions (section 13 of the handout)')
QA = [
    ('What does @Transactional do, and where should transaction boundaries normally be placed?',
     'Spring wraps the bean in a proxy. Before the annotated method runs, the proxy asks the transaction manager '
     '(JpaTransactionManager here) to start a transaction or join an existing one, according to propagation, isolation, '
     'readOnly and timeout. When the method returns, the transaction commits; when a RuntimeException or Error leaves '
     'it, the transaction rolls back (checked exceptions commit unless rollbackFor says otherwise). The boundary belongs '
     'on the service method that implements one business operation, such as transfer: everything the operation does '
     'must succeed or fail together. A repository method is too small (a transfer would become two transactions), and a '
     'controller is too big and mixes HTTP with data access. Because it works through a proxy, @Transactional has no '
     'effect on a call to a method of the same class (self-invocation) or on a private method; that is why the audit '
     'methods of task B live in their own bean.'),
    ('What is the difference between REQUIRED and REQUIRES_NEW?',
     'REQUIRED (the default) joins the current transaction if there is one and starts a new one otherwise; the inner and '
     'outer work commit or roll back together, and an exception in the inner method marks the whole transaction '
     'rollback-only. REQUIRES_NEW always starts a new, independent transaction on another connection and suspends the '
     'current one until it finishes; its commit does not depend on the outer transaction. In task B the audit row '
     'written with REQUIRED disappeared with the outer rollback, and the row written with REQUIRES_NEW stayed.'),
    ('Which anomalies are prevented by READ_COMMITTED and REPEATABLE_READ? Does behavior vary by database?',
     'READ_COMMITTED prevents dirty reads: a transaction never sees uncommitted changes of another one. Non-repeatable '
     'reads and phantoms remain possible, and task C showed the non-repeatable read (100.00, then 150.00). '
     'REPEATABLE_READ also prevents non-repeatable reads: a row read twice returns the same value (100.00 both times). '
     'The SQL standard still allows phantoms at this level; PostgreSQL\'s snapshot also hides them and additionally '
     'refuses to update a row changed after the snapshot (error 40001), which prevents lost updates. Behaviour does vary: '
     'MySQL InnoDB lets that UPDATE through, Oracle has no REPEATABLE READ, H2 has its own implementation, and '
     'READ UNCOMMITTED in PostgreSQL behaves as READ COMMITTED. Isolation results must always be stated together with '
     'the database they were measured on.'),
    ('How does @Version detect concurrent updates?',
     'The entity carries a version number that is read with the row. On every UPDATE (and DELETE) Hibernate adds the '
     'version it read to the WHERE clause and increments it: UPDATE accounts SET ..., version = 1 WHERE id = ? AND '
     'version = 0. If another transaction has committed in the meantime, the version in the table is already higher, '
     'the statement changes 0 rows, and Hibernate throws OptimisticLockException (Spring: '
     'ObjectOptimisticLockingFailureException). No locks are held while the user is thinking; the conflict is detected '
     'at write time. In task D the stale copy failed and the database kept the first update (110.00, version 1).'),
    ('Why should migrations be version-controlled and immutable after deployment?',
     'The migrations are the history of the schema. Kept in Git next to the code, they let every environment (a '
     'developer laptop, the test database, production) be built to exactly the same version and let a reviewer see each '
     'schema change together with the code that needs it. Flyway records each applied migration and its checksum in '
     'flyway_schema_history and never runs it again (the restart in task E). An edited applied migration would not run '
     'on existing databases but would run on new ones, so environments would drift apart; Flyway detects the change and '
     'refuses to start (the checksum mismatch in task E). The fix for a mistake is a new migration.'),
    ('When would you choose Flyway over Liquibase, or Liquibase over Flyway?',
     'Flyway: plain SQL files named by version, almost no configuration, the team writes the SQL of one database it knows '
     'well, and a short learning curve; this fits this project (one PostgreSQL database, a small team). Liquibase: '
     'changelogs in YAML, XML or JSON that it translates to the SQL of many databases, so one changelog can serve '
     'PostgreSQL, Oracle and H2; built-in rollback descriptions, preconditions, contexts and labels to apply changesets '
     'per environment, and diff and generate-changelog tools for an existing database. I would pick Liquibase for a '
     'product that must support several databases or needs rollbacks and fine-grained control, and Flyway when the '
     'schema lives in one database and SQL is the clearest form of the change.'),
]
for i, (question, answer) in enumerate(QA, 1):
    p = doc.add_paragraph()
    p.add_run(f'{i}. {question}').bold = True
    p.paragraph_format.keep_with_next = True
    p.paragraph_format.space_after = Pt(2)
    doc.add_paragraph(answer).paragraph_format.space_after = Pt(8)

# ---------------------------------------------------------------- 12. conclusion
h1('12. Conclusion')
para('In this laboratory work, I implemented a transactional money transfer between reader accounts, a propagation '
     'experiment with an audit trail, isolation and optimistic-locking experiments, and moved the whole schema of the '
     'project under Flyway. I observed that an unchecked exception rolls the transfer back even after the debit was '
     'flushed, while a checked exception commits the debit alone unless rollbackFor includes it. The propagation '
     'experiment showed that a REQUIRED audit row is rolled back with the outer transaction and a REQUIRES_NEW row '
     'survives it. The isolation test on PostgreSQL 16.14 showed a non-repeatable read at READ COMMITTED, a stable '
     'snapshot at REPEATABLE READ, and a serialization error when the snapshot transaction tried to update a changed row. '
     'Optimistic locking prevented a lost update: the stale copy failed on @Version and the first change was kept. The '
     'migration tool applied V1–V4 to an empty database, skipped them on restart, applied only the new V5, and refused '
     'to start after an applied migration was edited.')
para('The main lesson learned was that a transaction is defined by where the proxy starts and ends it and by the rules '
     'it applies to exceptions, and that concurrency behaviour depends on the database underneath. Both have to be '
     'checked by running the code against the real database, not assumed.')

target = LAB / 'RWPSF_Lab9_IT1-2409IS_Bektursyn.docx'
doc.save(target)
print(target, 'figures:', len(FIG), 'tables:', len(TAB), 'listings:', len(LST))
