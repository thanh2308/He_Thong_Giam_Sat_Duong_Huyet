import { mkdir, writeFile } from 'node:fs/promises';
import { performance } from 'node:perf_hooks';
const base = process.env.API_URL || 'http://127.0.0.1:8089/api/v1';
const count = Number(process.env.LOAD_REQUESTS || 100), concurrency = Number(process.env.LOAD_CONCURRENCY || 5);
if (!Number.isInteger(count) || count < 1 || count > 1000 || !Number.isInteger(concurrency) || concurrency < 1 || concurrency > 20) throw new Error('Use 1–1000 requests and 1–20 workers');
if (!['localhost','127.0.0.1'].includes(new URL(base).hostname)) throw new Error('Load tests are restricted to local demo hosts');
const login=await fetch(base+'/auth/login',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({email:'patient.a@glucocare.vn',password:process.env.DEMO_PASSWORD||'Demo@123456'})});
if(!login.ok)throw new Error('Demo login failed');
const {token}=await login.json(), samples=[];let cursor=0,errors=0;const start=performance.now();
try {
  await Promise.all(Array.from({length:concurrency},async()=>{
    while(cursor++<count){const at=performance.now();try{const r=await fetch(base+'/patients/patient-a/readings/summary',{headers:{Authorization:`Bearer ${token}`},signal:AbortSignal.timeout(15000)});await r.text();if(!r.ok)errors++;}catch{errors++}samples.push(performance.now()-at);}
  }));
} finally { await fetch(base+'/auth/logout',{method:'POST',headers:{Authorization:`Bearer ${token}`}}); }
samples.sort((a,b)=>a-b);const elapsed=(performance.now()-start)/1000;
const report={at:new Date().toISOString(),endpoint:'/patients/patient-a/readings/summary',requests:count,concurrency,errors,error_rate:errors/count,p50_ms:samples[Math.ceil(samples.length*.5)-1],p95_ms:samples[Math.ceil(samples.length*.95)-1],throughput_per_second:count/elapsed,scope:'Local demo read-only summary; not clinical or production capacity certification'};
await mkdir('.cache/release',{recursive:true});await writeFile('.cache/release/load-test.json',JSON.stringify(report,null,2));console.log(JSON.stringify(report,null,2));if(errors)process.exitCode=1;
