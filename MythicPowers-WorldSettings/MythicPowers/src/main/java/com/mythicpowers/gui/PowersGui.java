package com.mythicpowers.gui;

import com.mythicpowers.MythicPowers;
import com.mythicpowers.power.AbilitySpec;
import com.mythicpowers.power.Archetype;
import com.mythicpowers.power.Combo;
import com.mythicpowers.power.Heads;
import com.mythicpowers.power.Power;
import com.mythicpowers.power.Status;
import com.mythicpowers.util.Keys;
import com.mythicpowers.util.Text;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.*;

/**
 * /powers menu:
 *  MAIN   - your power, its 3 abilities with live cooldowns, passive and controls
 *  CODEX  - every power (the VOIDBORN powers on the top row)
 *  DETAIL - full info for any power from the codex
 */
public final class PowersGui {

    public enum View { MAIN, CODEX, DETAIL }

    public static final class Holder implements InventoryHolder {
        final View view;
        final Power power;
        final Map<Integer, Power> slots = new HashMap<>();
        Inventory inventory;

        Holder(View view, Power power) {
            this.view = view;
            this.power = power;
        }

        public View view() { return view; }

        @Override
        public Inventory getInventory() { return inventory; }
    }

    private static final int SLOT_ICON = 4;
    private static final int[] SLOT_ABILITIES = {20, 22, 24};
    private static final int[] SLOT_ABILITIES_5 = {20, 21, 22, 23, 24};

    private static int[] abilitySlots(Power power) {
        return power.abilityCount() >= 5 ? SLOT_ABILITIES_5 : SLOT_ABILITIES;
    }
    private static final int SLOT_PASSIVE = 31;
    private static final int SLOT_CONTROLS = 40;
    private static final int SLOT_LEFT = 45;
    private static final int SLOT_CODEX = 49;
    /** Admins only: opens the settings menu (every setting, worlds, players). */
    private static final int SLOT_ADMIN = 51;
    private static final int SLOT_CLOSE = 53;
    private static final String ADMIN = "mythicpowers.admin";

    private final MythicPowers plugin;

    public PowersGui(MythicPowers plugin) {
        this.plugin = plugin;
    }

    // ------------------------------------------------------------------ opening

    public void openMain(Player p) {
        Power power = plugin.powers().get(p);
        if (power == null) {
            p.sendMessage(Text.msg("You don't have a power yet! Use /power roll to spin.", NamedTextColor.RED));
            return;
        }
        openDetail(p, power, View.MAIN);
    }

    public void openDetail(Player p, Power power, View view) {
        Holder h = new Holder(view, power);
        Inventory inv = Bukkit.createInventory(h, 54,
                Component.text(power.glyph() + " " + power.displayName() + " Power", power.theme().text())
                        .decoration(TextDecoration.BOLD, true));
        h.inventory = inv;
        frame(inv, power.rarity().pane());

        boolean own = view == View.MAIN;
        ItemStack icon = powerIcon(power, own, false);
        if (own) {
            ItemMeta meta = icon.getItemMeta();
            List<Component> lore = meta.lore() == null ? new ArrayList<>() : new ArrayList<>(meta.lore());
            lore.add(Text.plain(Component.text("⚔ Player kills: ", NamedTextColor.RED)
                    .append(Component.text(plugin.powers().kills(p), NamedTextColor.WHITE))));
            meta.lore(lore);
            icon.setItemMeta(meta);
        }
        inv.setItem(SLOT_ICON, icon);
        int[] slots = abilitySlots(power);
        for (int slot = 1; slot <= power.abilityCount(); slot++) {
            inv.setItem(slots[slot - 1], abilityItem(p, power, slot, own));
        }
        inv.setItem(SLOT_PASSIVE, passiveItem(power));
        inv.setItem(SLOT_CONTROLS, controlsItem(power));
        if (own) {
            boolean hud = plugin.powers().hudEnabled(p);
            inv.setItem(SLOT_LEFT, Items.item(Heads.head(hud ? Heads.ON : Heads.OFF),
                    Component.text("Cooldown HUD: " + (hud ? "ON" : "OFF"), hud ? NamedTextColor.GREEN : NamedTextColor.RED)
                            .decoration(TextDecoration.BOLD, true),
                    List.of(Component.text("Shows your cooldowns above the hotbar.", NamedTextColor.GRAY),
                            Component.text("Click to toggle.", NamedTextColor.YELLOW)), false));
        } else {
            inv.setItem(SLOT_LEFT, Items.item(Heads.head(Heads.BACK),
                    Component.text("← Back to Codex", NamedTextColor.YELLOW).decoration(TextDecoration.BOLD, true),
                    List.of(), false));
        }
        inv.setItem(SLOT_CODEX, Items.item(Heads.head(Heads.CODEX),
                Component.text("✦ Power Codex", TextColor.color(0xC9A2FF)).decoration(TextDecoration.BOLD, true),
                List.of(Component.text("Browse all " + Power.values().length + " powers", NamedTextColor.GRAY),
                        Component.text("and every ability.", NamedTextColor.GRAY),
                        Component.empty(),
                        Component.text("Click to open.", NamedTextColor.YELLOW)), false));
        inv.setItem(SLOT_CLOSE, Items.item(Heads.head(Heads.CLOSE),
                Component.text("Close", NamedTextColor.RED).decoration(TextDecoration.BOLD, true), List.of(), false));
        if (p.hasPermission(ADMIN)) inv.setItem(SLOT_ADMIN, adminItem());
        p.openInventory(inv);
    }

