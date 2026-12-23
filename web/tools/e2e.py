#!/usr/bin/env python3
"""Headless smoke test of the web build; also writes screenshots to web/screenshots/.

    uv run --with playwright playwright install chromium   # once
    uv run --with playwright python3 web/tools/e2e.py

Serves web/ on a free port, plays a full short game (10 points, 30 s rounds, ?fast=1 so a round
takes 3 s; the main game uses ?speed=4 so screenshots fit in a round) on a 390x844 phone viewport, and checks the extras: own words, resume, abandon, back
button, share fallback, English UI, rules pages, offline reload. Fails on any console error,
page error or request that leaves localhost.
"""
import functools
import os
import time
import http.server
import socket
import sys
import threading
from pathlib import Path

from playwright.sync_api import expect, sync_playwright

WEB = Path(__file__).resolve().parents[1]
SHOTS = WEB / 'screenshots'


def serve():
    with socket.socket() as s:
        s.bind(('127.0.0.1', 0))
        port = s.getsockname()[1]
    class Quiet(http.server.SimpleHTTPRequestHandler):
        def log_message(self, *args):
            pass
    handler = functools.partial(Quiet, directory=str(WEB))
    server = http.server.ThreadingHTTPServer(('127.0.0.1', port), handler)
    threading.Thread(target=server.serve_forever, daemon=True).start()
    return server, f'http://127.0.0.1:{port}/'


T0 = time.monotonic()


def main():
    SHOTS.mkdir(exist_ok=True)
    server, base = serve()
    problems = []
    with sync_playwright() as p:
        # E2E_CHANNEL=chromium uses the full browser in new-headless mode instead of headless-shell.
        browser = p.chromium.launch(channel=os.environ.get('E2E_CHANNEL') or None)
        ctx = browser.new_context(
            viewport={'width': 390, 'height': 844}, device_scale_factor=2, is_mobile=True, has_touch=True,
            locale='hr-HR', permissions=['clipboard-read', 'clipboard-write'],
        )
        page = ctx.new_page()
        try:
            run(page, ctx, browser, base, problems)
        except Exception:
            print('clock log:', page.evaluate('window.__aliasClock'))
            print('problems so far:', problems)
            raise
        browser.close()
    server.shutdown()
    report(problems)


def report(problems):
    if problems:
        print('\nPROBLEMS:')
        for line in problems:
            print(' -', line)
        sys.exit(1)
    print('\nAll checks passed.')


