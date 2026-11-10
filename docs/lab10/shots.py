"""Lab 10: browser screenshots for the report, taken from the running application with Playwright.
    python docs/lab10/shots.py        (the application must be running on :8080)
Every picture is a real page in a real Chromium session; an address strip above each one shows the
URL the browser actually ended on, so a redirect to /login is visible in the figure.
"""
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont
from playwright.sync_api import sync_playwright

BASE = 'http://localhost:8080'
IMG = Path(__file__).resolve().parent / 'img'
FONT = ImageFont.truetype(r'C:\Windows\Fonts\segoeui.ttf', 15)
MONO = ImageFont.truetype(r'C:\Windows\Fonts\consola.ttf', 15)
W, H = 1280, 820


def framed(page, name, caption=None, full=False, clip=None):
    """Screenshot plus an address strip: the final URL and, optionally, what led there."""
    raw = IMG / f'_{name}.png'
    if full:   # a sticky bar would be painted in the middle of a full-page capture
        page.add_style_tag(content='.navbar { position: static !important; }')
    page.screenshot(path=str(raw), full_page=full, clip=clip)
    shot = Image.open(raw)
    strip_h = 38
    out = Image.new('RGB', (shot.width, shot.height + strip_h), (238, 241, 246))
    out.paste(shot, (0, strip_h))
    d = ImageDraw.Draw(out)
    d.rounded_rectangle((10, 6, shot.width - 10, strip_h - 6), radius=12, fill=(255, 255, 255), outline=(200, 207, 220))
    d.text((24, 10), page.url.replace(BASE, 'localhost:8080'), font=MONO, fill=(30, 40, 60))
    if caption:
        tw = d.textlength(caption, font=FONT)
        d.text((shot.width - 24 - tw, 9), caption, font=FONT, fill=(160, 60, 40))
    out.save(IMG / f'{name}.png')
    raw.unlink()


def login(page, user, password, remember=False):
    page.goto(f'{BASE}/login')
    page.fill('input[name=username]', user)
    page.fill('input[name=password]', password)
    if remember:
        page.check('input[name=remember-me]')
    page.click('form.login-form button[type=submit]')
    page.wait_for_load_state('networkidle')


def logout(page):
    page.click('.user-chip button')
    page.wait_for_load_state('networkidle')


def run_matrix(page):
    page.goto(f'{BASE}/security')
    page.click('#run-matrix')
    page.wait_for_function("!document.getElementById('run-matrix').disabled")


with sync_playwright() as p:
    browser = p.chromium.launch(channel='chrome')
    ctx = browser.new_context(viewport={'width': W, 'height': H})
    page = ctx.new_page()

    # 02, 03 — the anonymous redirect, the own login page with an error
    page.goto(f'{BASE}/books')
    page.evaluate("document.querySelector('.login-demo').open = true")
    framed(page, '02_anonymous_books_redirect', 'GET /books → 302 → /login')
    page.fill('input[name=username]', 'user')
    page.fill('input[name=password]', 'wrong')
    page.click('form.login-form button[type=submit]')
    page.wait_for_load_state('networkidle')
    framed(page, '03_login_error', 'wrong password')

    # the matrix, anonymous column
    page.goto(f'{BASE}/security')
    page.evaluate("localStorage.removeItem('lab10.matrix')")
    run_matrix(page)

    # 04..07 — user
    login(page, 'user', 'user123')
    framed(page, '04_start_signed_in_user', 'after POST /login', clip={'x': 0, 'y': 0, 'width': W, 'height': 420})
    page.goto(f'{BASE}/books')
    framed(page, '05_books_as_user', 'no “New book” link for USER', clip={'x': 0, 'y': 0, 'width': W, 'height': 520})
    page.goto(f'{BASE}/admin')
    framed(page, '06_user_admin_403', 'user → GET /admin → 403')
    run_matrix(page)
    page.click('#run-method')
    page.wait_for_selector('#method-out .wb-verdict')
    page.click('[data-csrf=without]')
    page.wait_for_selector('#csrf-out .status')
    page.locator('#method-out').scroll_into_view_if_needed()
    framed(page, '07_workbench_user', 'user: method rule and CSRF', full=True)
    logout(page)

    # 08..11 — admin
    login(page, 'admin', 'admin123')
    page.goto(f'{BASE}/admin')
    framed(page, '08_admin_users', 'admin → GET /admin → 200', full=True)
    run_matrix(page)
    page.click('[data-csrf=with]')
    page.wait_for_selector('#csrf-out .status')
    page.click('#run-method')
    page.wait_for_selector('#method-out .wb-verdict')
    framed(page, '09_workbench_admin_matrix', 'the matrix, three sessions', full=True)
    page.goto(f'{BASE}/books/new')
    framed(page, '10_books_new_admin', 'admin sees the form', clip={'x': 0, 'y': 0, 'width': W, 'height': 520})
    logout(page)

    # 11, 12 — variant 7: remember-me survives the loss of the session
    login(page, 'user', 'user123', remember=True)
    cookies = {c['name']: c for c in ctx.cookies()}
    rm = cookies['remember-me']
    ctx.clear_cookies()
    ctx.add_cookies([{k: rm[k] for k in ('name', 'value', 'domain', 'path', 'expires', 'httpOnly', 'secure', 'sameSite')}])
    page.goto(f'{BASE}/security')
    framed(page, '11_remember_me_login', 'JSESSIONID deleted, only remember-me sent', full=True)
    page.goto(f'{BASE}/')
    framed(page, '12_start_page', 'static page, user chip from /api/lab10/me', clip={'x': 0, 'y': 0, 'width': W, 'height': 760})
    page.goto(f'{BASE}/security')
    logout(page)

    browser.close()
print('screenshots written to', IMG)
