package com.evefarm.tray;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

final class DBusReader {

    private final ByteBuffer buffer;

    DBusReader(ByteBuffer buffer) {
        this.buffer = buffer;
    }

    List<Object> read(String signature) {
        return DBusTypes.split(signature).stream().map(this::readOne).toList();
    }

    void align(int alignment) {
        buffer.position((buffer.position() + alignment - 1) / alignment * alignment);
    }

    private Object readOne(String type) {
        align(DBusTypes.alignment(type));
        return switch (type.charAt(0)) {
            case 'y' -> buffer.get();
            case 'n', 'q' -> buffer.getShort();
            case 'b' -> buffer.getInt() != 0;
            case 'i', 'u', 'h' -> buffer.getInt();
            case 'x', 't' -> buffer.getLong();
            case 'd' -> buffer.getDouble();
            case 's', 'o' -> text(buffer.getInt());
            case 'g' -> text(Byte.toUnsignedInt(buffer.get()));
            case 'v' -> {
                String signature = text(Byte.toUnsignedInt(buffer.get()));
                yield new Variant(signature, readOne(signature));
            }
            case '(', '{' -> read(DBusTypes.inside(type));
            case 'a' -> readArray(type.substring(1));
            default -> throw new IllegalArgumentException("Can't read the type " + type);
        };
    }

    private List<Object> readArray(String type) {
        int length = buffer.getInt();
        align(DBusTypes.alignment(type));
        int end = buffer.position() + length;
        List<Object> items = new ArrayList<>();
        while (buffer.position() < end) {
            items.add(readOne(type));
        }
        return items;
    }

    private String text(int length) {
        byte[] bytes = new byte[length];
        buffer.get(bytes);
        buffer.get();
        return new String(bytes, StandardCharsets.UTF_8);
    }
}
