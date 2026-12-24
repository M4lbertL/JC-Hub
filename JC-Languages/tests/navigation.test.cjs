// Reproduce a cached original HTML shell loading updated unversioned app.js.
const fs=require('node:fs'),path=require('node:path'),http=require('node:http');
const {execFileSync}=require('node:child_process'),assert=require('node:assert/strict');
const {chromium}=require('playwright');
const root=path.resolve(__dirname,'..');
const oldIndex=execFileSync('git',['show','49ca409:JC-Languages/index.html'],{cwd:path.resolve(root,'..')});
const server=http.createServer((req,res)=>{
 const name=new URL(req.url,'http://localhost').pathname.slice(1)||'index.html';
 const file=path.resolve(root,name);
 if(!file.startsWith(root+path.sep)){res.writeHead(403).end();return;}
 const body=name==='index.html'?oldIndex:fs.existsSync(file)?fs.readFileSync(file):null;
 if(!body){res.writeHead(404).end();return;}
 res.writeHead(200,{'Content-Type':({'.html':'text/html','.js':'text/javascript','.css':'text/css','.png':'image/png','.webmanifest':'application/manifest+json'})[path.extname(name)]||'text/plain','Cache-Control':'no-store'});res.end(body);
});
(async()=>{
 await new Promise(r=>server.listen(0,'127.0.0.1',r));
 const browser=await chromium.launch({channel:process.env.BROWSER_CHANNEL||'chrome',headless:true});
 try {
  const context=await browser.newContext({serviceWorkers:'block'}),page=await context.newPage(),errors=[];
  page.on('pageerror',e=>errors.push(e.message));
  const url=`http://127.0.0.1:${server.address().port}/`;
  await page.goto(url);
  assert.ok(await page.getByRole('heading',{name:'My Language Journey'}).isVisible());
  // Use the real sidebar click, not a direct call to route().
  await page.locator('#sidebar button[data-page="settings"]').click();
  assert.equal(await page.locator('#theme-choice').count(),1,'Settings must replace Home even when helper scripts are missing from cached HTML; errors: '+errors.join('; '));
  const raw=await page.evaluate(()=>{state.xp=37;state.writing['가']=3;persist();return localStorage.getItem(KEY)});
  for(let i=0;i<3;i++){
   await page.locator('#nav [data-page="home"]').click();
   await page.locator('.avatar').click();
   assert.ok(await page.getByRole('heading',{name:'Settings',exact:true}).isVisible());
   assert.equal(await page.inputValue('#theme-choice'),'dark');
   assert.equal(await page.locator('a[href="ms-settings:speech"]').count(),1);
  }
  await page.selectOption('#theme-choice','light');
  await page.reload();await page.locator('#theme-choice').waitFor();
  assert.equal(await page.inputValue('#theme-choice'),'light');
  assert.equal(await page.evaluate(()=>localStorage.getItem(KEY)),raw);
  await page.locator('#nav [data-page="home"]').click();
  await page.goBack();await page.locator('#theme-choice').waitFor();
  await page.goForward();assert.ok(await page.getByRole('heading',{name:'My Language Journey'}).isVisible());
  await page.goto(url+'#settings');await page.locator('#theme-choice').waitFor();
  assert.equal(await page.evaluate(()=>localStorage.getItem(KEY)),raw);
  assert.deepEqual(errors,[]);
  console.log('PASS: cached original HTML + current app; sidebar/avatar Settings clicks; repeated navigation; direct hash; reload; back/forward; theme persistence; exact saved-progress preservation.');
 }finally{await browser.close();server.close();}
})().catch(e=>{console.error(e);server.close();process.exitCode=1});
