"""Lab 11: the flow diagram of the report (client, authorization server, resource server).
    python docs/lab11/diagram.py   ->   docs/lab11/img/00_flow_diagram.png
"""
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

OUT = Path(__file__).resolve().parent / 'img' / '00_flow_diagram.png'
OUT.parent.mkdir(exist_ok=True)
W, H = 1700, 980
BG, INK, MUTED = (255, 255, 255), (22, 32, 58), (96, 108, 135)
NAVY, GOLD, BLUE, GREEN, RED = (24, 42, 88), (196, 150, 40), (31, 111, 235), (28, 130, 76), (190, 60, 50)
F = ImageFont.truetype(r'C:\Windows\Fonts\segoeui.ttf', 22)
FB = ImageFont.truetype(r'C:\Windows\Fonts\segoeuib.ttf', 26)
FS = ImageFont.truetype(r'C:\Windows\Fonts\segoeui.ttf', 19)
MONO = ImageFont.truetype(r'C:\Windows\Fonts\consola.ttf', 19)

img = Image.new('RGB', (W, H), BG)
d = ImageDraw.Draw(img)


def box(x, y, w, h, title, lines, color):
    d.rounded_rectangle((x, y, x + w, y + h), radius=18, fill=(247, 249, 253), outline=color, width=4)
    d.rounded_rectangle((x, y, x + w, y + 54), radius=18, fill=color)
    d.rectangle((x, y + 30, x + w, y + 54), fill=color)
    d.text((x + w / 2, y + 27), title, font=FB, fill=(255, 255, 255), anchor='mm')
    for i, line in enumerate(lines):
        d.text((x + 20, y + 74 + i * 30), line, font=FS, fill=INK)


def arrow(p, q, color, label, num, dashed=False, label_at=0.5, dy=-16, anchor='mm'):
    (x1, y1), (x2, y2) = p, q
    if dashed:
        n = 24
        for i in range(0, n, 2):
            a, b = i / n, (i + 1) / n
            d.line((x1 + (x2 - x1) * a, y1 + (y2 - y1) * a, x1 + (x2 - x1) * b, y1 + (y2 - y1) * b), fill=color, width=4)
    else:
        d.line((x1, y1, x2, y2), fill=color, width=4)
    # head
    import math
    ang = math.atan2(y2 - y1, x2 - x1)
    for s in (-0.45, 0.45):
        d.line((x2, y2, x2 - 20 * math.cos(ang + s), y2 - 20 * math.sin(ang + s)), fill=color, width=4)
    mx, my = x1 + (x2 - x1) * label_at, y1 + (y2 - y1) * label_at
    d.ellipse((mx - 17, my + dy - 17, mx + 17, my + dy + 17), fill=color)
    d.text((mx, my + dy), str(num), font=FB, fill=(255, 255, 255), anchor='mm')
    d.text((mx + 26, my + dy), label, font=FS, fill=INK, anchor='lm')


d.text((W / 2, 36), 'Authorization Code flow with PKCE, OpenID Connect and a protected API', font=FB, fill=NAVY, anchor='mm')

box(40, 90, 460, 250, 'User (browser)', ['resource owner', 'signs in on the authorization', 'server and gives consent;', 'never types a password into', 'the client or the API'], GOLD)
box(40, 560, 460, 330, 'Client  (workbench)', ['public client, no secret', '1 creates code_verifier', '   code_challenge = S256(verifier)', '2 keeps state and nonce', '3 checks state on return', '4 sends the verifier with the code', 'sends only the ACCESS token to the API'], BLUE)
box(1190, 90, 470, 330, 'Authorization server', ['/oauth2/authorize  /oauth2/token', '/oauth2/jwks  (public key)', 'authenticates the user', 'issues: one-time code (60 s),', '  access token (typ at+jwt),', '  ID Token (aud = client)', 'signs with a private RS256 key'], NAVY)
box(1190, 560, 470, 330, 'Resource server (invoice API)', ['GET /api/lab11/invoices/{id}', 'validates: alg, signature, iss,', '  aud, exp/nbf, token purpose', 'checks scope invoices:read', 'RBAC (roles) and ABAC (attributes)', 'writes the audit log', 'never stores the bearer token'], GREEN)

arrow((270, 560), (270, 340), GOLD, 'redirect to /oauth2/authorize', 1, label_at=0.5, dy=0)
arrow((500, 150), (1190, 150), GOLD, 'login + consent', 2, label_at=0.5, dy=-26)
arrow((1190, 300), (500, 300), BLUE, 'redirect_uri?code=…&state=…', 3, label_at=0.5, dy=-26)
arrow((500, 600), (1190, 380), BLUE, 'POST /oauth2/token: code + code_verifier', 4, label_at=0.3, dy=-66)
arrow((1190, 415), (500, 645), NAVY, 'access token + ID Token', 5, label_at=0.55, dy=40)
arrow((500, 800), (1190, 800), GREEN, 'Authorization: Bearer <access token>', 6, label_at=0.5, dy=-26)
arrow((1425, 560), (1425, 420), MUTED, 'JWKS, cached', 7, dashed=True, label_at=0.5, dy=0)
arrow((1190, 860), (500, 860), RED, '200 invoice / 401 invalid_token / 403', 8, label_at=0.5, dy=26)

d.text((W / 2, H - 28), 'Steps 1-5 are the OAuth 2.1 / OIDC flow of task C; steps 6-8 are the decision process of task F. '
       'The ID Token never travels to the API.', font=FS, fill=MUTED, anchor='mm')
img.save(OUT)
print(OUT)
