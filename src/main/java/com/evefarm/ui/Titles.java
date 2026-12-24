package com.evefarm.ui;

import javax.swing.JComponent;
import javax.swing.JLabel;
import java.awt.Font;

final class Titles {

    private static final float HEADLINE_GROWTH = 3f;
    private static final float FIGURE_GROWTH = 8f;

    static JLabel section(String text) {
        return bold(new JLabel(text));
    }

    static <T extends JComponent> T bold(T component) {
        component.setFont(component.getFont().deriveFont(Font.BOLD));
        return component;
    }

    static JLabel headline(JLabel label) {
        return grown(label, HEADLINE_GROWTH);
    }

    static JLabel figure(JLabel label) {
        return grown(label, FIGURE_GROWTH);
    }

    private static JLabel grown(JLabel label, float growth) {
        Font font = label.getFont();
        label.setFont(font.deriveFont(Font.BOLD, font.getSize2D() + growth));
        return label;
    }

    private Titles() {
    }
}
