const VERSION='0.2.2',CACHE='jc-languages-'+VERSION;
const APP=['./','./index.html',...['styles.css','course.js','app.js','theme.js','voice-setup.js','updates.js','speech-course.js','speaking.js'].map(file=>'./'+file+'?v='+VERSION),'./manifest.webmanifest','./icon.png','./icon512.png'];
// Bypass the HTTP cache as well as the previous service-worker cache on install.
self.addEventListener('install',event=>event.waitUntil(caches.open(CACHE).then(c=>c.addAll(APP.map(url=>new Request(url,{cache:'reload'})))).then(()=>self.skipWaiting())));
self.addEventListener('activate',event=>event.waitUntil(caches.keys().then(keys=>Promise.all(keys.filter(k=>k.startsWith('jc-languages-')&&k!==CACHE).map(k=>caches.delete(k)))).then(()=>self.clients.claim())));
self.addEventListener('fetch',event=>{
  const request=event.request,url=new URL(request.url);
  if(request.method!=='GET'||!url.href.startsWith(self.registration.scope))return;
  event.respondWith((async()=>{
    const cache=await caches.open(CACHE);
    try {
      const response=await fetch(new Request(request,{cache:'no-store'}));
      if(response.ok)event.waitUntil(cache.put(request,response.clone()));
      return response;
    } catch {
      return await cache.match(request)|| (request.mode==='navigate'?await cache.match('./index.html'):null)||Response.error();
    }
  })());
});
