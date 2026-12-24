package com.evefarm.tray;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

final class DBusWriter {

    private ByteBuffer buffer = ByteBuffer.allocate(512).order(ByteOrder.LITTLE_ENDIAN);

    void write(String signature, List<?> values) {
        List<String> types = DBusTypes.split(signature);
        if (types.size() != values.size()) {
            throw new IllegalArgumentException(values.size() + " values for the types " + signature);
        }
        for (int i = 0; i < types.size(); i++) {
            write(types.get(i), values.get(i));
        }
    }

    void align(int alignment) {
        while (buffer.position() % alignment != 0) {
            room(1).put((byte) 0);
        }
    }

    void append(byte[] bytes) {
        room(bytes.length).put(bytes);
    }

    byte[] bytes() {
        byte[] bytes = new byte[buffer.position()];
        buffer.get(0, bytes);
        return bytes;
    }

    private void write(String type, Object value) {
        align(DBusTypes.alignment(type));
        switch (type.charAt(0)) {
            case 'y' -> room(1).put((byte) value);
            case 'b' -> room(4).putInt((boolean) value ? 1 : 0);
            case 'i', 'u' -> room(4).putInt((int) value);
            case 's', 'o' -> {
                byte[] text = ((String) value).getBytes(StandardCharsets.UTF_8);
                room(4).putInt(text.length);
                append(text);
                room(1).put((byte) 0);
            }
            case 'g' -> writeSignature((String) value);
            case 'v' -> {
                Variant variant = (Variant) value;
                writeSignature(variant.signature());
                write(variant.signature(), variant.value());
            }
            case '(' -> write(DBusTypes.inside(type), (List<?>) value);
            case '{' -> {
                Map.Entry<?, ?> entry = (Map.Entry<?, ?>) value;
                write(DBusTypes.inside(type), List.of(entry.getKey(), entry.getValue()));
            }
            case 'a' -> writeArray(type.substring(1), value);
            default -> throw new IllegalArgumentException("Can't write the type " + type);
        }
    }

    private void writeSignature(String signature) {
        byte[] text = signature.getBytes(StandardCharsets.US_ASCII);
        room(1).put((byte) text.length);
        append(text);
        room(1).put((byte) 0);
    }

    private void writeArray(String type, Object value) {
        int length = room(4).position();
        buffer.putInt(0);
        align(DBusTypes.alignment(type));
        int start = buffer.position();
        switch (value) {
            case byte[] bytes -> append(bytes);
            case Map<?, ?> map -> map.entrySet().forEach(entry -> write(type, entry));
            default -> ((List<?>) value).forEach(item -> write(type, item));
        }
        buffer.putInt(length, buffer.position() - start);
    }

    private ByteBuffer room(int bytes) {
        if (buffer.remaining() < bytes) {
            int capacity = Math.max(buffer.capacity() * 2, buffer.position() + bytes);
            buffer = ByteBuffer.allocate(capacity).order(buffer.order()).put(buffer.flip());
        }
        return buffer;
    }
}
