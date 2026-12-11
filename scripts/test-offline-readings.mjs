import test from 'node:test';
import assert from 'node:assert/strict';
import { createReadingQueue } from '../.cache/client-tests/offline-readings.js';
import { ApiError } from '../.cache/client-tests/client.js';
const input = id => ({ value: 112, unit: 'mg/dL', measuredAt: '2026-11-01T00:00:00Z', context: 'PRE_MEAL', source: 'MANUAL', quality: 'VALID', symptoms: '', needsAssistance: false, idempotencyKey: id });
function store() { const data = new Map(); return { read: async key => data.get(key) ?? null, write: async (key,value) => { data.set(key,value); }, remove: async key => { data.delete(key); } }; }
test('lost response retries same key after restart and removes only confirmed writes', async () => {
  const storage = store(); let at = 0; const q = createReadingQueue('a',storage,()=>at); await q.enqueue(input('one'));
  await assert.rejects(q.flush(async()=>{throw new Error('lost response')},()=>true));
  const restarted = createReadingQueue('a',storage,()=>at); assert.equal(await restarted.count(),1);
  let calls = 0; await restarted.flush(async()=>{calls++},()=>true); assert.equal(calls,0);
  at=60_000; await restarted.flush(async r=>{assert.equal(r.idempotencyKey,'one')},()=>true);
  assert.equal(await restarted.count(),0);
});
test('patient queues are isolated and concurrent flushes send once',async()=>{
  const storage=store(),a=createReadingQueue('a',storage),b=createReadingQueue('b',storage);
  await a.enqueue(input('one'));assert.equal(await b.count(),0);let calls=0;
  await Promise.all([a.flush(async()=>{calls++},()=>true),a.flush(async()=>{calls++},()=>true)]);assert.equal(calls,1);
});
test('auth and conflict errors preserve the pending reading',async()=>{
  for(const status of [401,403,409,400]){const q=createReadingQueue('a',store());await q.enqueue(input('one'));await assert.rejects(q.flush(async()=>{throw new ApiError(status,'review')},()=>true));assert.equal(await q.count(),1);}
});
test('logout stops transmission and queue rejects duplicates with changed data',async()=>{
  const q=createReadingQueue('a',store());await q.enqueue(input('one'));await q.enqueue(input('one'));
  await assert.rejects(q.enqueue({...input('one'),value:113}));let calls=0;await q.flush(async()=>{calls++},()=>false);assert.equal(calls,0);assert.equal(await q.count(),1);
});
test('storage failures never report a reading as saved',async()=>{
  const storage=store();storage.write=async()=>{throw new Error('disk full')};const q=createReadingQueue('a',storage);await assert.rejects(q.enqueue(input('one')),/disk full/);assert.equal(await q.count(),0);
});
test('bounded storage rejects oversized symptoms',async()=>{
  const q=createReadingQueue('a',store());await assert.rejects(q.enqueue({...input('one'),symptoms:'ệ'.repeat(700)}));assert.equal(await q.count(),0);
});
