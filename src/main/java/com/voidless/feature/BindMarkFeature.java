package com.voidless.feature;

import com.voidless.config.VoidlessConfig;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;

import java.util.Locale;

/**
 * State holder and compact key-label formatter for the Voidless HUD module: "BindMark".
 * Displays bound key labels cleanly on hotbar slots (and optional offhand slot),
 * dynamically syncing with Minecraft controls and BindTemplate groups.
 */
public final class BindMarkFeature {
    private static boolean enabled = true;
    private static boolean showOffhand = true;
    private static boolean onlyCustomBinds = false;
    private static boolean highlightSelected = true;
    private static boolean modernFont = false;

    private BindMarkFeature() {}

    public static boolean isEnabled() { return enabled; }
    public static void setEnabled(boolean v) { enabled = v; }
    public static void toggle() { enabled = !enabled; VoidlessConfig.save(); }

    public static boolean isShowOffhand() { return showOffhand; }
    public static void setShowOffhand(boolean v) { showOffhand = v; }

    public static boolean isOnlyCustomBinds() { return onlyCustomBinds; }
    public static void setOnlyCustomBinds(boolean v) { onlyCustomBinds = v; }

    public static boolean isHighlightSelected() { return highlightSelected; }
    public static void setHighlightSelected(boolean v) { highlightSelected = v; }

    public static boolean isModernFont() { return modernFont; }
    public static void setModernFont(boolean v) { modernFont = v; }

    /**
     * Formats a hotbar KeyBinding into a compact badge string that fits neatly inside a hotbar slot.
     * Returns empty string when unbound or filtered out by "Only Custom Binds".
     */
    public static String formatHotbarKey(KeyBinding kb, int slotIndex) {
        if (kb == null) {
            return "";
        }
        String rawKey = kb.getBoundKeyTranslationKey();
        if (rawKey == null || rawKey.isBlank()) {
            return "";
        }
        if (onlyCustomBinds && slotIndex >= 0 && slotIndex < 9) {
            String defaultKey = "key.keyboard." + (slotIndex + 1);
            if (defaultKey.equals(rawKey)) {
                return "";
            }
        }
        return formatCompactKey(rawKey);
    }

    public static String formatCompactKey(String rawKey) {
        if (rawKey == null || rawKey.isBlank()) {
            return "";
        }
        InputUtil.Key key = InputUtil.fromTranslationKey(rawKey);
        if (key.equals(InputUtil.UNKNOWN_KEY)) {
            return "";
        }
        // Compact mouse button labels (M1, M2, M3, M4, M5...)
        if (rawKey.startsWith("key.mouse.")) {
            String suffix = rawKey.substring("key.mouse.".length());
            return switch (suffix) {
                case "left" -> "M1";
                case "right" -> "M2";
                case "middle" -> "M3";
                default -> "M" + suffix;
            };
        }
        if (rawKey.startsWith("key.keyboard.")) {
            String suffix = rawKey.substring("key.keyboard.".length());
            if (suffix.length() == 1) {
                return suffix.toUpperCase(Locale.ROOT);
            }
            return switch (suffix) {
                case "grave.accent" -> "`";
                case "minus" -> "-";
                case "equal" -> "=";
                case "left.bracket" -> "[";
                case "right.bracket" -> "]";
                case "semicolon" -> ";";
                case "apostrophe" -> "'";
                case "comma" -> ",";
                case "period" -> ".";
                case "slash" -> "/";
                case "backslash" -> "\\";
                case "tab" -> "TAB";
                case "caps.lock" -> "CAP";
                case "left.shift", "right.shift" -> "SHF";
                case "left.control", "right.control" -> "CTL";
                case "left.alt", "right.alt" -> "ALT";
                case "space" -> "SPC";
                case "backspace" -> "BS";
                case "enter", "keypad.enter" -> "ENT";
                default -> {
                    String loc = key.getLocalizedText().getString().toUpperCase(Locale.ROOT);
                    yield loc.length() > 3 ? loc.substring(0, 3) : loc;
                }
            };
        }
        String loc = key.getLocalizedText().getString().toUpperCase(Locale.ROOT);
        return loc.length() > 3 ? loc.substring(0, 3) : loc;
    }
}
