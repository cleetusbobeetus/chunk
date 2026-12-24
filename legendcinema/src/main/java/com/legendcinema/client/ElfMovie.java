package com.legendcinema.client;

import com.legendcinema.LegendCinema;
import com.legendcinema.Score;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

import static com.legendcinema.client.K.*;

/**
 * CLEAR INVENTORY, 18 beats: an elf looks over the streamer's shoulder (1), floats up to their face, "Give me that!" (2), and tears the armour off them, a piece a
 * beat: helmet (4), chestplate (5), leggings (6). At the boots he has them upside down and shakes the bag empty (7, 7.5, 8, 8.5) until the boots come off too (9).
 * "You don't need this!" (10), a giggle (12), and he is off into the sky with everything on 14: that is when it is gone. The village is Santa's.
 */
final class ElfMovie {
    private ElfMovie() {}
    private static final double[] OFF = {4, 5, 6, 9}, SHAKES = {7.5, 8, 8.5}; private static final double GONE = 14;
    private static final double[] LOW = {1.75, 1.13, .55, .17};            // where each piece's middle is on somebody who stands
    private static final float[] HELD = {-.16f, -.38f, -.40f, -.20f};     // how far under his belt he holds it, so that it never hides his face
    private static String[] metal = Rig.NETHERITE; private static int things;

    // ------------------------------------------------------------------ what the player really has
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static boolean there(ResourceLocation f) { return Minecraft.getInstance().getResourceManager().getResource(f).isPresent(); }
    /** The armour they wear and the things in their bag play themselves. */
    static void begin(LocalPlayer p) {
        String[] m = new String[4]; String any = null; for (int i = 0; i < 4; i++) { var e = p.getItemBySlot(SLOTS[i]).get(DataComponents.EQUIPPABLE); if (e == null || e.assetId().isEmpty()) continue; String n = e.assetId().get().location().getPath(); if (there(CineClient.armour(n, i == 2))) { m[i] = n; if (there(CineClient.armour(n, true)) && there(CineClient.armour(n, false))) any = n; } }
        for (int i = 0; i < 4; i++) if (m[i] == null) m[i] = any == null ? "iron" : any; metal = m;
        LinkedHashSet<String> take = new LinkedHashSet<>(); var inv = p.getInventory(); for (int i = 0; i < inv.getContainerSize() && take.size() < 9; i++) { ItemStack s = inv.getItem(i); if (s.isEmpty() || s.has(DataComponents.EQUIPPABLE)) continue; ResourceLocation id = BuiltInRegistries.ITEM.getKey(s.getItem()); for (String d : s.getItem() instanceof BlockItem ? new String[]{"block/", "item/"} : new String[]{"item/", "block/"}) if (id.getNamespace().equals("minecraft") && there(ResourceLocation.withDefaultNamespace("textures/" + d + id.getPath() + ".png"))) { take.add(d + id.getPath()); break; } }
        for (String d : List.of("item/diamond_sword", "item/golden_apple", "item/diamond_pickaxe", "item/ender_pearl", "item/bread", "item/diamond")) if (take.size() < 6) take.add(d);
        List<String> l = new ArrayList<>(take); things = 0; for (String f : l) if (Meshes.item("elf_thing" + things, "textures/" + f + ".png", 60, f.startsWith("block/") ? 8 : .62f)) things++; Elf.ready(); LegendCinema.LOG.info("[LegendCinema] the elf takes {} and {}", String.join(" ", metal), l);
    }

