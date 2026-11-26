package com.mythicpowers;

import com.mythicpowers.ability.AbilityEngine;
import com.mythicpowers.combat.Combat;
import com.mythicpowers.command.PowerCommand;
import com.mythicpowers.fx.Aura;
import com.mythicpowers.fx.Displays;
import com.mythicpowers.fx.Fx;
import com.mythicpowers.gui.AdminGui;
import com.mythicpowers.gui.ConfigGui;
import com.mythicpowers.gui.GuiListener;
import com.mythicpowers.gui.PowersGui;
import com.mythicpowers.gui.RollManager;
import com.mythicpowers.hud.HudTask;
import com.mythicpowers.item.RerollCard;
import com.mythicpowers.listener.PlayerListener;
import com.mythicpowers.power.AbilitySpec;
import com.mythicpowers.power.Passive;
import com.mythicpowers.power.Power;
import com.mythicpowers.util.Text;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import com.mythicpowers.power.PowerManager;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

public final class MythicPowers extends JavaPlugin {

    private Displays displays;
    private Combat combat;
    private PowerManager powers;
    private AbilityEngine engine;
    private RollManager rolls;
    private PowersGui gui;
    private HudTask hud;
    private Aura aura;
    private RerollCard rerollCard;
    private ConfigGui configGui;
    private AdminGui adminGui;
    /**
     * True while config.yml has a mistake that YAML can't read. The plugin then keeps the settings it has
     * (the defaults, if it happened at startup) and never saves over the file, so a typo can't wipe it.
     */
    private boolean configBroken;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        configBroken = !configReadable();
        if (configBroken) {
            getLogger().severe("MythicPowers runs on its DEFAULT settings until config.yml is fixed. Your file was not changed.");
        }
        applyDefaults();

        displays = new Displays(this);
        Fx.init(displays);
        aura = new Aura(this);
        combat = new Combat(this);
        powers = new PowerManager(this);
        engine = new AbilityEngine(this);
        rolls = new RollManager(this);
        gui = new PowersGui(this);
        rerollCard = new RerollCard(this);
        configGui = new ConfigGui(this);
        adminGui = new AdminGui(this);

        PluginManager pm = getServer().getPluginManager();
        pm.registerEvents(combat, this);
        pm.registerEvents(rerollCard, this);
        pm.registerEvents(configGui, this);
        pm.registerEvents(adminGui, this);
        rerollCard.registerRecipe();
        pm.registerEvents(new PlayerListener(this), this);
        pm.registerEvents(new GuiListener(this), this);

        PowerCommand cmd = new PowerCommand(this);
        PluginCommand pc = getCommand("power");
        if (pc != null) {
            pc.setExecutor(cmd);
            pc.setTabCompleter(cmd);
        }

        hud = new HudTask(this);
        hud.runTaskTimer(this, 20L, 2L);

