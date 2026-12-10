'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const { buildCommand, giftNameOf, isFinalGift, parseProperties } = require('../lib/core');

test('builds the same command the TikFinity menu sent', () => {
  assert.equal(buildCommand('nuke', 'viewer_1'), 'chunkchange run nuke viewer_1');
  assert.equal(buildCommand('clear_inventory', 'a.b'), 'chunkchange run clear_inventory a.b');
});

test('rejects viewer names that could add arguments or spaces', () => {
  assert.equal(buildCommand('nuke', 'bad name'), null);
  assert.equal(buildCommand('nuke', 'x; stop'), null);
  assert.equal(buildCommand('nuke', ''), null);
  assert.equal(buildCommand('nuke', undefined), null);
});

test('rejects event ids that are not plain lower-case words', () => {
  assert.equal(buildCommand('nuke now', 'v'), null);
  assert.equal(buildCommand('Nuke', 'v'), null);
  assert.equal(buildCommand('', 'v'), null);
});

test('reads the gift name from either message layout', () => {
  assert.equal(giftNameOf({ giftName: 'Rose' }), 'Rose');
  assert.equal(giftNameOf({ giftDetails: { giftName: 'Lion' } }), 'Lion');
  assert.equal(giftNameOf({}), '');
});

test('a streakable gift counts once, when the streak ends', () => {
  assert.equal(isFinalGift({ giftType: 1, repeatEnd: false }), false);
  assert.equal(isFinalGift({ giftType: 1, repeatEnd: true }), true);
  assert.equal(isFinalGift({ giftType: 0 }), true);
});

test('parses server.properties', () => {
  const p = parseProperties('# c\nrcon.port=25577\nrcon.password=abc=def\n');
  assert.equal(p['rcon.port'], '25577');
  assert.equal(p['rcon.password'], 'abc=def');
});
