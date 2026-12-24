package com.evefarm.desktop;

import com.sun.jna.platform.win32.Kernel32;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinUser;

import javax.swing.KeyStroke;
import java.awt.event.InputEvent;
import java.util.List;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

final class WindowsKeys implements GlobalKeys {

    private static final Logger LOG = Logger.getLogger(WindowsKeys.class.getName());
    private static final int WITHOUT_REPEATS = 0x4000;

    private final List<KeyStroke> keys;
    private final Consumer<KeyStroke> pressed;
    private final Consumer<KeyStroke> refused;
    private int threadId;
    private boolean closed;

    private WindowsKeys(List<KeyStroke> keys, Consumer<KeyStroke> pressed, Consumer<KeyStroke> refused) {
        this.keys = List.copyOf(keys);
        this.pressed = pressed;
        this.refused = refused;
    }

    static GlobalKeys listen(List<KeyStroke> keys, Consumer<KeyStroke> pressed, Consumer<KeyStroke> refused) {
        WindowsKeys listening = new WindowsKeys(keys, pressed, refused);
        Thread thread = new Thread(listening::run, "global-keys");
        thread.setDaemon(true);
        thread.start();
        return listening;
    }

    private void run() {
        try {
            WinUser.MSG message = new WinUser.MSG();
            User32.INSTANCE.PeekMessage(message, null, 0, 0, 0);
            if (!begin()) {
                return;
            }
            for (int i = 0; i < keys.size(); i++) {
                if (!User32.INSTANCE.RegisterHotKey(null, i, modifiers(keys.get(i)),
                        KeyCodes.of(keys.get(i).getKeyCode()).windows())) {
                    refused.accept(keys.get(i));
                }
            }
            while (User32.INSTANCE.GetMessage(message, null, 0, 0) > 0) {
                if (message.message == WinUser.WM_HOTKEY) {
                    pressed.accept(keys.get(message.wParam.intValue()));
                }
            }
            for (int i = 0; i < keys.size(); i++) {
                User32.INSTANCE.UnregisterHotKey(null, i);
            }
        } catch (LinkageError | RuntimeException e) {
            LOG.log(Level.WARNING, "Shortcuts can't be used outside Isolated Tech", e);
            keys.forEach(refused);
        } finally {
            end();
        }
    }

    private synchronized boolean begin() {
        threadId = Kernel32.INSTANCE.GetCurrentThreadId();
        return !closed;
    }

    private synchronized void end() {
        threadId = 0;
    }

    @Override
    public synchronized void close() {
        closed = true;
        if (threadId != 0) {
            User32.INSTANCE.PostThreadMessage(threadId, WinUser.WM_QUIT, null, null);
        }
    }

    static int modifiers(KeyStroke keys) {
        return WITHOUT_REPEATS | (GlobalKeys.has(keys, InputEvent.ALT_DOWN_MASK) ? WinUser.MOD_ALT : 0)
                | (GlobalKeys.has(keys, InputEvent.CTRL_DOWN_MASK) ? WinUser.MOD_CONTROL : 0)
                | (GlobalKeys.has(keys, InputEvent.SHIFT_DOWN_MASK) ? WinUser.MOD_SHIFT : 0);
    }
}
