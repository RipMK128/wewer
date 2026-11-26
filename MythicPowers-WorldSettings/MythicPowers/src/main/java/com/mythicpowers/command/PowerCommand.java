package com.mythicpowers.command;

import com.mythicpowers.MythicPowers;
import com.mythicpowers.gui.Reveal;
import com.mythicpowers.power.AbilitySpec;
import com.mythicpowers.power.Combo;
import com.mythicpowers.power.Heads;
import com.mythicpowers.power.Power;
import com.mythicpowers.power.Rarity;
import com.mythicpowers.util.Keys;
import com.mythicpowers.util.Text;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class PowerCommand implements CommandExecutor, TabCompleter {

    private static final String ADMIN = "mythicpowers.admin";
    private static final List<String> PLAYER_SUBS = List.of("help", "info", "list", "cast", "hud", "roll", "recipe");
    private static final List<String> ADMIN_SUBS = List.of("reroll", "set", "reset", "resetcd", "kills", "reload", "settings", "givecard", "config");
    private static final List<String> SETTINGS_ACTIONS = List.of("enable", "disable", "toggle", "list");
    private static final String NO_USE = "You don't have permission to use powers.";

    private final MythicPowers plugin;

    public PowerCommand(MythicPowers plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            if (!(sender instanceof Player p)) {
                help(sender);
                return true;
            }
            if (!plugin.powers().canUse(p)) {
                sender.sendMessage(Text.msg(NO_USE, NamedTextColor.RED));
                return true;
            }
            if (plugin.rolls().isRolling(p)) return true;
            if (!plugin.powers().worldEnabled(p.getWorld())) {
                sender.sendMessage(Text.msg("Powers are disabled in this world.", NamedTextColor.RED));
                // admins still get their settings menu here (that's where powers are turned back on)
                if (p.hasPermission(ADMIN)) plugin.configGui().open(p, "", 0);
                return true;
            }
            if (!plugin.powers().has(p)) plugin.rolls().start(p);
            else plugin.gui().openMain(p);
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        // every player command except help needs mythicpowers.use (admin commands check mythicpowers.admin)
        if (sender instanceof Player user && PLAYER_SUBS.contains(sub) && !sub.equals("help")
                && !plugin.powers().canUse(user)) {
            sender.sendMessage(Text.msg(NO_USE, NamedTextColor.RED));
            return true;
        }
        switch (sub) {
            case "help" -> help(sender);
            case "info" -> {
                Player p = requirePlayer(sender);
                if (p == null) return true;
                Power power = plugin.powers().get(p);
                if (power == null) sender.sendMessage(Text.msg("You don't have a power yet. Use /power roll", NamedTextColor.RED));
                else Reveal.card(power).forEach(sender::sendMessage);
            }
            case "list" -> list(sender);
            case "recipe" -> {
                Player p = requirePlayer(sender);
                if (p == null) return true;
                plugin.rerollCard().openRecipe(p);
            }
            case "cast" -> {
                Player p = requirePlayer(sender);
                if (p == null) return true;
                Power own = plugin.powers().get(p);
                String usage = "Usage: /power cast <1-" + (own != null ? own.abilityCount() : 3) + ">";
                if (args.length < 2) {
                    sender.sendMessage(Text.msg(usage, NamedTextColor.RED));
                    return true;
                }
                try {
                    plugin.powers().cast(p, Integer.parseInt(args[1]));
                } catch (NumberFormatException ex) {
                    sender.sendMessage(Text.msg(usage, NamedTextColor.RED));
                }
            }
            case "hud" -> {
                Player p = requirePlayer(sender);
                if (p == null) return true;
                boolean on = !plugin.powers().hudEnabled(p);
                plugin.powers().setHud(p, on);
                sender.sendMessage(Text.msg("Cooldown HUD " + (on ? "enabled" : "disabled") + ".", on ? NamedTextColor.GREEN : NamedTextColor.GRAY));
            }
            case "roll" -> {
                Player p = requirePlayer(sender);
                if (p == null) return true;
                if (plugin.powers().has(p)) {
                    sender.sendMessage(Text.msg("You already have a power! Use a Reverse Card (or ask an admin) to reroll.", NamedTextColor.RED));
                } else {
                    plugin.rolls().start(p);
                }
            }
            case "reroll" -> {
                if (!admin(sender)) return true;
                // /power reroll set <player> <power>: the wheel spins as usual, but lands on the power you pick
                boolean rigged = args.length >= 2 && args[1].equalsIgnoreCase("set");
                Power forced = null;
                Player target;
                if (rigged) {
                    if (args.length < 4) {
                        sender.sendMessage(Text.msg("Usage: /power reroll set <player> <power>", NamedTextColor.RED));
                        return true;
                    }
                    target = Bukkit.getPlayerExact(args[2]);
                    forced = Power.fromId(args[3]);
                    if (target == null || forced == null) {
                        sender.sendMessage(Text.msg("Unknown player or power. Usage: /power reroll set <player> <power>", NamedTextColor.RED));
                        return true;
                    }
                } else {
                    target = args.length >= 2 ? Bukkit.getPlayerExact(args[1]) : (sender instanceof Player p ? p : null);
                    if (target == null) {
                        sender.sendMessage(Text.msg("Player not found. Usage: /power reroll [player]", NamedTextColor.RED));
                        return true;
                    }
                }
                if (plugin.rolls().isRolling(target)) {
                    sender.sendMessage(Text.msg(target.getName() + " is already rolling.", NamedTextColor.RED));
                    return true;
                }
                if (!plugin.powers().worldEnabled(target.getWorld())) {
                    sender.sendMessage(Text.msg(target.getName() + " is in " + target.getWorld().getName()
                            + ", where powers are disabled. They can't roll there.", NamedTextColor.RED));
                    return true;
                }
                if (plugin.rolls().start(target, forced)) {
                    if (forced == null) {
                        sender.sendMessage(Text.msg("Rerolling " + target.getName() + "'s power...", NamedTextColor.GREEN));
                    } else {
                        sender.sendMessage(Text.msg(Component.text("Rerolling " + target.getName()
                                + "'s power. The wheel will land on ", NamedTextColor.GREEN).append(forced.title())));
                    }
                }
            }
            case "set" -> {
                if (!admin(sender)) return true;
                if (args.length < 3) {
                    sender.sendMessage(Text.msg("Usage: /power set <player> <power>", NamedTextColor.RED));
                    return true;
                }
                Player target = Bukkit.getPlayerExact(args[1]);
                Power power = Power.fromId(args[2]);
                if (target == null || power == null) {
                    sender.sendMessage(Text.msg("Unknown player or power.", NamedTextColor.RED));
                    return true;
                }
                if (plugin.rolls().isRolling(target)) {
                    sender.sendMessage(Text.msg(target.getName() + " is rolling right now, try again in a moment.", NamedTextColor.RED));
                    return true;
                }
                plugin.powers().set(target, power);
                if (plugin.powers().worldEnabled(target.getWorld())) {
                    Reveal.play(plugin, target, power, false);
                } else {
                    target.sendMessage(Text.msg(Component.text("Your power is now ", NamedTextColor.GRAY).append(power.title())
                            .append(Component.text(". It works in worlds where powers are enabled.", NamedTextColor.GRAY))));
                }
                sender.sendMessage(Text.msg(Component.text("Set " + target.getName() + "'s power to ", NamedTextColor.GREEN).append(power.title())));
            }
            case "reset" -> {
                if (!admin(sender)) return true;
                Player target = args.length >= 2 ? Bukkit.getPlayerExact(args[1]) : null;
                if (target == null) {
                    sender.sendMessage(Text.msg("Usage: /power reset <player>", NamedTextColor.RED));
                    return true;
                }
                if (plugin.rolls().isRolling(target)) {
                    // the spin already saved its result; removing it now would show them a power they don't have
                    sender.sendMessage(Text.msg(target.getName() + " is rolling right now, try again in a moment.", NamedTextColor.RED));
                    return true;
                }
                plugin.powers().set(target, null);
                sender.sendMessage(Text.msg("Removed " + target.getName() + "'s power. They can /power roll again.", NamedTextColor.GREEN));
                target.sendMessage(Text.msg("Your power was removed. Type /power roll to spin again!", NamedTextColor.YELLOW));
            }
            case "resetcd" -> {
                if (!admin(sender)) return true;
                Player target = args.length >= 2 ? Bukkit.getPlayerExact(args[1]) : (sender instanceof Player p ? p : null);
                if (target == null) {
                    sender.sendMessage(Text.msg("Player not found.", NamedTextColor.RED));
                    return true;
                }
                plugin.powers().resetCooldowns(target);
                sender.sendMessage(Text.msg("Reset cooldowns for " + target.getName() + ".", NamedTextColor.GREEN));
            }
            case "kills" -> {
                if (!admin(sender)) return true;
                Player target = args.length >= 2 ? Bukkit.getPlayerExact(args[1]) : (sender instanceof Player p ? p : null);
                if (target == null) {
                    sender.sendMessage(Text.msg("Usage: /power kills <player> [amount]", NamedTextColor.RED));
                    return true;
                }
                if (args.length >= 3) {
                    try {
                        plugin.powers().setKills(target, Integer.parseInt(args[2]));
                    } catch (NumberFormatException ex) {
                        sender.sendMessage(Text.msg("Amount must be a number.", NamedTextColor.RED));
                        return true;
                    }
                }
                sender.sendMessage(Text.msg(target.getName() + " has " + plugin.powers().kills(target) + " player kills.", NamedTextColor.GREEN));
            }
            case "reload" -> {
                if (!admin(sender)) return true;
                if (plugin.reloadAll()) {
                    sender.sendMessage(Text.msg("Config reloaded.", NamedTextColor.GREEN));
                } else {
                    sender.sendMessage(Text.msg("config.yml has a mistake and can't be read (the console says where). "
                            + "Nothing was reloaded and the file was not changed.", NamedTextColor.RED));
                }
            }
            case "settings" -> {
                if (!admin(sender)) return true;
                settings(sender, args);
            }
            case "config" -> {
                if (!admin(sender)) return true;
                Player p = requirePlayer(sender);
                if (p == null) return true;
                // /power config [section], e.g. /power config damage  or  /power config powers.void
                String path = args.length >= 2 ? args[1] : "";
                if (path.equalsIgnoreCase("power") && args.length >= 3) path = "powers." + args[2].toLowerCase(Locale.ROOT);
                plugin.configGui().open(p, path, 0);
            }
            case "givecard" -> {
                if (!admin(sender)) return true;
                Player target = args.length >= 2 ? Bukkit.getPlayerExact(args[1]) : (sender instanceof Player p ? p : null);
                if (target == null) {
                    sender.sendMessage(Text.msg("Usage: /power givecard [player] [amount]", NamedTextColor.RED));
                    return true;
                }
                int amount = 1;
                if (args.length >= 3) {
                    try {
                        amount = Math.max(1, Math.min(64, Integer.parseInt(args[2])));
                    } catch (NumberFormatException ex) {
                        sender.sendMessage(Text.msg("Amount must be a number.", NamedTextColor.RED));
                        return true;
                    }
                }
                target.getInventory().addItem(plugin.rerollCard().create(amount))
                        .values().forEach(left -> target.getWorld().dropItemNaturally(target.getLocation(), left));
                sender.sendMessage(Text.msg("Gave " + target.getName() + " " + amount + " Reverse Card" + (amount == 1 ? "" : "s") + ".", NamedTextColor.GREEN));
            }
            default -> help(sender);
        }
        return true;
    }

    // ------------------------------------------------------------------ /power settings (per-world on/off)

    /**
     * /power settings                          -> the Worlds menu (from the console: every world in chat)
     * /power settings list                     -> every world in chat with an ON/OFF button
     * /power settings enable  [world]          -> turn powers on (default: the world you are in)
     * /power settings disable [world]          -> turn powers off
     * /power settings toggle  [world]          -> flip it
     * Works with any world name, including Multiverse-Core worlds (loaded or not).
     */
    private void settings(CommandSender sender, String[] args) {
        if (args.length < 2 && sender instanceof Player p) {
            plugin.adminGui().openWorlds(p, 0);
            return;
        }
        if (args.length < 2 || args[1].equalsIgnoreCase("list")) {
            showWorlds(sender);
            return;
        }
        String action = args[1].toLowerCase(Locale.ROOT);
        Boolean enable = switch (action) {
            case "enable", "on" -> Boolean.TRUE;
            case "disable", "off" -> Boolean.FALSE;
            case "toggle" -> null;
            default -> {
                sender.sendMessage(Text.msg("Usage: /power settings <enable|disable|toggle> [world]", NamedTextColor.RED));
                yield null;
            }
        };
        if (enable == null && !action.equals("toggle")) return;

        String worldName;
        if (args.length >= 3) {
            worldName = args[2];
        } else if (sender instanceof Player p) {
            worldName = p.getWorld().getName();
        } else {
            sender.sendMessage(Text.msg("From the console, name the world: /power settings " + action + " <world>", NamedTextColor.RED));
            return;
        }
        World loaded = Bukkit.getWorld(worldName);
        if (loaded == null) {
            // match a loaded world regardless of capital letters
            for (World w : Bukkit.getWorlds()) {
                if (w.getName().equalsIgnoreCase(worldName)) {
                    loaded = w;
                    break;
                }
            }
        }
        if (loaded != null) worldName = loaded.getName();

        boolean target = enable != null ? enable : !plugin.powers().worldEnabled(worldName);
        // saves it and applies it right away to everyone standing in that world
        plugin.powers().changeWorld(worldName, target);

        sender.sendMessage(Text.msg(Component.text("Powers are now ", NamedTextColor.GRAY)
                .append(target ? Component.text("ENABLED", NamedTextColor.GREEN).decoration(TextDecoration.BOLD, true)
                        : Component.text("DISABLED", NamedTextColor.RED).decoration(TextDecoration.BOLD, true))
                .append(Component.text(" in ", NamedTextColor.GRAY))
                .append(Component.text(worldName, NamedTextColor.WHITE))
                .append(Component.text(".", NamedTextColor.GRAY))));
        plugin.warnIfUnsaved(sender);
        if (loaded == null) {
            sender.sendMessage(Text.msg("Note: no world called \"" + worldName + "\" is loaded right now. "
                    + "The setting is saved and applies when it loads (e.g. a Multiverse world).", NamedTextColor.YELLOW));
        }
    }

    private void showWorlds(CommandSender sender) {
        // every loaded world (vanilla + Multiverse), plus disabled worlds that aren't loaded right now
        Map<String, World> worlds = new LinkedHashMap<>();
        for (World w : Bukkit.getWorlds()) worlds.put(w.getName(), w);
        for (String name : plugin.powers().disabledWorlds()) {
            boolean known = worlds.keySet().stream().anyMatch(n -> n.equalsIgnoreCase(name));
            if (!known) worlds.put(name, null);
        }
        String here = sender instanceof Player p ? p.getWorld().getName() : null;

        Component bar = Component.text("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━", TextColor.color(0x7A2CFF));
        sender.sendMessage(bar);
        sender.sendMessage(Component.text("  ✦ Power Settings: Worlds ✦", TextColor.color(0xC9A2FF)).decoration(TextDecoration.BOLD, true)
                .append(Component.text("   (click to switch)", NamedTextColor.DARK_GRAY).decoration(TextDecoration.BOLD, false)));
        sender.sendMessage(Component.text("  Disabled worlds: no rolls, abilities, passives, HUD or orbs.", NamedTextColor.GRAY));
        sender.sendMessage(Component.empty());
        for (Map.Entry<String, World> en : worlds.entrySet()) {
            String name = en.getKey();
            World w = en.getValue();
            boolean on = plugin.powers().worldEnabled(name);
            TextComponent.Builder line = Component.text();
            line.append(Component.text("  ● ", on ? NamedTextColor.GREEN : NamedTextColor.RED));
            line.append(Component.text(name, NamedTextColor.WHITE).decoration(TextDecoration.BOLD, true));
            if (w != null) {
                line.append(Component.text("  " + envLabel(w) + " · " + w.getPlayers().size() + " online", NamedTextColor.DARK_GRAY));
            } else {
                line.append(Component.text("  not loaded", NamedTextColor.DARK_GRAY));
            }
            line.append(Component.text("  "));
            line.append(on ? Component.text("ON", NamedTextColor.GREEN).decoration(TextDecoration.BOLD, true)
                    : Component.text("OFF", NamedTextColor.RED).decoration(TextDecoration.BOLD, true));
            line.append(Component.text("  "));
            String cmd = "/power settings " + (on ? "disable " : "enable ") + name;
            line.append(Component.text(on ? "[Turn off]" : "[Turn on]", on ? NamedTextColor.RED : NamedTextColor.GREEN)
                    .clickEvent(ClickEvent.runCommand(cmd))
                    .hoverEvent(HoverEvent.showText(Component.text(cmd, NamedTextColor.YELLOW))));
            if (name.equals(here)) line.append(Component.text("  ← you are here", NamedTextColor.GOLD));
            sender.sendMessage(line.build());
        }
        sender.sendMessage(Component.empty());
        sender.sendMessage(Component.text("  /power settings <enable|disable|toggle> [world]", NamedTextColor.YELLOW)
                .append(Component.text("  (no world = the one you're in)", NamedTextColor.DARK_GRAY)));
        sender.sendMessage(bar);
    }

    private static String envLabel(World w) {
        return switch (w.getEnvironment()) {
            case NETHER -> "Nether";
            case THE_END -> "End";
            case NORMAL -> "Overworld";
            default -> "Custom";
        };
    }

    // ------------------------------------------------------------------ /power list

    /** Private chat list of every power. Hover a power for its full details. */
    private void list(CommandSender sender) {
        Power own = sender instanceof Player p ? plugin.powers().get(p) : null;
        Component bar = Component.text("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━", TextColor.color(0x7A2CFF));
        sender.sendMessage(bar);
        sender.sendMessage(Component.text("  ✦ All " + Power.values().length + " Powers ✦", TextColor.color(0xC9A2FF))
                .decoration(TextDecoration.BOLD, true)
                .append(Component.text("   (hover a power for details)", NamedTextColor.DARK_GRAY)
                        .decoration(TextDecoration.BOLD, false)));
        for (int r = Rarity.values().length - 1; r >= 0; r--) {
            Rarity rarity = Rarity.values()[r];
            sender.sendMessage(Component.empty());
            sender.sendMessage(Component.text(" ").append(rarity.display()));
            for (Power power : Power.values()) {
                if (power.rarity() != rarity) continue;
                TextComponent.Builder line = Component.text();
                line.append(Component.text("   "));
                line.append(Heads.icon(power).hoverEvent(HoverEvent.showText(details(power))));
                line.append(Component.text(" "));
                line.append(power.title().hoverEvent(HoverEvent.showText(details(power))));
                line.append(Component.text("  ", NamedTextColor.DARK_GRAY));
                for (int s = 1; s <= power.abilityCount(); s++) {
                    AbilitySpec a = plugin.powers().spec(power, s);
                    if (s > 1) line.append(Component.text(" · ", NamedTextColor.DARK_GRAY));
                    line.append(Component.text((power.isUltimate(s) ? "✦ " : "") + a.name(), NamedTextColor.GRAY)
                            .hoverEvent(HoverEvent.showText(Component.text(a.description(), NamedTextColor.GRAY))));
                }
                if (power == own) line.append(Component.text("  ← YOU", NamedTextColor.GOLD).decoration(TextDecoration.BOLD, true));
                sender.sendMessage(line.build());
            }
        }
        sender.sendMessage(bar);
    }

    private Component details(Power power) {
        TextComponent.Builder b = Component.text();
        b.append(Heads.icon(power)).append(Component.text(" "))
                .append(power.title()).append(Component.text("  ")).append(power.rarity().display());
        b.append(Component.newline());
        for (String l : Text.wrap(power.lore(), 40)) {
            b.append(Component.newline()).append(Component.text(l, NamedTextColor.GRAY));
        }
        b.append(Component.newline());
        for (int s = 1; s <= power.abilityCount(); s++) {
            AbilitySpec a = plugin.powers().spec(power, s);
            b.append(Component.newline())
                    .append(Keys.slot(power, s, NamedTextColor.YELLOW)).append(Component.text(" "))
                    .append(Component.text(a.name(), power.theme().text()).decoration(TextDecoration.BOLD, power.isUltimate(s)))
                    .append(Component.text("  " + Text.hearts(a.damage()) + " · " + Text.num(a.cooldown()) + "s", NamedTextColor.DARK_GRAY));
            for (String l : Text.wrap(a.description(), 40)) {
                b.append(Component.newline()).append(Component.text("  " + l, NamedTextColor.GRAY));
            }
        }
        b.append(Component.newline()).append(Component.newline())
                .append(Component.text("Passive: ", NamedTextColor.WHITE))
                .append(Component.text(power.passive().name(), power.theme().text()))
                .append(Component.newline())
                .append(Component.text("  " + plugin.powers().passiveDescription(power), NamedTextColor.GRAY));
        return b.build();
    }

    private Player requirePlayer(CommandSender sender) {
        if (sender instanceof Player p) return p;
        sender.sendMessage(Text.msg("Only players can do that.", NamedTextColor.RED));
        return null;
    }

    private boolean admin(CommandSender sender) {
        if (sender.hasPermission(ADMIN)) return true;
        sender.sendMessage(Text.msg("You don't have permission.", NamedTextColor.RED));
        return false;
    }

    private void help(CommandSender s) {
        s.sendMessage(Text.msg("Commands:", NamedTextColor.WHITE));
        line(s, "/power", "Open your power menu (or spin if you have none)");
        line(s, "/power list", "See every power (only you see it)");
        line(s, "/power info", "Show your power in chat");
        line(s, "/power cast <slot>", "Cast an ability (1-3, Voidborn powers 1-5)");
        line(s, "/power hud", "Toggle the cooldown bar");
        line(s, "/power roll", "Spin if you don't have a power");
        line(s, "/power recipe", "See how to craft the Reverse Card (reroll)");
        if (s.hasPermission(ADMIN)) {
            line(s, "/power reroll [player]", "Spin a new power");
            line(s, "/power reroll set <player> <power>", "Spin, but you choose what it lands on");
            line(s, "/power set <player> <power>", "Give a specific power");
            line(s, "/power reset <player>", "Remove a power");
            line(s, "/power resetcd [player]", "Reset cooldowns");
            line(s, "/power kills <player> [amount]", "See or set player kills");
            line(s, "/power reload", "Reload config.yml");
            line(s, "/power settings", "Menu to turn powers on/off per world (Multiverse too)");
            line(s, "/power givecard [player] [amount]", "Give Reverse Cards (rerolls)");
            line(s, "/power config", "The settings menu: every setting, worlds and players");
            s.sendMessage(Component.text("  Tip: the ⚙ button in the /power menu opens the settings menu too.", NamedTextColor.GOLD));
        }
        s.sendMessage(Component.text("  Reverse Card: ", TextColor.color(0xE8202A))
                .append(Component.text("craft 8 netherite ingots around a nether star, right-click to reroll.", NamedTextColor.GRAY)));
        s.sendMessage(Component.text("  Controls: ", NamedTextColor.GRAY)
                .append(Keys.combo(new Combo(false, 1), NamedTextColor.YELLOW)).append(Component.text(" ability 1  ", NamedTextColor.GRAY))
                .append(Keys.combo(new Combo(true, 1), NamedTextColor.YELLOW)).append(Component.text(" ability 2  ", NamedTextColor.GRAY))
                .append(Keys.combo(new Combo(true, 2), NamedTextColor.YELLOW)).append(Component.text(" ultimate", NamedTextColor.GRAY)));
        s.sendMessage(Component.text("  Voidborn: ", NamedTextColor.LIGHT_PURPLE)
                .append(Keys.combo(new Combo(true, 3), NamedTextColor.YELLOW)).append(Component.text(" ability 3  ", NamedTextColor.GRAY))
                .append(Keys.combo(new Combo(true, 2), NamedTextColor.YELLOW)).append(Component.text(" ability 4  ", NamedTextColor.GRAY))
                .append(Keys.combo(new Combo(false, 2), NamedTextColor.YELLOW)).append(Component.text(" ultimate", NamedTextColor.GRAY)));
        Power own = s instanceof Player pl ? plugin.powers().get(pl) : null;
        if (own != null) {
            // the player's own numbers (Voidborn powers and powers.<name>.unlock-kills have their own)
            StringBuilder b = new StringBuilder("  " + own.displayName() + " unlocks ");
            for (int slot = 2; slot <= own.abilityCount(); slot++) {
                if (slot > 2) b.append(slot == own.abilityCount() ? " and " : ", ");
                b.append(own.isUltimate(slot) ? "the ultimate" : "ability " + slot)
                        .append(" at ").append(plugin.powers().requiredKills(own, slot));
            }
            s.sendMessage(Component.text(b.append(" player kills.").toString(), NamedTextColor.GRAY));
        } else {
            s.sendMessage(Component.text("  Ability 2 unlocks at " + plugin.getConfig().getInt("unlock.ability-2-kills", 5)
                    + " player kills, the ultimate at " + plugin.getConfig().getInt("unlock.ultimate-kills", 20)
                    + " (Voidborn powers have their own numbers).", NamedTextColor.GRAY));
        }
    }

    private void line(CommandSender s, String cmd, String desc) {
        s.sendMessage(Component.text("  " + cmd, NamedTextColor.YELLOW).append(Component.text(" - " + desc, NamedTextColor.GRAY)));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        boolean admin = sender.hasPermission(ADMIN);
        if (args.length == 1) {
            boolean use = !(sender instanceof Player p) || plugin.powers().canUse(p);
            if (use) out.addAll(PLAYER_SUBS);
            else out.add("help");
            if (admin) out.addAll(ADMIN_SUBS);
        } else if (args.length == 2) {
            String sub = args[0].toLowerCase(Locale.ROOT);
            if (sub.equals("cast")) out.addAll(List.of("1", "2", "3", "4", "5"));
            else if (admin && sub.equals("settings")) out.addAll(SETTINGS_ACTIONS);
            else if (admin && sub.equals("config")) {
                out.addAll(plugin.getConfig().getKeys(false));
                out.add("power");
            }
            else if (admin && List.of("reroll", "set", "reset", "resetcd", "kills", "givecard").contains(sub)) {
                for (Player p : Bukkit.getOnlinePlayers()) out.add(p.getName());
                if (sub.equals("reroll")) out.add("set");
            }
        } else if (args.length == 3 && admin && args[0].equalsIgnoreCase("reroll") && args[1].equalsIgnoreCase("set")) {
            for (Player p : Bukkit.getOnlinePlayers()) out.add(p.getName());
        } else if (args.length == 4 && admin && args[0].equalsIgnoreCase("reroll") && args[1].equalsIgnoreCase("set")) {
            for (Power p : Power.values()) out.add(p.id());
        } else if (args.length == 3 && admin && args[0].equalsIgnoreCase("set")) {
            for (Power p : Power.values()) out.add(p.id());
        } else if (args.length == 3 && admin && args[0].equalsIgnoreCase("config") && args[1].equalsIgnoreCase("power")) {
            for (Power p : Power.values()) out.add(p.id());
        } else if (args.length == 3 && admin && args[0].equalsIgnoreCase("settings")
                && List.of("enable", "disable", "toggle", "on", "off").contains(args[1].toLowerCase(Locale.ROOT))) {
            for (World w : Bukkit.getWorlds()) out.add(w.getName());
            for (String name : plugin.powers().disabledWorlds()) if (!out.contains(name)) out.add(name);
        }
        String last = args[args.length - 1].toLowerCase(Locale.ROOT);
        out.removeIf(s -> !s.toLowerCase(Locale.ROOT).startsWith(last));
        return out;
    }
}
