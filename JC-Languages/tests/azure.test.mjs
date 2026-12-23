import assert from 'node:assert/strict';
import worker from '../integrations/azure-assessment-worker.mjs';
const env={ALLOWED_ORIGIN:'https://example.test',ACCESS_TOKEN:'test-token',AZURE_SPEECH_RESOURCE:'test-resource',AZURE_SPEECH_KEY:'test-key'};
function wav(){const a=new ArrayBuffer(364),v=new DataView(a);for(const [o,s] of [[0,'RIFF'],[8,'WAVE'],[12,'fmt '],[36,'data']])for(let i=0;i<s.length;i++)v.setUint8(o+i,s.charCodeAt(i));v.setUint32(4,356,true);v.setUint32(16,16,true);v.setUint16(20,1,true);v.setUint16(22,1,true);v.setUint32(24,16000,true);v.setUint16(34,16,true);v.setUint32(40,320,true);return a}
const req=(overrides={})=>new Request('https://worker.example/assess',{method:'POST',headers:{Origin:env.ALLOWED_ORIGIN,Authorization:'Bearer '+env.ACCESS_TOKEN,'Content-Type':'audio/wav','X-Reference-Text':encodeURIComponent('안녕하세요'),...overrides},body:wav()});
assert.equal((await worker.fetch(req({Authorization:'Bearer wrong'}),env)).status,401);
assert.equal((await worker.fetch(req({Origin:'https://wrong.test'}),env)).status,403);
assert.equal((await worker.fetch(req(),{...env,AZURE_SPEECH_KEY:''})).status,503);
const old=globalThis.fetch;globalThis.fetch=async(url,opts)=>{assert.match(url,/language=ko-KR/);assert.equal(opts.headers['Ocp-Apim-Subscription-Key'],'test-key');const params=JSON.parse(new TextDecoder().decode(Uint8Array.from(atob(opts.headers['Pronunciation-Assessment']),c=>c.charCodeAt(0))));assert.equal(params.ReferenceText,'안녕하세요');assert.equal(params.Granularity,'Word');return new Response(JSON.stringify({RecognitionStatus:'Success',NBest:[{Display:'안녕하세요.',PronScore:91,AccuracyScore:93,FluencyScore:88,CompletenessScore:100,Words:[{Word:'안녕하세요',AccuracyScore:93,ErrorType:'None'}]}]}))};
try{const r=await worker.fetch(req(),env);assert.equal(r.status,200);const j=await r.json();assert.equal(j.scores.overall,91);assert.equal(j.words[0].accuracy,93)}finally{globalThis.fetch=old}
console.log('PASS: endpoint requires allowed origin and bearer; rejects missing Azure configuration; correct Korean request; mock provider grades mapped without fabrication.');
