package com.evefarm.ui;

import javax.swing.JComponent;
import javax.swing.JLabel;
import java.awt.Font;

final class Titles {

    private static final float HEADLINE_GROWTH = 3f;

    static JLabel section(String text) {
        return bold(new JLabel(text));
    }

    static <T extends JComponent> T bold(T component) {
        component.setFont(component.getFont().deriveFont(Font.BOLD));
        return component;
    }

    static JLabel headline(JLabel label) {
        Font font = label.getFont();
        label.setFont(font.deriveFont(Font.BOLD, font.getSize2D() + HEADLINE_GROWTH));
        return label;
    }

    private Titles() {
    }
}
