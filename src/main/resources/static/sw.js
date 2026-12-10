// DaktariAssist service worker: makes the app installable and keeps the page shell available offline.
// Network first for everything, so a new deployment is picked up at once; API calls are never cached.
const CACHE = 'daktari-shell-v3';
const SHELL = ['/', '/index.html', '/css/app.css', '/js/app.js', '/img/favicon.svg', '/privacy.html', '/manifest.json'];

self.addEventListener('install', event => {
    event.waitUntil(caches.open(CACHE).then(cache => cache.addAll(SHELL)).then(() => self.skipWaiting()));
});

self.addEventListener('activate', event => {
    event.waitUntil(caches.keys()
        .then(keys => Promise.all(keys.filter(k => k !== CACHE).map(k => caches.delete(k))))
        .then(() => self.clients.claim()));
});

self.addEventListener('fetch', event => {
    const url = new URL(event.request.url);
    if (event.request.method !== 'GET' || url.origin !== self.location.origin
        || url.pathname.startsWith('/api/') || url.pathname.startsWith('/actuator/')) {
        return;
    }
    event.respondWith(
        fetch(event.request)
            .then(response => {
                if (response.ok && SHELL.includes(url.pathname)) {
                    const copy = response.clone();
                    caches.open(CACHE).then(cache => cache.put(event.request, copy));
                }
                return response;
            })
            .catch(() => caches.match(event.request).then(hit => hit || caches.match('/')))
    );
});
