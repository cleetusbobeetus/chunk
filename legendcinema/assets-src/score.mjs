#!/usr/bin/env node
// THE SOUNDTRACKS: node assets-src/score.mjs [nuke nuke_quick god_kit santa blast]
// Finished songs come from BioSim Engine's music library with their beat maps (library/beatmaps, music/incoming, music/imported.json); the
// engine's hits are made in each song's key. A song is put on the movie's clock so that its own drop falls on the movie's drop, and every
// effect starts on the beat the picture shows it. 140 BPM: one beat = 20571.43 samples at 48 kHz. Beats here are the beats in the *Movie.java files.
import fs from 'node:fs'; import path from 'node:path'; import { fileURLToPath, pathToFileURL } from 'node:url';
const HERE = path.dirname(fileURLToPath(import.meta.url)), OUT = path.join(HERE, '../src/main/resources/assets/legendcinema/sounds'), TOOLS = process.env.BIOSIM_SOUNDS || 'J:/biosimengine/tools/sounds', LIB = process.env.LUL_SOUND_LIBRARY || 'J:/biosim-sounds', REC = 'J:/biosimengine/library/sounds';
const use = f => import(pathToFileURL(path.join(TOOLS, f)).href);
const { SR, sec, lin, db, zeros, addAt, scale, peakOf, toStereo, toMono, resample, svf, rng, noise } = await use('lib/core.mjs'), { readSound, writeSound, ffFilter } = await use('lib/io.mjs'), { FX, limit } = await use('lib/fx.mjs'), { lufs, truePeakDb } = await use('lib/loudness.mjs'), { songHits } = await use('music/hits.mjs'), { speak } = await use('lib/speech.mjs');
const BPM = 140, BEAT = 60 / BPM * SR;

// ---------------------------------------------------------------- songs
// songs.json: { songs: { id: { file, map, note } }, parts: { nuke: { song, drop } ... } }. "drop": the bar of the song that lands on the movie's drop.
const SONGS = JSON.parse(fs.readFileSync(path.join(HERE, 'songs.json'), 'utf8')), shelf = new Map(), P = SONGS.parts;
/** A song at 140 BPM. A small change of speed is made like a turntable does it (the drums keep their punch); a big one is stretched. */
function song(id) {
  if (shelf.has(id)) return shelf.get(id);
  const c = SONGS.songs[id], at_ = f => f.replace('$LIB', LIB), map = JSON.parse(fs.readFileSync(at_(c.map), 'utf8'));
  if (map.sync !== 'ok') throw new Error(`${id}: the beat map says ${map.sync}`);
  const k = BPM / map.bpm, raw = toStereo(readSound(at_(c.file))), semis = Math.log2(k) * 12, turn = Math.abs(semis) < 1.5;
  const x = Math.abs(semis) < .001 ? raw.map(ch => Float64Array.from(ch)) : turn ? raw.map(ch => resample(ch, k)) : ffFilter(raw, `rubberband=tempo=${k}`);
  // the grid is one straight line through all beats, so a beat that was heard a little off does not move the picture
  const B = map.beats, n = B.length, mi = (n - 1) / 2, mt = B.reduce((a, b) => a + b, 0) / n; let q = 0, w = 0; B.forEach((b, i) => { q += (i - mi) * (b - mt); w += (i - mi) ** 2; }); const per = q / w, zero = mt - per * mi;
  const at = bar => (zero + per * (map.downbeat + bar * 4)) * SR / k, H = songHits({ bpm: map.bpm, key: map.key }, { seed: id });
  for (const h of Object.values(H)) h.sound = h.sound.map(ch => (turn ? resample(ch, k) : ch));
  const l = lufs(x); x.forEach(ch => scale(ch, lin(-13 - l)));
  const o = { x, at, H, map, k }; shelf.set(id, o); console.log(`  ${id}: ${map.bpm} BPM -> 140 (${turn ? `${semis.toFixed(2)} semitones` : 'stretch'}), ${map.key}, beat length ${(per / k * SR).toFixed(1)} samples (want ${BEAT.toFixed(1)})`); return o;
}

// ---------------------------------------------------------------- the desk
const cache = new Map();
function get(n) { if (!cache.has(n)) { const f = [`${REC}/${n}.ogg`, `${LIB}/${n}.ogg`].find(p => fs.existsSync(p)); if (!f) throw new Error('no sound ' + n); let s = toStereo(readSound(f)); const p = Math.max(...s.map(peakOf)); s = s.map(c => scale(Float64Array.from(c), 1 / p)); cache.set(n, s); } return cache.get(n).map(c => Float64Array.from(c)); }
const top = s => { const m = toMono(s), W = 960; let b = 0, at = 0; for (let i = 0; i + W < m.length; i += 240) { let e = 0; for (let k = i; k < i + W; k += 4) e += m[k] * m[k]; if (e > b) { b = e; at = i + W / 2; } } return at; };
const strike = s => { const p = Math.max(...s.map(peakOf)), n = s[0].length; let i = 0; while (i < n && Math.max(Math.abs(s[0][i]), Math.abs(s[1][i])) < p * .3) i++; return Math.max(0, i - 48); };
const smooth = (x, up, down) => { let e = 0; const a = Math.exp(-1 / (up * SR)), d = Math.exp(-1 / (down * SR)); return x.map(v => (e = v > e ? a * e + (1 - a) * v : d * e + (1 - d) * v)); };
/** One gain for both sides: over the threshold only 1/ratio of the level stays. */
const glue = (s, thr, ratio, up, down) => { const env = smooth(Float64Array.from(s[0], (v, i) => Math.max(Math.abs(v), Math.abs(s[1][i]))), up, down), T = lin(thr); return s.map(c => c.map((v, i) => (env[i] > T ? v * (env[i] / T) ** (1 / ratio - 1) : v))); };
/** Bass in the middle: under 120 Hz both sides carry the same, so it hits hard on every speaker and phone. */
const monoBass = s => { const side = s[0].map((v, i) => (v - s[1][i]) / 2), hi = svf(side, 'highpass', 120), mid = s[0].map((v, i) => (v + s[1][i]) / 2); return [mid.map((v, i) => v + hi[i]), mid.map((v, i) => v - hi[i])]; };

