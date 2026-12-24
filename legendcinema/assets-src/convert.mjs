// GLB (checked by the BioSim engine's validator) -> .lcm, a small mesh the mod uploads as it is:
//   LCM2 (lcm.mjs), made from: 'LCM1', vertex count u32, index count u32, centre and extent (6 f32), then per vertex: 3 x u16 position, 3 x i8 normal, 4 x u8 colour; indices u16/u32. Gzip.
// node convert.mjs <glb dir> <out dir>          BIOSIM=<engine checkout>
import fs from 'node:fs'; import path from 'node:path'; import zlib from 'node:zlib'; import { pathToFileURL } from 'node:url'; import { pack } from './lcm.mjs';
const E = process.env.BIOSIM || 'J:/biosimengine', { readGlb, validateGlb } = await import(pathToFileURL(`${E}/tools/validation/validate.mjs`)), [src, out] = process.argv.slice(2); fs.mkdirSync(out, { recursive: true });
const srgb = x => x <= 0.0031308 ? x * 12.92 : 1.055 * x ** (1 / 2.4) - 0.055, KIND = { fur: 14, lacquer: 105, gold: 118, leather: 45, eye: 110 }; let bad = 0, total = 0;
const nodesOf = J => { const L = [], w = (i, m, name) => { const n = J.nodes[i], s = n.scale || [1, 1, 1], t = n.translation || [0, 0, 0], M = { s: m.s.map((v, k) => v * s[k]), t: m.t.map((v, k) => v + t[k] * m.s[k]) }, N = name || n.name; if (n.mesh !== undefined) L.push([N, J.meshes[n.mesh], M]); (n.children || []).forEach(c => w(c, M, N)); }; J.scenes[0].nodes.forEach(i => w(i, { s: [1, 1, 1], t: [0, 0, 0] }, null)); return L; };
for (const f of fs.readdirSync(src).filter(f => f.endsWith('.glb'))) {
  const buf = fs.readFileSync(path.join(src, f)), P = validateGlb(buf, f, { maxTriangles: 400000, maxSize: 400, minSize: 0.01 }); if (P.length) { bad += P.length; console.log(P.map(p => `PROBLEM ${p}`).join('\n')); }
  const g = readGlb(buf), J = g.json, parts = new Map(); for (const [name, mesh, M] of nodesOf(J)) { if (!parts.has(name)) parts.set(name, []); for (const p of mesh.primitives) parts.get(name).push([p, M]); }
  for (const [name, prims] of parts) {
    const V = [], I = [], seen = new Map();
    for (const [p, M] of prims) {
      const n = (i, k) => { const a = g.get(i), ac = J.accessors[i], T = ac.componentType, q = ac.normalized ? { 5120: 127, 5121: 255, 5122: 32767, 5123: 65535 }[T] || 1 : 1, w = a.length / ac.count; return [a, q, w]; }, [pos, pq] = n(p.attributes.POSITION), [nor, nq] = n(p.attributes.NORMAL), C = p.attributes.COLOR_0 !== undefined ? n(p.attributes.COLOR_0) : null, idx = g.get(p.indices), mat = J.materials?.[p.material]?.name || '', kind = KIND[mat];
      const at = new Map(); for (const i of idx) { if (!at.has(i)) { const c = C ? [0, 1, 2, 3].map(k => k < C[2] ? C[0][i * C[2] + k] / C[1] : 1) : [1, 1, 1, 1], x = [0, 1, 2].map(k => pos[i * 3 + k] / pq * M.s[k] + M.t[k]), nn = [0, 1, 2].map(k => nor[i * 3 + k] / nq), col = kind !== undefined ? [...c.slice(0, 3).map(v => Math.round(255 * srgb(Math.max(0, Math.min(1, v))))), kind] : c.map(v => Math.round(255 * Math.max(0, Math.min(1, v)))), key = [...x.map(v => v.toFixed(4)), ...nn.map(v => v.toFixed(2)), ...col].join(); if (!seen.has(key)) { seen.set(key, V.length); V.push([x, nn, col]); } at.set(i, seen.get(key)); } I.push(at.get(i)); }
    }
    const lo = [1e9, 1e9, 1e9], hi = [-1e9, -1e9, -1e9]; for (const [x] of V) x.forEach((v, k) => { lo[k] = Math.min(lo[k], v); hi[k] = Math.max(hi[k], v); }); const ex = hi.map((h, k) => Math.max(1e-6, h - lo[k])), big = V.length > 65535, b = Buffer.alloc(36 + V.length * 13 + I.length * (big ? 4 : 2)); b.write('LCM1', 0); b.writeUInt32LE(V.length, 4); b.writeUInt32LE(I.length, 8); lo.forEach((v, k) => b.writeFloatLE(v, 12 + k * 4)); ex.forEach((v, k) => b.writeFloatLE(v, 24 + k * 4)); let o = 36;
    for (const [x, nn, c] of V) { x.forEach((v, k) => { b.writeUInt16LE(Math.round((v - lo[k]) / ex[k] * 65535), o); o += 2; }); nn.forEach(v => { b.writeInt8(Math.max(-127, Math.min(127, Math.round(v * 127))), o++); }); c.forEach(v => { b[o++] = v; }); } for (const i of I) { if (big) { b.writeUInt32LE(i, o); o += 4; } else { b.writeUInt16LE(i, o); o += 2; } }
    const z = zlib.gzipSync(pack(b), { level: 9 }); total += z.length; fs.writeFileSync(path.join(out, `${name}.lcm`), z); console.log(`${name.padEnd(20)} ${String(V.length).padStart(7)} points ${String(I.length / 3).padStart(7)} triangles ${(z.length / 1024).toFixed(0).padStart(5)} KB`);
  }
}
fs.writeFileSync(path.join(out, 'index.txt'), fs.readdirSync(out).filter(f => f.endsWith('.lcm')).map(f => f.slice(0, -4)).sort().join('\n') + '\n');
console.log(`${(total / 1048576).toFixed(1)} MB, ${bad} problems`); process.exit(bad ? 1 : 0);
