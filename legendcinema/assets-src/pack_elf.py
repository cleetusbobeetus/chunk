"""THE ELF of the movies, from what CANDY FACTORY LEGENDS already has: its sculpt (kit-src/hunyuan/elf_worker_green.glb) made light, with a new clean texture, on the 18 bones of its game elf.
blender -b -t 16 --factory-startup -P pack_elf.py -- <candyfactorylegends> <mesh/elf.elf> <textures/elf.png> [folder for a look]
'ELF1' u32 points, u32 indices; per point: 3 f32 place, 3 i8 normal, i8 brow (how much it goes with an angry brow, the sign is the side), 2 u16 uv, 4 u8 bones, 4 u8 weights; u16 indices. Gzip. Metres, +y up, facing +z, T pose."""
import bpy, sys, struct, gzip, math, os, numpy as np
from mathutils import Vector
from mathutils.kdtree import KDTree
A = sys.argv[sys.argv.index('--') + 1:]; CF, OUT, PNG = A[:3]; WANT, TEX = 14000, 1024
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
only(hi); bpy.ops.object.duplicate(); lo = bpy.context.object; w = lo.modifiers.new('w', 'WELD'); w.merge_threshold = 1e-5; bpy.ops.object.modifier_apply(modifier='w'); n = sum(len(p.vertices) - 2 for p in lo.data.polygons); d = lo.modifiers.new('d', 'DECIMATE'); d.ratio = WANT / n; bpy.ops.object.modifier_apply(modifier='d')
for p in lo.data.polygons: p.use_smooth = True
bpy.ops.object.mode_set(mode='EDIT'); bpy.ops.mesh.select_all(action='SELECT'); bpy.ops.uv.smart_project(angle_limit=math.radians(66), island_margin=.004); bpy.ops.object.mode_set(mode='OBJECT')
# ---- the texture: the sculpt's colours on the new layout, with a soft shadow in the folds
S.render.engine = 'CYCLES'; S.cycles.device = 'CPU'; S.cycles.samples = 1; mat = hi.data.materials[0]; nt = mat.node_tree; bs = next(x for x in nt.nodes if x.type == 'BSDF_PRINCIPLED'); base = bs.inputs['Base Color'].links[0].from_socket; em = nt.nodes.new('ShaderNodeEmission'); nt.links.new(base, em.inputs[0]); out = next(x for x in nt.nodes if x.type == 'OUTPUT_MATERIAL'); surf = out.inputs['Surface'].links[0].from_socket; nt.links.new(em.outputs[0], out.inputs['Surface'])
m2 = bpy.data.materials.new('elf'); m2.use_nodes = True; lo.data.materials.clear(); lo.data.materials.append(m2)
def bake(kind, samples, sel):
    im = bpy.data.images.new(kind, TEX, TEX, float_buffer=False); t = m2.node_tree.nodes.new('ShaderNodeTexImage'); t.image = im; m2.node_tree.nodes.active = t; S.cycles.samples = samples; bpy.ops.object.select_all(action='DESELECT'); lo.select_set(True); bpy.context.view_layer.objects.active = lo
    if sel: hi.select_set(True)
    old.hide_render = True; hi.hide_render = not sel; bpy.ops.object.bake(type=kind, use_selected_to_active=sel, cage_extrusion=.006, max_ray_distance=.02, margin=10); p = np.empty(TEX * TEX * 4, np.float32); im.pixels.foreach_get(p); return p.reshape(TEX, TEX, 4)
col = bake('EMIT', 4, True); ao = bake('AO', 24, False); col[..., :3] *= (.55 + .45 * np.clip(ao[..., :1] * 1.15, 0, 1)); col[..., 3] = 1
im = bpy.data.images.new('out', TEX, TEX); im.pixels.foreach_set(col.ravel()); im.filepath_raw = PNG; im.file_format = 'PNG'; im.save()
# ---- the bones: every point takes the weights of the nearest points of the game elf
names = {g.index: g.name for g in old.vertex_groups}; K = KDTree(len(old.data.vertices)); W0 = []
for v in old.data.vertices: K.insert(old.matrix_world @ v.co, v.index); r = np.zeros(18); [r.__setitem__(BONES.index(names[g.group]), g.weight) for g in v.groups if names[g.group] in BONES]; W0.append(r / max(1e-6, r.sum()))
K.balance(); me = lo.data; W = []
for v in me.vertices:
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
    for q, (x, y, z, tz) in enumerate([(0, -2.2, .6, .55), (1.6, -1.6, .7, .55), (0, -1.0, .75, .75), (0, 2.2, .6, .55)]): c.location = (x, y, z); c.rotation_euler = (Vector((0, 0, tz)) - c.location).to_track_quat('-Z', 'Y').to_euler(); S.render.filepath = f'{A[3]}/look_{q}.png'; bpy.ops.render.render(write_still=True)
