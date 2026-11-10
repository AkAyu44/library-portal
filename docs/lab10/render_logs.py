"""Lab 10: renders the real console output in docs/lab10/out as terminal-style PNG figures in docs/lab10/img.
Run after probe.sh and ./mvnw test:   python docs/lab10/render_logs.py
"""
import re
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

LAB = Path(__file__).resolve().parent
OUT, IMG = LAB / 'out', LAB / 'img'
FONT = ImageFont.truetype(r'C:\Windows\Fonts\consola.ttf', 15)
BOLD = ImageFont.truetype(r'C:\Windows\Fonts\consolab.ttf', 15)
BG, FG, DIM, TITLE = (15, 29, 58), (225, 232, 250), (140, 156, 190), (143, 176, 255)
RED, GREEN, YELLOW = (255, 170, 150), (140, 220, 160), (255, 214, 120)
HIGHLIGHT = [('HTTP/1.1 403', RED), ('HTTP/1.1 401', RED), (' 403 ', RED), ('REFUSED', RED), ('disabled', RED),
             ('Invalid username', RED), ('HTTP/1.1 302', YELLOW), ('302 http', YELLOW), ('Location:', YELLOW),
             ('remember-me=', YELLOW), ('generated security password', YELLOW), ('$2a$10$', GREEN),
             ('HTTP/1.1 200', GREEN), (' 200 ', GREEN), ('ALLOWED', GREEN), ('RememberMeAuthenticationToken', GREEN),
             ('Tests run:', GREEN), ('BUILD SUCCESS', GREEN), ('Successfully applied', GREEN), ('Migrating', YELLOW),
             ('matches: true', GREEN)]
WIDTH = 150


def short(line):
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
        color = next((c for k, c in HIGHLIGHT if k in line), FG)
        if line.startswith('$') or line.startswith('#'):
            color = DIM
        d.text((pad, y), line, font=FONT, fill=color)
        y += lh
    img.save(IMG / name)
    print('saved', name, img.size)


def text(file):
    return (OUT / file).read_text(encoding='utf8', errors='replace').splitlines()


def section(file, start, stop=None):
    lines = text(file)
    i = next(k for k, l in enumerate(lines) if start in l)
    j = next((k for k, l in enumerate(lines) if k > i and stop and stop in l), len(lines))
    return lines[i:j]


def blank_free(lines):
    return [l for l in lines if l.strip()]


# task 1.2 — before any configuration
render('13_default_password.png', '$ ./mvnw spring-boot:run      # only spring-boot-starter-security added, no configuration',
       [short(l) for l in text('stage1_default.log') if 'UserDetailsServiceAutoConfiguration' in l
        or 'generated security password' in l or 'for development use only' in l or 'Started LibraryPortal' in l])
render('14_default_curl.png', '# the same application, two requests',
       ['$ curl -i -H "Accept: text/html" localhost:8080/books']
       + [l for l in section('stage1_curl.txt', 'HTTP/1.1 302', '###') if l.startswith(('HTTP', 'Location', 'Set-Cookie'))]
       + ['', '$ curl -i localhost:8080/api/books']
       + [l for l in section('stage1_curl.txt', 'HTTP/1.1 401', '###') if l.startswith(('HTTP', 'WWW-Auth', 'Set-Cookie'))])
render('15_inmemory_curl.png', '# task 1.4 — own SecurityFilterChain, user/user123 in memory ({noop})',
       blank_free(text('stage2_curl.txt')))

# task 2 — hashes
render('16_hash_generator.png', '$ java PasswordHashGenerator.java      # task 2.2, run twice',
       text('hash_generator.txt'))
render('17_app_user_select.png', '$ psql -U springlab -d springlab -c "select username, password_hash, length(password_hash), enabled from app_user"',
       blank_free(section('users.txt', 'username', '### reader')))
render('18_enabled_false.png', '# task 2.4 — enabled = false, a wrong password, an unknown user',
       blank_free(section('users.txt', '### reader')))

# task 3 / task 4 / variant 7
render('19_matrix_curl.png', '$ bash docs/lab10/probe.sh      # task 3.4 with curl, a valid CSRF token in every POST',
       blank_free(section('matrix.txt', '### anonymous', '### user: POST')))
render('20_csrf_curl.png', '# task 4.2 — the three calls of listing 8 (and a token of another session)',
       blank_free(text('csrf.txt')))
render('21_remember_me_curl.png', '# variant 7 — remember-me: login, a browser without JSESSIONID, logout',
       blank_free(text('remember_me.txt')))

tests = text('raw_tests.log')
render('22_tests.png', '$ ./mvnw test',
       [l.replace('[INFO] ', '') for l in tests if 'Tests run:' in l or 'BUILD' in l])
