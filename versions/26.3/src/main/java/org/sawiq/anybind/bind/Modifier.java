package org.sawiq.anybind.bind;

import com.mojang.blaze3d.platform.InputConstants;

/**
 * Minecraft 26.3 runs on SDL instead of GLFW, so both the modifier bit masks and the
 * modifier key codes differ from every earlier version. The values come from
 * {@link InputConstants} so they stay in sync with the game.
 */
public enum Modifier {
    CTRL(InputConstants.MOD_CONTROL, InputConstants.KEY_LCONTROL, InputConstants.KEY_RCONTROL, "anybind.modifier.ctrl"),
    SHIFT(InputConstants.MOD_SHIFT, InputConstants.KEY_LSHIFT, InputConstants.KEY_RSHIFT, "anybind.modifier.shift"),
    ALT(InputConstants.MOD_ALT, InputConstants.KEY_LALT, InputConstants.KEY_RALT, "anybind.modifier.alt");

    private final int bit;
    private final int leftKey;
    private final int rightKey;
    private final String translationKey;

    Modifier(int bit, int leftKey, int rightKey, String translationKey) {
        this.bit = bit;
        this.leftKey = leftKey;
        this.rightKey = rightKey;
        this.translationKey = translationKey;
    }

    public static boolean isModifierKey(int keyCode) {
        for (Modifier modifier : values()) {
            if (keyCode == modifier.leftKey || keyCode == modifier.rightKey) {
                return true;
            }
        }
        return false;
    }

    public int bit() {
        return bit;
    }

    public int leftKey() {
        return leftKey;
    }

    public int rightKey() {
        return rightKey;
    }

    public String translationKey() {
        return translationKey;
    }

    public String label() {
        String s = name().toLowerCase();
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