    // ------------------------------------------------------------------ the streamer
    private static final Rig.Track HERO = new Rig.Track().at(0, .1, "rs 8, ro 34, re 96, ls 8, lo 34, le 96, rlo 7, llo 7, hp -8, lean -4").at(1.7, .35, "rs 8, ro 34, re 96, ls 8, lo 34, le 96, rlo 7, llo 7, hy -42, hp -6").at(3.5, .1, "rs 20, ro 50, re 60, ls 20, lo 50, le 60, rlo 9, llo 9, hp 6").at(4, .1, ">rs 60, ro 70, re 40, ls 60, lo 70, le 40, rlo 11, llo 11, hp -26, lean -12, up .10")
            .at(4.6, .3, "rs 30, ro 60, re 60, ls 40, lo 60, le 50, rlo 10, llo 10, hy 50, hp 6").at(5, .1, ">rs 90, ro 60, re 20, ls 90, lo 50, le 20, rlo 12, llo 12, hy 60, side -16, lean 16, twist 50, hp -14").at(5.6, .4, "spin 360, rs 40, ro 60, re 50, ls 40, lo 60, le 50, rlo 10, llo 10, hy -40, hp 14").at(6, .1, ">spin 360, rs 120, ro 70, re 10, ls 120, lo 70, le 10, rls 60, rlk 20, lls 40, llk 30, rlo 14, llo 14, roll -34, up .42, hp -20")
            .at(6.5, .3, "spin 360, rs 120, ro 60, ls 120, lo 60, rls 30, rlk 50, lls 50, llk 40, roll -60, up .5").at(7, .25, "=spin 360, rs 160, ro 30, re 10, ls 160, lo 30, le 10, rlo 5, llo 5, roll -180, up .02, hp -16").at(8.95, .1, "spin 360, rs 160, ro 30, re 10, ls 160, lo 30, le 10, rlo 5, llo 5, roll -180, up .02, hp -16").at(9.25, .25, "=spin 360, rs 60, ro 80, ls 60, lo 80, rlo 24, llo 24, rlk 30, llk 40, roll -180, up -.70")
            .at(14, .02, "spin 360, rs -24, ro 40, ls -24, lo 40, re 10, le 10, rls 88, rlo 20, rlk 14, lls 88, llo 20, llk 8, up 0, lean -10, hp -18").at(15.1, .3, "spin 360, rs 40, ro 20, re 60, ls 40, lo 20, le 60, rls 88, rlo 20, rlk 14, lls 88, llo 20, llk 8, up 0, hp 30").at(16, .3, "spin 360, rs 70, ro -14, re 100, ls 70, lo -14, le 100, rls 92, rlo 8, rlk 60, lls 92, llo 8, llk 66, up 0, lean 12, hp 4");
    private static Rig hero(double b) {
        double t = b * Score.BEAT; Rig r = new Rig(HERO.get(b)); r.metal = metal; if (b < 1.3) r.add("lean", 2.5 * Math.sin(t * 5));
        for (double k : SHAKES) { double q = b - k + .25; if (q > 0 && q < .5) r.add("roll", 17 * Math.sin(q * 4 * Math.PI)).add("up", .20 * Math.sin(q * 2 * Math.PI)); }
        for (int i = 0; i < 3; i++) if (b > OFF[i] - .42 && b < OFF[i]) r.add("side", 3 * Math.sin(t * 60)).add("up", .03 * Math.abs(Math.sin(t * 44)));
        if (b > 9.2 && b < 13.9) r.add("rls", 50 * Math.sin(t * 15)).add("lls", -50 * Math.sin(t * 15)).add("rlk", 25 * Math.sin(t * 15 + 1)).add("llk", -25 * Math.sin(t * 15 + 1)); if (b > 16) r.add("side", 2.2 * Math.sin(t * 70)).add("hy", 3 * Math.sin(t * 64));
        return r.at(0, .03, 0, 0);
    }

