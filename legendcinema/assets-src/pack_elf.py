"""THE ELF of the movies (and, with KIND=leprechaun, THE LEPRECHAUN made out of him: a top hat for the pointed one, a ginger beard, a green coat, a belly), from what CANDY FACTORY LEGENDS already has: its sculpt (kit-src/hunyuan/elf_worker_green.glb) made light, with a new clean texture, on the 18 bones of its game elf.
blender -b -t 16 --factory-startup -P pack_elf.py -- <candyfactorylegends> <mesh/elf.elf> <textures/elf.png> [folder for a look]
'ELF1' u32 points, u32 indices; per point: 3 f32 place, 3 i8 normal, i8 brow (how much it goes with an angry brow, the sign is the side), 2 u16 uv, 4 u8 bones, 4 u8 weights; u16 indices. Gzip. Metres, +y up, facing +z, T pose."""
import bpy, sys, struct, gzip, math, os, numpy as np
from mathutils import Vector
from mathutils.kdtree import KDTree
A = sys.argv[sys.argv.index('--') + 1:]; CF, OUT, PNG = A[:3]; LEP = os.environ.get('KIND') == 'leprechaun'; WANT, TEX = 17000 if LEP else 14000, 1024
BONES = ['root', 'hips', 'spine', 'chest', 'neck', 'head', 'upper_arm_L', 'forearm_L', 'hand_L', 'upper_arm_R', 'forearm_R', 'hand_R', 'thigh_L', 'shin_L', 'foot_L', 'thigh_R', 'shin_R', 'foot_R']
S = bpy.context.scene; bpy.ops.object.select_all(action='SELECT'); bpy.ops.object.delete()
def load(f): old = set(bpy.data.objects); bpy.ops.import_scene.gltf(filepath=f); return [o for o in bpy.data.objects if o not in old]
def only(o):
    bpy.ops.object.select_all(action='DESELECT'); o.select_set(True); bpy.context.view_layer.objects.active = o
def box(o): P = np.array([o.matrix_world @ v.co for v in o.data.vertices]); return P.min(0), P.max(0)
rig = load(CF + '/assets/models/characters/elf_01.glb'); old = next(o for o in rig if o.type == 'MESH' and len(o.data.polygons) > 5000); next(o for o in rig if o.type == 'ARMATURE').data.pose_position = 'REST'; bpy.context.view_layer.update()
hi = next(o for o in load(CF + '/kit-src/hunyuan/elf_worker_green.glb') if o.type == 'MESH'); a, b = box(old), box(hi); k = (a[1][2] - a[0][2]) / (b[1][2] - b[0][2]); only(hi); M = hi.matrix_world.copy(); hi.parent = None; hi.matrix_world = M; bpy.ops.object.transform_apply(location=True, rotation=True, scale=True)
sh = (a[0] + a[1]) / 2 - (b[0] + b[1]) / 2 * k
for v in hi.data.vertices: v.co = v.co * k + Vector(sh)
print('FIT scale', round(k, 4), 'left over', np.round(np.abs(np.array(box(hi)) - np.array(a)).max(), 4))
def glow(name, col):
    m = bpy.data.materials.new(name); m.use_nodes = True; t = m.node_tree; e = t.nodes.new('ShaderNodeEmission'); e.inputs[0].default_value = (*[c ** 2.2 for c in col], 1); t.links.new(e.outputs[0], next(x for x in t.nodes if x.type == 'OUTPUT_MATERIAL').inputs['Surface']); return m