    /** The button that opens the settings menu (only admins see it). */
    private static ItemStack adminItem() {
        return Items.item(Material.COMPARATOR,
                Component.text("⚙ Server Settings", TextColor.color(0xFFD23F)).decoration(TextDecoration.BOLD, true),
                List.of(Component.text("Every MythicPowers setting, the worlds", NamedTextColor.GRAY),
                        Component.text("and the players, all in one menu.", NamedTextColor.GRAY),
                        Component.empty(),
                        Component.text("Click to open", NamedTextColor.YELLOW),
                        Component.text("(only admins see this button)", NamedTextColor.DARK_GRAY)), true);
    }

    public void openCodex(Player p) {
        Holder h = new Holder(View.CODEX, null);
        Inventory inv = Bukkit.createInventory(h, 54,
                Component.text("✦ Power Codex ✦", TextColor.color(0xC9A2FF)).decoration(TextDecoration.BOLD, true));
        h.inventory = inv;
        frame(inv, Material.PURPLE_STAINED_GLASS_PANE);

        Power own = plugin.powers().get(p);
        List<Power> sorted = new ArrayList<>(List.of(Power.values()));
        sorted.sort(Comparator.comparingInt((Power x) -> -x.rarity().ordinal()).thenComparing(Power::displayName));

        // the VOIDBORN powers sit like a crown in the top row; every other power fills the 7x4 grid below
        int[] crown = {3, 4, 5};
        List<Power> grid = new ArrayList<>();
        int ci = 0;
        for (Power pw : sorted) {
            if (pw.rarity() == com.mythicpowers.power.Rarity.VOIDBORN && ci < crown.length) {
                inv.setItem(crown[ci], powerIcon(pw, pw == own, true));
                h.slots.put(crown[ci], pw);
                ci++;
            } else {
                grid.add(pw);
            }
        }
        int i = 0;
        for (int row = 1; row <= 4; row++) {
            for (int col = 1; col <= 7; col++) {
                if (i >= grid.size()) break;
                int slot = row * 9 + col;
                Power pw = grid.get(i++);
                inv.setItem(slot, powerIcon(pw, pw == own, true));
                h.slots.put(slot, pw);
            }
        }
        if (own != null) {
            inv.setItem(SLOT_LEFT, Items.item(Heads.head(Heads.BACK),
                    Component.text("← My Power", NamedTextColor.YELLOW).decoration(TextDecoration.BOLD, true), List.of(), false));
        }
        inv.setItem(SLOT_CODEX, Items.item(Heads.head(Heads.CODEX),
                Component.text("Rarities", NamedTextColor.WHITE).decoration(TextDecoration.BOLD, true),
                rarityLore(), false));
        inv.setItem(SLOT_CLOSE, Items.item(Heads.head(Heads.CLOSE),
                Component.text("Close", NamedTextColor.RED).decoration(TextDecoration.BOLD, true), List.of(), false));
        if (p.hasPermission(ADMIN)) inv.setItem(SLOT_ADMIN, adminItem());
        p.openInventory(inv);
    }

    private List<Component> rarityLore() {
        List<Component> lore = new ArrayList<>();
        for (int i = com.mythicpowers.power.Rarity.values().length - 1; i >= 0; i--) {
            com.mythicpowers.power.Rarity r = com.mythicpowers.power.Rarity.values()[i];
            long count = Arrays.stream(Power.values()).filter(x -> x.rarity() == r).count();
            lore.add(Component.text(r.starString() + " " + r.label() + " ", r.color())
                    .append(Component.text("(" + count + " powers)", NamedTextColor.GRAY)));
        }
        return lore;
    }

