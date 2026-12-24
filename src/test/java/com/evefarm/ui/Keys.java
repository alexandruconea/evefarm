package com.evefarm.ui;

import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import java.awt.ActiveEvent;
import java.awt.Component;
import java.awt.KeyboardFocusManager;
import java.awt.Toolkit;
import java.awt.event.FocusEvent;
import java.awt.event.KeyEvent;

public final class Keys {

    private static final class Key extends KeyEvent implements ActiveEvent {

        private Key(Component field, int id, int code, char character) {
            super(field, id, System.currentTimeMillis(), 0, code, character);
        }

        @Override
        public void dispatch() {
            KeyboardFocusManager.getCurrentKeyboardFocusManager().redispatchEvent(getComponent(), this);
        }
    }

    public static void type(JTextField field, String text) throws Exception {
        for (char character : text.toCharArray()) {
            send(new Key(field, KeyEvent.KEY_TYPED, KeyEvent.VK_UNDEFINED, character));
        }
    }

    public static void press(JTextField field, int code) throws Exception {
        char character = switch (code) {
            case KeyEvent.VK_TAB -> '\t';
            case KeyEvent.VK_ENTER -> '\n';
            case KeyEvent.VK_BACK_SPACE -> '\b';
            case KeyEvent.VK_ESCAPE -> '\u001b';
            default -> KeyEvent.CHAR_UNDEFINED;
        };
        send(new Key(field, KeyEvent.KEY_PRESSED, code, character));
    }

    static void leave(JTextField field, boolean temporarily) throws Exception {
        SwingUtilities.invokeAndWait(() -> KeyboardFocusManager.getCurrentKeyboardFocusManager()
                .redispatchEvent(field, new FocusEvent(field, FocusEvent.FOCUS_LOST, temporarily)));
    }

    private static void send(Key key) throws Exception {
        SwingUtilities.invokeAndWait(() -> KeyboardFocusManager.getCurrentKeyboardFocusManager().redispatchEvent(
                key.getComponent(), new FocusEvent(key.getComponent(), FocusEvent.FOCUS_GAINED)));
        Toolkit.getDefaultToolkit().getSystemEventQueue().postEvent(key);
        for (int turn = 0; turn < 2; turn++) {
            SwingUtilities.invokeAndWait(() -> {
            });
        }
    }

    private Keys() {
    }
}
