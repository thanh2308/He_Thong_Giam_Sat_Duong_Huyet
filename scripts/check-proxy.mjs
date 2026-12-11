import assert from 'node:assert/strict';
const base=process.env.PROXY_URL||'http://127.0.0.1:5181';
for(const path of ['/','/nested/spa/route']) {
  const response=await fetch(base+path);assert.equal(response.status,200);assert.match(await response.text(),/GlucoCare/);console.log(`PASS SPA ${path}`);
}
const denied=await fetch(base+'/api/v1/patients');
assert.equal(denied.status,401);assert.match(denied.headers.get('cache-control')||'',/no-store/);
assert.equal(denied.headers.get('x-content-type-options'),'nosniff');assert.match(denied.headers.get('content-type')||'',/application\/json/);
console.log('PASS API proxy keeps status, JSON and no-store security headers');
console.log('3 Nginx proxy checks passed');