    private void frame(Inventory inv, Material border) {
        ItemStack dark = Items.pane(Material.BLACK_STAINED_GLASS_PANE);
        ItemStack edge = Items.pane(border);
        for (int i = 0; i < inv.getSize(); i++) {
            int row = i / 9, col = i % 9;
            boolean isEdge = row == 0 || row == 5 || col == 0 || col == 8;
            inv.setItem(i, isEdge ? edge : dark);
        }
    }

    // ------------------------------------------------------------------ items

    private ItemStack powerIcon(Power power, boolean own, boolean codex) {
        List<Component> lore = new ArrayList<>();
        lore.add(power.rarity().display());
        if (own) lore.add(Component.text("★ YOUR POWER ★", NamedTextColor.GOLD).decoration(TextDecoration.BOLD, true));
        lore.add(Component.empty());
        for (String line : Text.wrap(power.lore(), 36)) lore.add(Component.text(line, NamedTextColor.GRAY));
        lore.add(Component.empty());
        if (codex) {
            lore.add(Component.text("Abilities:", NamedTextColor.WHITE));
            for (int s = 1; s <= power.abilityCount(); s++) {
                AbilitySpec a = plugin.powers().spec(power, s);
                lore.add(Component.text((power.isUltimate(s) ? " ✦ " : " • ") + a.name(), power.theme().text())
                        .append(Component.text(" (" + a.type().label() + ")", NamedTextColor.DARK_GRAY)));
            }
            lore.add(Component.text("Passive: ", NamedTextColor.WHITE)
                    .append(Component.text(power.passive().name(), power.theme().text())));
            lore.add(Component.empty());
            lore.add(Component.text("Click to view details", NamedTextColor.YELLOW));
        } else {
            lore.add(Component.text("Passive: ", NamedTextColor.WHITE)
                    .append(Component.text(power.passive().name(), power.theme().text())));
        }
        return Items.item(Heads.of(power), power.title(), lore, own);
    }

