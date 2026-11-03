"""Lab 9: renders the log excerpts of docs/lab09/out as terminal-style PNG figures in docs/lab09/img.
Every figure is cut from a real log of this lab; nothing is typed by hand. Run after condense_logs.py:
    python docs/lab09/render_logs.py
"""
import re
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

LAB = Path(__file__).resolve().parent
OUT, IMG = LAB / 'out', LAB / 'img'
FONT = ImageFont.truetype(r'C:\Windows\Fonts\consola.ttf', 15)
BOLD = ImageFont.truetype(r'C:\Windows\Fonts\consolab.ttf', 15)
BG, FG, DIM, TITLE = (15, 29, 58), (225, 232, 250), (140, 156, 190), (143, 176, 255)
HIGHLIGHT = {'rollback': (255, 170, 150), 'Rolling back': (255, 170, 150), 'Suspending': (255, 214, 120),
             'commit': (140, 220, 160), 'Committing': (140, 220, 160), 'Migrating': (255, 214, 120),
             'Successfully applied': (140, 220, 160), 'up to date': (140, 220, 160), 'mismatch': (255, 170, 150),
             'Applied to database': (255, 170, 150), 'Resolved locally': (255, 170, 150), 'BUILD SUCCESS': (140, 220, 160),
             'Tests run:': (140, 220, 160), 'update accounts': (255, 214, 120), 'insert into transfer_audit': (255, 214, 120),
             'could not serialize': (255, 170, 150), 'rollback-only': (255, 170, 150)}
WIDTH = 150


def short(line):
    """2026-11-03T13:22:51.869+05:00  INFO 26996 --- [app] [main] o.f.c.i.c.DbMigrate : msg -> 13:22:51.869 DbMigrate: msg"""
    m = re.match(r'^\d{4}-\d\d-\d\dT(\d\d:\d\d:\d\d\.\d{3})\S*\s+(\w+)\s+\d+ --- \[[^]]*\] \[[^]]*\] (\S+)\s*: (.*)$', line)
    if not m:
        return line
    ts, level, logger, msg = m.groups()
    return f'{ts} {level:<5} {logger.split(".")[-1]}: {msg}'


def wrap(line):
    out = []
    while len(line) > WIDTH:
        out.append(line[:WIDTH])
        line = '    ' + line[WIDTH:]
    out.append(line)
    return out


def render(name, title, lines):
    lines = [w for l in lines for w in wrap(l.rstrip())]
    lh, pad = 21, 18
    width = max(900, int(max(FONT.getlength(l) for l in lines + [title])) + 2 * pad)
    img = Image.new('RGB', (width, pad * 2 + lh * (len(lines) + 2)), BG)
    d = ImageDraw.Draw(img)
    d.text((pad, pad), title, font=BOLD, fill=TITLE)
    y = pad + lh * 2
    for line in lines:
        color = next((c for k, c in HIGHLIGHT.items() if k in line), FG)
        if line.startswith('$') or line.startswith('#'):
            color = DIM
        d.text((pad, y), line, font=FONT, fill=color)
        y += lh
    img.save(IMG / name)
    print('saved', name, img.size)


def grep(file, *needles):
    text = (OUT / file).read_text(encoding='utf8', errors='replace').splitlines()
    return [short(l) for l in text if any(n in l for n in needles)]


def segment(file, start, stop):
    """From the first line containing start to the first later line containing stop (inclusive)."""
    lines = (OUT / file).read_text(encoding='utf8').splitlines()
    i = next(k for k, l in enumerate(lines) if start in l)
    j = next(k for k, l in enumerate(lines) if k > i and stop in l)
    return lines[i:j + 1]


FLYWAY = ('FlywayExecutor', 'JdbcTableSchemaHistory', 'DbValidate', 'DbMigrate', 'Started LibraryPortal')

render('16_flyway_first_start.png', '$ ./mvnw spring-boot:run      # empty database springlab',
       grep('raw_run1.log', *FLYWAY))
render('17_flyway_restart.png', '$ ./mvnw spring-boot:run      # restart, nothing new',
       grep('raw_run2.log', *FLYWAY))
render('18_flyway_checksum_mismatch.png', '# V1__create_accounts.sql edited after it was applied (a row for Carol added)',
       ['$ tail -3 V1__create_accounts.sql', "    ('Alice', 1000.00),", "    ('Bob', 500.00),",
        "    ('Carol', 250.00);   -- an \"innocent\" edit of an applied migration", '$ ./mvnw spring-boot:run']
       + [l for l in grep('raw_run3_edited_v1.log', 'Migration checksum mismatch', 'Applied to database',
                          'Resolved locally', 'APPLICATION FAILED')][:3])
render('19_flyway_v5.png', '$ ./mvnw spring-boot:run      # V5__index_accounts_owner_name.sql added',
       grep('raw_run4_v5.log', *FLYWAY))
render('20_psql_history.png', '$ psql -U springlab -d springlab',
       ['springlab=> select installed_rank, version, description, script, checksum, installed_on,',
        '                    execution_time, success from flyway_schema_history order by installed_rank;']
       + (OUT / '45_psql_history.txt').read_text(encoding='utf8').splitlines()[:8]
       + ['springlab=> \\d accounts']
       + (OUT / '45_psql_history.txt').read_text(encoding='utf8').splitlines()[9:])

render('21_tx_fail_after_debit.png', '# Task A.3 — JpaTransactionManager at DEBUG: RuntimeException after the flushed debit',
       segment('5x_transfer_FAIL_AFTER_DEBIT.txt', 'CALL TransferService', 'Rolling back'))
render('22_tx_checked.png', '# Task A.4 — the same debit, a checked exception, default rollback rules',
       segment('5x_transfer_CHECKED_EXCEPTION.txt', 'CALL TransferService', 'Committing JPA'))
render('23_tx_rollback_for.png', '# Task A.4 — checked exception with rollbackFor = TransferRejectedException',
       segment('5x_transfer_CHECKED_WITH_ROLLBACK_FOR.txt', 'CALL TransferService', 'Rolling back'))
render('24_tx_required.png', '# Task B — inner REQUIRED: one transaction, one rollback',
       segment('5x_propagation_REQUIRED.txt', 'CALL TransferService', 'Rolling back'))
render('25_tx_requires_new.png', '# Task B — inner REQUIRES_NEW: the outer transaction is suspended, the inner one commits',
       segment('5x_propagation_REQUIRES_NEW.txt', 'CALL TransferService', 'Rolling back'))
render('26_tx_isolation_rr.png', '# Task C — REPEATABLE_READ: T1, T2 (REQUIRES_NEW) and the refused UPDATE',
       segment('5x_isolation_REPEATABLE_READ.txt', 'insert into accounts', 'Rolling back'))
render('27_tx_optimistic.png', '# Task D — the stale UPDATE ... where id=? and version=? changes 0 rows',
       segment('5x_optimistic.txt', 'insert into accounts', 'Rolling back'))

tests = (OUT / 'raw_tests.log').read_text(encoding='utf8', errors='replace').splitlines()
render('28_tests.png', '$ ./mvnw test',
       [l.replace('[INFO] ', '') for l in tests if 'Tests run:' in l or 'BUILD' in l])