if LEP:      # -y is where he looks, +z up
    import bmesh, random; rd = random.Random(5); bm = bmesh.new(); bm.from_mesh(hi.data)
    bmesh.ops.delete(bm, geom=[v for v in bm.verts if v.co.z > .806 + .10 * v.co.y], context='VERTS'); bm.to_mesh(hi.data); bm.free()
    for v in hi.data.vertices:
        c = v.co
        if c.z < .44 and abs(c.x) < .21: k2 = 1 + .30 * math.exp(-((c.z - .315) / .075) ** 2); c.x *= k2; c.y *= k2 * (1.06 if c.y < 0 else 1)
        d2 = (c.x / .040) ** 2 + ((c.z - .612) / .036) ** 2
        if d2 < 4 and c.y < -.15: g2 = .5 * math.exp(-d2); c.x *= 1 + g2; c.z = .612 + (c.z - .612) * (1 + g2); c.y -= .030 * g2 * 2
    NEW = []
    def part(o, mats):
        o.data.materials.clear(); [o.data.materials.append(x) for x in mats]; g = o.vertex_groups.new(name='HEADONLY'); g.add(range(len(o.data.vertices)), 1, 'REPLACE'); NEW.append(o); return o
    def lathe(name, prof, seg=56, sq=1.0):      # (radius, height, material)
        P = [(math.cos(a) * r, math.sin(a) * r * sq, h) for r, h, _ in prof for a in [2 * math.pi * i / seg for i in range(seg)]]; F = [(k * seg + i, k * seg + (i + 1) % seg, (k + 1) * seg + (i + 1) % seg, (k + 1) * seg + i) for k in range(len(prof) - 1) for i in range(seg)]; me = bpy.data.meshes.new(name); me.from_pydata(P, [], F); o = bpy.data.objects.new(name, me); S.collection.objects.link(o)
        return o, [prof[k][2] for k in range(len(prof) - 1) for _ in range(seg)]
    G, BLK, GLD = glow('hatgreen', (.07, .42, .15)), glow('black', (.055, .05, .055)), glow('gold', (1, .76, .18)); G2 = glow('hatlow', (.045, .30, .10))
    prof = [(.001, .800, 1), (.20, .800, 1), (.300, .822, 1), (.318, .838, 0), (.312, .850, 0), (.205, .826, 0), (.196, .834, 2), (.200, .905, 0), (.204, .910, 0), (.206, 1.02, 0), (.226, 1.135, 0), (.236, 1.162, 0), (.226, 1.176, 0), (.12, 1.180, 0), (.001, 1.182, 0)]
    hat, ids = lathe('hat', prof, 64, 1.02); part(hat, [G, G2, BLK]); [setattr(p, 'material_index', i) for p, i in zip(hat.data.polygons, ids)]
    for w, h, t in ((.12, .10, .02), (.076, .058, .026)):
        bpy.ops.mesh.primitive_cube_add(size=1, location=(0, -.204, .868)); o = bpy.context.object; o.scale = (w, t, h); bpy.ops.object.transform_apply(location=True, rotation=False, scale=True); part(o, [GLD if w > .1 else BLK])
    for q in range(3):      # a shamrock in the band
        a = q * 2 * math.pi / 3 + math.pi / 2; bpy.ops.mesh.primitive_uv_sphere_add(segments=14, ring_count=8, radius=.027, location=(.150 + .026 * math.cos(a), -.150, .880 + .026 * math.sin(a))); o = bpy.context.object; o.scale = (1, .45, 1); bpy.ops.object.transform_apply(location=False, rotation=False, scale=True); part(o, [glow('clover', (.35, .85, .25))])
    # the hat sits a little crooked, as on somebody who has been jumping up and down
    from mathutils import Matrix; T = Matrix.Translation((0, -.004, .768)) @ Matrix.Rotation(math.radians(5), 4, 'Y') @ Matrix.Rotation(math.radians(-4), 4, 'X') @ Matrix.Translation((0, .012, -.80)); [o.data.transform(T) for o in NEW]
    # the beard: curls from ear to ear, a point at the chin
    tones = [glow('b%d' % i, c) for i, c in enumerate(((.86, .30, .05), (.95, .39, .08), (.74, .23, .035)))]; K0 = KDTree(len(hi.data.vertices)); [K0.insert(v.co, v.index) for v in hi.data.vertices]; K0.balance()
    def skin(x, z):      # how far forward the face is here
        P = [hi.data.vertices[i].co for _, i, d in K0.find_n(Vector((x, -.24, z)), 24) if abs(hi.data.vertices[i].co.x - x) < .03]; return min((p.y for p in P), default=-.10)
    def curl(x, y, z, r, turn):      # a ball with a groove that winds round it
        bpy.ops.mesh.primitive_uv_sphere_add(segments=22, ring_count=14, radius=1, location=(0, 0, 0)); o = bpy.context.object
        for v in o.data.vertices: a = math.atan2(v.co.z, v.co.x); d = math.hypot(v.co.x, v.co.z); v.co *= 1 - .13 * max(0, math.sin(a * 1 + d * 9 * turn)) ** 3; v.co *= r; v.co.y *= .85; v.co += Vector((x, y, z))
        part(o, [rd.choice(tones)])
    for row, (n, w, top, low, r) in enumerate(((17, .205, .625, .497, .034), (13, .172, .585, .455, .040), (9, .115, .505, .415, .042), (4, .050, .415, .372, .040), (1, 0, .335, .335, .034))):
        for i in range(n):
            u = 0 if n == 1 else i / (n - 1) * 2 - 1; x = w * math.sin(u * math.pi / 2 * .98); z = top + (low - top) * math.cos(u * math.pi / 2) ** .8; f = min(-.02, skin(x, max(.525, z))); y = f * (1 - .35 * abs(u) ** 3) - .004 + (.012 * row if row else 0); curl(x + rd.uniform(-.004, .004), y, z, r * rd.uniform(.88, 1.12), rd.choice((-1, 1)))
    for sx in (-1, 1):
        for k in range(3): curl(sx * (.212 + .004 * k), -.045 + .04 * k, .665 + .038 * (k % 2) + .02 * k, .034, sx)      # the sideburns
    bpy.ops.object.select_all(action='DESELECT'); [o.select_set(True) for o in NEW]; hi.select_set(True); bpy.context.view_layer.objects.active = hi; bpy.ops.object.join()