    private ItemStack abilityItem(Player viewer, Power power, int slot, boolean own) {
        AbilitySpec a = plugin.powers().spec(power, slot);
        TextColor tc = power.theme().text();

        Component name = Component.text((power.isUltimate(slot) ? "✦ ULTIMATE: " : "Ability " + slot + ": ") + a.name(), tc)
                .decoration(TextDecoration.BOLD, true);
        List<Component> lore = new ArrayList<>();
        lore.add(Component.text("⌨ ", NamedTextColor.YELLOW).append(Keys.howTo(power, slot, NamedTextColor.YELLOW))
                .append(Component.text("  (or /power cast " + slot + ")", NamedTextColor.DARK_GRAY)));
        lore.add(Component.text("Type: " + a.type().label(), NamedTextColor.DARK_GRAY));
        lore.add(Component.empty());
        for (String line : Text.wrap(a.description(), 36)) lore.add(Component.text(line, NamedTextColor.GRAY));
        lore.add(Component.empty());

        double dmg = a.damage() * plugin.getConfig().getDouble("damage.multiplier", 1.5);
        lore.add(stat("⚔ Damage: ", Text.hearts(dmg) + " " + a.type().damageLabel(), NamedTextColor.RED));
        double cd = plugin.powers().cooldownSeconds(power, slot);
        lore.add(stat("⌛ Cooldown: ", Text.num(Math.round(cd * 10) / 10.0) + "s", NamedTextColor.AQUA));
        if (a.range() > 0) {
            String label = a.type() == Archetype.WALL ? "➶ Distance in front: " : "➶ Range: ";
            lore.add(stat(label, Text.num(a.range()) + " blocks", NamedTextColor.GREEN));
        }
        if (a.radius() > 0) {
            String label = switch (a.type()) {
                case CHAIN -> "↯ Jump range: ";
                case WALL -> "↔ Half width: ";
                case RAY -> "◎ Ray width: ";
                case TOTEM -> "◎ Reach: ";
                case TRAP -> "◎ Trap radius: ";
                case TETHER -> "◎ Snap radius: ";
                default -> "◎ Radius: ";
            };
            lore.add(stat(label, Text.num(a.radius()) + " blocks", NamedTextColor.GREEN));
        } else if (a.type() == Archetype.PRISON) {
            lore.add(stat("◎ Target: ", "single enemy", NamedTextColor.GREEN));
        }
        String extra = switch (a.type().extra()) {
            case TIME -> "⏱ Duration: " + Text.num(a.duration() / 20.0) + "s";
            case MISSILES -> a.duration() > 1 ? "✧ Missiles: " + a.duration() : null;
            case TARGETS -> "↯ Max targets: " + a.duration();
            case LINES -> a.duration() > 1 ? "≡ Lines: " + a.duration() : null;
            case WAVES -> a.duration() > 1 ? "≋ Waves: " + a.duration() : null;
            case DELAY -> "⏱ Detonates after: " + Text.num(a.duration() / 20.0) + "s";
            case LOOKBACK -> "⏱ Rewinds: " + Text.num(a.duration() / 20.0) + "s";
            case NONE -> null;
        };
        if (extra != null) lore.add(Component.text(extra, NamedTextColor.GOLD));
        if (a.status() != Status.NONE) {
            String effect = a.status() == Status.LIFESTEAL
                    ? "Lifesteal (" + Text.num(plugin.getConfig().getDouble("effects.lifesteal-percent", 40)) + "%)"
                    : a.status().label();
            lore.add(stat("✧ Effect: ", effect, NamedTextColor.LIGHT_PURPLE));
        }
        if (plugin.getConfig().getDouble("damage.armor-bypass", 1.0) > 0) {
            lore.add(Component.text("Pierces armor & Protection", NamedTextColor.DARK_GRAY)
                    .decoration(TextDecoration.ITALIC, true));
        }
        int need = plugin.powers().requiredKills(power, slot);
        if (need > 0 && !own) {
            lore.add(Component.text("⛓ Unlocks at " + need + " player kills", NamedTextColor.DARK_GRAY));
        }
        if (!plugin.powers().abilityEnabled(power, slot)) {
            lore.add(Component.empty());
            lore.add(Component.text("⛔ TURNED OFF", NamedTextColor.RED).decoration(TextDecoration.BOLD, true));
            lore.add(Component.text("The server turned this ability off.", NamedTextColor.GRAY));
        } else if (own && !plugin.powers().unlocked(viewer, slot)) {
            lore.add(Component.empty());
            lore.add(Component.text("⛓ LOCKED", NamedTextColor.RED).decoration(TextDecoration.BOLD, true));
            lore.add(Component.text("Get " + need + " player kills to unlock (" + plugin.powers().kills(viewer) + "/" + need + ")",
                    NamedTextColor.GRAY));
        } else if (own) {
            lore.add(Component.empty());
            double rem = plugin.powers().remaining(viewer, slot);
            if (rem > 0) lore.add(Component.text("⌛ Recharging: " + Text.seconds(rem), NamedTextColor.RED).decoration(TextDecoration.BOLD, true));
            else lore.add(Component.text("✔ READY", NamedTextColor.GREEN).decoration(TextDecoration.BOLD, true));
        }
        return Items.item(Heads.of(a.type()), name, lore, power.isUltimate(slot));
    }

    private static Component stat(String label, String value, NamedTextColor color) {
        return Component.text(label, color).append(Component.text(value, NamedTextColor.WHITE));
    }

    private ItemStack passiveItem(Power power) {
        List<Component> lore = new ArrayList<>();
        boolean on = plugin.powers().passiveOn(power);
        lore.add(on ? Component.text("Always active", NamedTextColor.DARK_GRAY)
                : Component.text("⛔ Turned off by the server", NamedTextColor.RED));
        lore.add(Component.empty());
        // with this server's numbers and potion effects (config.yml)
        String desc = on ? plugin.powers().passiveDescription(power) : power.passive().description();
        for (String line : Text.wrap(desc, 36)) lore.add(Component.text(line, NamedTextColor.GRAY));
        if (on && !desc.equals(power.passive().description())) {
            lore.add(Component.empty());
            lore.add(Component.text("(changed by the server)", NamedTextColor.GOLD));
        }
        return Items.item(Heads.head(Heads.PASSIVE),
                Component.text("Passive: " + power.passive().name(), power.theme().text()).decoration(TextDecoration.BOLD, true),
                lore, false);
    }

