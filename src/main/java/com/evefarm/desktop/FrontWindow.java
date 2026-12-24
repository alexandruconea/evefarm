package com.evefarm.desktop;

import com.evefarm.util.Platform;
import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef.HWND;

import java.nio.charset.StandardCharsets;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class FrontWindow {

    private static final Logger LOG = Logger.getLogger(FrontWindow.class.getName());
    private static final int LONGEST_TITLE = 512;
    private static final int ANY_TYPE = 0;

    private Xcb xcb;
    private Pointer connection;
    private int root;
    private int active;
    private int name;
    private boolean failed;

    public String title() {
        if (failed) {
            return "";
        }
        try {
            return Platform.isWindows() ? onWindows() : Platform.isLinux() ? onX11() : "";
        } catch (LinkageError | RuntimeException e) {
            LOG.log(Level.WARNING, "Couldn't read which window is in front", e);
            failed = true;
            return "";
        }
    }

    private static String onWindows() {
        HWND front = User32.INSTANCE.GetForegroundWindow();
        char[] title = new char[LONGEST_TITLE];
        return front == null ? "" : new String(title, 0, User32.INSTANCE.GetWindowText(front, title, title.length));
    }

    private String onX11() {
        if (connection == null) {
            connect();
        }
        byte[] window = property(root, active);
        if (window.length < Integer.BYTES) {
            return "";
        }
        int id = window[0] & 0xFF | (window[1] & 0xFF) << 8 | (window[2] & 0xFF) << 16 | (window[3] & 0xFF) << 24;
        return id == 0 ? "" : new String(property(id, name), StandardCharsets.UTF_8);
    }

    private void connect() {
        xcb = Xcb.load();
        connection = xcb.xcb_connect(null, null);
        if (xcb.xcb_connection_has_error(connection) != 0) {
            throw new IllegalStateException("There is no X11 display to ask");
        }
        root = Xcb.rootWindow(xcb.xcb_get_setup(connection));
        active = atom("_NET_ACTIVE_WINDOW");
        name = atom("_NET_WM_NAME");
    }

    private int atom(String text) {
        Pointer reply = xcb.xcb_intern_atom_reply(connection, xcb.xcb_intern_atom(connection, 0, text.length(), text),
                null);
        try {
            return reply == null ? 0 : reply.getInt(8);
        } finally {
            Xcb.free(reply);
        }
    }

    private byte[] property(int window, int property) {
        Pointer reply = xcb.xcb_get_property_reply(connection, xcb.xcb_get_property(connection, 0, window, property,
                ANY_TYPE, 0, LONGEST_TITLE / Integer.BYTES), null);
        try {
            return reply == null ? new byte[0] : reply.getByteArray(Xcb.REPLY_HEADER,
                    reply.getInt(16) * Byte.toUnsignedInt(reply.getByte(1)) / Byte.SIZE);
        } finally {
            Xcb.free(reply);
        }
    }
}
