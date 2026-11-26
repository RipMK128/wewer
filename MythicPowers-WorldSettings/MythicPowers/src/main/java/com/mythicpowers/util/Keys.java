package com.mythicpowers.util;

import com.mythicpowers.power.Combo;
import com.mythicpowers.power.Power;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;

/**
 * Keybind text that each player's own game fills in with THEIR key.
 * If someone rebinds "Swap Item With Offhand" to G, they see G, not F.
 */
public final class Keys {

    private Keys() {}

    public static Component offhand() {
        return Component.keybind("key.swapOffhand");
    }

    public static Component sneak() {
        return Component.keybind("key.sneak");
    }

    private static final String[] SUPER = {"", "", "²", "³", "⁴"};
    private static final String[] TIMES = {"", "", " ×2", " ×3", " ×4"};

    /** e.g. [F], [Shift + F], [Shift + F ×2]. */
    public static Component combo(Combo combo, TextColor color) {
        TextComponent.Builder b = Component.text();
        if (combo.sneak()) b.append(sneak()).append(Component.text(" + "));
        b.append(offhand());
        int taps = Math.max(1, Math.min(4, combo.taps()));
        if (taps > 1) b.append(Component.text(TIMES[taps]));
        return Component.text("[", NamedTextColor.DARK_GRAY)
                .append(b.build().color(color))
                .append(Component.text("]", NamedTextColor.DARK_GRAY));
    }

    public static Component slot(Power power, int slot, TextColor color) {
        return combo(power.combo(slot), color);
    }

    /** Tiny version for the compact HUD: F, ⇧F, F², ⇧F², ⇧F³. */
    public static Component shortSlot(Power power, int slot, TextColor color) {
        Combo combo = power.combo(slot);
        TextComponent.Builder b = Component.text();
        if (combo.sneak()) b.append(Component.text("⇧"));
        b.append(offhand());
        int taps = Math.max(1, Math.min(4, combo.taps()));
        if (taps > 1) b.append(Component.text(SUPER[taps]));
        return b.build().color(color);
    }

    /** Full sentence for menus and chat, e.g. "Hold Shift and double-tap F". */
    public static Component howTo(Power power, int slot, TextColor color) {
        Combo combo = power.combo(slot);
        String tap = switch (Math.max(1, Math.min(4, combo.taps()))) {
            case 1 -> "press ";
            case 2 -> "double-tap ";
            case 3 -> "triple-tap ";
            default -> "quickly tap 4x ";
        };
        if (!combo.sneak()) {
            String first = Character.toUpperCase(tap.charAt(0)) + tap.substring(1);
            return Component.text(first, NamedTextColor.GRAY).append(offhand().color(color));
        }
        return Component.text("Hold ", NamedTextColor.GRAY).append(sneak().color(color))
                .append(Component.text(" and " + tap, NamedTextColor.GRAY)).append(offhand().color(color));
    }
}