/** How far the songs sit under the effects. */
const MUSIC = lin(-3.5);
class Film {
  constructor(beats, tail = 0) { this.beats = beats; this.n = Math.round((beats + tail) * BEAT); const bus = () => [zeros(this.n), zeros(this.n)]; this.fx = bus(); this.mu = bus(); this.vo = bus(); this.hall = bus(); this.g = new Float64Array(this.n).fill(1); this.marks = []; this.where = b => b; }
  /** db: level of its peak; sp: speed (lower = deeper and longer); on: 'hit' its first stroke is on the beat, 'top' its loudest moment, 'start' its beginning, 'end' its end
   *  len, fade, rise in beats; decay: after `hang` seconds it dies away with this time constant (s); duck: how far the music steps back (dB); wet: how much goes to the hall (dB); bus: 'fx' or 'vo' */
  s(name, beat, o = {}) {
    const b = this.where(beat); if (b == null) return this; let x = Array.isArray(name) ? name.map(c => Float64Array.from(c)) : get(name);
    if (o.sp) x = x.map(c => resample(c, o.sp)); if (o.lp) x = x.map(c => svf(c, 'lowpass', o.lp)); if (o.hp) x = x.map(c => svf(c, 'highpass', o.hp)); if (o.fx) for (const [k, v] of o.fx) x = FX[k](x, v, rng('fx' + name), {});
    let from = b * BEAT; const how = o.on || 'hit'; if (how === 'hit') { const i = strike(x); x = x.map(c => c.slice(i)); for (const c of x) for (let k = 0; k < 24; k++) c[k] *= k / 24; from -= 48; } else if (how === 'top') from -= top(x);
    if (o.len) { const L = Math.round(o.len * BEAT); if (o.loop) x = x.map(c => { const X = Math.min(4800, c.length >> 2), M = c.length - X, r = zeros(L); for (let i = 0; i < L; i++) { const k = i % M; r[i] = c[k] * (i >= M && k < X ? k / X : 1) + (i >= M && k < X ? c[M + k] * (1 - k / X) : 0); } return r; }); x = x.map(c => c.slice(0, L)); const F = Math.min(x[0].length, Math.round((o.fade ?? .3) * BEAT)); for (const c of x) for (let i = 0; i < F; i++) c[c.length - 1 - i] *= (i / F) ** 1.5; }
    if (o.decay) for (const c of x) for (let i = 0; i < c.length; i++) { const t = i / SR - (o.hang || 0); if (t > 0) c[i] *= Math.exp(-t / o.decay); }
    if (how === 'end') from -= x[0].length; if (o.rise) { const R = Math.round(o.rise * BEAT); for (const c of x) for (let i = 0; i < Math.min(R, c.length); i++) c[i] *= (i / R) ** 1.6; }
    const p = Math.max(...x.map(peakOf)) || 1, g = lin(o.db ?? -8) / p, pan = o.pan || 0, bus = this[o.bus || 'fx']; [1 - pan, 1 + pan].forEach((w, c) => { addAt(bus[c], x[c], from, g * Math.min(1, w)); if (o.wet != null) addAt(this.hall[c], x[c], from, g * Math.min(1, w) * lin(o.wet)); });
    if (o.duck) this.duck(b, o.duck, o.hold ?? .3); if (o.mark) this.marks.push([o.mark, b]); return this;
  }
  duck(b, d, hold) { const a = Math.round(b * BEAT), H = Math.round(hold * BEAT), R = Math.round(.45 * BEAT), low = lin(-d); for (let i = Math.max(0, a - 240); i < Math.min(this.n, a + H + R); i++) { const v = i < a ? 1 - (1 - low) * (i - a + 240) / 240 : i < a + H ? low : low + (1 - low) * (i - a - H) / R; this.g[i] = Math.min(this.g[i], v); } }
  /** volume of the music by hand: [[beat, dB], ...], straight lines between */
  level(p) { for (let i = 0; i < this.n; i++) { const b = i / BEAT; let k = 0; while (k < p.length && p[k][0] <= b) k++; const v = k === 0 ? p[0][1] : k === p.length ? p[k - 1][1] : p[k - 1][1] + (p[k][1] - p[k - 1][1]) * (b - p[k - 1][0]) / (p[k][0] - p[k - 1][0]); this.g[i] *= v <= -60 ? 0 : lin(v); } return this; }
  /** the song's bar `bar` falls on beat `on`; it plays from beat a to beat z. cut: [[beat, Hz]...] a filter that closes and opens */
  play(S, bar, on, a, z, { gain = 0, cut = null } = {}) {
    const A = Math.round(a * BEAT), n = Math.round((z - a) * BEAT), src = Math.round(S.at(bar) - (on - a) * BEAT); if (src < 0) throw new Error('the song starts later than that');
    for (let c = 0; c < 2; c++) { let x = Float64Array.from(S.x[c].slice(src, src + n)); if (cut) { const f = new Float64Array(x.length); for (let i = 0; i < f.length; i++) { const b = a + i / BEAT; let k = 0; while (k < cut.length && cut[k][0] <= b) k++; f[i] = k === 0 ? cut[0][1] : k === cut.length ? cut[k - 1][1] : cut[k - 1][1] * (cut[k][1] / cut[k - 1][1]) ** ((b - cut[k - 1][0]) / (cut[k][0] - cut[k - 1][0])); } x = svf(x, 'lowpass', f, .8); } const F = 200; for (let i = 0; i < F && i < x.length; i++) { x[i] *= i / F; x[x.length - 1 - i] *= i / F; } addAt(this.mu[c], x, A, lin(gain)); } return this;
  }
  /** one of the engine's hits, made in the song's key; it LANDS on the beat */
  hit(S, name, beat, d = -3) { const b = this.where(beat); if (b == null) return this; const h = S.H[name]; h.sound.forEach((c, i) => addAt(this.fx[i], c, (b - h.lead) * BEAT, lin(d))); return this; }
  /** THE MIX. Effects: rumble under 28 Hz out, glued together, the hall behind them. The music makes room by itself for whatever is louder, most of all in
   *  the bass; both make room for a voice. Then: bass in the middle, a light glue over everything, the level, a limiter with 1.2 dB to spare. */
  done(name, target = -13) {
    const wetHall = FX.reverb(this.hall.map(c => svf(c, 'highpass', 180)), { space: 'hall', wet: 1, dry: 0, t60: 2.8, pre: .018 }, rng('hall'), {}).map(c => Float64Array.from(c).slice(0, this.n));
    let fx = this.fx.map((c, i) => svf(c.map((v, k) => v + (wetHall[i][k] || 0)), 'highpass', 28)); fx = glue(fx, -7, 2.5, .004, .16);
    let vo = this.vo.map(c => svf(c, 'highpass', 110)); vo = glue(vo, -16, 4, .003, .09).map(c => scale(c, lin(3)));
    const env = (s, up, dn) => smooth(Float64Array.from(s[0], (v, i) => Math.max(Math.abs(v), Math.abs(s[1][i]))), up, dn), eF = env(fx.map(c => svf(c, 'highpass', 160)), .002, .09), eV = env(vo, .008, .22), lowF = env(fx.map(c => svf(c, 'lowpass', 130)), .003, .14);
    const pull = (e, thr, max) => e.map(v => { const over = 20 * Math.log10(Math.max(1e-6, v)) - thr; return over <= 0 ? 1 : lin(-Math.min(max, over * .6)); }), gF = pull(eF, -12, 4.5), gL = pull(lowF, -18, 12), gV = pull(eV, -26, 7), gVf = pull(eV, -26, 4);
    let m = [0, 1].map(c => { const mu = this.mu[c].map((v, k) => v * this.g[k] * MUSIC), lo = svf(mu, 'lowpass', 130), o = zeros(this.n); for (let k = 0; k < this.n; k++) o[k] = ((mu[k] - lo[k]) * gF[k] + lo[k] * gL[k]) * gV[k] + fx[c][k] * gVf[k] + vo[c][k]; return o; });
    // the bass in its own band: held together, then set so far under the whole that a phone still hears the hit and a big speaker still shakes
    m = monoBass(m); let lo = m.map(c => svf(svf(c, 'lowpass', 120), 'lowpass', 120)); const hi = m.map((c, i) => svf(svf(c, 'highpass', 120), 'highpass', 120)); lo = glue(lo, -15, 5, .006, .16); const rms = x => Math.sqrt(x.reduce((a, v) => a + v * v, 0) / x.length), want = rms(hi[0]) * lin(-2), have = rms(lo[0]); if (have > want) lo = lo.map(c => scale(c, want / have));
    // presence and air, then everything through one light glue
    const pres = hi.map(c => svf(c, 'highpass', 3200)); m = hi.map((c, i) => c.map((v, k) => v + lo[i][k] + .45 * pres[i][k])); m = glue(m, -6, 1.5, .02, .16);
    // a hit may be louder than the limiter likes: its peaks are rounded off (that keeps it loud and thick), the limiter only catches what is left
    const round = v => { const a = Math.abs(v), T = .5, C = .86; return a <= T ? v : Math.sign(v) * (T + (C - T) * Math.tanh((a - T) / (C - T))); }; let g = lin(target - lufs(m)), out; for (let r = 0; r < 4; r++) { out = limit(m.map(c => c.map(v => round(v * g))), -1.4, .05); g *= lin(target - lufs(out)); } m = out; const F = 960; for (const c of m) for (let i = 0; i < F; i++) c[c.length - 1 - i] *= i / F;
    const tp = truePeakDb(m); if (tp > -1.2) m = m.map(c => scale(c, lin(-1.2 - tp))); fs.mkdirSync(OUT, { recursive: true }); const bytes = writeSound(path.join(OUT, name + '.ogg'), m, { quality: 6 });
    const back = readSound(path.join(OUT, name + '.ogg')); console.log(`${name}.ogg  ${(this.n / SR).toFixed(2)} s  ${(bytes / 1e6).toFixed(2)} MB  ${lufs(back).toFixed(1)} LUFS  true peak ${truePeakDb(back).toFixed(1)} dBTP (read back from the ogg)`);
    const dir = path.join(HERE, '../build/score'); fs.mkdirSync(dir, { recursive: true }); writeSound(path.join(dir, name + '.wav'), m, { bits: 16 }); writeSound(path.join(dir, name + '.fx.wav'), limit(fx, -1, .05), { bits: 16 }); fs.writeFileSync(path.join(dir, name + '.json'), JSON.stringify({ beats: this.beats, marks: this.marks })); return m;
  }
}

