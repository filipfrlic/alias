# Rebuilds store/screenshots, store/feature-graphic.png and store/icon-512.png from store/raw.
# Run from the repo root: python3 store/compose.py  (needs Pillow and rsvg-convert)
import re, subprocess, os, tempfile
from PIL import Image, ImageDraw, ImageFont, ImageFilter

FONT = 'app/src/main/res/font/fredoka.ttf'
RAW = 'store/raw'; OUT = 'store/screenshots'
BG0, BG1 = (15, 10, 30), (38, 27, 71)
WHITE, MUTED, PRIMARY, GLOW = (245, 243, 255), (184, 176, 208), (124, 58, 237), (167, 139, 250)

def font(size, weight='Bold'):
    f = ImageFont.truetype(FONT, size); f.set_variation_by_name(weight); return f

def gradient(w, h, top=BG0, bottom=BG1):
    im = Image.new('RGB', (w, h))
    px = im.load()
    for y in range(h):
        t = y / (h - 1)
        c = tuple(round(top[i] + (bottom[i] - top[i]) * t) for i in range(3))
        for x in range(w): px[x, y] = c
    return im

def glow_blob(im, cx, cy, r, color, alpha=110):
    layer = Image.new('RGBA', im.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(layer); d.ellipse((cx - r, cy - r, cx + r, cy + r), fill=color + (alpha,))
    layer = layer.filter(ImageFilter.GaussianBlur(r * 0.6))
    im.paste(layer, (0, 0), layer)

def rounded(im, radius):
    mask = Image.new('L', im.size, 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, im.width - 1, im.height - 1), radius, fill=255)
    out = im.convert('RGBA'); out.putalpha(mask); return out

def wrap(draw, text, f, maxw):
    words, lines, cur = text.split(), [], ''
    for w in words:
        t = (cur + ' ' + w).strip()
        if draw.textlength(t, font=f) <= maxw: cur = t
        else: lines.append(cur); cur = w
    lines.append(cur); return lines

