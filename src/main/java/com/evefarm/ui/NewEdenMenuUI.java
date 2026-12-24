package com.evefarm.ui;

import com.formdev.flatlaf.ui.FlatMenuItemRenderer;
import com.formdev.flatlaf.ui.FlatMenuUI;

import javax.swing.ButtonModel;
import javax.swing.JComponent;
import javax.swing.event.ChangeListener;
import javax.swing.plaf.ComponentUI;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Insets;
import java.awt.Rectangle;

public final class NewEdenMenuUI extends FlatMenuUI {

    private Glow glow;

    public static ComponentUI createUI(JComponent menu) {
        return new NewEdenMenuUI();
    }

    @Override
    protected ChangeListener createChangeListener(JComponent menu) {
        glow = new Glow(menu, () -> {
            menu.setForeground(BarLine.nameAt(glow.level()));
            menu.repaint();
        });
        return e -> {
            ButtonModel model = menuItem.getModel();
            glow.light(BarLine.carries(menu) && (model.isRollover() || model.isSelected()));
        };
    }

    @Override
    protected FlatMenuItemRenderer createRenderer() {
        return new FlatMenuRenderer(menuItem, checkIcon, arrowIcon, acceleratorFont, acceleratorDelimiter) {
            @Override
            protected void paintBackground(Graphics g) {
                super.paintBackground(g);
                if (BarLine.carries(menuItem)) {
                    BarLine.lightUnder(menuItem, g, glow.level());
                }
            }

            @Override
            protected void paintSelection(Graphics g, Color background, Insets insets, int arc) {
                if (!BarLine.carries(menuItem)) {
                    super.paintSelection(g, background, insets, arc);
                }
            }

            @Override
            protected void paintText(Graphics g, Rectangle place, String text, Color selected, Color disabled) {
                if (BarLine.carries(menuItem)) {
                    Color color = menuItem.getForeground();
                    paintText(g, menuItem, place, text, -1, menuItem.getFont(), color, color, disabled);
                } else {
                    super.paintText(g, place, text, selected, disabled);
                }
            }
        };
    }
}
