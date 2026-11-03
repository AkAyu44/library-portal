"""Lab 9: cuts the DEBUG log of JpaTransactionManager (out/raw_run5_txdebug.log) into one short file
per experiment, using the timestamps in out/marks.txt. Kept: the transaction manager decisions
(create / participate / suspend / commit / rollback), the SQL in one line, the service calls and
the exceptions the aspects logged. Run:  python docs/lab09/condense_logs.py
"""
import re
from pathlib import Path

OUT = Path(__file__).resolve().parent / 'out'
LOG = (OUT / 'raw_run5_txdebug.log').read_text(encoding='utf8', errors='replace').splitlines()
MARKS = [line.split(' ', 1) for line in (OUT / 'marks.txt').read_text().splitlines()]

STAMP = re.compile(r'^(\d{4}-\d\d-\d\dT\d\d:\d\d:\d\d\.\d{3})')
NOISE = ('Found thread-bound', 'Exposing JPA transaction', 'Opened new EntityManager', 'Closing JPA EntityManager',
         'Resuming suspended', 'Not closing pre-bound')
SERVICES = ('TransferService.', 'TransferAuditService.')


def entries():
    """(timestamp, text) per log record; a multi-line Hibernate statement becomes one line."""
    current_ts, sql = '', None
    for line in LOG:
        m = STAMP.match(line)
        if line.startswith('Hibernate:'):
            sql = []
            continue
        if sql is not None and not m:
            sql.append(line.strip())
            continue
        if sql is not None:
            yield current_ts, 'SQL  ' + ' '.join(sql)
            sql = None
        if m:
            current_ts = m.group(1)
            yield current_ts, line


def keep(text):
    if text.startswith('SQL  '):
        return text
    msg = text.split(' : ', 1)[-1]
    if 'JpaTransactionManager' in text:
        if any(n in msg for n in NOISE):
            return None
        msg = re.sub(r'kz\.iitu\.library\.(service|transaction)\.', '', msg)
        msg = re.sub(r' ?\[SessionImpl\(\d+<open>\)\]', '', msg)
        return 'TX   ' + msg
    if '[LOG] ->' in msg and any(s in msg for s in SERVICES):
        return 'CALL ' + msg.replace('[LOG] -> ', '')
    if 'threw' in msg and any(s in msg for s in SERVICES):
        return 'EXC  ' + msg.replace('[LOG] ', '')
    return None


def main():
    records = list(entries())
    for (start, name), (end, _) in zip(MARKS, MARKS[1:]):
        if name == 'reset':
            continue
        lines = [k for ts, t in records if start <= ts < end and (k := keep(t))]
        (OUT / f'5x_{name}.txt').write_text('\n'.join(lines) + '\n', encoding='utf8')
        print(f'== {name}: {len(lines)} lines')


if __name__ == '__main__':
    main()
