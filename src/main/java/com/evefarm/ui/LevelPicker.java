package com.evefarm.ui;

import com.formdev.flatlaf.ui.FlatUIUtils;

import javax.swing.AbstractAction;
import javax.swing.JComponent;
import javax.swing.KeyStroke;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.util.function.IntConsumer;

final class LevelPicker extends JComponent {

    private static final int SQUARE = 13;
    private static final int GAP = 3;
    private static final int EDGE = 3;
    private static final int ARC = 4;

    private final IntConsumer onPicked;
    private int most;
    private int level;
    private Integer pointed;

    LevelPicker(int most, IntConsumer onPicked) {
        this.most = most;
        this.onPicked = onPicked;
        setFocusable(true);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        Clicks.each(this, this::levelAt, clicked -> pick(afterClick(clicked)));
        MouseAdapter pointer = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                requestFocusInWindow();
            }

            @Override
            public void mouseMoved(MouseEvent e) {
                pointAt(levelAt(e.getPoint()));
            }

            @Override
            public void mouseExited(MouseEvent e) {
                pointAt(null);
            }
        };
        addMouseListener(pointer);
        addMouseMotionListener(pointer);
        addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent e) {
                repaint();
            }

            @Override
            public void focusLost(FocusEvent e) {
                repaint();
            }
        });
        key("LEFT", -1);
        key("RIGHT", 1);
    }

    private void key(String key, int step) {
        getInputMap().put(KeyStroke.getKeyStroke(key), key);
        getActionMap().put(key, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                pick(Math.clamp(level + step, 0, most));
            }
        });
    }

    private void pointAt(Integer square) {
        pointed = square;
        repaint();
    }

    private Integer levelAt(Point point) {
        int square = Math.floorDiv(point.x - EDGE, SQUARE + GAP) + 1;
        return square >= 1 && square <= most ? square : null;
    }

    private int afterClick(int square) {
        return square == level ? level - 1 : square;
    }

    private void pick(int newLevel) {
        if (newLevel != level) {
            show(newLevel, most);
            onPicked.accept(newLevel);
        }
    }

    void show(int newLevel, int newMost) {
        level = Math.min(newLevel, newMost);
        if (newMost != most) {
            most = newMost;
            revalidate();
        }
        repaint();
    }

    int level() {
        return level;
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(most * (SQUARE + GAP) - GAP + 2 * EDGE, SQUARE + 2 * EDGE);
    }

    @Override
    public Dimension getMinimumSize() {
        return getPreferredSize();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        FlatUIUtils.setRenderingHints(g);
        Color accent = Icons.accent();
        Color back = getParent() == null ? getBackground() : getParent().getBackground();
        int next = pointed == null ? level : afterClick(pointed);
        double top = (getHeight() - SQUARE) / 2.0;
        for (int square = 1; square <= most; square++) {
            double left = EDGE + (square - 1) * (SQUARE + GAP);
            RoundRectangle2D shape = new RoundRectangle2D.Double(left + 0.5, top + 0.5, SQUARE - 1, SQUARE - 1, ARC,
                    ARC);
            boolean had = square <= level;
            boolean gets = square <= next;
            if (had || gets) {
                g.setColor(had && gets ? accent : UiColors.blend(accent, back, 0.4));
                g.fill(shape);
            }
            g.setColor(had || gets ? accent : UiColors.muted());
            g.setStroke(new BasicStroke(1));
            g.draw(shape);
        }
        if (isFocusOwner()) {
            g.setColor(UiColors.blend(accent, back, 0.5));
            g.draw(new RoundRectangle2D.Double(0.5, top - EDGE + 0.5, getPreferredSize().width - 1.0,
                    SQUARE + 2 * EDGE - 1.0, 2 * ARC, 2 * ARC));
        }
        g.dispose();
    }
}
