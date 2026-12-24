package com.evefarm.desktop;

import com.sun.jna.Library;
import com.sun.jna.Native;
import com.sun.jna.Pointer;

interface Xcb extends Library {

    int EVENT_KEY = 1;
    int EVENT_TIME = 4;
    int EVENT_STATE = 28;
    int REPLY_HEADER = 32;

    Pointer xcb_connect(String display, Pointer screen);

    int xcb_connection_has_error(Pointer connection);

    int xcb_get_file_descriptor(Pointer connection);

    Pointer xcb_get_setup(Pointer connection);

    void xcb_disconnect(Pointer connection);

    Pointer xcb_wait_for_event(Pointer connection);

    Pointer xcb_request_check(Pointer connection, int request);

    int xcb_grab_key_checked(Pointer connection, int ownerEvents, int window, int modifiers, int key, int pointerMode,
                             int keyboardMode);

    int xcb_ungrab_key_checked(Pointer connection, int key, int window, int modifiers);

    int xcb_get_keyboard_mapping(Pointer connection, int first, int count);

    Pointer xcb_get_keyboard_mapping_reply(Pointer connection, int request, Pointer error);

    int xcb_intern_atom(Pointer connection, int onlyIfExists, int length, String name);

    Pointer xcb_intern_atom_reply(Pointer connection, int request, Pointer error);

    int xcb_get_property(Pointer connection, int delete, int window, int property, int type, int offset, int length);

    Pointer xcb_get_property_reply(Pointer connection, int request, Pointer error);

    static Xcb load() {
        return Native.load("xcb", Xcb.class);
    }

    static int rootWindow(Pointer setup) {
        int vendor = Math.ceilDiv(Short.toUnsignedInt(setup.getShort(24)), 4) * 4;
        int formats = Byte.toUnsignedInt(setup.getByte(29)) * 8;
        return setup.getInt(40L + vendor + formats);
    }

    static void free(Pointer memory) {
        if (memory != null) {
            Native.free(Pointer.nativeValue(memory));
        }
    }
}
