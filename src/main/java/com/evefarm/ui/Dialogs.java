package com.evefarm.ui;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import java.awt.BorderLayout;
import java.awt.GridBagLayout;
import java.awt.event.KeyEvent;

public final class Dialogs {

    static final int MARGIN = 12;

    private static final int BUTTON_GAP = 6;

    public static void fill(JDialog dialog, JComponent content, JPanel buttons) {
        fill(dialog, content, null, buttons);
    }

    static void fill(JDialog dialog, JComponent content, JComponent note, JPanel buttons) {
        JPanel bottom = new JPanel(new BorderLayout(MARGIN, 0));
        if (note != null) {
            bottom.add(note, BorderLayout.CENTER);
        }
        bottom.add(buttons, BorderLayout.EAST);
        JPanel all = new JPanel(new BorderLayout(0, MARGIN));
        all.setBorder(BorderFactory.createEmptyBorder(MARGIN, MARGIN, MARGIN, MARGIN));
        all.add(content, BorderLayout.CENTER);
        all.add(bottom, BorderLayout.SOUTH);
        dialog.setContentPane(all);
        dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
    }

    public static JPanel confirming(JDialog dialog, JButton main, JButton... others) {
        dialog.getRootPane().setDefaultButton(main);
        JButton[] buttons = new JButton[others.length + 1];
        buttons[0] = main;
        System.arraycopy(others, 0, buttons, 1, others.length);
        return closing(dialog, buttons);
    }

    static JPanel closing(JDialog dialog, JButton... buttons) {
        JButton last = buttons[buttons.length - 1];
        dialog.getRootPane().registerKeyboardAction(e -> last.doClick(0),
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);
        JPanel right = new JPanel(new GridBagLayout());
        right.setOpaque(false);
        right.add(ButtonSizing.row(BUTTON_GAP, buttons));
        return right;
    }

    static JButton save(Runnable action) {
        JButton button = new JButton("Save", Icons.SAVE);
        button.addActionListener(e -> action.run());
        return button;
    }

    public static JButton cancel(JDialog dialog) {
        return leave(dialog, "Cancel");
    }

    static JButton close(JDialog dialog) {
        return leave(dialog, "Close");
    }

    private static JButton leave(JDialog dialog, String text) {
        JButton button = new JButton(text, Icons.CANCEL);
        button.addActionListener(e -> dialog.dispose());
        return button;
    }

    private Dialogs() {
    }
}