// ---------------------------------------------------------------- sounds made here
/** A falling sub under a big moment. */
const boom = (hz = 46, s = 1.4, fall = 1.8) => { const n = sec(s), o = zeros(n); let p = 0; for (let i = 0; i < n; i++) { const t = i / SR; p += 2 * Math.PI * hz * (1 + fall * Math.exp(-t * 18)) / SR; o[i] = Math.tanh(1.7 * Math.sin(p)) * Math.exp(-2.6 * t / s) * Math.min(1, t / .002) * Math.min(1, (n - i) / 2400); } return [o, Float64Array.from(o)]; };
/** The very first edge of a hit: 12 ms of bright noise. Small speakers hear the hit by it. */
const crack = (() => { const r = rng('crack'); return () => [0, 1].map(() => svf(noise(r, sec(.05)), 'highpass', 1800).map((v, i) => v * Math.exp(-i / SR * 260))); })();
/** The top of an explosion: a wall of air that falls from white to dark, left and right different. It is what a phone hears of it. */
const air = (s = 1.6, seed = 'air', from = 9000, to = 1400) => { const r = rng(seed), n = sec(s); return [0, 1].map(() => { const f = Float64Array.from({ length: n }, (_, i) => from * (to / from) ** Math.min(1, i / n * 1.6)); return svf(svf(noise(r, n), 'lowpass', f, .8), 'highpass', 700).map((v, i) => v * Math.min(1, i / 40) * Math.exp(-4.2 * i / n)); }); };
/** Air that rushes past, faster and faster (a fall). */
const rush = beats => { const r = rng('rush'), n = Math.round(beats * BEAT); return [0, 1].map(c => { const f = Float64Array.from({ length: n }, (_, i) => 500 * 9 ** (i / n) * (1 + .25 * Math.sin(i / SR * 9 + c * 2))); return svf(noise(r, n), 'bandpass', f, .6).map((v, i) => v * (.25 + .75 * (i / n) ** 1.5) * (.8 + .2 * Math.sin(i / SR * 23 + c))); }); };
/** A rocket: a low roar that shakes, with a crackle on top. */
const engine = s => { const n = sec(s), r = rng('rocket'); return [0, 1].map(c => { const a = svf(noise(r, n), 'lowpass', 210), b = svf(noise(r, n), 'bandpass', 900, .5), g = noise(r, n), o = zeros(n); let e = 0; for (let i = 0; i < n; i++) { if (g[i] > .985) e = 1; e *= .9985; const w = .75 + .25 * Math.sin(i / SR * 41 + c); o[i] = Math.tanh((a[i] * 3.4 * w + b[i] * (.35 + .9 * e)) * 1.2); } return o; }); };
/** A strap of little bells shaken once. */
const bells = (() => { const r = rng('bells'); return Array.from({ length: 6 }, () => { const n = sec(.34), o = [zeros(n), zeros(n)]; for (let k = 0; k < 9; k++) { const f = r.range(3900, 8600), at = Math.round(r.range(0, .016) * SR), pan = r.range(-.7, .7), g = r.range(.4, 1), ph = r.range(0, 6); for (let i = at; i < n; i++) { const t = (i - at) / SR, v = g * Math.exp(-t * 15) * (Math.sin(2 * Math.PI * f * t + ph) + .4 * Math.sin(2 * Math.PI * f * 1.51 * t)); o[0][i] += v * (1 - pan); o[1][i] += v * (1 + pan); } } return o; }); })();
const ring = (F, a, z, d, step = .5) => { let i = 0; for (let b = a; b < z - .01; b += step) F.s(bells[i++ % 6], b, { db: d + (Math.abs(b - Math.round(b)) < .01 ? 0 : -5), on: 'start' }); };
/** A CINEMA HIT, in five layers: the air is sucked in before it, then edge, body, a falling sub, and a long tail in the hall. size 1 = big, 1.5 = the biggest. */
const slam = (F, b, { size = 1, body = 'impact/heavy_1', blast = 'made/huge_blast_1', hz = 46, suck = 1, tail = true, mark, duck } = {}) => {
  const d = 5 * (size - 1); if (suck) { const r = get(blast).map(c => resample(c, 1.3).slice(0, Math.round(suck * BEAT)).reverse()); F.s(r, b - .02, { on: 'end', db: -9 + d, rise: suck * .8, len: suck, fade: .02 }); }
  F.s(crack(), b, { db: -1 + d }).s(air(1 + size, 'air' + Math.round(b)), b, { on: 'start', db: -4 + d, wet: -12 }).s(body, b, { db: 2 + d, sp: .9, fx: [['sat', { drive: 5, mix: .4 }]], wet: -9, duck: duck ?? 5 + d, hold: .15, mark }).s(blast, b, { db: -4 + d, hp: 220, sp: 1.05, wet: -9, len: 3, fade: 2.5 }).s(blast, b, { db: -3 + d, sp: .82, wet: -10, len: tail ? 5 : 1.6, fade: tail ? 4 : 1 }).s(boom(hz, .8 + .45 * size), b, { db: -2 + d, on: 'start' }); if (tail) F.s('made/debris_shower_' + (1 + Math.round(b) % 6), b + .25, { on: 'start', db: -17 + d, len: 4, fade: 3 }); return F;
};
/** A pass-by: two layers, the deep one a little behind. */
const whoosh = (F, b, d = -5, i = 1, o = {}) => F.s('air/whoosh_' + i, b, { on: 'top', db: d, wet: -14, ...o }).s('air/whoosh-slow_' + i, b + .06, { on: 'top', db: d - 5, sp: .7, ...o });
/** Santa's bark: big dogs, one an octave down, a roar and a sub under them, thrown into the mountains. */
const bark = (F, b, i, big = 0) => {
  const D = ['real/dog_bark_big_1', 'real/dog_bark_big_4', 'real/dog_bark_big_2', 'real/dog_bark_big_3'];
  const E = { hang: .13, decay: .055 };      // a bark is short: loud at once, gone before the next one
  F.s(crack(), b, { db: -4 }).s(D[i % 4], b, { sp: .98, db: 8 + big, hp: 900, fx: [['sat', { drive: 6, mix: .5 }]], ...E }).s(air(.3, 'spit' + i, 6000, 1500), b, { on: 'start', db: -8 + big });
  F.s(D[i % 4], b, { sp: .82 - .05 * big, db: 12 + big, fx: [['sat', { drive: 5, mix: .5 }]], ...E, mark: 'bark' }).s(D[(i + 1) % 4], b, { sp: .56, db: 7 + big, lp: 2600, hang: .16, decay: .06 }).s('creature/roar_' + (1 + i % 4), b, { on: 'start', sp: .8, db: -4 + big, lp: 2200, len: .7, hang: .08, decay: .06 }).s(boom(58, .3, 1.4), b, { db: -1 + big, on: 'start' }).s('made/small_blast_2', b, { db: -6 + big, lp: 1200, len: .6, decay: .08 });
  F.s(D[i % 4], b + .5, { sp: .82, db: -12 + big, lp: 1900, pan: i % 2 ? .7 : -.7, wet: -6, ...E });     // the echo from the other side of the valley
};
/** Speedy talks: a stock voice of BioSim Engine's own voice tool (nobody's voice is copied), higher, faster and louder than life. It ENDS or starts on the beat. */
const say = (F, text, b, { speed = 1.25, up = 1.13, db = 2, on = 'start', far = null, pan = 0, wet = -17 } = {}) => {
  const r = speak({ text, voice: 'am_puck', speed }, { dir: path.join(HERE, 'voice') }); if (!r) throw new Error('no voice for: ' + text); let x = resample(Float64Array.from(r.sound), up); const e = smooth(x.map(Math.abs), .002, .08), p = Math.max(...e); x = x.map((v, i) => Math.tanh(2.6 * v / Math.max(p * .16, e[i] ** .7 * p ** .3) * .62));
  const body = svf(x, 'bandpass', 2600, .7); x = x.map((v, i) => v + .55 * body[i]); if (far) x = svf(x, 'lowpass', far); F.s([x, Float64Array.from(x)], b, { bus: 'vo', db, on, pan, wet }); return x.length / BEAT;
};

