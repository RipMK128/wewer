package com.mythicpowers.gui;

import com.mythicpowers.MythicPowers;
import com.mythicpowers.power.Power;
import com.mythicpowers.util.Text;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Starts and tracks the in-world power spins. */
public final class RollManager {

    private final MythicPowers plugin;
    private final Map<UUID, RollSession> sessions = new HashMap<>();

    public RollManager(MythicPowers plugin) {
        this.plugin = plugin;
    }

    public boolean isRolling(Player p) {
        return sessions.containsKey(p.getUniqueId());
    }

    /** Starts a normal spin that lands on a random power. */
    public boolean start(Player p) {
        return start(p, null);
    }

    /**
     * Starts the spin. The result is decided (and saved) up front so quitting mid-spin can't be abused.
     * @param forced the power the wheel lands on (/power reroll set), or null for a random one
     * @return false if the spin could not start (already rolling, or powers are off in this world)
     */
    public boolean start(Player p, Power forced) {
        if (sessions.containsKey(p.getUniqueId())) return false;
        if (!plugin.powers().worldEnabled(p.getWorld())) {
            p.sendMessage(Text.msg("Powers are disabled in this world, so you can't roll here.", NamedTextColor.RED));
            return false;
        }
        if (p.getOpenInventory().getTopInventory().getHolder() instanceof PowersGui.Holder) p.closeInventory();
        Power current = plugin.powers().get(p);
        Power result = forced != null ? forced : plugin.powers().randomPower(current);
        plugin.powers().setRolling(p, true);
        plugin.powers().set(p, result);
        RollSession session = new RollSession(plugin, this, p, result);
        sessions.put(p.getUniqueId(), session);
        session.begin();
        return true;
    }

    /**
     * Spins a player who has no power yet (roll.on-first-join), after a delay, but only once they
     * are standing in a world where powers are enabled. Called on join and when changing worlds.
     */
    public void autoRollIfNeeded(Player p, long delayTicks) {
        if (!plugin.getConfig().getBoolean("roll.on-first-join", true)) return;
        if (plugin.powers().has(p) || isRolling(p) || !plugin.powers().canUse(p)) return;
        if (!plugin.powers().worldEnabled(p.getWorld())) return;
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!p.isOnline() || plugin.powers().has(p) || isRolling(p)) return;
            if (!plugin.powers().worldEnabled(p.getWorld())) return;
            start(p);
        }, Math.max(1, delayTicks));
    }

    void finished(Player p) {
        sessions.remove(p.getUniqueId());
    }

    public void onQuit(Player p) {
        RollSession s = sessions.remove(p.getUniqueId());
        if (s != null) {
            s.stop();
            s.cleanup();
        }
        plugin.powers().setRolling(p, false);
    }

    public void shutdown() {
        for (RollSession s : new ArrayList<>(sessions.values())) {
            s.stop();
            s.cleanup();
            plugin.powers().setRolling(s.player(), false);
        }
        sessions.clear();
    }
}
