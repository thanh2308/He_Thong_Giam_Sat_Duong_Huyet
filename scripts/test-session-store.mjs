import test from 'node:test';
import assert from 'node:assert/strict';
import {createSessionStore} from '../.cache/auth-tests/session-store.js';
const delay=()=>new Promise(resolve=>setTimeout(resolve,5));
test('cleanup started before a new login preserves the new token',async()=>{
  let token='old';const store=createSessionStore({read:async()=>token,write:async value=>{await delay();token=value},remove:async()=>{await delay();token=null}});
  await Promise.all([store.clear('old'),store.set('new')]);assert.equal(await store.read(),'new');
});
test('late unauthorized response for an old session cannot erase a new login',async()=>{
  let token='old';const store=createSessionStore({read:async()=>token,write:async value=>{await delay();token=value},remove:async()=>{token=null}});
  await Promise.all([store.set('new'),store.clear('old')]);assert.equal(await store.read(),'new');
});
test('native storage failure does not block the next successful login',async()=>{
  let token='old';const store=createSessionStore({read:async()=>token,write:async value=>{token=value},remove:async()=>{throw new Error('Keychain unavailable')}});
  await assert.rejects(store.clear('old'),/Keychain unavailable/);await store.set('new');assert.equal(await store.read(),'new');
});
