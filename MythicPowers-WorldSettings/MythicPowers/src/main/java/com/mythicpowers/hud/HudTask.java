package com.mythicpowers.hud;

import com.mythicpowers.MythicPowers;
import com.mythicpowers.fx.Aura;
import com.mythicpowers.fx.Fx;
import com.mythicpowers.gui.PowersGui;
import com.mythicpowers.power.AbilitySpec;
import com.mythicpowers.power.Heads;
import com.mythicpowers.power.Power;
import com.mythicpowers.power.PowerManager;
import com.mythicpowers.power.Theme;
import com.mythicpowers.util.Keys;
import com.mythicpowers.util.Text;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;

/** Runs every 2 ticks: action-bar HUD, passives, aura orbs, ambient motes, Chrono timeline, live menu refresh. */
public final class HudTask extends BukkitRunnable {

    private final MythicPowers plugin;
    private long tick = 0;

    public HudTask(MythicPowers plugin) {
        this.plugin = plugin;
    }

    @Override
    public void run() {
        tick++;
        PowerManager pm = plugin.powers();
        boolean ambient = plugin.getConfig().getBoolean("vfx.ambient-particles", true);
        for (Player p : Bukkit.getOnlinePlayers()) {
            Power power = pm.get(p);
            if (power == null || pm.isRolling(p)) {
                plugin.aura().remove(p);
                continue;
            }
            // powers are off in this world (/power settings): no orbs, no HUD, no passives, no effects
            if (!pm.worldEnabled(p.getWorld())) {
                plugin.aura().remove(p);
                continue;
            }
            plugin.aura().tick(p, power, tick);

            if (tick % 2 == 0) {
                Component flash = pm.activeFlash(p);
                if (flash != null) p.sendActionBar(flash);
                else if (pm.hudEnabled(p)) p.sendActionBar(bar(p, power));
                pm.recordHistory(p, power);
            }
            if (tick % 20 == 0) pm.refreshPassive(p);
            if (ambient && tick % 3 == 0) ambient(p, power);
            if (tick % 5 == 0) {
                InventoryHolder h = p.getOpenInventory().getTopInventory().getHolder();
                if (h instanceof PowersGui.Holder gh && gh.view() == PowersGui.View.MAIN) plugin.gui().refresh(p, gh);
            }
        }
    }

    private Component bar(Player p, Power power) {
        if (!"full".equalsIgnoreCase(plugin.getConfig().getString("hud.style", "compact"))) {
            return compactBar(p, power);
        }
        PowerManager pm = plugin.powers();
        Theme t = power.theme();
        TextComponent.Builder b = Component.text();
        b.append(Heads.icon(power)).append(Component.text(" "));
        b.append(Component.text(power.displayName().toUpperCase(), t.text()).decoration(TextDecoration.BOLD, true));
        double sil = pm.silenceRemaining(p);
        if (sil > 0) {
            b.append(Component.text("   ⛔ SILENCED " + Text.seconds(sil), NamedTextColor.RED).decoration(TextDecoration.BOLD, true));
            return b.build();
        }
        int kills = pm.kills(p);
        for (int slot = 1; slot <= power.abilityCount(); slot++) {
            AbilitySpec a = pm.spec(power, slot);
            b.append(Component.text("  ┃  ", NamedTextColor.DARK_GRAY));
            b.append(Keys.slot(power, slot, NamedTextColor.YELLOW)).append(Component.text(" "));
            if (!pm.abilityEnabled(power, slot)) {
                b.append(Component.text("✖ " + a.name() + " (off)", NamedTextColor.DARK_GRAY));
                continue;
            }
            if (kills < pm.requiredKills(power, slot)) {
                b.append(Component.text("⛓ " + a.name() + " " + kills + "/" + pm.requiredKills(power, slot) + " kills", NamedTextColor.DARK_GRAY));
                continue;
            }
            double rem = pm.remaining(p, slot);
            if (rem <= 0) {
                b.append(Component.text(a.name(), t.text()).decoration(TextDecoration.BOLD, power.isUltimate(slot)));
                b.append(Component.text(" ✔", NamedTextColor.GREEN));
            } else {
                b.append(Component.text(a.name() + " ", NamedTextColor.DARK_GRAY));
                b.append(Component.text(Text.seconds(rem), NamedTextColor.RED));
            }
        }
        return b.build();
    }

