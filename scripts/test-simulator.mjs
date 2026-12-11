import test from 'node:test';
import assert from 'node:assert/strict';
import { createSimulator } from '../.cache/demo-tests/simulator.js';

const flush = () => new Promise(resolve => setImmediate(resolve));
const deferred = () => { let resolve, reject; const promise = new Promise((yes, no) => { resolve = yes; reject = no; }); return { promise, resolve, reject }; };
function harness(overrides = {}) {
  let job, state; const points = []; let resets = 0;
  const sim = createSimulator({ send: async point => { points.push(point); }, reset: async () => { resets++; }, saved: async () => {},
    schedule: work => { job = work; return 1; }, cancel: () => { job = undefined; }, changed: next => { state = next; }, ...overrides });
  return { sim, points, get state() { return state; }, get resets() { return resets; }, get queued() { return !!job; },
    async tick() { const work = job; job = undefined; work?.(); await flush(); } };
}
test('six normal points share one anchor and run ID, then stop', async () => {
  const h = harness(); const at = new Date().toISOString(); h.sim.start(at);
  for (let i = 0; i < 6; i++) await h.tick();
  assert.deepEqual(h.points.map(p => p.step), [0, 1, 2, 3, 4, 5]);
  assert.ok(h.points.every(p => p.startedAt === at && p.runId === h.points[0].runId));
  assert.equal(h.state.step, 6); assert.equal(h.state.running, false); assert.equal(h.queued, false);
  h.sim.start(at); await h.tick(); assert.equal(h.points[6].runId, h.points[0].runId); h.sim.dispose();
});
test('pause cancels the next tick and resume keeps the same timeline', async () => {
  const h = harness(); h.sim.start(); await h.tick(); h.sim.pause(); await h.tick();
  assert.equal(h.points.length, 1); h.sim.start(); await h.tick();
  assert.equal(h.points[1].step, 1); assert.equal(h.points[1].runId, h.points[0].runId); h.sim.dispose();
});
test('pause during a request does not discard its accepted point or allow overlapping reset/start', async () => {
  const pending = deferred(); let calls = 0;
  const h = harness({ send: async () => { calls++; await pending.promise; } });
  h.sim.start(); await h.tick(); h.sim.pause(); h.sim.start(); await h.sim.reset(); h.sim.scenario('critical');
  assert.equal(calls, 1); assert.equal(h.resets, 0); assert.equal(h.state.scenario, 'normal');
  pending.resolve(); await flush(); assert.equal(h.state.step, 1); assert.equal(h.state.running, false); assert.equal(h.queued, false);
  h.sim.start(); await h.tick(); assert.equal(calls, 2); assert.equal(h.state.step, 2); h.sim.dispose();
});
test('network failure retries the exact same point and idempotency key', async () => {
  const sent = []; const h = harness({ send: async point => { sent.push(point); if (sent.length === 1) throw new Error('Mất mạng'); } });
  h.sim.start(); await h.tick(); assert.equal(h.state.step, 0); assert.match(h.state.error, /Mất mạng/);
  h.sim.start(); await h.tick(); assert.deepEqual(sent[0], sent[1]); assert.equal(h.state.step, 1); h.sim.dispose();
});
test('refresh failure never resends a point already accepted by the backend', async () => {
  let refreshes = 0; const h = harness({ saved: async () => { if (++refreshes === 1) throw new Error('Không tải được hồ sơ'); } });
  h.sim.start(); await h.tick(); assert.equal(h.state.step, 1); assert.equal(h.state.running, false);
  h.sim.start(); await h.tick(); assert.deepEqual(h.points.map(p => p.step), [0, 1]); h.sim.dispose();
});
test('low and critical finish after one point; reset clears progress', async () => {
  for (const scenario of ['low', 'critical']) {
    const h = harness(); h.sim.scenario(scenario); h.sim.start(); await h.tick();
    assert.equal(h.points.length, 1); assert.equal(h.points[0].scenario, scenario); assert.equal(h.state.running, false);
    await h.sim.reset(); assert.equal(h.state.step, 0); assert.equal(h.state.startedAt, null); assert.equal(h.resets, 1); h.sim.dispose();
  }
});
test('patient/session change disposes pending work without late UI updates', async () => {
  const pending = deferred(); let refreshed = false;
  const h = harness({ send: () => pending.promise, saved: async () => { refreshed = true; } });
  h.sim.start(); await h.tick(); const before = h.state; h.sim.dispose(); pending.resolve(); await flush();
  assert.equal(h.state, before); assert.equal(refreshed, false); assert.equal(h.queued, false);
});
