import { test, expect, type Page, type APIRequestContext } from '@playwright/test';
import { readFile } from 'node:fs/promises';
import { randomUUID } from 'node:crypto';

const password=process.env.DEMO_PASSWORD||'Demo@123456';
test.describe.configure({mode:'serial'});
let patient:{id:string;email:string},clinician:{id:string;email:string},doctorToken:string,adminToken:string;
async function loginApi(request:APIRequestContext,email:string){const r=await request.post('/api/v1/auth/login',{data:{email,password}});expect(r.ok()).toBeTruthy();return (await r.json()).token as string;}
async function login(page:Page,email:string){
  await page.goto('/');await page.getByLabel('Email',{exact:true}).fill(email);await page.getByLabel('Mật khẩu',{exact:true}).fill(password);
  await page.getByRole('button',{name:'Đăng nhập →',exact:true}).click();await expect(page.locator('.user-block')).toBeVisible();
}
test.beforeAll(async({request})=>{
  doctorToken=await loginApi(request,'doctor@glucocare.vn');adminToken=await loginApi(request,'admin@glucocare.vn');
  const email=`e2e-${randomUUID()}@example.test`;
  const r=await request.post('/api/v1/patients',{headers:{Authorization:`Bearer ${doctorToken}`},data:{email,initialPassword:password,profile:{name:'Bệnh nhân E2E',age:45,heightCm:165,weightKg:65,medications:'',conditions:'',allergies:'soy'},target:{fastingLow:80,fastingHigh:130,postmealHigh:180,mealCarbMin:30,mealCarbMax:50,mealKcalMin:400,mealKcalMax:650}}});expect(r.ok()).toBeTruthy();patient={id:(await r.json()).id,email};
  const other=`e2e-nutrition-${randomUUID()}@example.test`;
  const c=await request.post('/api/v1/admin/users',{headers:{Authorization:`Bearer ${adminToken}`},data:{email:other,name:'Chuyên viên E2E',role:'NUTRITIONIST',initialPassword:password}});expect(c.ok()).toBeTruthy();clinician={id:(await c.json()).id,email:other};
  expect((await request.post('/api/v1/admin/assignments',{headers:{Authorization:`Bearer ${adminToken}`},data:{clinicianId:clinician.id,patientId:patient.id}})).ok()).toBeTruthy();
});
test.afterAll(async({request})=>{
  if(adminToken){
    if(clinician)await request.patch(`/api/v1/admin/users/${clinician.id}/status`,{headers:{Authorization:`Bearer ${adminToken}`},data:{enabled:false,reason:'Kết thúc fixture E2E'}});
    if(patient)await request.patch(`/api/v1/admin/users/${patient.id}/status`,{headers:{Authorization:`Bearer ${adminToken}`},data:{enabled:false,reason:'Kết thúc fixture E2E'}});
    await request.post('/api/v1/auth/logout',{headers:{Authorization:`Bearer ${adminToken}`}});
  }
  if(doctorToken)await request.post('/api/v1/auth/logout',{headers:{Authorization:`Bearer ${doctorToken}`}});
});
test('patient records glucose, sees alert, generates soy-free meal and exports filtered CSV',async({page})=>{
  await login(page,patient.email);await expect(page.getByRole('button',{name:/Quản trị hệ thống/})).toHaveCount(0);
  await page.getByRole('button',{name:/Lịch sử đo/}).click();
  await page.getByLabel('Giá trị',{exact:true}).fill('65');await page.getByRole('button',{name:'Lưu & kiểm tra cảnh báo'}).click();
  await expect(page.getByRole('status')).toContainText('Đã lưu lần đo');
  await page.getByRole('button',{name:'↓ Xuất toàn bộ CSV',exact:true}).waitFor();
  const downloading=page.waitForEvent('download');await page.getByRole('button',{name:'↓ Xuất toàn bộ CSV',exact:true}).click();
  const download=await downloading;expect(download.suggestedFilename()).toBe('glucose-filtered.csv');
  const csv=await readFile((await download.path())!,'utf8');expect(csv.charCodeAt(0)).toBe(0xfeff);expect(csv).toContain('65.0');expect(csv).toContain('MANUAL');
  await page.getByRole('button',{name:/Cảnh báo/}).first().click();await expect(page.getByText('LOW_LEVEL_1')).toHaveCount(0);
  await expect(page.getByRole('heading',{name:'Hạ glucose mức 1'})).toBeVisible();
  await page.getByRole('button',{name:'Tôi đã xem'}).click();await expect(page.getByText('Đã xem • còn theo dõi')).toBeVisible();
  await expect(page.getByRole('button',{name:'Xác nhận kết thúc theo dõi'})).toHaveCount(0);
  await page.getByRole('button',{name:/Dinh dưỡng/}).first().click();await page.getByRole('button',{name:/Gợi ý 3 phương án/}).click();
  await expect(page.locator('.plan-card')).toHaveCount(3);await expect(page.locator('.plan-card').filter({hasText:'Đậu phụ'})).toHaveCount(0);
  await page.getByRole('button',{name:'Chọn & điều chỉnh'}).first().click();
  const before=await page.locator('.meal-summary').innerText();
  await page.getByRole('spinbutton',{name:/Gram/}).first().fill('111');
  await expect(page.locator('.meal-summary')).not.toHaveText(before);
  await page.getByRole('button',{name:'Đặt giờ demo: 2 giờ 30 phút trước'}).click();
  await page.getByRole('button',{name:'Xác nhận đã ăn'}).click();await expect(page.getByRole('status')).toContainText('Đã ghi bữa ăn');
  await expect(page.locator('.meal-log')).toHaveCount(1);await page.screenshot({path:'../.cache/e2e-results/patient-meal.png',fullPage:true});
});
test('assigned nutritionist can view fixture and approve target; admin menu is hidden',async({page})=>{
  await login(page,clinician.email);await expect(page.getByRole('button',{name:/Quản trị hệ thống/})).toHaveCount(0);
  await page.getByRole('button',{name:/Hồ sơ & mục tiêu/}).click();await expect(page.getByRole('button',{name:'Phê duyệt mục tiêu mới'})).toBeEnabled();
  await page.getByRole('button',{name:'Phê duyệt mục tiêu mới'}).click();await expect(page.getByRole('status')).toContainText('Đã lưu phiên bản mục tiêu mới');
  await page.getByRole('button',{name:/Cảnh báo/}).first().click();
  await page.getByRole('button',{name:'Xác nhận kết thúc theo dõi'}).first().click();
  await expect(page.getByText('Đã kết thúc',{exact:true})).toBeVisible();
});
test('doctor sees assigned fixture and patient cannot access another profile',async({page,request})=>{
  await login(page,'doctor@glucocare.vn');await expect(page.getByLabel('Bệnh nhân')).toContainText('Bệnh nhân E2E');
  await page.getByLabel('Bệnh nhân').selectOption(patient.id);await page.getByRole('button',{name:/Dinh dưỡng/}).first().click();
  await expect(page.locator('.meal-log')).toHaveCount(1);
  const token=await loginApi(request,patient.email);
  try{expect((await request.get('/api/v1/patients/patient-b/readings/export',{headers:{Authorization:`Bearer ${token}`}})).status()).toBe(403);}finally{await request.post('/api/v1/auth/logout',{headers:{Authorization:`Bearer ${token}`}});}
});
test('admin UI exposes account management and no clinical approval',async({page})=>{
  await login(page,'admin@glucocare.vn');await expect(page.getByRole('heading',{name:/Quản trị tài khoản/})).toBeVisible();
  await page.getByRole('button',{name:/Hồ sơ & mục tiêu/}).click();await expect(page.getByRole('button',{name:'Phê duyệt mục tiêu mới'})).toHaveCount(0);
});
for(const width of [390,768,1440])test(`responsive viewport ${width} has no page overflow`,async({page})=>{
  await page.setViewportSize({width,height:900});await login(page,patient.email);
  await expect(page.locator('.page-heading')).toBeVisible();
  expect(await page.evaluate(()=>document.documentElement.scrollWidth<=window.innerWidth)).toBeTruthy();
  await page.screenshot({path:`../.cache/e2e-results/viewport-${width}.png`,fullPage:true});
});
