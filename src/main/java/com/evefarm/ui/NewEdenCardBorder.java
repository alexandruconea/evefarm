package com.evefarm.ui;

import com.formdev.flatlaf.ui.FlatUIUtils;

import javax.swing.border.EmptyBorder;
import java.awt.Color;
import java.awt.Component;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.Shape;
import java.awt.geom.Line2D;

final class NewEdenCardBorder extends EmptyBorder {

    private static final int CORNER = 14;
    private static final int GLASS = 9;
    private static final int LIT = 170;

    NewEdenCardBorder(Insets insets) {
        super(insets);
    }

    @Override
    public void paintBorder(Component card, Graphics graphics, int x, int y, int width, int height) {
        Graphics2D g = (Graphics2D) graphics.create();
        FlatUIUtils.setRenderingHints(g);
        Shape box = Shapes.cutBox(x + 0.5, y + 0.5, width - 1, height - 1, CORNER);
        Color accent = Icons.accent();
        g.setColor(UiColors.withAlpha(Color.WHITE, GLASS));
        g.fill(box);
        g.setColor(UiColors.themed("Component.borderColor", Color.DARK_GRAY));
        g.draw(box);
        g.setPaint(new GradientPaint(x, 0, UiColors.withAlpha(accent, LIT), x + Math.max(1, width * 0.7f), 0,
                UiColors.withAlpha(accent, 0)));
        g.fillRect(x, y, width, 1);
        g.setColor(UiColors.withAlpha(accent, LIT));
        g.draw(new Line2D.Double(x + width - 0.5, y + height - 0.5 - CORNER, x + width - 0.5 - CORNER,
                y + height - 0.5));
        g.dispose();
    }
}
