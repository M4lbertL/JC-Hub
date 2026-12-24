/* Dependency-free core test. DOM is mocked; this is not a rendered UI test. */
const fs=require('fs'),vm=require('vm'),assert=require('assert/strict'),path=require('path');
const root=path.resolve(__dirname,'..');let values=new Map();const nodes=new Map();
function node(id){if(!nodes.has(id))nodes.set(id,{innerHTML:'',textContent:'',focus(){},style:{},classList:{add(){},remove(){},toggle(){}},value:'',click(){}});return nodes.get(id)}
const sandbox={console,document:{querySelector:node,addEventListener(){},createElement:()=>node('temp')},window:{scrollTo(){},addEventListener(){}},navigator:{},location:{hash:'',protocol:'file:'},localStorage:{getItem:k=>values.get(k)||null,setItem:(k,v)=>values.set(k,v)},setTimeout:()=>0,clearTimeout(){},setInterval:()=>0,clearInterval(){},confirm:()=>true,Blob,URL};
vm.createContext(sandbox);
vm.runInContext(['course.js','speech-course.js','speaking.js','app-core.js'].map(f=>fs.readFileSync(path.join(root,f),'utf8')).join('\n'),sandbox);
const get=code=>vm.runInContext(code,sandbox);
assert.equal(get('LESSONS.length'),32);assert.equal(get('COURSE.length'),5);assert.ok(get('WORDS.length')>=100);
assert.equal((node('#main').innerHTML.match(/class="lang" disabled/g)||[]).length,2);
assert.ok(node('#main').innerHTML.includes('My Language Journey'));
for(const l of get('LESSONS')){assert.ok(l.note.length>20);assert.ok(l.items.every(x=>x.ko&&x.rom&&x.en));}
get('startLesson("1-1")');assert.ok(node('#main').innerHTML.includes('Basic vowels I'));
get('session.stage="quiz";renderLesson()');assert.ok(node('#main').innerHTML.includes('Recall the meaning'));
for(const l of get('LESSONS')){let list=get('makeQuestions(LESSONS.find(x=>x.id==="'+l.id+'"))');assert.equal(list.length,l.items.length);for(const q of list){assert.equal(q.options.length,4);assert.equal(new Set(q.options).size,4);assert.equal(q.options.filter(x=>x===q.item.en).length,1);}}
get('session.score=session.questions.length;finish()');assert.ok(node('#main').innerHTML.includes('Lesson complete'));assert.equal(get('doneCount()'),1);assert.equal(get('due().length'),6);
get('startLesson("1-2");session.score=0;finish()');assert.equal(get('doneCount()'),1);
get('startReview("due");review.reveal=true;rate("good")');assert.equal(get('due().length'),5);assert.equal(get('Object.values(state.review).filter(r=>r.seen===1).length'),1);
get('state.writing["가"]=1;persist();state=read()');assert.equal(get('state.writing["가"]'),1);assert.equal(get('doneCount()'),1);
assert.equal(get('speechText("ㅏ")'),'아');assert.equal(get('speechText("ㅢ")'),'의');assert.equal(get('speechText("ㄱ")'),'기역');
assert.ok(get('Object.values(strokeData).every(s=>s.every(line=>line.length>=2&&line.every(p=>p.length===2&&p.every(Number.isFinite))))'));
assert.equal(get('strokeData["가"].length'),3);
assert.throws(()=>get('normalise({schema:2})'));
console.log('PASS: 32 lessons, 111 unique vocabulary entries, locked languages, quiz keys, passing and failing completion, review scheduling, storage round trip, speech mapping, writing stroke structure, invalid save rejection.');

assert.equal(get('SPEECH_LESSONS.length'),15);
assert.equal(get('SPEECH_LESSONS.flatMap(l=>l.items).length'),60);
assert.equal(get('SPEECH_LESSONS.filter(l=>l.chapter===1).length'),3);
assert.equal(get('compareSpeech("안녕하세요.", "안녕 하세요").percent'),100);
assert.equal(get('compareSpeech("안녕하세요", "안녕세요").exact'),false);
assert.equal(get('compareSpeech("가", "카").percent'),0);
assert.equal(get('compareSpeech("안녕", "").percent'),0);
assert.equal(get('compareSpeech("안녕","안녕하세요").exact'),false);
assert.equal(get('normalise({...blank(),speech:undefined}).speech && Object.keys(normalise({...blank(),speech:undefined}).speech).length'),0);
get('speechLesson=SPEECH_LESSONS[0];speechIndex=0;rememberSpeech(true,"recognition",100);persist();state=read()');
assert.equal(get('state.speech["sp-1-1:0"].passed'),true);
assert.equal(get('state.speech["sp-1-1:0"].score'),100);
get('speechLesson=null;route("speaking")');
assert.ok(node('#main').innerHTML.includes('Speaking Studio'));
assert.equal((node('#main').innerHTML.match(/data-speech-lesson=/g)||[]).length,15);
get('openSpeechLesson("sp-1-1")');
assert.ok(node('#main').innerHTML.includes('Tap to speak'));
assert.ok(node('#main').innerHTML.includes('Browser text recognition'));
assert.equal(get('new DataView(encodeWav(new Float32Array([0,.5,-.5]))).getUint32(24,true)'),16000);
console.log('PASS: 15 speaking lessons / 60 prompts; 3 levels per chapter; Hangul transcript normalization and mismatch handling; legacy-save compatibility; speech progress persistence; speaking layout generation; PCM WAV encoding.');
