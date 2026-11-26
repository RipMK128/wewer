package com.mythicpowers.gui;

import com.mythicpowers.MythicPowers;
import com.mythicpowers.power.AbilitySpec;
import com.mythicpowers.power.Archetype;
import com.mythicpowers.power.Heads;
import com.mythicpowers.power.Passive;
import com.mythicpowers.power.Power;
import com.mythicpowers.power.PowerManager;
import com.mythicpowers.power.Rarity;
import com.mythicpowers.power.Status;
import com.mythicpowers.util.Text;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.configuration.Configuration;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * The admin menu: EVERY setting in config.yml, plus worlds, players and reload, all in one place.
 * Open it with the ⚙ button in the /power menu (or /power config). It reads the config itself, so every
 * section, every power and every ability shows up automatically.
 *
 *  folders   - click to open
 *  on/off    - click to switch
 *  numbers   - left click +, right click -, shift+left click opens a number pad (bigger steps, reset, exact value)
 *  choices   - (vfx.style, every ability's effect...) left click next, right click previous
 *  lists     - their own click menus: passive potion effects, unlock kills, announced rarities, worlds
 *  text      - (ability names, the card's item) click and type it in chat: the only thing that needs typing
 *  anything  - shift+right click resets it to the default value
 *
 * Every change is saved to config.yml and applied right away (same as /power reload).
 */
public final class ConfigGui implements Listener {

    /** Which page of the menu a Holder shows. */
    enum Screen { LIST, NUMBER, RARITIES, EFFECTS, UNLOCK }

    public static final class Holder implements InventoryHolder {
        final Screen screen;
        /** LIST: the folder shown ("" = the main page). Editors: the setting being edited. */
        final String path;
        final int page;
        /** Editors: the folder (and its page) that Back goes to. */
        final String back;
        final int backPage;
        final Map<Integer, String> slots = new HashMap<>();
        Inventory inventory;

        Holder(Screen screen, String path, int page, String back, int backPage) {
            this.screen = screen;
            this.path = path;
            this.page = page;
            this.back = back;
            this.backPage = backPage;
        }

        @Override
        public Inventory getInventory() { return inventory; }
    }

    /** Something typed in chat is waiting: what to do with the text, and how to get back after "cancel". */
    private record Pending(Consumer<String> handler, Runnable back) {}

    private static final TextColor GOLD = TextColor.color(0xFFD23F);
    private static final TextColor VALUE = TextColor.color(0x7FDBFF);
    private static final String ADMIN = "mythicpowers.admin";

    private static final int[] SLOTS = buildSlots();
    private static final int SLOT_HEADER = 4;
    private static final int SLOT_VALUE = 22;
    private static final int SLOT_RESET = 39;
    private static final int SLOT_EXTRA = 41;
    private static final int SLOT_BACK = 45;
    private static final int SLOT_PREV = 48;
    private static final int SLOT_HELP = 49;
    private static final int SLOT_NEXT = 50;
    private static final int SLOT_CLOSE = 53;

    /** Buttons on the main page that aren't settings in config.yml. */
    private static final String PLAYERS = "#players";
    private static final String RELOAD = "#reload";
    /** disabled-worlds is shown as the Worlds menu. */
    private static final String WORLDS = "disabled-worlds";

    /** Settings that only have a few allowed values: clicking cycles through them. */
    private static final Map<String, List<String>> CHOICES = Map.of(
            "vfx.style", List.of("custom", "vanilla"),
            "hud.style", List.of("compact", "full"));

    /** Every effect an ability can put on whoever it hits (powers.<name>.abilities.<slot>.effect). */
    private static final List<String> EFFECT_CHOICES = Arrays.stream(Status.values()).map(Enum::name).toList();

    /** Icons for the passive potion effects menu. */
    private static final Map<String, Material> EFFECT_ICONS = Map.ofEntries(
            Map.entry("SPEED", Material.SUGAR),
            Map.entry("HASTE", Material.GOLDEN_PICKAXE),
            Map.entry("STRENGTH", Material.BLAZE_POWDER),
            Map.entry("RESISTANCE", Material.IRON_CHESTPLATE),
            Map.entry("REGENERATION", Material.GHAST_TEAR),
            Map.entry("FIRE_RESISTANCE", Material.MAGMA_CREAM),
            Map.entry("NIGHT_VISION", Material.GOLDEN_CARROT),
            Map.entry("JUMP_BOOST", Material.RABBIT_FOOT),
            Map.entry("WATER_BREATHING", Material.PUFFERFISH),
            Map.entry("DOLPHINS_GRACE", Material.HEART_OF_THE_SEA),
            Map.entry("CONDUIT_POWER", Material.CONDUIT),
            Map.entry("SLOW_FALLING", Material.PHANTOM_MEMBRANE),
            Map.entry("INVISIBILITY", Material.FERMENTED_SPIDER_EYE),
            Map.entry("SATURATION", Material.COOKED_BEEF),
            Map.entry("LUCK", Material.EMERALD),
            Map.entry("HERO_OF_THE_VILLAGE", Material.BELL),
            Map.entry("GLOWING", Material.SPECTRAL_ARROW));

    /** The allowed values of a setting, or null if it can be anything. */
    private static List<String> choices(String full) {
        List<String> fixed = CHOICES.get(full);
        if (fixed != null) return fixed;
        String[] parts = full.split("\\.");
        if (parts.length == 5 && parts[0].equals("powers") && parts[2].equals("abilities") && parts[4].equals("effect")) {
            return EFFECT_CHOICES;
        }
        return null;
    }

    private static int indexOf(List<String> options, String value) {
        for (int i = 0; i < options.size(); i++) {
            if (options.get(i).equalsIgnoreCase(value)) return i;
        }
        return -1;
    }

    /**
     * Explanations for the settings config.yml has no comment on, so every setting in the menu says what it does.
     * (Every power's and every ability's settings are explained further down, in describe.)
     */
    private static final Map<String, String> GENERAL = Map.ofEntries(
            Map.entry("roll", "The power wheel: when it spins and which rolls are announced to the whole server."),
            Map.entry("damage", "How hard abilities hit, who they can hit, armor, and the protection against one-hit kills."),
            Map.entry("damage.affect-players", "On = abilities can hurt players."),
            Map.entry("damage.affect-mobs", "On = abilities can hurt mobs."),
            Map.entry("damage.protection.enabled", "Turns the whole protection against instant kills on or off."),
            Map.entry("damage.protection.burst-window-seconds", "How many seconds count as one burst of damage (see Burst Cap)."),
            Map.entry("damage.protection.burst-reduction", "How much ability damage over the burst cap is reduced. 0.7 = 70% less."),
            Map.entry("damage.protection.no-one-shot-above-percent", "Above this % health, a player can't be killed by a single hit."),
            Map.entry("damage.protection.leave-health", "The health a player is left with instead of dying to one hit (2 = 1 heart)."),
            Map.entry("damage.protection.adrenaline", "On = a burst of speed at low health to help players escape."),
            Map.entry("damage.protection.adrenaline-seconds", "How long the speed burst lasts."),
            Map.entry("damage.protection.adrenaline-cooldown-seconds", "How long before a player can get the speed burst again."),
            Map.entry("unlock.ability-2-kills", "Player kills needed to unlock ability 2, for powers whose unlock kills are \"default\"."),
            Map.entry("unlock.ultimate-kills", "Player kills needed to unlock the ultimate, for powers whose unlock kills are \"default\"."),
            Map.entry("cooldowns", "How long abilities take to recharge."),
            Map.entry("ultimates", "Every power's ultimate at once: how big it is and how far away you can cast it."),
            Map.entry("ultimates.radius-multiplier", "Makes every power's ultimate bigger or smaller at once. "
                    + "1.0 = normal, 2.0 = double the radius. Each ultimate's own radius is multiplied by this."),
            Map.entry("ultimates.range-multiplier", "Changes every power's ultimate range at once (1.0 = normal). "
                    + "For ultimates that happen around you it is how far away you can cast them; for StrikeDown "
                    + "it is how far its meteors reach."),
            Map.entry("effects.silence-seconds", "How long a silenced player can't use their powers."),
            Map.entry("passives", "Every power's always-on bonus: potion effects, no fall damage, rebirth and more."),
            Map.entry("controls", "The keys players use to cast abilities."),
            Map.entry("hud", "The cooldown bar above the hotbar."),
            Map.entry("vfx", "Visual effects: how many there are, which ones show, and the orbs that circle players."),
            Map.entry("vfx.ultimate-announce-radius", "How close players must be to see an ultimate announced, in blocks."),
            Map.entry("reroll-card.enabled", "Off = the Reverse Card can't be used or crafted."),
            Map.entry("powers", "One folder per power: on/off, roll chance, damage and cooldown multipliers, visual effects, unlock kills and every ability."));

    /** Icons for the big sections. */
    private static final Map<String, Material> SECTION_ICONS = Map.ofEntries(
            Map.entry("roll", Material.NETHER_STAR),
            Map.entry("rarity-weights", Material.GOLD_INGOT),
            Map.entry("unlock", Material.IRON_BARS),
            Map.entry("damage", Material.NETHERITE_SWORD),
            Map.entry("rarity-multipliers", Material.DIAMOND),
            Map.entry("protection", Material.SHIELD),
            Map.entry("cooldowns", Material.CLOCK),
            Map.entry("ultimates", Material.DRAGON_EGG),
            Map.entry("effects", Material.POTION),
            Map.entry("passives", Material.TOTEM_OF_UNDYING),
            Map.entry("controls", Material.LEVER),
            Map.entry("hud", Material.ITEM_FRAME),
            Map.entry("vfx", Material.FIREWORK_ROCKET),
            Map.entry("reroll-card", Material.PAPER),
            Map.entry("powers", Material.ENCHANTED_BOOK),
            Map.entry("abilities", Material.BLAZE_POWDER));

    private static int[] buildSlots() {
        int[] s = new int[28];
        int i = 0;
        for (int row = 1; row <= 4; row++) {
            for (int col = 1; col <= 7; col++) s[i++] = row * 9 + col;
        }
        return s;
    }

    private final MythicPowers plugin;
    private final Map<UUID, Pending> typing = new ConcurrentHashMap<>();

    public ConfigGui(MythicPowers plugin) {
        this.plugin = plugin;
    }

    private FileConfiguration cfg() {
        return plugin.getConfig();
    }

    // =====================================================================================
    //                              THE SETTINGS LIST (folders)
    // =====================================================================================

    /** Opens a folder of settings ("" = the main page with every section, worlds, players and reload). */
    public void open(Player p, String path, int page) {
        FileConfiguration cfg = cfg();
        if (path == null) path = "";
        ConfigurationSection sec = path.isEmpty() ? cfg : cfg.getConfigurationSection(path);
        if (sec == null) {
            path = "";
            sec = cfg;
        }
        List<String> keys = new ArrayList<>(sec.getKeys(false));
        keys.remove("config-version"); // internal upgrade marker, not a setting
        if (path.isEmpty()) {
            keys.add(PLAYERS);
            keys.add(RELOAD);
        }
        int pages = Math.max(1, (keys.size() + SLOTS.length - 1) / SLOTS.length);
        page = Math.max(0, Math.min(pages - 1, page));

        Holder h = new Holder(Screen.LIST, path, page, parent(path), 0);
        Inventory inv = menu(h, path.isEmpty() ? "MythicPowers Settings" : crumb(path),
                path.isEmpty() ? null : (parent(path).isEmpty() ? "Settings" : crumb(parent(path))));

        for (int i = 0; i < SLOTS.length; i++) {
            int index = page * SLOTS.length + i;
            if (index >= keys.size()) break;
            String key = keys.get(index);
            String full = key.startsWith("#") || path.isEmpty() ? key : path + "." + key;
            inv.setItem(SLOTS[i], item(full));
            h.slots.put(SLOTS[i], full);
        }

        inv.setItem(SLOT_HEADER, Items.item(Material.COMPARATOR,
                Component.text("⚙ " + (path.isEmpty() ? "MythicPowers Settings" : crumb(path)), GOLD).decoration(TextDecoration.BOLD, true),
                List.of(Component.text("Every change is saved to config.yml", NamedTextColor.GRAY),
                        Component.text("and works right away.", NamedTextColor.GRAY),
                        Component.empty(),
                        Component.text("Page " + (page + 1) + "/" + pages + " · " + keys.size() + " entries", NamedTextColor.DARK_GRAY)), true));
        if (page > 0) {
            inv.setItem(SLOT_PREV, Items.item(Material.ARROW, Component.text("← Previous page", NamedTextColor.YELLOW), List.of(), false));
        }
        if (page < pages - 1) {
            inv.setItem(SLOT_NEXT, Items.item(Material.ARROW, Component.text("Next page →", NamedTextColor.YELLOW), List.of(), false));
        }
        inv.setItem(SLOT_HELP, Items.item(Material.KNOWLEDGE_BOOK,
                Component.text("How to use", NamedTextColor.WHITE).decoration(TextDecoration.BOLD, true),
                List.of(
                        Component.text("Folders: ", NamedTextColor.YELLOW).append(Component.text("click to open", NamedTextColor.GRAY)),
                        Component.text("On/off: ", NamedTextColor.YELLOW).append(Component.text("click to switch", NamedTextColor.GRAY)),
                        Component.text("Numbers: ", NamedTextColor.YELLOW).append(Component.text("left +, right -", NamedTextColor.GRAY)),
                        Component.text("   shift+left: ", NamedTextColor.YELLOW).append(Component.text("number pad", NamedTextColor.GRAY)),
                        Component.text("Choices: ", NamedTextColor.YELLOW).append(Component.text("left next, right back", NamedTextColor.GRAY)),
                        Component.text("Lists: ", NamedTextColor.YELLOW).append(Component.text("click to open their menu", NamedTextColor.GRAY)),
                        Component.text("Names: ", NamedTextColor.YELLOW).append(Component.text("click and type in chat", NamedTextColor.GRAY)),
                        Component.text("Shift+right: ", NamedTextColor.YELLOW).append(Component.text("reset to the default", NamedTextColor.GRAY)),
                        Component.empty(),
                        Component.text("Damage is in HP: 2 = 1 heart.", NamedTextColor.DARK_GRAY),
                        Component.text("Durations are in ticks: 20 = 1 second.", NamedTextColor.DARK_GRAY)), false));
        p.openInventory(inv);
    }

    /** One entry of the settings list. */
    private ItemStack item(String full) {
        if (full.equals(PLAYERS)) {
            return Items.item(Material.PLAYER_HEAD, Component.text("👥 Players", GOLD).decoration(TextDecoration.BOLD, true),
                    List.of(Component.text("Give, reroll or remove a player's power,", NamedTextColor.GRAY),
                            Component.text("set their kills, reset their cooldowns", NamedTextColor.GRAY),
                            Component.text("and hand out Reverse Cards.", NamedTextColor.GRAY),
                            Component.empty(),
                            Component.text(Bukkit.getOnlinePlayers().size() + " online", NamedTextColor.DARK_GRAY),
                            Component.text("Click to open", NamedTextColor.YELLOW)), false);
        }
        if (full.equals(RELOAD)) {
            return Items.item(Material.WRITABLE_BOOK, Component.text("⟳ Reload config.yml", GOLD).decoration(TextDecoration.BOLD, true),
                    List.of(Component.text("Reads config.yml again, after you", NamedTextColor.GRAY),
                            Component.text("edited the file by hand.", NamedTextColor.GRAY),
                            Component.text("(Changes in this menu work right away.)", NamedTextColor.DARK_GRAY),
                            Component.empty(),
                            Component.text("Click to reload", NamedTextColor.YELLOW)), false);
        }
        if (full.equals(WORLDS)) {
            int off = plugin.powers().disabledWorlds().size();
            return Items.item(Material.GRASS_BLOCK, Component.text("🌍 Worlds", GOLD).decoration(TextDecoration.BOLD, true),
                    List.of(Component.text("Turn powers on or off in each world", NamedTextColor.GRAY),
                            Component.text("(Multiverse worlds too).", NamedTextColor.GRAY),
                            Component.empty(),
                            Component.text(off == 0 ? "Powers are on in every world" : "Powers are off in " + off + " world" + (off == 1 ? "" : "s"),
                                    NamedTextColor.DARK_GRAY),
                            Component.text("Click to open", NamedTextColor.YELLOW)), false);
        }

        FileConfiguration cfg = cfg();
        String key = last(full);
        Object v = cfg.get(full);
        List<Component> lore = new ArrayList<>();
        for (String c : comments(full)) lore.add(Component.text(c, NamedTextColor.DARK_GRAY));
        if (!lore.isEmpty()) lore.add(Component.empty());

        if (cfg.isConfigurationSection(full)) {
            ConfigurationSection sec = cfg.getConfigurationSection(full);
            int size = sec == null ? 0 : sec.getKeys(false).size();
            Power power = parent(full).equals("powers") ? Power.fromId(key) : null;
            if (power != null) {
                // a power's folder also says how likely it is to be rolled
                double total = 0;
                for (Power x : Power.values()) total += plugin.powers().weight(x);
                double w = plugin.powers().weight(power);
                if (w <= 0) {
                    lore.add(Component.text("✖ Can't be rolled", NamedTextColor.RED));
                } else {
                    double pct = total <= 0 ? 0 : w / total * 100.0;
                    lore.add(Component.text("Roll chance: ", NamedTextColor.GRAY).append(Component.text(
                            String.format(Locale.US, pct < 0.1 ? "%.3f%%" : "%.1f%%", pct)
                                    + "  (about 1 in " + Math.max(1, Math.round(total / w)) + ")", VALUE)));
                }
            }
            lore.add(Component.text(size + " settings inside", NamedTextColor.GRAY));
            lore.add(Component.empty());
            lore.add(Component.text("Click to open", NamedTextColor.YELLOW));
            return Items.item(sectionIcon(full), Component.text("📁 " + label(full), GOLD).decoration(TextDecoration.BOLD, true), lore, false);
        }

        Component name = Component.text(label(full), NamedTextColor.WHITE).decoration(TextDecoration.BOLD, true);
        if (full.endsWith(".passive.effects")) {
            lore.add(Component.text("Now:", NamedTextColor.GRAY));
            List<String> list = cfg.getStringList(full);
            if (list.isEmpty()) lore.add(Component.text("  (no potion effects)", NamedTextColor.DARK_GRAY));
            for (String s : list) {
                Passive.Buff b = Passive.parse(s);
                lore.add(Component.text("  • " + (b == null ? s : Passive.pretty(b)), VALUE));
            }
            lore.add(Component.empty());
            lore.add(Component.text("Click to pick the effects", NamedTextColor.YELLOW));
            addReset(lore, full);
            return Items.item(Material.BREWING_STAND, name, lore, false);
        }
        if (full.endsWith(".unlock-kills")) {
            Power power = Power.fromId(parent(full).substring("powers.".length()));
            if (power != null) {
                lore.add(Component.text(cfg.isList(full) ? "Now (its own numbers):" : "Now (from the Unlock section):", NamedTextColor.GRAY));
                for (int slot = 2; slot <= power.abilityCount(); slot++) {
                    lore.add(Component.text("  " + (power.isUltimate(slot) ? "Ultimate" : "Ability " + slot) + ": "
                            + plugin.powers().requiredKills(power, slot) + " kills", VALUE));
                }
            }
            lore.add(Component.empty());
            lore.add(Component.text("Click to change", NamedTextColor.YELLOW));
            addReset(lore, full);
            return Items.item(Material.SKELETON_SKULL, name, lore, false);
        }
        if (full.equals("roll.announce-rarities")) {
            lore.add(Component.text("Now:", NamedTextColor.GRAY));
            List<String> list = cfg.getStringList(full);
            if (list.isEmpty()) lore.add(Component.text("  (none)", NamedTextColor.DARK_GRAY));
            for (String s : list) lore.add(Component.text("  • " + s, VALUE));
            lore.add(Component.empty());
            lore.add(Component.text("Click to pick the rarities", NamedTextColor.YELLOW));
            addReset(lore, full);
            return Items.item(Material.BELL, name, lore, false);
        }
        if (v instanceof Boolean b) {
            lore.add(Component.text("Now: ", NamedTextColor.GRAY)
                    .append(b ? Component.text("ON", NamedTextColor.GREEN).decoration(TextDecoration.BOLD, true)
                            : Component.text("OFF", NamedTextColor.RED).decoration(TextDecoration.BOLD, true)));
            lore.add(Component.empty());
            lore.add(Component.text("Click to switch", NamedTextColor.YELLOW));
            addReset(lore, full);
            return Items.item(Heads.head(b ? Heads.ON : Heads.OFF), name, lore, false);
        }
        if (v instanceof Number n) {
            lore.add(Component.text("Now: ", NamedTextColor.GRAY).append(Component.text(fmt(n), VALUE).decoration(TextDecoration.BOLD, true))
                    .append(Component.text(hint(full, n), NamedTextColor.DARK_GRAY)));
            lore.add(Component.empty());
            String step = fmt(step(v));
            lore.add(Component.text("Left click: +" + step, NamedTextColor.YELLOW));
            lore.add(Component.text("Right click: -" + step, NamedTextColor.YELLOW));
            lore.add(Component.text("Shift+left click: number pad", NamedTextColor.YELLOW));
            addReset(lore, full);
            return Items.item(numberIcon(key), name, lore, false);
        }
        if (v instanceof List<?> list) {
            lore.add(Component.text("Now (" + list.size() + "):", NamedTextColor.GRAY));
            if (list.isEmpty()) lore.add(Component.text("  (empty)", NamedTextColor.DARK_GRAY));
            for (int i = 0; i < Math.min(8, list.size()); i++) {
                lore.add(Component.text("  • " + list.get(i), VALUE));
            }
            if (list.size() > 8) lore.add(Component.text("  … and " + (list.size() - 8) + " more", NamedTextColor.DARK_GRAY));
            lore.add(Component.empty());
            lore.add(Component.text("Click to type a new list", NamedTextColor.YELLOW));
            lore.add(Component.text("(separate items with commas)", NamedTextColor.DARK_GRAY));
            addReset(lore, full);
            return Items.item(Material.WRITABLE_BOOK, name, lore, false);
        }
        // text (or anything else)
        String s = String.valueOf(v);
        lore.add(Component.text("Now: ", NamedTextColor.GRAY).append(Component.text(s, VALUE).decoration(TextDecoration.BOLD, true)));
        lore.add(Component.empty());
        List<String> choices = choices(full);
        if (choices != null) {
            for (String line : Text.wrap("Options: " + String.join(", ", choices), 40)) {
                lore.add(Component.text(line, NamedTextColor.DARK_GRAY));
            }
            lore.add(Component.text("Left click: next · Right click: previous", NamedTextColor.YELLOW));
            lore.add(Component.text("Shift+left click: type it", NamedTextColor.YELLOW));
        } else {
            lore.add(Component.text("Click to type a new value in chat", NamedTextColor.YELLOW));
        }
        addReset(lore, full);
        return Items.item(Material.NAME_TAG, name, lore, false);
    }

    private void addReset(List<Component> lore, String full) {
        Object def = defaultOf(full);
        if (def != null) {
            lore.add(Component.text("Shift+right click: reset (" + shortValue(def) + ")", NamedTextColor.DARK_GRAY));
        }
    }

    private ItemStack sectionIcon(String full) {
        String parent = parent(full);
        String key = last(full);
        if (parent.equals("powers")) {
            Power p = Power.fromId(key);
            if (p != null) return Heads.of(p);
        }
        if (parent.endsWith(".abilities")) {
            Power p = Power.fromId(last(parent(parent)));
            try {
                int slot = Integer.parseInt(key);
                if (p != null && slot >= 1 && slot <= p.abilityCount()) return Heads.of(p.ability(slot).type());
            } catch (NumberFormatException ignored) {
                // not a slot number
            }
        }
        if (key.equals("passive") && parent.startsWith("powers.")) return Heads.head(Heads.PASSIVE);
        return new ItemStack(SECTION_ICONS.getOrDefault(key, Material.CHEST));
    }

    private static Material numberIcon(String key) {
        String k = key.toLowerCase(Locale.ROOT);
        if (k.contains("damage") || k.contains("per-hit") || k.contains("burst")) return Material.IRON_SWORD;
        if (k.contains("cooldown") || k.contains("seconds") || k.contains("ticks") || k.contains("duration")) return Material.CLOCK;
        if (k.contains("radius") || k.contains("range")) return Material.SPYGLASS;
        if (k.contains("weight")) return Material.GOLD_NUGGET;
        if (k.contains("intensity") || k.contains("particle") || k.contains("spark")) return Material.GLOWSTONE_DUST;
        if (k.contains("kills")) return Material.SKELETON_SKULL;
        if (k.contains("percent") || k.contains("health") || k.contains("hearts")) return Material.GLISTERING_MELON_SLICE;
        if (k.contains("multiplier") || k.contains("reduction") || k.contains("bypass")) return Material.REPEATER;
        return Material.COMPARATOR;
    }

    /** Extra explanation after a number, e.g. "6.0 (3❤)" for damage or "60 (3s)" for ticks. */
    private static String hint(String full, Number n) {
        String k = last(full).toLowerCase(Locale.ROOT);
        if (k.equals("damage") || k.equals("max-per-hit") || k.equals("burst-cap") || k.equals("leave-health")) {
            return "  (" + Text.hearts(n.doubleValue()) + ")";
        }
        String seconds = "  (" + Text.num(n.doubleValue() / 20.0) + "s)";
        if (k.equals("duration")) {
            // an ability's duration is a time for most types, but a count (missiles, targets, waves...) for others
            AbilitySpec a = abilityAt(full);
            if (a == null) return "  (" + Text.num(n.doubleValue() / 20.0) + "s if it's a time)";
            Archetype.Extra x = a.type().extra();
            return x == Archetype.Extra.TIME || x == Archetype.Extra.DELAY || x == Archetype.Extra.LOOKBACK ? seconds : "";
        }
        if (k.endsWith("-ticks")) return seconds;
        if (k.equals("cooldown") || k.endsWith("-seconds")) return "  seconds";
        if (k.equals("radius") || k.equals("range")) return "  blocks";
        return "";
    }

    // =====================================================================================
    //                                       CLICKS
    // =====================================================================================

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof Holder h)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p)) return;
        if (e.getClickedInventory() != e.getView().getTopInventory()) return;
        if (!p.hasPermission(ADMIN)) {
            later(p::closeInventory);
            return;
        }
        int slot = e.getRawSlot();
        ClickType click = e.getClick();
        if (slot == SLOT_CLOSE) {
            later(p::closeInventory);
            return;
        }
        if (slot == SLOT_BACK) {
            if (h.screen != Screen.LIST) {
                click(p);
                later(() -> open(p, h.back, h.backPage));
            } else if (!h.path.isEmpty()) {
                click(p);
                later(() -> open(p, parent(h.path), 0));
            }
            return;
        }
        if (h.screen == Screen.LIST && slot == SLOT_PREV) {
            later(() -> open(p, h.path, h.page - 1));
            return;
        }
        if (h.screen == Screen.LIST && slot == SLOT_NEXT) {
            later(() -> open(p, h.path, h.page + 1));
            return;
        }
        String action = h.slots.get(slot);
        if (action == null) return;
        switch (h.screen) {
            case LIST -> handle(p, h, action, click);
            case NUMBER -> numberClick(p, h, action);
            case RARITIES -> rarityClick(p, h, action);
            case EFFECTS -> effectClick(p, h, action, click);
            case UNLOCK -> unlockClick(p, h, action, click);
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Holder) e.setCancelled(true);
    }

    /** A click on an entry of the settings list. */
    private void handle(Player p, Holder h, String full, ClickType click) {
        Runnable here = () -> open(p, h.path, h.page);
        if (full.equals(PLAYERS)) {
            click(p);
            later(() -> plugin.adminGui().openPlayers(p, 0));
            return;
        }
        if (full.equals(WORLDS)) {
            click(p);
            later(() -> plugin.adminGui().openWorlds(p, 0));
            return;
        }
        if (full.equals(RELOAD)) {
            if (plugin.reloadAll()) {
                p.sendMessage(Text.msg("config.yml reloaded.", NamedTextColor.GREEN));
                p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 0.6f, 1.6f);
            } else {
                p.sendMessage(Text.msg("config.yml has a mistake and can't be read (the console says where). "
                        + "Nothing was reloaded and the file was not changed.", NamedTextColor.RED));
                p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.7f, 0.5f);
            }
            later(here);
            return;
        }
        FileConfiguration cfg = cfg();
        if (cfg.isConfigurationSection(full)) {
            click(p);
            later(() -> open(p, full, 0));
            return;
        }
        if (click == ClickType.SHIFT_RIGHT) {
            resetTo(p, full, here);
            return;
        }
        // lists get their own click menus
        if (full.endsWith(".passive.effects")) {
            click(p);
            later(() -> openEffects(p, full, h.path, h.page));
            return;
        }
        if (full.endsWith(".unlock-kills")) {
            click(p);
            later(() -> openUnlock(p, full, h.path, h.page));
            return;
        }
        if (full.equals("roll.announce-rarities")) {
            click(p);
            later(() -> openRarities(p, full, h.path, h.page));
            return;
        }
        Object v = cfg.get(full);
        if (v instanceof Boolean b) {
            apply(p, full, !b, here);
        } else if (v instanceof Number n) {
            if (click == ClickType.SHIFT_LEFT) {
                click(p);
                later(() -> openNumber(p, full, h.path, h.page));
                return;
            }
            int dir = click.isRightClick() ? -1 : 1;
            apply(p, full, clampNumber(full, v, n.doubleValue() + dir * step(v).doubleValue()), here);
        } else if (v instanceof String s && choices(full) != null) {
            if (click == ClickType.SHIFT_LEFT) {
                askSetting(p, full, here);
                return;
            }
            List<String> options = choices(full);
            int i = Math.max(0, indexOf(options, s));
            int next = Math.floorMod(i + (click.isRightClick() ? -1 : 1), options.size());
            apply(p, full, options.get(next), here);
        } else {
            askSetting(p, full, here);
        }
    }

    private static boolean isWhole(Object v) {
        return v instanceof Integer || v instanceof Long || v instanceof Short || v instanceof Byte;
    }

    /** How much one click changes a number. */
    private static Number step(Object v) {
        if (isWhole(v)) return 1;
        double a = Math.abs(((Number) v).doubleValue());
        if (a >= 10) return 1.0;
        if (a >= 2) return 0.5;
        return 0.1;
    }

    /** A new value for a number setting: rounded, never below its minimum, and whole if the setting is whole. */
    private static Object clampNumber(String full, Object old, double next) {
        double min = last(full).equals("roll-weight") ? -1 : 0;
        next = Math.max(min, Math.round(next * 100.0) / 100.0);
        return isWhole(old) ? (Object) (int) Math.round(next) : (Object) next;
    }

    // =====================================================================================
    //                                   THE NUMBER PAD
    // =====================================================================================

    /** Big and small steps, reset and "type an exact number" for one number setting. */
    private void openNumber(Player p, String full, String back, int backPage) {
        Object v = cfg().get(full);
        if (!(v instanceof Number n)) {
            open(p, back, backPage);
            return;
        }
        boolean whole = isWhole(v);
        Holder h = new Holder(Screen.NUMBER, full, 0, back, backPage);
        Inventory inv = menu(h, label(full), back.isEmpty() ? "Settings" : crumb(back));
        inv.setItem(SLOT_HEADER, infoItem(full, List.of()));

        double[] steps = whole ? new double[]{1, 10, 100} : new double[]{0.1, 1, 10};
        int[] minus = {21, 20, 19};
        int[] plus = {23, 24, 25};
        for (int i = 0; i < 3; i++) {
            setButton(inv, h, minus[i], "add:" + (-steps[i]), stepButton(-steps[i], whole));
            setButton(inv, h, plus[i], "add:" + steps[i], stepButton(steps[i], whole));
        }
        if (!whole) {
            setButton(inv, h, 30, "add:-0.01", stepButton(-0.01, false));
            setButton(inv, h, 32, "add:0.01", stepButton(0.01, false));
        }
        setButton(inv, h, SLOT_VALUE, "type", Items.item(numberIcon(last(full)),
                Component.text(fmt(n), VALUE).decoration(TextDecoration.BOLD, true),
                List.of(Component.text("Now" + hint(full, n), NamedTextColor.GRAY),
                        Component.empty(),
                        Component.text("Click to type an exact number", NamedTextColor.YELLOW)), true));
        Object def = defaultOf(full);
        if (def != null) {
            setButton(inv, h, SLOT_RESET, "reset", Items.item(Material.HONEY_BOTTLE,
                    Component.text("↺ Reset to the default", NamedTextColor.YELLOW).decoration(TextDecoration.BOLD, true),
                    List.of(Component.text("Default: " + shortValue(def), NamedTextColor.GRAY)), false));
        }
        setButton(inv, h, SLOT_EXTRA, "type", Items.item(Material.NAME_TAG,
                Component.text("⌨ Type an exact number", NamedTextColor.YELLOW).decoration(TextDecoration.BOLD, true),
                List.of(Component.text("Type it in chat, like 2.5", NamedTextColor.GRAY)), false));
        p.openInventory(inv);
    }

    private static ItemStack stepButton(double delta, boolean whole) {
        boolean add = delta > 0;
        double a = Math.abs(delta);
        String amount = whole ? String.valueOf(Math.round(a)) : fmt(a);
        return Items.item(add ? Material.LIME_CONCRETE : Material.RED_CONCRETE,
                Component.text((add ? "+" : "-") + amount, add ? NamedTextColor.GREEN : NamedTextColor.RED).decoration(TextDecoration.BOLD, true),
                List.of(Component.text("Click to " + (add ? "add " : "take away ") + amount, NamedTextColor.GRAY)), false);
    }

    private void numberClick(Player p, Holder h, String action) {
        String full = h.path;
        Runnable again = () -> openNumber(p, full, h.back, h.backPage);
        if (action.equals("reset")) {
            resetTo(p, full, again);
        } else if (action.equals("type")) {
            askSetting(p, full, again);
        } else if (action.startsWith("add:")) {
            Object v = cfg().get(full);
            if (!(v instanceof Number n)) {
                later(() -> open(p, h.back, h.backPage));
                return;
            }
            double delta = Double.parseDouble(action.substring(4));
            apply(p, full, clampNumber(full, v, n.doubleValue() + delta), again);
        }
    }

    // =====================================================================================
    //                         ROLLS ANNOUNCED TO EVERYONE (roll.announce-rarities)
    // =====================================================================================

    private void openRarities(Player p, String full, String back, int backPage) {
        Holder h = new Holder(Screen.RARITIES, full, 0, back, backPage);
        Inventory inv = menu(h, label(full), back.isEmpty() ? "Settings" : crumb(back));
        inv.setItem(SLOT_HEADER, infoItem(full, List.of(Component.text("Click a rarity to switch it.", NamedTextColor.YELLOW))));
        List<String> now = cfg().getStringList(full);
        Rarity[] all = Rarity.values();
        for (int i = 0; i < all.length; i++) {
            Rarity r = all[all.length - 1 - i];
            boolean on = contains(now, r.name());
            setButton(inv, h, 20 + i, "rarity:" + r.name(), Items.item(r.pane(), r.display(),
                    List.of(Component.text("Announced to everyone: ", NamedTextColor.GRAY)
                                    .append(on ? Component.text("YES", NamedTextColor.GREEN).decoration(TextDecoration.BOLD, true)
                                            : Component.text("NO", NamedTextColor.RED).decoration(TextDecoration.BOLD, true)),
                            Component.empty(),
                            Component.text("Click to switch", NamedTextColor.YELLOW)), on));
        }
        addResetButton(inv, h, full);
        p.openInventory(inv);
    }

    private void rarityClick(Player p, Holder h, String action) {
        String full = h.path;
        Runnable again = () -> openRarities(p, full, h.back, h.backPage);
        if (action.equals("reset")) {
            resetTo(p, full, again);
            return;
        }
        if (!action.startsWith("rarity:")) return;
        String picked = action.substring(7);
        List<String> now = cfg().getStringList(full);
        List<String> out = new ArrayList<>();
        for (Rarity r : Rarity.values()) {
            boolean on = contains(now, r.name());
            if (r.name().equals(picked)) on = !on;
            if (on) out.add(r.name());
        }
        apply(p, full, out, again);
    }

    private static boolean contains(List<String> list, String value) {
        for (String s : list) {
            if (s.equalsIgnoreCase(value)) return true;
        }
        return false;
    }

    // =====================================================================================
    //                    A POWER'S PASSIVE POTION EFFECTS (powers.<id>.passive.effects)
    // =====================================================================================

    private void openEffects(Player p, String full, String back, int backPage) {
        Holder h = new Holder(Screen.EFFECTS, full, 0, back, backPage);
        Inventory inv = menu(h, label(full), back.isEmpty() ? "Settings" : crumb(back));
        inv.setItem(SLOT_HEADER, infoItem(full, List.of(
                Component.text("Left click: +1 level", NamedTextColor.YELLOW),
                Component.text("Right click: -1 level (0 = off)", NamedTextColor.YELLOW),
                Component.text("Specials like no fall damage stay as they are.", NamedTextColor.DARK_GRAY))));
        Map<String, Integer> levels = effectLevels(full);
        int i = 0;
        for (String name : Passive.effectNames()) {
            if (i >= SLOTS.length) break;
            setButton(inv, h, SLOTS[i++], "effect:" + name, effectItem(name, levels.getOrDefault(name, 0)));
        }
        addResetButton(inv, h, full);
        setButton(inv, h, SLOT_EXTRA, "clear", Items.item(Material.MILK_BUCKET,
                Component.text("✖ No potion effects", NamedTextColor.RED).decoration(TextDecoration.BOLD, true),
                List.of(Component.text("Takes every effect away from this passive.", NamedTextColor.GRAY)), false));
        p.openInventory(inv);
    }

    private ItemStack effectItem(String name, int level) {
        Passive.Buff any = Passive.parse(name);
        String shown = level > 0 && any != null ? Passive.pretty(new Passive.Buff(any.type(), level - 1)) : titleCase(name);
        ItemStack it = Items.item(EFFECT_ICONS.getOrDefault(name, Material.POTION),
                Component.text(shown, level > 0 ? NamedTextColor.GREEN : NamedTextColor.GRAY).decoration(TextDecoration.BOLD, true),
                List.of(Component.text(level > 0 ? "Level " + level : "Off", level > 0 ? VALUE : NamedTextColor.DARK_GRAY),
                        Component.empty(),
                        Component.text("Left click: +1 level", NamedTextColor.YELLOW),
                        Component.text("Right click: -1 level", NamedTextColor.YELLOW)), level > 0);
        if (level > 1) it.setAmount(Math.min(64, level));
        return it;
    }

    /** SPEED -> 2 for "SPEED 2", in the order config.yml lists them. */
    private Map<String, Integer> effectLevels(String full) {
        Map<String, Integer> out = new LinkedHashMap<>();
        for (String s : cfg().getStringList(full)) {
            Passive.Buff b = Passive.parse(s);
            if (b != null) out.put(Passive.name(b.type()), b.amplifier() + 1);
        }
        return out;
    }

    private void effectClick(Player p, Holder h, String action, ClickType click) {
        String full = h.path;
        Runnable again = () -> openEffects(p, full, h.back, h.backPage);
        if (action.equals("reset")) {
            resetTo(p, full, again);
            return;
        }
        if (action.equals("clear")) {
            apply(p, full, new ArrayList<String>(), again);
            return;
        }
        if (!action.startsWith("effect:")) return;
        String name = action.substring(7);
        Map<String, Integer> levels = effectLevels(full);
        int level = levels.getOrDefault(name, 0) + (click.isRightClick() ? -1 : 1);
        levels.put(name, Math.max(0, Math.min(10, level)));
        List<String> out = new ArrayList<>();
        for (String n : Passive.effectNames()) {
            int l = levels.getOrDefault(n, 0);
            if (l > 0) out.add(n + " " + l);
        }
        apply(p, full, out, again);
    }

    // =====================================================================================
    //                         KILLS NEEDED PER ABILITY (powers.<id>.unlock-kills)
    // =====================================================================================

    private void openUnlock(Player p, String full, String back, int backPage) {
        Power power = powerOf(full);
        if (power == null) {
            open(p, back, backPage);
            return;
        }
        Holder h = new Holder(Screen.UNLOCK, full, 0, back, backPage);
        Inventory inv = menu(h, label(full), back.isEmpty() ? "Settings" : crumb(back));
        inv.setItem(SLOT_HEADER, infoItem(full, List.of(
                Component.text(cfg().isList(full) ? "Uses its own numbers" : "Uses the Unlock section's numbers", VALUE),
                Component.text("Left click +1 · Right click -1", NamedTextColor.YELLOW),
                Component.text("Shift+click: +5 / -5", NamedTextColor.YELLOW))));
        int[] where = power.abilityCount() >= 5 ? new int[]{20, 21, 22, 23, 24} : new int[]{20, 22, 24};
        for (int slot = 1; slot <= power.abilityCount() && slot <= where.length; slot++) {
            AbilitySpec a = plugin.powers().spec(power, slot);
            Component name = Component.text((power.isUltimate(slot) ? "Ultimate: " : "Ability " + slot + ": ") + a.name(),
                    power.theme().text()).decoration(TextDecoration.BOLD, true);
            if (slot == 1) {
                inv.setItem(where[0], Items.item(Heads.of(a.type()), name,
                        List.of(Component.text("Always unlocked", NamedTextColor.GREEN)), false));
                continue;
            }
            int need = plugin.powers().requiredKills(power, slot);
            setButton(inv, h, where[slot - 1], "kill:" + slot, Items.item(Heads.of(a.type()), name,
                    List.of(Component.text("Kills needed: ", NamedTextColor.GRAY).append(Component.text(need, VALUE).decoration(TextDecoration.BOLD, true)),
                            Component.empty(),
                            Component.text("Left click: +1 · Right click: -1", NamedTextColor.YELLOW),
                            Component.text("Shift+click: +5 / -5", NamedTextColor.YELLOW)), false));
        }
        addResetButton(inv, h, full);
        setButton(inv, h, SLOT_EXTRA, "default", Items.item(Material.BOOK,
                Component.text("Use the Unlock section", NamedTextColor.YELLOW).decoration(TextDecoration.BOLD, true),
                List.of(Component.text("Ability 2 and the ultimate then use", NamedTextColor.GRAY),
                        Component.text("Unlock › Ability 2 Kills / Ultimate Kills.", NamedTextColor.GRAY)), false));
        p.openInventory(inv);
    }

    private void unlockClick(Player p, Holder h, String action, ClickType click) {
        String full = h.path;
        Runnable again = () -> openUnlock(p, full, h.back, h.backPage);
        Power power = powerOf(full);
        if (power == null) return;
        if (action.equals("reset")) {
            resetTo(p, full, again);
            return;
        }
        if (action.equals("default")) {
            apply(p, full, "default", again);
            return;
        }
        if (!action.startsWith("kill:")) return;
        int slot = Integer.parseInt(action.substring(5));
        // start from what is in use right now (its own list or the Unlock section), one number per ability
        List<Integer> kills = new ArrayList<>();
        for (int s = 1; s <= power.abilityCount(); s++) kills.add(s == 1 ? 0 : plugin.powers().requiredKills(power, s));
        int delta = (click.isShiftClick() ? 5 : 1) * (click.isRightClick() ? -1 : 1);
        kills.set(slot - 1, Math.max(0, kills.get(slot - 1) + delta));
        apply(p, full, kills, again);
    }

    /** powers.void.unlock-kills -> Void. */
    private static Power powerOf(String full) {
        String[] parts = full.split("\\.");
        return parts.length >= 2 && parts[0].equals("powers") ? Power.fromId(parts[1]) : null;
    }

    // =====================================================================================
    //                                  TYPING IN CHAT
    // =====================================================================================

    /**
     * Asks the player to type something in chat (only for what clicks can't do: names, exact numbers, world names).
     * The handler gets the text on the main thread; back reopens the menu after "cancel".
     */
    public void prompt(Player p, List<Component> lines, Consumer<String> handler, Runnable back) {
        typing.put(p.getUniqueId(), new Pending(handler, back));
        later(p::closeInventory);
        p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 0.6f, 1.2f);
        for (Component line : lines) p.sendMessage(line);
        p.sendMessage(Component.text("  Type ", NamedTextColor.GRAY).append(Component.text("cancel", NamedTextColor.RED))
                .append(Component.text(" to go back without changing anything.", NamedTextColor.GRAY)));
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncChatEvent e) {
        Pending pd = typing.remove(e.getPlayer().getUniqueId());
        if (pd == null) return;
        e.setCancelled(true);
        String text = PlainTextComponentSerializer.plainText().serialize(e.message()).trim();
        Player p = e.getPlayer();
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!p.isOnline()) return;
            if (text.isEmpty() || text.equalsIgnoreCase("cancel")) {
                p.sendMessage(Text.msg("Nothing was changed.", NamedTextColor.GRAY));
                pd.back().run();
                return;
            }
            pd.handler().accept(text);
        });
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        typing.remove(e.getPlayer().getUniqueId());
    }

    /** Type a new value for one setting. */
    private void askSetting(Player p, String full, Runnable back) {
        Object v = cfg().get(full);
        List<Component> lines = new ArrayList<>();
        lines.add(Text.msg(Component.text("Type the new value for ", NamedTextColor.GRAY)
                .append(Component.text(label(full), NamedTextColor.WHITE).decoration(TextDecoration.BOLD, true))
                .append(Component.text(" in chat.", NamedTextColor.GRAY))));
        lines.add(Component.text("  Now: ", NamedTextColor.GRAY).append(Component.text(shortValue(v), VALUE)));
        List<String> choices = choices(full);
        if (choices != null) {
            lines.add(Component.text("  Options: ", NamedTextColor.GRAY).append(Component.text(String.join(", ", choices), NamedTextColor.YELLOW)));
        } else if (v instanceof Number) {
            lines.add(Component.text("  A number, like 2.5", NamedTextColor.GRAY));
        } else if (v instanceof List<?>) {
            lines.add(Component.text("  Separate items with commas, e.g. ", NamedTextColor.GRAY)
                    .append(Component.text("world_nether, lobby", NamedTextColor.YELLOW)));
        } else if (full.equals("reroll-card.material")) {
            lines.add(Component.text("  An item name, like ", NamedTextColor.GRAY).append(Component.text("PAPER", NamedTextColor.YELLOW))
                    .append(Component.text(" or ", NamedTextColor.GRAY)).append(Component.text("NAME_TAG", NamedTextColor.YELLOW)));
        }
        prompt(p, lines, text -> typedSetting(p, full, text, back), back);
    }

    private void typedSetting(Player p, String full, String text, Runnable back) {
        Object old = cfg().get(full);
        Object value;
        try {
            List<String> choices = choices(full);
            if (choices != null) {
                int i = indexOf(choices, text.trim());
                if (i < 0) throw new IllegalArgumentException("Use one of: " + String.join(", ", choices));
                value = choices.get(i);
            } else if (old instanceof Number) {
                double d = Double.parseDouble(text.replace(",", "."));
                double min = last(full).equals("roll-weight") ? -1 : 0;
                if (Double.isNaN(d) || Double.isInfinite(d) || d < min) throw new NumberFormatException();
                value = isWhole(old) && !text.contains(".") && !text.contains(",") ? (Object) (int) Math.round(d) : (Object) d;
            } else if (old instanceof List<?>) {
                value = parseList(text);
            } else if (full.equals("reroll-card.material")) {
                Material m = Material.matchMaterial(text);
                if (m == null || !m.isItem() || m.isAir()) throw new IllegalArgumentException("Unknown item: " + text);
                value = m.name();
            } else {
                value = text;
            }
        } catch (NumberFormatException ex) {
            p.sendMessage(Text.msg("That's not a valid number" + (last(full).equals("roll-weight") ? " (use -1 or more)." : " (use 0 or more)."), NamedTextColor.RED));
            p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.7f, 0.5f);
            back.run();
            return;
        } catch (IllegalArgumentException ex) {
            p.sendMessage(Text.msg(String.valueOf(ex.getMessage()), NamedTextColor.RED));
            p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.7f, 0.5f);
            back.run();
            return;
        }
        apply(p, full, value, back);
    }

    /** "a, b, c" -> a list. All whole numbers -> a number list. */
    private static List<Object> parseList(String text) {
        List<String> parts = new ArrayList<>();
        boolean allNumbers = true;
        for (String part : text.split(",")) {
            String t = part.trim();
            if (t.isEmpty()) continue;
            parts.add(t);
            try {
                Integer.parseInt(t);
            } catch (NumberFormatException ex) {
                allNumbers = false;
            }
        }
        List<Object> out = new ArrayList<>();
        for (String t : parts) out.add(allNumbers ? (Object) Integer.parseInt(t) : t);
        return out;
    }

    // =====================================================================================
    //                                       SAVING
    // =====================================================================================

    /** Saves one setting, applies it (like /power reload) and reopens the menu. */
    private void apply(Player p, String full, Object value, Runnable reopen) {
        cfg().set(full, value);
        plugin.saveConfig();
        plugin.reloadAll();
        p.sendMessage(Text.msg(Component.text(label(full), NamedTextColor.WHITE)
                .append(Component.text(" → ", NamedTextColor.DARK_GRAY))
                .append(Component.text(shortValue(value), VALUE))));
        plugin.warnIfUnsaved(p);
        p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 0.6f, 1.6f);
        plugin.getLogger().info(p.getName() + " changed " + full + " to " + shortValue(value));
        later(reopen);
    }

    private void resetTo(Player p, String full, Runnable reopen) {
        Object def = defaultOf(full);
        if (def == null) {
            p.sendMessage(Text.msg("This setting has no default value.", NamedTextColor.RED));
            return;
        }
        apply(p, full, def, reopen);
    }

    // =====================================================================================
    //                                      HELPERS
    // =====================================================================================

    /** A fresh menu with the purple frame, Close, and (if backTo isn't null) a Back button. */
    private Inventory menu(Holder h, String title, String backTo) {
        if (title.length() > 30) title = "…" + title.substring(title.length() - 29);
        Inventory inv = Bukkit.createInventory(h, 54,
                Component.text("⚙ ", GOLD).append(Component.text(title, Text.BRAND).decoration(TextDecoration.BOLD, true)));
        h.inventory = inv;
        ItemStack dark = Items.pane(Material.BLACK_STAINED_GLASS_PANE);
        ItemStack edge = Items.pane(Material.PURPLE_STAINED_GLASS_PANE);
        for (int i = 0; i < inv.getSize(); i++) {
            int row = i / 9, col = i % 9;
            inv.setItem(i, row == 0 || row == 5 || col == 0 || col == 8 ? edge : dark);
        }
        if (backTo != null) {
            inv.setItem(SLOT_BACK, Items.item(Heads.head(Heads.BACK),
                    Component.text("← Back", NamedTextColor.YELLOW).decoration(TextDecoration.BOLD, true),
                    List.of(Component.text("to " + backTo, NamedTextColor.GRAY)), false));
        }
        inv.setItem(SLOT_CLOSE, Items.item(Heads.head(Heads.CLOSE),
                Component.text("Close", NamedTextColor.RED).decoration(TextDecoration.BOLD, true), List.of(), false));
        return inv;
    }

    private static void setButton(Inventory inv, Holder h, int slot, String action, ItemStack item) {
        inv.setItem(slot, item);
        h.slots.put(slot, action);
    }

    private void addResetButton(Inventory inv, Holder h, String full) {
        Object def = defaultOf(full);
        if (def == null) return;
        setButton(inv, h, SLOT_RESET, "reset", Items.item(Material.HONEY_BOTTLE,
                Component.text("↺ Reset to the default", NamedTextColor.YELLOW).decoration(TextDecoration.BOLD, true),
                List.of(Component.text("Default: " + shortValue(def), NamedTextColor.GRAY)), false));
    }

    /** The item at the top of an editor: the setting's name and what it does. */
    private ItemStack infoItem(String full, List<Component> extra) {
        List<Component> lore = new ArrayList<>();
        for (String c : comments(full)) lore.add(Component.text(c, NamedTextColor.GRAY));
        if (!extra.isEmpty()) {
            if (!lore.isEmpty()) lore.add(Component.empty());
            lore.addAll(extra);
        }
        return Items.item(Material.COMPARATOR, Component.text("⚙ " + label(full), GOLD).decoration(TextDecoration.BOLD, true), lore, true);
    }

    private Object defaultOf(String full) {
        Configuration defaults = cfg().getDefaults();
        if (defaults == null || defaults.isConfigurationSection(full)) return null;
        return defaults.get(full);
    }

    /**
     * What a setting does: its comment in the server's config.yml, else the comment in the plugin's own config.yml
     * (settings added by an update have no comment in an older file), else a built-in explanation.
     */
    private List<String> comments(String full) {
        List<String> raw = new ArrayList<>();
        try {
            raw.addAll(cfg().getComments(full));
            raw.addAll(cfg().getInlineComments(full));
            Configuration defaults = cfg().getDefaults();
            if (blank(raw) && defaults != null) {
                raw.addAll(defaults.getComments(full));
                raw.addAll(defaults.getInlineComments(full));
            }
        } catch (RuntimeException ignored) {
            // comments are only a bonus
        }
        if (blank(raw)) raw.addAll(describe(full));
        List<String> out = new ArrayList<>();
        for (String c : raw) {
            if (c != null && !c.isBlank()) out.addAll(Text.wrap(c.trim(), 40));
        }
        if (out.size() > 12) {
            out = new ArrayList<>(out.subList(0, 12));
            out.add("…");
        }
        return out;
    }

    private static boolean blank(List<String> lines) {
        for (String s : lines) {
            if (s != null && !s.isBlank()) return false;
        }
        return true;
    }

    /** Built-in explanations: general settings without a comment, every power, every ability and their settings. */
    private List<String> describe(String full) {
        String general = GENERAL.get(full);
        if (general != null) return List.of(general);
        String[] parts = full.split("\\.");
        String key = last(full);
        String parent = parent(full);

        Rarity rarity = rarity(key);
        if (rarity != null && parent.equals("rarity-weights")) {
            return List.of("How likely each " + rarity.label() + " power is on the wheel (higher = more common). "
                    + "A power's own roll weight overrides this.");
        }
        if (rarity != null && parent.equals("damage.rarity-multipliers")) {
            return List.of("The damage of every " + rarity.label() + " power is multiplied by this.");
        }
        if (parent.equals("effects")) {
            // slow-seconds, slow-level, knockup-strength...: the effect is the part before the last dash
            int dash = key.lastIndexOf('-');
            Status status = dash > 0 ? PowerManager.status(key.substring(0, dash), null) : null;
            if (status != null) {
                String label = status.label();
                if (key.endsWith("-seconds")) return List.of("How long " + label + " lasts on whoever an ability hits, in seconds.");
                if (key.endsWith("-level")) return List.of("How strong " + label + " is: 1 = level I, 2 = level II.");
                if (key.endsWith("-strength")) return List.of("How hard " + label + " throws enemies. Higher = further.");
            }
        }
        if (parts.length < 2 || !parts[0].equals("powers")) return List.of();
        Power power = Power.fromId(parts[1]);
        if (power == null) return List.of();

        if (parts.length == 2) {
            return List.of(power.rarity().starString() + " " + power.rarity().label() + " · " + power.abilityCount() + " abilities",
                    "Passive: " + power.passive().name() + ". " + plugin.powers().passiveDescription(power));
        }
        if (parts.length == 3) {
            return switch (key) {
                case "enabled" -> List.of("Off = nobody can roll this power anymore.");
                case "roll-weight" -> List.of("How likely this power is on the wheel. -1 = use its rarity's weight "
                        + "(Rarity Weights), 0 = never, higher = more common.");
                case "damage-multiplier" -> List.of("Multiplies the damage of all this power's abilities. 1.0 = normal, 2.0 = double.");
                case "cooldown-multiplier" -> List.of("Multiplies all this power's cooldowns. 0.5 = half as long.");
                case "vfx-intensity" -> List.of("How many visual effects this power makes. 1.0 = normal. "
                        + "It is multiplied by the global Vfx Intensity and capped at 10.");
                case "unlock-kills" -> List.of("Player kills needed for each ability. "
                        + "\"default\" = use the Unlock section.");
                case "abilities" -> List.of("Every ability: on/off, name, damage, cooldown, radius, range, duration and the effect it puts on enemies.");
                case "passive" -> List.of("Passive: " + power.passive().name() + ". " + plugin.powers().passiveDescription(power),
                        "Turn it off or change its potion effects here.");
                default -> List.of();
            };
        }
        if (parts.length == 4 && parts[2].equals("passive")) {
            List<String> defaults = new ArrayList<>();
            for (Passive.Buff b : power.passive().buffs()) defaults.add(Passive.format(b));
            return switch (key) {
                case "enabled" -> List.of("Off = this power has no passive at all: no potion effects and no special "
                        + "bonus like no fall damage or rebirth.");
                case "effects" -> List.of("Permanent potion effects (2 = level II).",
                        "Default: " + (defaults.isEmpty() ? "none" : String.join(", ", defaults)) + ".");
                default -> List.of();
            };
        }
        AbilitySpec a = parts.length >= 4 && parts[2].equals("abilities") ? abilityAt(power, parts[3]) : null;
        if (a == null) return List.of();
        if (parts.length == 4) {
            return List.of("Type: " + a.type().label(), a.description());
        }
        String help = switch (key) {
            case "enabled" -> "Off = nobody can use this ability. Casting it just says it's turned off.";
            case "effect" -> "What it does to whoever it hits (default: " + a.status().name() + "). "
                    + "How long and how strong each effect is, is set in the Effects section.";
            case "name" -> "The name shown in menus, on the HUD and in death messages.";
            case "damage" -> "Damage in HP (2 = 1 heart), " + a.type().damageLabel()
                    + ". The power's damage multiplier and its rarity are applied on top.";
            case "cooldown" -> "Seconds before it can be used again.";
            case "radius" -> radiusHelp(a.type());
            case "range" -> rangeHelp(a.type());
            case "duration" -> durationHelp(a.type());
            default -> "";
        };
        return help.isEmpty() ? List.of() : List.of(help);
    }

    private static String radiusHelp(Archetype type) {
        return switch (type) {
            case CHAIN -> "How far the bolt can jump from one enemy to the next, in blocks.";
            case WALL -> "Half the wall's width in blocks (4 = an 8-block wall).";
            case BEAM, RAY -> "How wide the beam is: enemies this close to it get hit.";
            case DASH -> "How close enemies must be to your path to get hit.";
            case BOOMERANG -> "How close enemies must be to the blade to get hit.";
            case TOTEM -> "How far it reaches to shoot enemies, in blocks.";
            case TRAP -> "How close an enemy must step to spring it, and how far the blast reaches.";
            case TETHER -> "How far the snap at the end reaches around the target.";
            case PRISON -> "0 = it holds the one enemy you aim at. 2.5 or more = it traps everyone in an area this big.";
            case ERUPTION -> "How wide each pillar is.";
            case WAVE -> "How wide the wave is.";
            case ORB -> "How big each explosion is.";
            case MARK -> "Not used by this ability.";
            default -> "How far the effect reaches, in blocks.";
        };
    }

    private static String rangeHelp(Archetype type) {
        return switch (type) {
            case BEAM, RAY -> "How long the beam is, in blocks.";
            case ORB -> "How far the missiles fly.";
            case DASH -> "How far you dash.";
            case BLINK -> "How far you can teleport.";
            case LEAP -> "How far you can leap.";
            case CHAIN -> "How far away the first enemy can be.";
            case MARK -> "How far away enemies can be to get marked.";
            case ERUPTION -> "How far the pillars run along the ground.";
            case WAVE -> "How far the wave rolls.";
            case BOOMERANG -> "How far it flies before it comes back.";
            case WALL -> "How far in front of you the wall rises.";
            case TETHER -> "How far away you can grab an enemy. If they run farther, it drags them back.";
            case DECOY -> "How far your double walks (0 = it stays where you were).";
            case JUDGEMENT -> "How far the meteors reach: every enemy player this close gets meteors.";
            case NOVA, AURA, CATACLYSM, OBLIVION, CORONA -> "0 = it happens around you. Higher = you cast it on the spot you look at, up to this many blocks away.";
            case REWIND -> "Not used by this ability.";
            default -> "How far away you can place it, in blocks.";
        };
    }

    private static String durationHelp(Archetype type) {
        if (type == Archetype.TRAP) return "How long it waits for an enemy, in ticks (20 = 1 second). Then it springs by itself.";
        if (type == Archetype.DECOY) return "Ticks until the double explodes (20 = 1 second). You stay invisible that long.";
        return switch (type.extra()) {
            case TIME -> "How long it lasts, in ticks (20 = 1 second).";
            case MISSILES -> "How many missiles it fires.";
            case TARGETS -> "How many enemies it can hit.";
            case LINES -> "How many lines of pillars (1 = one straight line).";
            case WAVES -> "How many waves it sends.";
            case DELAY -> "Ticks before it explodes (20 = 1 second).";
            case LOOKBACK -> "How far back in time it takes you, in ticks (20 = 1 second).";
            case NONE -> "Not used by this ability.";
        };
    }

    /** The ability (as written in the code) a path like powers.void.abilities.2(.damage) belongs to, or null. */
    private static AbilitySpec abilityAt(String full) {
        String[] parts = full.split("\\.");
        if (parts.length < 4 || !parts[0].equals("powers") || !parts[2].equals("abilities")) return null;
        Power power = Power.fromId(parts[1]);
        return power == null ? null : abilityAt(power, parts[3]);
    }

    private static AbilitySpec abilityAt(Power power, String slotText) {
        try {
            int slot = Integer.parseInt(slotText);
            return slot >= 1 && slot <= power.abilityCount() ? power.ability(slot) : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static Rarity rarity(String name) {
        for (Rarity r : Rarity.values()) {
            if (r.name().equalsIgnoreCase(name)) return r;
        }
        return null;
    }

    /** A readable name: power names for powers, "Ability 2: Aegis of Light" for abilities, else Title Case. */
    private String label(String full) {
        String key = last(full);
        String parent = parent(full);
        if (parent.equals("powers")) {
            Power p = Power.fromId(key);
            if (p != null) return p.glyph() + " " + p.displayName();
        }
        if (parent.endsWith(".abilities")) {
            Power p = Power.fromId(last(parent(parent)));
            try {
                int slot = Integer.parseInt(key);
                if (p != null && slot >= 1 && slot <= p.abilityCount()) {
                    AbilitySpec a = plugin.powers().spec(p, slot);
                    return (p.isUltimate(slot) ? "Ultimate" : "Ability " + slot) + ": " + a.name();
                }
            } catch (NumberFormatException ignored) {
                // not a slot number
            }
        }
        return titleCase(key);
    }

    /** slow-seconds / NIGHT_VISION -> Slow Seconds / Night Vision. */
    private static String titleCase(String key) {
        StringBuilder b = new StringBuilder();
        for (String w : key.toLowerCase(Locale.ROOT).split("[-_]")) {
            if (w.isEmpty()) continue;
            if (b.length() > 0) b.append(' ');
            b.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
        }
        return b.length() == 0 ? key : b.toString();
    }

    private String crumb(String path) {
        StringBuilder b = new StringBuilder();
        String sofar = "";
        for (String part : path.split("\\.")) {
            sofar = sofar.isEmpty() ? part : sofar + "." + part;
            if (b.length() > 0) b.append(" › ");
            b.append(label(sofar));
        }
        return b.toString();
    }

    private static String parent(String path) {
        int i = path.lastIndexOf('.');
        return i < 0 ? "" : path.substring(0, i);
    }

    private static String last(String path) {
        int i = path.lastIndexOf('.');
        return i < 0 ? path : path.substring(i + 1);
    }

    private static String fmt(Number n) {
        if (isWhole(n)) return String.valueOf(n.longValue());
        double d = n.doubleValue();
        if (d == Math.rint(d)) return String.format(Locale.US, "%.1f", d);
        return String.format(Locale.US, "%.2f", d).replaceAll("0+$", "");
    }

    private static String shortValue(Object v) {
        if (v instanceof Number n) return fmt(n);
        if (v instanceof List<?> l) {
            String s = l.toString();
            return s.length() > 60 ? s.substring(0, 57) + "...]" : s;
        }
        String s = String.valueOf(v);
        return s.length() > 60 ? s.substring(0, 57) + "..." : s;
    }

    private void later(Runnable r) {
        Bukkit.getScheduler().runTask(plugin, r);
    }

    private static void click(Player p) {
        p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 0.5f, 1.3f);
    }
}
