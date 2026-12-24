package com.evefarm.ui;

import com.evefarm.desktop.GlobalKeys;

import javax.swing.JTextField;
import javax.swing.KeyStroke;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.util.function.Consumer;

final class ShortcutField extends JTextField {

    private static final int COLUMNS = 12;

    private final Consumer<KeyStroke> onChosen;
    private KeyStroke keys;

    ShortcutField(Consumer<KeyStroke> onChosen, Consumer<Boolean> onListening) {
        super(COLUMNS);
        this.onChosen = onChosen;
        setEditable(false);
        setFocusTraversalKeysEnabled(false);
        Inputs.hint(this, "Not set");
        setToolTipText("Click here and press the new keys. Backspace leaves it without keys");
        addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                e.consume();
                pressed(e);
            }

            @Override
            public void keyReleased(KeyEvent e) {
                e.consume();
                show(keys);
            }

            @Override
            public void keyTyped(KeyEvent e) {
                e.consume();
            }
        });
        addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent e) {
                Inputs.hint(ShortcutField.this, "Press the keys");
                onListening.accept(true);
                repaint();
            }

            @Override
            public void focusLost(FocusEvent e) {
                Inputs.hint(ShortcutField.this, "Not set");
                show(keys);
                onListening.accept(false);
                repaint();
            }
        });
    }

    private void pressed(KeyEvent e) {
        KeyStroke now = GlobalKeys.of(e);
        if (now.getModifiers() == 0 && (e.getKeyCode() == KeyEvent.VK_BACK_SPACE
                || e.getKeyCode() == KeyEvent.VK_DELETE)) {
            choose(null);
        } else if (GlobalKeys.canUse(now)) {
            choose(now);
        } else if (GlobalKeys.isKey(now)) {
            Inputs.reject(this, "Use it together with Ctrl or Alt, so it doesn't get in the way when you type");
        } else {
            setText(GlobalKeys.modifiersText(now.getModifiers()));
        }
    }

    private void choose(KeyStroke chosen) {
        show(chosen);
        onChosen.accept(chosen);
    }

    void show(KeyStroke shown) {
        keys = shown;
        if (!getText().equals(GlobalKeys.text(shown))) {
            setText(GlobalKeys.text(shown));
        }
    }
}
