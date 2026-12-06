#!/usr/bin/env python3
"""One-off generator for the web's binary assets. Re-run only when the design changes:

    uv run --with pillow --with fonttools --with brotli python3 web/tools/make_assets.py

Writes web/fonts/fredoka.woff2 (Latin subset of the app's variable Fredoka, weight axis kept),
web/icons/* (favicon, apple-touch, PWA any + maskable) and web/og-image{,-en}.png (1200x630).
"""
from pathlib import Path

from fontTools import subset
from fontTools.ttLib import TTFont
from PIL import Image, ImageDraw, ImageFilter, ImageFont

WEB = Path(__file__).resolve().parents[1]
REPO = WEB.parent
FONT = REPO / 'app' / 'src' / 'main' / 'res' / 'font' / 'fredoka.ttf'
ICON = REPO / 'store' / 'icon-512.png'

BG0, BG1 = (15, 10, 30), (38, 27, 71)
WHITE, MUTED, PRIMARY, GLOW = (245, 243, 255), (184, 176, 208), (124, 58, 237), (167, 139, 250)
SURFACE, CORRECT, SKIP = (26, 18, 51), (52, 211, 153), (251, 113, 133)
ICON_BG = (106, 33, 209)
TEAM = [(139, 92, 246), (56, 189, 248), (52, 211, 153), (251, 191, 36), (251, 113, 133), (244, 114, 182)]


def font(size, weight='Bold'):
    f = ImageFont.truetype(str(FONT), size)
    f.set_variation_by_name(weight)
    return f


def make_woff2():
    out = WEB / 'fonts' / 'fredoka.woff2'
    out.parent.mkdir(exist_ok=True)
    options = subset.Options()
    options.flavor = 'woff2'
    options.layout_features = ['*']
    options.notdef_outline = True
    tt = TTFont(str(FONT))
    # Basic Latin, Latin-1, Latin Extended-A/B (č ć đ š ž …), general punctuation, arrows, euro.
    unicodes = list(range(0x20, 0x7F)) + list(range(0xA0, 0x250)) + list(range(0x2000, 0x206F)) + [0x20AC, 0x2192, 0x2122]
    s = subset.Subsetter(options)
    s.populate(unicodes=unicodes)
    s.subset(tt)
    tt.flavor = 'woff2'
    tt.save(str(out))
    print(f'{out.relative_to(WEB)}  {out.stat().st_size // 1024} KB (from {FONT.stat().st_size // 1024} KB TTF)')


def icon_square(size, text_ratio):
    """The Play icon's look: white Fredoka wordmark on the brand purple."""
    scale = 4
    big = size * scale
    im = Image.new('RGB', (big, big), ICON_BG)
    d = ImageDraw.Draw(im)
    f = font(100)
    width = d.textlength('Alias', font=f)
    f = font(int(100 * big * text_ratio / width))
    d.text((big / 2, big / 2), 'Alias', font=f, fill=(255, 255, 255), anchor='mm')
    return im.resize((size, size), Image.LANCZOS)


def make_icons():
    icons = WEB / 'icons'
    icons.mkdir(exist_ok=True)
    src = Image.open(ICON).convert('RGB')
    for size, name in [(512, 'icon-512.png'), (192, 'icon-192.png'), (180, 'apple-touch-icon.png'), (32, 'favicon-32.png')]:
        src.resize((size, size), Image.LANCZOS).save(icons / name, optimize=True)
    # Maskable: the launcher may crop to a circle of 80 % diameter, so the wordmark shrinks to fit.
    icon_square(512, 0.62).save(icons / 'icon-maskable-512.png', optimize=True)
    (icons / 'favicon.svg').write_text(
        '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 64 64">'
        '<rect width="64" height="64" rx="14" fill="#6A21D1"/>'
        '<text x="32" y="46" text-anchor="middle" font-family="Fredoka, ui-rounded, system-ui, sans-serif" '
        'font-weight="700" font-size="44" fill="#fff">A</text></svg>\n',
        encoding='utf-8',
    )
    print('icons/  icon-512, icon-192, icon-maskable-512, apple-touch-icon, favicon-32, favicon.svg')


