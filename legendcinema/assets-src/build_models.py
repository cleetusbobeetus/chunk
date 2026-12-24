"""LEGEND CINEMA models, made with the BioSim engine's Blender asset factory (J:/biosimengine/tools/blender/biolib.py).
blender -b -t 16 --factory-startup -P build_models.py -- --out <dir> [--only beast,santa]
Metres, y up, facing +z. One pixel of a character is 1/16 m. The alpha of a colour is the material: 0..127 gloss, 128..255 glow."""
import sys, os, math, random
sys.path.insert(0, os.environ.get('BIOSIM', 'J:/biosimengine') + '/tools/blender')
import bpy, numpy as np
from mathutils.bvhtree import BVHTree
from mathutils import Vector
import biolib
A = sys.argv[sys.argv.index('--') + 1:]
OUT = A[A.index('--out') + 1]; ONLY = A[A.index('--only') + 1].split(',') if '--only' in A else None
PX = 1 / 16

def H(h): return np.array([(h >> 16 & 255) / 255, (h >> 8 & 255) / 255, (h & 255) / 255])
def rot(rx=0, ry=0, rz=0):
    cx, sx, cy, sy, cz, sz = math.cos(rx), math.sin(rx), math.cos(ry), math.sin(ry), math.cos(rz), math.sin(rz)
    return np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]]) @ np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]]) @ np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]])

class M:
    """a mesh of loose quads: every quad has its own colour, normals are given, so voxel art stays crisp"""
    def __init__(s, name): s.name = name; s.V, s.N, s.C = [], [], []; s.rng = np.random.default_rng(abs(hash_(name)))
    def quad(s, p, n, c, a=20):
        s.V.append(np.asarray(p, float)); n = np.asarray(n, float); s.N.append(np.broadcast_to(n, (4, 3)) if n.ndim == 1 else n); s.C.append((*np.clip(c, 0, 1), a / 255))
    def box(s, c, size, col, a=20, r=None, R=None, grid=None, paint=None, noise=0.03, skip=''):
        """a rounded box. col: colour or fn; paint(face, u, v) -> colour, (colour, alpha) or None; u, v 0..1 from the lower left seen from outside"""
        c, h = np.asarray(c, float), np.asarray(size, float) / 2; r = min(h) * 0.18 if r is None else min(r, min(h) * 0.99); R = np.eye(3) if R is None else R; col = np.asarray(col, float)
        for f, ax, sg in (('right', 0, 1), ('left', 0, -1), ('top', 1, 1), ('bottom', 1, -1), ('front', 2, 1), ('back', 2, -1)):
            if f in skip: continue
            ua, va = {0: (2, 1), 1: (0, 2), 2: (0, 1)}[ax]; us = {'right': -1, 'left': 1, 'top': 1, 'bottom': 1, 'front': 1, 'back': -1}[f]; vs = {'top': -1, 'bottom': 1}.get(f, 1)
            gu, gv = (grid(f) if callable(grid) else grid or (1, 1)); edge = lambda n, half: np.unique(np.round(np.concatenate([np.linspace(-1, 1, n + 1), [-1 + r / half, 1 - r / half]] if r > 1e-6 else [np.linspace(-1, 1, n + 1)]), 6))
            U, W = edge(gu, h[ua]), edge(gv, h[va]); P = np.zeros((len(W), len(U), 3)); P[..., ax] = sg * h[ax]; P[..., ua] = U[None] * h[ua] * us; P[..., va] = W[:, None] * h[va] * vs
            inner = np.clip(P, -(h - r), h - r); d = P - inner; l = np.linalg.norm(d, axis=-1, keepdims=True); nn = np.where(l > 1e-9, d / np.maximum(l, 1e-9), 0)
            if r > 1e-6: P = inner + nn * r
            else: nn[..., ax] = sg
            P = P @ R.T + c; nn = nn @ R.T
            for i in range(len(W) - 1):
                for j in range(len(U) - 1):
                    u, v = (U[j] + U[j + 1]) / 4 + 0.5, (W[i] + W[i + 1]) / 4 + 0.5; q, al = col, a
                    if paint is not None:
                        t = paint(f, u, v)
                        if t is not None: q, al = t if isinstance(t, tuple) else (t, a)
                    k = 1 + (s.rng.random() - 0.5) * 2 * noise
                    s.quad([P[i, j], P[i, j + 1], P[i + 1, j + 1], P[i + 1, j]], np.array([nn[i, j], nn[i, j + 1], nn[i + 1, j + 1], nn[i + 1, j]]), np.asarray(q) * k, al)
        return s
    def lathe(s, prof, col, a=40, sides=40, c=(0, 0, 0), R=None, arc=(0, 2 * math.pi), smooth=True):
        """(radius, y[, colour[, alpha]]) from low to high, round the y axis; col may be fn(angle, y)"""
        R = np.eye(3) if R is None else R; c = np.asarray(c, float); an = np.linspace(arc[0], arc[1], sides + 1)
        for k in range(len(prof) - 1):
            (r0, y0), (r1, y1) = prof[k][:2], prof[k + 1][:2]; dy, dr = y1 - y0, r1 - r0; L = math.hypot(dy, dr) or 1
            q = prof[k][2] if len(prof[k]) > 2 else col; al = prof[k][3] if len(prof[k]) > 3 else a
            for j in range(sides):
                t0, t1 = an[j], an[j + 1]; f = lambda t, r, y: np.array([math.cos(t) * r, y, math.sin(t) * r]); n = lambda t: np.array([math.cos(t) * dy / L, -dr / L, math.sin(t) * dy / L])
                if r0 < 1e-5 and r1 < 1e-5: continue
                P = np.array([f(t0, r0, y0), f(t0, r1, y1), f(t1, r1, y1), f(t1, r0, y0)]) @ R.T + c; tm = (t0 + t1) / 2; nm = (np.array([n(t0), n(t0), n(t1), n(t1)]) if smooth else np.array([n(tm)] * 4)) @ R.T; qq = q(tm, (y0 + y1) / 2) if callable(q) else q
                if isinstance(qq, tuple): qq, al2 = qq
                else: al2 = al
                s.quad(P, nm, qq, al2)
        return s
    def tube(s, pts, rad, col, a=40, sides=8):
        p, n, b = biolib.frames(pts); rad = np.broadcast_to(rad, (len(p),)); t = np.linspace(0, 2 * np.pi, sides + 1); rings = [np.array([(np.cos(x) * n[k] + np.sin(x) * b[k]) for x in t]) for k in range(len(p))]
        for k in range(len(p) - 1):
            for j in range(sides):
                N4 = np.array([rings[k][j], rings[k][j + 1], rings[k + 1][j + 1], rings[k + 1][j]]); P = np.array([p[k] + N4[0] * rad[k], p[k] + N4[1] * rad[k], p[k + 1] + N4[2] * rad[k + 1], p[k + 1] + N4[3] * rad[k + 1]]); s.quad(P, N4, col, a)
        return s
    def sphere(s, c, r, col, a=40, n=24, sq=(1, 1, 1)):
        c = np.asarray(c, float); sq = np.asarray(sq, float); m = n // 2; f = lambda i, j: np.array([math.sin(math.pi * i / m) * math.cos(2 * math.pi * j / n), -math.cos(math.pi * i / m), math.sin(math.pi * i / m) * math.sin(2 * math.pi * j / n)])
        for i in range(m):
            for j in range(n):
                D = np.array([f(i, j), f(i + 1, j), f(i + 1, j + 1), f(i, j + 1)]); q = col(D.mean(0) / np.linalg.norm(D.mean(0))) if callable(col) else col; al = a
                if isinstance(q, tuple): q, al = q
                N4 = D / sq; N4 /= np.linalg.norm(N4, axis=1)[:, None]; s.quad(c + D * r * sq, N4, q, al)
        return s
    def add(s, o, c=(0, 0, 0), R=None, k=1.0, tint=None):
        R = np.eye(3) if R is None else R
        for v, n, q in zip(o.V, o.N, o.C): s.V.append(v * k @ R.T + np.asarray(c)); s.N.append(n @ R.T); s.C.append(q if tint is None else (*(np.array(q[:3]) * tint), q[3]))
        return s
    def orient(s):
        V, N = np.array(s.V), np.array(s.N); g = np.cross(V[:, 2] - V[:, 0], V[:, 3] - V[:, 1]); bad = (g * N.sum(1)).sum(1) < 0
        for i in np.nonzero(bad)[0]: s.V[i] = s.V[i][::-1]; s.N[i] = np.asarray(s.N[i])[::-1]
    def ao(s, dist=1.0, rays=28, strength=0.75, ground=None):
        """ambient shadow, traced: how much of the sky each corner sees within dist"""
        s.orient(); V = np.array(s.V).reshape(-1, 3); N = np.array(s.N).reshape(-1, 3); F = np.arange(len(V)).reshape(-1, 4); vv, ff = V.tolist(), F.tolist()
        if ground is not None: b = len(vv); lo, hi = V.min(0) - 5, V.max(0) + 5; vv += [[lo[0], ground, lo[2]], [hi[0], ground, lo[2]], [hi[0], ground, hi[2]], [lo[0], ground, hi[2]]]; ff.append([b, b + 1, b + 2, b + 3])
        T = BVHTree.FromPolygons(vv, ff); g = np.random.default_rng(7); D = g.normal(size=(rays, 3)); D /= np.linalg.norm(D, axis=1)[:, None]; key = {}; out = np.ones(len(V))
        cen = V.reshape(-1, 4, 3).mean(1).repeat(4, 0)
        for i in range(len(V)):
            p = V[i] + (cen[i] - V[i]) * 0.06; k = tuple(np.round(np.concatenate([p, N[i]]), 3)); h = key.get(k)
            if h is None:
                o = Vector(p + N[i] * 0.004 * max(1, dist)); w = t = 0
                for d in D:
                    e = d + N[i] * 1.02; l = math.sqrt(e @ e); e = e / l; q = T.ray_cast(o, Vector(e), dist); t += 1
                    if q[0] is not None: w += (1 - q[3] / dist) ** 0.7
                h = key[k] = 1 - strength * w / t
            out[i] = h
        s.A = out.reshape(-1, 4); return s
    @staticmethod
    def faces(V):
        """quads; one whose two corners are the same point (the tip of a cone, a ball's triangles) is a triangle"""
        F = []
        for q in range(0, len(V), 4):
            keep = [q + k for k in range(4) if np.abs(V[q + k] - V[q + (k + 1) % 4]).max() > 1e-6]
            if len(keep) > 2: F.append(keep)
        return F
    def save(s):
        s.orient(); V = np.array(s.V).reshape(-1, 3); N = np.array(s.N).reshape(-1, 3); N /= np.maximum(np.linalg.norm(N, axis=1), 1e-9)[:, None]; C = np.repeat(np.array(s.C), 4, 0); ao = getattr(s, 'A', None)
        if ao is not None: glow = C[:, 3:] > 0.5; C[:, :3] = np.where(glow, C[:, :3], C[:, :3] * ao.reshape(-1, 1))
        biolib.reset(); me = bpy.data.meshes.new(s.name); me.from_pydata(V.tolist(), [], s.faces(V)); o = bpy.data.objects.new(s.name, me); bpy.context.scene.collection.objects.link(o); me.materials.append(biolib.material('paint'))
        me.normals_split_custom_set_from_vertices(N.tolist()); at = me.color_attributes.new('Color', 'FLOAT_COLOR', 'POINT'); at.data.foreach_set('color', C.astype(np.float32).ravel()); me.color_attributes.active_color = at; me.color_attributes.render_color_index = 0
        os.makedirs(OUT, exist_ok=True)
        bpy.ops.export_scene.gltf(filepath=f'{OUT}/{s.name}.glb', export_format='GLB', export_yup=False, export_normals=True, export_materials='EXPORT', export_vertex_color='ACTIVE', export_all_vertex_colors=True, export_animations=False, export_cameras=False, export_lights=False)
        print(f'MODEL {s.name} {len(s.V) * 2} triangles', flush=True)
def hash_(t):
    h = 7
    for ch in t: h = (h * 31 + ord(ch)) % 1000003
    return h
def art(rows, key):
    """pixel art by rows, top first -> paint(u, v)"""
    h, w = len(rows), len(rows[0])
    def f(u, v): return key.get(rows[min(h - 1, int((1 - v) * h))][min(w - 1, int(u * w))])
    return f

# ================================================================== SPEEDY (the owner's kit: speedy_turnaround_sheet.jpg and the palette in CHARACTER_SHEET.md)
SKIN, SKIN2, HAIR, HAIR2 = H(0x9B6543), H(0x7E4F30), H(0x231C18), H(0x3A2E27); RED, RED2, GREEN, GREEN2, GOLD, GOLD2 = H(0xC82626), H(0x9A1B1B), H(0x1B5E43), H(0x123F2D), H(0xE0B44C), H(0xB5892E); SHORT, SHORT2, WHITE, WHITE2, SHOE = H(0x26282D), H(0x15171A), H(0xE8ECEF), H(0xBFC7CE), H(0xD32F2F)
# ================================================================== THE HOST: our MR. BEAST knock-off (owner, 2026-12-24). A cartoon with his name on the shirt; no real logo, no photo, no copied voice
FONT = {'B': ('1110', '1001', '1001', '1110', '1001', '1001', '1110'), 'E': ('1111', '1000', '1000', '1110', '1000', '1000', '1111'), 'A': ('0110', '1001', '1001', '1111', '1001', '1001', '1001'), 'S': ('0111', '1000', '1000', '0110', '0001', '0001', '1110'),
        'T': ('11111', '00100', '00100', '00100', '00100', '00100', '00100'), 'M': ('10001', '11011', '10101', '10101', '10001', '10001', '10001'), 'R': ('1110', '1001', '1001', '1110', '1010', '1001', '1001'), '.': ('0', '0', '0', '0', '0', '0', '1'), 'L': ('1000', '1000', '1000', '1000', '1000', '1000', '1111'), 'I': ('1', '1', '1', '1', '1', '1', '1'), 'V': ('10001', '10001', '10001', '10001', '01010', '01010', '00100'), '$': ('0010', '0111', '1010', '0110', '0101', '1110', '0100'), ' ': ('0', '0', '0', '0', '0', '0', '0')}
def write(m, text, c, w, h, depth, col, a=60, R=None, fat=1.12):
    """block letters, w wide and h high in all, their middle at c, readable from +z (turned by R)"""
    R = np.eye(3) if R is None else R; cols = sum(len(FONT[t][0]) + 1 for t in text) - 1; u, v = w / cols, h / 7; x = 0
    for t in text:
        for r_, row in enumerate(FONT[t]):
            for k, on in enumerate(row):
                if on == '1': m.box(np.asarray(c, float) + R @ np.array([(x + k + .5) * u - w / 2, h / 2 - (r_ + .5) * v, 0]), (u * fat, v * fat, depth), col, a, r=0, R=R, noise=0)
        x += len(FONT[t][0]) + 1
    return m
