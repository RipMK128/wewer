package com.mythicpowers.power;

import com.mythicpowers.MythicPowers;
import com.mythicpowers.util.Text;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;

/** Stores powers (in the player's own data, so it survives restarts), cooldowns, unlocks and casting. */
public final class PowerManager {

    public static final int MAX_SLOTS = 5;

    /** Needed to cast abilities, roll, open the power menu and use Reverse Cards. Everyone has it by default. */
    public static final String USE_PERMISSION = "mythicpowers.use";

    public record Snapshot(Location loc, double health, long time) {}

    private record Flash(Component message, long until) {}

    private final MythicPowers plugin;
    private final NamespacedKey powerKey;
    private final NamespacedKey hudKey;
    private final NamespacedKey killsKey;

    private final Map<UUID, long[]> cooldowns = new HashMap<>();
    private final Map<String, Long> lastKillPair = new HashMap<>();
    private final Map<UUID, Long> silencedUntil = new HashMap<>();
    private final Map<UUID, Long> rebirthReadyAt = new HashMap<>();
    private final Set<UUID> rolling = new HashSet<>();
    private final Map<UUID, Deque<Snapshot>> history = new HashMap<>();
    private final Map<UUID, Flash> flashes = new HashMap<>();
    private final Map<String, AbilitySpec> specCache = new HashMap<>();
    private final Map<Power, List<Passive.Buff>> buffCache = new EnumMap<>(Power.class);

    public PowerManager(MythicPowers plugin) {
        this.plugin = plugin;
        this.powerKey = new NamespacedKey(plugin, "power");
        this.hudKey = new NamespacedKey(plugin, "hud");
        this.killsKey = new NamespacedKey(plugin, "kills");
    }

    private FileConfiguration cfg() {
        return plugin.getConfig();
    }

    /** Call after the config is (re)loaded. */
    public void reloadSettings() {
        specCache.clear();
        buffCache.clear();
    }

    // ------------------------------------------------------------------ per-world on/off (/power settings)

    /**
     * True if powers work in this world. Worlds are matched by name (case-insensitive), so this works
     * with Multiverse-Core worlds too, including ones that are not loaded right now.
     */
    public boolean worldEnabled(World world) {
        return world == null || worldEnabled(world.getName());
    }

    public boolean worldEnabled(String worldName) {
        for (String s : cfg().getStringList("disabled-worlds")) {
            if (s.equalsIgnoreCase(worldName)) return false;
        }
        return true;
    }

    /** Turns powers on or off in a world and saves it to config.yml (disabled-worlds). */
    public void setWorldEnabled(String worldName, boolean enabled) {
        List<String> list = new ArrayList<>(cfg().getStringList("disabled-worlds"));
        list.removeIf(s -> s.equalsIgnoreCase(worldName));
        if (!enabled) list.add(worldName);
        cfg().set("disabled-worlds", list);
        plugin.saveConfig();
    }

