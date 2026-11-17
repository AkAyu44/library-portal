"""Lab 11: browser screenshots for the report, taken from the running application with Playwright.
    python docs/lab11/shots.py        (the application must be running on :8080)
Each picture is a real page in a real Chromium session; an address strip shows the URL the browser ended on.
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


def framed(page, name, caption=None, target=None, full=False, clip=None):
    """Screenshot of the page or one element, plus an address strip with the final URL."""
    raw = IMG / f'_{name}.png'
    page.add_style_tag(content='.navbar { position: static !important; }')
    if target is not None:
        page.locator(target).first.screenshot(path=str(raw))
    else:
        page.screenshot(path=str(raw), full_page=full, clip=clip)
    shot = Image.open(raw)
    strip_h = 38
    out = Image.new('RGB', (shot.width, shot.height + strip_h), (238, 241, 246))
    out.paste(shot, (0, strip_h))
    d = ImageDraw.Draw(out)
    d.rounded_rectangle((10, 6, shot.width - 10, strip_h - 6), radius=12, fill=(255, 255, 255), outline=(200, 207, 220))
    d.text((24, 10), page.url.replace(BASE, 'localhost:8080')[:120], font=MONO, fill=(30, 40, 60))
    if caption:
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

    # 01 — task A, anonymous: the handout sample decoded and refused
    page.goto(f'{BASE}/tokens')
    page.click('#load-sample')
    page.wait_for_selector('#inspect-out .wb-verdict')
    framed(page, '01_task_a_sample', 'handout sample: decoded, then REJECTED', target='#task-a')

    # 02 — task B: the six scenarios
    page.click('#run-checklist')
    page.wait_for_selector('#checklist-table tr:nth-child(7)')
    framed(page, '02_task_b_checklist', 'six defective tokens, six refusals', target='#task-b')

    # 03 — tasks D and E, anonymous
    page.check('#abac-form [name=useHour]')
    page.fill('#abac-form [name=hour]', '3')
    page.click('#abac-form button[type=submit]')
    page.wait_for_selector('#abac-out table')
    page.select_option('#rbac-form [name=permission]', 'invoices:update')
    page.click('#rbac-form button[type=submit]')
    page.wait_for_selector('#rbac-out .status')
    framed(page, '03_task_d_e_policies', 'RBAC and ABAC (with the time-window extension)', target='#task-d')
    framed(page, '03b_task_e', 'ABAC cases and the extension at 03:00', target='#task-e')

    # 04 — an authorization request with an unregistered redirect_uri is refused on the server's own page
    login(page, 'user', 'user123')
    page.goto(f'{BASE}/oauth2/authorize?response_type=code&client_id=workbench'
              '&redirect_uri=http://evil.example/cb&scope=openid&state=x')
    framed(page, '04_authorize_refused', 'unregistered redirect_uri: no redirect', clip={'x': 0, 'y': 0, 'width': W, 'height': 520})

    # 05..06 — task C: the real flow
    page.goto(f'{BASE}/tokens')
    page.evaluate("document.querySelectorAll('#order-table select').forEach((s,i)=>{s.value=[5,3,1,6,2,4][i]})")
    page.click('#check-order')
    page.click('#start-flow')
    page.wait_for_url('**/oauth2/authorize**')
    framed(page, '05_consent', 'step 2: signed in, consent page', clip={'x': 0, 'y': 0, 'width': W, 'height': 640})
    page.click('button[value=approve]')
    page.wait_for_url('**/tokens/callback**')
    page.wait_for_selector('#steps li:nth-child(8)')
    framed(page, '05b_callback', 'step 5-8: state check, token exchange, replay refused',
           clip={'x': 0, 'y': 0, 'width': W, 'height': 560})
    page.click('a.button')
    page.wait_for_selector('#flow-tokens table')
    framed(page, '06_flow_done', 'flow finished: access token vs ID Token', target='#flow')

    # 07..09 — task F with the token from the flow
    page.select_option('#invoice-form [name=invoice]', 'INV-1001')
    page.click('#invoice-form button[type=submit]')
    page.wait_for_selector('#invoice-out table')
    framed(page, '07_invoice_200', 'valid token, INV-1001, managed device', target='#invoice-out')
    page.select_option('#invoice-form [name=invoice]', 'INV-1004')
    page.uncheck('#invoice-form [name=managed]')
    page.click('#invoice-form button[type=submit]')
    page.wait_for_function("document.querySelector('#invoice-out .status').textContent.includes('403')")
    framed(page, '08_invoice_403', 'unmanaged device: ABAC refuses', target='#invoice-out')
    page.click('#run-negative')
    page.wait_for_selector('#negative-table tr:nth-child(11)')
    page.wait_for_timeout(600)
    framed(page, '09a_negative_tests', 'ten cases against the real decision process', target='#negative-table')
    framed(page, '09b_audit_log', 'audit log: subject, decision, policy, jti; no token', target='#audit-table')

    # 10 — a tampered token: readable, not believed
    page.click('#mint-tampered')
    page.wait_for_selector('#inspect-out .bad-verdict')
    framed(page, '10_tampered', 'roles changed to billing-admin: decoded fine, signature fails', target='#task-a')

    browser.close()
print('screenshots written to', IMG)