def gradient(w, h):
    im = Image.new('RGB', (w, h))
    px = im.load()
    for y in range(h):
        for x in range(w):
            t = (x / w) * 0.35 + (y / h) * 0.65
            px[x, y] = tuple(round(BG0[i] + (BG1[i] - BG0[i]) * t) for i in range(3))
    return im


def glow(im, cx, cy, r, color, alpha):
    layer = Image.new('RGBA', im.size, (0, 0, 0, 0))
    ImageDraw.Draw(layer).ellipse((cx - r, cy - r, cx + r, cy + r), fill=color + (alpha,))
    layer = layer.filter(ImageFilter.GaussianBlur(r * 0.6))
    im.alpha_composite(layer)


def og_image(path, tagline, line, word, correct, skip, badge):
    W, H = 1200, 630
    im = gradient(W, H).convert('RGBA')
    glow(im, 260, 180, 300, PRIMARY, 120)
    glow(im, 980, 470, 280, (56, 189, 248), 50)

    # Wordmark with a soft halo, like the home screen.
    halo = Image.new('RGBA', im.size, (0, 0, 0, 0))
    ImageDraw.Draw(halo).text((80, 120), 'Alias', font=font(168), fill=GLOW + (170,))
    im.alpha_composite(halo.filter(ImageFilter.GaussianBlur(22)))
    d = ImageDraw.Draw(im)
    d.text((80, 120), 'Alias', font=font(168), fill=WHITE)
    d.text((86, 330), tagline, font=font(54, 'SemiBold'), fill=MUTED)
    d.text((86, 420), line, font=font(34, 'Medium'), fill=WHITE)
    for i, c in enumerate(TEAM):
        d.ellipse((90 + i * 40, 512, 112 + i * 40, 534), fill=c)

    # A tilted word card with the round's two buttons.
    card = Image.new('RGBA', (440, 420), (0, 0, 0, 0))
    cd = ImageDraw.Draw(card)
    cd.rounded_rectangle((0, 0, 439, 300), 36, fill=SURFACE + (255,))
    cd.text((220, 150), word, font=font(72), fill=WHITE, anchor='mm')
    for x0, label, color in [(0, skip, SKIP), (230, correct, CORRECT)]:
        cd.rounded_rectangle((x0, 330, x0 + 209, 400), 35, fill=SURFACE + (255,), outline=color + (255,), width=4)
        cd.text((x0 + 105, 365), label, font=font(30, 'SemiBold'), fill=WHITE, anchor='mm')
    shadow = Image.new('RGBA', card.size, (0, 0, 0, 0))
    ImageDraw.Draw(shadow).rounded_rectangle((0, 0, 439, 300), 36, fill=PRIMARY + (150,))
    shadow = shadow.filter(ImageFilter.GaussianBlur(26))
    card_rot = card.rotate(-6, resample=Image.BICUBIC, expand=True)
    shadow_rot = shadow.rotate(-6, resample=Image.BICUBIC, expand=True)
    im.alpha_composite(shadow_rot, (690, 95))
    im.alpha_composite(card_rot, (690, 95))

    # "Play online" pill, top right.
    bw = d.textlength(badge, font=font(28, 'SemiBold')) + 56
    d.rounded_rectangle((W - 60 - bw, 40, W - 60, 92), 26, fill=PRIMARY)
    d.text((W - 60 - bw / 2, 66), badge, font=font(28, 'SemiBold'), fill=WHITE, anchor='mm')
    im.convert('RGB').save(path, optimize=True)
    print(f'{path.relative_to(WEB)}  {W}x{H}')


def main():
    make_woff2()
    make_icons()
    og_image(WEB / 'og-image.png', 'Igra riječima', 'Igraj online · besplatno · bez oglasa', 'maslačak', 'Točno', 'Preskoči', 'Igraj u pregledniku')
    og_image(WEB / 'og-image-en.png', 'Word party game', 'Play online · free · no ads', 'sunflower', 'Correct', 'Skip', 'Play in your browser')


if __name__ == '__main__':
    main()