    private ItemStack controlsItem(Power power) {
        List<Component> lore = new ArrayList<>();
        if (plugin.getConfig().getBoolean("controls.swap-hands", true)) {
            lore.add(Keys.combo(new Combo(false, 1), NamedTextColor.YELLOW).append(Component.text(" → Ability 1", NamedTextColor.WHITE)));
            lore.add(Keys.combo(new Combo(true, 1), NamedTextColor.YELLOW).append(Component.text(" → Ability 2", NamedTextColor.WHITE)));
            lore.add(Keys.combo(new Combo(true, 2), NamedTextColor.YELLOW).append(Component.text(" → Ultimate", NamedTextColor.WHITE)));
            lore.add(Component.empty());
            lore.add(Component.text("Voidborn powers (5 abilities):", NamedTextColor.LIGHT_PURPLE));
            lore.add(Keys.combo(new Combo(true, 3), NamedTextColor.YELLOW).append(Component.text(" → Ability 3", NamedTextColor.WHITE)));
            lore.add(Keys.combo(new Combo(true, 2), NamedTextColor.YELLOW).append(Component.text(" → Ability 4", NamedTextColor.WHITE)));
            lore.add(Keys.combo(new Combo(false, 2), NamedTextColor.YELLOW).append(Component.text(" → Ultimate", NamedTextColor.WHITE)));
            lore.add(Component.text("(shows YOUR keys from your controls settings)", NamedTextColor.DARK_GRAY));
        }
        lore.add(Component.empty());
        // this power's own numbers (Voidborn powers and powers.<name>.unlock-kills have their own)
        lore.add(Component.text("Player kills needed (" + power.displayName() + "):", NamedTextColor.GRAY));
        for (int slot = 2; slot <= power.abilityCount(); slot++) {
            String what = power.isUltimate(slot) ? "Ultimate" : "Ability " + slot;
            lore.add(Component.text(" " + what + ": " + plugin.powers().requiredKills(power, slot), NamedTextColor.GRAY));
        }
        lore.add(Component.empty());
        lore.add(Component.text("/power cast <1-" + power.abilityCount() + "> also works", NamedTextColor.GRAY));
        lore.add(Component.text("(bind it to a key with a mod/macro)", NamedTextColor.DARK_GRAY));
        return Items.item(Heads.head(Heads.CONTROLS),
                Component.text("Controls", NamedTextColor.WHITE).decoration(TextDecoration.BOLD, true), lore, false);
    }

    // ------------------------------------------------------------------ clicks & live refresh

    public void click(Player p, Holder h, int slot) {
        if (slot == SLOT_ADMIN && p.hasPermission(ADMIN)) {
            sound(p);
            reopen(p, () -> plugin.configGui().open(p, "", 0));
            return;
        }
        switch (h.view) {
            case MAIN -> {
                if (slot == SLOT_LEFT) {
                    plugin.powers().setHud(p, !plugin.powers().hudEnabled(p));
                    sound(p);
                    reopen(p, () -> openMain(p));
                } else if (slot == SLOT_CODEX) {
                    sound(p);
                    reopen(p, () -> openCodex(p));
                } else if (slot == SLOT_CLOSE) {
                    p.closeInventory();
                }
            }
            case DETAIL -> {
                if (slot == SLOT_LEFT || slot == SLOT_CODEX) {
                    sound(p);
                    reopen(p, () -> openCodex(p));
                } else if (slot == SLOT_CLOSE) {
                    p.closeInventory();
                }
            }
            case CODEX -> {
                Power pw = h.slots.get(slot);
                if (pw != null) {
                    sound(p);
                    View v = pw == plugin.powers().get(p) ? View.MAIN : View.DETAIL;
                    reopen(p, () -> openDetail(p, pw, v));
                } else if (slot == SLOT_LEFT && plugin.powers().has(p)) {
                    sound(p);
                    reopen(p, () -> openMain(p));
                } else if (slot == SLOT_CLOSE) {
                    p.closeInventory();
                }
            }
        }
    }

    /** Called by the HUD task while a MAIN menu is open so cooldowns tick down live. */
    public void refresh(Player p, Holder h) {
        if (h.view != View.MAIN || h.power == null || h.inventory == null) return;
        Power current = plugin.powers().get(p);
        if (current != h.power) return;
        int[] slots = abilitySlots(h.power);
        for (int slot = 1; slot <= h.power.abilityCount(); slot++) {
            h.inventory.setItem(slots[slot - 1], abilityItem(p, h.power, slot, true));
        }
    }

    private void reopen(Player p, Runnable open) {
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (p.isOnline()) open.run();
        });
    }

    private static void sound(Player p) {
        p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 0.6f, 1.2f);
    }
}
