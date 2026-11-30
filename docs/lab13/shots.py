"""Lab 13: browser screenshots for the report, taken from the running application with Playwright.
    python docs/lab13/shots.py        (the application must be running on :8080, started with
                                       --app.reviews.digest-cron="*/10 * * * * *" so the scheduler has run)
Each picture is a real page in a real Chrome session; an address strip shows the URL the browser ended on.
"""
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont
from playwright.sync_api import sync_playwright

BASE = 'http://localhost:8080'
IMG = Path(__file__).resolve().parent / 'img'
IMG.mkdir(exist_ok=True)
FONT = ImageFont.truetype(r'C:\Windows\Fonts\segoeui.ttf', 15)
MONO = ImageFont.truetype(r'C:\Windows\Fonts\consola.ttf', 15)
W, H = 1280, 820


def framed(page, name, caption=None, target=None, full=False):
    """Screenshot of the page or one element, plus an address strip with the final URL."""
    raw = IMG / f'_{name}.png'
    page.add_style_tag(content='.navbar { position: static !important; }')
    if target is not None:
        page.locator(target).first.screenshot(path=str(raw))
    else:
        page.screenshot(path=str(raw), full_page=full)
    shot = Image.open(raw)
    strip_h = 38
    out = Image.new('RGB', (shot.width, shot.height + strip_h), (238, 241, 246))
    out.paste(shot, (0, strip_h))
    d = ImageDraw.Draw(out)
    d.rounded_rectangle((10, 6, shot.width - 10, strip_h - 6), radius=12, fill=(255, 255, 255), outline=(200, 207, 220))
    d.text((24, 10), page.url.replace(BASE, 'localhost:8080')[:120], font=MONO, fill=(30, 40, 60))
    url_text = page.url.replace(BASE, 'localhost:8080')[:120]
    if caption and d.textlength(caption, font=FONT) + d.textlength(url_text, font=MONO) + 80 < shot.width:
        tw = d.textlength(caption, font=FONT)
        d.text((shot.width - 24 - tw, 9), caption, font=FONT, fill=(160, 60, 40))
    out.save(IMG / f'{name}.png')
    raw.unlink()


def login(page, user, password):
    page.goto(f'{BASE}/login')
    page.fill('input[name=username]', user)
    page.fill('input[name=password]', password)
    page.click('form.login-form button[type=submit]')
    page.wait_for_load_state('networkidle')


with sync_playwright() as p:
    browser = p.chromium.launch(channel='chrome')
    ctx = browser.new_context(viewport={'width': W, 'height': H})
    page = ctx.new_page()
    login(page, 'user', 'user123')

    page.goto(f'{BASE}/reviews')
    page.wait_for_load_state('networkidle')
    page.fill('#book-id', '6')

    # 01 — task 1: add a review (evicts), read twice: database, then cache
    page.click('#add-form button[type=submit]')
    page.wait_for_selector('#read-result .status')
    page.wait_for_timeout(2600)                      # the moderation takes 2 s; the table then shows APPROVED
    page.click('#read-form button[type=submit]')
    page.wait_for_function("document.querySelector('#read-result .status').textContent.includes('database')")
    page.click('#read-form button[type=submit]')
    page.wait_for_function("document.querySelector('#read-result .status').textContent.includes('cache')")
    page.click('#cache-btn')
    page.wait_for_function("document.querySelector('#cache-out').textContent.length > 10")
    framed(page, '01_task1_cache', 'second read: 0 SQL statements, from the cache', target='.wb-grid > section.panel:nth-child(1)')

    # 02 — task 2: async answers in milliseconds, self-invocation waits the whole 2 seconds
    page.locator('#reviews tbody tr button.btn-small').first.click()      # "Use id"
    page.select_option('#mode', 'async')
    page.click('#moderate-form button[type=submit]')
    page.wait_for_function("document.querySelector('#moderate-result .status') !== null")
    page.select_option('#mode', 'self')
    page.click('#moderate-form button[type=submit]')
    page.wait_for_function("document.querySelector('#moderate-result .status').textContent.includes('self')", timeout=15000)
    page.click('#flood-btn')
    page.wait_for_function("document.querySelector('#executor-out').textContent.includes('submitted')")
    framed(page, '02_task2_async', 'self-invocation: 2 seconds; the pool after 55 tasks', target='.wb-grid > section.panel:nth-child(2)')

    # 03 — task 3: the scheduler, its trigger, zone and the last run on a sched- thread
    page.click('#scheduler-btn')
    page.wait_for_function("document.querySelector('#scheduler-out').textContent.includes('lastRun')")
    framed(page, '03_task3_scheduler', 'weekly digest: trigger, zone, last run', target='main > section.panel:nth-of-type(2)')

    # 04 — the whole workbench
    page.evaluate('window.scrollTo(0, 0)')
    framed(page, '04_workbench', 'the reviews workbench', full=True)

    # 05 — the API console with the Lab 13 section
    page.goto(f'{BASE}/console.html')
    page.fill('#filter', 'lab13')
    page.wait_for_timeout(400)
    framed(page, '05_console', 'API console: the Lab 13 section')

    # 06 — Actuator caches as admin
    ctx2 = browser.new_context(viewport={'width': W, 'height': 360})
    page2 = ctx2.new_page()
    login(page2, 'admin', 'admin123')
    page2.goto(f'{BASE}/actuator/caches')
    framed(page2, '06_actuator_caches', 'GET /actuator/caches as admin')
    browser.close()
print('shots done')