    // ------------------------------------------------------------------ the elf
    /** beat, x y z of his belt, yaw, pitch, roll */
    private static final double[][] FLY = {{.7, -1.5, 4.6, -2.6, 20, 0, 0}, {1.25, -.62, 2.02, -.52, 14, 8, 12}, {1.9, -.60, 2.05, -.50, 10, 8, 14}};
    private static final double[][] RIP = {{3.5, 0, 2.52, -.34, 0, 20, 0}, {3.97, 0, 2.62, -.36, 0, 16, 0}, {4.16, .25, 3.12, -.45, 8, -14, -14}, {4.45, .7, 2.4, .2, -40, 0, 0}, {4.62, .92, 1.42, .42, -72, 10, 0}, {4.97, 1.0, 1.42, .44, -72, -6, 0}, {5.16, 1.42, 1.52, .62, -60, -24, -16}, {5.42, .5, 2.6, -.8, 0, 0, 20}, {5.62, -.86, .86, .40, 72, 12, 0}, {5.97, -.94, .86, .42, 72, -6, 0}, {6.16, -1.36, 1.0, .62, 60, -26, 16}, {6.5, -.6, 2.4, -.2, 20, 0, 0}, {6.85, 0, 2.82, -.34, 0, 12, 0}, {8.95, 0, 2.82, -.34, 0, 12, 0}, {9.2, .06, 2.98, -.4, 0, -6, -6}, {9.9, .1, 2.5, -.5, 0, 0, 4}, {12, .0, 2.12, -.30, 0, 4, 0}, {12.5, 0, 2.12, -.2, 0, 4, 0}, {13.1, 0, 2.10, -.2, 0, 4, 0}, {13.4, 0, 1.75, -.3, 0, 14, 0}};
    private static double said(double b, double... syllables) { double v = 0; for (double k : syllables) { double q = (b - k) / .30; if (q > -.12 && q < 1) v = Math.max(v, q < 0 ? 1 + q / .12 : 1 - q * q * .8); } return v; }
    private static final double[] GIVE = {2.14, 2.42, 2.76, 3.05}, NEED = {10.0, 10.2, 10.44, 10.74, 10.98}, HEE = {12.1, 12.35, 12.6, 12.85};
    static Vector3f boot(Rig r, boolean right) { return new Matrix4f(right ? r.llegR : r.llegL).transformPosition(new Vector3f(0, -.22f, 0)); }
    private static Elf elf(double b, Rig r) {
        double t = b * Score.BEAT, bob = .035 * Math.sin(t * 4.2); double[] p = b < 2 ? path(b, FLY) : path(b, RIP); Elf e;
        if (b >= 2 && b < 3.5) {       // nose to nose: what the streamer sees
            double in = pop(2, 2.4, b), z = lerp(3.6, 1.30, in) - .14 * ease(3.05, 3.5, b); e = new Elf(0, 1.46 + bob - .03 * ease(3, 3.5, b), z, 180); e.brow = ease(2.1, 2.35, b); e.pitch = 6 + 8 * hit(2.14, .6, b); e.head(0, 5 * said(b, GIVE) - 3, 7 * Math.sin(t * 5)); e.mouth = said(b, GIVE); double reach = ease(3.05, 3.45, b);
            double jab = hit(2.14, .3, b) + hit(2.42, .3, b) + hit(2.76, .3, b); e.hands(lerp(-.13, -.17, reach), lerp(.40 + .04 * jab, .52, reach), lerp(.16 + .10 * jab, .30, reach), lerp(.24, .17, reach), lerp(.30, .52, reach), lerp(.02, .30, reach)); e.legL += 12 * Math.sin(t * 4); e.legR -= 12 * Math.sin(t * 4); return e.pose();
        }
        e = new Elf(p[0], p[1] + (b > 9.5 && b < 13.4 || b < 2 ? bob : 0), p[2], p[3]); e.pitch = p[4]; e.roll = p[5]; e.brow = b < 2 ? 0 : b < 12 ? 1 : 1 - ease(12, 12.2, b); e.legL += 14 * Math.sin(t * 5); e.legR -= 14 * Math.sin(t * 5);
        if (b < 2) { e.head(-24 * ease(1.5, 1.8, b), 10, 10); e.hands(-.12, .40, .20, .15, .38, .22); }
        for (int i = 0; i < 3; i++) if (b > OFF[i] - .5 && b < OFF[i] + .42) {      // both hands on it, he pulls, and it gives
            double g = ease(OFF[i] - .5, OFF[i] - .36, b) * (1 - ease(OFF[i] + .3, OFF[i] + .42, b)), pull = b < OFF[i] ? Math.sin(t * 52) : 0; Vector3f c = b < OFF[i] ? middle(i, b, r) : slot(i, b, e, r); double[][] w = {{-.31, .02, .06, .31, .02, .06}, {.14, .10, .28, .20, -.14, .24}, {-.16, .06, .26, -.18, -.12, .22}}; double sx = Math.cos(e.yaw * D) * .24, sz = -Math.sin(e.yaw * D) * .24, up = i == 0 ? .10 : .30; double[] h = b < OFF[i] ? w[i] : new double[]{-sx, up, -sz, sx, up, sz};
            e.hold(true, new Vector3f(c).add((float) h[0], (float) h[1], (float) h[2]), g).hold(false, new Vector3f(c).add((float) h[3], (float) h[4], (float) h[5]), g); e.lean = 10 * pull * g; e.head(0, (b < OFF[i] ? 14 : -16) * g, 5 * pull); e.mouth = b < OFF[i] ? .25 : .9 * g; e.legL = 40 * g; e.legR = 20 * g; }
        if (b > 6.6 && b < 9.6) { double g = ease(6.62, 6.85, b); boolean on = b < OFF[3]; Vector3f a = on ? boot(r, true) : slot(3, b, e, r).add(-.12f, 0, .05f), c = on ? boot(r, false) : slot(3, b, e, r).add(.12f, 0, .05f); g *= 1 - ease(9.3, 9.6, b); double k = 0; for (double q : SHAKES) k = Math.max(k, hit(q - .05, .4, b)); e.at.y += (float) (r.get("up") * .8 * (on ? 1 : 0)); e.pose(); e.hold(a.x < c.x, a, g).hold(a.x >= c.x, c, g); e.head(0, 26 * (on ? 1 : 0) - 10 * k, 6 * Math.sin(t * 16)); e.mouth = .75 * k + (on ? 0 : .9 * (1 - ramp(9.2, 9.6, b))); }
        if (b >= 9.9 && b < 12) { double say = said(b, NEED), wag = Math.sin((b - 10) * TAU * 1.5); e.mouth = say; e.head(3 * wag, 2 + 6 * say, 6 * wag); e.pitch += 4 * say; double up = ease(9.9, 10.15, b); e.hands(lerp(-.21, -.24 + .05 * wag, up), lerp(.33, .60, up), lerp(.10, .20, up), .20, .32, .06); }
        if (b >= 12) { double he = Math.abs(Math.sin((b - 12) * TAU * 2)) * (1 - ramp(13, 13.3, b)); e.mouth = b < 13.2 ? .55 + .45 * he : .8; e.at.y += (float) (.035 * he); e.head(0, -10 * he, 9 * Math.sin((b - 12) * TAU)); e.hands(-.05, .47 + .02 * he, .19, .05, .47 + .02 * he, .19); if (b > 13.1) { double u = ease(13.1, 13.35, b) * (1 - ease(13.4, 13.5, b)), f = ease(13.4, 13.5, b); e.hands(-.2, lerp(.30, .66, f), .1, .2, lerp(.30, .66, f), .1); e.legL = 70 * u; e.legR = 70 * u; e.kneeL = e.kneeR = 100 * u; } }
        if (b > 13.4) { double u = in(13.4, 14, b); e.at.lerp(new Vector3f(12, 22, -42), (float) u); e.pitch = 14 - 44 * Math.min(1, u * 5); e.roll = 700 * u; } return e.pose();
    }

