package com.evefarm.ui;

import com.formdev.flatlaf.FlatClientProperties;
import com.formdev.flatlaf.ui.FlatButtonUI;
import com.formdev.flatlaf.ui.FlatUIUtils;

import javax.swing.AbstractButton;
import javax.swing.JComponent;
import javax.swing.event.ChangeListener;
import javax.swing.plaf.ComponentUI;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Shape;

public final class NewEdenButtonUI extends FlatButtonUI {

    private static final int LIT = 26;
    private static final int HALO = 5;
    private static final int HALO_LIT = 20;
    private static final float PRESSED = 1.8f;

    private Glow glow;
    private Color resting;
    private ChangeListener pointer;

    private NewEdenButtonUI() {
        super(false);
    }

    public static ComponentUI createUI(JComponent button) {
        return new NewEdenButtonUI();
    }

    @Override
    protected void installListeners(AbstractButton button) {
        super.installListeners(button);
        glow = new Glow(button, () -> {
            if (BarLine.carries(button)) {
                button.setForeground(BarLine.lit(resting, glow.level()));
            }
            button.repaint();
        });
        pointer = e -> {
            if (glow.level() == 0) {
                resting = button.getForeground();
            }
            glow.light(button.getModel().isRollover() || button.getModel().isSelected());
        };
        button.addChangeListener(pointer);
    }

    @Override
    protected void uninstallListeners(AbstractButton button) {
        button.removeChangeListener(pointer);
        super.uninstallListeners(button);
    }

    @Override
    protected void paintBackground(Graphics graphics, JComponent button) {
        if (isFrameless(button)) {
            boolean pressed = button instanceof AbstractButton shown && shown.getModel().isPressed();
            BarLine.lightUnder(button, graphics, pressed ? PRESSED : glow.level());
            return;
        }
        Color background = getBackground(button);
        if (background == null || !NewEdenButtonBorder.isFramed(button)) {
            super.paintBackground(graphics, button);
            return;
        }
        Graphics2D g = (Graphics2D) graphics.create();
        FlatUIUtils.setRenderingHints(g);
        float edge = FlatUIUtils.getBorderFocusWidth(button);
        Shape box = Shapes.cutBox(edge, edge, button.getWidth() - 2 * edge, button.getHeight() - 2 * edge,
                CutOutline.CORNER);
        g.setColor(background);
        g.fill(box);
        if (glow.level() > 0) {
            Color accent = Icons.accent();
            g.setColor(UiColors.withAlpha(accent, Math.round(LIT * glow.level())));
            g.fill(box);
            g.clip(box);
            for (int wide = 1; wide <= HALO; wide++) {
                g.setStroke(new BasicStroke(2 * wide + 1));
                g.setColor(UiColors.withAlpha(accent, Math.round(HALO_LIT * glow.level())));
                g.draw(box);
            }
        }
        g.dispose();
    }

    private boolean isFrameless(JComponent button) {
        return toolbarHoverBackground != null && FlatClientProperties.BUTTON_TYPE_TOOLBAR_BUTTON
                .equals(button.getClientProperty(FlatClientProperties.BUTTON_TYPE));
    }

    float glowing() {
        return glow.level();
    }
}
