package com.evefarm.tray;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class LinuxTray implements AutoCloseable {

    public enum Event { SHOWN, LOST, OPEN, EXIT }

    private static final Logger LOG = Logger.getLogger(LinuxTray.class.getName());
    private static final String WATCHER = "org.kde.StatusNotifierWatcher";
    private static final String WATCHER_PATH = "/StatusNotifierWatcher";
    private static final String WATCHER_CHANGES = "type='signal',sender='" + DBusConnection.BUS + "',interface='"
            + DBusConnection.BUS + "',member='NameOwnerChanged',arg0='" + WATCHER + "'";

    private final TrayItem item;
    private final BiConsumer<LinuxTray, Event> listener;
    private volatile DBusConnection bus;
    private volatile boolean closed;
    private boolean shown;

    private LinuxTray(TrayItem item, BiConsumer<LinuxTray, Event> listener) {
        this.item = item;
        this.listener = listener;
    }

    public static LinuxTray show(String title, String tooltip, List<BufferedImage> icons,
                                 BiConsumer<LinuxTray, Event> listener) {
        return show(DBusConnection.sessionSocket(System.getenv("DBUS_SESSION_BUS_ADDRESS"),
                System.getenv("XDG_RUNTIME_DIR")), new TrayItem(title, tooltip, icons), listener);
    }

    static LinuxTray show(Optional<Path> bus, TrayItem item, BiConsumer<LinuxTray, Event> listener) {
        LinuxTray tray = new LinuxTray(item, listener);
        Thread thread = new Thread(() -> bus.ifPresent(tray::stayOn), "tray-icon");
        thread.setDaemon(true);
        thread.start();
        return tray;
    }

    private void stayOn(Path socket) {
        try (DBusConnection connection = DBusConnection.open(socket)) {
            bus = connection;
            if (closed) {
                return;
            }
            bus.callBus("AddMatch", "s", WATCHER_CHANGES);
            bus.send(registration());
            while (true) {
                handle(bus.receive());
            }
        } catch (IOException | RuntimeException e) {
            if (!closed) {
                LOG.log(Level.INFO, "Isolated Tech can't stay in the system tray", e);
            }
        } finally {
            if (shown && !closed) {
                listener.accept(this, Event.LOST);
            }
        }
    }

    private static DBusMessage registration() {
        return DBusMessage.call(WATCHER, WATCHER_PATH, WATCHER, "RegisterStatusNotifierItem", "s", TrayItem.PATH);
    }

    private void handle(DBusMessage message) throws IOException {
        if (message.type() == DBusMessage.Type.SIGNAL) {
            if (watcherIsBack(message)) {
                bus.send(registration());
            }
            return;
        }
        if (message.type() != DBusMessage.Type.CALL) {
            return;
        }
        if (message.wantsReply()) {
            bus.send(item.answer(message));
        }
        if (!shown && item.isShownBy(message)) {
            shown = true;
            listener.accept(this, Event.SHOWN);
        }
        item.clicks(message).forEach(event -> listener.accept(this, event));
    }

    private static boolean watcherIsBack(DBusMessage signal) {
        return "NameOwnerChanged".equals(signal.text(DBusMessage.Field.MEMBER))
                && signal.body().size() == 3 && !"".equals(signal.body().getLast());
    }

    @Override
    public void close() {
        closed = true;
        DBusConnection current = bus;
        if (current != null) {
            current.close();
        }
    }
}