    /** Small HUD: [orb] F✔  ⇧F 4.2s  ⇧F² ⛓3/20 */
    private Component compactBar(Player p, Power power) {
        PowerManager pm = plugin.powers();
        Theme t = power.theme();
        TextComponent.Builder b = Component.text();
        b.append(Heads.icon(power));
        double sil = pm.silenceRemaining(p);
        if (sil > 0) {
            b.append(Component.text(" ⛔ " + Text.seconds(sil), NamedTextColor.RED));
            return b.build();
        }
        int kills = pm.kills(p);
        for (int slot = 1; slot <= power.abilityCount(); slot++) {
            b.append(Component.text(slot == 1 ? " " : "  "));
            if (!pm.abilityEnabled(power, slot)) {
                b.append(Keys.shortSlot(power, slot, NamedTextColor.DARK_GRAY));
                b.append(Component.text("✖", NamedTextColor.DARK_RED));
                continue;
            }
            int need = pm.requiredKills(power, slot);
            if (kills < need) {
                b.append(Keys.shortSlot(power, slot, NamedTextColor.DARK_GRAY));
                b.append(Component.text("⛓" + kills + "/" + need, NamedTextColor.DARK_GRAY));
                continue;
            }
            double rem = pm.remaining(p, slot);
            if (rem <= 0) {
                b.append(Keys.shortSlot(power, slot, t.text()).decoration(TextDecoration.BOLD, true));
                b.append(Component.text("✔", NamedTextColor.GREEN));
            } else {
                b.append(Keys.shortSlot(power, slot, NamedTextColor.GRAY));
                b.append(Component.text(Text.seconds(rem), NamedTextColor.RED));
            }
        }
        return b.build();
    }

    private void ambient(Player p, Power power) {
        if (p.getGameMode() == GameMode.SPECTATOR || p.hasPotionEffect(PotionEffectType.INVISIBILITY) || Aura.vanished(p)) return;
        Theme t = power.theme();
        double a = tick * 0.25;
        Location base = p.getLocation();
        double y = 0.9 + Math.sin(tick * 0.08) * 0.35;
        Fx.dust(base.clone().add(Math.cos(a) * 0.75, y, Math.sin(a) * 0.75), t.primary(), 0.8f);
        Fx.dust(base.clone().add(Math.cos(a + Math.PI) * 0.75, 1.8 - y, Math.sin(a + Math.PI) * 0.75), t.secondary(), 0.7f);
        if (plugin.powers().fx(power) >= 1.8) {
            // at the default intensity (2.0) and up, every power trails a faint ring of its colour at their feet
            Fx.ring(base.clone().add(0, 0.1, 0), Fx.up(), 0.9, 10, -a, t.accent(), 0.6f);
        }
        if (tick % 2 == 0 && plugin.getConfig().getBoolean("vfx.ambient-sparks", true)) {
            // a spark of the power's colour drifts up around the player
            java.util.concurrent.ThreadLocalRandom r = java.util.concurrent.ThreadLocalRandom.current();
            Location from = base.clone().add(r.nextDouble(-0.6, 0.6), r.nextDouble(0.1, 1.6), r.nextDouble(-0.6, 0.6));
            plugin.displays().spark(from, from.clone().add(0, 0.9, 0), r.nextBoolean() ? t.primary() : t.accent(), 210, 0.12f, 12);
        }
        if (power == Power.STRIKEDOWN && tick % 12 == 0) {
            // StrikeDown crackles with little bolts of lightning all the time
            java.util.concurrent.ThreadLocalRandom r = java.util.concurrent.ThreadLocalRandom.current();
            Location from = base.clone().add(r.nextDouble(-1.4, 1.4), 2.6, r.nextDouble(-1.4, 1.4));
            Location to = base.clone().add(r.nextDouble(-0.7, 0.7), 0.3, r.nextDouble(-0.7, 0.7));
            Fx.bolt(from, to, r.nextBoolean() ? t.accent() : t.primary(), 0.7f, 0.25);
        }
    }
}