        for (Player p : Bukkit.getOnlinePlayers()) powers.applyWorld(p);
        if (pm.getPlugin("Multiverse-Core") != null) {
            getLogger().info("Multiverse-Core found: use /power settings to turn powers on or off per world.");
        }
        getLogger().info("MythicPowers enabled with " + Power.values().length + " powers.");
    }

    @Override
    public void onDisable() {
        if (hud != null) {
            try {
                hud.cancel();
            } catch (IllegalStateException ignored) {
            }
        }
        if (rolls != null) rolls.shutdown();
        if (rerollCard != null) rerollCard.unregisterRecipe();
        if (aura != null) aura.removeAll();
        if (displays != null) displays.cleanup();
    }

    public Aura aura() { return aura; }

    /**
     * Reloads config.yml from disk and re-applies everything.
     * @return false if config.yml has a mistake: then the settings already loaded are kept and the file is not touched
     */
    public boolean reloadAll() {
        boolean readable = configReadable();
        configBroken = !readable;
        if (readable) reloadConfig();
        applyDefaults(); // saves only if the file could be read
        if (powers != null) {
            // disabled-worlds may have been edited by hand
            for (Player p : Bukkit.getOnlinePlayers()) powers.applyWorld(p);
        }
        if (rerollCard != null) rerollCard.registerRecipe();
        return readable;
    }

    /** True while config.yml can't be read: changes work, but are not saved. */
    public boolean configBroken() { return configBroken; }

    /** Tells an admin that a change works for now but could not be saved, because config.yml has a mistake. */
    public void warnIfUnsaved(CommandSender to) {
        if (!configBroken) return;
        to.sendMessage(Text.msg("This works for now but was NOT saved: config.yml has a mistake (see the console). "
                + "Fix the file, then run /power reload.", NamedTextColor.YELLOW));
    }

    /** Never writes over a config.yml that only failed to load because of a mistake in it. */
    @Override
    public void saveConfig() {
        if (configBroken) return;
        super.saveConfig();
    }

    /** False (with the reason in the console) if config.yml has a mistake that YAML can't read. */
    private boolean configReadable() {
        File file = new File(getDataFolder(), "config.yml");
        if (!file.isFile()) return true;
        try {
            new YamlConfiguration().load(file);
            return true;
        } catch (IOException | InvalidConfigurationException ex) {
            getLogger().severe("config.yml has a mistake and can't be read, so it was not loaded or changed: " + ex.getMessage());
            getLogger().severe("Fix it (often a missing space after ':' or a wrong indent), then run /power reload.");
            return false;
        }
    }

    public RerollCard rerollCard() { return rerollCard; }
    public ConfigGui configGui() { return configGui; }
    public AdminGui adminGui() { return adminGui; }

    /**
     * Writes a settings section for every power (and every ability) into config.yml,
     * plus any new options, without touching values the owner already changed.
     */
    public void applyDefaults() {
        FileConfiguration cfg = getConfig();
        // 1.2.0 rebuilt Eclipse as a 5-ability VOIDBORN power. The 3-ability Eclipse settings in an older
        // config.yml would override the new abilities, so they are replaced once (they have no ability 4).
        if (!cfg.contains("powers.eclipse.abilities.4", true)) cfg.set("powers.eclipse", null);
        // 1.3.0 made the VOIDBORN powers' effects much stronger and 1.4.0 raised StrikeDown's again. A config.yml
        // from before still holds the old effect strengths; they are raised once, only if the owner never changed them.
        int version = cfg.getInt("config-version", 1);
        if (version < 2) {
            replaceOldDefault(cfg, "powers.void.vfx-intensity", 2.0, 3.0);
            replaceOldDefault(cfg, "powers.eclipse.vfx-intensity", 2.25, 3.0);
            replaceOldDefault(cfg, "powers.strikedown.vfx-intensity", 2.5, 6.0);
        }
        if (version < 3) {
            replaceOldDefault(cfg, "powers.strikedown.vfx-intensity", 4.5, 6.0);
            cfg.set("config-version", 3);
        }
        // 1.6.0 gave every power of a rarity its own ability types. The abilities that changed have new names and
        // numbers, so their old settings are cleared once and come back below with the new defaults.
        if (version < 4) {
            for (String changed : CHANGED_IN_1_6) cfg.set("powers." + changed, null);
            cfg.set("config-version", 4);
        }
        // 1.6.1 shrank StrikeDown's meteor reach from 1000 to 100 blocks (only if the owner never changed it).
        if (version < 5) {
            replaceOldDefault(cfg, "powers.strikedown.abilities.5.range", 1000.0, 100.0);
            cfg.set("config-version", 5);
        }
        // 1.7.0 gave every power more visual effects and made abilities hit harder (with matching damage caps).
        if (version < 6) {
            replaceOldDefault(cfg, "vfx.intensity", 1.5, 2.0);
            replaceOldDefault(cfg, "damage.multiplier", 1.0, 1.5);
            replaceOldDefault(cfg, "damage.protection.max-per-hit", 8.0, 10.0);
            replaceOldDefault(cfg, "damage.protection.burst-cap", 14.0, 18.0);
            cfg.set("config-version", 6);
        }
        // Reverse Card (craftable reroll) - added for servers that already have a config.yml
        cfg.addDefault("reroll-card.enabled", true);
        cfg.addDefault("reroll-card.craftable", true);
        cfg.addDefault("reroll-card.material", "PAPER");
        cfg.addDefault("reroll-card.custom-model-data", 0);
        for (Power p : Power.values()) {
            String b = "powers." + p.id();
            cfg.addDefault(b + ".enabled", true);
            cfg.addDefault(b + ".roll-weight", -1.0);
            cfg.addDefault(b + ".damage-multiplier", 1.0);
            cfg.addDefault(b + ".cooldown-multiplier", 1.0);
            // the VOIDBORN powers get double the effects of every other power or more (on top of vfx.intensity)
            cfg.addDefault(b + ".vfx-intensity", defaultVfx(p));
            cfg.addDefault(b + ".unlock-kills", p.abilityCount() >= 5 ? List.of(0, 5, 10, 15, 25) : (Object) "default");
            // the passive: on/off and its permanent potion effects, like "SPEED 2"
            cfg.addDefault(b + ".passive.enabled", true);
            List<String> effects = new ArrayList<>();
            for (Passive.Buff buff : p.passive().buffs()) effects.add(Passive.format(buff));
            cfg.addDefault(b + ".passive.effects", effects);
            for (int slot = 1; slot <= p.abilityCount(); slot++) {
                AbilitySpec a = p.ability(slot);
                String ab = b + ".abilities." + slot;
                cfg.addDefault(ab + ".enabled", true);
                cfg.addDefault(ab + ".name", a.name());
                cfg.addDefault(ab + ".damage", a.damage());
                cfg.addDefault(ab + ".cooldown", a.cooldown());
                cfg.addDefault(ab + ".radius", a.radius());
                cfg.addDefault(ab + ".range", a.range());
                cfg.addDefault(ab + ".duration", a.duration());
                // what it does to whoever it hits: NONE, SLOW, ROOT, BLIND, BURN...
                cfg.addDefault(ab + ".effect", a.status().name());
            }
        }
        cfg.options().copyDefaults(true);
        saveConfig();
        Fx.configure(!"vanilla".equalsIgnoreCase(cfg.getString("vfx.style", "custom")),
                cfg.getInt("vfx.custom-particles-per-tick", 250),
                cfg.getInt("vfx.custom-particle-spacing", 2));
        if (powers != null) powers.reloadSettings();
    }

    /** Every ability that got a new type (and a new name) in 1.6.0, as powers.<this>. */
    private static final String[] CHANGED_IN_1_6 = {
            "strikedown.abilities.2", "strikedown.abilities.3", "strikedown.abilities.4",
            "eclipse.abilities.1", "eclipse.abilities.2", "eclipse.abilities.5",
            "light.abilities.2",
            "dark.abilities.1", "dark.abilities.2", "dark.abilities.3",
            "shadow.abilities.1",
            "inferno.abilities.2",
            "verdant.abilities.1", "verdant.abilities.2",
            "tidal.abilities.1",
            "terra.abilities.1", "terra.abilities.2", "terra.abilities.3",
            "gale.abilities.2",
            "gravity.abilities.1", "gravity.abilities.2",
            "soul.abilities.2", "soul.abilities.3",
            "crystal.abilities.2",
            "venom.abilities.1", "venom.abilities.2", "venom.abilities.3",
            "nebula.abilities.2",
            "phoenix.abilities.2",
            "abyss.abilities.2",
            "quantum.abilities.2", "quantum.abilities.3",
            "nightmare.abilities.1",
            "prism.abilities.2", "prism.abilities.3"
    };

    /** Visual-effect intensity each power starts with: StrikeDown, then Eclipse and Void, then everyone else. */
    private static double defaultVfx(Power p) {
        return switch (p) {
            case STRIKEDOWN -> 6.0;
            case ECLIPSE, VOID -> 3.0;
            default -> 1.0;
        };
    }

    /** Changes a setting to its new default, but only if it still has the old default (the owner never touched it). */
    private static void replaceOldDefault(FileConfiguration cfg, String path, double oldValue, double newValue) {
        if (cfg.contains(path, true) && cfg.getDouble(path) == oldValue) cfg.set(path, newValue);
    }

    public Displays displays() { return displays; }
    public Combat combat() { return combat; }
    public PowerManager powers() { return powers; }
    public AbilityEngine engine() { return engine; }
    public RollManager rolls() { return rolls; }
    public PowersGui gui() { return gui; }
}
