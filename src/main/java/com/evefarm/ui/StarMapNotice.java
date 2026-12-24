package com.evefarm.ui;

import com.formdev.flatlaf.ui.FlatUIUtils;

import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JPanel;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;

final class StarMapNotice extends JPanel {

    private static final int SHOWN_MILLIS = 8_000;

    private final TileLine line = new TileLine(null, "", "");
    private final Timer leaving = new Timer(SHOWN_MILLIS, e -> leave());

    StarMapNotice() {
        super(new BorderLayout());
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 12));
        add(line);
        leaving.setRepeats(false);
        setVisible(false);
    }

    void say(Icon picture, String title, String detail) {
        line.show(picture, title, detail);
        setVisible(true);
        leaving.restart();
        revalidate();
        repaint();
    }

    void leave() {
        leaving.stop();
        setVisible(false);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        FlatUIUtils.setRenderingHints(g);
        StarMapCard.paintBox(g, StarMapColors.ofTheme(), new Rectangle(getSize()));
        g.dispose();
    }
}
