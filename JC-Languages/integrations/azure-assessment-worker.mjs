// Example standalone Cloudflare Worker. Configure via secrets, never commit keys.
// Required: AZURE_SPEECH_RESOURCE (Azure resource hostname prefix), AZURE_SPEECH_KEY,
// ACCESS_TOKEN (random private endpoint bearer), ALLOWED_ORIGIN (your published website origin).
// Deploy separately; the existing Journey Studio website remains static.
const json=(body,status,headers)=>new Response(JSON.stringify(body),{status,headers:{...headers,'Content-Type':'application/json','Cache-Control':'no-store'}});
const b64=s=>btoa(String.fromCharCode(...new TextEncoder().encode(s)));
const safeScore=v=>typeof v==='number'&&Number.isFinite(v)&&v>=0&&v<=100?v:null;
export default {async fetch(request,env){
 const origin=request.headers.get('Origin'),url=new URL(request.url);
 const cors={'Access-Control-Allow-Origin':env.ALLOWED_ORIGIN||'https://invalid.example','Access-Control-Allow-Methods':'POST, OPTIONS','Access-Control-Allow-Headers':'Authorization, Content-Type, X-Reference-Text','Vary':'Origin'};
 const fail=(error,status)=>json({ok:false,error},status,cors);
 if(!env.ALLOWED_ORIGIN||origin!==env.ALLOWED_ORIGIN)return fail('Origin is not allowed.',403);
 if(url.pathname!=='/assess')return fail('Not found.',404);
 if(request.method==='OPTIONS')return new Response(null,{status:204,headers:cors});
 if(request.method!=='POST')return fail('POST required.',405);
 if(!env.ACCESS_TOKEN||!env.AZURE_SPEECH_KEY||!env.AZURE_SPEECH_RESOURCE)return fail('Assessment service not configured.',503);
 if(request.headers.get('Authorization')!=='Bearer '+env.ACCESS_TOKEN)return fail('Invalid access token.',401);
 if(!/^[a-z0-9-]{3,64}$/i.test(env.AZURE_SPEECH_RESOURCE))return fail('Invalid resource configuration.',503);
 if(!/^audio\/wav\b/i.test(request.headers.get('Content-Type')||''))return fail('Expected PCM WAV audio.',415);
 let reference;try{reference=decodeURIComponent(request.headers.get('X-Reference-Text')||'')}catch{return fail('Invalid reference text.',400)}
 if(!reference.trim()||reference.length>300||!/\p{Script=Hangul}/u.test(reference))return fail('Invalid Korean reference text.',400);
 const limit=960044;let body;
 if(Number(request.headers.get('Content-Length'))>limit)return fail('Recording too large.',413);
 try{const reader=request.body?.getReader();if(!reader)return fail('Missing audio.',400);let chunks=[],total=0;while(true){const r=await reader.read();if(r.done)break;total+=r.value.byteLength;if(total>limit){await reader.cancel();return fail('Recording exceeds 30 seconds.',413)}chunks.push(r.value)}body=new Uint8Array(total);let off=0;for(const chunk of chunks){body.set(chunk,off);off+=chunk.byteLength}}catch{return fail('Could not read recording.',400)}
 if(body.byteLength<364||String.fromCharCode(...body.slice(0,4))!=='RIFF'||String.fromCharCode(...body.slice(8,12))!=='WAVE')return fail('Invalid WAV recording.',400);
 const v=new DataView(body.buffer);if(v.getUint16(20,true)!==1||v.getUint16(22,true)!==1||v.getUint32(24,true)!==16000||v.getUint16(34,true)!==16)return fail('Use 16 kHz mono 16-bit PCM.',400);
 const params={ReferenceText:reference,GradingSystem:'HundredMark',Granularity:'Word',Dimension:'Comprehensive',EnableMiscue:true};
 const endpoint='https://'+env.AZURE_SPEECH_RESOURCE+'.cognitiveservices.azure.com/stt/speech/recognition/conversation/cognitiveservices/v1?language=ko-KR&format=detailed';
 try{
 const upstream=await fetch(endpoint,{method:'POST',headers:{'Ocp-Apim-Subscription-Key':env.AZURE_SPEECH_KEY,'Content-Type':'audio/wav; codecs=audio/pcm; samplerate=16000','Accept':'application/json','Pronunciation-Assessment':b64(JSON.stringify(params))},body,signal:AbortSignal.timeout(30000)});
 if(!upstream.ok)return fail('Azure rejected the assessment request ('+upstream.status+').',502);
 const result=await upstream.json(),best=result.NBest?.[0];
 if(result.RecognitionStatus!=='Success'||!best)return fail('No recognizable speech was returned. Try again.',422);
 const a=best.PronunciationAssessment||best,scores={overall:safeScore(a.PronScore),accuracy:safeScore(a.AccuracyScore),fluency:safeScore(a.FluencyScore),completeness:safeScore(a.CompletenessScore)};
 if(scores.overall===null)return fail('Azure did not return pronunciation scores.',422);
 const words=(best.Words||[]).map(w=>({word:String(w.Word||''),accuracy:safeScore((w.PronunciationAssessment||w).AccuracyScore),error:String((w.PronunciationAssessment||w).ErrorType||'None')}));
 return json({ok:true,transcript:best.Display||best.Lexical||result.DisplayText||'',scores,words},200,cors)
 }catch{return fail('Azure assessment service unreachable.',502)}
}};
