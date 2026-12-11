import assert from 'node:assert/strict';
const base = process.env.API_URL || 'http://localhost:8088/api/v1';
const password = process.env.DEMO_PASSWORD || 'Demo@123456';
const results = [];
async function api(path, token = '', method = 'GET', body, expected = 200) {
  const response = await fetch(base + path, { method, headers: { 'Content-Type': 'application/json', ...(token ? { Authorization: `Bearer ${token}` } : {}) }, body: body === undefined ? undefined : JSON.stringify(body), signal: AbortSignal.timeout(20000) });
  const text = await response.text(); let value; try { value = text ? JSON.parse(text) : null; } catch { value = text; }
  assert.equal(response.status, expected, `${method} ${path}: ${text}`); return value;
}
async function check(name, work) { await work(); results.push(name); console.log(`PASS ${name}`); }
const login = email => api('/auth/login', '', 'POST', { email, password });
const doctor = await login('doctor@glucocare.vn');
assert.equal(doctor.demo, true, 'Smoke script requires DEMO_ENABLED=true');
// Each run owns its patient fixtures. Existing meals/edited targets in the demo
// accounts must not change the outcome or cause new readings to link elsewhere.
async function fixture(carbMin,carbMax,allergies='') {
  const email=`smoke-run-${crypto.randomUUID()}@example.test`;
  const created=await api('/patients',doctor.token,'POST',{email,initialPassword:password,
    profile:{name:'Bệnh nhân mô phỏng smoke',age:46,heightCm:165,weightKg:65,medications:'Dữ liệu kiểm thử',conditions:'',allergies},
    target:{fastingLow:80,fastingHigh:130,postmealHigh:180,mealCarbMin:carbMin,mealCarbMax:carbMax,mealKcalMin:400,mealKcalMax:650}});
  return {id:created.id,session:await login(email)};
}
const a = await fixture(40,65);
const token = a.session.token, route = `/patients/${a.id}`;
const date = new Date().toISOString(); const uid = crypto.randomUUID();
const make = (value, unit = 'mg/dL', extra = {}) => ({ value, unit, measuredAt: date, context: 'PRE_MEAL', source: 'MANUAL', quality: 'VALID', symptoms: '', needsAssistance: false, idempotencyKey: crypto.randomUUID(), ...extra });
await check('unauthorized and cross-patient access denied', async () => { await api('/patients', '', 'GET', undefined, 401); for (const suffix of ['', '/readings', '/alerts', '/meal-logs']) await api('/patients/patient-b' + suffix, token, 'GET', undefined, 403); });
await check('doctor assigned demo patients A and B', async () => {const patients=await api('/patients',doctor.token);for(const id of ['patient-a','patient-b'])assert.ok(patients.some(p=>p.id===id));});
await check('mg/dL, mmol/L and idempotent retries', async () => { const input = make(110); const first = await api(route + '/readings', token, 'POST', input); const retry = await api(route + '/readings', token, 'POST', input); assert.equal(first.id, retry.id); const mmol = await api(route + '/readings', token, 'POST', make(6.1, 'mmol/L')); assert.equal(mmol.value_mgdl, 109.9); });
await check('invalid value and future date rejected', async () => { await api(route + '/readings', token, 'POST', make('abc'), 400); await api(route + '/readings', token, 'POST', make(110, 'mg/dL', { measuredAt: new Date(Date.now() + 7200000).toISOString() }), 400); });
await check('65 and 48 create distinct safety alerts; 190 after meal is warning', async () => { for (const [value, code] of [[65, 'LOW_LEVEL_1'], [48, 'LOW_LEVEL_2'], [190, 'ABOVE_TARGET']]) { const reading = await api(route + '/readings', token, 'POST', make(value, 'mg/dL', { context: 'POST_MEAL' })); const alerts = await api(route + '/alerts', token); const alert = alerts.find(a => a.reading_id === reading.id); assert.equal(alert.rule_code, code); if (value === 190) assert.equal(alert.severity, 'WARNING'); if (value === 48) { await api(route + `/alerts/${alert.id}`, token, 'PATCH', { status: 'ACKNOWLEDGED' }); await api(route + `/alerts/${alert.id}`, token, 'PATCH', { status: 'RESOLVED' }, 409); await api(route + `/alerts/${alert.id}`, doctor.token, 'PATCH', { status: 'RESOLVED' }); } } });
let plan;
await check('real Spring-to-FastAPI optimization returns three valid plans', async () => { const data = await api(route + '/meal-plans', token, 'POST'); assert.equal(data.plans.length, 3); plan = data.plans[0]; for (const p of data.plans) { assert.ok(p.carbs >= 40 && p.carbs <= 65); assert.ok(p.kcal >= 400 && p.kcal <= 650); } });
await check('actual gram recalculation and meal-glucose linking', async () => {
  const start = new Date(Date.now() - 5400000).toISOString(); const adjusted = plan.items.map((f, i) => ({ food_id: f.food_id, grams: i === 0 ? 150 : f.grams }));
  const logged = await api(route + '/meal-logs', token, 'POST', { planId: plan.id, startedAt: start, items: adjusted, notes: 'HTTP smoke test - dữ liệu mô phỏng' });
  const expected = plan.items.reduce((sum, f, i) => sum + f.carbs * adjusted[i].grams / 100, 0); assert.ok(Math.abs(logged.nutrition.carbs - expected) < .02);
  const reading = await api(route + '/readings', token, 'POST', make(158, 'mg/dL', { measuredAt: new Date().toISOString(), context: 'POST_MEAL' }));
  const logs = await api(route + '/meal-logs', token); assert.ok(logs.find(l => l.id === logged.id).readings.some(r => r.id === reading.id && r.phase === 'AFTER'));
});
await check('patient B fixture gets different carbohydrate constraints and no soy', async () => { const b = await fixture(30,50,'soy'); const data = await api(`/patients/${b.id}/meal-plans`, b.session.token, 'POST'); assert.equal(data.plans.length, 3); for (const plan of data.plans) { assert.ok(plan.carbs >= 30 && plan.carbs <= 50); assert.ok(plan.items.every(f => !f.allergens.includes('soy'))); } await api('/auth/logout', b.session.token, 'POST'); });
await check('six-point simulator timeline, exact meal windows and retry without duplicates', async () => {
  const anchor = Date.now() - 48 * 3600000;
  const startedAt = new Date(anchor - 150 * 60000).toISOString();
  const logged = await api(route + '/meal-logs', token, 'POST', { planId: plan.id, startedAt, items: plan.items.map(f => ({ food_id: f.food_id, grams: f.grams })), notes: 'Demo simulator timeline - synthetic fixture' });
  const points = [];
  for (const [step, expected] of [112, 125, 158, 174, 151, 128].entries()) {
    const body = { step, scenario: 'normal', runId: uid, startedAt: new Date(anchor).toISOString() };
    const point = await api(route + '/demo/step', token, 'POST', body);
    assert.equal(point.value_mgdl, expected); assert.equal(Date.parse(point.measured_at), anchor - (5 - step) * 30 * 60000);
    const retry = await api(route + '/demo/step', token, 'POST', body); assert.equal(retry.id, point.id); points.push(point);
  }
  const meal = (await api(route + '/meal-logs', token)).find(m => m.id === logged.id);
  assert.deepEqual(meal.readings.map(r => r.id).sort(), [0, 2, 3, 4].map(i => points[i].id).sort());
  assert.equal(meal.readings.find(r => r.id === points[0].id).phase, 'BEFORE');
  for (const i of [2, 3, 4]) assert.equal(meal.readings.find(r => r.id === points[i].id).phase, 'AFTER');
});
await check('simulator reset preserves other sources and meals; escalation remains recorded only', async () => {
  for (const source of ['SMBG', 'CGM']) await api(route + '/readings', token, 'POST', make(113, 'mg/dL', { source }));
  const retained = (await api(route + '/readings', token)).filter(r => r.source !== 'SIMULATOR').map(r => r.id);
  const meals = (await api(route + '/meal-logs', token)).map(m => m.id);
  const point = await api(route + '/demo/step', token, 'POST', { step: 0, scenario: 'low', runId: uid, startedAt: new Date().toISOString() });
  const alert = (await api(route + '/alerts', token)).find(a => a.reading_id === point.id); assert.equal(alert.rule_code, 'LOW_LEVEL_1');
  await api(route + `/alerts/${alert.id}`, token, 'PATCH', { status: 'ACKNOWLEDGED' });
  await api(route + `/alerts/${alert.id}/escalate`, token, 'POST');
  const escalated = (await api(route + '/alerts', token)).find(a => a.id === alert.id);
  assert.equal(escalated.status, 'ACKNOWLEDGED'); assert.ok(escalated.escalated_at);
  await api(route + '/demo', token, 'DELETE');
  const after = await api(route + '/readings', token); assert.ok(after.every(r => r.source !== 'SIMULATOR'));
  assert.ok(retained.every(id => after.some(r => r.id === id)));
  const remaining = await api(route + '/meal-logs', token); assert.ok(meals.every(id => remaining.some(m => m.id === id)));
  assert.ok(remaining.every(m => m.readings.every(r => r.source !== 'SIMULATOR')));
});
await check('target approval requires clinician and increments the version', async () => {
  const before = await api(route, token);
  const target = { fastingLow: 80, fastingHigh: 130, postmealHigh: 180, mealCarbMin: 40, mealCarbMax: 65, mealKcalMin: 400, mealKcalMax: 650 };
  await api(route + '/targets', token, 'PUT', target, 403);
  const approved = await api(route + '/targets', doctor.token, 'PUT', target);
  assert.equal(approved.version, before.target.version + 1);
});
await check('doctor creates and updates a patient; password change revokes sessions', async () => {
  const email=`smoke-${crypto.randomUUID()}@example.test`, initialPassword=`Smoke-${crypto.randomUUID()}`;
  const profile={name:'Bệnh nhân kiểm thử HTTP',age:46,heightCm:165,weightKg:65,medications:'Theo đơn',conditions:'',allergies:' SOY, soy '};
  const target={fastingLow:80,fastingHigh:130,postmealHigh:180,mealCarbMin:40,mealCarbMax:65,mealKcalMin:400,mealKcalMax:650};
  const created=await api('/patients',doctor.token,'POST',{email,initialPassword,profile,target});assert.equal(created.allergies,'soy');
  await api(`/patients/${created.id}`,token,'GET',undefined,403);
  const updated=await api(`/patients/${created.id}/profile`,doctor.token,'PUT',{...profile,weightKg:66});assert.equal(updated.weight_kg,66);
  const session=await api('/auth/login','','POST',{email,password:initialPassword});
  await api(`/patients/${created.id}/profile`,session.token,'PUT',profile,403);
  const newPassword=`Changed-${crypto.randomUUID()}`;
  await api('/auth/password',session.token,'PUT',{currentPassword:initialPassword,newPassword});
  await api('/auth/me',session.token,'GET',undefined,401);
  const changed=await api('/auth/login','','POST',{email,password:newPassword});await api('/auth/logout',changed.token,'POST');
});
await check('logout revokes bearer token', async () => { await api('/auth/logout', token, 'POST'); await api('/patients', token, 'GET', undefined, 401); await api('/auth/logout', doctor.token, 'POST'); });
console.log(`${results.length} HTTP scenarios passed; synthetic test records remain in the demo database.`);