def run(page, ctx, browser, base, problems):
    if True:

        def on_console(msg):
            if msg.type in ('error', 'warning'):
                problems.append(f'console {msg.type}: {msg.text} @ {page.url}')
        page.on('console', on_console)
        page.on('pageerror', lambda e: problems.append(f'pageerror: {e} @ {page.url}'))
        page.on('request', lambda r: None if r.url.startswith(base) or r.url.startswith('data:')
                else problems.append(f'external request: {r.url}'))
        page.on('requestfailed', lambda r: problems.append(f'request failed: {r.url} {r.failure}'))

        def shot(name, full=False):
            page.screenshot(path=str(SHOTS / f'{name}.png'), full_page=full)
            print(f'{time.monotonic() - T0:6.1f}s screenshot {name}', flush=True)

        btn = lambda name: page.get_by_role('button', name=name, exact=True)

        # Home
        page.goto(base + '?speed=4')
        expect(page.locator('h1.wordmark')).to_have_text('Alias')
        expect(btn('Nova igra')).to_be_visible()
        store = page.locator('a.store-btn')
        expect(store).to_have_attribute('href', 'https://play.google.com/store/apps/details?id=com.filipfrlic.alias'
                                        '&referrer=utm_source%3Dweb%26utm_medium%3Dsite%26utm_campaign%3Dhome')
        page.wait_for_timeout(600)
        shot('01-home')
        shot('01b-home-full', full=True)

        # Setup, back button returns home
        btn('Nova igra').click()
        expect(page.get_by_role('heading', name='Timovi')).to_be_visible()
        page.go_back()
        expect(btn('Nova igra')).to_be_visible()
        btn('Nova igra').click()
        names = page.locator('input.field')
        for i, value in enumerate(['Lisice', 'Ana', 'Marko', 'Pande', 'Iva', 'Luka']):
            names.nth(i).fill(value)
        btn('Dodaj tim').click()
        expect(page.locator('.team-card')).to_have_count(3)
        page.get_by_role('button', name='Ukloni tim 3').click()
        expect(page.locator('.team-card')).to_have_count(2)
        page.wait_for_timeout(450)
        shot('02-setup')

        # Settings: 10 points, 30 s, check the four word languages
        btn('Postavke').click()
        sheet = page.locator('dialog.sheet')
        expect(sheet).to_be_visible()
        for code in ['Hrvatski', 'Srpski', 'Slovenščina', 'English']:
            expect(sheet.get_by_text(code, exact=True)).to_be_visible()
        for _ in range(8):
            btn('Smanji bodove za pobjedu').click()
        for _ in range(3):
            btn('Skrati trajanje runde').click()
        expect(sheet.locator('output').nth(0)).to_have_text('10')
        expect(sheet.locator('output').nth(1)).to_have_text('30 s')
        page.wait_for_timeout(400)
        shot('03-settings')

        # Own words: mixed in, "only" needs 10
        sheet.get_by_role('button', name='Vlastite riječi').click()
        editor = page.locator('dialog.fullscreen')
        editor.locator('textarea').fill('teta Marija\nljetovanje na Visu, fotosinteza; teta marija')
        expect(editor.get_by_text('3 riječi')).to_be_visible()
        expect(editor.locator('input.switch')).to_be_disabled()
        shot('03b-own-words')
        editor.get_by_role('button', name='Spremi').click()
        expect(sheet.locator('.row-count')).to_have_text('3')
        sheet.get_by_role('button', name='Spremi').click()
        expect(sheet).to_have_count(0)

        # Turn intro
        btn('Pokreni igru').click()
        expect(page.locator('.team-name')).to_have_text('Lisice')
        expect(page.locator('.role-row').first).to_contain_text('Ana')
        page.wait_for_timeout(700)
        shot('04-turn-intro')
        btn('Kreni').click()
        page.wait_for_timeout(30)
        shot('04b-countdown')

        # Play: one swipe right, one swipe left, then buttons until 10 correct
        expect(page.locator('.ring')).to_be_visible()
        card = page.locator('.word-card').last
        box = card.bounding_box()
        cx, cy = box['x'] + box['width'] / 2, box['y'] + box['height'] / 2
        first_word = card.inner_text()
        page.mouse.move(cx, cy)
        page.mouse.down()
        page.mouse.move(cx + 90, cy, steps=5)
        shot('05-play-swiping')
        page.mouse.move(cx + 200, cy, steps=5)
        page.mouse.up()
        page.mouse.move(cx, cy)
        page.mouse.down()
        page.mouse.move(cx - 200, cy, steps=8)
        page.mouse.up()
        expect(page.locator('.chip-value')).to_have_text('1')
        page.wait_for_timeout(350)
        shot('05b-play')
        for _ in range(10):
            btn('Točno').click()
        expect(page.locator('.chip-value')).to_have_text('11')

        # Review (time runs out by itself): first word was swiped right, second left
        expect(page.get_by_role('heading', name='Runda gotova')).to_be_visible(timeout=12000)
        rows = page.locator('.review-row')
        expect(rows.first).to_contain_text(first_word)
        expect(rows.first.get_by_role('switch')).to_have_attribute('aria-checked', 'true')
        expect(rows.nth(1).get_by_role('switch')).to_have_attribute('aria-checked', 'false')
        expect(rows.last.get_by_role('switch')).to_have_attribute('aria-checked', 'false')  # word left at time-up
        page.wait_for_timeout(900)
        expect(page.locator('.review-score-value')).to_have_text('11')
        rows.nth(2).get_by_role('switch').click()
        expect(page.locator('.review-score-value')).to_have_text('10')
        page.wait_for_timeout(450)
        shot('06-review')
        btn('Nastavi').click()

        # Team 2's turn: Iva explains; game must not end before they play
        expect(page.locator('.team-name')).to_have_text('Pande')
        expect(page.locator('.score-row.is-current .score-value')).to_have_text('0')
        btn('Kreni').click()
        expect(page.locator('.ring')).to_be_visible()
        for _ in range(3):
            btn('Točno').click()
        expect(page.get_by_role('heading', name='Runda gotova')).to_be_visible(timeout=12000)
        btn('Nastavi').click()

        # Game over
        expect(page.get_by_role('heading', name='Igra je gotova!')).to_be_visible()
        expect(page.locator('.winner-name')).to_have_text('Lisice')
        assert 'utm_campaign%3Dgameover' in page.locator('a.store-btn').get_attribute('href')
        page.wait_for_timeout(1300)
        shot('07-game-over')
        page.wait_for_timeout(2000)
        page.evaluate('delete Navigator.prototype.share')  # force the clipboard fallback
        btn('Podijeli rezultat').click()
        expect(page.locator('.toast')).to_be_visible()
        text = page.evaluate('navigator.clipboard.readText()')
        assert text.startswith('🏆 Pobjednik partije Aliasa: Lisice!'), text
        assert '🦊 Lisice – 10' in text and '🐼 Pande – 3' in text and base in text, text
        page.wait_for_timeout(450)
        shot('07b-shared')
        print('share text:\n' + text)

        # Rematch keeps teams, resets scores; abandon from the turn intro
        btn('Nova igra (isti timovi)').click()
        expect(page.locator('.team-name')).to_have_text('Lisice')
        expect(page.locator('.score-value').first).to_have_text('0')
        btn('Odustani').click()
        expect(page.get_by_role('heading', name='Odustati od igre?')).to_be_visible()
        page.wait_for_timeout(450)
        shot('08-abandon-dialog')
        btn('Da, odustani').click()
        expect(btn('Nova igra')).to_be_visible()
        expect(btn('Nastavi igru')).to_have_count(0)

        # Resume after a reload mid-round rewinds to the turn intro
        btn('Nova igra').click()
        btn('Pokreni igru').click()
        btn('Kreni').click()
        expect(page.locator('.ring')).to_be_visible()
        page.reload()
        expect(btn('Nastavi igru')).to_be_visible()
        page.wait_for_timeout(700)
        shot('09-home-resume')
        btn('Nastavi igru').click()
        expect(page.locator('.team-name')).to_have_text('Tim 1')
        # Back button during a game asks before abandoning
        page.go_back()
        expect(page.get_by_role('heading', name='Odustati od igre?')).to_be_visible()
        btn('Ne').click()
        expect(page.locator('.team-name')).to_have_text('Tim 1')

        # English UI via the switcher, and English words
        btn('Odustani').click()
        btn('Da, odustani').click()
        page.get_by_role('button', name='English').click()
        expect(btn('New game')).to_be_visible()
        expect(page.locator('a.store-btn')).to_contain_text('Get the Android app')
        page.wait_for_timeout(700)
        shot('10-home-en')
        btn('New game').click()
        btn('Settings').click()
        page.locator('dialog.sheet').get_by_role('radio', name='English').check()
        page.locator('dialog.sheet').get_by_role('button', name='Save').click()
        btn('Start game').click()
        expect(page.locator('.team-name')).to_have_text('Team 1')
        btn('Go').click()
        expect(page.locator('.ring')).to_be_visible()
        en_word = page.locator('.word-card').last.inner_text()
        en_words = page.evaluate("fetch('words/en.json').then(r => r.json())")
        assert en_word in en_words or en_word in ['teta Marija', 'ljetovanje na Visu', 'fotosinteza'], en_word
        shot('10b-play-en')
        page.get_by_role('button', name='Skip', exact=True).click()
        expect(page.get_by_role('heading', name='Round over')).to_be_visible(timeout=12000)

        # Offline: the service worker serves everything, a new game still starts
        page.goto(base)
        page.evaluate('navigator.serviceWorker.ready.then(() => true)')
        page.reload()
        page.wait_for_function('navigator.serviceWorker.controller !== null')
        ctx.set_offline(True)
        page.goto(base + '?fast=1&lang=hr')
        expect(btn('Nova igra')).to_be_visible()
        btn('Nova igra').click()
        btn('Postavke').click()
        page.locator('dialog.sheet').get_by_role('radio', name='Slovenščina').check()
        page.locator('dialog.sheet').get_by_role('button', name='Spremi').click()
        btn('Pokreni igru').click()
        expect(page.locator('.team-name')).to_have_text('Tim 1')
        page.goto(base + 'pravila.html')
        expect(page.get_by_role('heading', name='Alias – pravila igre')).to_be_visible()
        ctx.set_offline(False)
        print('offline: OK')

        # Rules pages
        for url, title, name in [('pravila.html', 'Alias – pravila igre', '11-pravila'), ('en/rules.html', 'Alias – game rules', '12-rules-en')]:
            page.goto(base + url)
            expect(page.get_by_role('heading', level=1)).to_have_text(title)
            shot(name)
            shot(name + '-full', full=True)

        # Reduced motion: the game still works without animations
        rm = browser.new_context(viewport={'width': 390, 'height': 844}, reduced_motion='reduce', locale='en-US')
        rp = rm.new_page()
        rp.on('pageerror', lambda e: problems.append(f'pageerror (reduced motion): {e}'))
        rp.goto(base + '?fast=1')
        rp.get_by_role('button', name='New game').click()
        rp.get_by_role('button', name='Start game').click()
        rp.get_by_role('button', name='Go').click()
        rp.get_by_role('button', name='Correct', exact=True).click()
        expect(rp.locator('.word-card')).to_have_count(1)
        rm.close()


if __name__ == '__main__':
    main()