TEE, TEE2, JEAN, JEAN2, BSKIN, BSKIN2, BHAIR, BHAIR2, BEARD = H(0x14A3F2), H(0x0C7CC4), H(0x23262E), H(0x15171D), H(0xE9B795), H(0xC98F6C), H(0x5B3820), H(0x7A4E2D), H(0x6B4529)
def beast():
    m = M('beast_head'); r = random.Random(21)
    def face(f, u, v):
        if f in ('left', 'right'):
            z = u if f == 'left' else 1 - u
            if v > .80 or (z < .56 and v > .36) or (z < .74 and v > .62): return BHAIR * (.88 + .24 * r.random())
            if v < .30 and z > .42 or (.60 < z < .74 and v < .62): return BEARD * (.88 + .24 * r.random())
            return BSKIN
        if f == 'back': return BHAIR * (.86 + .28 * r.random()) if v > .20 else BSKIN2
        if f == 'top': return BHAIR
        if f == 'bottom': return BEARD * .8
        if v > .90: return BHAIR
        if v < .16 or (v < .34 and abs(u - .5) > .33): return BEARD * (.88 + .24 * r.random())
        return BSKIN * (1.04 - .10 * abs(u - .5) * 2)
    m.box((0, 4 * PX, 0), (8 * PX, 8 * PX, 8 * PX), BSKIN, 34, grid=(16, 16), paint=face, r=.4 * PX, noise=.022)
    for sx in (-1, 1): m.box((sx * 4.3 * PX, 3.7 * PX, .1 * PX), (.8 * PX, 2.1 * PX, 1.5 * PX), BSKIN * .96, 34); m.box((sx * 4.05 * PX, 1.5 * PX, 2.0 * PX), (.35 * PX, 2.6 * PX, 3.4 * PX), BEARD, 14, noise=.12, grid=(5, 4))
    # the beard: a rim round the jaw and a moustache, so the mouth stays free
    m.box((0, .10 * PX, 3.6 * PX), (6.6 * PX, .9 * PX, 1.6 * PX), BEARD, 14, noise=.12, grid=(9, 2))
    for sx in (-1, 1): m.box((sx * 3.15 * PX, 1.35 * PX, 3.95 * PX), (1.3 * PX, 2.6 * PX, .7 * PX), BEARD, 14, noise=.12, grid=(3, 5)); m.box((sx * 1.0 * PX, 3.16 * PX, 4.22 * PX), (2.1 * PX, .55 * PX, .42 * PX), BEARD, 14, noise=.12, grid=(5, 1), R=rot(0, 0, -sx * .10))
    # hair: short at the sides, a thick wave swept up and back in front
    m.box((0, 7.9 * PX, -.4 * PX), (8.6 * PX, 1.5 * PX, 8.0 * PX), BHAIR, 18, noise=.10, grid=(9, 1))
    for i in range(9):
        x = (-3.6 + i * .9) * PX
        for k in range(5):
            q = k / 4; m.box((x + r.uniform(-.1, .1) * PX, (8.5 + 1.75 * math.sin(math.pi * (.62 - .42 * q)) + r.uniform(-.15, .2)) * PX, (3.7 - 6.4 * q) * PX), (1.02 * PX, 1.5 * PX, 1.95 * PX), BHAIR + (BHAIR2 - BHAIR) * r.random() * (1 - .5 * q), 40, R=rot(-.55 + .45 * q + r.uniform(-.06, .06), r.uniform(-.1, .1), (x / PX) * -.03), noise=.08)
    m.box((0, 3.75 * PX, 4.25 * PX), (1.35 * PX, 1.35 * PX, .8 * PX), BSKIN * .95, 36)
    for sx in (-1, 1):
        m.box((sx * 1.95 * PX, 5.0 * PX, 4.02 * PX), (1.9 * PX, 1.25 * PX, .16 * PX), H(0xF8F8F4), 90, noise=0); m.box((sx * 1.70 * PX, 5.0 * PX, 4.09 * PX), (.95 * PX, 1.2 * PX, .14 * PX), H(0x3E7FB8), 100, noise=0); m.box((sx * 1.70 * PX, 4.97 * PX, 4.13 * PX), (.5 * PX, .62 * PX, .12 * PX), H(0x070504), 120, noise=0); m.box((sx * 1.70 * PX + .25 * PX, 5.32 * PX, 4.18 * PX), (.28 * PX, .28 * PX, .08 * PX), H(0xFFFFFF), 200, noise=0)
    m.ao(.16, 32, .8).save()
    b = M('beast_brow'); b.box((0, 0, 0), (2.4 * PX, .62 * PX, .42 * PX), BHAIR * .85, 14, noise=.12, grid=(5, 1)); b.save()
    MO, TO, TE = H(0x35090B), H(0xB5494C), H(0xF9F9F5)
    g = M('beast_mouth_grin'); g.box((0, 1.85 * PX, 4.0 * PX), (4.2 * PX, 1.7 * PX, .16 * PX), MO, 30, noise=0); g.box((0, 2.15 * PX, 4.1 * PX), (3.9 * PX, .95 * PX, .14 * PX), TE, 110, noise=0, grid=(8, 1)); g.save()
    g = M('beast_mouth_shout'); g.box((0, 1.75 * PX, 4.0 * PX), (4.0 * PX, 2.3 * PX, .16 * PX), MO, 30, noise=0); g.box((0, 2.65 * PX, 4.1 * PX), (3.6 * PX, .6 * PX, .14 * PX), TE, 110, noise=0, grid=(8, 1)); g.box((0, 1.1 * PX, 4.1 * PX), (2.4 * PX, .7 * PX, .16 * PX), TO, 80, noise=0); g.save()
    g = M('beast_mouth_gasp'); g.box((0, 1.75 * PX, 4.0 * PX), (1.6 * PX, 1.9 * PX, .18 * PX), MO, 30, noise=0); g.box((0, 2.5 * PX, 4.1 * PX), (1.1 * PX, .3 * PX, .12 * PX), TE, 100, noise=0); g.save()
    g = M('beast_mouth_flat')
    for i in range(7): g.box(((i - 3) * .55 * PX, (1.8 + .22 * (i % 2)) * PX, 4.05 * PX), (.62 * PX, .34 * PX, .16 * PX), MO, 30, noise=0)
    g.save()
    m = M('beast_body'); m.box((0, 6 * PX, 0), (8 * PX, 12 * PX, 4 * PX), TEE, 26, grid=lambda f: (8, 12) if f in ('front', 'back') else (4, 12) if f in ('left', 'right') else (8, 4), r=.35 * PX, noise=.02, paint=lambda f, u, v: JEAN if v < .05 and f != 'top' else BSKIN if f == 'front' and v > .955 and .36 < u < .64 else TEE2 if v < .09 and f not in ('top', 'bottom') else TEE); m.box((0, 12 * PX, 0), (4.4 * PX, .5 * PX, 3.3 * PX), TEE2, 20)
    for sg, R in ((1, np.eye(3)), (-1, rot(0, math.pi, 0))):      # MR. BEAST, chest and back
        write(m, 'MR.', (0, 9.55 * PX, sg * 2.03 * PX), 3.5 * PX, 1.9 * PX, .16 * PX, H(0xFFFFFF), 120, R); write(m, 'BEAST', (0, 6.35 * PX, sg * 2.03 * PX), 7.3 * PX, 3.6 * PX, .16 * PX, H(0xFFFFFF), 120, R, 1.22)
    m.ao(.10, 16, .4).save()
    a = M('beast_uarm'); a.box((0, -2.2 * PX, 0), (4.35 * PX, 4.6 * PX, 4.35 * PX), TEE, 26, grid=(6, 8), r=.35 * PX, paint=lambda f, u, v: H(0xFFFFFF) if v < .13 and f not in ('top', 'bottom') else TEE); a.box((0, -5.1 * PX, 0), (3.8 * PX, 2.2 * PX, 3.8 * PX), BSKIN, 34, grid=(4, 2)); a.ao(.12, 20, .6).save()
    a = M('beast_farm'); a.box((0, -3.0 * PX, 0), (3.75 * PX, 6.6 * PX, 3.75 * PX), BSKIN, 34, grid=(6, 9), r=.4 * PX, noise=.02); a.box((0, -3.9 * PX, 0), (3.95 * PX, .7 * PX, 3.95 * PX), H(0x15171D), 90); a.save()
    l = M('beast_uleg'); l.box((0, -3.0 * PX, 0), (4.15 * PX, 6.2 * PX, 4.2 * PX), JEAN, 22, grid=(6, 8), r=.35 * PX, noise=.05); l.ao(.12, 16, .5).save()
    l = M('beast_lleg'); l.box((0, -2.0 * PX, 0), (4.0 * PX, 4.8 * PX, 4.05 * PX), JEAN, 22, grid=(6, 8), r=.3 * PX, noise=.05, paint=lambda f, u, v: JEAN2 if v < .10 else JEAN); l.box((0, -5.72 * PX, .75 * PX), (4.5 * PX, .65 * PX, 6.0 * PX), H(0xFFFFFF), 50); l.box((0, -4.8 * PX, .5 * PX), (4.3 * PX, 1.5 * PX, 5.2 * PX), H(0xF4F6F8), 60); l.box((0, -4.4 * PX, 2.3 * PX), (2.2 * PX, .5 * PX, 1.7 * PX), TEE, 60); l.ao(.12, 20, .6).save()
CYAN, PINK = H(0x18B6FF), H(0xFF3C96)
def show():
    """his live show: the stage, the giant screen, the nuke he bought, a button far too big, stacks of money"""
    m = M('showstage'); DK = H(0x1C2130); r = random.Random(4)
    m.lathe([(9.0, 0), (9.0, .28, H(0x2A3044)), (8.4, .30, H(0x2A3044)), (8.4, .62, DK), (0, .62)], DK, 90, 72)
    for y, q, c in ((.14, 9.03, CYAN), (.46, 8.43, PINK)): m.lathe([(q, y - .07), (q, y + .07)], c, 250, 72)
    for k in range(3): m.lathe([(7.4 - k * 2.0, .628), (7.22 - k * 2.0, .628)], (CYAN, PINK, CYAN)[k], 235, 64)
    m.lathe([(2.3, .62), (2.3, .80), (0, .80)], H(0x3A4056), 80, 40, c=(3.4, 0, -3.2)); m.lathe([(2.33, .66), (2.33, .76)], H(0xFFC93C), 245, 40, c=(3.4, 0, -3.2))      # the launch pad
    m.ao(1.2, 14, .5).save()
    m = M('showbutton'); m.lathe([(.62, 0), (.62, .10), (.40, .16), (.34, .74), (.52, .80), (.56, .92), (.50, .96), (0, .96)], H(0xC9CFD8), 110, 36); m.lathe([(.57, .84), (.57, .90)], H(0xFFC93C), 245, 36); m.ao(.5, 16, .5).save()
    m = M('showbutton_top'); m.lathe([(.42, 0), (.42, .12), (.36, .20), (.20, .25), (0, .26)], H(0xFF1E1E), 190, 36); m.save()
    m = M('showscreen'); m.box((0, 0, 0), (19, 13.4, .8), H(0x10131C), 60, r=.1); m.box((0, 0, .42), (18.2, 12.6, .06), H(0x0A2A66), 128, r=0, grid=(26, 18), noise=.10, paint=lambda f, u, v: H(0x0A3C9C) * (.55 + .75 * v) + PINK * .16 * (1 - v) if f == 'front' else None)
    write(m, 'MR.', (-1.6, 4.0, .55), 5.6, 3.0, .16, H(0xFFFFFF), 190); write(m, 'BEAST', (0, -.25, .55), 15.6, 4.6, .20, H(0xFFFFFF), 190, None, 1.2)
    m.box((0, -4.7, .50), (6.4, 2.2, .12), H(0xF01428), 235, r=0, noise=0); write(m, 'LIVE', (.55, -4.7, .62), 4.0, 1.35, .10, H(0xFFFFFF), 245); m.sphere((-2.45, -4.7, .6), .34, H(0xFFFFFF), 245, 14)
    for i in range(38):
        t = i / 38; x, y = (-9.3 + t * 2 * 18.6, 6.5) if t < .5 else (9.3 - (t - .5) * 2 * 18.6, -6.5); m.box((x, y, .5), (.26, .26, .2), H(0xFFE08A), 250, r=.05, noise=0)
    for sx in (-1, 1): m.box((sx * 8.2, -11.5, -.3), (.7, 10, .7), H(0x59606C), 90, r=.05)
    m.save()
    m = M('bnuke'); WH = H(0xF4F6F8); BK = H(0x14161C)      # 11.4 high, stands on its fins at y 0
    def skin(t, y):
        a = int(t / (2 * math.pi) * 32) % 32
        if y < 1.0: return BK
        if 1.0 < y < 1.5 or 7.5 < y < 7.9: return H(0xFFC93C) if (a + int(y * 4)) % 4 < 2 else BK
        return PINK if y > 9.3 else CYAN if 7.9 < y else WH
    pr = [(.70, .2), (.98, .6), (1.12, 1.0), (1.22, 1.5)] + [(1.25, 1.5 + .5 * k) for k in range(1, 13)] + [(1.23, 7.9), (1.16, 8.6), (1.02, 9.3), (.80, 10.0), (.50, 10.7), (.20, 11.2), (0, 11.4)]
    m.lathe([(a, b, skin) for a, b in pr], WH, 105, 48); m.lathe([(.0, .22), (.70, .2)], BK, 50, 30); m.lathe([(.62, -.55), (.38, .05), (.38, .3)], H(0x6A707A), 120, 28); m.lathe([(.36, .05), (.58, -.53)], H(0xFFB060), 170, 28)
    for k in range(4): R = rot(0, k * math.pi / 2 + math.pi / 4, 0); m.box(R @ np.array([1.75, 1.35, 0]), (1.5, 2.3, .16), PINK, 90, R=R, r=.05); m.box(R @ np.array([2.35, .55, 0]), (.7, 1.5, .18), CYAN, 90, R=R, r=.05)
    for f in (0, math.pi):      # BEAST down its side, and the sign everybody knows
        R = rot(0, f, 0)
        for i, ch in enumerate('BEAST'):
            for r_, row in enumerate(FONT[ch]):
                for k, on in enumerate(row):
                    if on == '1': x = (k - (len(row) - 1) / 2) * .27; a = x / 1.25; m.box(R @ np.array([math.sin(a) * 1.25, 6.95 - i * 1.13 - r_ * .135, math.cos(a) * 1.25]), (.30, .155, .07), BK, 60, R=R @ rot(0, a, 0), r=0, noise=0)
        c = R @ np.array([0, 8.6, 1.13]); RR = R @ rot(-.10, 0, 0); m.add(disc_(.52, H(0xFFD21E)), c, RR)
        for q in range(3):
            for j in range(6): t0, t1 = [math.pi / 2 + q * 2 * math.pi / 3 + (j + e - 3) * math.pi / 18 for e in (0, 1)]; m.quad([c + RR @ np.array([math.cos(t) * d, math.sin(t) * d, .05]) for t, d in ((t0, .14), (t0, .43), (t1, .43), (t1, .14))], RR @ np.array([0, 0, 1.0]), BK, 60)
        m.add(disc_(.085, BK), c + RR @ np.array([0, 0, .05]), RR)
    m.ao(.8, 18, .5).save()
    m = M('cash')
    for i in range(3):
        for j in range(2):
            for k in range(4 - i): m.box(((i - 1) * .62 + r.uniform(-.03, .03), .11 + k * .22, (j - .5) * .36), (.58, .20, .32), H(0x3FA65A) * r.uniform(.85, 1.1), 20, r=.01, grid=(1, 4), noise=.12, R=rot(0, r.uniform(-.08, .08), 0)); m.box(((i - 1) * .62, .11 + k * .22, (j - .5) * .36), (.14, .215, .335), H(0xF3EBC8), 30, r=0)
    m.ao(.5, 14, .6).save()
    m = M('wad')            # one brick of money, for kicking
    for k in range(4): m.box((r.uniform(-.012, .012), (k - 1.5) * .062, 0), (.46, .056, .25), H(0x3FA65A) * r.uniform(.85, 1.1), 24, r=.006, grid=(4, 2), noise=.12)
    m.box((0, 0, 0), (.12, .262, .262), H(0xF3EBC8), 40, r=0); m.ao(.3, 14, .5).save()
