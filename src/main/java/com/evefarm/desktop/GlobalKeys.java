package com.evefarm.desktop;

import com.evefarm.util.Platform;

import javax.swing.KeyStroke;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.util.List;
import java.util.function.Consumer;

public interface GlobalKeys extends AutoCloseable {

    @Override
    void close();

    static GlobalKeys listen(List<KeyStroke> keys, Consumer<KeyStroke> pressed, Consumer<KeyStroke> refused) {
        if (keys.isEmpty() || !Platform.isLinux() && !Platform.isWindows()) {
            keys.forEach(refused);
            return () -> {
            };
        }
        return Platform.isWindows() ? WindowsKeys.listen(keys, pressed, refused)
                : X11Keys.listen(keys, pressed, refused);
    }

    static KeyStroke of(KeyEvent event) {
        return KeyStroke.getKeyStroke(event.getKeyCode(), modifiers(event.getModifiersEx()));
    }

    private static int modifiers(int all) {
        return all & (InputEvent.CTRL_DOWN_MASK | InputEvent.ALT_DOWN_MASK | InputEvent.SHIFT_DOWN_MASK);
    }

    static boolean isKey(KeyStroke keys) {
        return keys != null && KeyCodes.of(keys.getKeyCode()) != null;
    }

    static boolean canUse(KeyStroke keys) {
        if (!isKey(keys)) {
            return false;
        }
        int key = keys.getKeyCode();
        boolean typesNothing = key >= KeyEvent.VK_F1 && key <= KeyEvent.VK_F12 || key >= KeyEvent.VK_F13
                || key == KeyEvent.VK_PAUSE || key == KeyEvent.VK_SCROLL_LOCK;
        return typesNothing || has(keys, InputEvent.CTRL_DOWN_MASK) || has(keys, InputEvent.ALT_DOWN_MASK);
    }

    static boolean has(KeyStroke keys, int modifier) {
        return (keys.getModifiers() & modifier) != 0;
    }

    static String text(KeyStroke keys) {
        return !isKey(keys) ? "" : modifiersText(keys.getModifiers()) + KeyCodes.of(keys.getKeyCode()).name();
    }

    static String modifiersText(int modifiers) {
        return ((modifiers & InputEvent.CTRL_DOWN_MASK) == 0 ? "" : "Ctrl+")
                + ((modifiers & InputEvent.ALT_DOWN_MASK) == 0 ? "" : "Alt+")
                + ((modifiers & InputEvent.SHIFT_DOWN_MASK) == 0 ? "" : "Shift+");
    }
}
