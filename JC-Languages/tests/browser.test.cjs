/* Real Chrome integration tests. Install playwright and @axe-core/playwright first.
   Run: node tests/browser.test.cjs (uses installed Chrome; never opens a user profile). */
const fs=require('node:fs'),path=require('node:path'),http=require('node:http');
const assert=require('node:assert/strict');
const {chromium}=require('playwright');
const {default:AxeBuilder}=require('@axe-core/playwright');
const root=path.resolve(__dirname,'..');
const output=process.env.TEST_OUTPUT_DIR;
const KEY='jc-languages-journey-v1',THEME='jc-languages-theme-v1';
const server=http.createServer((req,res)=>{
  const relative=decodeURIComponent(new URL(req.url,'http://localhost').pathname).replace(/^\//,'')||'index.html';
  const file=path.resolve(root,relative);
  if(!file.startsWith(root+path.sep)){res.writeHead(403).end();return;}
  fs.readFile(file,(err,body)=>{if(err){res.writeHead(404).end();return;}
    res.setHeader('Content-Type',({'.html':'text/html','.js':'text/javascript','.css':'text/css','.png':'image/png','.webmanifest':'application/manifest+json'})[path.extname(file)]||'text/plain');res.end(body);});
});
(async()=>{
  await new Promise(r=>server.listen(0,'127.0.0.1',r));
  const url=`http://127.0.0.1:${server.address().port}/`;
  const browser=await chromium.launch({channel:process.env.BROWSER_CHANNEL||'chrome',headless:true});
  const context=await browser.newContext({viewport:{width:1440,height:1000},colorScheme:'light'});
  const page=await context.newPage(),errors=[];
  page.on('pageerror',e=>errors.push(e.message));
  const saved=()=>page.evaluate(key=>localStorage.getItem(key),KEY);
  const theme=()=>page.locator('html').getAttribute('data-theme');
  const go=async name=>{await page.evaluate(name=>route(name),name);};
  let audits=0;
  async function audit(label){
    const result=await new AxeBuilder({page}).withTags(['wcag2a','wcag2aa','wcag21aa']).analyze();
    assert.deepEqual(result.violations.map(v=>({id:v.id,description:v.description,nodes:v.nodes.map(n=>n.target)})),[],label);
    audits++;
  }
  try {
    await page.goto(url);
    assert.equal(await theme(),'dark','dark default even on a light device');
    assert.equal(await saved(),null,'startup never creates or overwrites progress');
    // Seed a representative original schema-1 backup, without a theme field.
    const legacy=await page.evaluate(()=>({schema:1,done:{'1-1':{time:1700000000000,score:83}},review:{[LESSONS[0].items[0].ko]:{due:1700000000000,interval:3,seen:4}},writing:{'가':7},speech:{'sp-1-1:0':{attempts:3,passed:true,lastMode:'self-check',score:null}},days:['2026-12-23'],xp:74,settings:{roman:false},last:'1-2'}));
    await page.evaluate(({KEY,legacy})=>localStorage.setItem(KEY,JSON.stringify(legacy)),{KEY,legacy});
    await page.reload();
    const legacyRaw=await saved();
    assert.deepEqual(await page.evaluate(()=>state),legacy,'legacy learning data restored');
    await go('settings');
    for(const choice of ['light','dark','system']){
      await page.selectOption('#theme-choice',choice);
      assert.equal(await saved(),legacyRaw,'appearance never rewrites journey save');
      await page.reload();
      assert.equal(await page.inputValue('#theme-choice'),choice);
      assert.equal(await theme(),choice==='dark'?'dark':'light');
    }
    await page.emulateMedia({colorScheme:'dark'});await page.waitForFunction(()=>document.documentElement.dataset.theme==='dark');
    await page.emulateMedia({colorScheme:'light'});await page.waitForFunction(()=>document.documentElement.dataset.theme==='light');
    await page.selectOption('#theme-choice','dark');
    await page.emulateMedia({colorScheme:'dark'});
    await page.selectOption('#theme-choice','light');assert.equal(await theme(),'light','explicit preference overrides device');
    for(const choice of ['dark','light']){
      await go('settings');await page.selectOption('#theme-choice',choice);
      for(const route of ['home','learn','practice','speaking','review','dictionary','progress','settings']){
        await go(route);await audit(`${choice} ${route}`);
      }
      await page.evaluate(()=>startLesson('1-2'));await audit(`${choice} lesson study`);
      await page.click('[data-action="quiz-start"]');
      await audit(`${choice} quiz`);
      await page.click('[data-answer="0"]');await audit(`${choice} answer feedback`);
      await page.evaluate(()=>{current=session=null;openSpeechLesson('sp-1-1')});await audit(`${choice} speech prompt`);
      await page.evaluate(()=>{speechResult={type:'recognition',transcript:'가나',comparison:compareSpeech('가다','가나')};renderSpeaking()});await audit(`${choice} transcript feedback`);
      await page.evaluate(()=>{speechResult={type:'azure',scores:{overall:80,accuracy:83,fluency:78,completeness:90},transcript:'가',words:[{word:'가',accuracy:83,error:'None'},{word:'나',accuracy:30,error:'Omission'}]};renderSpeaking()});await audit(`${choice} mocked Azure feedback`);
      await page.evaluate(()=>configureSpeech());await audit(`${choice} speech settings`);
    }
    // Complete a lesson through the same click handlers used by learners.
    await page.evaluate(()=>startLesson('1-2'));await page.click('[data-action="quiz-start"]');
    while(await page.locator('[data-answer]').count()){
      const correct=await page.evaluate(()=>session.questions[session.i].options.indexOf(session.questions[session.i].item.en));
      await page.click(`[data-answer="${correct}"]`);await page.click('[data-action="quiz-next"]');
    }
    assert.ok(await page.getByRole('heading',{name:'Lesson complete!'}).count());
    // Rate a review, draw actual pointer strokes and record a writing repetition.
    await go('review');await page.click('[data-action="review-due"]');
    await page.click('[data-action="reveal"]');await page.click('[data-rate="good"]');
    await go('practice');const box=await page.locator('canvas').boundingBox();
    await page.mouse.move(box.x+60,box.y+70);await page.mouse.down();
    await page.mouse.move(box.x+160,box.y+80,{steps:8});await page.mouse.up();
    await page.click('[data-action="record-writing"]');
    await page.evaluate(()=>{openSpeechLesson('sp-1-1');speechIndex=1;rememberSpeech(true,'self-check',null)});
    const before=await page.evaluate(()=>state),beforeRaw=await saved();
    assert.equal(before.done['1-1'].score,83);assert.equal(before.writing['가'],8);
    assert.ok(before.done['1-2']);assert.equal(before.xp,102);
    assert.equal(before.speech['sp-1-1:0'].attempts,3);assert.equal(before.speech['sp-1-1:1'].passed,true);
    await page.reload();
    assert.deepEqual(await page.evaluate(()=>state),before,'all learning progress restored by a real reload');
    assert.equal(await saved(),beforeRaw,'reload leaves saved bytes intact');
    const another=await context.newPage();await another.goto(url);
    assert.deepEqual(await another.evaluate(()=>state),before,'same progress in a new tab');
    await another.evaluate(()=>window.JCTheme.set('dark'));
    await page.waitForFunction(()=>document.documentElement.dataset.theme==='dark');
    assert.equal(await saved(),beforeRaw,'cross-tab theme sync preserves progress');await another.close();
    await go('settings');await page.selectOption('#theme-choice','dark');
    const downloadPromise=page.waitForEvent('download');await page.click('[data-action="export"]');
    const download=await downloadPromise;const exportText=fs.readFileSync(await download.path(),'utf8');
    assert.deepEqual(JSON.parse(exportText),before,'export retains all learning data');
    page.once('dialog',d=>d.accept());
    await page.locator('#restore').setInputFiles({name:'legacy.json',mimeType:'application/json',buffer:Buffer.from(JSON.stringify(legacy))});
    await page.getByText('Progress restored.',{exact:true}).waitFor();
    assert.deepEqual(await page.evaluate(()=>state),legacy);assert.equal(await theme(),'dark','import keeps appearance');
    await page.reload();assert.deepEqual(await page.evaluate(()=>state),legacy);
    if(output){fs.mkdirSync(output,{recursive:true});await go('home');await page.screenshot({path:path.join(output,'dark-home.png'),fullPage:true,animations:'disabled'});await go('settings');await page.screenshot({path:path.join(output,'dark-settings.png'),fullPage:true,animations:'disabled'});}
    await page.setViewportSize({width:390,height:844});
    for(const route of ['home','learn','practice','speaking','review','dictionary','progress','settings']){
      await go(route);
      assert.ok(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth),`mobile overflow: ${route}`);
      await audit(`dark mobile ${route}`);
    }
    await page.keyboard.press('Tab');
    assert.ok(await page.evaluate(()=>getComputedStyle(document.activeElement).outlineStyle!=='none'),'keyboard focus visible');
    if(output)await page.screenshot({path:path.join(output,'dark-settings-mobile.png'),fullPage:true,animations:'disabled'});
    // Offline shell includes theme.js. Wait for control so this is a real cache test.
    await page.evaluate(async()=>{await navigator.serviceWorker.ready;if(!navigator.serviceWorker.controller)await new Promise(r=>navigator.serviceWorker.addEventListener('controllerchange',r,{once:true}));});
    await context.setOffline(true);await page.reload();
    assert.equal(await theme(),'dark');assert.deepEqual(await page.evaluate(()=>state),legacy);
    await context.setOffline(false);
    const blocked=await browser.newContext();
    await blocked.addInitScript(()=>{Storage.prototype.getItem=function(){throw new Error('blocked')};Storage.prototype.setItem=function(){throw new Error('blocked')};});
    const bp=await blocked.newPage();await bp.goto(url+'#settings');await bp.selectOption('#theme-choice','light');
    assert.equal(await bp.locator('html').getAttribute('data-theme'),'light');
    assert.ok((await bp.locator('#toast').textContent()).includes('could not be saved'));await blocked.close();
    assert.deepEqual(errors,[],'no browser exceptions');
    console.log(`PASS: ${audits} WCAG A/AA screen audits; theme choices/reloads/system changes; legacy byte preservation; quiz/review/writing/speaking persistence across reload and new tab; export/import; mobile layouts/focus; offline cache; blocked storage.`);
  } finally {await browser.close();server.close();}
})().catch(err=>{console.error(err);server.close();process.exitCode=1;});