def disc_(q, col):
    d = M('disc'); d.lathe([(q, -.03), (q, .03), (0, .031)], col, 90, 28, R=rot(math.pi / 2, 0, 0)); return d

# ================================================================== JENNY (our own Jenny Companion: brown hair, the pink flower, a striped jumper, black trousers)
def jenny():
    r = random.Random(11); SK, SK2, HR, HR2, KN, KN2, TR, SO = H(0xE3B08C), H(0xC48D6B), H(0x5A3418), H(0x7A4A24), H(0x5B2C82), H(0x42205F), H(0x1B1B20), H(0x7A48A8); hair = lambda: (HR if r.random() < .6 else HR2) * r.uniform(.85, 1.12)
    m = M('jenny_head')
    def face(f, u, v):
        if f == 'front':
            if (abs(u - .16) < .09 or abs(u - .84) < .09) and .26 < v < .40: return H(0xE88A86)
            return SK if v < .84 else HR
        return SK2 if f == 'bottom' else hair() if f != 'bottom' else SK2
    m.box((0, 4 * PX, 0), (8 * PX, 8 * PX, 8 * PX), SK, 34, grid=(16, 16), paint=face, r=.3 * PX, noise=.02)
    for i in range(9):      # locks: over the brow, down both sides and down the back
        x = (-3.9 + i * .975) * PX; m.box((x, (7.3 + .25 * abs(i - 4) * -.6) * PX, 4.25 * PX), (1.0 * PX, (1.5 + .35 * abs(i - 4)) * PX, .7 * PX), hair(), 30, noise=.08)
    for sx in (-1, 1):
        for k in range(6): h = r.uniform(8.6, 9.8); m.box((sx * 4.35 * PX, (8.3 - h / 2) * PX, (3.6 - k * 1.5) * PX), (.85 * PX, h * PX, 1.5 * PX), hair(), 30, noise=.08)
    for k in range(8): h = r.uniform(10.4, 12); m.box(((-3.7 + k * 1.06) * PX, (8.3 - h / 2) * PX, -4.35 * PX), (1.1 * PX, h * PX, .9 * PX), hair(), 30, noise=.08)
    m.box((0, 8.25 * PX, 0), (8.9 * PX, .8 * PX, 9.2 * PX), HR, 30, noise=.12, grid=(9, 1))
    for sx in (-1, 1):      # happy shut eyes, brows
        for dx, dy in ((-.8, -.25), (-.4, .05), (0, .18), (.4, .05), (.8, -.25)): m.box(((sx * 1.95 + dx) * PX, (3.9 + dy) * PX, 4.06 * PX), (.5 * PX, .34 * PX, .16 * PX), H(0x2A1710), 30, noise=0)
        m.box((sx * 1.95 * PX, 5.35 * PX, 4.05 * PX), (1.7 * PX, .32 * PX, .16 * PX), HR, 20, noise=0)
    m.box((0, 1.65 * PX, 4.03 * PX), (2.3 * PX, 1.3 * PX, .16 * PX), H(0x6A1220), 40, noise=0); m.box((0, 2.12 * PX, 4.10 * PX), (1.9 * PX, .4 * PX, .12 * PX), H(0xF7F7F2), 100, noise=0); m.box((0, 1.2 * PX, 4.10 * PX), (1.2 * PX, .4 * PX, .12 * PX), H(0xE0707A), 60, noise=0)
    for k in range(6): a = k / 6 * 2 * math.pi; m.box(((-3.7 + 1.25 * math.cos(a)) * PX, (7.3 + 1.25 * math.sin(a)) * PX, 4.8 * PX), (1.2 * PX, 1.2 * PX, .6 * PX), H(0xD8379A) * r.uniform(.9, 1.15), 50, noise=0)
    m.box((-3.7 * PX, 7.3 * PX, 5.05 * PX), (1.3 * PX, 1.3 * PX, .6 * PX), H(0xF2C230), 70, noise=0); m.ao(.16, 28, .8).save()
    knit = lambda f, u, v: (KN if int(v * 6) % 2 else KN2) * (.95 + .1 * (int(u * 24) % 2))
    b = M('jenny_body'); b.box((0, 6 * PX, 0), (8 * PX, 12 * PX, 4 * PX), KN, 18, grid=lambda f: (24, 24) if f in ('front', 'back') else (12, 24) if f in ('left', 'right') else (8, 4), paint=lambda f, u, v: TR if v < .05 and f not in ('top', 'bottom') else knit(f, u, v), r=.35 * PX, noise=.02); b.box((0, 12 * PX, 0), (4.8 * PX, .7 * PX, 3.6 * PX), KN2, 18); b.box((0, 12.45 * PX, 0), (3.4 * PX, .5 * PX, 3 * PX), SK, 34); b.ao(.16, 24, .6).save()
    a = M('jenny_uarm'); a.box((0, -2.4 * PX, 0), (3.6 * PX, 5.0 * PX, 4.2 * PX), KN, 18, grid=(12, 12), paint=knit, r=.35 * PX); a.box((0, -5.3 * PX, 0), (3.5 * PX, 1.8 * PX, 4.0 * PX), KN, 18); a.ao(.12, 20, .6).save()
    a = M('jenny_farm'); a.box((0, -1.9 * PX, 0), (3.6 * PX, 4.4 * PX, 4.2 * PX), KN, 18, grid=(12, 12), paint=knit, r=.35 * PX); a.box((0, -5.0 * PX, 0), (3.0 * PX, 2.2 * PX, 3.4 * PX), SK, 34, r=.4 * PX); a.save()
    l = M('jenny_uleg'); l.box((0, -2.7 * PX, 0), (3.95 * PX, 5.6 * PX, 3.95 * PX), TR, 22, r=.3 * PX, noise=.03); l.box((0, -5.7 * PX, 0), (3.8 * PX, 1.6 * PX, 3.8 * PX), TR, 22); l.ao(.12, 20, .6).save()
    l = M('jenny_lleg'); l.box((0, -1.9 * PX, 0), (3.85 * PX, 4.4 * PX, 3.85 * PX), TR, 22, r=.3 * PX, noise=.03); l.box((0, -4.9 * PX, .35 * PX), (4.3 * PX, 1.9 * PX, 5.0 * PX), H(0x15151A), 60, r=.3 * PX); l.box((0, -5.75 * PX, .4 * PX), (4.5 * PX, .55 * PX, 5.3 * PX), SO, 50); l.save()

def ico():
    p = (1 + 5 ** 0.5) / 2; V = np.array([(0, s, t * p) for s in (-1, 1) for t in (-1, 1)] + [(s, t * p, 0) for s in (-1, 1) for t in (-1, 1)] + [(t * p, 0, s) for s in (-1, 1) for t in (-1, 1)]); return V / np.linalg.norm(V[0])
def ball():
    I = ico()
    def tri(depth):
        T = [(I[a], I[b], I[c]) for a in range(12) for b in range(a + 1, 12) for c in range(b + 1, 12) if all(abs(np.linalg.norm(I[x] - I[y]) - 1.0515) < 0.01 for x, y in ((a, b), (b, c), (a, c)))]
        for _ in range(depth): T = [t for a, b, c in T for ab, bc, ca in [[(x + y) / np.linalg.norm(x + y) for x, y in ((a, b), (b, c), (c, a))]] for t in ((a, ab, ca), (ab, b, bc), (ca, bc, c), (ab, bc, ca))]
        return T
    F20 = [np.mean(t, 0) / np.linalg.norm(np.mean(t, 0)) for t in tri(0)]
    def make(name, white, black, seam, sa, wa, k):
        m = M(name)
        for a, b, c in tri(5):
            d = np.mean((a, b, c), 0); d /= np.linalg.norm(d); p = np.sort(I @ d)[::-1]; h = np.sort(np.array(F20) @ d)[::-1]; pent = p[0] > 0.9365; edge = abs(p[0] - 0.9365) < 0.006 or (not pent and abs(h[0] - h[1]) < 0.012)
            q, al = (seam, sa) if edge else (black, 80) if pent else (white, wa); dent = [1 - 0.012 * edge] * 3
            V = [a * k * dent[0], b * k * dent[1], c * k * dent[2]]; m.quad([V[0], V[1], V[2], V[2]], np.array([a, b, c, c]), q, al)
        m.save()
    make('ball', H(0xF2F4F6), H(0x15161A), H(0x8A8F97), 30, 85, 0.22)
    make('warball', H(0xE2B23C), H(0x7E1414), H(0xFF5A1E), 250, 110, 1.0)

# ================================================================== SANTA (ours, in the same style as the host)
def santa():
    COAT, COAT2, FUR, FUR2, FACE, CHEEK, BEARD, BLK = H(0xB81426), H(0x8E0E1D), H(0xF3F0EA), H(0xD9D6D2), H(0xE8B08E), H(0xD87464), H(0xF6F4F0), H(0x17171B); r = random.Random(3)
    fur = lambda m, c, s: [m.box((c[0] + r.uniform(-.5, .5) * s[0] * 0.92, c[1] + r.uniform(-.3, .3) * s[1], c[2] + r.uniform(-.5, .5) * s[2] * 0.92), (1.3 * PX,) * 3, FUR * r.uniform(0.92, 1.02), 10, R=rot(r.random(), r.random(), r.random())) for _ in range(int(s[0] * s[2] / PX ** 2 * 0.9))]
    m = M('santa_head')
    m.box((0, 4 * PX, 0), (8 * PX, 8 * PX, 8 * PX), FACE, 34, grid=(16, 16), r=0.5 * PX, noise=0.02, paint=lambda f, u, v: CHEEK if f == 'front' and 0.3 < v < 0.46 and (0.06 < u < 0.26 or 0.74 < u < 0.94) else FUR2 if f == 'back' or (f in ('left', 'right') and v < 0.55 and ((u if f == 'left' else 1 - u) < 0.75)) else FACE)
    m.sphere((0, 3.6 * PX, 4.5 * PX), 0.95 * PX, CHEEK, 60, 14)
    for sx in (-1, 1):
        m.box((sx * 1.9 * PX, 4.7 * PX, 4.05 * PX), (1.3 * PX, 1.2 * PX, 0.2 * PX), H(0xFFFFFF), 90, noise=0); m.box((sx * 1.75 * PX, 4.65 * PX, 4.14 * PX), (0.8 * PX, 0.95 * PX, 0.2 * PX), H(0x2458A8), 110, noise=0); m.box((sx * 1.75 * PX, 4.65 * PX, 4.2 * PX), (0.4 * PX, 0.5 * PX, 0.2 * PX), H(0x050505), 120, noise=0); m.box((sx * 1.95 * PX, 4.95 * PX, 4.3 * PX), (0.25 * PX,) * 3, H(0xFFFFFF), 220)
        for k in range(14): t = k / 14 * 2 * math.pi; m.box((sx * 1.85 * PX + math.cos(t) * 1.25 * PX, 4.65 * PX + math.sin(t) * 1.2 * PX, 4.55 * PX), (0.5 * PX, 0.22 * PX, 0.22 * PX), GOLD, 110, R=rot(0, 0, t + math.pi / 2), noise=0)
        m.box((sx * 4.3 * PX, 3.8 * PX, 0), (0.8 * PX, 1.8 * PX, 1.4 * PX), FACE, 30)
        for k in range(4): m.box((sx * (0.9 + 1.0 * k) * PX, (2.75 - 0.18 * k * k * 0.6) * PX, (4.75 - 0.15 * k) * PX), (1.35 * PX, 1.05 * PX * (1 - 0.12 * k), 1.1 * PX), BEARD, 12, R=rot(0, 0, -sx * 0.3 * k), noise=0.03)
        for k in range(5): m.box((sx * 4.1 * PX, (3.6 - 0.9 * k) * PX, (0.6 + 0.6 * k) * PX), (1.2 * PX, 1.3 * PX, 1.6 * PX), BEARD * r.uniform(0.94, 1.0), 12, R=rot(r.random() * 0.4, 0, 0))
    m.box((0, 0.2 * PX, 3.0 * PX), (4.2 * PX, 3.2 * PX, 1.8 * PX), H(0x3A0A0C), 30, noise=0); m.box((0, 1.75 * PX, 4.05 * PX), (3.4 * PX, 0.55 * PX, 0.4 * PX), H(0xFAFAF4), 100, noise=0, grid=(6, 1))   # the open mouth behind the jaw, upper teeth
    # hat: fur band, then blocks that lean back and fall over
    m.box((0, 7.7 * PX, 0), (9.2 * PX, 1.9 * PX, 9.2 * PX), FUR, 10, grid=(6, 1), noise=0.05); fur(m, (0, 7.8 * PX, 0), (9.4 * PX, 2.2 * PX, 9.4 * PX))
    for k, (x, y, z, w) in enumerate(((0, 9.3, -0.3, 7.6), (0.2, 11.0, -0.9, 6.4), (0.6, 12.6, -1.9, 5.1), (1.3, 13.6, -3.4, 3.9), (2.2, 13.5, -5.0, 3.0), (3.0, 12.4, -6.2, 2.4))): m.box((x * PX, y * PX, z * PX), (w * PX, 2.3 * PX, w * PX), COAT if k % 2 == 0 else COAT * 0.93, 16, R=rot(-0.16 * k, 0.05 * k, -0.07 * k), grid=(3, 1), noise=0.04)
    m.sphere((3.4 * PX, 11.0 * PX, -6.8 * PX), 1.6 * PX, FUR, 8, 14); m.ao(0.2, 24, 0.7).save()
    b = M('santa_brow'); b.box((0, 0, 0), (2.4 * PX, 0.85 * PX, 0.8 * PX), BEARD, 10, noise=0.05, grid=(4, 1)); b.save()
    j = M('santa_jaw')     # hinge at the origin: the beard, lower lip and teeth, swings open when he barks
    for (x, y, z, w, h, d) in ((0, -1.6, 4.0, 7.6, 2.6, 2.6), (0, -3.4, 4.2, 6.6, 2.4, 2.7), (0, -5.1, 4.2, 5.2, 2.2, 2.4), (0, -6.6, 4.0, 3.6, 1.8, 2.0), (0, -7.8, 3.8, 1.9, 1.4, 1.5)): j.box((x * PX, y * PX, z * PX), (w * PX, h * PX, d * PX), BEARD, 10, grid=(6, 2), noise=0.05)
    for _ in range(60): t = r.random(); w = 3.8 * (1 - 0.72 * t); j.box((r.uniform(-w, w) * PX, (-0.8 - 7.0 * t) * PX, (5.3 - 0.3 * t + r.uniform(-0.2, 0.2)) * PX), (r.uniform(0.7, 1.3) * PX, r.uniform(1.2, 2.2) * PX, 0.7 * PX), BEARD * r.uniform(0.86, 1.02), 10, R=rot(r.uniform(-.2, .2), 0, r.uniform(-.25, .25)))
    j.box((0, -0.35 * PX, 4.4 * PX), (3.0 * PX, 0.5 * PX, 0.5 * PX), H(0xFAFAF4), 100, noise=0, grid=(5, 1)); j.box((0, -0.45 * PX, 3.3 * PX), (2.6 * PX, 0.6 * PX, 2.0 * PX), H(0xC2494F), 80, noise=0); j.box((0, -0.55 * PX, 5.1 * PX), (3.2 * PX, 0.5 * PX, 0.5 * PX), H(0xC0625A), 40); j.ao(0.1, 20, 0.6).save()
    b = M('santa_body')
    b.box((0, 6 * PX, 0), (9.6 * PX, 12 * PX, 6.6 * PX), COAT, 14, grid=(10, 12), r=1.0 * PX, noise=0.03); b.box((0, 4.6 * PX, 1.6 * PX), (9.0 * PX, 7.0 * PX, 6.6 * PX), COAT, 14, grid=(8, 8), r=2.4 * PX, noise=0.03); b.box((0, 6 * PX, 3.6 * PX), (1.8 * PX, 11.4 * PX, 3.4 * PX), FUR, 8, grid=(2, 10), noise=0.05); b.box((0, 3.4 * PX, 1.3 * PX), (9.9 * PX, 1.7 * PX, 7.6 * PX), BLK, 90, grid=(6, 1)); b.box((0, 3.4 * PX, 5.3 * PX), (2.9 * PX, 2.5 * PX, 0.6 * PX), GOLD, 115); b.box((0, 3.4 * PX, 5.5 * PX), (1.7 * PX, 1.4 * PX, 0.5 * PX), BLK, 60); b.box((0, 0.2 * PX, 0.8 * PX), (10.4 * PX, 1.6 * PX, 8.0 * PX), FUR, 8, grid=(8, 1), noise=0.05); b.box((0, 11.7 * PX, 0.2 * PX), (7 * PX, 1.4 * PX, 6 * PX), FUR, 8, grid=(5, 1), noise=0.05); b.ao(0.2, 24, 0.7).save()
    a = M('santa_uarm'); a.box((0, -2.6 * PX, 0), (4.8 * PX, 6.6 * PX, 4.8 * PX), COAT, 14, grid=(5, 6), r=0.8 * PX, noise=0.03); a.save()
    a = M('santa_farm'); a.box((0, -2.2 * PX, 0), (4.4 * PX, 5.0 * PX, 4.4 * PX), COAT, 14, grid=(5, 5), r=0.7 * PX, noise=0.03); a.box((0, -4.4 * PX, 0), (5.4 * PX, 1.7 * PX, 5.4 * PX), FUR, 8, grid=(4, 1), noise=0.06); a.box((0, -6.4 * PX, 0), (4.4 * PX, 3.2 * PX, 4.6 * PX), H(0x1D5A34), 14, grid=(4, 3), r=1.2 * PX); a.box((0, -5.9 * PX, 2.6 * PX), (1.7 * PX, 2.4 * PX, 1.5 * PX), H(0x1D5A34), 14, R=rot(0.4)); a.ao(0.12, 20, 0.6).save()
    l = M('santa_uleg'); l.box((0, -2.8 * PX, 0), (4.6 * PX, 6.8 * PX, 5.0 * PX), COAT, 14, grid=(4, 5), r=0.8 * PX, noise=0.03); l.save()
    l = M('santa_lleg'); l.box((0, -1.0 * PX, 0), (4.4 * PX, 3.0 * PX, 4.6 * PX), COAT, 14, grid=(4, 3)); l.box((0, -2.3 * PX, 0), (5.2 * PX, 1.5 * PX, 5.4 * PX), FUR, 8, grid=(4, 1), noise=0.06); l.box((0, -4.3 * PX, 0), (4.4 * PX, 3.2 * PX, 4.6 * PX), BLK, 90); l.box((0, -5.2 * PX, 1.8 * PX), (4.6 * PX, 1.7 * PX, 6.4 * PX), BLK, 90, r=0.7 * PX); l.ao(0.12, 20, 0.6).save()

