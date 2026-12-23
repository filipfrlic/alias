#!/usr/bin/env python3
"""Prepares the Alias web build in place. Standard library only; run from anywhere:

    python3 web/build.py                       # words, font, service-worker precache list
    python3 web/build.py --base-url https://me.github.io/alias/   # also set the public URL

1. Merges app/src/main/res/raw/words_<lang>_*.json into web/words/<lang>.json (a plain list of
   strings, deduplicated case-insensitively, first occurrence wins — like WordRepository.kt) and
   writes web/words/index.json listing the languages that exist.
2. Copies app/src/main/res/font/fredoka.ttf into web/fonts/ when it changed.
3. Rewrites the precache list and VERSION in web/sw.js so a changed file reaches installed copies.
4. With --base-url, replaces the absolute site URL (canonical, og:url, og:image, sitemap, robots)
   in every page; the current value lives in web/site.json.
"""
import argparse
import hashlib
import json
import re
import shutil
import sys
from pathlib import Path

WEB = Path(__file__).resolve().parent
REPO = WEB.parent
RAW = REPO / 'app' / 'src' / 'main' / 'res' / 'raw'
FONT = REPO / 'app' / 'src' / 'main' / 'res' / 'font' / 'fredoka.ttf'

# Order and autonyms of WordLanguage.kt; unknown codes are appended.
LANGUAGES = {'hr': 'Hrvatski', 'sr': 'Srpski', 'sl': 'Slovenščina', 'en': 'English'}

# Never precached: tooling, sources, screenshots, the TTF fallback (woff2 is what browsers load).
PRECACHE_EXCLUDE = {'build.py', 'sw.js', 'site.json', 'robots.txt', 'sitemap.xml', '.nojekyll'}
PRECACHE_EXCLUDE_DIRS = {'screenshots', 'tools', '__pycache__'}
PRECACHE_EXCLUDE_SUFFIX = {'.ttf', '.py', '.md'}
SOCIAL_ONLY = {'og-image.png', 'og-image-en.png'}

PAGES = ['index.html', 'pravila.html', 'en/rules.html']


def build_words():
    out_dir = WEB / 'words'
    out_dir.mkdir(exist_ok=True)
    groups = {}
    for path in sorted(RAW.glob('words_*.json')):
        m = re.fullmatch(r'words_([a-z]{2,3})_[a-z0-9]+\.json', path.name)
        if m:
            groups.setdefault(m.group(1), []).append(path)
    index = []
    order = list(LANGUAGES) + sorted(set(groups) - set(LANGUAGES))
    for code in order:
        files = groups.get(code)
        if not files:
            continue
        seen, words = set(), []
        for path in files:
            try:
                entries = json.loads(path.read_text(encoding='utf-8'))
            except (OSError, json.JSONDecodeError) as e:
                sys.exit(f'{path.name}: {e}')
            for entry in entries:
                text = ' '.join(str(entry.get('w', '')).split()) if isinstance(entry, dict) else ''
                if not text:
                    continue
                key = text.lower()
                if key not in seen:
                    seen.add(key)
                    words.append(text)
        if not words:
            continue
        (out_dir / f'{code}.json').write_text(
            json.dumps(words, ensure_ascii=False, separators=(',', ':')), encoding='utf-8')
        index.append({'code': code, 'name': LANGUAGES.get(code, code), 'count': len(words)})
        print(f'words/{code}.json  {len(words):5d} words from {len(files)} file(s)')
    # Lists that disappeared from the app should not linger on the site.
    for stale in out_dir.glob('*.json'):
        if stale.stem != 'index' and stale.stem not in {l['code'] for l in index}:
            stale.unlink()
            print(f'removed stale {stale.relative_to(WEB)}')
    (out_dir / 'index.json').write_text(json.dumps({'languages': index}, ensure_ascii=False, indent=1) + '\n',
                                        encoding='utf-8')


def copy_font():
    dest = WEB / 'fonts' / 'fredoka.ttf'
    dest.parent.mkdir(exist_ok=True)
    if FONT.exists() and (not dest.exists() or dest.read_bytes() != FONT.read_bytes()):
        shutil.copyfile(FONT, dest)
        print('fonts/fredoka.ttf copied')
    if not (WEB / 'fonts' / 'fredoka.woff2').exists():
        print('note: fonts/fredoka.woff2 missing; run tools/make_assets.py (the TTF fallback still works)')


def precache_files():
    files = []
    for path in sorted(WEB.rglob('*')):
        if not path.is_file():
            continue
        rel = path.relative_to(WEB)
        if rel.parts[0] in PRECACHE_EXCLUDE_DIRS or any(p.startswith('.') for p in rel.parts):
            continue
        if rel.name in PRECACHE_EXCLUDE or rel.suffix in PRECACHE_EXCLUDE_SUFFIX or rel.name in SOCIAL_ONLY:
            continue
        files.append(rel.as_posix())
    return files


def update_sw():
    sw = WEB / 'sw.js'
    source = sw.read_text(encoding='utf-8')
    files = precache_files()
    digest = hashlib.sha256()
    for rel in files:
        digest.update(rel.encode())
        digest.update((WEB / rel).read_bytes())
    # The worker's own logic counts too, minus the generated lines.
    digest.update(re.sub(r"const VERSION = '[^']*';", '', source).encode())
    version = digest.hexdigest()[:12]
    listing = ',\n'.join(f"  '{f}'" for f in ['./'] + files)
    new = re.sub(r'(// BEGIN PRECACHE\n).*?(\n// END PRECACHE)',
                 lambda m: f'{m.group(1)}const PRECACHE = [\n{listing},\n];{m.group(2)}', source, flags=re.S)
    new = re.sub(r"const VERSION = '[^']*';", f"const VERSION = '{version}';", new)
    if new != source:
        sw.write_text(new, encoding='utf-8')
    print(f'sw.js  version {version}, {len(files) + 1} precached URLs')


def set_base_url(base):
    if not re.match(r'^https?://', base):
        sys.exit('--base-url must start with http:// or https://')
    if not base.endswith('/'):
        base += '/'
    config_path = WEB / 'site.json'
    config = json.loads(config_path.read_text(encoding='utf-8'))
    old = config['base_url']
    targets = [WEB / p for p in PAGES] + [WEB / 'robots.txt', WEB / 'sitemap.xml']
    for path in targets:
        text = path.read_text(encoding='utf-8')
        if old in text:
            path.write_text(text.replace(old, base), encoding='utf-8')
    config['base_url'] = base
    config_path.write_text(json.dumps(config, indent=1) + '\n', encoding='utf-8')
    print(f'base URL {old} -> {base}')


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument('--base-url', help='public URL the site is served from, e.g. https://me.github.io/alias/')
    args = parser.parse_args()
    build_words()
    copy_font()
    if args.base_url:
        set_base_url(args.base_url)
    update_sw()


if __name__ == '__main__':
    main()