def screenshot(src, headline, sub, out, accent):
    W, H = 1080, 1920
    im = gradient(W, H).convert('RGBA')
    glow_blob(im, W // 2, 1500, 520, accent, 70)
    d = ImageDraw.Draw(im)
    fh, fs = font(72), font(38, 'Medium')
    lines = wrap(d, headline, fh, W - 140)
    y = 120
    for ln in lines:
        d.text((W // 2, y), ln, font=fh, fill=WHITE, anchor='ma'); y += 86
    y += 10
    for ln in wrap(d, sub, fs, W - 160):
        d.text((W // 2, y), ln, font=fs, fill=MUTED, anchor='ma'); y += 52
    top = max(y + 50, 440)
    shot = Image.open(f'{RAW}/{src}').convert('RGB')
    # The raw captures are the emulator's native 19.5:9 (1440x3120). Size the mockup so the whole
    # phone, bezel included, sits above a bottom margin instead of running off the canvas.
    BOTTOM = 80
    sh = H - BOTTOM - top - 2 * 14; sw = round(shot.width * sh / shot.height)
    shot = rounded(shot.resize((sw, sh), Image.LANCZOS), 56)
    x = (W - sw) // 2
    # device frame glow + bezel
    frame = Image.new('RGBA', im.size, (0, 0, 0, 0))
    fd = ImageDraw.Draw(frame)
    pad = 14
    fd.rounded_rectangle((x - pad, top - pad, x + sw + pad, top + sh + pad), 70, fill=accent + (150,))
    frame = frame.filter(ImageFilter.GaussianBlur(28))
    im.paste(frame, (0, 0), frame)
    d.rounded_rectangle((x - pad, top - pad, x + sw + pad, top + sh + pad), 70, fill=(20, 14, 40), outline=accent, width=4)
    im.paste(shot, (x, top), shot)
    im = im.crop((0, 0, W, H)).convert('RGB')
    im.save(f'{OUT}/{out}', optimize=True)
    print('wrote', out, im.size)

shots = [
    ('05-play.png', 'Objasni riječ prije nego istekne vrijeme', 'Jedan objašnjava, tim traži riječ. Točno ili preskoči – bez papira i pješčanog sata.', '01-igra.png', PRIMARY),
    ('04b-turn-intro-scores.png', 'Jasno tko je na redu', 'Prije svake runde vidi se tko objašnjava, tko traži riječ i kako stoje svi timovi.', '02-runda.png', (56, 189, 248)),
    ('07-game-over.png', 'Pobjednik na kraju igre', 'Ljestvica s bodovima i revanš s istim timovima jednim dodirom.', '03-pobjednik.png', (251, 191, 36)),
    ('02-setup.png', 'Timovi u par sekundi', 'Dva igrača po timu, koliko god timova želite. Dodaj ili ukloni tim jednim dodirom.', '04-timovi.png', (52, 211, 153)),
    ('06-review.png', 'Pregled runde', 'Ispravi svaki pogodak ili preskok prije nego se bodovi zbroje.', '05-pregled.png', (244, 114, 182)),
    ('03-settings.png', 'Pravila po vašoj mjeri', 'Bodovi za pobjedu, trajanje runde i kazna za preskakanje.', '06-postavke.png', (139, 92, 246)),
    ('01-home.png', 'Društvena igra riječima', 'Za obitelj, prijatelje i tulume. Bez oglasa, bez interneta, bez računa.', '07-alias.png', PRIMARY),
]
for s in shots: screenshot(*s)

# ---- feature graphic 1024x500
W, H = 1024, 500
im = gradient(W, H, (26, 18, 51), (15, 10, 30)).convert('RGBA')
glow_blob(im, 300, 250, 260, PRIMARY, 120)
glow_blob(im, 800, 260, 220, (56, 189, 248), 60)
d = ImageDraw.Draw(im)
fw = font(150)
# soft glow behind wordmark
g = Image.new('RGBA', im.size, (0, 0, 0, 0)); ImageDraw.Draw(g).text((W // 2, 180), 'Alias', font=fw, fill=GLOW + (160,), anchor='mm')
g = g.filter(ImageFilter.GaussianBlur(22)); im.paste(g, (0, 0), g)
d.text((W // 2, 180), 'Alias', font=fw, fill=WHITE, anchor='mm')
d.text((W // 2, 300), 'Igra riječima', font=font(52, 'SemiBold'), fill=MUTED, anchor='mm')
d.text((W // 2, 400), 'Objasni  ·  Pogodi  ·  Pobijedi', font=font(34, 'Medium'), fill=(200, 190, 230), anchor='mm')
for i, c in enumerate([(139, 92, 246), (56, 189, 248), (52, 211, 153), (251, 191, 36), (251, 113, 133), (244, 114, 182)]):
    d.ellipse((W // 2 - 120 + i * 48 - 9, 455 - 9, W // 2 - 120 + i * 48 + 9, 455 + 9), fill=c)
im.convert('RGB').save('store/feature-graphic.png', optimize=True); print('wrote feature-graphic.png')

# ---- 512x512 icon from the adaptive icon vectors (full-bleed square, Play rounds it)
xml = open('app/src/main/res/drawable/ic_launcher_foreground.xml').read()
path = re.search(r'pathData="([^"]+)"', xml).group(1)
svg = f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 108 108" width="512" height="512"><rect width="108" height="108" fill="#6A21D1"/><path d="{path}" fill="#FFFFFF"/></svg>'
_tmp = tempfile.mkdtemp(prefix='alias-icon-')
svg_path, png_path = os.path.join(_tmp, 'icon.svg'), os.path.join(_tmp, 'icon-full.png')
with open(svg_path, 'w') as f:
    f.write(svg)
# Play's icon is shown at the 72/108 "safe" crop of the adaptive canvas; crop to the inner 72dp so the wordmark sits like it does on a launcher
subprocess.run(['rsvg-convert', '-w', '768', '-h', '768', svg_path, '-o', png_path], check=True)
ic = Image.open(png_path).crop((128, 128, 640, 640))
ic.save('store/icon-512.png', optimize=True); print('wrote icon-512.png', ic.size)