    // ------------------------------------------------------------------ what he takes
    /** the middle of a piece while it is on the body */
    private static Vector3f middle(int i, double b, Rig r) { return i == 0 ? r.head.transformPosition(new Vector3f(0, .25f, 0)) : i == 1 ? r.body.transformPosition(new Vector3f(0, .40f, 0)) : i == 2 ? r.body.transformPosition(new Vector3f(0, -.15f, 0)) : boot(r, true).lerp(boot(r, false), .5f); }
    /** Its place in the ring of loot that floats round him. */
    private static Vector3f orbit(int i, int of, double b, Elf e) { boolean big = i < 4; double u = big ? (i + .5) / 4 : (i - 4 + .5) / (of - 4), a = Math.PI * (1.06 - 1.12 * u) + .10 * Math.sin(b * 1.7 + i), d = big ? 1.0 : .80; return new Vector3f(e.at).add((float) (Math.cos(a) * d), (float) ((big ? .10 + .50 * Math.sin(a) : -.62) + .06 * Math.sin(b * 2.3 + i * 2)), (float) (-.30 - .35 * Math.sin(a) + (big ? 0 : .5))); }
    /** Torn off: with his hands for a moment, then up into the ring. */
    private static Vector3f slot(int i, double b, Elf e, Rig r) {
        double k = OFF[i], near = out(k, k + .16, b), q = ease(k + .30, k + .75, b); double[] w = path(k, RIP); Vector3f from = middle(i, k, hero(k - .001)).sub((float) w[0], (float) w[1], (float) w[2]).add(e.at), held = new Vector3f(e.at).add((float) (Math.sin(e.yaw * D) * .40), HELD[i], (float) (Math.cos(e.yaw * D) * .40)); return from.lerp(held, (float) near).lerp(orbit(i, 4, b, e), (float) q);
    }
    private static void loot(Stage s, double b, Elf e, Rig r) {
        double t = b * Score.BEAT; for (int i = 0; i < 4; i++) { double f = b - OFF[i]; if (f < 0) continue; Vector3f c = slot(i, b, e, r); double small = lerp(lerp(1, .85, out(0, .16, f)), .56, ease(.30, .75, f)), turn = f * 2.4 + i; Rig g = new Rig(Rig.pose("rs 5, ro 8, ls 5, lo 8, rlo 4, llo 4")); g.metal = metal; g.at(new Matrix4f().translate(c).rotateY((float) turn).rotateZ((float) (.35 * Math.sin(turn * 1.3))).scale((float) small).translate(0, (float) -LOW[i], 0), 1); KitMovie.piece(s, g, i, 0, 1); s.puff(Stage.GLOW, c.x, c.y, c.z, .5 * small, .35, 1, .45, .06, 0, 0, 0); }
        for (int i = 0; i < things; i++) {      // out of the pockets, into the snow, and up to him
            double born = SHAKES[i % 3] - .02 + (i / 3) * .06, f = (b - born) * Score.BEAT; if (f < 0) continue; double a = Fx.r(i, 3) * TAU, v = .5 + .9 * Fx.r(i, 4), x = Math.cos(a) * v * Math.min(f, .75), z = .25 + (.3 + Math.abs(Math.sin(a)) * v) * Math.min(f, .75), y = Math.max(.16, 1.25 + 1.5 * f - 6.5 * f * f), up = ease(9.2 + i * .06, 9.75 + i * .06, b); Vector3f c = new Vector3f((float) x, (float) y, (float) z).lerp(orbit(4 + i, 4 + Math.max(1, things), b, e), (float) up); double sz = .62 * (1 - .15 * up);
            s.draw("elf_thing" + i, new Matrix4f().translate(c).rotateY((float) (t * 3 + i)).rotateZ((float) (y > .17 && up <= 0 ? t * 7 + i : .4)).scale((float) sz).translate(0, -.5f, 0)); if (up > 0) s.puff(Stage.GLOW, c.x, c.y, c.z, .26, 1, .85, .4, .14, 0, 0, 0); }
    }

