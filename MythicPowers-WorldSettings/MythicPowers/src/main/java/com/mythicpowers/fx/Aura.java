package com.mythicpowers.fx;

import com.mythicpowers.MythicPowers;
import com.mythicpowers.power.Power;
import com.mythicpowers.power.Theme;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.metadata.MetadataValue;
import org.bukkit.potion.PotionEffectType;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Glowing orbs of your power (its custom icon) that constantly circle you, leaving light behind.
 * How many there are is set by vfx.aura-orbs (6 by default).
 */
public final class Aura {

    private record Orbs(Power power, List<ItemDisplay> displays) {}

    private final MythicPowers plugin;
    private final Map<UUID, Orbs> orbs = new HashMap<>();

    public Aura(MythicPowers plugin) {
        this.plugin = plugin;
    }

    /** How many orbs circle each player (1-12). */
    private int count() {
        return Math.max(1, Math.min(12, plugin.getConfig().getInt("vfx.aura-orbs", 6)));
    }

    /** How big each orb is (vfx.aura-orb-size). */
    private float size() {
        return (float) Math.max(0.05, Math.min(2.0, plugin.getConfig().getDouble("vfx.aura-orb-size", 0.28)));
    }

    /** How far from the player the orbs fly, in blocks (vfx.aura-orb-distance). */
    private double distance() {
        return Math.max(0.3, Math.min(5.0, plugin.getConfig().getDouble("vfx.aura-orb-distance", 0.85)));
    }

    /** Called every 2 ticks for each player that has a power. */
    public void tick(Player p, Power power, long tick) {
        boolean hidden = !plugin.getConfig().getBoolean("vfx.aura-shards", true)
                || p.isDead()
                || p.getGameMode() == GameMode.SPECTATOR
                || p.hasPotionEffect(PotionEffectType.INVISIBILITY)
                || vanished(p)
                || !plugin.powers().worldEnabled(p.getWorld());
        if (hidden) {
            remove(p);
            return;
        }
        Location base = p.getLocation();
        int count = count();
        Orbs o = orbs.get(p.getUniqueId());
        if (o == null || o.power() != power || o.displays().size() != count || broken(o, base)) {
            remove(p);
            o = spawn(p, power, count);
        }
        Theme t = power.theme();
        List<ItemDisplay> list = o.displays();
        float size = size();
        double dist = distance();
        for (int i = 0; i < list.size(); i++) {
            double a = tick * 0.12 + i * Math.PI * 2 / list.size();
            Location l = base.clone().add(Math.cos(a) * dist, 1.0 + Math.sin(tick * 0.07 + i * 1.7) * 0.35, Math.sin(a) * dist);
            ItemDisplay d = list.get(i);
            d.teleport(l);
            plugin.displays().spin(d, new Quaternionf().rotateY(tick * 0.3f + i), size, 2);
            if ((tick + i) % 4 == 0) plugin.displays().sprite(l, i % 2 == 0 ? t.primary() : t.accent(), 170, 0.12f, 6);
        }
    }

    /**
     * True if the player is hidden by a vanish plugin (SuperVanish, PremiumVanish, EssentialsX... mark them "vanished")
     * or some other player can't see them. Their orbs and sparks would give them away, so those are not shown.
     */
    public static boolean vanished(Player p) {
        for (MetadataValue v : p.getMetadata("vanished")) {
            if (v.asBoolean()) return true;
        }
        for (Player other : Bukkit.getOnlinePlayers()) {
            if (other != p && !other.canSee(p)) return true;
        }
        return false;
    }

    private boolean broken(Orbs o, Location base) {
        for (ItemDisplay d : o.displays()) {
            if (!d.isValid() || !d.getWorld().equals(base.getWorld()) || d.getLocation().distanceSquared(base) > 64) return true;
        }
        return false;
    }

    private Orbs spawn(Player p, Power power, int count) {
        List<ItemDisplay> list = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            ItemDisplay d = plugin.displays().orb(p.getLocation().add(0, 1, 0), power, size(), 0);
            d.setTeleportDuration(2);
            list.add(d);
        }
        Orbs o = new Orbs(power, list);
        orbs.put(p.getUniqueId(), o);
        return o;
    }

    public void remove(Player p) {
        Orbs o = orbs.remove(p.getUniqueId());
        if (o == null) return;
        for (ItemDisplay d : o.displays()) plugin.displays().remove(d);
    }

    public void removeAll() {
        for (Orbs o : orbs.values()) {
            for (ItemDisplay d : o.displays()) plugin.displays().remove(d);
        }
        orbs.clear();
    }
}
