package com.evefarm.ui;

import com.evefarm.desktop.ClickThrough;

import javax.swing.JComponent;
import javax.swing.JLayeredPane;
import javax.swing.JWindow;
import java.awt.Color;
import java.awt.Dialog;
import java.awt.Rectangle;
import java.awt.Window;

class StarMapOverlaySheet {

    static final Color CLEAR = new Color(0, 0, 0, 0);

    private final JComponent view;
    private JWindow window;
    private Rectangle area = new Rectangle();
    private boolean through = true;

    StarMapOverlaySheet(JComponent view) {
        this.view = view;
    }

    boolean isShown() {
        return window != null && window.isVisible();
    }

    Rectangle area() {
        return area;
    }

    Rectangle bounds() {
        return isShown() ? window.getBounds() : new Rectangle();
    }

    boolean show(Rectangle wanted, Rectangle screen) {
        if (window == null) {
            window = open();
        }
        place(wanted, screen);
        if (!window.isVisible()) {
            window.setVisible(true);
            if (!ClickThrough.set(window, through)) {
                window.setVisible(false);
                return false;
            }
        }
        return true;
    }

    private JWindow open() {
        JWindow opened = new JWindow();
        opened.setType(Window.Type.POPUP);
        opened.setAlwaysOnTop(true);
        opened.setFocusableWindowState(false);
        opened.setModalExclusionType(Dialog.ModalExclusionType.APPLICATION_EXCLUDE);
        opened.setBackground(CLEAR);
        opened.getRootPane().setBackground(CLEAR);
        opened.getLayeredPane().setBackground(CLEAR);
        opened.setContentPane(holding(view));
        return opened;
    }

    static JLayeredPane holding(JComponent view) {
        JLayeredPane holder = new JLayeredPane();
        holder.setBackground(CLEAR);
        view.setBackground(CLEAR);
        holder.add(view);
        return holder;
    }

    void place(Rectangle wanted, Rectangle screen) {
        area = wanted;
        Rectangle seen = wanted.intersection(screen);
        Rectangle inside = new Rectangle(wanted.x - seen.x, wanted.y - seen.y, wanted.width, wanted.height);
        if (!seen.equals(window.getBounds()) || !inside.equals(view.getBounds())) {
            window.setBounds(seen);
            view.setBounds(inside);
            view.invalidate();
            window.validate();
        }
    }

    void hide() {
        if (isShown()) {
            window.setVisible(false);
        }
    }

    void raise() {
        if (isShown()) {
            window.toFront();
        }
    }

    void letClicksThrough(boolean letThrough) {
        through = letThrough;
        if (isShown()) {
            ClickThrough.set(window, through);
        }
    }
}
