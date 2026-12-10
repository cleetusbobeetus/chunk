// TikTok Live -> ChunkChange server. Reads the streamer's live gifts and sends one
// "chunkchange run <event> <viewer>" command per gift to the server over RCON (no TikFinity).
'use strict';
const fs = require('node:fs');
const path = require('node:path');
const { TikTokLiveConnection, WebcastEvent, ControlEvent } = require('tiktok-live-connector');
const { RconClient } = require('./lib/rcon');
const { parseProperties, buildCommand, giftNameOf, isFinalGift, loadConfig } = require('./lib/core');

const configPath = path.join(__dirname, 'tiktok.config.json');

function log(level, msg) {
  console.log(`${new Date().toISOString()} [${level}] ${msg}`);
}

async function main() {
  const config = loadConfig(configPath, fs.readFileSync);
  if (!config.tiktokUsername) {
    log('error', 'tiktok.config.json has no "tiktokUsername". Set it to the streamer @name (without the @) and run again.');
    process.exit(1);
  }
  if (Object.keys(config.gifts).length === 0) {
    log('warn', 'tiktok.config.json has no gift mapping yet. Gifts will be shown but nothing runs until "gifts" is filled in.');
  }

  const propsPath = path.resolve(__dirname, config.serverProperties);
  const props = parseProperties(fs.readFileSync(propsPath, 'utf8'));
  const rcon = new RconClient({
    host: config.rconHost,
    port: Number(props['rcon.port'] || config.rconPort),
    password: props['rcon.password'] || '',
    log,
  });

  const conn = new TikTokLiveConnection(config.tiktokUsername);
  conn.on(WebcastEvent.GIFT, async (data) => {
    if (!isFinalGift(data)) return; // a gift streak sends many messages; count it once, when it ends
    const gift = giftNameOf(data);
    const viewer = data.user && data.user.uniqueId;
    const event = config.gifts[gift];
    if (!event) {
      log('info', `gift "${gift}" from ${viewer} is not mapped; nothing sent`);
      return;
    }
    const command = buildCommand(event, viewer);
    if (!command) {
      log('warn', `gift "${gift}" from ${viewer}: viewer name not usable; nothing sent`);
      return;
    }
    try {
      const reply = await rcon.send(command);
      log('info', `gift "${gift}" from ${viewer} -> ${command} (${String(reply).trim() || 'ok'})`);
    } catch (e) {
      log('error', `gift "${gift}" from ${viewer}: RCON failed: ${e.message}`);
    }
  });
  conn.on(ControlEvent.DISCONNECTED, () => log('warn', 'disconnected from TikTok Live; reconnecting'));

  async function connectForever() {
    for (;;) {
      try {
        await conn.connect();
        log('info', `connected to the live of @${config.tiktokUsername}`);
        return;
      } catch (e) {
        log('warn', `not live yet or TikTok refused (${e.message}); retrying in 30 s`);
        await new Promise((r) => setTimeout(r, 30000));
      }
    }
  }
  await connectForever();
}

main().catch((e) => {
  log('error', e.stack || e.message);
  process.exit(1);
});
