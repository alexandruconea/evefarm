package com.evefarm.tray;

import com.evefarm.tray.DBusMessage.Field;
import com.evefarm.tray.DBusMessage.Type;
import org.junit.jupiter.api.Test;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DBusMessageTest {

    private static final String CALL_BY_GLIB = """
            6c01020147000000020000008400000001016f00160000002f5374617475734e6f746966696572576174636865720000
            020173001f0000006f72672e667265656465736b746f702e444275732e50726f7065727469657300060173001d000000
            6f72672e6b64652e5374617475734e6f7469666965725761746368657200000008016700027373000301730003000000
            47657400000000001d0000006f72672e6b64652e5374617475734e6f746966696572576174636865720000001e000000
            49735374617475734e6f746966696572486f73745265676973746572656400""";

    private static final String PROPERTIES_BY_GLIB = """
            6c020101e5000000090000002800000006017300040000003a312e35000000000801670005617b73767d000000000000
            0501750029000000dd000000000000000200000049640001730000000d00000069736f6c617465642d74656368000000
            0a0000004974656d49734d656e7500016200000000000000040000004d656e7500016f00080000002f4d656e75426172
            00000000000000000a00000049636f6e5069786d61700007612869696179290014000000000000000100000002000000
            08000000ff010203800405060000000007000000546f6f6c546970000c28736128696961792973732900000000000000
            000000000000000000000000000000001000000049736f6c61746564205465636820c3a9000000000000000000""";

    private static final String MENU_BY_GLIB = """
            6c020101a80000000a0000003000000006017300040000003a312e3500000000080167000b752869617b73767d617629
            0000000000000000050175002900000001000000000000000000000024000000100000006368696c6472656e2d646973
            706c617900017300070000007375626d656e7500700000000a2869617b73767d61762900000000000100000019000000
            050000006c6162656c00017300000000040000004f70656e00000000000000000a2869617b73767d6176290000000000
            020000001a00000004000000747970650001730009000000736570617261746f7200000000000000""";

    private static final String EVENTS_BY_GLIB = """
            6c010001440000004d0000007b00000007017300040000003a312e350000000001016f00080000002f4d656e75426172
            00000000000000000201730016000000636f6d2e63616e6f6e6963616c2e646275736d656e7500000601730004000000
            3a312e370000000008016700076128697376752900000000030173000a0000004576656e7447726f7570000000000000
            3c000000000000000300000007000000636c69636b65640001730000000000000000000087d612000100000007000000
            686f766572656400016900000000000000286bee""";

    private static final String EVENTS_BY_GLIB_THE_OTHER_WAY_ROUND = """
            42010001000000440000004d0000007b07017300000000043a312e350000000001016f00000000082f4d656e75426172
            00000000000000000201730000000016636f6d2e63616e6f6e6963616c2e646275736d656e7500000601730000000004
            3a312e370000000008016700076128697376752900000000030173000000000a4576656e7447726f7570000000000000
            0000003c000000000000000300000007636c69636b6564000173000000000000000000000012d6870000000100000007
            686f7665726564000169000000000000ee6b2800""";

    private static final DBusMessage QUESTION = new DBusMessage(Type.CALL, 0, 41, Map.of(Field.SENDER, ":1.5"),
            List.of());

    private static byte[] bytes(String hex) {
        return HexFormat.of().parseHex(hex.replaceAll("\\s", ""));
    }

    private static DBusMessage decoded(byte[] bytes) {
        ByteBuffer message = ByteBuffer.wrap(bytes);
        assertEquals(bytes.length, DBusMessage.length(message));
        return DBusMessage.decode(message);
    }

    private static byte[] body(byte[] message) {
        int length = ByteBuffer.wrap(message).order(ByteOrder.LITTLE_ENDIAN).getInt(4);
        return Arrays.copyOfRange(message, message.length - length, message.length);
    }

    @Test
    void aCallIsTheSameAsTheOneMadeByGlib() {
        DBusMessage call = DBusMessage.call("org.kde.StatusNotifierWatcher", "/StatusNotifierWatcher",
                "org.freedesktop.DBus.Properties", "Get", "ss", "org.kde.StatusNotifierWatcher",
                "IsStatusNotifierHostRegistered");
        byte[] written = call.encode(2);
        byte[] byGlib = bytes(CALL_BY_GLIB);

        assertEquals(byGlib.length, written.length);
        assertArrayEquals(body(byGlib), body(written));
        assertEquals(decoded(byGlib), decoded(written));
        assertEquals(Type.CALL, decoded(written).type());
        assertEquals(2, decoded(written).serial());
        assertEquals("Get", decoded(written).text(Field.MEMBER));
    }

    @Test
    void propertiesAreTheSameAsTheOnesWrittenByGlib() {
        Map<String, Variant> properties = new LinkedHashMap<>();
        properties.put("Id", Variant.of("isolated-tech"));
        properties.put("ItemIsMenu", Variant.of(false));
        properties.put("Menu", new Variant("o", "/MenuBar"));
        properties.put("IconPixmap", new Variant("a(iiay)", List.of(
                List.of(1, 2, new byte[]{(byte) 255, 1, 2, 3, (byte) 128, 4, 5, 6}))));
        properties.put("ToolTip", new Variant("(sa(iiay)ss)", List.of("", List.of(), "Isolated Tech é", "")));
        byte[] written = QUESTION.reply("a{sv}", properties).encode(9);

        assertArrayEquals(body(bytes(PROPERTIES_BY_GLIB)), body(written));
        assertEquals(decoded(bytes(PROPERTIES_BY_GLIB)), decoded(written));
        assertTrue(decoded(written).answers(41));
        assertFalse(decoded(written).answers(40));
        assertFalse(decoded(written).wantsReply());
    }

    @Test
    void aMenuIsTheSameAsTheOneWrittenByGlib() {
        Variant open = new Variant("(ia{sv}av)", List.of(1, Map.of("label", Variant.of("Open")), List.of()));
        Variant line = new Variant("(ia{sv}av)", List.of(2, Map.of("type", Variant.of("separator")), List.of()));
        byte[] written = QUESTION.reply("u(ia{sv}av)", 1,
                List.of(0, Map.of("children-display", Variant.of("submenu")), List.of(open, line))).encode(10);

        assertArrayEquals(body(bytes(MENU_BY_GLIB)), body(written));
    }

    @Test
    void messagesAreReadInBothByteOrders() {
        for (String hex : List.of(EVENTS_BY_GLIB, EVENTS_BY_GLIB_THE_OTHER_WAY_ROUND)) {
            DBusMessage events = decoded(bytes(hex));
            assertEquals("EventGroup", events.text(Field.MEMBER));
            assertEquals("/MenuBar", events.text(Field.PATH));
            assertTrue(events.wantsReply());
            assertEquals(List.of(List.of(List.of(3, "clicked", Variant.of(""), 1_234_567),
                    List.of(1, "hovered", Variant.of(0), (int) 4_000_000_000L))), events.body());
        }
    }

    @Test
    void aLongMessageKeepsAllItsBytes() {
        byte[] icon = new byte[300_000];
        Arrays.fill(icon, (byte) 7);
        List<?> read = decoded(QUESTION.reply("(iay)", List.of(5, icon)).encode(1)).body();

        List<?> bytes = (List<?>) ((List<?>) read.getFirst()).get(1);
        assertEquals(300_000, bytes.size());
        assertTrue(bytes.stream().allMatch(Byte.valueOf((byte) 7)::equals));
    }

    @Test
    void aMessageWithTooFewValuesIsNotWritten() {
        DBusMessage reply = QUESTION.reply("ss", "only one");
        assertThrows(IllegalArgumentException.class, () -> reply.encode(1));
    }
}
