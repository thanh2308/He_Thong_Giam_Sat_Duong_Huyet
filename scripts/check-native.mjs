import { readFile, writeFile } from 'node:fs/promises';
import { chromium } from '../doctor-web/node_modules/playwright-core/index.mjs';
const fixture=JSON.parse(await readFile('.cache/release/native-fixture.json','utf8'));
const base=process.env.API_URL||'http://127.0.0.1:8089/api/v1',password=process.env.DEMO_PASSWORD||'Demo@123456';
const response=await fetch(base+'/auth/login',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({email:fixture.email,password})});
if(!response.ok)throw new Error('Native fixture login failed');const {token}=await response.json();
try{
  if(process.argv.includes('--invalidate')){
    const result=await fetch(base+'/auth/password',{method:'PUT',headers:{'Content-Type':'application/json',Authorization:`Bearer ${token}`},body:JSON.stringify({currentPassword:password,newPassword:'Native@Test2026'})});
    if(!result.ok)throw new Error('Could not revoke fixture sessions');console.log('PASS fixture password changed; old native session must receive 401.');
  }else{
    const readingsResponse=await fetch(`${base}/patients/${fixture.id}/readings`,{headers:{Authorization:`Bearer ${token}`}});if(!readingsResponse.ok)throw new Error('Native readings check failed');
    const readings=await readingsResponse.json();
    if(readings.length!==1||readings[0].value_mgdl!==112)throw new Error('Expected exactly one 112 mg/dL reading after offline restart/reconnect');
    const browser=await chromium.launch();try{
      const page=await browser.newPage({viewport:{width:1366,height:900}});await page.goto(process.env.WEB_URL||'http://127.0.0.1:5180');
      await page.getByLabel('Email',{exact:true}).fill(fixture.email);await page.getByLabel('Mật khẩu',{exact:true}).fill(password);await page.getByRole('button',{name:'Đăng nhập →'}).click();
      await page.getByRole('button',{name:/Lịch sử đo/}).click();await page.getByRole('cell',{name:'112 mg/dL',exact:true}).waitFor();
      await page.screenshot({path:'docs/images/native-web-same-patient.png',fullPage:true});
    }finally{await browser.close()}
    await writeFile('.cache/release/native-check.json',JSON.stringify({at:new Date().toISOString(),patient_id:fixture.id,count:readings.length,value_mgdl:112,measured_at:readings[0].measured_at,source:readings[0].source,idempotency_key:readings[0].idempotency_key,note:'APK emulator reading queued with network disabled, process restarted, network enabled, SecureStore restored session and queue; API/Web confirm one record. Physical Android/iOS and live push not certified.'},null,2));
    console.log('PASS native offline reading reached API exactly once and same patient/112 appears on Web.');
  }
}finally{await fetch(base+'/auth/logout',{method:'POST',headers:{Authorization:`Bearer ${token}`}});}
