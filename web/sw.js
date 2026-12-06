// Offline support: every file of the site is precached on install (list and VERSION are written by
// build.py), served cache-first, and a new VERSION replaces the old cache on activation.
const VERSION = 'ebde88d94da3';
const CACHE = `alias-${VERSION}`;

// BEGIN PRECACHE
const PRECACHE = [
  './',
  'css/app.css',
  'css/page.css',
  'en/rules.html',
  'fonts/fredoka.woff2',
  'icons/apple-touch-icon.png',
  'icons/favicon-32.png',
  'icons/favicon.svg',
  'icons/icon-192.png',
  'icons/icon-512.png',
  'icons/icon-maskable-512.png',
  'index.html',
  'js/app.js',
  'js/confetti.js',
  'js/dom.js',
  'js/engine.js',
  'js/i18n.js',
  'js/platform.js',
  'js/storage.js',
  'manifest.webmanifest',
  'pravila.html',
  'words/en.json',
  'words/hr.json',
  'words/index.json',
  'words/sl.json',
  'words/sr.json',
];
// END PRECACHE

self.addEventListener('install', (event) => {
  event.waitUntil(
    caches
      .open(CACHE)
      .then((cache) => cache.addAll(PRECACHE.map((url) => new Request(url, { cache: 'reload' }))))
      .then(() => self.skipWaiting()),
  );
});

self.addEventListener('activate', (event) => {
  event.waitUntil(
    caches
      .keys()
      .then((keys) => Promise.all(keys.filter((k) => k.startsWith('alias-') && k !== CACHE).map((k) => caches.delete(k))))
      .then(() => self.clients.claim()),
  );
});

self.addEventListener('fetch', (event) => {
  const request = event.request;
  if (request.method !== 'GET') return;
  const url = new URL(request.url);
  if (url.origin !== self.location.origin) return;
  event.respondWith(
    (async () => {
      const cache = await caches.open(CACHE);
      // ?fast=1, ?lang=en and the like are app parameters, not different files.
      const hit = await cache.match(request, { ignoreSearch: true });
      if (hit) return hit;
      try {
        const response = await fetch(request);
        if (response.ok && response.type === 'basic') cache.put(request, response.clone());
        return response;
      } catch (error) {
        if (request.mode === 'navigate') {
          const shell = await cache.match('./');
          if (shell) return shell;
        }
        throw error;
      }
    })(),
  );
});
