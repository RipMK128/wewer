package com.mythicpowers.fx;

import com.mythicpowers.MythicPowers;
import com.mythicpowers.power.AbilitySpec;
import com.mythicpowers.power.Heads;
import com.mythicpowers.power.Power;
import com.mythicpowers.power.Rarity;
import com.mythicpowers.power.Theme;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;

/**
 * The custom effect engine. NOTHING here uses Minecraft blocks or items:
 *  - "light" is drawn with coloured, see-through panels (text displays with a coloured background),
 *    shaped into sparks, beams, pillars, rings and ghostly silhouettes in each power's exact colours,
 *  - "orbs" are the power's own custom-textured icon, spinning and glowing.
 * Everything is animated smoothly by the client and is never saved to the world.
 */
public final class Displays {

    private static final float DIAMOND = 0.7854f; // 45 degrees

    private final MythicPowers plugin;
    private final Set<Entity> live = new HashSet<>();

    /** When each temporary effect should disappear (server tick). One sweep per tick removes them. */
    private final java.util.Map<Entity, Integer> expiry = new java.util.HashMap<>();

    public Displays(MythicPowers plugin) {
        this.plugin = plugin;
        Bukkit.getScheduler().runTaskTimer(plugin, this::sweep, 1L, 1L);
    }

    private void sweep() {
        if (expiry.isEmpty()) return;
        int now = Bukkit.getCurrentTick();
        java.util.Iterator<java.util.Map.Entry<Entity, Integer>> it = expiry.entrySet().iterator();
        while (it.hasNext()) {
            java.util.Map.Entry<Entity, Integer> en = it.next();
            if (en.getValue() > now) continue;
            it.remove();
            Entity e = en.getKey();
            live.remove(e);
            if (e.isValid()) e.remove();
        }
    }

    /** A single tiny mote of custom light (used for every point of rings, spirals, trails...). */
    public void mote(Location at, Color color, float size) {
        float s = Math.max(0.05f, Math.min(0.6f, size * 0.11f));
        quad(at, color, 225, quadTf(roll(DIAMOND), s, s, new Vector3f()), Display.Billboard.CENTER, 4);
    }

    private boolean glowEnabled() {
        return plugin.getConfig().getBoolean("vfx.glow-outlines", true);
    }

    private static ThreadLocalRandom rnd() { return ThreadLocalRandom.current(); }

    // =====================================================================================
    //                                   SPAWNING
    // =====================================================================================

    /** A flat coloured light panel. Use quadTf / barTf for the shape. */
    public TextDisplay quad(Location at, Color color, int alpha, Transformation tf, Display.Billboard billboard, int life) {
        Location l = at.clone();
        l.setYaw(0f);
        l.setPitch(0f);
        Color bg = Color.fromARGB(Math.max(0, Math.min(255, alpha)), color.getRed(), color.getGreen(), color.getBlue());
        Consumer<TextDisplay> init = d -> {
            d.text(Component.text(" "));
            d.setBillboard(billboard);
            d.setDefaultBackground(false);
            d.setBackgroundColor(bg);
            d.setShadowed(false);
            d.setSeeThrough(false);
            d.setLineWidth(200);
            d.setBrightness(new Display.Brightness(15, 15));
            d.setViewRange(2.0f);
            d.setShadowRadius(0f);
            d.setPersistent(false);
            d.setTransformation(tf);
        };
        TextDisplay d = l.getWorld().spawn(l, TextDisplay.class, init);
        track(d, life);
        return d;
    }

