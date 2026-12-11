import { mkdir, writeFile } from 'node:fs/promises';
const base=process.env.HEALTH_URL||'http://127.0.0.1:8089';
const result={at:new Date().toISOString(),checks:[]};
for(const group of ['liveness','readiness']){
  try{const response=await fetch(`${base}/actuator/health/${group}`,{signal:AbortSignal.timeout(5000)});const body=await response.json();result.checks.push({group,status:body.status,http_status:response.status});}
  catch{result.checks.push({group,status:'UNREACHABLE'});}
}
await mkdir('.cache/release',{recursive:true});await writeFile('.cache/release/health-check.json',JSON.stringify(result,null,2));console.log(JSON.stringify(result,null,2));
if(result.checks.some(check=>check.status!=='UP'))process.exitCode=1;
