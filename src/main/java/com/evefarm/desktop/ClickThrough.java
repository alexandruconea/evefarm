package com.evefarm.desktop;

import com.evefarm.util.Platform;
import com.sun.jna.Library;
import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.platform.unix.X11;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef.HWND;
import com.sun.jna.platform.win32.WinUser;

import java.awt.Window;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class ClickThrough {

    interface Xext extends Library {

        void XShapeCombineRectangles(X11.Display display, X11.Window window, int kind, int x, int y,
                                     Pointer rectangles, int count, int operation, int ordering);

        void XShapeCombineMask(X11.Display display, X11.Window window, int kind, int x, int y, X11.Pixmap mask,
                               int operation);
    }

    private static final class X {

        private static final X11.Display DISPLAY = X11.INSTANCE.XOpenDisplay(null);
        private static final Xext SHAPES = Native.load("Xext", Xext.class);
    }

    private static final Logger LOG = Logger.getLogger(ClickThrough.class.getName());
    private static final long NEVER_ACTIVE = 0x08000000L;

    public static boolean set(Window window, boolean through) {
        try {
            if (Platform.isWindows()) {
                onWindows(window, through);
            } else if (Platform.isLinux()) {
                onX11(window, through);
            } else {
                return !through;
            }
            return true;
        } catch (LinkageError | RuntimeException e) {
            LOG.log(Level.WARNING, "Clicks can't pass through a window here", e);
            return !through;
        }
    }

    private static void onX11(Window window, boolean through) {
        if (X.DISPLAY == null) {
            throw new IllegalStateException("There is no X11 display to ask");
        }
        X11.Window target = new X11.Window(Native.getWindowID(window));
        if (through) {
            X.SHAPES.XShapeCombineRectangles(X.DISPLAY, target, X11.Xext.ShapeInput, 0, 0, null, 0,
                    X11.Xext.ShapeSet, 0);
        } else {
            X.SHAPES.XShapeCombineMask(X.DISPLAY, target, X11.Xext.ShapeInput, 0, 0, X11.Pixmap.None,
                    X11.Xext.ShapeSet);
        }
        X11.INSTANCE.XFlush(X.DISPLAY);
    }

    private static void onWindows(Window window, boolean through) {
        HWND target = new HWND(Native.getWindowPointer(window));
        long style = User32.INSTANCE.GetWindowLongPtr(target, WinUser.GWL_EXSTYLE).longValue();
        User32.INSTANCE.SetWindowLongPtr(target, WinUser.GWL_EXSTYLE, new Pointer(style(style, through)));
    }

    static long style(long style, boolean through) {
        long always = style | WinUser.WS_EX_LAYERED | NEVER_ACTIVE;
        return through ? always | WinUser.WS_EX_TRANSPARENT : always & ~WinUser.WS_EX_TRANSPARENT;
    }

    private ClickThrough() {
    }
}
