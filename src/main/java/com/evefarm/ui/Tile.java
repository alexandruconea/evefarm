package com.evefarm.ui;

import com.formdev.flatlaf.ui.FlatUIUtils;

import javax.swing.JComponent;
import javax.swing.JPanel;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LayoutManager;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

public final class Tile extends JPanel {

    static final int ARC = 10;

    private Color color;

    Tile(LayoutManager layout) {
        super(layout);
        setOpaque(false);
    }

    public static Tile open(LayoutManager layout) {
        Tile tile = new Tile(layout);
        tile.fill(opened(tile));
        return tile;
    }

    static Color pointed(Component on) {
        return tint(on, 0.05);
    }

    static Color opened(Component on) {
        return tint(on, 0.07);
    }

    static Color pointedInOpened(Component on) {
        return tint(on, 0.13);
    }

    static Color chosen(Component on) {
        return UiColors.blend(Icons.accent(), on.getBackground(), 0.22);
    }

    private static Color tint(Component on, double share) {
        return UiColors.blend(on.getForeground(), on.getBackground(), share);
    }

    void fill(Color newColor) {
        color = newColor;
        repaint();
    }

    void fill(Color resting, Color pointed, JComponent under) {
        fill(resting);
        under.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                fill(pointed);
            }

            @Override
            public void mouseExited(MouseEvent e) {
                fill(resting);
            }
        });
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        if (color != null) {
            paint(graphics, color, 0, 0, getWidth(), getHeight());
        }
    }

    static void paint(Graphics graphics, Color color, int x, int y, int width, int height) {
        Graphics2D g = (Graphics2D) graphics.create();
        FlatUIUtils.setRenderingHints(g);
        g.setColor(color);
        g.fillRoundRect(x, y, width, height, ARC, ARC);
        g.dispose();
    }
}