    // ------------------------------------------------------------------ the pictures
    static void shoot(Stage s, double b) {
        double t = b * Score.BEAT; SantaMovie.night(s); s.moon = .20f; s.draw("village", new Matrix4f()); s.shadowAt.set(0, 1, 0); s.shadowR = 5; s.light0(1.9, 3.0, 3.2, 6.5, 3.1, 2.4, 1.8); s.light1(-2.4, 2.4, -1.6, 5, .9, 1.5, 2.6); boolean eye = b >= 2 && b < 3.5;
        Rig r = hero(b); if (!eye) { float[] on = new float[4]; for (int i = 0; i < 4; i++) on[i] = b < OFF[i] ? 1 : 0; r.player(s, on, new float[4], 0); }
        if (b > .65 && b < GONE) { Elf e = elf(b, r).draw(s); if (b >= 4) loot(s, b, e, r);
            for (int i = 0; i < 46; i++) { double u = (Fx.r(i, 1) + t * .9) % 1; s.puff(Stage.SPARK, e.at.x + Fx.rr(i, 2) * .34, e.at.y - .45 - u * .9, e.at.z + Fx.rr(i, 3) * .3, .06 * (1 - u * .5), i % 3 == 0 ? .5 : 1, i % 3 == 0 ? 1 : .85, i % 3 == 0 ? .55 : .4, (1 - u) * .85, 0, 0, i); }
            if (b > 13.35) Fx.trail(s, e.at, new Vector3f(12, 20, -42).normalize(), 5 * ramp(13.35, 13.7, b), .5, 40, t, 0, .7); if (eye) { s.light0(1.6, 2.6, -.8, 3.4, 1.5, 1.2, .95); s.light1(-1.4, 1.6, -.2, 2.2, .35, .45, .7); } else if (b >= 9.9 && b < 13.3) s.light1(e.at.x - .6, e.at.y + .7, e.at.z + 1.8, 3.4, 2.2, 1.9, 1.6); }
        // each piece gives with a pop
        for (int i = 0; i < 4; i++) { double a = (b - OFF[i]) * Score.BEAT; if (a < 0 || a > 1.4) continue; Vector3f c = middle(i, OFF[i], hero(OFF[i] - .001)); Fx.pop(s, c.x, c.y, c.z + .3, a, .26, .55, .48, .30); Fx.sparks(s, c.x, c.y, c.z + .2, a, 60, 4.6, .7, .055, 1, .85, .5, 20 + i); s.shake(1.9 * hit(OFF[i], .5, b)); s.flash += (float) (.16 * hit(OFF[i], .3, b)); }
        Fx.dust(s, 0, .05, 0, (b - 9.25) * Score.BEAT, 60, 3.4, 1.1, .6, .9, .93, 1, .55, 61); s.shake(2.6 * hit(9.25, .6, b)); for (double k : SHAKES) s.shake(.9 * hit(k - .1, .4, b));
        if (b >= GONE) { double a = (b - GONE) * Score.BEAT; s.puff(Stage.SPARK, 12, 22, -42, 5.5 * hit(GONE, 2.2, b), 1, 1, .85, 1, 0, 0, a * 2); s.puff(Stage.GLOW, 12, 22, -42, 7 * hit(GONE, 1.6, b), .6, 1, .7, .8, 0, 0, 0); for (int i = 0; i < 26 && b > 15.8; i++) { double u = (Fx.r(i, 5) + t * .7) % 1; if (i < 5) s.puff(Stage.SMOKE, .05 * Fx.rr(i, 6), 1.02 + u * .25, .42 + u * .4, .10 + .16 * u, .9, .95, 1, .30 * (1 - u), Fx.r(i, 7), u, i); } }
        Fx.snow(s, 380, 14, t, .9, .3, .1, .035, .8);

        if (b < 2) { double q = b / 2; s.view(.35 - .25 * q, 1.35 + .15 * q, 4.3 - .9 * q, -.10 * q, lerp(1.15, 1.45, q), 0, 46 - 3 * q); }
        else if (eye) { double q = b - 2; s.view(0, 1.66, .10, .02 * Math.sin(t * 3), 1.60, 1.3, 58 - 5 * q); s.roll = (float) (.03 * Math.sin(t * 2.6)); s.shake(.5 * hit(2.45, .4, b)); }
        else if (b < 4.5) { double q = b - 3.5; s.view(-.35 + .1 * q, 1.62 + .15 * q, 3.1 - .35 * Math.min(.5, q), .02, 2.02 + .35 * ease(3.97, 4.2, b), 0, 50); s.roll = .04f; }
        else if (b < 5.5) { double q = b - 4.5; s.view(-.95 + .2 * q, 1.25, 3.3 - .3 * q, .30 + .15 * ease(4.97, 5.2, b), 1.32, 0, 46); s.roll = -.05f; }
        else if (b < 6.5) { double q = b - 5.5; s.view(.95 - .2 * q, .85, 3.4 - .3 * q, -.28 - .12 * ease(5.97, 6.2, b), 1.05 + .15 * ease(5.97, 6.2, b), 0, 50); s.roll = .05f; }
        else if (b < 9.9) { double q = (b - 6.5) / 3.4; s.view(.5 - .7 * q, 1.5, 5.4 - .4 * q, 0, 1.98, 0, 47); }
        else if (b < 12) { double q = ease(9.9, 11.8, b); s.view(.25 - .15 * q, 1.75 + .25 * q, 3.3 - 1.15 * q, .04, lerp(1.75, 2.28, q), -.3, 50 - 4 * q); }
        else if (b < GONE) { double q = b - 12, u = in(13.4, 14, b); s.view(-.25, 1.75 - .35 * ease(13, 13.4, b), 2.9 + .8 * ease(13, 13.4, b), lerp(0, 4.2, u), lerp(2.12 - .3 * ease(13, 13.4, b), 9, u), lerp(-.3, -14, u), 50 + 8 * u); }
        else { double q = (b - GONE) / 4, d = ease(14.5, 15.1, b); s.view(lerp(-.6, .05, d), lerp(.7, .95, d), lerp(4.6, 3.55 - .25 * q, d), lerp(1.1, 0, d), lerp(2.6, 1.12, d), lerp(-6, 0, d), lerp(58, 48, d)); }
        for (double k : new double[]{3.5, 4.5, 5.5}) s.flash += (float) (.10 * hit(k, .15, b)); s.fade = (float) (1 - ramp(0, .5, b)); s.flashCol.set(1, .98f, .9f);
    }
    static void words(GuiGraphics g, double b, String viewer) {
        CineClient.text(g, "@" + viewer.toUpperCase(), .16, .075, 0xFFC93C, CineClient.show(b, .3, 1.95), b); CineClient.text(g, "SENT THE ELF", .245, .06, 0xFFFFFF, CineClient.show(b, .6, 1.95), b); CineClient.tag(g, viewer, b, 3.6, 13.2);
        CineClient.text(g, "GIVE ME THAT!", .85, .10, 0x7CFF6B, CineClient.show(b, 2.12, 3.6), b); CineClient.text(g, "YOU DON'T NEED THIS!", .85, .085, 0x7CFF6B, CineClient.show(b, 9.95, 12.0), b);
        CineClient.text(g, "INVENTORY CLEARED", .16, .06, 0xFFFFFF, CineClient.show(b, 14.6, 17.4), b); CineClient.text(g, "ALL GONE!", .245, .12, 0xFF5A4A, CineClient.show(b, 14.2, 17.4), b);
    }
}
