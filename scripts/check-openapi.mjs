import assert from 'node:assert/strict';
const url=new URL('/v3/api-docs',process.env.API_URL||'http://localhost:8088');
const response=await fetch(url,{signal:AbortSignal.timeout(20000)});
assert.equal(response.status,200);
const spec=await response.json();
for(const path of ['/api/v1/admin/users','/api/v1/admin/assignments','/api/v1/admin/audit','/api/v1/patients/{patient}/readings/page','/api/v1/patients/{patient}/readings/summary'])assert.ok(spec.paths[path],`Missing OpenAPI path ${path}`);
assert.equal(spec.components.securitySchemes.bearerAuth.scheme,'bearer');
console.log('PASS OpenAPI exposes admin/history endpoints and bearer authentication');
