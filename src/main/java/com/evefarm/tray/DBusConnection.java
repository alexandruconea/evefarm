package com.evefarm.tray;

import java.io.EOFException;
import java.io.IOException;
import java.net.URLDecoder;
import java.net.UnixDomainSocketAddress;
import java.nio.ByteBuffer;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Optional;

final class DBusConnection implements AutoCloseable {

    static final String BUS = "org.freedesktop.DBus";
    private static final String BUS_PATH = "/org/freedesktop/DBus";
    private static final int LONGEST_MESSAGE = 1 << 24;

    private final SocketChannel channel;
    private int lastSerial;

    private DBusConnection(SocketChannel channel) {
        this.channel = channel;
    }

    static DBusConnection open(Path socket) throws IOException {
        DBusConnection connection = new DBusConnection(SocketChannel.open(UnixDomainSocketAddress.of(socket)));
        try {
            connection.logIn();
            return connection;
        } catch (IOException | RuntimeException e) {
            connection.close();
            throw e;
        }
    }

    static Optional<Path> sessionSocket(String address, String runtimeDirectory) {
        if (address == null || address.isBlank()) {
            return Optional.ofNullable(runtimeDirectory).map(directory -> Path.of(directory, "bus"));
        }
        return Arrays.stream(address.split(";"))
                .filter(way -> way.startsWith("unix:"))
                .flatMap(way -> Arrays.stream(way.substring("unix:".length()).split(",")))
                .filter(option -> option.startsWith("path="))
                .map(option -> option.substring("path=".length()).replace("+", "%2B"))
                .map(path -> Path.of(URLDecoder.decode(path, StandardCharsets.UTF_8)))
                .findFirst();
    }

    private void logIn() throws IOException {
        say("\0AUTH EXTERNAL");
        expect("DATA");
        say("DATA");
        expect("OK");
        say("BEGIN");
        callBus("Hello", "");
    }

    private void say(String line) throws IOException {
        write((line + "\r\n").getBytes(StandardCharsets.US_ASCII));
    }

    private void expect(String word) throws IOException {
        StringBuilder line = new StringBuilder();
        while (!line.toString().endsWith("\r\n")) {
            line.append((char) read(1).get());
        }
        if (!line.toString().startsWith(word)) {
            throw new IOException("The session bus answered " + line.toString().trim() + " instead of " + word);
        }
    }

    void callBus(String member, String signature, Object... body) throws IOException {
        send(DBusMessage.call(BUS, BUS_PATH, BUS, member, signature, body));
        DBusMessage answer = receive();
        while (!answer.answers(lastSerial)) {
            answer = receive();
        }
        if (answer.type() == DBusMessage.Type.ERROR) {
            throw new IOException("The session bus refused " + member + ": "
                    + answer.text(DBusMessage.Field.ERROR_NAME));
        }
    }

    void send(DBusMessage message) throws IOException {
        lastSerial++;
        write(message.encode(lastSerial));
    }

    DBusMessage receive() throws IOException {
        ByteBuffer start = read(DBusMessage.START_LENGTH);
        long length = DBusMessage.length(start);
        if (length > LONGEST_MESSAGE) {
            throw new IOException("The session bus sent a message of " + length + " bytes");
        }
        ByteBuffer message = ByteBuffer.allocate((int) length).order(start.order()).put(start);
        fill(message);
        return DBusMessage.decode(message.flip());
    }

    private ByteBuffer read(int length) throws IOException {
        ByteBuffer bytes = ByteBuffer.allocate(length);
        fill(bytes);
        return bytes.flip();
    }

    private void fill(ByteBuffer bytes) throws IOException {
        while (bytes.hasRemaining()) {
            if (channel.read(bytes) < 0) {
                throw new EOFException("The session bus closed the connection");
            }
        }
    }

    private void write(byte[] bytes) throws IOException {
        ByteBuffer rest = ByteBuffer.wrap(bytes);
        while (rest.hasRemaining()) {
            channel.write(rest);
        }
    }

    @Override
    public void close() {
        try {
            channel.close();
        } catch (IOException ignored) {
        }
    }
}