// ---------------------------------------------------------------- the movies
function nukeEffects(F) {
  // the bunker, the button
  F.s('scifi/hum_1', 0, { on: 'start', db: -20, len: 8, loop: true, rise: 1 }).s('ui/type_1', .5, { db: -18, len: 1 }).s('scifi/scan_1', 1, { db: -17, len: 2 }).s('real/switch_toggle_1', 2, { db: -6, wet: -14, mark: 'point' }).s('real/switch_toggle_2', 3, { db: -6, wet: -14 }); for (let b = 4; b < 7; b++) F.s('impact/heavy_4', b, { db: -9, lp: 400, sp: .7 });
  whoosh(F, 6.6, -9, 1); whoosh(F, 7.7, -4, 2); slam(F, 8, { size: 1.2, body: 'impact/heavy_1', blast: 'made/huge_blast_6', hz: 44, suck: 0, mark: 'slam' }); F.s('machine/switch_1', 8, { db: -4 }).s('real/thunder_close_1', 8, { db: -5, len: 3, fade: 2, lp: 5000 }); for (const b of [8, 8.5]) F.s('scifi/alarm_1', b, { db: -11, len: .5, on: 'start', wet: -12 });
  // the stadium opens, the rocket
  F.s('real/crowd_cheer_1', 9, { on: 'start', db: -7, len: 5, rise: .4, fade: 1, wet: -14 }).s('real/crowd_cheer_2', 11, { on: 'start', db: -6, len: 4.4, rise: .3, fade: 2 }).s('made/concrete_crack_1', 9.1, { db: -6, sp: .6, wet: -12 }).s('machine/servo_1', 9.1, { db: -13, sp: .5, len: 1.6 }); slam(F, 10.6, { size: .7, body: 'impact/metal_2', blast: 'made/huge_blast_2', suck: 0, tail: false });
  F.s(engine(7.2 * 60 / 140), 11, { on: 'start', db: -5, rise: .4, fade: 2.2, len: 7 }).s('made/small_blast_1', 11, { db: 0, sp: .8, duck: 7, wet: -12, mark: 'ignition' }).s(boom(40, 2.4, .8), 11, { db: -2, on: 'start' }).s('made/huge_blast_1', 11.9, { db: -3, sp: .8, len: 4, fade: 2 }); whoosh(F, 14, -7, 3); slam(F, 15.9, { size: 1, body: 'impact/heavy_5', blast: 'made/huge_blast_3', hz: 42, suck: .6, mark: 'boom' });
  // space: far away and hollow, so that the kick is enormous
  F.s('scifi/hum_2', 17, { on: 'start', db: -15, loop: true, len: 5, rise: 1, fade: .1 }).s('impact/metal_1', 18, { db: -2, lp: 3000, wet: -6, mark: 'stage' }).s('made/small_blast_3', 18, { db: -4, lp: 900, duck: 5 }).s('scifi/power-up_1', 18.8, { on: 'start', db: -10, len: 1.3 }).s('scifi/zap_1', 20, { db: -10, wet: -12 }).s('air/steam_1', 20.1, { on: 'start', db: -13, len: 1.2 }).s('machine/servo_2', 20.1, { db: -12 }); whoosh(F, 21.85, -2, 3, { sp: .8 });
  slam(F, 22, { size: 1.5, body: 'impact/kick_1', blast: 'made/huge_blast_2', hz: 46, suck: .8, duck: 10, mark: 'kick' }); F.s('real/thunder_close_2', 22, { db: -4, len: 3, fade: 2 }).s('crowd/cheer_1', 22.9, { on: 'start', db: -10, len: 1.6 });
  // it comes down
  F.s(rush(4), 24, { on: 'start', db: -9, len: 4, fade: .1 }).s('real/wind_rush_loop_1', 24, { on: 'start', db: -5, len: 4, rise: 2.5, fade: .2 }).s(engine(1.9), 24, { on: 'start', db: -8, rise: 1.6, len: 4 }); slam(F, 28, { size: 1.1, body: 'impact/explosion_1', blast: 'made/huge_blast_4', suck: .7, mark: 'sky' });
  F.s('scifi/power-up_2', 28.4, { on: 'start', db: -11, len: 1.2 }).s('scifi/zap_2', 29, { db: -5, wet: -10 }).s('scifi/hum_2', 29, { on: 'start', db: -14, loop: true, len: 10.9, rise: 8, fade: .05 }).s('scifi/scan_2', 32, { db: -8 }); for (let b = 32; b < 36; b++) F.s('ui/tick_1', b, { db: -6 }).s('ui/tick_1', b + .5, { db: -12 }); for (let b = 33; b < 36; b++) F.s('ui/error_1', b, { db: -13, len: .3 });
  F.s(rush(7.9), 32, { on: 'start', db: -8, len: 7.9, fade: .03 }).s('real/wind_rush_loop_2', 32, { on: 'start', db: -3, len: 7.9, rise: 7, fade: .05 }).s(engine(2), 35.5, { on: 'start', db: -4, rise: 4, len: 4.4, fade: .05 }); [37, 38, 39].forEach((b, i) => { F.s(crack(), b, { db: -5 }).s('impact/heavy_3', b, { db: 1, sp: .9, wet: -10, mark: 'count' }).s('impact/metal_4', b, { db: -5, wet: -8 }).s(boom(50, .7), b, { db: -2, on: 'start' }).s('show/threat-tick_1', b, { db: -5 }).s('voice/countdown_' + (3 - i), b, { bus: 'vo', db: 1, wet: -12 }); });
}
const dive = [[36, 0], [39.5, -6], [39.9, -20]];
const MOVIES = {
  nuke() {
    const F = new Film(40), S = song(P.nuke.song); F.play(S, P.nuke.drop, 8, 0, 39.9, { cut: [[0, 900], [6, 5200], [7.7, 9000], [7.95, 20000], [16.6, 20000], [17, 700], [21.5, 1600], [21.98, 20000], [35, 20000], [39.8, 500]] }).level([[0, -4], [7.4, -2], [7.5, -16], [7.98, -16], [8, 0], [16.5, 0], [17, -3], [21.6, -3], [21.7, -18], [21.98, -18], [22, 0], ...dive]);
    nukeEffects(F); F.hit(S, 'riser', 8, -8).hit(S, 'drop', 8, -6).hit(S, 'fill', 12, -9).hit(S, 'fill3', 22, -6).hit(S, 'drop', 22, -6).hit(S, 'riser', 40, -4);
    say(F, 'Chat! Chat, watch this!', 3.6); say(F, 'Boom!', 8.35, { db: 1 }); say(F, "Let's go!", 12.4); say(F, 'Watch this!', 19.4, { far: 5200 }); say(F, "Goal!", 22.7, { speed: .8, up: 1.2 }); say(F, 'Oh my God!', 30.2); return F.done('nuke');
  },
  nuke_quick() {
    const F = new Film(20), S = song(P.nuke_quick.song); F.where = f => (f >= 5 && f < 9 ? f - 5 : f >= 24 ? f - 20 : null); F.play(S, P.nuke_quick.drop, 4, 0, 19.9, { cut: [[0, 2500], [2.9, 9000], [3, 20000], [15, 20000], [19.8, 500]] }).level([[0, -3], [2.7, -2], [2.8, -16], [2.98, -16], [3, 0], ...dive.map(([b, d]) => [b - 20, d])]);
    nukeEffects(F); F.hit(S, 'drop', 8, -6).hit(S, 'fill2', 24, -6).hit(S, 'riser', 40, -4); say(F, 'Again!', 5.4); say(F, 'Oh my God!', 30.2); return F.done('nuke_quick');
  },
  god_kit() {
    const F = new Film(18, 1), S = song(P.god_kit.song); F.play(S, P.god_kit.drop, 4, 0, 19, { cut: [[0, 400], [3.4, 3500], [3.95, 20000], [18, 20000]] }).level([[0, -4], [3.4, -2], [3.6, -16], [3.98, -16], [4, 0], [11.3, 0], [11.5, -26], [11.98, -26], [12, 1], [15.5, 0], [17, -3], [18.7, -60]]);
    for (let b = 0; b < 4; b++) F.s(crack(), b, { db: -7 }).s('machine/switch_' + (1 + b), b, { db: -5, wet: -6 }).s(air(.7, 'lamp' + b, 5000, 900), b, { on: 'start', db: -13 }).s('impact/heavy_' + (1 + b), b, { db: -1, sp: .8, wet: -5, mark: 'lamp' }).s('impact/door-slam_1', b, { db: -8, sp: .6 }).s(boom(48, .7), b, { db: -5, on: 'start' }).s('scifi/hum_1', b + .05, { on: 'start', db: -20, len: .9 }); F.hit(S, 'riser', 4, -8).hit(S, 'drop', 4, -8); say(F, 'Suit up!', 2.35, { on: 'start' });
    // boots, leggings, chest, helmet: each one higher and harder
    [4, 5, 6, 7].forEach((b, i) => { F.s('real/whoosh_fast_' + (1 + i % 3), b - .04, { on: 'top', db: -6, sp: .7 }).s(crack(), b, { db: -7 }).s('made/steel_clang_' + (1 + i), b, { db: 1, sp: .66 + .08 * i, wet: -9, duck: 6, hold: .15, mark: 'armour' }).s('impact/metal_' + (1 + i), b, { db: -3, sp: .8 }).s('impact/heavy_' + (2 + i), b, { db: -1, sp: .8 }).s('air/steam_1', b + .05, { on: 'start', db: -13, len: .9, fade: .7 }).s(boom(50, .7, 1.4), b, { db: -1, on: 'start' }).s('machine/ratchet_1', b + .3, { on: 'start', db: -18, len: .4 }); });
    F.s('scifi/power-up_1', 7.5, { on: 'start', db: -7, len: 1.1 }).s('magic/spell_1', 8, { db: -4, wet: -8, mark: 'eyes' }).s(boom(60, .9, .6), 8, { db: -4, on: 'start' }).s('real/chime_shimmer_1', 8, { on: 'start', db: -12, len: 3, fade: 2 });
    // the ball; the hand that catches it; the leap
    say(F, 'Catch!', 9.4); F.s('impact/kick_2', 9.3, { db: 1, wet: -10, duck: 5, mark: 'volley' }).s('impact/kick_1', 9.3, { db: -4, sp: .8 }).s(boom(52, .6), 9.3, { db: -3, on: 'start' }); whoosh(F, 9.7, -4, 2); F.s('made/steel_clang_5', 10, { db: 1, sp: 1.1, wet: -8, duck: 8, mark: 'catch' }).s('impact/heavy_6', 10, { db: 0, sp: .9 }).s('impact/crystal_1', 10, { db: -5 }).s(crack(), 10, { db: -6 }); whoosh(F, 10.9, -4, 1); whoosh(F, 11.75, 0, 3, { sp: .8 });
    slam(F, 12, { size: 1.5, body: 'impact/heavy_1', blast: 'made/huge_blast_5', hz: 41, suck: .5, mark: 'slam' }); F.hit(S, 'drop', 12, -6).s('real/thunder_close_2', 12, { db: 0, len: 5, fade: 3, wet: -12 }).s('impact/stone_1', 12.02, { db: -4, sp: .6 }).s('real/crowd_yay_1', 12.5, { on: 'start', db: -9, len: 4, fade: 2 }); for (let q = 1; q < 5; q++) F.s('real/zap_' + (1 + q % 2), 12 + q * .55, { db: -9, pan: q % 2 ? .5 : -.5 }); say(F, "Let's go!", 12.9, { up: 1.18 });
    F.s('stinger/reverse_1', 15, { on: 'end', db: -10 }).s('magic/heal_1', 15, { on: 'start', db: -4, wet: -10, mark: 'kit' }).s('real/chime_shimmer_2', 15, { on: 'start', db: -8, len: 3.8, fade: 2.5 }).s('made/steel_clang_6', 15, { db: -4, sp: 1.3, wet: -6 }).s('impact/heavy_2', 15, { db: -2, wet: -8 }).s(boom(48, 1.6), 15, { db: -2, on: 'start' }); return F.done('god_kit');
  },
  santa() {
    const F = new Film(50, .5), A = song(P.santa.north), B = song(P.santa.ride), C = song(P.santa.end), D = song(P.santa.home);
    F.play(A, P.santa.northDrop, 8, 0, 20, { cut: [[0, 1400], [6, 6000], [7.9, 20000]] }).play(B, P.santa.rideDrop, 20, 20, 28).play(C, P.santa.endDrop, 28, 28, 42, { cut: [[28, 20000], [34.6, 20000], [35.1, 900], [41.3, 2600], [41.9, 9000]] }).play(D, P.santa.homeDrop, 42, 42, 50.5);
    F.level([[0, 1], [7.4, 0], [7.5, -16], [7.98, -16], [8, -1], [11.3, -1], [11.6, -60], [15.96, -60], [16, -2], [19.4, -2], [19.6, -16], [19.98, -16], [20, 0], [27.4, 0], [27.6, -22], [27.98, -22], [28, 0], [34.6, 0], [35.1, -3], [41.4, -3], [41.5, -22], [41.98, -22], [42, 0], [47, -1], [50, -30]]);
    // the north pole: snow, sleigh bells, a ball
    F.s('real/amb_winter_quiet_loop_1', 0, { on: 'start', db: -16, len: 20, loop: true, fade: 1 }); ring(F, 0, 8, -13); ring(F, 8, 11.5, -17); ring(F, 16, 28, -12); ring(F, 28, 35, -16); F.s('real/hand_bell_1', 0, { db: -12, len: 4, fade: 3, wet: -8 });
    for (const b of [4, 5, 6]) F.s('impact/rubber_1', b, { db: -2, wet: -16, mark: 'juggle' }).s('impact/kick_2', b, { db: -8 }); [6.9, 7.12, 7.34, 7.56].forEach((b, i) => F.s('made/snow_crunch_' + (1 + i), b, { db: -5 }));
    say(F, 'Santa! Catch!', 5.9, { speed: 1.35 }); slam(F, 8, { size: 1.35, body: 'impact/kick_1', blast: 'made/huge_blast_2', hz: 48, suck: .45, mark: 'kick' }); F.hit(A, 'riser', 8, -10).hit(A, 'drop', 8, -8).s('real/thunder_close_3', 8, { db: -6, len: 2.5, fade: 2 }); F.s('comic/slide-whistle_1', 8.6, { on: 'start', db: -22, len: 1.2 }); whoosh(F, 8.9, -5, 4); whoosh(F, 9.93, -2, 1);
    F.s(air(.8, 'glove'), 10, { on: 'start', db: -8 }).s('impact/kick_2', 10, { db: 3, wet: -8, duck: 8, mark: 'catch' }).s('impact/heavy_3', 10, { db: 0, sp: .9 }).s('impact/cloth_1', 10, { db: -2 }).s('impact/rubber_2', 10, { db: -2 }).s(crack(), 10, { db: -7 }).s(boom(52, .9), 10, { db: 0, on: 'start' });
    // he looks down. he breathes in. HE BARKS.
    F.s('real/dog_growl_1', 10.8, { on: 'start', db: -4, sp: .74, len: 1.02, rise: .8, fade: .08 }).s('creature/growl_1', 10.8, { on: 'start', db: -8, sp: .7, len: 1.02, rise: .8, fade: .08 }).s('real/wind_rush_loop_1', 11, { on: 'start', db: -13, len: .8, rise: .7, fade: .05 });
    bark(F, 12, 0); bark(F, 13, 1); bark(F, 14, 2); bark(F, 14.5, 3, 1.5); F.s('made/ice_crack_1', 14.55, { on: 'start', db: -9, len: 1, wet: -10 }).s('real/body_fall_1', 15, { db: 0, wet: -12, mark: 'fall' }).s('impact/body_1', 15, { db: -2, sp: .8 }).s('made/snow_crunch_5', 15, { db: 0, sp: .7 }); say(F, 'Oh my God!', 14.62, { db: 0 }); say(F, 'Did he just bark at me?!', 15.7, { speed: 1.4, wet: -12 }); F.hit(A, 'fill', 16, -7);
    // the lasso, and away
    whoosh(F, 17.5, -5, 5); whoosh(F, 17.95, -4, 6); F.s('impact/cloth_2', 18, { db: 0, mark: 'lasso' }).s('comic/spring_1', 18, { db: -9, len: 1 }).s('impact/heavy_4', 18, { db: -1, wet: -10 }).s(boom(50, .7), 18, { db: -2, on: 'start' }); whoosh(F, 19.4, -4, 2);
    slam(F, 20, { size: 1.2, body: 'impact/heavy_5', blast: 'made/huge_blast_3', suck: .5, mark: 'ride' }); F.hit(B, 'drop', 20, -7).s('real/wind_rush_loop_2', 20, { on: 'start', db: -11, len: 8, rise: .5, fade: .1 }).s('real/dog_bark_big_2', 22, { sp: .8, db: -5, wet: -5 }); [.33, .58, .83, 1.08, 1.33, 1.58, 1.83].forEach((q, i) => F.s('magic/spell_' + (1 + i % 4), 24 + q, { db: -9 + i * .5, sp: .8 + .06 * i, len: .5, pan: i % 2 ? .5 : -.5 }).s('impact/stone_' + (1 + i % 6), 24 + q, { db: -8, sp: .8 }));
    F.s('magic/portal_1', 26, { on: 'start', db: -7, len: 2, rise: 1.6, fade: .05 }).s('stinger/riser_1', 28, { on: 'end', db: -9 });
    // the End: the dragon beside them, and Santa answers
    slam(F, 28, { size: 1.3, body: 'impact/heavy_6', blast: 'made/huge_blast_6', hz: 41, suck: .4, mark: 'through' }); F.s('scifi/teleport_1', 28, { db: -4, wet: -6 }).s('scifi/hum_2', 28.2, { on: 'start', db: -18, loop: true, len: 14, rise: 1, fade: .2 });
    dragon(F, 30, 0); F.s('real/dog_bark_big_1', 31, { sp: .98, db: 6, hp: 900, fx: [['sat', { drive: 10, mix: .6 }]], wet: -8 }).s('real/dog_bark_big_1', 31, { sp: .78, db: 12, fx: [['sat', { drive: 8, mix: .5 }]], wet: -5, duck: 8, mark: 'bark' }).s('real/dog_bark_big_4', 31, { sp: .56, db: -2, lp: 2600 }).s(boom(56, .6), 31, { db: -2, on: 'start' }); for (const b of [32, 33, 34]) F.s('air/whoosh-slow_1', b, { on: 'top', db: -6, sp: .6 });
    // let go: nothing but wind, then the ground
    F.s(rush(6.9), 35.05, { on: 'start', db: -6, fade: .03, len: 6.9 }).s('impact/cloth_3', 35, { db: -1, mark: 'drop' }); whoosh(F, 35.2, -3, 4); F.s('real/wind_rush_loop_1', 35.2, { on: 'start', db: -2, len: 6.75, rise: 5.5, fade: .05, loop: true }).s('stinger/riser-long_1', 41.96, { on: 'end', db: -9 }); for (let b = 36; b < 42; b++) F.s('impact/heavy_3', b, { db: -10 + (b - 36), lp: 300, sp: .6 });
    slam(F, 42, { size: 1.5, body: 'impact/heavy_1', blast: 'made/huge_blast_5', hz: 40, suck: .5, mark: 'land' }); F.hit(D, 'drop', 42, -6).s('real/thunder_close_1', 42, { db: 0, len: 5, fade: 3, wet: -12 }).s('impact/stone_2', 42.02, { db: -3, sp: .6 }).s('made/steel_clang_2', 42, { db: -4, sp: .7, wet: -6 }); dragon(F, 43.4, -2); F.s('stinger/reverse_2', 45, { on: 'end', db: -10 }).s('impact/heavy_2', 45, { db: 0, wet: -7 }).s(boom(46, 1.4), 45, { db: 0, on: 'start' }); return F.done('santa');
  },
  /** The bomb itself, in the world, after the movie: 12 seconds that end the movie's riser. */
  blast() {
    const F = new Film(30); slam(F, 0, { size: 1.6, body: 'impact/explosion_2', blast: 'made/huge_blast_1', hz: 38, suck: 0, mark: 'blast' }); F.s(air(5, 'world', 8000, 500), 0, { on: 'start', db: 0, wet: -8 }).s(air(4, 'world2', 3000, 300), 1.6, { on: 'start', db: -7, rise: .6 }).s('made/huge_blast_2', .3, { db: -3, hp: 300, wet: -8, len: 6, fade: 5 }).s('made/huge_blast_5', 1.2, { db: -7, hp: 250, wet: -8, len: 6, fade: 5, pan: .3 }).s('real/thunder_close_1', 0, { db: 4, len: 8, fade: 6, wet: -8 }).s('made/huge_blast_4', .12, { db: 2, sp: .55, len: 12, fade: 9, wet: -10 }).s('made/huge_blast_6', .5, { db: -2, sp: .45, lp: 900, len: 16, fade: 12 }).s(boom(34, 4, 1.2), .05, { db: -1, on: 'start' }).s(boom(30, 5, .4), 1.6, { db: -9, on: 'start' });
    F.s('real/wind_rush_loop_1', .8, { on: 'start', db: -3, sp: .7, len: 9, rise: 1.6, fade: 6, loop: true }).s('real/thunder_rolling_1', 3, { on: 'start', db: -5, sp: .75, len: 20, fade: 12, wet: -10 }).s('real/thunder_rolling_2', 8, { on: 'start', db: -9, sp: .7, len: 18, fade: 12 }); for (let i = 0; i < 6; i++) F.s('made/debris_shower_' + (1 + i), 2 + i * 1.7, { on: 'start', db: -9 - i * 1.6, sp: .85, len: 5, fade: 3, pan: i % 2 ? .4 : -.4 }); return F.done('blast', -12.5);
  },
};
/** The dragon: three roars on top of each other, two of them far too slow. */
function dragon(F, b, d) { F.s('creature/roar_1', b, { on: 'start', sp: .55, db: 1 + d, wet: -5, len: 2.6, fade: 1.6, duck: 7, hold: .8, mark: 'dragon' }).s('creature/roar_3', b, { on: 'start', sp: .42, db: -2 + d, lp: 2200, len: 3, fade: 2 }).s('creature/snarl_2', b, { on: 'start', sp: .6, db: -6 + d, len: 1.6, fade: 1, wet: -8 }).s(boom(44, 1.6, .5), b, { db: -4 + d, on: 'start' }); }

const want = process.argv.slice(2); for (const [k, f] of Object.entries(MOVIES)) if (!want.length || want.includes(k)) f();