# ================================================================== THE WAR ROOM: Speedy's streamer bunker
def land(lon, lat):
    """our own map, not the real one: blobs of land"""
    s = 0
    for a, b, w in ((-2.1, 0.7, 0.62), (-1.7, 0.35, 0.4), (-1.15, -0.35, 0.45), (-1.0, -0.8, 0.28), (0.15, 0.8, 0.35), (0.25, 0.05, 0.52), (0.45, -0.45, 0.33), (1.2, 0.75, 0.72), (1.9, 0.5, 0.5), (1.6, 0.15, 0.33), (2.35, -0.5, 0.36), (-0.6, 1.2, 0.25)): s += math.exp(-(((lon - a) * 0.85) ** 2 + ((lat - b) * 1.2) ** 2) / w ** 2)
    return s + 0.16 * math.sin(lon * 7 + 1.3 * math.sin(lat * 9)) * math.cos(lat * 8 + lon * 3) > 0.62
def warroom():
    m = M('warroom'); r = random.Random(5); W, D, Ht = 11.0, 9.0, 4.6; DK, DK2 = H(0x23272F), H(0x15181D)
    for i in range(11):
        for j in range(9): m.box((-5 + i, -0.05, -4 + j), (0.98, 0.1, 0.98), H(0x2C3038) * (1.0 if (i + j) % 2 else 0.8), 85, r=0.015)
    for i in range(11):
        for k in range(3):
            m.box((-5 + i, 0.77 + k * 1.52, -4.6), (0.96, 1.48, 0.16), DK * r.uniform(0.85, 1.1), 50, r=0.03, skip='back')
    for sx in (-1, 1):
        for j in range(9):
            for k in range(3): m.box((sx * 5.6, 0.77 + k * 1.52, -4 + j), (0.16, 1.48, 0.96), DK * r.uniform(0.85, 1.1), 50, r=0.03)
        m.box((sx * 5.48, 0.16, 0), (0.06, 0.05, 9), H(0xFF2A3A) if sx < 0 else H(0x21E08C), 235, noise=0); m.box((sx * 5.48, 3.05, 0), (0.05, 0.05, 9), H(0xFFB830), 225, noise=0)
        for z in (-3.0, 0.0, 3.0): m.box((sx * 5.35, 2.3, z), (0.35, 4.6, 0.3), DK2, 70, r=0.05)
    for i in range(6): m.box((-4.6 + i * 1.84, Ht + 0.12, 0), (1.7, 0.2, 9.2), DK2, 30, r=0.03)
    for i in (-2.7, 0, 2.7): m.box((i, Ht - 0.02, 0.4), (0.24, 0.07, 6.6), H(0xDDEBFF), 215, noise=0)
    # the wall screen: a dotted map of our world
    m.box((0, 2.75, -4.44), (7.7, 3.2, 0.14), H(0x0A0D11), 80, r=0.05); nx, ny = 92, 38
    m.box((0, 2.75, -4.36), (7.4, 2.95, 0.02), H(0x04151A), 150, r=0, noise=0, skip='backleftrighttopbottom')
    for i in range(nx):
        for j in range(ny):
            lo, la = -math.pi + 2 * math.pi * (i + 0.5) / nx, -1.35 + 2.7 * (j + 0.5) / ny
            if land(lo, la): m.box((-3.66 + 7.32 * (i + 0.5) / nx, 1.32 + 2.86 * (j + 0.5) / ny, -4.335), (0.058, 0.055, 0.02), H(0x1FE39A) * r.uniform(0.55, 1), 225, r=0, noise=0, skip='backleftrighttopbottom')
    for k in range(1, 8): m.box((-3.7 + 7.4 * k / 8, 2.75, -4.345), (0.008, 2.95, 0.01), H(0x0E5B50), 200, r=0, noise=0, skip='backleftrighttopbottom')
    for k in range(1, 4): m.box((0, 1.28 + 2.95 * k / 4, -4.345), (7.4, 0.008, 0.01), H(0x0E5B50), 200, r=0, noise=0, skip='backleftrighttopbottom')
    # server racks
    for sx in (-1, 1):
        for z in (-3.7, -2.75): 
            m.box((sx * 4.75, 1.15, z), (0.9, 2.3, 0.85), H(0x1B1E24), 70, r=0.04)
            for k in range(10):
                for q in range(6): m.box((sx * 4.29, 0.3 + k * 0.19, z - 0.3 + q * 0.12), (0.02, 0.05, 0.05), r.choice((H(0x26E39A), H(0x2AA8FF), H(0xFF3040), H(0x15343A), H(0x15343A))), 220, r=0, noise=0)
    # trophies and a poster of the ball on the left wall
    for k, x in enumerate((-3.6, -2.9)): m.lathe([(0.12, 0), (0.12, 0.05), (0.03, 0.09), (0.03, 0.2), (0.12, 0.3), (0.15, 0.5), (0.13, 0.5)], GOLD, 118, 20, c=(sx * -4.9, 2.42, x + 3.2)); m.box((-4.95, 2.36, x + 3.2), (0.8, 0.07, 0.5), H(0x4A3524), 40)
    m.ao(1.1, 20, 0.7).save()
    c = M('console'); TOP = H(0x3A404B)   # the desk: Speedy stands behind it, facing the camera (+z)
    c.box((0, 0.42, 0), (4.6, 0.84, 1.0), H(0x272B33), 60, r=0.06, grid=(6, 1)); c.box((0, 0.9, 0.05), (4.8, 0.12, 1.25), TOP, 90, r=0.04)
    for k in range(24): c.box((-2.2 + k * 0.19, 0.87, 0.685), (0.13, 0.09, 0.02), GOLD if k % 2 else H(0x111111), 60, r=0, R=rot(0, 0, -0.5), noise=0)
    for sx in (-1, 1):
        for i in range(8):
            for j in range(4): c.box((sx * (0.95 + i * 0.16), 0.985, -0.18 + j * 0.15), (0.11, 0.06, 0.1), r.choice((H(0x20262E), H(0x20262E), H(0x2FE39A), H(0xFFB830), H(0x2AA8FF), H(0xFF3348))), r.choice((60, 60, 215)), r=0.012)
        c.box((sx * 1.55, 1.3, -0.45), (1.15, 0.62, 0.07), H(0x0C0E12), 80, r=0.03); 
        for k in range(22): h = 0.06 + 0.38 * abs(math.sin(k * 0.7 + sx)) * r.uniform(0.6, 1); c.box((sx * 1.55 - 0.5 + k * 0.048, 1.06 + h / 2, -0.405), (0.03, h, 0.012), H(0x25F0A0) if sx < 0 else H(0xFF4456), 225, r=0, noise=0)
        c.lathe([(0.075, 0.96), (0.075, 1.24), (0.06, 1.26), (0.0, 1.26)], RED if sx < 0 else H(0x2AA8FF), 110, 18, c=(sx * 2.15, 0, 0.3))
    c.box((-0.62, 1.2, 0.42), (0.03, 0.5, 0.03), H(0x15171A), 90); c.box((-0.62, 1.5, 0.42), (0.13, 0.22, 0.13), GOLD, 118, r=0.05)   # the golden microphone
    c.lathe([(0.46, 0.95), (0.46, 1.03), (0.40, 1.07), (0.30, 1.07), (0.30, 1.02)], H(0x1A1C20), 100, 40, c=(0, 0, 0.1))
    for k in range(20): t = k / 20 * 2 * math.pi; c.box((math.cos(t) * 0.425, 1.062, 0.1 + math.sin(t) * 0.425), (0.075, 0.02, 0.055), GOLD if k % 2 else H(0x0D0D0D), 70, r=0, R=rot(0, -t, 0), noise=0)
    c.ao(0.5, 24, 0.7, ground=0).save()
    b = M('button'); b.lathe([(0.27, 0.0), (0.27, 0.13), (0.255, 0.17), (0.20, 0.205), (0.11, 0.225), (0.0, 0.23)], H(0xF01818), 176, 40); b.save()
    l = M('beacon'); l.lathe([(0.16, 0), (0.16, 0.06), (0.12, 0.06)], H(0x222222), 80, 20); l.lathe([(0.115, 0.06), (0.115, 0.24), (0.08, 0.30), (0, 0.31)], H(0xFF2222), 240, 20); l.save()

