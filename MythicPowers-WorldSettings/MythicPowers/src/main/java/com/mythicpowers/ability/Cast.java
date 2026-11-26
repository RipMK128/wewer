package com.mythicpowers.ability;

import com.mythicpowers.MythicPowers;
import com.mythicpowers.power.AbilitySpec;
import com.mythicpowers.power.Power;
import com.mythicpowers.power.Theme;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

import java.util.List;

/**
 * Everything an ability needs while it is running.
 * spec already contains the config overrides; fx is the visual-effect intensity (1 = normal, 2 = double).
 */
public record Cast(MythicPowers plugin, Player player, Power power, AbilitySpec spec, int slot, double fx) {

    public Theme theme() { return power.theme(); }

    public boolean ultimate() { return power.isUltimate(slot); }

    /** Scales an effect count by the intensity (always at least 1). */
    public int n(int base) {
        return Math.max(1, (int) Math.round(base * fx));
    }

    public boolean hit(LivingEntity target, double damage) {
        return plugin.combat().hit(this, target, damage, true);
    }

    public boolean hit(LivingEntity target, double damage, boolean applyStatus) {
        return plugin.combat().hit(this, target, damage, applyStatus);
    }

    public List<LivingEntity> enemies(Location center, double radius) {
        return plugin.combat().enemies(player, center, radius);
    }

    public void sound(Location at, Sound sound, float volume, float pitch) {
        if (at.getWorld() == null) return;
        at.getWorld().playSound(at, sound, SoundCategory.PLAYERS, volume, pitch);
    }

    /** Shows an error and returns false so no cooldown is used. */
    public boolean fail(String message) {
        plugin.powers().flash(player, Component.text("✖ " + message, NamedTextColor.RED), 30);
        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.7f, 0.5f);
        return false;
    }
}
