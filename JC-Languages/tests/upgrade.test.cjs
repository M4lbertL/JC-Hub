/* Requires the original release in Git history, Playwright, and installed Chrome.
   Simulates the actual old app with stale unversioned HTTP/edge responses, then deploys
   the new files at the same origin. Never uses the user's browser profile. */
const fs=require('node:fs'),path=require('node:path'),http=require('node:http');
const {execFileSync}=require('node:child_process'),assert=require('node:assert/strict');
const {chromium}=require('playwright');
const root=path.resolve(__dirname,'..'),repo=path.resolve(root,'..');
const KEY='jc-languages-journey-v1',legacy=new Map();
for(const file of ['index.html','app.js','styles.css','sw.js','course.js','speech-course.js','speaking.js','manifest.webmanifest','icon.png','icon512.png']){
 legacy.set(file,execFileSync('git',['show','49ca409:JC-Languages/'+file],{cwd:repo,maxBuffer:2e6}));
}
let deployed=false,updateWorker=false;
const server=http.createServer((req,res)=>{
 const url=new URL(req.url,'http://localhost'),name=url.pathname.slice(1)||'index.html';
 // Model an edge still serving old unversioned assets until explicitly bypassed.
 const bypass=url.searchParams.has('v')||/no-cache|no-store/i.test(req.headers['cache-control']||'');
 const useNew=deployed&&(name==='sw.js'?updateWorker:bypass);
 const file=path.resolve(root,name);
 if(!file.startsWith(root+path.sep)){res.writeHead(403).end();return;}
 const body=useNew?(fs.existsSync(file)?fs.readFileSync(file):null):legacy.get(name);
 if(!body){res.writeHead(404).end();return;}
 res.writeHead(200,{'Content-Type':({'.html':'text/html','.js':'text/javascript','.css':'text/css','.png':'image/png','.webmanifest':'application/manifest+json'})[path.extname(name)]||'text/plain',
  'Cache-Control':name==='sw.js'?'no-cache':'public, max-age=31536000'});res.end(body);
});
(async()=>{
 await new Promise(r=>server.listen(0,'127.0.0.1',r));
 const url=`http://127.0.0.1:${server.address().port}/`;
 const browser=await chromium.launch({channel:process.env.BROWSER_CHANNEL||'chrome',headless:true});
 try {
  for(const recovery of ['worker-update','versioned-link']){
   deployed=false;updateWorker=false;
   const context=await browser.newContext(),page=await context.newPage(),errors=[];
   page.on('pageerror',e=>errors.push(e.message));
   await context.addInitScript(()=>{
    window.testVoices=[];
    Object.defineProperty(window,'speechSynthesis',{value:Object.assign(new EventTarget(),{getVoices:()=>window.testVoices,cancel(){}})});
   });
   await page.goto(url+'#settings');
   await page.evaluate(async()=>{await navigator.serviceWorker.ready;if(!navigator.serviceWorker.controller)await new Promise(r=>navigator.serviceWorker.addEventListener('controllerchange',r,{once:true}));});
   const save=await page.evaluate(()=>({schema:1,done:{'1-1':{time:1700000000000,score:83}},review:{[LESSONS[0].items[0].ko]:{due:1700000000000,interval:3,seen:4}},writing:{'가':7},speech:{'sp-1-1:0':{attempts:3,passed:true,lastMode:'self-check',score:null}},days:['2026-12-23'],xp:74,settings:{roman:false},last:'1-2'}));
   await page.evaluate(async({KEY,save})=>{
    localStorage.setItem(KEY,JSON.stringify(save));localStorage.setItem('unrelated-app-save','keep me');
    await (await caches.open('unrelated-app-cache')).put('unrelated-asset',new Response('keep me'));
   },{KEY,save});
   await page.reload();assert.equal(await page.locator('#theme-choice').count(),0);
   deployed=true;
   await page.reload();
   assert.equal(await page.locator('#theme-choice').count(),0,'reproduced stale interface after deployment and ordinary reload');
   assert.equal(await page.evaluate(key=>localStorage.getItem(key),KEY),JSON.stringify(save));
   updateWorker=true;
   if(recovery==='worker-update'){
    await page.evaluate(async()=>{
     const changed=new Promise(r=>navigator.serviceWorker.addEventListener('controllerchange',r,{once:true}));
     await (await navigator.serviceWorker.getRegistration()).update();await changed;
    });
    await page.reload();
   } else {
    // A unique document URL bypasses the old shell without clearing site data.
    await page.goto(url+'?v=0.2.2#settings');
   }
   await page.locator('#theme-choice').waitFor();
   assert.equal(await page.inputValue('#theme-choice'),'dark');
   assert.deepEqual(await page.evaluate(()=>state),save);
   assert.equal(await page.evaluate(key=>localStorage.getItem(key),KEY),JSON.stringify(save),'saved progress bytes unchanged');
   await page.locator('.version').getByText('Journey Studio · v0.2.2').waitFor();
   assert.equal(await page.locator('a[href="ms-settings:speech"]').count(),1);
   assert.ok((await page.locator('#voice-status').textContent()).includes('not available'));
   await page.click('[data-speak="안녕하세요"]');
   assert.ok(await page.locator('#voice-setup').isVisible(),'missing audio leads directly to installation help');
   await page.evaluate(()=>{window.testVoices=[{name:'Korean test voice',lang:'ko-KR'}];speechSynthesis.dispatchEvent(new Event('voiceschanged'))});
   assert.equal(await page.locator('#voice-status').textContent(),'Ready: Korean test voice');
   await page.evaluate(()=>{window.testVoices=[]});await page.click('[data-voice-action="refresh"]');
   assert.ok((await page.locator('#voice-status').textContent()).includes('not available'));
   assert.equal(await page.evaluate(key=>localStorage.getItem(key),KEY),JSON.stringify(save));
   await page.evaluate(async()=>{await navigator.serviceWorker.ready;if(!navigator.serviceWorker.controller)await new Promise(r=>navigator.serviceWorker.addEventListener('controllerchange',r,{once:true}));});
   await page.reload();await page.locator('#theme-choice').waitFor();
   await context.setOffline(true);await page.reload();await page.locator('#theme-choice').waitFor();
   assert.deepEqual(await page.evaluate(()=>state),save,'offline upgrade retains progress');
   assert.equal(await page.evaluate(()=>localStorage.getItem('unrelated-app-save')),'keep me');
   assert.equal(await page.evaluate(async()=>await (await (await caches.open('unrelated-app-cache')).match('unrelated-asset')).text()),'keep me');
   assert.deepEqual(errors,[]);
   await context.close();
   console.log('PASS: original v0.2.0 stale HTTP/worker cache reproduced; '+recovery+' restores v0.2.2 theme and voice setup; progress bytes and unrelated data retained; offline reload; absent/ready/changed voice detection and setup shortcut.');
  }
 } finally {await browser.close();server.close();}
})().catch(e=>{console.error(e);server.close();process.exitCode=1});
