package com.evefarm.tray;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

record DBusMessage(Type type, int flags, int serial, Map<Field, Object> fields, List<?> body) {

    enum Type { UNKNOWN, CALL, REPLY, ERROR, SIGNAL }

    enum Field {
        UNKNOWN(""), PATH("o"), INTERFACE("s"), MEMBER("s"), ERROR_NAME("s"), REPLY_TO("u"), DESTINATION("s"),
        SENDER("s"), SIGNATURE("g");

        private final String type;

        Field(String type) {
            this.type = type;
        }
    }

    static final int START_LENGTH = 16;
    private static final int NO_REPLY_EXPECTED = 1;
    private static final int NO_AUTO_START = 2;
    private static final byte LITTLE_ENDIAN = 'l';
    private static final byte PROTOCOL_VERSION = 1;
    private static final String HEADER = "yyyyuua(yv)";

    static DBusMessage call(String destination, String path, String interfaceName, String member,
                            String signature, Object... body) {
        Map<Field, Object> fields = new EnumMap<>(Field.class);
        fields.put(Field.DESTINATION, destination);
        fields.put(Field.PATH, path);
        fields.put(Field.INTERFACE, interfaceName);
        fields.put(Field.MEMBER, member);
        return outgoing(Type.CALL, NO_AUTO_START, fields, signature, body);
    }

    DBusMessage reply(String signature, Object... body) {
        return outgoing(Type.REPLY, NO_REPLY_EXPECTED, answerFields(), signature, body);
    }

    DBusMessage error(String name, String text) {
        Map<Field, Object> answer = answerFields();
        answer.put(Field.ERROR_NAME, name);
        return outgoing(Type.ERROR, NO_REPLY_EXPECTED, answer, "s", text);
    }

    private Map<Field, Object> answerFields() {
        Map<Field, Object> answer = new EnumMap<>(Field.class);
        answer.put(Field.REPLY_TO, serial);
        if (fields.containsKey(Field.SENDER)) {
            answer.put(Field.DESTINATION, text(Field.SENDER));
        }
        return answer;
    }

    private static DBusMessage outgoing(Type type, int flags, Map<Field, Object> fields, String signature,
                                        Object... body) {
        if (!signature.isEmpty()) {
            fields.put(Field.SIGNATURE, signature);
        }
        return new DBusMessage(type, flags, 0, fields, List.of(body));
    }

    boolean wantsReply() {
        return type == Type.CALL && (flags & NO_REPLY_EXPECTED) == 0;
    }

    boolean answers(int callSerial) {
        return (type == Type.REPLY || type == Type.ERROR) && Integer.valueOf(callSerial).equals(
                fields.get(Field.REPLY_TO));
    }

    String text(Field field) {
        return (String) fields.getOrDefault(field, "");
    }

    byte[] encode(int newSerial) {
        DBusWriter content = new DBusWriter();
        content.write(text(Field.SIGNATURE), body);
        List<List<Object>> header = new ArrayList<>();
        fields.forEach((field, value) ->
                header.add(List.of((byte) field.ordinal(), new Variant(field.type, value))));

        byte[] contentBytes = content.bytes();
        DBusWriter message = new DBusWriter();
        message.write(HEADER, List.of(LITTLE_ENDIAN, (byte) type.ordinal(), (byte) flags, PROTOCOL_VERSION,
                contentBytes.length, newSerial, header));
        message.align(8);
        message.append(contentBytes);
        return message.bytes();
    }

    static long length(ByteBuffer start) {
        start.order(start.get(0) == LITTLE_ENDIAN ? ByteOrder.LITTLE_ENDIAN : ByteOrder.BIG_ENDIAN);
        long header = START_LENGTH + Integer.toUnsignedLong(start.getInt(12));
        return (header + 7) / 8 * 8 + Integer.toUnsignedLong(start.getInt(4));
    }

    static DBusMessage decode(ByteBuffer bytes) {
        DBusReader reader = new DBusReader(bytes);
        List<Object> header = reader.read(HEADER);
        Map<Field, Object> fields = new EnumMap<>(Field.class);
        for (Object item : (List<?>) header.get(6)) {
            List<?> field = (List<?>) item;
            fields.put(known(Field.values(), (byte) field.get(0)), ((Variant) field.get(1)).value());
        }
        reader.align(8);
        List<Object> body = reader.read((String) fields.getOrDefault(Field.SIGNATURE, ""));
        return new DBusMessage(known(Type.values(), (byte) header.get(1)), (byte) header.get(2),
                (int) header.get(5), fields, body);
    }

    private static <T> T known(T[] values, byte code) {
        return code > 0 && code < values.length ? values[code] : values[0];
    }
}
