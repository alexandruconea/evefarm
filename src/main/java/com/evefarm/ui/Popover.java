package com.evefarm.ui;

import com.formdev.flatlaf.ui.FlatUIUtils;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLayeredPane;
import javax.swing.JPanel;
import javax.swing.JRootPane;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import java.awt.AWTEvent;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.AWTEventListener;
import java.awt.event.ActionEvent;
import java.awt.event.HierarchyBoundsAdapter;
import java.awt.event.HierarchyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;

final class Popover extends JPanel {

    private static final int EDGE = 8;
    private static final int SHADOW = 6;
    private static final int ARC = 12;
    private static final Color SHADE = new Color(0, 0, 0, 9);

    private final JComponent anchor;
    private final AWTEventListener presses = this::pressed;

    Popover(JComponent anchor, JComponent content) {
        super(new BorderLayout());
        this.anchor = anchor;
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(SHADOW + 1, SHADOW + 1, SHADOW + 1, SHADOW + 1));
        content.setOpaque(false);
        add(content);
        addMouseListener(new MouseAdapter() {
        });
        anchor.addHierarchyListener(e -> {
            if (!anchor.isShowing()) {
                close();
            }
        });
        anchor.addHierarchyBoundsListener(new HierarchyBoundsAdapter() {
            @Override
            public void ancestorResized(HierarchyEvent e) {
                if (e.getChanged() instanceof Window) {
                    close();
                } else {
                    revalidate();
                }
            }
        });
        getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke("ESCAPE"), "close");
        getActionMap().put("close", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                close();
            }
        });
    }

    boolean isOpen() {
        return getParent() != null;
    }

    void toggle() {
        if (isOpen()) {
            close();
        } else {
            open();
        }
    }

    private void open() {
        JRootPane root = SwingUtilities.getRootPane(anchor);
        if (root != null) {
            root.getLayeredPane().add(this, JLayeredPane.POPUP_LAYER, 0);
            setBounds(fitting());
            revalidate();
            Toolkit.getDefaultToolkit().addAWTEventListener(presses, AWTEvent.MOUSE_EVENT_MASK);
        }
    }

    void close() {
        Container window = getParent();
        if (window != null) {
            Toolkit.getDefaultToolkit().removeAWTEventListener(presses);
            Rectangle area = getBounds();
            window.remove(this);
            window.repaint(area.x, area.y, area.width, area.height);
        }
    }

    private void pressed(AWTEvent event) {
        if (event.getID() == MouseEvent.MOUSE_PRESSED && event.getSource() instanceof Component component
                && !SwingUtilities.isDescendingFrom(component, this)
                && !SwingUtilities.isDescendingFrom(component, anchor)
                && !SuggestionPopup.isShownFor(component, this)) {
            close();
        }
    }

    private Rectangle fitting() {
        Container window = getParent();
        Point below = SwingUtilities.convertPoint(anchor, -SHADOW, anchor.getHeight(), window);
        Dimension wanted = getPreferredSize();
        int width = Math.min(wanted.width, window.getWidth() - 2 * EDGE);
        int height = Math.min(wanted.height, window.getHeight() - below.y - EDGE);
        int x = Math.clamp(below.x, EDGE, Math.max(EDGE, window.getWidth() - width - EDGE));
        return new Rectangle(x, below.y, width, height);
    }

    @Override
    public void doLayout() {
        Rectangle fitting = fitting();
        if (!fitting.equals(getBounds())) {
            setBounds(fitting);
        }
        super.doLayout();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        FlatUIUtils.setRenderingHints(g);
        g.setColor(SHADE);
        for (int inset = 0; inset < SHADOW; inset++) {
            g.fill(shape(inset, ARC + 2 * (SHADOW - inset)));
        }
        StarMapColors colors = StarMapColors.ofTheme();
        g.setColor(colors.card());
        g.fill(shape(SHADOW, ARC));
        g.setColor(colors.border());
        g.draw(shape(SHADOW, ARC));
        g.dispose();
    }

    private RoundRectangle2D shape(int inset, int arc) {
        return new RoundRectangle2D.Double(inset + 0.5, inset + 0.5, getWidth() - 2 * inset - 1,
                getHeight() - 2 * inset - 1, arc, arc);
    }
}
