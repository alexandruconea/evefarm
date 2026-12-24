package com.evefarm.ui;

import com.evefarm.model.SolarSystem;
import com.evefarm.model.Wormhole;
import com.formdev.flatlaf.FlatLaf;

import java.awt.Color;

record StarMapColors(boolean dark, Color background, Color foreground, Color muted, Color accent, Color danger,
                     Color card, Color border) {

    static final int BLUE = 0;
    static final int ORANGE = 1;
    static final int AQUA = 2;
    static final int YELLOW = 3;
    static final int GREEN = 5;
    static final int VIOLET = 6;
    static final int RED = 7;
    static final int HUES = 8;

    private static final Color SPACE = new Color(0x0E1116);
    private static final Color[] DARK_HUES = colors(0x338CED, 0xE76624, 0x00A888, 0xD28E05, 0xE24D8B, 0x0AAC23,
            0x9887EF, 0xEB6263);
    private static final Color[] LIGHT_HUES = colors(0x257DE0, 0xF47230, 0x00B894, 0xF2A600, 0xEE7FAC, 0x008A17,
            0x6A4CE2, 0xEC4647);
    private static final Color[] DARK_SECURITY = colors(0xC05A90, 0xB84A56, 0xD13438, 0xD8501C, 0xDC6C06, 0xF5FF83,
            0x71E754, 0x60DBA3, 0x4ECDF8, 0x399AEB, 0x2C75E1);
    private static final Color[] LIGHT_SECURITY = colors(0x92316A, 0x7C2632, 0xA81519, 0xB83C0D, 0xC25E05, 0x8F8600,
            0x3D8F22, 0x188A5C, 0x1688AD, 0x1F7AC4, 0x1F5FC4);

    private static Color[] colors(int... values) {
        Color[] colors = new Color[values.length];
        for (int i = 0; i < values.length; i++) {
            colors[i] = new Color(values[i]);
        }
        return colors;
    }

    static StarMapColors ofTheme() {
        boolean dark = FlatLaf.isLafDark();
        Color table = UiColors.themed("Table.background", dark ? Color.DARK_GRAY : Color.WHITE);
        Color ground = UiColors.themed("Map.background", dark ? UiColors.blend(SPACE, table, 0.75) : table);
        return new StarMapColors(dark, ground,
                UiColors.themed("Label.foreground", dark ? Color.WHITE : Color.BLACK), UiColors.muted(), Icons.accent(),
                UiColors.danger(), UiColors.themed("Panel.background", table),
                UiColors.themed("Component.borderColor", Color.LIGHT_GRAY));
    }

    Color hue(int slot) {
        return (dark ? DARK_HUES : LIGHT_HUES)[slot];
    }

    Color wormhole(long hub) {
        return hue(hub == Wormhole.THERA ? VIOLET : ORANGE);
    }

    Color security(double security) {
        int level = Math.clamp(Math.round(SolarSystem.rounded(security) * 10), 0, 10);
        return (dark ? DARK_SECURITY : LIGHT_SECURITY)[level];
    }

    Color heat(int slot, double share) {
        Color hue = hue(slot);
        return share < 0.7 ? UiColors.blend(hue, background, 0.35 + 0.65 * share / 0.7)
                : UiColors.blend(dark ? Color.WHITE : Color.BLACK, hue, 0.35 * (share - 0.7) / 0.3);
    }

    Color faded(Color color, double share) {
        return UiColors.blend(color, background, share);
    }

    Color quiet() {
        return faded(foreground, 0.3);
    }
}