    /** Floating item (rendered like an inventory icon). */
    public ItemDisplay item(Location at, ItemStack stack, Transformation tf, int life) {
        Location l = at.clone();
        l.setYaw(0f);
        l.setPitch(0f);
        ItemStack copy = stack.clone();
        Consumer<ItemDisplay> init = d -> {
            d.setItemStack(copy);
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.GUI);
            d.setTransformation(tf);
            d.setBrightness(new Display.Brightness(15, 15));
            d.setViewRange(1.5f);
            d.setShadowRadius(0f);
            d.setPersistent(false);
        };
        ItemDisplay d = l.getWorld().spawn(l, ItemDisplay.class, init);
        track(d, life);
        return d;
    }

    /** The power's own custom orb (its icon), glowing in the power's colour. */
    public ItemDisplay orb(Location at, Power power, float scale, int life) {
        ItemDisplay d = item(at, Heads.of(power), orbTf(new Quaternionf(), scale), life);
        if (glowEnabled()) {
            d.setGlowing(true);
            d.setGlowColorOverride(power.theme().rawPrimary());
        }
        return d;
    }

    public TextDisplay text(Location at, Component text, float scale, Display.Billboard billboard, int life) {
        Location l = at.clone();
        l.setYaw(0f);
        l.setPitch(0f);
        Consumer<TextDisplay> init = d -> {
            d.text(text);
            d.setBillboard(billboard);
            d.setDefaultBackground(false);
            d.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
            d.setShadowed(false);
            d.setSeeThrough(false);
            d.setBrightness(new Display.Brightness(15, 15));
            d.setViewRange(1.5f);
            d.setPersistent(false);
            d.setTransformation(new Transformation(new Vector3f(), new Quaternionf(),
                    new Vector3f(scale, scale, scale), new Quaternionf()));
        };
        TextDisplay d = l.getWorld().spawn(l, TextDisplay.class, init);
        track(d, life);
        return d;
    }

    /** A round glowing orb: a filled circle that always faces the viewer, centred on `at`. */
    public TextDisplay roundOrb(Location at, Color color, float scale, int opacity, int life) {
        return roundGlyph(at, "●", color, scale, opacity, life);
    }

    /** A round ring of light (an outlined circle) that always faces the viewer, centred on `at`. */
    public TextDisplay roundRing(Location at, Color color, float scale, int opacity, int life) {
        return roundGlyph(at, "◯", color, scale, opacity, life);
    }

    private TextDisplay roundGlyph(Location at, String glyph, Color color, float scale, int opacity, int life) {
        Location l = at.clone();
        l.setYaw(0f);
        l.setPitch(0f);
        Component c = Component.text(glyph, TextColor.color(color.asRGB()));
        byte alpha = (byte) Math.max(64, Math.min(255, opacity));
        Consumer<TextDisplay> init = d -> {
            d.text(c);
            d.setBillboard(Display.Billboard.CENTER);
            d.setDefaultBackground(false);
            d.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
            d.setShadowed(false);
            d.setSeeThrough(false);
            d.setTextOpacity(alpha);
            d.setBrightness(new Display.Brightness(15, 15));
            d.setViewRange(2.0f);
            d.setShadowRadius(0f);
            d.setPersistent(false);
            d.setTransformation(roundTf(scale));
        };
        TextDisplay d = l.getWorld().spawn(l, TextDisplay.class, init);
        track(d, life);
        return d;
    }

    private void track(Entity e, int life) {
        live.add(e);
        if (life > 0) expiry.put(e, Bukkit.getCurrentTick() + life);
    }

    public void remove(Entity e) {
        if (e == null) return;
        live.remove(e);
        expiry.remove(e);
        if (e.isValid()) e.remove();
    }

    public void cleanup() {
        for (Entity e : new ArrayList<>(live)) {
            if (e.isValid()) e.remove();
        }
        live.clear();
        expiry.clear();
    }

    // =====================================================================================
    //                                  ANIMATION
    // =====================================================================================

    /** Smoothly morph a display into a new shape over `duration` ticks, starting after `delay` ticks. */
    public void animate(Display d, Transformation to, int duration, int delay) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!d.isValid()) return;
            d.setInterpolationDelay(0);
            d.setInterpolationDuration(Math.max(1, duration));
            d.setTransformation(to);
        }, Math.max(1, delay));
    }

    /** Smoothly glide a display to a new position over `duration` ticks, starting after `delay` ticks. */
    public void glide(Display d, Location to, int duration, int delay) {
        d.setTeleportDuration(Math.max(1, Math.min(59, duration)));
        Location dest = to.clone();
        dest.setYaw(0f);
        dest.setPitch(0f);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (d.isValid()) d.teleport(dest);
        }, Math.max(1, delay));
    }

    /** Immediately start rotating an orb. */
    public void spin(Display d, Quaternionf rot, float scale, int duration) {
        if (!d.isValid()) return;
        d.setInterpolationDelay(0);
        d.setInterpolationDuration(duration);
        d.setTransformation(orbTf(rot, scale));
    }

    // =====================================================================================
    //                               SHAPE TRANSFORMS
    // =====================================================================================

    /**
     * A w x h light panel centred on the entity (+ offset), lying in the rotated XY plane.
     * (A text display holding a single space draws a 1/8 x 1/4 block background; scale 8,4 makes it 1x1.)
     */
    public static Transformation quadTf(Quaternionf rot, float w, float h, Vector3f offset) {
        Vector3f t = new Vector3f(-0.1f * w, -0.5f * h, 0f);
        new Quaternionf(rot).transform(t);
        t.add(offset);
        return new Transformation(t, new Quaternionf(rot), new Vector3f(8f * w, 4f * h, 1f), new Quaternionf());
    }

    /** A vertical bar w wide and h tall standing on the entity position (for VERTICAL billboards). */
    public static Transformation barTf(float w, float h) {
        return new Transformation(new Vector3f(-0.1f * w, 0f, 0f), new Quaternionf(),
                new Vector3f(8f * w, 4f * h, 1f), new Quaternionf());
    }

    public static Transformation orbTf(Quaternionf rot, float scale) {
        return new Transformation(new Vector3f(), new Quaternionf(rot), new Vector3f(scale, scale, scale), new Quaternionf());
    }

    /** Size for roundOrb / roundRing. A text display grows up from its base, so it is shifted down to stay centred. */
    public static Transformation roundTf(float scale) {
        return new Transformation(new Vector3f(0f, -0.11f * scale, 0f), new Quaternionf(),
                new Vector3f(scale, scale, scale), new Quaternionf());
    }

    public static Quaternionf randomRot() {
        ThreadLocalRandom r = rnd();
        return new Quaternionf().rotateXYZ(r.nextFloat() * 6.283f, r.nextFloat() * 6.283f, r.nextFloat() * 6.283f);
    }

    private static Quaternionf roll(float angle) {
        return new Quaternionf().rotationZ(angle);
    }

    private static Vector3f randomUnit() {
        ThreadLocalRandom r = rnd();
        Vector3f v = new Vector3f((float) r.nextGaussian(), (float) r.nextGaussian(), (float) r.nextGaussian());
        if (v.lengthSquared() < 1e-4f) v.set(0, 1, 0);
        return v.normalize();
    }

    // =====================================================================================
    //                               LIGHT PRIMITIVES
    // =====================================================================================

    private int sparkTick = -1;
    private int sparksUsed = 0;

    /**
     * Sparks and sprites are the effects that get multiplied by the effect intensity (a StrikeDown finale makes
     * thousands). vfx.max-sparks-per-tick caps how many the whole server makes per tick, so big fights stay smooth.
     */
    private boolean sparkBudget() {
        int now = Bukkit.getCurrentTick();
        if (now != sparkTick) {
            sparkTick = now;
            sparksUsed = 0;
        }
        int max = plugin.getConfig().getInt("vfx.max-sparks-per-tick", 500);
        if (max > 0 && sparksUsed >= max) return false;
        sparksUsed++;
        return true;
    }

    /** A glowing diamond of light that always faces the viewer and fades away. */
    public void sprite(Location at, Color color, int alpha, float size, int life) {
        if (!sparkBudget()) return;
        TextDisplay d = quad(at, color, alpha, quadTf(roll(DIAMOND), size, size, new Vector3f()), Display.Billboard.CENTER, life + 1);
        animate(d, quadTf(roll(DIAMOND + 1.2f), 0.01f, 0.01f, new Vector3f()), Math.max(2, life - 2), 2);
    }

    /** A spark that flies from one point to another while shrinking. */
    public void spark(Location from, Location to, Color color, int alpha, float size, int ticks) {
        if (!sparkBudget()) return;
        TextDisplay d = quad(from, color, alpha, quadTf(roll(DIAMOND), size, size, new Vector3f()), Display.Billboard.CENTER, ticks + 3);
        glide(d, to, ticks, 1);
        animate(d, quadTf(roll(DIAMOND + 1.5f), 0.01f, 0.01f, new Vector3f()), ticks, 2);
    }

    /** Sparks exploding outward in every direction. */
    public void burst(Location center, Theme t, int count, double distance, int life) {
        for (int i = 0; i < count; i++) {
            Vector3f dir = randomUnit().mul((float) (distance * (0.6 + rnd().nextDouble() * 0.6)));
            Location to = center.clone().add(dir.x, dir.y, dir.z);
            Color c = i % 3 == 0 ? t.accent() : (i % 3 == 1 ? t.primary() : t.secondary());
            spark(center, to, c, 230, 0.16f + rnd().nextFloat() * 0.16f, life);
        }
    }

    /** A ring of light sparks racing outward (or inward if r1 < r0). */
    public void shockwave(Location center, Theme t, double r0, double r1, int count, int ticks, float size) {
        double phase = rnd().nextDouble(Math.PI * 2);
        for (int i = 0; i < count; i++) {
            double a = phase + i * Math.PI * 2 / count;
            double cx = Math.cos(a), cz = Math.sin(a);
            Location from = center.clone().add(cx * r0, 0, cz * r0);
            Location to = center.clone().add(cx * r1, 0.15, cz * r1);
            spark(from, to, i % 2 == 0 ? t.primary() : t.accent(), 235, size, ticks);
        }
    }

    /**
     * A laser: four light panels around the beam's axis (so it is visible from every side)
     * that collapse to nothing.
     */
    public void beam(Location from, Vector dir, double length, Color color, int alpha, float width, int life) {
        Vector3f d = new Vector3f((float) dir.getX(), (float) dir.getY(), (float) dir.getZ());
        if (d.lengthSquared() < 1e-6f) return;
        d.normalize();
        float len = (float) Math.max(0.1, length);
        Quaternionf base = new Quaternionf().rotationTo(new Vector3f(0, 1, 0), d);
        Vector3f mid = new Vector3f(d).mul(len / 2f);
        for (int i = 0; i < 4; i++) {
            Quaternionf q = new Quaternionf(base).rotateY(i * 1.5708f);
            TextDisplay p = quad(from, color, alpha, quadTf(q, width, len, mid), Display.Billboard.FIXED, life + 1);
            animate(p, quadTf(q, 0.005f, len, mid), Math.max(2, life - 2), 2);
        }
    }

    /** A pillar of light that rises out of the ground, holds, then thins away. */
    public TextDisplay pillar(Location base, Color color, int alpha, float width, float height, int grow, int life) {
        TextDisplay p = quad(base, color, alpha, barTf(width, 0.02f), Display.Billboard.VERTICAL, life + 1);
        animate(p, barTf(width, height), Math.max(1, grow), 1);
        animate(p, barTf(0.005f, height), Math.max(2, life / 3), Math.max(2, life - life / 3));
        return p;
    }

    /** A bolt of light slamming down from the sky onto a point. */
    public void strike(Location ground, Color outer, Color inner, float width, double height, int life) {
        float h = (float) height;
        TextDisplay a = quad(ground, outer, 120, barTf(width * 2.2f, h), Display.Billboard.VERTICAL, life + 1);
        TextDisplay b = quad(ground, inner, 245, barTf(width, h), Display.Billboard.VERTICAL, life + 1);
        animate(a, barTf(0.005f, h), Math.max(2, life - 1), 1);
        animate(b, barTf(0.005f, h), Math.max(2, life - 1), 2);
    }

    /** A see-through glowing silhouette of a person (afterimages, rewinds). */
    public void ghost(Location feet, Color color, int life) {
        Location body = feet.clone();
        Location head = feet.clone().add(0, 1.45, 0);
        TextDisplay b = quad(body, color, 110, barTf(0.62f, 1.4f), Display.Billboard.VERTICAL, life + 1);
        TextDisplay h = quad(head, color, 140, barTf(0.46f, 0.46f), Display.Billboard.VERTICAL, life + 1);
        animate(b, barTf(0.01f, 1.4f), Math.max(2, life - 2), 2);
        animate(h, barTf(0.01f, 0.46f), Math.max(2, life - 2), 2);
    }

    /** An X of light that flashes out of every hit. */
    public void hitStar(Location at, Theme theme) {
        float spin = rnd().nextFloat() * 1.2f;
        for (int i = 0; i < 2; i++) {
            Quaternionf q = roll((i == 0 ? DIAMOND : -DIAMOND) + spin);
            TextDisplay d = quad(at, i == 0 ? theme.accent() : theme.primary(), 235,
                    quadTf(q, 0.1f, 0.3f, new Vector3f()), Display.Billboard.CENTER, 8);
            animate(d, quadTf(q, 0.02f, 1.7f, new Vector3f()), 5, 1);
        }
        TextDisplay flash = quad(at, Color.WHITE, 160, quadTf(roll(DIAMOND), 0.5f, 0.5f, new Vector3f()), Display.Billboard.CENTER, 5);
        animate(flash, quadTf(roll(DIAMOND), 0.01f, 0.01f, new Vector3f()), 3, 1);
        // and a quick ring of light bursts out of the hit (vfx.hit-rings)
        if (plugin.getConfig().getBoolean("vfx.hit-rings", true)) {
            TextDisplay ring = roundRing(at, theme.accent(), 0.4f, 220, 7);
            animate(ring, roundTf(7f), 5, 1);
        }
    }

    /** A glowing diamond of light lying flat on the ground (seen from above), e.g. under magic circles. */
    public TextDisplay floor(Location at, Color color, int alpha, float size, int life) {
        Quaternionf q = new Quaternionf().rotationX(-1.5708f).rotateZ(DIAMOND);
        TextDisplay d = quad(at, color, alpha, quadTf(q, 0.1f, 0.1f, new Vector3f()), Display.Billboard.FIXED, life + 1);
        animate(d, quadTf(q, size, size, new Vector3f()), 6, 1);
        animate(d, quadTf(q, 0.01f, 0.01f, new Vector3f()), 6, Math.max(2, life - 6));
        return d;
    }

    /** A big soft flash of light. */
    public void flash(Location at, Color color, float size, int life) {
        TextDisplay d = quad(at, color, 150, quadTf(roll(DIAMOND), size * 0.3f, size * 0.3f, new Vector3f()), Display.Billboard.CENTER, life + 1);
        animate(d, quadTf(roll(DIAMOND), size, size, new Vector3f()), 2, 1);
        animate(d, quadTf(roll(DIAMOND), 0.01f, 0.01f, new Vector3f()), Math.max(2, life - 3), 3);
    }

    // =====================================================================================
    //                                 BIGGER EFFECTS
    // =====================================================================================

    /** Runes orbiting a point. */
    public void runeCircle(Location center, Theme theme, double radius, int count, int life, float scale, double height) {
        List<TextDisplay> glyphs = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            double a = i * Math.PI * 2 / count;
            Location l = center.clone().add(Math.cos(a) * radius, height, Math.sin(a) * radius);
            Component c = Component.text(theme.rune(i), theme.text()).decoration(TextDecoration.BOLD, true);
            TextDisplay td = text(l, c, scale, Display.Billboard.CENTER, life);
            td.setTeleportDuration(3);
            glyphs.add(td);
        }
        new BukkitRunnable() {
            int tick = 0;

            @Override
            public void run() {
                tick += 2;
                if (tick >= life) {
                    cancel();
                    return;
                }
                for (int i = 0; i < glyphs.size(); i++) {
                    TextDisplay td = glyphs.get(i);
                    if (!td.isValid()) continue;
                    double a = tick * 0.05 + i * Math.PI * 2 / glyphs.size();
                    Location l = center.clone().add(Math.cos(a) * radius,
                            height + Math.sin(tick * 0.1 + i) * 0.15, Math.sin(a) * radius);
                    td.teleport(l);
                }
            }
        }.runTaskTimer(plugin, 2L, 2L);
    }

    /** Floating text that rises from a point and shrinks away. */
    public void risingText(Location at, Component text, float scale, double rise, int life) {
        TextDisplay td = text(at, text, scale, Display.Billboard.CENTER, life);
        glide(td, at.clone().add(0, rise, 0), Math.max(1, life - 4), 2);
        animate(td, new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(0.05f, 0.05f, 0.05f),
                new Quaternionf()), 5, Math.max(2, life - 6));
    }

    /** Every cast: a sigil under the caster, the power's orb flaring above them and the ability name rising. */
    public void castFx(Player p, Power power, AbilitySpec spec, boolean ultimate, double fx) {
        Theme t = power.theme();
        int extra = Math.max(1, (int) Math.round(fx));
        Location feet = p.getLocation().add(0, 0.06, 0);
        double rot = rnd().nextDouble(Math.PI * 2);
        Fx.ring(feet, Fx.up(), 1.15, 24, rot, t.primary(), 1.0f);
        Fx.star(feet, Fx.up(), 1.15, 5, rot, t.secondary(), 0.8f);
        Fx.ring(feet, Fx.up(), 0.55, 14, -rot, t.accent(), 0.8f);
        shockwave(feet.clone().add(0, 0.2, 0), t, 0.3, 1.4, (int) Math.round(10 * fx), 6, 0.16f);
        floor(feet, t.secondary(), 110, 2.2f, 12);
        pillar(p.getLocation(), t.primary(), 140, 0.5f, 2.8f, 2, 8);

        // energy pulled in from all around into your chest
        Location chest = p.getLocation().add(0, 1.2, 0);
        int pulls = (int) Math.round(6 * fx);
        for (int i = 0; i < pulls; i++) {
            double a = i * Math.PI * 2 / pulls + rot;
            Location from = chest.clone().add(Math.cos(a) * 2.2, rnd().nextDouble(-0.8, 1.2), Math.sin(a) * 2.2);
            spark(from, chest, i % 2 == 0 ? t.accent() : t.primary(), 230, 0.2f, 5);
        }

        ItemDisplay o = orb(p.getEyeLocation().add(0, 0.55, 0), power, 0.05f, 16);
        animate(o, orbTf(new Quaternionf().rotateY(3.1f), ultimate ? 0.75f : 0.45f), 4, 1);
        animate(o, orbTf(new Quaternionf().rotateY(6.2f), 0.01f), 8, 8);

        Component name = Component.text((ultimate ? "✦ " : "") + spec.name() + (ultimate ? " ✦" : ""), t.text())
                .decoration(TextDecoration.BOLD, true);
        risingText(p.getEyeLocation().add(0, 1.1, 0), name, ultimate ? 1.4f : 0.9f, ultimate ? 1.4 : 0.8, ultimate ? 34 : 22);

        if (fx >= 1.8) {
            // at the default intensity (2.0) and up, every power: a second sigil and a halo ring above the caster
            shockwave(p.getLocation().add(0, 2.4, 0), t, 1.6, 0.2, (int) Math.round(8 * fx), 6, 0.14f);
            runeCircle(p.getLocation().add(0, 0.4, 0), t, 1.4, 4 + extra, 22, 1.1f, 0);
        }

        // every cast: a crown of round orbs bursts out above the caster and a ring of light pulses out (vfx.cast-crown)
        boolean voidborn = power.rarity() == Rarity.VOIDBORN;
        if (plugin.getConfig().getBoolean("vfx.cast-crown", true)) {
            Location crown = p.getLocation().add(0, 2.6, 0);
            int beads = voidborn ? 8 : 5;
            double spread = voidborn ? 2.4 : 1.8;
            for (int i = 0; i < beads; i++) {
                double a = rot + i * Math.PI * 2 / beads;
                TextDisplay bead = roundOrb(crown, i % 2 == 0 ? t.primary() : t.accent(), voidborn ? 1.8f : 1.2f, 255, 12);
                glide(bead, crown.clone().add(Math.cos(a) * spread, rnd().nextDouble(-0.4, 0.6), Math.sin(a) * spread), 10, 1);
            }
            TextDisplay pulse = roundRing(p.getLocation().add(0, 1, 0), t.accent(), 1f, 220, 10);
            animate(pulse, roundTf(voidborn ? 24f : 16f), 8, 1);
        }

        if (voidborn) {
            // Voidborn casts also fire a beam of light into the sky
            pillar(p.getLocation(), t.secondary(), 120, 1.2f, 24f, 3, 14);
            if (power == Power.STRIKEDOWN) {
                // StrikeDown: a shock ring bursts out and a ring of lightning strikes down around you on every cast
                TextDisplay shock = roundRing(p.getLocation().add(0, 1, 0), t.primary(), 1f, 230, 12);
                animate(shock, roundTf(36f), 9, 1);
                for (int i = 0; i < 5; i++) {
                    double a = rot + i * Math.PI * 2 / 5;
                    Location g = p.getLocation().add(Math.cos(a) * 3, 0, Math.sin(a) * 3);
                    strike(g, t.primary(), t.accent(), 0.5f, 18, 6);
                    Fx.bolt(g.clone().add(0, 18, 0), g, t.accent(), 1.0f, 0.6);
                }
            }
        }

        if (!ultimate) return;

        // ULTIMATE: pillars of light into the sky, a shockwave and a rune circle
        Location base = p.getLocation();
        pillar(base, t.primary(), 110, 2.4f, 40f, 4, 18);
        pillar(base, t.accent(), 235, 0.7f, 40f, 3, 16);
        shockwave(base.clone().add(0, 0.4, 0), t, 0.5, 6.0, 28, 11, 0.32f);
        runeCircle(base.clone().add(0, 0.3, 0), t, 2.6, 8, 36, 1.7f, 0);
        flash(base.clone().add(0, 1, 0), Color.WHITE, 3.5f, 8);
        Fx.expandingRing(plugin, base.clone().add(0, 0.1, 0), 6, 12, t.primary(), t.secondary());

        p.showTitle(Title.title(Component.empty(), name,
                Title.Times.times(Duration.ofMillis(50), Duration.ofMillis(900), Duration.ofMillis(300))));
        if (plugin.getConfig().getBoolean("vfx.ultimate-announce", true)) {
            Component msg = Component.text(p.getName(), NamedTextColor.WHITE).decoration(TextDecoration.BOLD, true)
                    .append(Component.text(" unleashes ", NamedTextColor.GRAY).decoration(TextDecoration.BOLD, false))
                    .append(name);
            for (Player other : p.getWorld().getPlayers()) {
                double radius = plugin.getConfig().getDouble("vfx.ultimate-announce-radius", 45);
                if (other.equals(p) || other.getLocation().distanceSquared(base) > radius * radius) continue;
                other.sendActionBar(msg);
                other.playSound(other.getLocation(), t.cast(), 0.6f, 0.6f);
            }
        }
    }

    /** "Soul shatter" where a player dies to a power user: light explodes and the killer's power orb rises. */
    public void killFx(Location deathLoc, Power killerPower) {
        Theme t = killerPower.theme();
        Location mid = deathLoc.clone().add(0, 1, 0);
        shockwave(mid, t, 0.3, 4.0, 24, 10, 0.3f);
        burst(mid, t, 18, 2.6, 12);
        flash(mid, t.accent(), 2.6f, 8);
        pillar(deathLoc, t.primary(), 150, 1.2f, 7f, 3, 22);
        Fx.sphere(mid, 1.4, 70, t.secondary(), 1.4f);
        ItemDisplay o = orb(mid, killerPower, 0.1f, 36);
        animate(o, orbTf(new Quaternionf().rotateY(3.1f), 1.1f), 6, 1);
        glide(o, mid.clone().add(0, 3, 0), 28, 2);
        animate(o, orbTf(new Quaternionf().rotateY(6.2f), 0.01f), 6, 29);
        deathLoc.getWorld().playSound(deathLoc, t.impact(), SoundCategory.PLAYERS, 1.4f, 0.6f);
        deathLoc.getWorld().playSound(deathLoc, Sound.ENTITY_WARDEN_SONIC_BOOM, SoundCategory.PLAYERS, 0.6f, 1.6f);
    }

    /** Floating "-2.5❤" number that rises and fades. */
    public void damageNumber(Location at, double amount, TextColor color) {
        ThreadLocalRandom r = rnd();
        Location l = at.clone().add(r.nextDouble(-0.4, 0.4), 0, r.nextDouble(-0.4, 0.4));
        String num = String.format(Locale.US, "%.1f", amount / 2.0);
        Component c = Component.text("-" + num + "❤", color).decoration(TextDecoration.BOLD, true);
        risingText(l, c, 1.0f, 0.9, 20);
    }
}