only(hi); bpy.ops.object.duplicate(); lo = bpy.context.object; w = lo.modifiers.new('w', 'WELD'); w.merge_threshold = 1e-5; bpy.ops.object.modifier_apply(modifier='w'); n = sum(len(p.vertices) - 2 for p in lo.data.polygons); d = lo.modifiers.new('d', 'DECIMATE'); d.ratio = WANT / n; bpy.ops.object.modifier_apply(modifier='d')
for p in lo.data.polygons: p.use_smooth = True
bpy.ops.object.mode_set(mode='EDIT'); bpy.ops.mesh.select_all(action='SELECT'); bpy.ops.uv.smart_project(angle_limit=math.radians(66), island_margin=.004); bpy.ops.object.mode_set(mode='OBJECT')
# ---- the texture: the sculpt's colours on the new layout, with a soft shadow in the folds
S.render.engine = 'CYCLES'; S.cycles.device = 'CPU'; S.cycles.samples = 1; mat = hi.data.materials[0]; nt = mat.node_tree; bs = next(x for x in nt.nodes if x.type == 'BSDF_PRINCIPLED'); base = bs.inputs['Base Color'].links[0].from_socket; em = nt.nodes.new('ShaderNodeEmission'); nt.links.new(base, em.inputs[0]); out = next(x for x in nt.nodes if x.type == 'OUTPUT_MATERIAL'); surf = out.inputs['Surface'].links[0].from_socket; nt.links.new(em.outputs[0], out.inputs['Surface'])
m2 = bpy.data.materials.new('elf'); m2.use_nodes = True; lo.data.materials.clear(); lo.data.materials.append(m2)
def bake(kind, samples, sel):
    im = bpy.data.images.new(kind, TEX, TEX, float_buffer=kind == 'POSITION'); t = m2.node_tree.nodes.new('ShaderNodeTexImage'); t.image = im; m2.node_tree.nodes.active = t; S.cycles.samples = samples; bpy.ops.object.select_all(action='DESELECT'); lo.select_set(True); bpy.context.view_layer.objects.active = lo
    if sel: hi.select_set(True)
    old.hide_render = True; hi.hide_render = not sel; bpy.ops.object.bake(type=kind, use_selected_to_active=sel, cage_extrusion=.006, max_ray_distance=.02, margin=10); p = np.empty(TEX * TEX * 4, np.float32); im.pixels.foreach_get(p); return p.reshape(TEX, TEX, 4)
col = bake('EMIT', 4, True); ao = bake('AO', 24, False);
if LEP: where = bake('POSITION', 1, False)
col[..., :3] *= (.55 + .45 * np.clip(ao[..., :1] * 1.15, 0, 1)); col[..., 3] = 1
if LEP:      # new clothes: by what colour it was and where on him it is
    x, y, z = where[..., 0], where[..., 1], where[..., 2]; r, g, b = [col[..., i] for i in range(3)]; mx = np.maximum(np.maximum(r, g), b) + 1e-6; lum = mx.copy(); head = z > .505; new = col[..., :3].copy()
    green = (g > r * 1.25) & (g > b * 1.25); red = (r > g * 2.2) & (r > b * 2.0) & (b > g * .45); yellow = (r > b * 1.5) & (g > b * 1.35) & (g > r * .62) & ~green; eye = head & (np.hypot((np.abs(x) - .115) / .062, (z - .667) / .066) < 1) & (y < -.05); mine = (z > .80) | (((x / .24) ** 2 + ((z - .5) / .2) ** 2 < 1.6) & (r > .5) & (g < .62 * r) & (b < .2 * r) & head)
    def dye(w, c): new[w] = (np.asarray(c)[None] * np.clip(lum[w] / np.percentile(lum[w], 80) if w.any() else 1, .25, 1.15)[:, None])
    dye(green & head & ~eye & (z < .80), (.90, .34, .06)); dye(red & ~head, (.07, .43, .16)); dye(green & (z > .40) & ~head, (.95, .93, .84)); dye(green & (z <= .40) & (z > .22), (.045, .30, .10)); dye(green & (z <= .22) & (z > .125), (.95, .93, .86)); dye(red & (z <= .22) & (z > .125), (.95, .50, .10)); dye((green | red) & (z <= .125), (.10, .075, .065)); belt = yellow & (z > .24) & (z < .36); dye(belt & (np.abs(x) > .062), (.085, .07, .065)); dye(belt & (np.abs(x) <= .062), (1, .78, .20))
    skin_ = head & ~green & ~red & ~yellow & ~eye & (r > .45) & (z < .80) & (g > .45 * r) & (b > .35 * r); new[skin_] = new[skin_] * np.array([1.0, .84, .76]); col[..., :3] = np.clip(new, 0, 1)
