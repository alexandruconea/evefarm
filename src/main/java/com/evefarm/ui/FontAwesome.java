package com.evefarm.ui;

import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.extras.FlatSVGIcon;

import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.UIManager;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.util.function.Function;
import java.util.function.Supplier;

final class FontAwesome {

    static final int BAR_SIZE = 18;
    static final int MENU_SIZE = 16;

    private static final Color LIGHT = new Color(0x475569);
    private static final Color DARK = new Color(0x94A3B8);

    private FontAwesome() {
    }

    static Color neutral() {
        return UiColors.themed("Icons.neutral", FlatLaf.isLafDark() ? DARK : LIGHT);
    }

    static Icon bar(String name) {
        return bar(name, name);
    }

    static Icon bar(String name, String inGame) {
        return inTheBar(name, inGame, FontAwesome::neutral, BAR_SIZE, BAR_SIZE, BAR_SIZE);
    }

    static Icon bar(String name, int size) {
        return inTheBar(name, name, FontAwesome::neutral, size, size, size);
    }

    static Icon inTheBar(String name, String inGame, Supplier<Color> color, int glyphSize, int width, int height) {
        return icon(name, inGame, part -> part != null && Shapes.cutCorners() ? part.getForeground() : color.get(),
                glyphSize, width, height);
    }

    static Icon menu(String name) {
        return menu(name, name);
    }

    static Icon menu(String name, String inGame) {
        return icon(name, inGame, FontAwesome::neutral, MENU_SIZE);
    }

    static Icon icon(String name, Supplier<Color> color, int size) {
        return icon(name, name, color, size);
    }

    static Icon icon(String name, String inGame, Supplier<Color> color, int size) {
        return icon(name, inGame, part -> color.get(), size, size, size);
    }

    static Icon icon(String name, Supplier<Color> color, int glyphSize, int width, int height) {
        return icon(name, name, part -> color.get(), glyphSize, width, height);
    }

    private static Icon icon(String name, String inGame, Function<Component, Color> color, int glyphSize, int width,
                             int height) {
        return new Glyph(drawn(name, inGame, glyphSize, color),
                drawn(name, inGame, glyphSize, part -> UiColors.themed("Icons.disabled", UiColors.muted())),
                drawn(name, inGame, glyphSize, part -> UIManager.getColor("Button.default.foreground")), width, height,
                false);
    }

    static Icon disabled(Icon icon) {
        return icon instanceof Glyph glyph
                ? new Glyph(glyph.normal(), glyph.muted(), glyph.onAccent(), glyph.width(), glyph.height(), true)
                : icon;
    }

    private static Icon drawn(String name, String inGame, int size, Function<Component, Color> color) {
        FlatSVGIcon icon = new FlatSVGIcon("icons/fontawesome/" + name + ".svg", size, size);
        icon.setColorFilter(new FlatSVGIcon.ColorFilter((part, original) -> color.apply(part)));
        return new Picture(icon, inGame, color);
    }

    private static boolean isOnAccent(Component component) {
        return component instanceof JButton button && button.isDefaultButton()
                && UIManager.getLookAndFeel() instanceof FlatLaf;
    }

    private record Picture(Icon drawing, String inGame, Function<Component, Color> color) implements Icon {

        @Override
        public void paintIcon(Component component, Graphics graphics, int x, int y) {
            if (GameIcons.draws(inGame, getIconWidth())) {
                GameIcons.paint(graphics, inGame, color.apply(component), x, y, getIconWidth());
            } else {
                drawing.paintIcon(component, graphics, x, y);
            }
        }

        @Override
        public int getIconWidth() {
            return drawing.getIconWidth();
        }

        @Override
        public int getIconHeight() {
            return drawing.getIconHeight();
        }
    }

    private record Glyph(Icon normal, Icon muted, Icon onAccent, int width, int height, boolean alwaysDisabled)
            implements Icon {

        @Override
        public void paintIcon(Component component, Graphics graphics, int x, int y) {
            Icon shown = alwaysDisabled || component != null && !component.isEnabled() ? muted
                    : isOnAccent(component) ? onAccent : normal;
            shown.paintIcon(component, graphics, x + (width - shown.getIconWidth()) / 2,
                    y + (height - shown.getIconHeight()) / 2);
        }

        @Override
        public int getIconWidth() {
            return width;
        }

        @Override
        public int getIconHeight() {
            return height;
        }

        @Override
        public String toString() {
            return "";
        }
    }
}
