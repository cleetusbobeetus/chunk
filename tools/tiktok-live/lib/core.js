// Pure helpers for the TikTok sidecar (no network), so they can be tested offline.
'use strict';

/** Parses server.properties text into a key/value object. */
function parseProperties(text) {
  const props = {};
  for (const raw of text.split(/\r?\n/)) {
    const line = raw.trim();
    if (!line || line.startsWith('#')) continue;
    const eq = line.indexOf('=');
    if (eq > 0) props[line.slice(0, eq).trim()] = line.slice(eq + 1).trim();
  }
  return props;
}

/** Event ids are lower-case words: nuke, god_kit, lava_chunk, ... Anything else is rejected. */
const EVENT_ID = /^[a-z][a-z0-9_]*$/;

/**
 * Builds the server command for one gift. The viewer name is a TikTok unique id (letters, digits, _ and .),
 * so it can never add extra arguments. Returns null when the viewer name or the event id is not usable.
 */
function buildCommand(event, viewer) {
  if (!EVENT_ID.test(String(event))) return null;
  if (typeof viewer !== 'string' || !/^[A-Za-z0-9_.]{1,64}$/.test(viewer)) return null;
  return `chunkchange run ${event} ${viewer}`;
}

/** The gift name as TikTok sends it (the connector puts it in different fields depending on the message version). */
function giftNameOf(data) {
  return String((data && (data.giftName || (data.giftDetails && data.giftDetails.giftName))) || '').trim();
}

/** True for a gift that should count once: single gifts, and the last message of a gift streak. */
function isFinalGift(data) {
  if (!data) return false;
  if (data.giftType === 1) return Boolean(data.repeatEnd); // streakable gift: count when the streak ends
  return true;
}

/** Reads tiktok.config.json and fills in the defaults. readFile is injected so tests can pass fakes. */
function loadConfig(configPath, readFile) {
  const raw = JSON.parse(readFile(configPath, 'utf8'));
  return {
    tiktokUsername: String(raw.tiktokUsername || '').replace(/^@/, '').trim(),
    serverProperties: raw.serverProperties || '../../server/server.properties',
    rconHost: raw.rconHost || '127.0.0.1',
    rconPort: Number(raw.rconPort || 25577),
    gifts: raw.gifts && typeof raw.gifts === 'object' ? raw.gifts : {},
  };
}

module.exports = { parseProperties, buildCommand, giftNameOf, isFinalGift, loadConfig };
