package com.evefarm.tray;

import com.evefarm.tray.DBusMessage.Field;
import com.evefarm.tray.DBusMessage.Type;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import java.io.EOFException;
import java.io.IOException;
import java.net.StandardProtocolFamily;
import java.net.UnixDomainSocketAddress;
import java.nio.ByteBuffer;
import java.nio.channels.ServerSocketChannel;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

@EnabledOnOs(OS.LINUX)
@Timeout(20)
class LinuxTrayTest {

    private static final String BUS = "org.freedesktop.DBus";
    private static final String WATCHER = "org.kde.StatusNotifierWatcher";
    private static final String ITEM = "org.kde.StatusNotifierItem";

    @TempDir
    Path folder;

    private final BlockingQueue<LinuxTray.Event> events = new LinkedBlockingQueue<>();
    private ServerSocketChannel server;
    private SocketChannel client;
    private int lastSerial;

    @BeforeEach
    void startTheBus() throws IOException {
        server = ServerSocketChannel.open(StandardProtocolFamily.UNIX).bind(UnixDomainSocketAddress.of(socket()));
    }

    @AfterEach
    void stopTheBus() throws IOException {
        server.close();
        if (client != null) {
            client.close();
        }
    }

    private Path socket() {
        return folder.resolve("bus");
    }

    private LinuxTray show(BiConsumer<LinuxTray, LinuxTray.Event> listener) {
        return LinuxTray.show(Optional.of(socket()), new TrayItem("Isolated Tech", "Isolated Tech 1.0", List.of()),
                listener);
    }

    private LinuxTray show() {
        return show((tray, event) -> events.add(event));
    }

    private void letItIn() throws IOException {
        client = server.accept();
        assertEquals("\0AUTH EXTERNAL\r\n", read(16));
        say("DATA\r\n");
        assertEquals("DATA\r\n", read(6));
        say("OK 0123456789abcdef0123456789abcdef\r\n");
        assertEquals("BEGIN\r\n", read(7));
        DBusMessage hello = receive();
        assertEquals("Hello", hello.text(Field.MEMBER));
        signal("NameAcquired", "s", ":1.9");
        send(hello.reply("s", ":1.9"));
        DBusMessage rule = receive();
        assertEquals("AddMatch", rule.text(Field.MEMBER));
        send(rule.reply(""));
    }

    private void letItInAndRegister() throws IOException {
        letItIn();
        DBusMessage registration = receive();
        assertRegistration(registration);
        send(registration.reply(""));
    }

    private static void assertRegistration(DBusMessage registration) {
        assertEquals("RegisterStatusNotifierItem", registration.text(Field.MEMBER));
        assertEquals(WATCHER, registration.text(Field.DESTINATION));
        assertEquals(List.of("/StatusNotifierItem"), registration.body());
    }

    private String read(int length) throws IOException {
        return new String(readBytes(length).array(), StandardCharsets.US_ASCII);
    }

    private ByteBuffer readBytes(int length) throws IOException {
        ByteBuffer bytes = ByteBuffer.allocate(length);
        while (bytes.hasRemaining()) {
            if (client.read(bytes) < 0) {
                throw new EOFException();
            }
        }
        return bytes.flip();
    }

    private void say(String text) throws IOException {
        client.write(ByteBuffer.wrap(text.getBytes(StandardCharsets.US_ASCII)));
    }

    private DBusMessage receive() throws IOException {
        ByteBuffer start = readBytes(DBusMessage.START_LENGTH);
        int length = (int) DBusMessage.length(start);
        ByteBuffer rest = readBytes(length - DBusMessage.START_LENGTH);
        return DBusMessage.decode(ByteBuffer.allocate(length).order(start.order()).put(start).put(rest).flip());
    }

    private void send(DBusMessage message) throws IOException {
        lastSerial++;
        client.write(ByteBuffer.wrap(message.encode(lastSerial)));
    }

    private DBusMessage ask(String member, String signature, Object... body) throws IOException {
        DBusMessage call = DBusMessage.call(":1.9", "/StatusNotifierItem", "", member, signature, body);
        call.fields().put(Field.SENDER, ":1.5");
        send(call);
        DBusMessage answer = receive();
        assertEquals(lastSerial, answer.fields().get(Field.REPLY_TO));
        assertEquals(":1.5", answer.text(Field.DESTINATION));
        return answer;
    }

    private void watcherChanged(String before, String after) throws IOException {
        signal("NameOwnerChanged", "sss", WATCHER, before, after);
    }

