package com.legendcinema.client;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;

/**
 * A blocky actor: hips, body, head, arms and legs that bend. It faces +z, its right hand is at -x and it stands on its own feet.
 * Angles in degrees. s: swing forward, o: out to the side, e / k: elbow / knee bend, t: turn about its own axis.
 */
final class Rig {
    static final float PX = 1 / 16f;
    static final String[] NAMES = {"lean", "twist", "side", "hy", "hp", "hr", "rs", "ro", "re", "rt", "ls", "lo", "le", "lt", "rls", "rlo", "rlk", "lls", "llo", "llk", "tip", "roll", "spin", "up", "brow", "mouth", "jaw", "squash", "fwd", "right"};
    private static final Map<String, Integer> AT = new HashMap<>(); static { for (int i = 0; i < NAMES.length; i++) AT.put(NAMES[i], i); }

    /** A pose is a row of numbers; "rs 160, re 20" names the ones that are not zero. */
    private static final Map<String, double[]> POSES = new HashMap<>();
    static double[] pose(String s) { return POSES.computeIfAbsent(s, k -> { double[] v = new double[NAMES.length]; for (String p : k.split(",")) { String[] q = p.trim().split("\\s+"); if (q.length == 2) { Integer i = AT.get(q[0]); if (i == null) throw new IllegalArgumentException("no " + q[0] + " in a pose"); v[i] = Double.parseDouble(q[1]); } } return v; }); }

    /** Poses on a time line. "&gt;" before a pose: snap there and overshoot; "=": straight; otherwise soft. The move ENDS on its beat. */
    static final class Track {
        private record Key(double at, double len, double[] v, char how) {}
        private final TreeMap<Double, Key> keys = new TreeMap<>();
        Track at(double beat, double len, String p) { char h = p.charAt(0); boolean m = h == '>' || h == '='; keys.put(beat, new Key(beat, len, pose(m ? p.substring(1) : p), m ? h : 's')); return this; }
        double[] get(double b) {
            double[] o = keys.firstEntry().getValue().v.clone();
            for (Key k : keys.values()) { if (b <= k.at - k.len) break; double t = k.how == '>' ? K.pop(k.at - k.len, k.at + k.len * .6, b) : k.how == '=' ? K.ramp(k.at - k.len, k.at, b) : K.ease(k.at - k.len, k.at, b); for (int i = 0; i < o.length; i++) o[i] += (k.v[i] - o[i]) * t; }
            return o;
        }
    }

    final double[] v; final Matrix4f root = new Matrix4f(), hips = new Matrix4f(), body = new Matrix4f(), head = new Matrix4f(), uarmR = new Matrix4f(), farmR = new Matrix4f(), uarmL = new Matrix4f(), farmL = new Matrix4f(), ulegR = new Matrix4f(), llegR = new Matrix4f(), ulegL = new Matrix4f(), llegL = new Matrix4f(), handR = new Matrix4f(), handL = new Matrix4f();
    float shoulder = 6.05f, hang = 1.4f; double jaw; String mouth = "grin"; double brow; float hot, r = 1, g = 1, b = 1;
    Rig(double[] pose) { v = pose.clone(); }
    double get(String n) { return v[AT.get(n)]; }
    Rig add(String n, double x) { v[AT.get(n)] += x; return this; }
    private float a(int i) { return (float) (v[i] * K.D); }