im = bpy.data.images.new('out', TEX, TEX); im.pixels.foreach_set(col.ravel()); im.filepath_raw = PNG; im.file_format = 'PNG'; im.save()
# ---- the bones: every point takes the weights of the nearest points of the game elf
names = {g.index: g.name for g in old.vertex_groups}; K = KDTree(len(old.data.vertices)); W0 = []
for v in old.data.vertices: K.insert(old.matrix_world @ v.co, v.index); r = np.zeros(18); [r.__setitem__(BONES.index(names[g.group]), g.weight) for g in v.groups if names[g.group] in BONES]; W0.append(r / max(1e-6, r.sum()))
K.balance(); me = lo.data; W = []
for v in me.vertices:
    if LEP and any(lo.vertex_groups[g.group].name == 'HEADONLY' and g.weight > .4 for g in v.groups): W.append((5, 0, 0, 0, 255, 0, 0, 0)); continue
    r = sum(W0[i] / (d + .002) for _, i, d in K.find_n(v.co, 6)); r /= r.sum(); g = sorted(range(18), key=lambda i: -r[i])[:4]; q = [r[i] for i in g]; q = [round(x / sum(q) * 255) for x in q]; q[0] += 255 - sum(q); W.append((*g, *q))
me.calc_loop_triangles(); uv = me.uv_layers.active.data; nm = me.corner_normals; seen, V, I = {}, [], []
for t in me.loop_triangles:
    for li in t.loops:
        l = me.loops[li]; p = me.vertices[l.vertex_index].co; n = nm[li].vector; u = uv[li].uv; key = (l.vertex_index, round(u[0], 4), round(u[1], 4))
        if key not in seen:
            seen[key] = len(V); br = math.exp(-((abs(p.x) - .108) / .062) ** 4 - ((p.z - .765) / .040) ** 4) * (1 if p.y < -.08 else 0)
            V.append(struct.pack('<3f4b2H8B', p.x, p.z, -p.y, *[max(-127, min(127, round(c * 127))) for c in (n[0], n[2], -n[1])], round(math.copysign(127 * br, p.x)), round(max(0, min(1, u[0])) * 65535), round(max(0, min(1, 1 - u[1])) * 65535), *W[l.vertex_index]))
        I.append(seen[key])
b = b'ELF1' + struct.pack('<2I', len(V), len(I)) + b''.join(V) + np.array(I, '<u2').tobytes(); z = gzip.compress(b, 9, mtime=0); open(OUT, 'wb').write(z); print('ELF', len(V), 'points', len(I) // 3, 'triangles', len(z) // 1024, 'KB')
if len(A) > 3:
    for o in rig + [hi]: o.hide_render = True
    nt = m2.node_tree; t = nt.nodes.new('ShaderNodeTexImage'); t.image = im; nt.links.new(t.outputs[0], next(x for x in nt.nodes if x.type == 'BSDF_PRINCIPLED').inputs['Base Color'])
    S.cycles.samples = 16; wd = bpy.data.worlds.new('w'); S.world = wd; wd.use_nodes = True; wd.node_tree.nodes[0].inputs[0].default_value = (.5, .55, .7, 1); L = bpy.data.objects.new('l', bpy.data.lights.new('l', 'SUN')); L.data.energy = 3; L.rotation_euler = (.7, .2, .5); S.collection.objects.link(L); c = bpy.data.objects.new('c', bpy.data.cameras.new('c')); S.collection.objects.link(c); S.camera = c; S.render.resolution_x = S.render.resolution_y = 700
    for q, (x, y, z, tz) in enumerate([(0, -2.2, .6, .55), (1.6, -1.6, .7, .55), (0, -1.0, .75, .75), (0, 2.2, .6, .55), (.7, -.9, .7, .68)]): c.location = (x, y, z); c.rotation_euler = (Vector((0, 0, tz)) - c.location).to_track_quat('-Z', 'Y').to_euler(); S.render.filepath = f'{A[3]}/look_{q}.png'; bpy.ops.render.render(write_still=True)