    /**
     * Turns powers on or off in a world (the Worlds menu and /power settings) and applies it right away
     * to everyone standing there.
     */
    public void changeWorld(String worldName, boolean enabled) {
        setWorldEnabled(worldName, enabled);
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!p.getWorld().getName().equalsIgnoreCase(worldName)) continue;
            applyWorld(p);
            if (enabled) {
                if (has(p)) p.sendActionBar(Component.text("✦ Powers are now enabled in this world", NamedTextColor.GREEN));
                plugin.rolls().autoRollIfNeeded(p, 20L);
            } else if (has(p)) {
                p.sendActionBar(Component.text("✖ Powers are now disabled in this world", NamedTextColor.GRAY));
            }
        }
    }

    /** Every world name in disabled-worlds (as written in the config). */
    public List<String> disabledWorlds() {
        return new ArrayList<>(cfg().getStringList("disabled-worlds"));
    }

    /**
     * Brings a player in line with the world they are standing in: in a disabled world their orbs and
     * passive effects are removed; in an enabled world their passive comes back.
     */
    public void applyWorld(Player p) {
        Power power = get(p);
        if (worldEnabled(p.getWorld())) {
            refreshPassive(p);
        } else {
            plugin.aura().remove(p);
            clearPassive(p, power);
        }
    }

    // ------------------------------------------------------------------ config-driven values

    /** False if the server turned this ability off (powers.<id>.abilities.<slot>.enabled). */
    public boolean abilityEnabled(Power power, int slot) {
        return cfg().getBoolean("powers." + power.id() + ".abilities." + slot + ".enabled", true);
    }

    /** A status from its name in config.yml (NONE, SLOW, BURN...), or the fallback if the name is unknown. */
    public static Status status(String name, Status fallback) {
        if (name == null) return fallback;
        for (Status s : Status.values()) {
            if (s.name().equalsIgnoreCase(name.trim())) return s;
        }
        return fallback;
    }

    /** True if this power's passive works: passives.enabled and powers.<id>.passive.enabled. */
    public boolean passiveOn(Power power) {
        return power != null && cfg().getBoolean("passives.enabled", true)
                && cfg().getBoolean("powers." + power.id() + ".passive.enabled", true);
    }

    /** The permanent potion effects a power's passive gives: powers.<id>.passive.effects, like "SPEED 2". */
    public List<Passive.Buff> passiveBuffs(Power power) {
        List<Passive.Buff> cached = buffCache.get(power);
        if (cached != null) return cached;
        List<Passive.Buff> out = new ArrayList<>();
        String path = "powers." + power.id() + ".passive.effects";
        if (cfg().isList(path)) {
            for (String s : cfg().getStringList(path)) {
                Passive.Buff b = Passive.parse(s);
                if (b != null) out.add(b);
            }
        } else {
            out.addAll(power.passive().buffs());
        }
        buffCache.put(power, out);
        return out;
    }

    /** The ability with every config change applied (name, damage, cooldown, radius, range, duration, effect). */
    public AbilitySpec spec(Power power, int slot) {
        String key = power.name() + ":" + slot;
        AbilitySpec cached = specCache.get(key);
        if (cached != null) return cached;
        AbilitySpec b = power.ability(slot);
        String path = "powers." + power.id() + ".abilities." + slot + ".";
        double dmgMul = cfg().getDouble("powers." + power.id() + ".damage-multiplier", 1.0)
                * rarityDamage(power.rarity());
        double radius = Math.max(0, cfg().getDouble(path + "radius", b.radius()));
        double range = Math.max(0, cfg().getDouble(path + "range", b.range()));
        if (power.isUltimate(slot)) {
            // ultimates.radius-multiplier / range-multiplier change every power's ultimate at once
            radius *= Math.max(0, cfg().getDouble("ultimates.radius-multiplier", 1.0));
            range *= Math.max(0, cfg().getDouble("ultimates.range-multiplier", 1.0));
        }
        AbilitySpec s = new AbilitySpec(
                cfg().getString(path + "name", b.name()),
                b.description(),
                b.type(),
                Math.max(0, cfg().getDouble(path + "cooldown", b.cooldown())),
                Math.max(0, cfg().getDouble(path + "damage", b.damage())) * dmgMul,
                radius,
                range,
                Math.max(0, cfg().getInt(path + "duration", b.duration())),
                status(cfg().getString(path + "effect"), b.status()));
        specCache.put(key, s);
        return s;
    }

    /** Rarer powers hit harder: damage.rarity-multipliers.<RARITY>. */
    public double rarityDamage(Rarity rarity) {
        double def = switch (rarity) {
            case COMMON -> 0.9;
            case RARE -> 1.0;
            case EPIC -> 1.1;
            case LEGENDARY -> 1.2;
            case MYTHIC -> 1.35;
            case VOIDBORN -> 1.5;
        };
        return Math.max(0, cfg().getDouble("damage.rarity-multipliers." + rarity.name(), def));
    }

    /** Visual-effect intensity for a power: vfx.intensity x powers.<id>.vfx-intensity. */
    public double fx(Power power) {
        double v = cfg().getDouble("vfx.intensity", 2.0) * cfg().getDouble("powers." + power.id() + ".vfx-intensity", 1.0);
        return Math.max(0.25, Math.min(10.0, v));
    }

    /** Final cooldown in seconds after all multipliers. */
    public double cooldownSeconds(Power power, int slot) {
        double cd = spec(power, slot).cooldown()
                * cfg().getDouble("cooldowns.multiplier", 1.0)
                * cfg().getDouble("powers." + power.id() + ".cooldown-multiplier", 1.0);
        if (passiveOn(power) && power.passive().special() == Passive.Special.COOLDOWN_REDUCTION) {
            cd *= 1.0 - spellweaverReduction();
        }
        return cd;
    }

    // ------------------------------------------------------------------ passive numbers (passives: in config.yml)

    /** Blood: hearts healed per kill. */
    public double healOnKillHearts() {
        return Math.max(0, cfg().getDouble("passives.heal-on-kill-hearts", 2));
    }

    /** Phoenix: seconds between rebirths. */
    public int rebirthSeconds() {
        return Math.max(0, cfg().getInt("passives.rebirth-cooldown-seconds", 300));
    }

    /** Arcane: how much shorter every cooldown is (0.15 = 15%). */
    public double spellweaverReduction() {
        return Math.max(0, Math.min(0.9, cfg().getDouble("passives.spellweaver-cooldown-reduction", 0.15)));
    }

    /**
     * What a power's passive does on this server. The text written in the code is used as long as nothing about the
     * passive was changed in config.yml; otherwise it is built from the real potion effects and numbers.
     */
    public String passiveDescription(Power power) {
        Passive pa = power.passive();
        if (!passiveOn(power)) return "Turned off on this server.";
        List<Passive.Buff> buffs = passiveBuffs(power);
        if (buffs.equals(pa.buffs()) && !specialChanged(pa.special())) return pa.description();
        List<String> parts = new ArrayList<>();
        if (!buffs.isEmpty()) {
            List<String> names = new ArrayList<>();
            for (Passive.Buff b : buffs) names.add(Passive.pretty(b));
            parts.add("Permanent " + joinAnd(names));
        }
        String special = specialText(pa.special());
        if (special != null) parts.add(special);
        return parts.isEmpty() ? "Nothing on this server." : String.join(". ", parts) + ".";
    }

    /** True if the server changed the number a special passive uses. */
    private boolean specialChanged(Passive.Special special) {
        return switch (special) {
            case HEAL_ON_KILL -> healOnKillHearts() != 2;
            case REBIRTH -> rebirthSeconds() != 300;
            case COOLDOWN_REDUCTION -> spellweaverReduction() != 0.15;
            default -> false;
        };
    }

    private String specialText(Passive.Special special) {
        return switch (special) {
            case NONE -> null;
            case NO_FALL -> "You never take fall damage";
            case HEAL_ON_KILL -> "Killing an enemy heals you for " + Text.num(healOnKillHearts()) + "❤";
            case PHOTOSYNTHESIS -> "Regeneration I while standing in sunlight";
            case POISON_IMMUNE -> "You are immune to poison";
            case COOLDOWN_REDUCTION -> "All your cooldowns are " + Math.round(spellweaverReduction() * 100) + "% shorter";
            case REBIRTH -> rebirthSeconds() == 0 ? "Survive every killing blow and rise from the ashes"
                    : "Once every " + timeText(rebirthSeconds()) + ", survive a killing blow and rise from the ashes";
        };
    }

    /** 300 -> "5 minutes", 90 -> "90 seconds". */
    private static String timeText(int seconds) {
        if (seconds % 60 == 0) {
            int m = seconds / 60;
            return m + (m == 1 ? " minute" : " minutes");
        }
        return seconds + (seconds == 1 ? " second" : " seconds");
    }

    /** [a, b, c] -> "a, b and c". */
    private static String joinAnd(List<String> items) {
        if (items.size() <= 1) return String.join("", items);
        return String.join(", ", items.subList(0, items.size() - 1)) + " and " + items.get(items.size() - 1);
    }

    // ------------------------------------------------------------------ power storage

    public Power get(Player p) {
        String id = p.getPersistentDataContainer().get(powerKey, PersistentDataType.STRING);
        return Power.fromId(id);
    }

    public boolean has(Player p) {
        return get(p) != null;
    }

    /** Sets (or clears with null) a player's power. */
    public void set(Player p, Power power) {
        Power old = get(p);
        clearPassive(p, old);
        PersistentDataContainer pdc = p.getPersistentDataContainer();
        if (power == null) pdc.remove(powerKey);
        else pdc.set(powerKey, PersistentDataType.STRING, power.name());
        cooldowns.remove(p.getUniqueId());
        history.remove(p.getUniqueId());
        if (power != null && !isRolling(p)) refreshPassive(p);
    }

    /** True if the player may use powers (mythicpowers.use). */
    public boolean canUse(Player p) { return p.hasPermission(USE_PERMISSION); }

    public boolean isRolling(Player p) { return rolling.contains(p.getUniqueId()); }

    public void setRolling(Player p, boolean value) {
        if (value) rolling.add(p.getUniqueId());
        else rolling.remove(p.getUniqueId());
    }

    // ------------------------------------------------------------------ HUD toggle

    public boolean hudEnabled(Player p) {
        Byte b = p.getPersistentDataContainer().get(hudKey, PersistentDataType.BYTE);
        if (b == null) return cfg().getBoolean("hud.enabled-by-default", true);
        return b == 1;
    }

    public void setHud(Player p, boolean on) {
        p.getPersistentDataContainer().set(hudKey, PersistentDataType.BYTE, (byte) (on ? 1 : 0));
    }

    // ------------------------------------------------------------------ kills & unlocks

    public int kills(Player p) {
        Integer k = p.getPersistentDataContainer().get(killsKey, PersistentDataType.INTEGER);
        return k == null ? 0 : k;
    }

    public void setKills(Player p, int kills) {
        p.getPersistentDataContainer().set(killsKey, PersistentDataType.INTEGER, Math.max(0, kills));
    }

    /**
     * Kills needed to use a slot. powers.<id>.unlock-kills (a list, one number per ability) wins;
     * otherwise unlock.ability-2-kills / unlock.ultimate-kills are used.
     */
    public int requiredKills(Power power, int slot) {
        if (power == null || slot <= 1) return 0;
        String path = "powers." + power.id() + ".unlock-kills";
        if (cfg().isList(path)) {
            List<Integer> list = cfg().getIntegerList(path);
            if (slot - 1 < list.size()) return Math.max(0, list.get(slot - 1));
        }
        int ab2 = Math.max(0, cfg().getInt("unlock.ability-2-kills", 5));
        int ult = Math.max(0, cfg().getInt("unlock.ultimate-kills", 20));
        if (power.isUltimate(slot)) return ult;
        if (slot == 2 || power.abilityCount() <= 3) return ab2;
        return ab2 + (ult - ab2) * (slot - 2) / (power.abilityCount() - 2);
    }

    public boolean unlocked(Player p, int slot) {
        Power power = get(p);
        return power != null && kills(p) >= requiredKills(power, slot);
    }

    /**
     * Counts a kill unless the same killer already got credit for this victim recently (anti kill-farming).
     * @return true if it counted
     */
    public boolean tryCountKill(Player killer, UUID victim) {
        int minutes = cfg().getInt("unlock.same-victim-cooldown-minutes", 5);
        String key = killer.getUniqueId() + ":" + victim;
        long now = System.currentTimeMillis();
        long window = Math.max(0, minutes) * 60_000L;
        // forget kills older than the cooldown, so the list doesn't keep growing
        lastKillPair.values().removeIf(t -> now - t >= window);
        Long last = lastKillPair.get(key);
        if (minutes > 0 && last != null && now - last < window) return false;
        if (minutes > 0) lastKillPair.put(key, now);
        setKills(killer, kills(killer) + 1);
        return true;
    }

    // ------------------------------------------------------------------ cooldowns & silence

    /** Remaining cooldown in seconds for a slot. */
    public double remaining(Player p, int slot) {
        long[] cd = cooldowns.get(p.getUniqueId());
        if (cd == null || slot < 1 || slot > cd.length) return 0;
        return Math.max(0, (cd[slot - 1] - System.currentTimeMillis()) / 1000.0);
    }

    public void resetCooldowns(Player p) {
        cooldowns.remove(p.getUniqueId());
    }

    public void silence(Player p, int ticks) {
        long until = System.currentTimeMillis() + ticks * 50L;
        silencedUntil.merge(p.getUniqueId(), until, Math::max);
    }

    public double silenceRemaining(Player p) {
        Long until = silencedUntil.get(p.getUniqueId());
        if (until == null) return 0;
        double rem = (until - System.currentTimeMillis()) / 1000.0;
        if (rem <= 0) {
            silencedUntil.remove(p.getUniqueId());
            return 0;
        }
        return rem;
    }

    // ------------------------------------------------------------------ casting

    public void cast(Player p, int slot) {
        if (!canUse(p)) {
            flash(p, Component.text("✖ You don't have permission to use powers.", NamedTextColor.RED), 30);
            return;
        }
        if (!worldEnabled(p.getWorld())) {
            flash(p, Component.text("✖ Powers are disabled in this world.", NamedTextColor.RED), 30);
            return;
        }
        Power power = get(p);
        if (power == null) {
            flash(p, Component.text("✖ You don't have a power yet! Use /power roll", NamedTextColor.RED), 40);
            return;
        }
        if (slot < 1 || slot > power.abilityCount()) return;
        if (isRolling(p) || p.isDead() || p.getGameMode() == GameMode.SPECTATOR) return;

        double sil = silenceRemaining(p);
        if (sil > 0) {
            flash(p, Component.text("⛔ Your powers are silenced! (" + Text.seconds(sil) + ")", NamedTextColor.RED), 20);
            p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.7f, 0.5f);
            return;
        }

        AbilitySpec spec = spec(power, slot);
        if (!abilityEnabled(power, slot)) {
            flash(p, Component.text("⛔ ", NamedTextColor.RED)
                    .append(Component.text(spec.name(), power.theme().text()))
                    .append(Component.text(" is turned off on this server.", NamedTextColor.GRAY)), 40);
            p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.7f, 0.5f);
            return;
        }
        if (kills(p) < requiredKills(power, slot)) {
            int need = requiredKills(power, slot);
            flash(p, Component.text("⛓ ", NamedTextColor.GRAY)
                    .append(Component.text(spec.name(), power.theme().text()))
                    .append(Component.text(" is locked: get " + need + " player kills (" + kills(p) + "/" + need + ")",
                            NamedTextColor.GRAY)), 40);
            p.playSound(p.getLocation(), Sound.BLOCK_CHEST_LOCKED, 0.7f, 1.0f);
            return;
        }
        double rem = remaining(p, slot);
        if (rem > 0) {
            flash(p, Component.text("⌛ ", NamedTextColor.GRAY)
                    .append(Component.text(spec.name(), power.theme().text()))
                    .append(Component.text(" is on cooldown: " + Text.seconds(rem), NamedTextColor.GRAY)), 20);
            p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.6f, 0.6f);
            return;
        }

        double fx = fx(power);
        boolean ok;
        try {
            ok = plugin.engine().cast(p, power, spec, slot, fx);
        } catch (Exception ex) {
            plugin.getLogger().log(Level.WARNING, "Error while casting " + spec.name(), ex);
            ok = false;
        }
        if (!ok) return;
        if (cfg().getBoolean("vfx.cast-effects", true)) {
            plugin.displays().castFx(p, power, spec, power.isUltimate(slot), fx);
        }
        cooldowns.computeIfAbsent(p.getUniqueId(), k -> new long[MAX_SLOTS])[slot - 1] =
                System.currentTimeMillis() + (long) (cooldownSeconds(power, slot) * 1000);
    }

    // ------------------------------------------------------------------ action bar flash messages

    public void flash(Player p, Component message, int ticks) {
        flashes.put(p.getUniqueId(), new Flash(message, System.currentTimeMillis() + ticks * 50L));
        p.sendActionBar(message);
    }

    public Component activeFlash(Player p) {
        Flash f = flashes.get(p.getUniqueId());
        if (f == null) return null;
        if (f.until() < System.currentTimeMillis()) {
            flashes.remove(p.getUniqueId());
            return null;
        }
        return f.message();
    }

    // ------------------------------------------------------------------ passives

    public void refreshPassive(Player p) {
        Power power = get(p);
        boolean active = power != null && !isRolling(p) && passiveOn(power) && worldEnabled(p.getWorld());
        List<Passive.Buff> buffs = active ? passiveBuffs(power) : List.of();
        // Take away passive effects the player shouldn't have (anymore): their power changed, its passive was edited
        // or turned off, or an older version gave it (like the Jump Boost Astral and Nebula had before 1.7.1).
        Set<PotionEffectType> keep = new HashSet<>();
        for (Passive.Buff b : buffs) keep.add(b.type());
        if (active && power.passive().special() == Passive.Special.PHOTOSYNTHESIS) keep.add(PotionEffectType.REGENERATION);
        clearPassiveEffects(p, keep);
        if (!active) return;
        Passive pa = power.passive();
        for (Passive.Buff b : buffs) {
            boolean nv = b.type().equals(PotionEffectType.NIGHT_VISION);
            int threshold = nv ? 240 : 60;
            int duration = nv ? 600 : 200;
            PotionEffect cur = p.getPotionEffect(b.type());
            if (cur == null || (cur.getDuration() < threshold && cur.getAmplifier() <= b.amplifier())) {
                p.addPotionEffect(new PotionEffect(b.type(), duration, b.amplifier(), true, false, false));
            }
        }
        switch (pa.special()) {
            case PHOTOSYNTHESIS -> {
                long time = p.getWorld().getTime();
                boolean day = time < 12300 || time > 23850;
                if (day && !p.getWorld().hasStorm() && p.getLocation().getBlock().getLightFromSky() >= 14) {
                    PotionEffect cur = p.getPotionEffect(PotionEffectType.REGENERATION);
                    if (cur == null) {
                        p.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 120, 0, true, false, false));
                    }
                }
            }
            case POISON_IMMUNE -> {
                if (p.hasPotionEffect(PotionEffectType.POISON)) p.removePotionEffect(PotionEffectType.POISON);
            }
            default -> { }
        }
    }

    /** Removes every potion effect a passive gave (used when the power changes or powers are off in a world). */
    public void clearPassive(Player p, Power old) {
        clearPassiveEffects(p, Set.of());
    }

    /**
     * Removes potion effects that came from a passive, except the ones in keep. Passive effects are hidden (ambient,
     * no particles, no icon), so potions, beacons and ability effects are never touched.
     */
    private void clearPassiveEffects(Player p, Set<PotionEffectType> keep) {
        for (PotionEffect e : p.getActivePotionEffects()) {
            if (!e.isAmbient() || e.hasParticles() || e.hasIcon()) continue;
            if (keep.contains(e.getType()) || !Passive.isPassiveEffect(e.getType())) continue;
            p.removePotionEffect(e.getType());
        }
    }

    public boolean rebirthReady(Player p) {
        Long at = rebirthReadyAt.get(p.getUniqueId());
        return at == null || at <= System.currentTimeMillis();
    }

    public void useRebirth(Player p, int seconds) {
        long now = System.currentTimeMillis();
        // cooldowns that are already over are forgotten (kept after logout, so relogging doesn't reset one)
        rebirthReadyAt.values().removeIf(t -> t <= now);
        rebirthReadyAt.put(p.getUniqueId(), now + seconds * 1000L);
    }

    // ------------------------------------------------------------------ Chrono timeline

    public void recordHistory(Player p, Power power) {
        if (!power.hasArchetype(Archetype.REWIND)) return;
        Deque<Snapshot> d = history.computeIfAbsent(p.getUniqueId(), k -> new ArrayDeque<>());
        long now = System.currentTimeMillis();
        d.addLast(new Snapshot(p.getLocation(), p.getHealth(), now));
        while (!d.isEmpty() && now - d.peekFirst().time() > 6000) d.pollFirst();
    }

    /** Snapshots from ~ms ago up to now (oldest first). Empty if there is no usable history. */
    public List<Snapshot> history(Player p, long ms) {
        Deque<Snapshot> d = history.get(p.getUniqueId());
        if (d == null || d.isEmpty()) return List.of();
        long target = System.currentTimeMillis() - ms;
        List<Snapshot> out = new ArrayList<>();
        Snapshot start = null;
        for (Snapshot s : d) {
            if (s.time() <= target) start = s;
        }
        if (start == null) {
            start = d.peekFirst();
            if (System.currentTimeMillis() - start.time() < 700) return List.of();
        }
        boolean collecting = false;
        for (Snapshot s : d) {
            if (s == start) collecting = true;
            if (collecting) out.add(s);
        }
        return out;
    }

    // ------------------------------------------------------------------ rolling

    /** Chance weight of rolling a power (0 = can't be rolled). */
    public double weight(Power power) {
        if (!cfg().getBoolean("powers." + power.id() + ".enabled", true)) return 0;
        double w = cfg().getDouble("powers." + power.id() + ".roll-weight", -1);
        if (w < 0) w = cfg().getDouble("rarity-weights." + power.rarity().name(), power.rarity().defaultWeight());
        return Math.max(0, w);
    }

    public Power randomPower(Power exclude) {
        List<Power> pool = new ArrayList<>();
        for (Power p : Power.values()) if (weight(p) > 0) pool.add(p);
        if (pool.isEmpty()) pool.addAll(List.of(Power.values()));
        if (exclude != null && pool.size() > 1) pool.remove(exclude);
        double[] weights = new double[pool.size()];
        double total = 0;
        for (int i = 0; i < pool.size(); i++) {
            weights[i] = weight(pool.get(i));
            total += weights[i];
        }
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        if (total <= 0) return pool.get(rnd.nextInt(pool.size()));
        double roll = rnd.nextDouble(total);
        for (int i = 0; i < pool.size(); i++) {
            roll -= weights[i];
            if (roll < 0) return pool.get(i);
        }
        return pool.get(pool.size() - 1);
    }

    public void cleanup(Player p) {
        UUID id = p.getUniqueId();
        rolling.remove(id);
        flashes.remove(id);
        history.remove(id);
        silencedUntil.remove(id);
    }
}
