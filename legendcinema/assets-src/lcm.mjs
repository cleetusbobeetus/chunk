// The .lcm models, half the size: LCM1 (a plain list) -> LCM2 (the same numbers, sorted so that gzip finds more in them; client/Meshes.java reads it).
//   'LCM2', points u32, indices u32, corner and extent (6 f32); then one plane after another: the position's low bytes x y z and high bytes x y z (u16, step from the
//   point before, zigzag), normal x y z and colour r g b a (step from the point before), and the indices: (first unused point - index), low bytes first (2 or 4 planes).
// node lcm.mjs <dir>   packs every LCM1 in a folder, and reads each one back before it is written
import fs from 'node:fs'; import path from 'node:path'; import zlib from 'node:zlib'; import { pathToFileURL } from 'node:url';
export function pack(b) {
  const n = b.readUInt32LE(4), m = b.readUInt32LE(8), big = n > 65535, ix = new Uint32Array(m), io = 36 + n * 13; for (let i = 0; i < m; i++) ix[i] = big ? b.readUInt32LE(io + i * 4) : b.readUInt16LE(io + i * 2);
  const at = new Int32Array(n).fill(-1), order = []; for (const i of ix) if (at[i] < 0) { at[i] = order.length; order.push(i); } const N = order.length, wide = N > 65535, P = wide ? 4 : 2, o = Buffer.alloc(36 + N * 13 + m * P); b.copy(o, 0, 0, 36); o.write('LCM2', 0); o.writeUInt32LE(N, 4);
  for (let k = 0; k < 3; k++) { let was = 0; for (let i = 0; i < N; i++) { const v = b.readUInt16LE(36 + order[i] * 13 + k * 2), d = (v - was) << 16 >> 16, z = (d << 1 ^ d >> 31) & 65535; was = v; o[36 + k * N + i] = z & 255; o[36 + (k + 3) * N + i] = z >> 8; } }
  for (let k = 0; k < 7; k++) { let was = 0; for (let i = 0; i < N; i++) { const v = b[36 + order[i] * 13 + 6 + k]; o[36 + (6 + k) * N + i] = v - was; was = v; } }
  let top = 0; const q = 36 + N * 13; for (let i = 0; i < m; i++) { const j = at[ix[i]], d = top - j; if (j === top) top++; for (let k = 0; k < P; k++) o[q + k * m + i] = d >>> 8 * k; } return o;
}
/** Back to a list of triangles' points, as text a test can compare. */
export function points(b) {
  const two = b.toString('latin1', 0, 4) === 'LCM2', n = b.readUInt32LE(4), m = b.readUInt32LE(8), big = n > 65535, V = Buffer.alloc(n * 13), out = Buffer.alloc(m * 13), P = big ? 4 : 2;
  if (two) { for (let k = 0; k < 3; k++) { let v = 0; for (let i = 0; i < n; i++) { const z = b[36 + k * n + i] | b[36 + (k + 3) * n + i] << 8; v = v + (z >> 1 ^ -(z & 1)) & 65535; V.writeUInt16LE(v, i * 13 + k * 2); } } for (let k = 0; k < 7; k++) { let v = 0; for (let i = 0; i < n; i++) V[i * 13 + 6 + k] = v = v + b[36 + (6 + k) * n + i] & 255; } } else b.copy(V, 0, 36, 36 + n * 13);
  const q = 36 + n * 13; let top = 0; for (let i = 0; i < m; i++) { let j = 0; for (let k = 0; k < P; k++) j += (two ? b[q + k * m + i] : b[q + i * P + k]) * 256 ** k; if (two) { j = top - j; if (j === top) top++; } V.copy(out, i * 13, j * 13, j * 13 + 13); } return Buffer.concat([b.subarray(12, 36), out]);
}
if (import.meta.url === pathToFileURL(process.argv[1] || '').href) {
  const dir = process.argv[2]; let was = 0, now = 0, flat = [0, 0]; for (const f of fs.readdirSync(dir).filter(f => f.endsWith('.lcm'))) { const p = path.join(dir, f), z = fs.readFileSync(p), b = zlib.gunzipSync(z); was += z.length; if (b.toString('latin1', 0, 4) !== 'LCM1') { now += z.length; continue; } const o = pack(b); if (!points(b).equals(points(o))) throw new Error(f + ' does not read back the same'); const y = zlib.gzipSync(o, { level: 9 }); now += y.length; fs.writeFileSync(p, y); flat[0]++; }
  console.log(`${flat[0]} models packed, every one reads back the same: ${(was / 1e6).toFixed(2)} MB -> ${(now / 1e6).toFixed(2)} MB`);
}
