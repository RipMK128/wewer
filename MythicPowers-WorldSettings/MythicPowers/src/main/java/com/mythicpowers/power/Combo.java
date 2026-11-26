package com.mythicpowers.power;

/**
 * How an ability is cast: holding sneak or not, and how many quick taps of the swap-offhand key.
 * Normal powers: F, Shift+F, Shift+F F.
 * Voidborn powers (5 abilities): F, Shift+F, Shift+F F F, Shift+F F, and F F for the ultimate.
 */
public record Combo(boolean sneak, int taps) {
}