    private void signal(String member, String signature, Object... body) throws IOException {
        DBusMessage signal = DBusMessage.call(":1.9", "/org/freedesktop/DBus", BUS, member, signature, body);
        send(new DBusMessage(Type.SIGNAL, 1, 0, signal.fields(), signal.body()));
    }

    private LinuxTray.Event nextEvent() throws InterruptedException {
        return events.poll(5, TimeUnit.SECONDS);
    }

    @Test
    void theAppHidesOnlyWhenAPanelShowsTheIcon() throws Exception {
        try (LinuxTray _ = show()) {
            letItInAndRegister();
            ask("Get", "ss", ITEM, "Id");
            ask("Introspect", "");
            assertNull(events.poll(), "the service without a panel");

            ask("GetAll", "s", ITEM);
            assertEquals(LinuxTray.Event.SHOWN, nextEvent());
            ask("GetAll", "s", ITEM);
            ask("Ping", "");
            assertNull(events.poll(), "it is shown only once");
        }
    }

    @Test
    void theClickIsAnsweredBeforeTheAppTakesTheIconAway() throws Exception {
        try (LinuxTray _ = show((tray, event) -> {
            events.add(event);
            if (event == LinuxTray.Event.OPEN) {
                tray.close();
            }
        })) {
            letItInAndRegister();
            ask("GetAll", "s", ITEM);
            assertEquals(LinuxTray.Event.SHOWN, nextEvent());
            assertEquals(Type.REPLY, ask("Activate", "ii", 10, 20).type());
            assertEquals(LinuxTray.Event.OPEN, nextEvent());
            assertThrows(EOFException.class, this::receive);
        }
        assertNull(events.poll(200, TimeUnit.MILLISECONDS), "an icon taken away on purpose isn't lost");
    }

    @Test
    void exitIsHeardFromTheMenu() throws Exception {
        try (LinuxTray _ = show()) {
            letItInAndRegister();
            ask("Event", "isvu", 3, "hovered", Variant.of(""), 1);
            ask("Event", "isvu", 3, "clicked", Variant.of(""), 2);
            assertEquals(LinuxTray.Event.EXIT, nextEvent());
        }
    }

    @Test
    void theIconComesBackWhenTheTrayServiceStartsAgain() throws Exception {
        try (LinuxTray _ = show()) {
            letItInAndRegister();
            ask("GetAll", "s", ITEM);
            assertEquals(LinuxTray.Event.SHOWN, nextEvent());
            watcherChanged(":1.2", "");
            watcherChanged("", ":1.30");
            assertRegistration(receive());
            ask("GetAll", "s", ITEM);
            assertNull(events.poll(), "the window is hidden already");
        }
    }

    @Test
    void withoutATrayServiceTheIconWaitsForOne() throws Exception {
        try (LinuxTray _ = show()) {
            letItIn();
            DBusMessage registration = receive();
            send(registration.error(BUS + ".Error.ServiceUnknown", "There is no tray"));
            watcherChanged("", ":1.30");
            assertRegistration(receive());
            assertNull(events.poll());
        }
    }

    @Test
    void theAppHearsWhenItsIconIsLost() throws Exception {
        show();
        letItInAndRegister();
        ask("GetAll", "s", ITEM);
        assertEquals(LinuxTray.Event.SHOWN, nextEvent());
        client.close();
        assertEquals(LinuxTray.Event.LOST, nextEvent());
    }

    @Test
    void anIconNobodyShowedIsNotLost() throws Exception {
        show();
        letItInAndRegister();
        client.close();
        assertNull(events.poll(300, TimeUnit.MILLISECONDS));
    }

    @Test
    void theSessionBusIsFoundFromItsAddress() {
        assertEquals(Optional.of(Path.of("/run/user/1000/bus")),
                DBusConnection.sessionSocket("unix:path=/run/user/1000/bus", null));
        assertEquals(Optional.of(Path.of("/tmp/my bus+1")), DBusConnection.sessionSocket(
                "tcp:host=localhost,port=1;unix:guid=12ab,path=/tmp/my%20bus+1", "/run/user/1000"));
        assertEquals(Optional.of(Path.of("/run/user/1000/bus")),
                DBusConnection.sessionSocket(null, "/run/user/1000"));
        assertEquals(Optional.empty(), DBusConnection.sessionSocket("unix:abstract=/tmp/dbus-1", "/run/user/1000"));
        assertEquals(Optional.empty(), DBusConnection.sessionSocket("", null));
    }
}