# ================================================================== THE STADIUM
def stadium():
    m = M('stadium'); r = random.Random(11); A0, B0 = 33.0, 24.0
    def P(t, k): return np.array([math.copysign(abs(math.cos(t)) ** 0.62, math.cos(t)) * (A0 + k), 0, math.copysign(abs(math.sin(t)) ** 0.62, math.sin(t)) * (B0 + k)])
    N, tiers = 128, 17; CROWD = [H(x) for x in (0xC82626, 0xC82626, 0x1B5E43, 0xE0B44C, 0xF0F0F0, 0x2C6FD1, 0x333842, 0xC82626)]
    m2 = M('crowd')
    for i in range(N):
        t0, t1 = 2 * math.pi * i / N, 2 * math.pi * (i + 1) / N
        for k in range(tiers):
            g = 2.2 if k > 8 else 0; d0, d1, y0, y1 = 3 + k * 1.15 + g, 3 + (k + 1) * 1.15 + g, 1.2 + k * 0.78 + g * 1.2, 1.2 + (k + 1) * 0.78 + g * 1.2; a, b, c, d = P(t0, d0), P(t1, d0), P(t1, d1), P(t0, d1); q = (H(0x59606C) if k % 2 else H(0x4B515C)) * (0.8 if i % 8 == 0 else 1); up = np.array([0, 1, 0]); mid = -(a + b) / 2; mid /= np.linalg.norm(mid); lift = lambda p, y: p + up * y
            m.quad([lift(a, y1), lift(b, y1), lift(c, y1), lift(d, y1)], up, q, 20); m.quad([lift(a, y0), lift(b, y0), lift(b, y1), lift(a, y1)], mid, q * 0.6, 15)
            if i % 8 == 0: continue
            for s in range(2):
                if r.random() < 0.12: continue
                f = (s + 0.5) / 2 + r.uniform(-.1, .1); p = a + (b - a) * f; p = p + (d - a) * 0.45 + up * y1; q = r.choice(CROWD) * r.uniform(0.75, 1.05); hop = r.uniform(0, 0.25); m2.box(p + up * (0.30 + hop), (0.46, 0.62, 0.34), q, 15, r=0, skip='bottomback'); m2.box(p + up * (0.76 + hop), (0.27, 0.29, 0.27), H(r.choice((0x9B6543, 0xD9A37C, 0x6B4028, 0xE8BC98))), 15, r=0, skip='bottomback')
                if r.random() < 0.3: m2.box(p + up * (0.98 + hop) + np.array([r.uniform(-.2, .2), 0, 0]), (0.12, 0.5, 0.12), q * 0.9, 15, r=0)
        # wall with glowing boards, rim roof
        a, b = P(t0, 2.6), P(t1, 2.6); mid = -(a + b) / 2; mid /= np.linalg.norm(mid); q = (H(0xE0B44C), 190) if (i // 4) % 2 else (H(0xC82626), 180); m.quad([a + [0, 0.05, 0], b + [0, 0.05, 0], b + [0, 1.15, 0], a + [0, 1.15, 0]], mid, *q)
        a, b, c, d = P(t0, 17), P(t1, 17), P(t1, 27), P(t0, 27); m.quad([a + [0, 19.5, 0], b + [0, 19.5, 0], c + [0, 22, 0], d + [0, 22, 0]], [0, -1, 0], H(0x9AA2AE), 30); m.quad([a + [0, 19.9, 0], b + [0, 19.9, 0], c + [0, 22.4, 0], d + [0, 22.4, 0]], [0, 1, 0], H(0xC9CFD8), 30)
        m.quad([a + [0, 19.5, 0], b + [0, 19.5, 0], b + [0, 19.95, 0], a + [0, 19.95, 0]], -a / np.linalg.norm(a), H(0xFFF3CC), 235)
        m.quad([c + [0, 0, 0], d + [0, 0, 0], d + [0, 22.4, 0], c + [0, 22.4, 0]], a / np.linalg.norm(a), H(0x3A404B) if i % 4 else H(0x1B5E43), 25)
    for sx in (-1, 1):
        for sz in (-1, 1):
            p = np.array([sx * 43, 0, sz * 34]); m.tube([p, p + [0, 34, 0]], 0.7, H(0x8C939E), 60, 8)
            for i in range(5):
                for j in range(3): m.box(p + [(i - 2) * 1.5 * 0.8, 34 + j * 1.4, -sz * 0.7], (1.05, 1.15, 0.5), H(0xFFF6DC), 250, r=0.1, R=rot(0, -math.atan2(sx, -sz) * 0.5, 0), noise=0)
    m.ao(3.0, 12, 0.6).save(); m2.save()
    def pitch(name, sx):
        p = M(name); n = 56; step = 28 / n
        for i in range(n):
            for j in range(80):
                x, z = sx * (i + 0.5) * step, (j - 39.5) * 0.5; line = abs(x) < 0.2 or abs(abs(z) - 18.4) < 0.15 or abs(x - sx * 26.6) < 0.2 or (abs(math.hypot(x, z) - 6.6) < 0.22) or (abs(abs(z) - 8.5) < 0.18 and abs(x) > 20) or (abs(abs(x) - 20) < 0.2 and abs(z) < 8.5); g = H(0x2F8F3C) if int((abs(x)) / 3.5) % 2 else H(0x277A33); q = H(0xF2F5F0) if line else g * p.rng.uniform(0.86, 1.1)
                p.quad([[x - step / 2, 0, z - .25], [x - step / 2, 0, z + .25], [x + step / 2, 0, z + .25], [x + step / 2, 0, z - .25]], [0, 1, 0], q, 8)
        for k in range(80): z = (k - 39.5) * 0.5; p.quad([[0, 0, z - .25], [0, 0, z + .25], [0, -1.2, z + .25], [0, -1.2, z - .25]], [-sx, 0, 0], H(0xE0B44C) if (k // 2) % 2 else H(0x111111), 40)
        p.box((sx * 14, -0.65, 0), (28, 1.2, 40), H(0x4B3A2A), 10, r=0, skip='top')
        for z in (-3.6, 3.6): p.tube([(sx * 26.6, 0, z), (sx * 26.6, 2.5, z)], 0.09, H(0xFFFFFF), 60)
        p.tube([(sx * 26.6, 2.5, -3.6), (sx * 26.6, 2.5, 3.6)], 0.09, H(0xFFFFFF), 60); p.save()
    pitch('pitch_l', -1); pitch('pitch_r', 1)
    s = M('shaft')
    s.lathe([(9.2, -60, H(0x2A2E35)), (9.2, -1.3), ], lambda t, y: H(0x3A404A) if int(t / (2 * math.pi) * 48) % 6 else H(0x1C1F24), 30, 48)
    for k in range(10):
        y = -3 - k * 5; s.lathe([(9.1, y), (8.6, y), (8.6, y + 0.5), (9.1, y + 0.5)], H(0x59606C), 60, 48)
        for i in range(12): t = i / 12 * 2 * math.pi; s.box((math.cos(t) * 8.6, y + 1.4, math.sin(t) * 8.6), (0.35, 0.8, 0.35), H(0xFF3322) if i % 3 == 0 else H(0xFFC860), 245, noise=0)
    s.V = [v[::-1] for v in s.V]; s.N = [np.array(n) for n in s.N]
    for i in range(48): s.N[i] = -s.N[i]
    s.save()

# ================================================================== THE ROCKET: LEGEND 7
def rocket():
    def paint(t, y): return None
    m = M('rocket1'); WH = H(0xECEFF2)
    def skin(t, y):
        a = int((t / (2 * math.pi)) * 40) % 40
        if y < 1.2: return H(0x2A2D33)
        if 6.8 < y < 8.2: return RED
        if 8.2 < y < 8.5: return (GOLD, 110)
        if 4.0 < y < 4.3: return (GOLD, 110)
        if y < 4.0: return GREEN if a % 10 < 5 else WH
        return WH * (0.96 if a % 10 == 0 else 1)
    ys = [0, 0.3, 1.2] + [1.2 + 0.35 * k for k in range(1, 25)] + [10]; m.lathe([(1.02 if y < 0.3 else 1.0, y, skin) for y in ys], WH, 95, 40)
    for k in range(4):
        R = rot(0, k * math.pi / 2 + math.pi / 4, 0); m.box(R @ np.array([1.75, 1.15, 0]), (1.7, 2.3, 0.14), RED, 90, R=R, r=0.05); m.box(R @ np.array([2.45, 0.2, 0]), (0.4, 1.3, 0.2), GOLD, 110, R=R); m.lathe([(0.42, -0.9), (0.24, -0.2), (0.24, 0.1)], H(0x55585E), 120, 20, c=R @ np.array([0.5, 0, 0])); m.lathe([(0.24, -0.2), (0.4, -0.88)], H(0xFFB060), 200, 20, c=R @ np.array([0.5, 0, 0]))
    seven = art(['XXXXX', 'X..XX', '..XX.', '..X..', '.XX..', '.XX..'], {'X': 1})
    for f in (0, math.pi):
        for i in range(10):
            for j in range(14):
                if seven((i + .5) / 10, (j + .5) / 14): t = f + math.pi / 2 + (4.5 - i) * 0.11; m.box((math.cos(t) * 1.0, 4.65 + j * 0.15, math.sin(t) * 1.0), (0.12, 0.155, 0.05), H(0x15171A), 60, R=rot(0, math.pi / 2 - t, 0), r=0.0)
    m.ao(0.8, 20, 0.6).save()
    m = M('rocket2'); m.lathe([(1.0, 0, H(0x2A2D33)), (1.0, 0.5, WH), (1.0, 1.6, RED), (1.0, 2.0, WH), (1.0, 3.0, H(0x2A2D33)), (1.0, 3.2)], WH, 95, 40); m.lathe([(0.0, 3.2), (1.0, 3.2)], H(0x33363C), 60, 40); m.lathe([(0.0, 0.02), (1.0, 0.0)], H(0x33363C), 60, 40); m.lathe([(0.62, -1.1), (0.3, -0.2), (0.3, 0.0)], H(0x55585E), 120, 28); m.lathe([(0.3, -0.2), (0.6, -1.08)], H(0xFFB060), 200, 28); m.lathe([(0.55, 3.2), (0.5, 3.5), (0.75, 3.62)], GOLD, 118, 28); m.save()
    for nm, s in (('fairing_l', 0), ('fairing_r', math.pi)):
        f = M(nm); pr = [(1.0, 0), (1.12, 0.35), (1.14, 1.4), (1.05, 2.1), (0.84, 2.8), (0.55, 3.35), (0.25, 3.7), (0.0, 3.82)]; f.lathe([(a, b, RED if b > 2.6 else (WH if b > 0.3 else GOLD)) for a, b in pr], WH, 100, 20, arc=(s, s + math.pi)); f2 = M('x'); f2.lathe([(a * 0.96, b) for a, b in pr], H(0x3A3F47), 40, 20, arc=(s, s + math.pi)); f2.N = [-np.asarray(n) for n in f2.N]; f.add(f2); f.save()
    s = M('satellite')      # the orbital cannon (our Orbital Strike, up close)
    s.box((0, 0, 0), (1.5, 1.5, 2.6), H(0xC9A24A), 110, grid=(6, 6), noise=0.16, r=0.08); s.box((0, 0, 0.2), (1.62, 0.3, 2.0), H(0x23262C), 80); s.lathe([(0.45, -3.6), (0.5, -1.2), (0.62, -1.2), (0.62, -0.7)], H(0x3B4049), 110, 28); s.lathe([(0.3, -3.55), (0.44, -3.6)], H(0xFF2A1A), 250, 28)
    for k in range(4): s.lathe([(0.56, -3.2 + k * 0.5), (0.6, -3.1 + k * 0.5), (0.56, -3.0 + k * 0.5)], H(0xFF3A20), 235, 28)
    for sx in (-1, 1):
        s.box((sx * 1.3, 0, 0), (1.2, 0.12, 0.12), H(0x8C939E), 90)
        for i in range(4):
            for j in range(3): s.box((sx * (2.4 + i * 1.12), 0, -1.1 + j * 1.1), (1.06, 0.05, 1.04), H(0x173A8C), 118, r=0.01, grid=(4, 4), noise=0.25)
            s.box((sx * (2.4 + i * 1.12), 0.0, 0), (0.05, 0.09, 3.4), H(0xB9BEC6), 90)
    s.lathe([(0.05, 0.75), (0.05, 1.3)], H(0xB9BEC6), 90, 10); s.lathe([(0.0, 1.3), (0.4, 1.38), (0.8, 1.65)], H(0xE8ECEF), 60, 28); s.lathe([(0.8, 1.67), (0.4, 1.40), (0.0, 1.32)], H(0xD0D4DA), 60, 28); s.ao(1.0, 16, 0.5).save()

# ================================================================== THE FORGE (god kit)
def forge():
    m = M('forge'); r = random.Random(21); ST = [H(x) for x in (0x33343B, 0x2B2C33, 0x3B3D45, 0x292A30)]; LAVA = H(0xFF6A14)
    for i in range(-14, 15):
        for j in range(-14, 15):
            x, z = i * 0.8, j * 0.8; d = math.hypot(x, z)
            if d > 10.6 or d < 2.7: continue
            a = math.atan2(z, x); ch = abs(((a / (math.pi / 4)) + 0.5) % 1 - 0.5) * d * math.pi / 4 < 0.36 and d > 3.1
            if ch or 5.6 < d < 6.3: m.box((x, -0.35, z), (0.8, 0.3, 0.8), LAVA * r.uniform(0.7, 1.1), 225, r=0, grid=(2, 2), noise=0.35, skip='bottomleftrightfrontback')
            else: m.box((x, -0.2, z), (0.78, 0.4, 0.78), r.choice(ST), 45, r=0.04, noise=0.08)
    for k in range(32):                 # the round wall
        a = (k + 0.5) / 32 * 2 * math.pi; R = rot(0, math.pi / 2 - a, 0)
        for q in range(11):
            for h in range(2): o = (h - 0.5) * 1.03 + (0.5 if q % 2 else 0) * 0.5; m.box(R @ np.array([o, 0.35 + q * 0.7, 10.9 + r.uniform(-.05, .08)]), (1.02, 0.67, 0.5), r.choice(ST) * 0.9, 25, R=R, r=0.05, noise=0.1, skip='front')
    for k in range(8):                  # pillars with burning bands, chains between them
        a = (k + 0.5) / 8 * 2 * math.pi; c = np.array([math.cos(a) * 9.3, 0, math.sin(a) * 9.3]); R = rot(0, math.pi / 2 - a, 0)
        m.box(c + [0, 0.35, 0], (1.7, 0.7, 1.7), ST[2], 45, R=R, r=0.08)
        for q in range(8): m.box(c + [0, 1.1 + q * 0.85, 0], (1.15, 0.83, 1.15), ST[q % 4], 45, R=R @ rot(0, 0.0, 0), r=0.07, noise=0.08)
        for y in (2.0, 5.4): m.box(c + [0, y, 0], (1.22, 0.12, 1.22), H(0xB66BFF), 240, R=R, r=0.02, noise=0)
        d = c * 0.90; m.box(d + [0, 1.75, 0], (0.12, 0.5, 0.12), H(0x15151A), 60); m.sphere(d + [0, 2.15, 0], 0.17, H(0xFFA040), 250, 12)
    for k in range(8):                  # beams of the roof meeting over the anvil
        a = k / 8 * 2 * math.pi; p = [np.array([math.cos(a) * x, y, math.sin(a) * x]) for x, y in ((10.6, 7.2), (8, 8.6), (5, 9.7), (2.2, 10.3))]
        for u, v in zip(p, p[1:]): m.tube([u, v], 0.26, H(0x2B2C33), 40, 6)
    m.lathe([(2.0, 10.2), (2.4, 10.2), (2.4, 10.6), (2.0, 10.6)], H(0x3B3D45), 60, 32); m.lathe([(2.0, 10.25), (0.0, 10.7)], H(0xC9A0FF), 245, 32)
    # the dais: a giant anvil's face with runes round it
    m.lathe([(2.6, -0.4), (2.6, 0.1), (2.45, 0.2), (2.2, 0.2), (2.2, 0.32), (0.0, 0.32)], H(0x45474F), 100, 48)
    for k in range(24): a = k / 24 * 2 * math.pi; m.box((math.cos(a) * 2.33, 0.215, math.sin(a) * 2.33), (0.16, 0.03, 0.07 + 0.09 * (k % 3 == 0)), H(0xB66BFF), 250, R=rot(0, -a, 0), r=0, noise=0)
    # old suits on stands between the pillars: iron, gold, diamond
    def suit(c, a, q, al):
        R = rot(0, -math.pi / 2 - a, 0); P = lambda x, y, z: c + R @ np.array([x, y, z])
        m.box(P(0, 0.2, 0), (1.1, 0.4, 1.0), ST[0], 50, R=R, r=0.05); y = 0.4
        for sx in (-1, 1): m.box(P(sx * 0.14, y + 0.2, 0), (0.27, 0.4, 0.30), q * 0.95, al, R=R, grid=(3, 4), noise=0.10); m.box(P(sx * 0.14, y + 0.58, 0), (0.25, 0.42, 0.26), q, al, R=R, grid=(3, 4), noise=0.10); m.box(P(sx * 0.42, y + 1.12, 0), (0.30, 0.72, 0.30), q, al, R=R, grid=(3, 6), noise=0.10); m.box(P(sx * 0.42, y + 1.42, 0), (0.36, 0.2, 0.36), q * 1.08, al, R=R)
        m.box(P(0, y + 1.12, 0), (0.54, 0.74, 0.32), q, al, R=R, grid=(6, 8), noise=0.10); m.box(P(0, y + 1.75, 0), (0.54, 0.5, 0.54), q, al, R=R, grid=(6, 6), noise=0.10); m.box(P(0, y + 1.68, 0.27), (0.4, 0.12, 0.04), H(0x08080A), 40, R=R); m.box(P(0, y + 1.55, 0.27), (0.09, 0.26, 0.04), H(0x08080A), 40, R=R)
    for k in range(8): a = k / 8 * 2 * math.pi + 0.0; suit(np.array([math.cos(a) * 9.4, 0, math.sin(a) * 9.4]), a, (H(0x46D6CE), H(0xE9B83A), H(0xC9CED4), H(0x46D6CE))[k % 4], 105)
    m.ao(1.2, 14, 0.65).save()
    h = M('hammer'); h.box((0, 0.75, 0), (0.09, 1.5, 0.09), H(0x5A3B22), 40, r=0.03, grid=(1, 6), noise=0.1); h.box((0, 1.5, 0), (0.85, 0.42, 0.42), H(0x4A4D55), 110, r=0.06); h.box((0, 1.5, 0), (0.2, 0.46, 0.46), GOLD, 115); h.box((0.4, 1.5, 0), (0.1, 0.46, 0.46), H(0xB66BFF), 235); h.box((-0.4, 1.5, 0), (0.1, 0.46, 0.46), H(0xB66BFF), 235); h.save()

# ================================================================== THE NORTH: Santa's village at night
def village():
    r = random.Random(9); m = M('village')
    def hgt(x, z): d = math.hypot(x, z); return max(0, d - 13) * 0.10 * (1 + 0.6 * math.sin(x * 0.21 + 2) * math.cos(z * 0.17)) + 0.12 * math.sin(x * 0.7) * math.cos(z * 0.6) * min(1, d / 6)
    n = 76; s = 1.5
    for i in range(n):
        for j in range(n):
            x, z = (i - n / 2) * s, (j - n / 2) * s; p = [[a, hgt(a, b), b] for a, b in ((x, z), (x, z + s), (x + s, z + s), (x + s, z))]; e = 0.4; nn = [np.array([hgt(a - e, b) - hgt(a + e, b), 2 * e, hgt(a, b - e) - hgt(a, b + e)]) for a, _, b in p]; nn = np.array([v / np.linalg.norm(v) for v in nn]); m.quad(p, nn, H(0xDDE6F5) * r.uniform(0.95, 1.0), 22)
    def cabin(cx, cz, ry, k=1.0):
        c = M('c'); LOG = H(0x6B4427); W, D, Hh = 4.4, 3.6, 2.3
        for q in range(7):
            for sz in (-1, 1): c.box((0, 0.2 + q * 0.33, sz * D / 2), (W + 0.5, 0.32, 0.32), LOG * r.uniform(0.85, 1.1), 20, r=0.12, grid=(6, 1), noise=0.08)
            for sx in (-1, 1): c.box((sx * W / 2, 0.36 + q * 0.33, 0), (0.32, 0.32, D + 0.5), LOG * r.uniform(0.85, 1.1), 20, r=0.12, noise=0.08)
        for q in range(7): w = W * (1 - (q + 0.5) / 7); [c.box((0, 2.5 + q * 0.26, sz * D / 2), (w, 0.27, 0.2), LOG * r.uniform(0.8, 1.05), 20) for sz in (-1, 1)]
        for sx in (-1, 1):
            R = rot(0, 0, -sx * 0.70); 
            for q in range(5): c.box(np.array([sx * (0.28 + q * 0.56), 4.36 - q * 0.475, 0]), (0.80, 0.2, D + 1.3), H(0xEEF4FF) * r.uniform(0.96, 1.0), 25, R=R, r=0.09, grid=(1, 7))
        c.box((0, 4.5, 0), (0.6, 0.28, D + 1.35), H(0xF4F8FF), 25, r=0.12); c.box((1.3, 4.3, -0.8), (0.65, 1.7, 0.65), H(0x6E5148), 15, grid=(3, 7), noise=0.18); c.box((1.3, 5.2, -0.8), (0.8, 0.2, 0.8), H(0xF4F8FF), 20)
        c.box((0, 0.95, D / 2 + 0.18), (0.95, 1.7, 0.12), H(0x9C1C24), 50); c.box((0.3, 0.9, D / 2 + 0.26), (0.08, 0.08, 0.06), GOLD, 118)
        for t in range(16): a = t / 16 * 2 * math.pi; c.box((math.cos(a) * 0.27, 1.25 + math.sin(a) * 0.27, D / 2 + 0.28), (0.13, 0.13, 0.1), H(0x1D6B33) if t % 4 else H(0xE02030), 20 if t % 4 else 200, R=rot(a, 0, a))
        for sx in (-1, 1):
            c.box((sx * 1.4, 1.35, D / 2 + 0.16), (0.95, 0.9, 0.1), H(0x3E2616), 20); [c.box((sx * 1.4 + u * 0.22, 1.35 + v * 0.21, D / 2 + 0.2), (0.38, 0.36, 0.06), H(0xFFC766), 235, r=0.01, noise=0.05) for u in (-1, 1) for v in (-1, 1)]; c.box((sx * 1.4, 0.86, D / 2 + 0.24), (1.1, 0.12, 0.2), H(0xF4F8FF), 20)
            [c.box((sx * W / 2 + sx * 0.18, 1.35, u * 0.8), (0.06, 0.7, 0.7), H(0xFFC766), 235, r=0.01) for u in (-1, 1)]
        for t in range(26): u = t / 25 * 2 - 1; c.sphere((u * 2.6, 4.42 - abs(u) * 2.22 - 0.12, D / 2 + 0.68), 0.075, (H(0xFF3040), H(0x35E070), H(0xFFD040), H(0x40A0FF))[t % 4], 250, 8)
        m.add(c, (cx, hgt(cx, cz) - 0.05, cz), rot(0, ry, 0), k)
    for x, z, a, k in ((-10.5, -11, 0.7, 1.15), (10.5, -12, -0.6, 1.25), (-15, 3, 1.35, 1.1), (15.5, 2, -1.3, 1.1), (0.5, -20, 0.05, 1.5), (-9, 16, 2.6, 1.1), (11, 15, -2.6, 1.1)): cabin(x, z, a, k)
    def pine(x, z, h, m_, lights=False):
        y = hgt(x, z); m_.tube([(x, y - 0.2, z), (x, y + h * 0.35, z)], h * 0.04, H(0x4A3020), 10, 6); L = 8 if lights else 6
        for k in range(L):
            t = k / L; w = h * 0.33 * (1 - t) + 0.12 * h / 6; yy = y + h * (0.16 + 0.80 * t); nb = 12 if lights else 8
            m_.box((x, yy, z), (w * 1.15, h / L * 0.9, w * 1.15), H(0x123D2A) * r.uniform(0.85, 1.1), 10, R=rot(0, k * 0.5, 0), noise=0.15, r=0)
            for b in range(nb):
                a = b / nb * 2 * math.pi + k * 0.4; ww = w * 0.78; R = rot(0, -a, -0.35); m_.box((x + math.cos(a) * ww * 0.72, yy - h * 0.02, z + math.sin(a) * ww * 0.72), (ww * 0.95, h * 0.05, ww * 0.55), H(0x174A33) * r.uniform(0.85, 1.15), 10, R=R, noise=0.15, r=0); m_.box((x + math.cos(a) * ww * 0.80, yy + h * 0.012, z + math.sin(a) * ww * 0.80), (ww * 0.75, h * 0.022, ww * 0.42), H(0xEDF3FF), 20, R=R, r=0)
                if lights: m_.sphere((x + math.cos(a) * ww * 1.18, yy - h * 0.03, z + math.sin(a) * ww * 1.18), 0.11, (H(0xFF3040), H(0x35E070), H(0xFFD040), H(0x40A0FF), H(0xFF70D0))[(b + k) % 5], 250, 8)
        if lights:
            for q in range(5): a = q / 5 * 2 * math.pi + math.pi / 2; m_.box((x + math.cos(a) * 0.22, y + h * 1.03 + math.sin(a) * 0.22, z), (0.5, 0.2, 0.14), H(0xFFE060), 250, R=rot(0, 0, a), noise=0)
    pine(-4.6, -7.6, 8.6, m, True)
    placed = []
    for _ in range(900):
        if len(placed) > 84: break
        a, d = r.random() * 2 * math.pi, r.uniform(19, 54); x, z = math.cos(a) * d, math.sin(a) * d
        if all(math.hypot(x - u, z - v) > 3.2 for u, v in placed) and all(math.hypot(x - u, z - v) > 5.5 for u, v in ((-10.5, -11), (10.5, -12), (-15, 3), (15.5, 2), (0.5, -20), (-9, 16), (11, 15))): placed.append((x, z)); pine(x, z, r.uniform(4.5, 8.5), m)
    for x, z in ((-3.2, 4.2), (4.2, 4.6), (5.0, -5.2)):         # lamps
        y = hgt(x, z); m.tube([(x, y, z), (x, y + 2.6, z)], 0.07, H(0x15171A), 90, 8); m.box((x, y + 2.85, z), (0.34, 0.45, 0.34), H(0xFFCF7A), 250, r=0.03); m.box((x, y + 3.14, z), (0.5, 0.14, 0.5), H(0x15171A), 90); m.box((x, y + 3.25, z), (0.46, 0.12, 0.46), H(0xF4F8FF), 20)
    for q in range(9): a = q * 0.7; x, z = -4.6 + math.cos(a) * r.uniform(2.6, 3.3), -7.6 + math.sin(a) * r.uniform(2.6, 3.3); w = r.uniform(0.45, 0.85); gift_(m, (x, hgt(x, z) + w / 2, z), w, r.choice((RED, GREEN, H(0x2457C5), H(0x7A2FB5))), r.random() * 3)
    # a snowman who watches
    x, z = 4.6, -1.2; y = hgt(x, z); [m.sphere((x, y + a, z), b, H(0xF4F8FF), 20, 22) for a, b in ((0.5, 0.62), (1.32, 0.45), (1.95, 0.33))]; m.tube([(x, y + 1.95, z + 0.3), (x, y + 1.93, z + 0.68)], [0.07, 0.01], H(0xFF7A1A), 30, 8); [m.sphere((x + s_ * 0.12, y + 2.05, z + 0.29), 0.045, H(0x0A0A0A), 90, 8) for s_ in (-1, 1)]; m.lathe([(0.36, 2.2), (0.36, 2.25), (0.23, 2.25), (0.23, 2.6), (0, 2.6)], H(0x15171A), 60, 20, c=(x, y, z)); m.lathe([(0.24, 2.27), (0.24, 2.36)], RED, 40, 20, c=(x, y, z))
    m.ao(1.6, 8, 0.6).save()
def gift_(m, c, w, q, a=0.0):
    R = rot(0, a, 0); m.box(c, (w, w, w), q, 70, R=R, r=w * 0.05); m.box(c, (w * 1.02, w * 1.02, w * 0.17), GOLD, 100, R=R, r=w * 0.03); m.box(c, (w * 0.17, w * 1.02, w * 1.02), GOLD, 100, R=R, r=w * 0.03)
    for s in (-1, 1): m.box(np.asarray(c) + R @ np.array([s * w * 0.15, w * 0.6, 0]), (w * 0.3, w * 0.16, w * 0.16), GOLD, 100, R=R @ rot(0, 0, s * 0.6), r=w * 0.05)
def props():
    g = M('gift'); g.box((0, 0, 0), (0.5, 0.5, 0.5), H(0xFFFFFF), 70, r=0.025); g.save()
    g = M('gift_ribbon'); g.box((0, 0, 0), (0.51, 0.51, 0.085), GOLD, 100, r=0.012); g.box((0, 0, 0), (0.085, 0.51, 0.51), GOLD, 100, r=0.012); [g.box((s * 0.08, 0.3, 0), (0.16, 0.08, 0.08), GOLD, 100, R=rot(0, 0, s * 0.6), r=0.025) for s in (-1, 1)]; g.save()
    g = M('bulb'); g.sphere((0, 0, 0), 0.055, H(0xFFFFFF), 250, 10); g.save()
    # one block of the ring of eyes (a door into the End, built out of frames)
    f = M('frame'); F1, F2, F3 = H(0xD9DDA0), H(0x3F7A66), H(0x1D4B44); f.box((0, 0, 0), (1, 1, 1), F1, 20, r=0.03, grid=(8, 8), noise=0.07, paint=lambda q, u, v: F2 if min(u, v, 1 - u, 1 - v) < 0.13 else F3 if q == 'front' and max(abs(u - .5), abs(v - .5)) < 0.27 else F1); f.ao(0.3, 12, 0.4).save()
    e = M('eye'); e.box((0, 0, 0.5), (0.46, 0.46, 0.2), H(0x2DBE8D), 205, r=0.05, grid=(6, 6), noise=0.1, paint=lambda q, u, v: (H(0x062B22), 60) if q == 'front' and abs(u - .5) < 0.11 and abs(v - .5) < 0.36 else (H(0x8CFFD6), 245) if q == 'front' and max(abs(u - .5), abs(v - .5)) < 0.36 else None); e.save()
    s = M('globe'); s.sphere((0, 0, 0), 1.0, H(0xFFFFFF), 40, 96); s.save()
    s = M('disc'); 
    for k in range(48): a, b = k / 48 * 2 * math.pi, (k + 1) / 48 * 2 * math.pi; s.quad([[0, 0, 0], [math.cos(a), math.sin(a), 0], [math.cos(b), math.sin(b), 0], [0, 0, 0]], [0, 0, 1], H(0xFFFFFF), 255)
    s.save()

# ================================================================== THE END
def theend():
    r = random.Random(31); m = M('endisle'); ES = [H(0xDDDFA5), H(0xD3D598), H(0xE3E5B4)]
    from mathutils import noise as NZ
    def top(x, z): d = math.hypot(x, z); return 1.6 * NZ.noise(Vector((x * 0.05, z * 0.05, 3))) + 1.5 * NZ.noise(Vector((x * 0.13, z * 0.13, 9))) - max(0, d - 34) * 0.35
    def bot(x, z): d = math.hypot(x, z); return -3 - 13 * max(0, 1 - (d / 46) ** 2) - 5 * NZ.noise(Vector((x * 0.09, z * 0.09, 20)))
    S = 1.6; n = 31; T = {}
    for i in range(-n, n + 1):
        for j in range(-n, n + 1):
            x, z = i * S, j * S
            if math.hypot(x, z) < 45 + 5 * NZ.noise(Vector((x * 0.08, z * 0.08, 0))): T[i, j] = (round(top(x, z) / 0.8) * 0.8, round(bot(x, z) / 0.8) * 0.8)
    for (i, j), (t, b) in T.items():
        x, z = i * S, j * S; q = r.choice(ES); h = S / 2
        m.quad([[x - h, t, z - h], [x - h, t, z + h], [x + h, t, z + h], [x + h, t, z - h]], [0, 1, 0], q, 12); m.quad([[x - h, b, z - h], [x - h, b, z + h], [x + h, b, z + h], [x + h, b, z - h]], [0, -1, 0], q * 0.6, 12)
        for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            o = T.get((i + dx, j + dz)); sx, sz = -dz, dx
            for lo, hi in ([(b, t)] if o is None else [(max(b, o[0]), t)] if o[0] < t else []) + ([(b, o[1])] if o and o[1] > b else []):
                y = lo
                while y < hi - 1e-6: y2 = min(hi, y + 1.6); m.quad([[x + (dx - sx) * h, y, z + (dz - sz) * h], [x + (dx + sx) * h, y, z + (dz + sz) * h], [x + (dx + sx) * h, y2, z + (dz + sz) * h], [x + (dx - sx) * h, y2, z + (dz - sz) * h]], [dx, 0, dz], r.choice(ES) * (0.92 - 0.25 * min(1, (hi - y) / 14)), 12); y = y2
    OB = H(0x15101F)
    for k in range(9):
        a = k / 9 * 2 * math.pi + 0.2; x, z, w, h = math.cos(a) * 27, math.sin(a) * 27, 2.2 + (k * 5 % 4) * 0.55, 17 + (k * 7 % 9) * 2.2
        for q in range(int(h / 1.5)):
            m.box((x, q * 1.5 + 0.5, z), (w * 2, 1.5, w * 2), OB, 90, r=0, grid=(4, 2), noise=0.5); m.box((x, q * 1.5 + 0.5, z), (w * 1.3, 1.5, w * 2.6), OB, 90, r=0, grid=(3, 2), noise=0.5); m.box((x, q * 1.5 + 0.5, z), (w * 2.6, 1.5, w * 1.3), OB, 90, r=0, grid=(3, 2), noise=0.5)
        y = int(h / 1.5) * 1.5 + 0.8; m.box((x, y, z), (1.4, 0.5, 1.4), H(0x3A3A3E), 30); m.box((x, y + 1.3, z), (0.8, 0.8, 0.8), H(0xFF8CF0), 245, R=rot(0.7, 0.4, 0.6)); m.box((x, y + 1.3, z), (1.25, 1.25, 1.25), H(0xD8A8FF), 170, R=rot(0.2, 0.9, 0.5), grid=(1, 1), skip='frontbacklefttopbottom')
    m.lathe([(3.2, 0.0), (3.2, 1.0), (2.6, 1.0), (2.6, 0.6)], H(0x2D2D31), 40, 16); m.box((0, 2.2, 0), (0.9, 4.4, 0.9), H(0x2D2D31), 40, grid=(2, 6))
    m.ao(3.0, 8, 0.6).save()
    f = M('endrock')
    for _ in range(26): a = r.random() * 6.28; d = r.random() ** 0.6 * 4; w = r.uniform(1.2, 2.6); f.box((math.cos(a) * d, r.uniform(-0.6, 0.3) - (4 - d) * 0.35, math.sin(a) * d), (w, w * r.uniform(0.7, 1.5), w), r.choice(ES), 12, r=0.05, grid=(2, 2), noise=0.05)
    f.ao(1.2, 12, 0.6).save()
    # the dragon: ours, in parts that hang off each other. Every part faces +z
    BK, GR, MEM = H(0x15131A), H(0x4A4652), H(0x2A2433); P = lambda q=BK, n=0.35: dict(a=60, noise=n)
    b = M('drg_body'); b.box((0, 0, 0), (2.4, 2.4, 5.6), BK, 60, grid=(6, 8), noise=0.35, r=0.3); [b.box((0, 1.45, -2.1 + k * 1.05), (0.28, 0.75, 0.7), GR, 60) for k in range(5)]
    for sx in (-1, 1): b.box((sx * 0.95, -1.5, 1.7), (0.6, 1.5, 0.7), BK, 60, R=rot(0.5), grid=(2, 4), noise=0.3); b.box((sx * 0.95, -2.35, 2.2), (0.6, 0.35, 1.1), GR, 60); b.box((sx * 1.15, -1.5, -1.9), (0.9, 1.7, 1.2), BK, 60, R=rot(0.7), grid=(3, 4), noise=0.3); b.box((sx * 1.15, -2.6, -1.4), (0.8, 0.4, 1.6), GR, 60)
    b.ao(0.8, 12, 0.5).save()
    b = M('drg_seg'); b.box((0, 0, 0), (0.95, 0.95, 1.0), BK, 60, grid=(3, 3), noise=0.35, r=0.12); b.box((0, 0.62, 0), (0.2, 0.42, 0.5), GR, 60); b.save()
    b = M('drg_head'); b.box((0, 0.15, 0.3), (1.6, 1.4, 1.6), BK, 60, grid=(5, 5), noise=0.35, r=0.15); b.box((0, 0.0, 1.9), (1.2, 0.55, 1.9), BK, 60, grid=(4, 5), noise=0.35, r=0.12)
    for sx in (-1, 1): b.box((sx * 0.5, 0.42, 1.12), (0.5, 0.26, 0.06), H(0xE070FF), 250, R=rot(0, 0, sx * 0.25), noise=0); b.box((sx * 0.52, 1.1, -0.2), (0.25, 0.75, 0.6), GR, 60, R=rot(-0.4)); b.box((sx * 0.35, 0.36, 2.6), (0.22, 0.2, 0.3), GR, 60); [b.box((sx * 0.48, -0.36, 1.4 + k * 0.4), (0.12, 0.26, 0.14), H(0xE8E4D8), 70) for k in range(4)]
    b.save()
    b = M('drg_jaw'); b.box((0, -0.12, 0.95), (1.1, 0.3, 1.9), BK, 60, grid=(4, 5), noise=0.35, r=0.08); b.box((0, 0.04, 0.9), (0.7, 0.06, 1.6), H(0x8A2FB8), 170); [b.box((sx * 0.45, 0.13, 0.6 + k * 0.42), (0.11, 0.24, 0.13), H(0xE8E4D8), 70) for k in range(3) for sx in (-1, 1)]; b.save()
    for nm, L, ch in (('drg_wing1', 4.2, 4.4), ('drg_wing2', 4.6, 3.4)):
        b = M(nm); b.box((L / 2, 0, 0), (L, 0.5, 0.5), GR, 60, grid=(6, 1), noise=0.2); nx = 10
        for i in range(nx):
            for j in range(8):
                x0, x1 = L * i / nx, L * (i + 1) / nx; f = lambda x, t: [x, -0.05 - 0.25 * math.sin(t * 3.14), -t * (ch * (1 - 0.25 * abs(math.sin(x / L * 6.28)) * t))]; p = [f(x0, j / 8), f(x0, (j + 1) / 8), f(x1, (j + 1) / 8), f(x1, j / 8)]; q = MEM * r.uniform(0.8, 1.25); b.quad(p, [0, 1, 0], q, 35); b.quad([[u[0], u[1] - 0.03, u[2]] for u in p], [0, -1, 0], q * 0.9, 35)
        for k in range(3): x = L * (k + 1) / 3; b.tube([(x, 0, 0), (x, -0.15, -ch * 0.92)], [0.14, 0.05], GR, 60, 6)
        b.save()

# ================================================================== THE LITTLE ONES' NUKES: the pot of gold, the candy bomb, the green hills
def coin_(m, c, k=1.0, R=None, lite=False):
    R = np.eye(3) if R is None else R; e = M('c')
    if lite: e.lathe([(.12, -.02), (.165, -.012), (.165, .012), (.14, .022), (.12, .012), (0, .012)], GOLD, 118, 11); m.add(e, c, R, k); return
    e.lathe([(0, -.022), (.15, -.022), (.165, -.012), (.165, .012), (.15, .022), (.135, .022), (.128, .013), (0, .013)], GOLD, 118, 22)
    for q in range(3): a = q * 2 * math.pi / 3 + math.pi / 2; e.sphere((.042 * math.cos(a), .014, .042 * math.sin(a)), .036, H(0xFFE07A), 118, 8, (1, .35, 1))
    e.box((.012, .018, -.07), (.016, .012, .07), H(0xFFE07A), 118); m.add(e, c, R, k)
def little():
    r = random.Random(17); m = M('coin'); coin_(m, (0, 0, 0)); m.save()
    IRON = H(0x23262B); m = M('pot'); m.lathe([(0, -.62), (.45, -.60), (.80, -.42), (1.0, -.08), (1.04, .22), (.96, .48), (.84, .60), (.84, .66), (.98, .70), (1.02, .76), (.98, .82), (.86, .82), (.80, .70), (.74, .40)], IRON, 88, 44)
    for k in range(3): a = k * 2 * math.pi / 3 + .5; m.tube([(math.cos(a) * .62, -.42, math.sin(a) * .62), (math.cos(a) * .82, -.80, math.sin(a) * .82), (math.cos(a) * .90, -.95, math.sin(a) * .90)], [.15, .11, .13], IRON, 88, 12)
    for sx in (-1, 1): m.tube([(sx * 1.0, .50, -.20), (sx * 1.20, .42, -.18), (sx * 1.27, .26, 0), (sx * 1.20, .42, .18), (sx * 1.0, .50, .20)], .05, GOLD, 118, 10)
    for q in range(3): a = q * 2 * math.pi / 3 + math.pi / 2; m.sphere((.17 * math.cos(a), .10 + .17 * math.sin(a), 1.02), .155, H(0x3FC24A), 60, 14, (1, 1, .35))
    m.box((.05, -.17, 1.01), (.06, .26, .08), H(0x3FC24A), 60, R=rot(0, 0, .25)); m.ao(.6, 16, .55).save()
    m = M('pot_gold'); m.sphere((0, .55, 0), .82, H(0xE0A020), 118, 26, (1, .55, 1))      # the heap: only its top shows
    for i in range(170): a = r.random() * 6.283; d = math.sqrt(r.random()) * .80; coin_(m, (math.cos(a) * d, .56 + .44 * math.sqrt(max(0, 1 - (d / .84) ** 2)) + r.uniform(-.02, .05), math.sin(a) * d), .85, rot(r.uniform(-.7, .7) + .5 * math.sin(a) * d, r.random() * 6, r.uniform(-.7, .7) - .5 * math.cos(a) * d), True)
    m.ao(.3, 10, .55).save()
    m = M('sack'); BR = H(0xB5122A)      # what the quick elf carries: one across, its middle at 0, tied shut
    prof = [(0, -.98), (.45, -.96), (.80, -.78), (1.0, -.40), (.99, -.02), (.84, .38), (.58, .72), (.32, .93), (.24, 1.02), (.27, 1.10), (.44, 1.26), (.56, 1.42), (.46, 1.38), (.20, 1.16)]      # one soft curve through these, so no edge shows
    def soft(p, k=5):
        q = [p[0]] + p + [p[-1]]; o = []
        for i in range(1, len(q) - 2):
            for j in range(k): u = j / k; o.append(tuple(max(0, .5 * (2 * q[i][e] + (q[i + 1][e] - q[i - 1][e]) * u + (2 * q[i - 1][e] - 5 * q[i][e] + 4 * q[i + 1][e] - q[i + 2][e]) * u * u + (3 * q[i][e] - q[i - 1][e] - 3 * q[i + 1][e] + q[i + 2][e]) * u ** 3)) if e == 0 else .5 * (2 * q[i][e] + (q[i + 1][e] - q[i - 1][e]) * u + (2 * q[i - 1][e] - 5 * q[i][e] + 4 * q[i + 1][e] - q[i + 2][e]) * u * u + (3 * q[i][e] - q[i - 1][e] - 3 * q[i + 1][e] + q[i + 2][e]) * u ** 3) for e in (0, 1)))
        return o + [p[-1]]
    m.lathe(soft(prof), BR, 26, 40)
    m.lathe([(.25, .94), (.34, .96), (.34, 1.07), (.25, 1.09)], GOLD, 60, 24); m.box((.30, -.25, .86), (.42, .38, .10), H(0x1E8A3C), 12, R=rot(-.12, .32, .15), r=.05); m.ao(.5, 12, .55).save()
    m = M('pot_jets')      # what hides under the pot
    for k in range(4):
        a = k * math.pi / 2 + math.pi / 4; c = (math.cos(a) * .42, -.62, math.sin(a) * .42); m.lathe([(.30, -.62), (.16, -.12), (.18, 0), (.18, .2)], H(0x8C5A1E), 118, 20, c=c); m.lathe([(.15, -.12), (.285, -.61)], H(0xFFB060), 210, 20, c=c)
    m.lathe([(.66, -.16), (.70, -.10), (.70, .02), (.60, .10)], GOLD, 118, 32, c=(0, -.52, 0)); m.save()
    # THE CANDY BOMB: nose up (+y), 4.6 m, a candy cane that means it
    m = M('candybomb'); WH, RD, GN = H(0xFFFFFF), H(0xD8121E), H(0x149140)
    def cane(t, y): return RD if (t / (2 * math.pi) * 5 + y * .62) % 1 < .5 else WH
    ys = np.linspace(.75, 3.0, 26); body = [(.98, .30), (1.0, .75)]; m.lathe([(.55, -.15), (.80, .05), (.96, .30), (1.0, .75)], cane, 100, 60); m.lathe([(1.0, y) for y in ys], cane, 100, 60); m.lathe([(1.0, 3.0), (.97, 3.3), (.88, 3.62), (.72, 3.95), (.50, 4.22)], cane, 100, 60); m.lathe([(.53, 4.18), (.44, 4.34), (.26, 4.50), (0, 4.58)], GOLD, 118, 40)
    for y in (.72, 2.96): m.lathe([(1.0, y - .10), (1.05, y - .07), (1.05, y + .07), (1.0, y + .10)], GOLD, 118, 48)
    m.lathe([(1.0, 1.72), (1.035, 1.74), (1.035, 2.00), (1.0, 2.02)], GN, 80, 48)      # the ribbon and its bow
    for sx in (-1, 1): m.sphere((sx * .34, 1.88, 1.10), .30, GN, 80, 18, (1.15, .72, .5)); m.sphere((sx * .36, 1.88, 1.16), .17, GN * .5, 60, 14, (1.1, .7, .5)); m.box((sx * .22, 1.42, 1.10), (.20, .75, .05), GN, 80, R=rot(0, 0, sx * .28))
    m.sphere((0, 1.88, 1.14), .15, H(0x1DB653), 80, 14)
    for k in range(4):
        R = rot(0, k * math.pi / 2, 0); m.box(R @ np.array([1.02, -.30, 0]), (.95, 1.25, .10), GN, 90, R=R, r=.04); m.box(R @ np.array([1.42, -.42, 0]), (.14, 1.1, 1.75), RD, 90, R=R, r=.05)
    m.lathe([(.62, -.75), (.34, -.12), (.40, .05)], H(0x55585E), 118, 28); m.lathe([(.33, -.14), (.60, -.73)], H(0xFFB060), 210, 28)
    m.box((-.80, 2.45, .72), (.62, .40, .03), H(0xFFF3D2), 30, R=rot(0, -.84, .12)); m.lathe([(0, 0), (.055, .0), (.055, .02), (0, .02)], H(0x7A5A20), 40, 10, c=(-.62, 2.55, .90), R=rot(1.57, -.84, 0)); m.ao(.7, 18, .5).save()
    # the green hills, the wall, the white cottage. The pot stands at 0 0 0
    m = M('hills')
    def hgt(x, z): d = math.hypot(x, z); return min(1, max(0, d - 6) / 16) * (2.2 * math.sin(x * .085 + 1) * math.cos(z * .075 + .4) + 1.2 * math.sin(x * .19 + z * .12) + .6) + max(0, d - 34) * .22 + .05 * math.sin(x * 1.3) * math.cos(z * 1.1)
    n = 44; s = 2.32
    for i in range(n):
        for j in range(n):
            x, z = (i - n / 2) * s, (j - n / 2) * s; p = [[a, hgt(a, b), b] for a, b in ((x, z), (x, z + s), (x + s, z + s), (x + s, z))]; e = .4; nn = [np.array([hgt(a - e, b) - hgt(a + e, b), 2 * e, hgt(a, b - e) - hgt(a, b + e)]) for a, _, b in p]; nn = np.array([v / np.linalg.norm(v) for v in nn]); f = .5 + .5 * math.sin(x * .16 + 2 * math.cos(z * .09)); m.quad(p, nn, (H(0x3FA23A) * f + H(0x67BE45) * (1 - f)) * r.uniform(.94, 1.04), 14)
    def clover(x, z, k, four=False):
        y = hgt(x, z); N_ = 4 if four else 3; t = r.random() * 6; lean = r.uniform(-.25, .25); m.tube([(x, y, z), (x + lean * k * .3, y + k, z)], .012 + .01 * k, H(0x2F8A34), 14, 5)
        for q in range(N_): a = t + q * 2 * math.pi / N_; m.sphere((x + lean * k * .3 + math.cos(a) * k * .34, y + k, z + math.sin(a) * k * .34), k * .33, (H(0x2FA03A) if not four else H(0x59D94E)) * r.uniform(.9, 1.1), 40, 6, (1, .28, 1))
    for _ in range(120):
        a, d = r.random() * 6.283, 1.5 + 9 * r.random() ** .8; x, z = math.cos(a) * d, math.sin(a) * d
        if not (abs(x) < 1.1 and 1 < z < 9): clover(x, z, r.uniform(.12, .30), r.random() < .06)
    for _ in range(150): a, d = r.random() * 6.283, r.uniform(2.5, 20); x, z = math.cos(a) * d, math.sin(a) * d; y = hgt(x, z); m.sphere((x, y + .10, z), .055, r.choice((H(0xFFFFFF), H(0xFFE25A), H(0xF49AD0))), 30, 5, (1, .5, 1))
    for _ in range(330): a, d = r.random() * 6.283, r.uniform(1.6, 13); x, z = math.cos(a) * d, math.sin(a) * d; h = r.uniform(.12, .34); w = .03; y = hgt(x, z); t = r.random() * 3; dx, dz = math.cos(t) * w, math.sin(t) * w; q = r.uniform(-.1, .1); m.quad([[x - dx, y, z - dz], [x + dx, y, z + dz], [x + q, y + h, z + q], [x + q, y + h, z + q]], [0, 1, 0], H(0x4DB13E) * r.uniform(.8, 1.15), 12)
    for k in range(74):      # a wall of field stones
        x = -15 + k * .42; z = -7.5 + 1.6 * math.sin(k * .13); y = hgt(x, z)
        if 30 < k < 36: continue
        for q in range(3): m.box((x + r.uniform(-.06, .06), y + .16 + q * .28, z + r.uniform(-.05, .05)), (.46, .30, .5), H(0x8B8D88) * r.uniform(.75, 1.1), 12, R=rot(r.uniform(-.1, .1), r.uniform(-.3, .3), r.uniform(-.1, .1)), r=.09)
    y = hgt(-9, -15); c = M('c'); c.box((0, 1.1, 0), (6.4, 2.2, 3.6), H(0xF6F2E6), 20, r=.05, grid=(6, 3))      # the cottage
    for sz in (-1, 1): c.box((0, 2.95, sz * .98), (7.2, .42, 2.9), H(0xC79A4A), 10, R=rot(sz * .72), grid=(18, 5), noise=.16, r=.12)
    c.box((0, 3.78, 0), (7.1, .3, .5), H(0xA87B34), 10, grid=(18, 1), noise=.2, r=.1); [c.box((sx * 2.9, 2.5, 0), (.5, 2.3, 1.6), H(0xF6F2E6), 20) for sx in (-1, 1)]; c.box((2.2, 4.1, 0), (.7, 1.1, .7), H(0x8B8D88), 12); c.box((0, .95, 1.83), (.95, 1.9, .1), H(0x1E8A3C), 50); [(c.box((sx * 1.9, 1.25, 1.83), (.9, .8, .1), H(0x1E8A3C), 40), c.box((sx * 1.9, 1.25, 1.88), (.7, .6, .06), H(0xFFD98A), 200)) for sx in (-1, 1)]; m.add(c, (-9, y - .1, -15), rot(0, .35, 0), 1.15)
    for _ in range(46):
        a, d = r.random() * 6.283, r.uniform(19, 44); x, z = math.cos(a) * d, math.sin(a) * d
        if math.hypot(x + 9, z + 15) < 7: continue
        y = hgt(x, z); h = r.uniform(2.2, 4.2); m.tube([(x, y - .2, z), (x, y + h * .5, z)], .16, H(0x5B4028), 10, 6)
        for q in range(4): m.sphere((x + r.uniform(-.7, .7), y + h * (.55 + .16 * q), z + r.uniform(-.7, .7)), h * r.uniform(.24, .34), H(0x2C7F34) * r.uniform(.85, 1.2), 10, 8)
    m.ao(1.2, 7, .55).save()

# ================================================================== THE JAIL: a cell, a wall to be photographed at, a key, a policeman's glasses
def jail():
    r = random.Random(23); ST, DK = H(0x6E7480), H(0x3A3E47)
    m = M('cell')      # its floor's middle at 0, 2.5 m across, 2.75 high
    for y, h in ((-.06, .16), (2.70, .20)): m.box((0, y, 0), (2.66, h, 2.66), DK, 90, r=.03, grid=(5, 1) if y > 1 else (6, 6), noise=.12)
    for k in range(8):
        t = -1.2 + k * 2.4 / 7
        for c in ((t, 1.2), (t, -1.2), (1.2, t), (-1.2, t)): m.tube([(c[0], 0, c[1]), (c[0], 2.62, c[1])], .042, ST, 112, 8)
    for y in (.72, 1.94):
        for sx in (-1, 1): m.box((0, y, sx * 1.2), (2.44, .10, .10), ST, 105, r=.02); m.box((sx * 1.2, y, 0), (.10, .10, 2.44), ST, 105, r=.02)
    m.box((.69, .98, 1.25), (.25, .25, .10), H(0xC8952E), 118, r=.03); m.lathe([(0, 0), (.036, 0), (.036, .01), (0, .01)], H(0x14110C), 20, 14, c=(.69, 1.0, 1.297), R=rot(1.5708)); m.box((.69, .945, 1.302), (.026, .075, .008), H(0x14110C), 20)
    m.ao(.5, 12, .5).save()
    m = M('mugwall'); CR, LN = H(0xD9D2BE), H(0x33363C)      # the wall at z 0, looking at +z, a line every 20 cm, a long one every 60
    m.box((0, 1.9, -.10), (7, 4.2, .2), CR, 14, r=0, grid=(14, 8), noise=.025)
    for k in range(1, 19): L = k % 3 == 0; m.box((0, k * .2, .004), (6.8 if L else 6.4, .030 if L else .010, .008), LN if L else H(0x8A8576), 14, r=0)
    m.box((0, -.05, 2.6), (7, .1, 5.4), H(0x4C5058), 60, r=0, grid=(10, 8), noise=.06); m.save()
    m = M('slate'); m.box((0, 0, 0), (.86, .46, .035), H(0x15171B), 40, r=.01); [m.box((sx * .42, 0, .002), (.03, .48, .045), H(0xE8E4D8), 40, r=.01) for sx in (-1, 1)]; [m.box((0, sy * .23, .002), (.87, .03, .045), H(0xE8E4D8), 40, r=.01) for sy in (-1, 1)]; m.save()
    m = M('key'); G = H(0xF0B83A); m.lathe([(.075, -.022), (.13, -.022), (.13, .022), (.075, .022), (.075, -.022)], G, 118, 24, c=(0, 0, 0), R=rot(1.5708)); m.tube([(0, -.12, 0), (0, -.56, 0)], .024, G, 118, 10); m.box((.075, -.52, 0), (.13, .055, .035), G, 118, r=.008); m.box((.060, -.42, 0), (.10, .055, .035), G, 118, r=.008); m.lathe([(.03, -.02), (.04, 0), (.03, .02)], G, 118, 14, c=(0, -.16, 0)); m.save()
    m = M('shades'); BL = H(0x0B0C10)      # 1 across; the bridge at 0, looking at +z
    for sx in (-1, 1): m.sphere((sx * .25, -.02, 0), .235, BL, 126, 22, (1, .78, .16)); m.tube([(sx * (.25 + .24 * math.cos(a)), -.02 + .19 * math.sin(a), .015) for a in np.linspace(0, 6.283, 25)], .016, G, 118, 6); m.tube([(sx * .49, .05, 0), (sx * .54, .05, -.10), (sx * .55, .02, -.46)], .017, G, 118, 6)
    m.tube([(-.06, .07, .02), (0, .095, .03), (.06, .07, .02)], .017, G, 118, 6); m.save()
    m = M('badge'); 
    for k in range(5): a = k * 2 * math.pi / 5 + math.pi / 2; b = a + math.pi / 5; c = a - math.pi / 5; q = lambda t, d: [math.cos(t) * d, math.sin(t) * d, 0 if d else .10]; m.quad([q(a, .5), q(b, .21), q(0, 0), q(0, 0)], [-math.sin(a) * .35, math.cos(a) * .35, .87], G, 118); m.quad([q(a, .5), q(0, 0), q(c, .21), q(c, .21)], [math.sin(a) * .35, -math.cos(a) * .35, .87], G * .85, 118); m.sphere((math.cos(a) * .5, math.sin(a) * .5, 0), .055, G, 118, 10)
    m.save()

# ================================================================== THE NETHER: Santa's trapdoor, the long way down, and what waits there
def nether():
    r = random.Random(66); WD, W2, RD = H(0x8A5A30), H(0x6B4423), H(0xB5122A); NR = [H(0x6E2525), H(0x5A1C1E), H(0x7D302C), H(0x4A1518)]; LAVA = H(0xFF7A18)
    m = M('trapstage')      # the top at y .9, a hole of 1.3 x 1.3 round 0 0, open at z +
    def plank(x0, x1, z0, z1):
        n = max(1, round((x1 - x0) / .28)); w = (x1 - x0) / n
        for k in range(n): m.box((x0 + (k + .5) * w, .84, (z0 + z1) / 2), (w * .96, .12, z1 - z0), (WD if k % 2 else W2) * r.uniform(.88, 1.12), 22, r=.015, grid=(1, 4), noise=.07)
    plank(-2.4, -.66, -1.5, 1.5); plank(.66, 2.4, -1.5, 1.5); plank(-.66, .66, -1.5, -.66); plank(-.66, .66, .66, 1.5)
    for z in (-1.5, 1.5): m.box((0, .40, z), (4.8, .80, .08), RD, 14, r=.01, grid=(12, 2), noise=.05); m.box((0, .76, z * 1.02), (4.86, .10, .10), GOLD, 100, r=.02)
    for x in (-2.4, 2.4): m.box((x, .40, 0), (.08, .80, 3.0), RD, 14, r=.01, grid=(8, 2), noise=.05); m.box((x * 1.012, .76, 0), (.10, .10, 3.06), GOLD, 100, r=.02)
    for sx in (-1, 1): m.box((sx * .68, .42, 0), (.05, .80, 1.36), H(0x2A0A08), 10, r=0, paint=lambda f, u, v: (LAVA * (.25 + .5 * (1 - v)), 190) if v < .5 else None, grid=(1, 4)); m.box((0, .42, sx * .68), (1.36, .80, .05), H(0x2A0A08), 10, r=0, paint=lambda f, u, v: (LAVA * (.25 + .5 * (1 - v)), 190) if v < .5 else None, grid=(1, 4))
    m.quad([[-.66, .03, -.66], [-.66, .03, .66], [.66, .03, .66], [.66, .03, -.66]], [0, 1, 0], LAVA, 245); m.ao(.4, 10, .45).save()
    m = M('trapleaf')      # hinged at x 0, goes to +x; its top at y 0
    for k in range(4): m.box((.08 + k * .163, -.05, 0), (.155, .10, 1.28), (WD if k % 2 else W2) * 1.05, 22, r=.012, noise=.06, grid=(1, 4))
    for z in (-.42, .42): m.box((.33, .005, z), (.60, .03, .09), H(0x3C4048), 100, r=.01)
    m.save()
    m = M('leverbase'); m.box((0, .06, 0), (.50, .12, .34), H(0x3C4048), 100, r=.03); [m.box((0, .22, sz * .11), (.34, .30, .05), H(0x3C4048), 100, r=.03) for sz in (-1, 1)]; m.save()
    m = M('leverarm'); m.tube([(0, 0, 0), (0, .86, 0)], .034, H(0x9AA0AA), 115, 10); m.sphere((0, .93, 0), .105, H(0xE01822), 110, 18); m.save()
    # the way down: 24 m of it, the next piece fits on top
    m = M('hellshaft'); n, R0, S = 26, 5.0, 1.0
    for j in range(24):
        for i in range(n):
            a = (i + .5) / n * 2 * math.pi; d = R0 + r.uniform(-.55, .35); w = 2 * math.pi * R0 / n * 1.12; q = r.choice(NR) * r.uniform(.8, 1.15); hot = math.sin(i * .9 + 2.2 * math.sin(j * math.pi / 12)) > .93; crack = r.random() < .05
            if hot or crack: q, al = LAVA * r.uniform(.8, 1.05), 235
            else: al = 10
            m.box((math.cos(a) * (d + .5), j * S + .5, math.sin(a) * (d + .5)), (1.0, S * 1.02, w), q, al, r=0, R=rot(0, -a, 0), noise=.10, grid=(1, 1) if al > 100 else (1, 2), skip='rightbottomtop' if r.random() < .6 else 'right')
            if r.random() < .035: m.box((math.cos(a) * (d - .2), j * S + .5, math.sin(a) * (d - .2)), (.7, .7, .7), H(0xFFD890), 232, r=0, R=rot(0, -a, 0), grid=(2, 2), noise=.25)
    m.save()
    # the place: a cave floor of blocks round 0, a lake of lava, pillars, a wall and a fall of lava behind
    m = M('hell'); S = .8; T = {}
    from mathutils import noise as NZ
    for i in range(-26, 27):
        for j in range(-26, 27):
            x, z = i * S, j * S; d = math.hypot(x, z * 1.1); y = round((.9 * NZ.noise(Vector((x * .16, z * .16, 5))) * min(1, max(0, d - 3) / 4) + max(0, d - 15) * .5) / .4) * .4
            if d > 4.2 and NZ.noise(Vector((x * .11 + 4, z * .11, 1))) > .10 and d < 17: y = None      # the lake
            T[i, j] = y
    for (i, j), y in T.items():
        x, z = i * S, j * S; h = S / 2
        if y is None: m.quad([[x - h, -.55, z - h], [x - h, -.55, z + h], [x + h, -.55, z + h], [x + h, -.55, z - h]], [0, 1, 0], LAVA * r.uniform(.78, 1.08), 240); continue
        q = r.choice(NR) * r.uniform(.85, 1.15); m.quad([[x - h, y, z - h], [x - h, y, z + h], [x + h, y, z + h], [x + h, y, z - h]], [0, 1, 0], q, 10)
        for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            o = T.get((i + dx, j + dz), y); o = -.6 if o is None else o
            if o < y: sx, sz = -dz, dx; m.quad([[x + (dx - sx) * h, o, z + (dz - sz) * h], [x + (dx + sx) * h, o, z + (dz + sz) * h], [x + (dx + sx) * h, y, z + (dz + sz) * h], [x + (dx - sx) * h, y, z + (dz - sz) * h]], [dx, 0, dz], q * .7, 10)
    for k in range(17):      # the walls round it, with pillars of basalt
        a = k / 17 * 2 * math.pi + .1; 
        for q in range(3): d = 17 + r.uniform(-1, 2.5) + q * 1.6; w = r.uniform(3, 5.5); h = r.uniform(8, 20); m.box((math.cos(a + q * .12) * d, h / 2 - 1, math.sin(a + q * .12) * d), (w, h, w), r.choice(NR) * .8, 10, r=0, R=rot(0, -a, 0), grid=(4, 9), noise=.22, skip='bottom')
    for k in range(9): a = k * 2.4 + 1; d = 8 + k % 4 * 1.7; h = r.uniform(2.5, 7); [m.box((math.cos(a) * d + ox * .5, h * f / 2 - .5, math.sin(a) * d + oz * .5), (.52, h * f, .52), H(0x36343C) * r.uniform(.85, 1.2), 30, r=0, grid=(1, 6), noise=.18) for ox, oz, f in ((0, 0, 1), (1, 0, .7), (0, 1, .8), (-1, 0, .5))]
    for x in (-7.5, 6.5): m.box((x, 7, -14.6), (2.2, 15, .6), LAVA, 240, r=0, grid=(5, 24), noise=.18)      # two falls of lava
    for k in range(13): a, d = r.random() * 6.283, r.uniform(4, 14); y = r.uniform(8, 12); [m.box((math.cos(a) * d + r.uniform(-.6, .6), y - q * .5, math.sin(a) * d + r.uniform(-.6, .6)), (.7, .7, .7), H(0xFFD890), 230, r=0, grid=(2, 2), noise=.3) for q in range(4)]
    m.ao(1.4, 8, .5).save()
    m = M('horns')      # his head's middle at 0
    for sx in (-1, 1): m.tube([(sx * .15, 0, 0), (sx * .22, .07, .01), (sx * .245, .16, .03), (sx * .215, .25, .05)], [.052, .044, .030, .006], H(0xC4101C), 105, 12)
    m.save()
    m = M('trident'); RG = H(0xD01420); m.tube([(0, -.95, 0), (0, .55, 0)], .024, H(0x2A1A1C), 60, 10); m.tube([(-.17, .92, 0), (-.17, .66, 0), (-.10, .56, 0), (0, .54, 0), (.10, .56, 0), (.17, .66, 0), (.17, .92, 0)], .024, RG, 110, 10); m.tube([(0, .52, 0), (0, .98, 0)], .024, RG, 110, 10)
    for x, y in ((-.17, .92), (0, .98), (.17, .92)): m.lathe([(.055, 0), (0, .13)], RG, 110, 10, c=(x, y, 0))
    m.save()

GEN = {f.__name__: f for f in (beast, show, jail, nether, little, jenny, ball, santa, warroom, stadium, rocket, forge, village, props, theend)}
for k in ONLY or GEN: GEN[k]()
print('DONE', flush=True)
