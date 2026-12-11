import { mkdir, writeFile } from 'node:fs/promises';
import { randomUUID } from 'node:crypto';
const base=process.env.API_URL||'http://127.0.0.1:8089/api/v1',password=process.env.DEMO_PASSWORD||'Demo@123456';
if(!['127.0.0.1','localhost'].includes(new URL(base).hostname))throw new Error('Native fixture only targets a local demo');
const login=await fetch(base+'/auth/login',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({email:'doctor@glucocare.vn',password})});if(!login.ok)throw new Error('Doctor demo login failed');
const {token}=await login.json();
try{
  const email=`native-${randomUUID()}@example.test`;
  const response=await fetch(base+'/patients',{method:'POST',headers:{'Content-Type':'application/json',Authorization:`Bearer ${token}`},body:JSON.stringify({email,initialPassword:password,profile:{name:'Bệnh nhân native kiểm thử',age:45,heightCm:165,weightKg:65,medications:'',conditions:'',allergies:'soy'},target:{fastingLow:80,fastingHigh:130,postmealHigh:180,mealCarbMin:30,mealCarbMax:50,mealKcalMin:400,mealKcalMax:650}})});
  if(!response.ok)throw new Error('Could not create native fixture');const patient=await response.json();
  await mkdir('.cache/release',{recursive:true});await writeFile('.cache/release/native-fixture.json',JSON.stringify({email,id:patient.id,at:new Date().toISOString(),note:'Synthetic patient; not reset shared demo accounts. No password/token saved.'},null,2));console.log(JSON.stringify({email,id:patient.id}));
}finally{await fetch(base+'/auth/logout',{method:'POST',headers:{Authorization:`Bearer ${token}`}});}
