package com.mythicpowers.listener;

import com.mythicpowers.MythicPowers;
import com.mythicpowers.combat.Combat;
import com.mythicpowers.fx.Fx;
import com.mythicpowers.power.AbilitySpec;
import com.mythicpowers.power.Passive;
import com.mythicpowers.power.Power;
import com.mythicpowers.power.PowerManager;
import com.mythicpowers.power.Theme;
import com.mythicpowers.util.Keys;
import com.mythicpowers.util.Text;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class PlayerListener implements Listener {

    /** Taps of the swap-offhand key that are still waiting to see if more taps follow. */
    private static final class Taps {
        final boolean sneak;
        int count;
        BukkitTask task;

        Taps(boolean sneak) {
            this.sneak = sneak;
        }
    }

    private final MythicPowers plugin;
    private final Map<UUID, Taps> taps = new HashMap<>();

    public PlayerListener(MythicPowers plugin) {
        this.plugin = plugin;
    }

    /** Powers are turned on in the world this player is standing in (/power settings). */
    private boolean on(Player p) {
        return plugin.powers().worldEnabled(p.getWorld());
    }

    // ------------------------------------------------------------------ join / quit

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (p.isOnline()) plugin.powers().applyWorld(p);
        }, 5L);
        // only spins in a world where powers are enabled; otherwise it waits until they go to one
        plugin.rolls().autoRollIfNeeded(p, plugin.getConfig().getLong("roll.delay-ticks", 40));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        Taps pending = taps.remove(e.getPlayer().getUniqueId());
        if (pending != null && pending.task != null) pending.task.cancel();
        plugin.aura().remove(e.getPlayer());
        plugin.combat().forget(e.getPlayer().getUniqueId());
        plugin.rerollCard().forget(e.getPlayer().getUniqueId());
        plugin.rolls().onQuit(e.getPlayer());
        plugin.powers().cleanup(e.getPlayer());
    }

    // ------------------------------------------------------------------ changing worlds (Multiverse, portals, /mv tp...)

    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent e) {
        Player p = e.getPlayer();
        boolean wasOn = plugin.powers().worldEnabled(e.getFrom());
        boolean nowOn = on(p);
        Taps pending = taps.remove(p.getUniqueId());
        if (pending != null && pending.task != null) pending.task.cancel();

        plugin.powers().applyWorld(p);
        if (nowOn) {
            if (!wasOn && plugin.powers().has(p)) {
                p.sendActionBar(Component.text("✦ Your powers are active again", NamedTextColor.GREEN));
            }
            plugin.rolls().autoRollIfNeeded(p, 20L);
        } else if (wasOn && plugin.powers().has(p)) {
            p.sendActionBar(Component.text("✖ Powers are disabled in this world", NamedTextColor.GRAY));
        }
    }

    // ------------------------------------------------------------------ controls
    //  Every power:  F -> 1   Shift+F -> 2   Shift+F F -> ultimate (3)
    //  Voidborn (5): F -> 1   Shift+F -> 2   Shift+F F F -> 3   Shift+F F -> 4   F F -> ultimate (5)

    @EventHandler(ignoreCancelled = true)
    public void onSwap(PlayerSwapHandItemsEvent e) {
        if (!plugin.getConfig().getBoolean("controls.swap-hands", true)) return;
        Player p = e.getPlayer();
        // in a disabled world (or without mythicpowers.use) F just swaps hands like normal
        if (!on(p) || !plugin.powers().canUse(p)) return;
        Power power = plugin.powers().get(p);
        if (power == null) return;
        e.setCancelled(true);

        UUID id = p.getUniqueId();
        boolean sneak = p.isSneaking();
        Taps state = taps.get(id);
        if (state != null && state.sneak != sneak) {
            // switched sneak mid-combo: fire what was tapped so far, start fresh
            if (state.task != null) state.task.cancel();
            taps.remove(id);
            fire(p, power, state.sneak, state.count);
            state = null;
        }
        if (state == null) {
            state = new Taps(sneak);
            taps.put(id, state);
        }
        state.count++;
        if (state.task != null) state.task.cancel();

        if (state.count >= Math.max(1, power.maxTaps(sneak))) {
            taps.remove(id);
            fire(p, power, sneak, state.count);
            return;
        }
        int window = Math.max(2, plugin.getConfig().getInt("controls.double-tap-ticks", 6));
        final Taps waiting = state;
        state.task = Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (taps.get(id) == waiting) taps.remove(id);
            if (p.isOnline()) fire(p, power, waiting.sneak, waiting.count);
        }, window);
    }

    private void fire(Player p, Power power, boolean sneak, int count) {
        int slot = power.slotFor(sneak, count);
        if (slot > 0) plugin.powers().cast(p, slot);
    }

    // ------------------------------------------------------------------ while rolling

    /** Keep the player in front of the spin wheel (they can still look around and jump). */
    @EventHandler(ignoreCancelled = true)
    public void onMove(PlayerMoveEvent e) {
        if (!plugin.powers().isRolling(e.getPlayer())) return;
        Location from = e.getFrom();
        Location to = e.getTo();
        if (from.getX() == to.getX() && from.getZ() == to.getZ()) return;
        Location fixed = to.clone();
        fixed.setX(from.getX());
        fixed.setZ(from.getZ());
        e.setTo(fixed);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onRollingDamage(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p) || !plugin.powers().isRolling(p)) return;
        if (e.getCause() == EntityDamageEvent.DamageCause.VOID || e.getCause() == EntityDamageEvent.DamageCause.KILL) return;
        e.setCancelled(true);
    }

    // ------------------------------------------------------------------ kills & unlocks

    @EventHandler
    public void onKill(EntityDeathEvent e) {
        LivingEntity dead = e.getEntity();
        Player killer = dead.getKiller();
        if (killer == null || killer.equals(dead)) return;
        // kills in a disabled world don't heal, show effects or count toward unlocks
        if (!on(killer)) return;
        Power power = plugin.powers().get(killer);
        boolean passives = plugin.powers().passiveOn(power);

        // Blood passive: heal on kill
        if (passives && power != null && power.passive().special() == Passive.Special.HEAL_ON_KILL) {
            Combat.heal(killer, plugin.powers().healOnKillHearts() * 2);
            Theme t = power.theme();
            Fx.column(killer.getLocation(), 2.2, 0.6, 0, t.primary(), t.accent(), 1.1f);
            Fx.line(dead.getLocation().add(0, 1, 0), killer.getLocation().add(0, 1, 0), 0.4, t.primary(), 1.0f);
            killer.playSound(killer.getLocation(), Sound.ENTITY_WARDEN_HEARTBEAT, 1f, 1.4f);
        }

        boolean isPlayer = dead instanceof Player;
        if (isPlayer && power != null && plugin.getConfig().getBoolean("vfx.kill-effects", true)) {
            plugin.displays().killFx(dead.getLocation(), power);
        }
        if (!isPlayer && !plugin.getConfig().getBoolean("unlock.count-mob-kills", false)) return;
        countKill(killer, dead.getUniqueId(), power);
    }

    private void countKill(Player killer, UUID victim, Power power) {
        PowerManager pm = plugin.powers();
        int before = pm.kills(killer);
        int maxNeed = 0;
        if (power != null) {
            for (int s = 1; s <= power.abilityCount(); s++) maxNeed = Math.max(maxNeed, pm.requiredKills(power, s));
        }
        if (!pm.tryCountKill(killer, victim)) {
            if (power != null && before < maxNeed) {
                pm.flash(killer, Component.text("⚔ Kill not counted: you killed this player too recently", NamedTextColor.GRAY), 50);
            }
            return;
        }
        int after = before + 1;
        if (power == null) return;

        // celebrate the highest slot this kill unlocked
        int unlockedSlot = 0;
        for (int s = 2; s <= power.abilityCount(); s++) {
            int need = pm.requiredKills(power, s);
            if (before < need && after >= need) unlockedSlot = s;
        }
        if (unlockedSlot != 0) {
            celebrateUnlock(killer, power, unlockedSlot);
            return;
        }

        // otherwise show progress toward the next locked ability
        for (int s = 2; s <= power.abilityCount(); s++) {
            int need = pm.requiredKills(power, s);
            if (after < need) {
                AbilitySpec a = pm.spec(power, s);
                pm.flash(killer, Component.text("⚔ Kill! ", NamedTextColor.RED).decoration(TextDecoration.BOLD, true)
                        .append(Component.text(after + "/" + need + " to unlock ", NamedTextColor.GRAY))
                        .append(Component.text(a.name(), power.theme().text())), 60);
                return;
            }
        }
    }

    private void celebrateUnlock(Player p, Power power, int slot) {
        Theme t = power.theme();
        AbilitySpec a = plugin.powers().spec(power, slot);
        boolean ult = power.isUltimate(slot);
        Component key = Keys.howTo(power, slot, NamedTextColor.YELLOW);

        p.showTitle(Title.title(
                Component.text(ult ? "✦ ULTIMATE UNLOCKED ✦" : "✦ ABILITY UNLOCKED ✦", t.text()).decoration(TextDecoration.BOLD, true),
                Component.text(a.name() + "  ", NamedTextColor.WHITE).append(Keys.slot(power, slot, NamedTextColor.YELLOW)),
                Title.Times.times(Duration.ofMillis(200), Duration.ofMillis(3000), Duration.ofMillis(800))));
        p.sendMessage(Text.msg(Component.text("You unlocked ", NamedTextColor.GRAY)
                .append(Component.text(a.name(), t.text()).decoration(TextDecoration.BOLD, true))
                .append(Component.text("! ", NamedTextColor.GRAY))
                .append(key)
                .append(Component.text(" to use it.", NamedTextColor.GRAY))));

        Location loc = p.getLocation();
        p.getWorld().playSound(loc, Sound.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.PLAYERS, 1f, 1.1f);
        p.getWorld().playSound(loc, t.cast(), SoundCategory.PLAYERS, 1.2f, 1f);
        plugin.displays().shockwave(loc.clone().add(0, 1, 0), t, 0.4, 4.0, 22, 9, 0.3f);
        plugin.displays().pillar(loc, t.accent(), 230, 0.6f, 14f, 3, 24);
        plugin.displays().flash(loc.clone().add(0, 1, 0), t.accent(), 2.5f, 7);
        plugin.displays().runeCircle(loc.clone().add(0, 0.3, 0), t, 1.8, 6, 50, 1.6f, 0);
        Fx.column(loc, 3.5, 0.9, 0, t.primary(), t.accent(), 1.3f);
        Fx.expandingRing(plugin, loc.clone().add(0, 0.1, 0), 4.0, 10, t.primary(), t.secondary());
    }

    // ------------------------------------------------------------------ passives

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFall(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        if (e.getCause() != EntityDamageEvent.DamageCause.FALL) return;
        if (!on(p)) return;
        Power power = plugin.powers().get(p);
        if (plugin.powers().passiveOn(power) && power.passive().special() == Passive.Special.NO_FALL) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onLethal(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        if (!on(p)) return;
        Power power = plugin.powers().get(p);
        if (!plugin.powers().passiveOn(power) || power.passive().special() != Passive.Special.REBIRTH) return;
        // the final damage is what is left after absorption hearts soaked up their part, so only health counts here
        if (e.getFinalDamage() < p.getHealth()) return;
        if (e.getCause() == EntityDamageEvent.DamageCause.VOID || e.getCause() == EntityDamageEvent.DamageCause.KILL) return;
        PlayerInventory inv = p.getInventory();
        if (inv.getItemInMainHand().getType() == Material.TOTEM_OF_UNDYING
                || inv.getItemInOffHand().getType() == Material.TOTEM_OF_UNDYING) return;
        if (!plugin.powers().rebirthReady(p)) return;

        e.setCancelled(true);
        plugin.powers().useRebirth(p, plugin.powers().rebirthSeconds());
        p.setHealth(Math.min(Combat.maxHealth(p), 10.0));
        p.setFireTicks(0);
        p.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 100, 1, false, false, true));
        p.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, 200, 0, false, false, true));
        p.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 40, 3, false, false, true));

        Theme t = power.theme();
        Location loc = p.getLocation();
        p.getWorld().playSound(loc, Sound.ITEM_TOTEM_USE, SoundCategory.PLAYERS, 1.2f, 0.8f);
        p.getWorld().playSound(loc, Sound.ENTITY_ENDER_DRAGON_FLAP, SoundCategory.PLAYERS, 1.5f, 0.7f);
        plugin.displays().shockwave(loc.clone().add(0, 1, 0), t, 0.4, 5, 28, 10, 0.35f);
        plugin.displays().pillar(loc, t.primary(), 140, 2.0f, 18f, 3, 26);
        plugin.displays().burst(loc.clone().add(0, 1, 0), t, 20, 2.5, 12);
        plugin.displays().runeCircle(loc.clone().add(0, 0.3, 0), t, 2.0, 6, 40, 1.8f, 0);
        Fx.column(loc, 4, 1.0, 0, t.primary(), t.secondary(), 1.6f);
        Fx.sphere(loc.clone().add(0, 1, 0), 2.0, 90, t.accent(), 1.5f);
        p.showTitle(Title.title(
                Component.text("❂ REBIRTH ❂", t.text()).decoration(TextDecoration.BOLD, true),
                Component.text("You rose from the ashes", NamedTextColor.GOLD),
                Title.Times.times(Duration.ofMillis(100), Duration.ofMillis(1500), Duration.ofMillis(500))));
    }

    @EventHandler(ignoreCancelled = true)
    public void onPotion(EntityPotionEffectEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        if (e.getNewEffect() == null || !PotionEffectType.POISON.equals(e.getModifiedType())) return;
        if (!on(p)) return;
        Power power = plugin.powers().get(p);
        if (plugin.powers().passiveOn(power) && power.passive().special() == Passive.Special.POISON_IMMUNE) e.setCancelled(true);
    }
}
