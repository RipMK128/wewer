package com.mythicpowers.power;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;

public enum Rarity {
    COMMON("Common", 0xB8B8B8, 1, 40, Material.GRAY_STAINED_GLASS_PANE),
    RARE("Rare", 0x4FA3FF, 2, 28, Material.LIGHT_BLUE_STAINED_GLASS_PANE),
    EPIC("Epic", 0xB45CFF, 3, 18, Material.PURPLE_STAINED_GLASS_PANE),
    LEGENDARY("Legendary", 0xFFB020, 4, 9, Material.ORANGE_STAINED_GLASS_PANE),
    MYTHIC("Mythic", 0xFF2E5B, 5, 4, Material.RED_STAINED_GLASS_PANE),
    /** Rarer than Mythic: Void, Eclipse and StrikeDown. The weight is per power (0.2 = about 1 in 3,000 each). */
    VOIDBORN("Voidborn", 0xB026FF, 6, 0.2, Material.BLACK_STAINED_GLASS_PANE);

    private final String label;
    private final TextColor color;
    private final int stars;
    private final double defaultWeight;
    private final Material pane;

    Rarity(String label, int rgb, int stars, double defaultWeight, Material pane) {
        this.label = label;
        this.color = TextColor.color(rgb);
        this.stars = stars;
        this.defaultWeight = defaultWeight;
        this.pane = pane;
    }

    public String label() { return label; }
    public TextColor color() { return color; }
    public int stars() { return stars; }
    public double defaultWeight() { return defaultWeight; }
    public Material pane() { return pane; }

    public String starString() {
        return "★".repeat(stars) + "☆".repeat(Math.max(0, 5 - stars));
    }

    public Component display() {
        return Component.text(starString() + " " + label.toUpperCase(), color)
                .decoration(TextDecoration.ITALIC, false)
                .decoration(TextDecoration.BOLD, true);
    }
}