    /** Works out every bone. x y z: where it stands; yaw in degrees: 0 looks at +z, 90 at +x. */
    Rig at(double x, double y, double z, double yaw) { return at(new Matrix4f().translate((float) x, (float) y, (float) z).rotateY((float) (yaw * K.D)), 1); }
    Rig at(Matrix4f base, double scale) {
        root.set(base).scale((float) scale).translate((float) v[29], (float) v[23], (float) v[28]).rotateY(a(22));
        float sq = 1 + (float) v[27]; float dr = drop(a(14), a(15), a(16)), dl = drop(a(17), a(18), a(19)), hip = Math.max(dr, dl) * PX, w = hip + 5 * PX;
        hips.set(root).scale(1 / (float) Math.sqrt(sq), sq, 1 / (float) Math.sqrt(sq)).translate(0, w, 0).rotateX(a(20)).rotateZ(a(21)).translate(0, hip - w, 0);
        body.set(hips).rotateY(a(1)).rotateX(a(0)).rotateZ(a(2)); head.set(body).translate(0, 12 * PX, 0).rotateY(a(3)).rotateX(a(4)).rotateZ(a(5));
        arm(uarmR, farmR, handR, -shoulder, a(6), -a(7), a(8), a(9)); arm(uarmL, farmL, handL, shoulder, a(10), a(11), a(12), -a(13));
        leg(ulegR, llegR, -2.05f, a(14), -a(15), a(16)); leg(ulegL, llegL, 2.05f, a(17), a(18), a(19));
        brow = v[24]; int m = (int) Math.round(v[25]); mouth = m == 4 ? "scream" : m == 5 ? "flat" : m == 1 ? "shout" : m == 2 ? "gasp" : m == 3 ? "" : "grin"; jaw = v[26]; return this;
    }
    private static float drop(float s, float o, float k) { return (float) Math.max(6 * Math.cos(s) * Math.cos(o) + 6 * Math.cos(k - s) * Math.cos(o) + 2.6 * Math.max(0, Math.sin(k - s)), 3); }
    private void arm(Matrix4f u, Matrix4f f, Matrix4f h, float x, float s, float o, float e, float t) { u.set(body).translate(x * PX, (12 - hang) * PX, 0).rotateZ(o).rotateX(-s).rotateY(t).translate(0, hang * PX, 0); f.set(u).translate(0, -6 * PX, 0).rotateX(-e); h.set(f).translate(0, -5.4f * PX, 0); }
    /** Puts a hand on a point (as far as the arm goes). w: 0 leaves the pose, 1 is all the way. */
    Rig reach(boolean right, Vector3f to, double w) {
        if (w <= 0) return this; Matrix4f u = right ? uarmR : uarmL, f = right ? farmR : farmL, h = right ? handR : handL; Vector3f o = new Matrix4f(u).translate(0, -hang * PX, 0).transformPosition(new Vector3f()), goal = pos(h).lerp(to, (float) w); Matrix4f base = new Matrix4f(body); Vector3f d = new Matrix4f(base).invert().transformPosition(new Vector3f(goal)).sub((right ? -shoulder : shoulder) * PX, (12 - hang) * PX, 0);
        float a = (6 - hang) * PX, b = 5.4f * PX, l = Math.max(.05f, Math.min(a + b - .002f, d.length())); double e = Math.PI - Math.acos(Math.max(-1, Math.min(1, (a * a + b * b - l * l) / (2 * a * b)))); Vector3f rest = new Vector3f(0, -b, 0).rotateX((float) -e).add(0, -a, 0).normalize(); d.normalize();
        u.set(base).translate((right ? -shoulder : shoulder) * PX, (12 - hang) * PX, 0).rotate(new org.joml.Quaternionf().rotationTo(rest, d)).translate(0, hang * PX, 0); f.set(u).translate(0, -6 * PX, 0).rotateX((float) -e); h.set(f).translate(0, -5.4f * PX, 0); return this;
    }
    private void leg(Matrix4f u, Matrix4f l, float x, float s, float o, float k) { u.set(hips).translate(x * PX, 0, 0).rotateZ(o).rotateX(-s); l.set(u).translate(0, -6 * PX, 0).rotateX(k); }
    static Vector3f pos(Matrix4f m) { return m.getTranslation(new Vector3f()); }

