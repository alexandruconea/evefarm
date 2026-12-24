package com.evefarm.ui;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JViewport;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Cursor;
import java.awt.LayoutManager;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

final class FoldCard extends Tile {

    static final int EDGE = 2;

    private final TileLine header;
    private final JPanel aside = new JPanel(new BorderLayout(6, 0));
    private final JLabel chevron = new JLabel();
    private JComponent details;
    private boolean pointed;

    FoldCard(TileLine header, Runnable toggle) {
        super(new BorderLayout());
        this.header = header;
        setBorder(BorderFactory.createEmptyBorder(EDGE, EDGE, EDGE, EDGE));
        aside.setOpaque(false);
        aside.add(chevron, BorderLayout.EAST);
        header.add(aside, BorderLayout.EAST);
        header.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        header.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                pointed = true;
                tint();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                pointed = false;
                tint();
            }
        });
        Clicks.onCards(header, point -> header.contains(point) ? header : null, clicked -> toggle.run());
        add(header, BorderLayout.NORTH);
        close();
    }

    static JPanel column() {
        JPanel column = new JPanel();
        column.setLayout(new BoxLayout(column, BoxLayout.Y_AXIS));
        column.setOpaque(false);
        return column;
    }

    static JPanel plain(LayoutManager layout) {
        JPanel panel = new JPanel(layout);
        panel.setOpaque(false);
        panel.setBorder(BorderFactory.createEmptyBorder(TileLine.PADDING, TileLine.PADDING, TileLine.PADDING,
                TileLine.PADDING));
        return panel;
    }

    TileLine header() {
        return header;
    }

    void addAside(JComponent component) {
        aside.add(component, BorderLayout.CENTER);
    }

    void open(JComponent newDetails) {
        close();
        details = newDetails;
        add(details, BorderLayout.CENTER);
        chevron.setIcon(Icons.DROPDOWN);
        tint();
        revalidate();
    }

    void close() {
        if (details != null) {
            remove(details);
            details = null;
            revalidate();
        }
        chevron.setIcon(Icons.EXPAND);
        tint();
    }

    void bringIntoView() {
        SwingUtilities.invokeLater(() -> {
            if (SwingUtilities.getAncestorOfClass(JViewport.class, this) instanceof JViewport viewport) {
                scrollRectToVisible(new Rectangle(0, 0, 1, Math.min(getHeight(), viewport.getHeight())));
            }
        });
    }

    boolean isOpen() {
        return details != null;
    }

    private void tint() {
        fill(isOpen() ? opened(this) : pointed ? pointed(this) : null);
    }
}
