"""Lab 12: screenshots for the report — the tasks workbench from the running application (Playwright, Chrome) and the
JaCoCo HTML reports of the first and the last run (docs/lab12/out/jacoco_initial and jacoco_final).
    python docs/lab12/shots.py        (the application must be running on :8080)
"""
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont
from playwright.sync_api import sync_playwright

BASE = 'http://localhost:8080'
LAB = Path(__file__).resolve().parent
IMG = LAB / 'img'
IMG.mkdir(exist_ok=True)
FONT = ImageFont.truetype(r'C:\Windows\Fonts\segoeui.ttf', 15)
MONO = ImageFont.truetype(r'C:\Windows\Fonts\consola.ttf', 15)
W, H = 1280, 820


def framed(page, name, caption=None, target=None, full=False, shown_url=None):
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
    url_text = (shown_url or page.url.replace(BASE, 'localhost:8080'))[:120]
    d.text((24, 10), url_text, font=MONO, fill=(30, 40, 60))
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

    # 01 — the workbench: create, complete, a refused blank title, a sorted page
    page.goto(f'{BASE}/tasks')
    page.wait_for_load_state('networkidle')
    for title in ('Write the lab report', 'Review the tests', 'Run the JaCoCo report'):
        page.fill('#title', title)
        page.click('#create button[type=submit]')
        page.wait_for_function("document.querySelector('#message .status') !== null")
        page.wait_for_timeout(250)
    page.locator('#tasks tbody tr').first.locator('button').first.click()      # complete the first row
    page.wait_for_timeout(400)
    page.select_option('#sort', 'title')
    page.select_option('#direction', 'desc')
    page.click('#query button[type=submit]')
    page.wait_for_timeout(400)
    page.fill('#title', ' ')
    page.click('#create button[type=submit]')
    page.wait_for_function("document.querySelector('#message .alert') !== null")
    framed(page, '01_workbench', 'tasks, sorted by title descending; a blank title is refused', full=True)

    # 02 — page parameter out of range: the service-layer exception becomes a 400
    page.fill('#size', '500')
    page.click('#query button[type=submit]')
    page.wait_for_function("document.querySelector('#message .alert') !== null")
    framed(page, '02_invalid_page', 'size=500 is refused: InvalidPageRequestException → 400', target='.wb-grid > section.panel:nth-child(1)')
    page.fill('#size', '5')

    # 03/04 — JaCoCo: the package page of the first run and of the last run
    for label, folder, name in (('first run', 'jacoco_initial', '03_jacoco_initial'), ('last run', 'jacoco_final', '04_jacoco_final')):
        uri = (LAB / 'out' / folder / 'kz.iitu.library.tasks' / 'index.html').as_uri()
        page.goto(uri)
        framed(page, name, f'JaCoCo, {label}', shown_url=f'target/site/jacoco/kz.iitu.library.tasks/index.html ({label})')
    browser.close()
print('shots done')