    private Stage.Draw d(Stage s, String mesh, Matrix4f m) { return s.draw(mesh, m).tint(r, g, b).hot(hot); }
    // ------------------------------------------------------------------ who it is
    /** THE HOST: our MR. BEAST knock-off, with his name on his shirt. */
    Rig beast(Stage s) {
        d(s, "beast_body", body); d(s, "beast_head", head); if (!mouth.isEmpty()) d(s, "beast_mouth_" + mouth, head);
        for (int k = -1; k < 2; k += 2) d(s, "beast_brow", new Matrix4f(head).translate(k * 1.95f * PX, (6.15f + (float) brow * .6f) * PX, 4.2f * PX).rotateZ((float) (k * (brow < 0 ? brow * -.35 : brow * -.14))));
        d(s, "beast_uarm", uarmR); d(s, "beast_uarm", uarmL); d(s, "beast_farm", farmR); d(s, "beast_farm", farmL); d(s, "beast_uleg", ulegR); d(s, "beast_uleg", ulegL); d(s, "beast_lleg", llegR); d(s, "beast_lleg", llegL); return this;
    }
    Rig jenny(Stage s) { d(s, "jenny_body", body); d(s, "jenny_head", head); d(s, "jenny_uarm", uarmR); d(s, "jenny_uarm", uarmL); d(s, "jenny_farm", farmR); d(s, "jenny_farm", farmL); d(s, "jenny_uleg", ulegR); d(s, "jenny_uleg", ulegL); d(s, "jenny_lleg", llegR); d(s, "jenny_lleg", llegL); return this; }
    Rig helmet(Stage s) { s.draw("visor", head).glass(); s.draw("visor_ring", head); return this; }
    Rig santa(Stage s) {
        d(s, "santa_body", body); d(s, "santa_head", head); d(s, "santa_jaw", new Matrix4f(head).translate(0, 1.35f * PX, 0).rotateX((float) (jaw * .62)).translate(0, (float) (-jaw * .7) * PX, 0));
        for (int k = -1; k < 2; k += 2) d(s, "santa_brow", new Matrix4f(head).translate(k * 1.9f * PX, (6.2f + (float) brow * .6f) * PX, 4.4f * PX).rotateZ((float) (k * (brow < 0 ? brow * -.38 : brow * -.12))));
        d(s, "santa_uarm", uarmR); d(s, "santa_uarm", uarmL); d(s, "santa_farm", farmR); d(s, "santa_farm", farmL); d(s, "santa_uleg", ulegR); d(s, "santa_uleg", ulegL); d(s, "santa_lleg", llegR); d(s, "santa_lleg", llegL); return this;
    }
    /** THE ROCKET MAN. wind 0..1: his hair lies flat and his cheeks flap. eyes: open, wide or shut. */
    String eyes = "open"; double wind;
    Rig boss(Stage s) {
        double t = s.time; d(s, "boss_body", body); d(s, "boss_head", head); d(s, "boss_eyes_" + eyes, head); String mouth = Cues.mouth(Cues.BOSS, this.mouth); if (!mouth.isEmpty()) d(s, "boss_mouth_" + mouth, head);
        d(s, "boss_quiff", new Matrix4f(head).translate(0, 8.3f * PX, 3.4f * PX).rotateX((float) (-wind * (1.25 + .22 * Math.sin(t * 61)) + (wind > 0 ? 0 : .04 * Math.sin(t * 3)))));
        for (int k = -1; k < 2; k += 2) {
            d(s, "boss_brow", new Matrix4f(head).translate(k * 1.9f * PX, (6.75f + (float) brow * .8f) * PX, 4.25f * PX).rotateZ((float) (k * (brow < 0 ? brow * -.38 : brow * -.16))));
            if (wind > .05) { double f = Math.sin(t * 57 + k); d(s, "boss_cheek", new Matrix4f(head).translate((float) (k * (3.5 + wind * (.5 + .4 * f))) * PX, (float) (2.0 - wind * (1.0 + .7 * f)) * PX, 3.9f * PX).scale((float) (1 + .25 * wind * f), (float) (1 + wind * (.45 - .3 * f)), 1)); }
        }
        d(s, "boss_uarm", uarmR); d(s, "boss_uarm", uarmL); d(s, "boss_farm", farmR); d(s, "boss_farm", farmL); d(s, "boss_uleg", ulegR); d(s, "boss_uleg", ulegL); d(s, "boss_lleg", llegR); d(s, "boss_lleg", llegL); return this;
    }
    /** Holds on to a pole of this radius in front of him with everything he has. loose: 0 legs round it .. 1 only the arms, the legs fly behind him. */
    Rig hug(double pole, double squeeze, double loose, double t) {
        for (int k = -1; k < 2; k += 2) { boolean right = k < 0; float x = k; double z = .15 + pole, q = 1 - .10 * squeeze;
            limb(right ? uarmR : uarmL, right ? farmR : farmL, right ? handR : handL, body, new Vector3f(x * shoulder * PX, (12 - hang) * PX, 0), new Vector3f((float) (x * (pole + .20) * q), .74f, (float) (z - .10)), new Vector3f((float) (x * .12), .66f, (float) (z + pole + .10)), hang * PX);
            double f = .16 * Math.sin(t * 31 + k * 1.3), g = .22 * Math.sin(t * 37 + k * 2); Vector3f knee = new Vector3f((float) (x * (pole + .20) * q), .06f, (float) (z - .06)).lerp(new Vector3f((float) (x * .2 + f * .5), -.36f, (float) (-.12 + f)), (float) loose), foot = new Vector3f((float) (x * .10), -.16f, (float) (z + pole + .12)).lerp(new Vector3f((float) (x * .24 + g * .6), -.74f, (float) (-.30 + g)), (float) loose);
            limb(right ? ulegR : ulegL, right ? llegR : llegL, null, hips, new Vector3f(x * 2.05f * PX, 0, 0), knee, foot, 0); }
        return this;
    }
    private static void limb(Matrix4f u, Matrix4f f, Matrix4f h, Matrix4f base, Vector3f from, Vector3f mid, Vector3f end, float hang) {
        Vector3f a = new Vector3f(mid).sub(from).normalize(), joint = new Vector3f(a).mul(6 * PX - hang).add(from), b = new Vector3f(end).sub(joint).normalize();
        u.set(base).translate(from).rotate(new org.joml.Quaternionf().rotationTo(0, -1, 0, a.x, a.y, a.z)).translate(0, hang, 0); f.set(base).translate(joint).rotate(new org.joml.Quaternionf().rotationTo(0, -1, 0, b.x, b.y, b.z)); if (h != null) h.set(f).translate(0, -5.4f * PX, 0);
    }
    /** The streamer, in their own skin. armour: helmet, chestplate, leggings, boots: 0 off .. 1 on; heat: still glowing from the forge. */
    Rig player(Stage s, float[] armour, float[] heat, double glint) {
        var sk = CineClient.skin(); var t = sk.body().texturePath(); boolean slim = sk.model() == net.minecraft.world.entity.player.PlayerModelType.SLIM; String e = slim ? "_slim" : "";
        p(s, "skin_body", body, t); p(s, "skin_head", head, t); p(s, "skin_uarm" + e + "_r", uarmR, t); p(s, "skin_uarm" + e + "_l", uarmL, t); p(s, "skin_farm" + e + "_r", farmR, t); p(s, "skin_farm" + e + "_l", farmL, t); p(s, "skin_uleg_r", ulegR, t); p(s, "skin_uleg_l", ulegL, t); p(s, "skin_lleg_r", llegR, t); p(s, "skin_lleg_l", llegL, t);
        if (armour == null) return this; var A = CineClient.armour(metal[1], false); var B = CineClient.armour(metal[2], true); var F = CineClient.armour(metal[3], false);
        if (armour[0] >= 1) q(s, "arm_head", head, CineClient.armour(metal[0], false), heat[0], glint);
        if (armour[1] >= 1) { q(s, "arm_body", body, A, heat[1], glint); q(s, "arm_uarm_r", uarmR, A, heat[1], glint); q(s, "arm_uarm_l", uarmL, A, heat[1], glint); q(s, "arm_farm_r", farmR, A, heat[1], glint); q(s, "arm_farm_l", farmL, A, heat[1], glint); }
        if (armour[2] >= 1) { q(s, "arm_waist", body, B, heat[2], glint); q(s, "arm_uleg_r", ulegR, B, heat[2], glint); q(s, "arm_uleg_l", ulegL, B, heat[2], glint); q(s, "arm_lleg_r", llegR, B, heat[2], glint); q(s, "arm_lleg_l", llegL, B, heat[2], glint); }
        if (armour[3] >= 1) { q(s, "boot_u_r", ulegR, F, heat[3], glint); q(s, "boot_u_l", ulegL, F, heat[3], glint); q(s, "boot_l_r", llegR, F, heat[3], glint); q(s, "boot_l_l", llegL, F, heat[3], glint); }
        return this;
    }
    /** What each piece of the armour is made of: helmet, chestplate, leggings, boots. */
    static final String[] NETHERITE = {"netherite", "netherite", "netherite", "netherite"}; String[] metal = NETHERITE;
    private void p(Stage s, String m, Matrix4f at, net.minecraft.resources.ResourceLocation t) { d(s, m, at).skin(t); }
    static void q(Stage s, String m, Matrix4f at, net.minecraft.resources.ResourceLocation t, double heat, double glint) { Stage.Draw d = s.draw(m, at).skin(t).glint(glint).gloss(.22); { double k = Math.min(1, heat * 2.5); String of = t.getPath(); if (!of.endsWith("netherite.png")) { if (of.endsWith("leather.png")) d.tint(.40, .16, .07); else d.tint(.56, .56, .60); } else d.tint(K.lerp(.42, .88, k), K.lerp(.40, .26 + .16 * heat * heat, k), K.lerp(.46, .04 + .08 * heat * heat, k)).hot(Math.min(1, heat * heat * 1.3)); } }
}
