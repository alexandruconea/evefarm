package com.evefarm.desktop;

import com.sun.jna.Library;
import com.sun.jna.Native;
import com.sun.jna.Pointer;

import javax.swing.KeyStroke;
import java.awt.event.InputEvent;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

final class X11Keys implements GlobalKeys {

    interface LibC extends Library {

        int shutdown(int socket, int how);
    }

    private record Pressed(int key, int modifiers) {
    }

    private static final Logger LOG = Logger.getLogger(X11Keys.class.getName());
    private static final int SHIFT = 1;
    private static final int CAPS_LOCK = 2;
    private static final int CONTROL = 4;
    private static final int ALT = 8;
    private static final int NUM_LOCK = 16;
    private static final int[] LOCKS = {0, CAPS_LOCK, NUM_LOCK, CAPS_LOCK | NUM_LOCK};
    private static final int FIRST_KEY = 8;
    private static final int KEYS = 248;
    private static final int KEY_PRESS = 2;
    private static final int KEY_RELEASE = 3;
    private static final int MAPPING_NOTIFY = 34;
    private static final int ASYNC = 1;
    private static final int BOTH_WAYS = 2;

    private final List<KeyStroke> keys;
    private final Consumer<KeyStroke> pressed;
    private final Consumer<KeyStroke> refused;
    private Xcb xcb;
    private Pointer connection;
    private int root;
    private Map<Pressed, KeyStroke> grabbed = Map.of();
    private boolean closed;

    private X11Keys(List<KeyStroke> keys, Consumer<KeyStroke> pressed, Consumer<KeyStroke> refused) {
        this.keys = List.copyOf(keys);
        this.pressed = pressed;
        this.refused = refused;
    }

    static GlobalKeys listen(List<KeyStroke> keys, Consumer<KeyStroke> pressed, Consumer<KeyStroke> refused) {
        X11Keys listening = new X11Keys(keys, pressed, refused);
        Thread thread = new Thread(listening::run, "global-keys");
        thread.setDaemon(true);
        thread.start();
        return listening;
    }

    private void run() {
        try {
            if (connect()) {
                grab(wanted());
                answer();
            }
        } catch (LinkageError | RuntimeException e) {
            LOG.log(Level.WARNING, "Shortcuts can't be used outside Isolated Tech", e);
            keys.forEach(refused);
        } finally {
            disconnect();
        }
    }

    private synchronized boolean connect() {
        if (closed) {
            return false;
        }
        xcb = Xcb.load();
        connection = xcb.xcb_connect(null, null);
        if (xcb.xcb_connection_has_error(connection) != 0) {
            throw new IllegalStateException("There is no X11 display to listen on");
        }
        root = Xcb.rootWindow(xcb.xcb_get_setup(connection));
        return true;
    }

    private synchronized void disconnect() {
        if (connection != null) {
            xcb.xcb_disconnect(connection);
            connection = null;
        }
    }

    @Override
    public synchronized void close() {
        closed = true;
        if (connection != null) {
            Native.load("c", LibC.class).shutdown(xcb.xcb_get_file_descriptor(connection), BOTH_WAYS);
        }
    }

    static int modifiers(KeyStroke keys) {
        return (GlobalKeys.has(keys, InputEvent.SHIFT_DOWN_MASK) ? SHIFT : 0)
                | (GlobalKeys.has(keys, InputEvent.CTRL_DOWN_MASK) ? CONTROL : 0)
                | (GlobalKeys.has(keys, InputEvent.ALT_DOWN_MASK) ? ALT : 0);
    }

    private void grab(Map<Pressed, KeyStroke> wanted) {
        for (Pressed former : grabbed.keySet()) {
            for (int locks : LOCKS) {
                isDone(xcb.xcb_ungrab_key_checked(connection, former.key(), root, former.modifiers() | locks));
            }
        }
        grabbed = wanted;
        Set<KeyStroke> missing = new LinkedHashSet<>(keys);
        missing.removeAll(wanted.values());
        wanted.forEach((button, key) -> {
            for (int locks : LOCKS) {
                if (!isDone(xcb.xcb_grab_key_checked(connection, 0, root, button.modifiers() | locks, button.key(),
                        ASYNC, ASYNC))) {
                    missing.add(key);
                }
            }
        });
        missing.forEach(refused);
    }

    private void grabMoved(Map<Pressed, KeyStroke> wanted) {
        if (!wanted.equals(grabbed)) {
            grab(wanted);
        }
    }

    private boolean isDone(int request) {
        Pointer error = xcb.xcb_request_check(connection, request);
        Xcb.free(error);
        return error == null;
    }

    private Map<Pressed, KeyStroke> wanted() {
        Pointer reply = xcb.xcb_get_keyboard_mapping_reply(connection,
                xcb.xcb_get_keyboard_mapping(connection, FIRST_KEY, KEYS), null);
        if (reply == null) {
            return Map.of();
        }
        try {
            int perKey = Byte.toUnsignedInt(reply.getByte(1));
            int[] symbols = reply.getIntArray(Xcb.REPLY_HEADER, perKey * KEYS);
            Map<Pressed, KeyStroke> found = new LinkedHashMap<>();
            for (KeyStroke key : keys) {
                buttons(symbols, perKey, KeyCodes.of(key.getKeyCode()).x11())
                        .forEach(button -> found.put(new Pressed(button, modifiers(key)), key));
            }
            return found;
        } finally {
            Xcb.free(reply);
        }
    }

    static Set<Integer> buttons(int[] symbols, int perKey, int symbol) {
        Set<Integer> found = new TreeSet<>();
        for (int i = 0; i < symbols.length; i++) {
            if (symbols[i] == symbol) {
                found.add(FIRST_KEY + i / perKey);
            }
        }
        return found;
    }

    private void answer() {
        int released = 0;
        Pointer event;
        while ((event = xcb.xcb_wait_for_event(connection)) != null) {
            try {
                int type = event.getByte(0) & 0x7F;
                int time = event.getInt(Xcb.EVENT_TIME);
                if (type == KEY_RELEASE) {
                    released = time;
                } else if (type == KEY_PRESS && time != released) {
                    pressed(Byte.toUnsignedInt(event.getByte(Xcb.EVENT_KEY)), event.getShort(Xcb.EVENT_STATE));
                } else if (type == MAPPING_NOTIFY) {
                    grabMoved(wanted());
                }
            } finally {
                Xcb.free(event);
            }
        }
    }

    private void pressed(int key, int state) {
        KeyStroke keyStroke = grabbed.get(new Pressed(key, state & (SHIFT | CONTROL | ALT)));
        if (keyStroke != null) {
            pressed.accept(keyStroke);
        }
    }
}
