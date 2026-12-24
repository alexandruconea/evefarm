package com.evefarm.tray;

import com.evefarm.tray.DBusMessage.Field;
import com.evefarm.tray.DBusMessage.Type;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import javax.xml.parsers.DocumentBuilderFactory;
import java.awt.image.BufferedImage;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TrayItemTest {

    private static final String ITEM = "org.kde.StatusNotifierItem";
    private static final String MENU = "com.canonical.dbusmenu";
    private static final Map<String, Object> SAMPLES = Map.of("i", 0, "u", 0, "s", "label", "v", Variant.of(""),
            "as", List.of(), "ai", List.of(), "a(isvu)", List.of());

    private final TrayItem item = new TrayItem("Isolated Tech", "Isolated Tech 1.0", List.of(pixel()));

    private static BufferedImage pixel() {
        BufferedImage pixel = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
        pixel.setRGB(0, 0, 0x80112233);
        return pixel;
    }

    private static DBusMessage call(String member, Object... body) {
        return DBusMessage.call("", "/StatusNotifierItem", "", member, "", body);
    }

    private Object answer(String member, Object... body) {
        DBusMessage answer = item.answer(call(member, body));
        assertEquals(Type.REPLY, answer.type(), answer.body().toString());
        return answer.body().getLast();
    }

    private String refusal(String member, Object... body) {
        DBusMessage answer = item.answer(call(member, body));
        assertEquals(Type.ERROR, answer.type());
        return answer.text(Field.ERROR_NAME);
    }

    @Test
    void theIconSaysWhoItIs() {
        assertEquals(Variant.of("isolated-tech"), answer("Get", ITEM, "Id"));
        assertEquals(Variant.of("Isolated Tech"), answer("Get", ITEM, "Title"));
        assertEquals(new Variant("(sa(iiay)ss)", List.of("", List.of(), "Isolated Tech 1.0", "")),
                answer("Get", ITEM, "ToolTip"));
    }

    @Test
    void thePictureIsSentWithTransparencyFirst() {
        Variant pictures = (Variant) answer("Get", ITEM, "IconPixmap");
        List<?> picture = (List<?>) ((List<?>) pictures.value()).getFirst();
        assertEquals(List.of(1, 1), picture.subList(0, 2));
        assertArrayEquals(new byte[]{(byte) 0x80, 0x11, 0x22, 0x33}, (byte[]) picture.get(2));
    }

    @Test
    void onlyAPanelThatReadsThePictureShowsTheIcon() {
        assertTrue(item.isShownBy(call("GetAll", ITEM)));
        assertTrue(item.isShownBy(call("Get", ITEM, "IconPixmap")));
        assertFalse(item.isShownBy(call("Get", ITEM, "Id")));
        assertFalse(item.isShownBy(call("GetAll", MENU)));
        assertFalse(item.isShownBy(call("Introspect")));
    }

    @Test
    void theMenuHasOpenAndExit() {
        assertEquals(List.of(0, Map.of("children-display", Variant.of("submenu")), List.of(
                        entry(1, Map.of("label", Variant.of("Open"))),
                        entry(2, Map.of("type", Variant.of("separator"))),
                        entry(3, Map.of("label", Variant.of("Exit"))))),
                answer("GetLayout", 0, -1, List.of()));
        assertEquals(List.of(0, Map.of(), List.of(entry(1, Map.of()), entry(2, Map.of("type",
                Variant.of("separator"))), entry(3, Map.of()))), answer("GetLayout", 0, 1, List.of("type")));
        assertEquals(List.of(0, Map.of("children-display", Variant.of("submenu")), List.of()),
                answer("GetLayout", 0, 0, List.of()));
        assertEquals(List.of(3, Map.of("label", Variant.of("Exit")), List.of()),
                answer("GetLayout", 3, -1, List.of()));
        assertEquals(List.of(List.of(1, Map.of("label", Variant.of("Open"))),
                List.of(3, Map.of("label", Variant.of("Exit")))),
                answer("GetGroupProperties", List.of(1, 3, 99), List.of("label")));
        assertEquals(4, ((List<?>) answer("GetGroupProperties", List.of(), List.of())).size());
        assertEquals(Variant.of("Exit"), answer("GetProperty", 3, "label"));
    }

    private static Variant entry(int id, Map<String, Variant> properties) {
        return new Variant("(ia{sv}av)", List.of(id, properties, List.of()));
    }

    @Test
    void aClickOpensTheAppAndTheMenuOpensOrEndsIt() {
        Variant nothing = Variant.of("");
        assertEquals(List.of(LinuxTray.Event.OPEN), item.clicks(call("Activate", 10, 20)));
        assertEquals(List.of(LinuxTray.Event.OPEN), item.clicks(call("Event", 1, "clicked", nothing, 5)));
        assertEquals(List.of(LinuxTray.Event.EXIT), item.clicks(call("Event", 3, "clicked", nothing, 5)));
        assertEquals(List.of(), item.clicks(call("Event", 3, "hovered", nothing, 5)));
        assertEquals(List.of(), item.clicks(call("Event", 2, "clicked", nothing, 5)));
        assertEquals(List.of(LinuxTray.Event.EXIT), item.clicks(call("EventGroup", List.of(
                List.of(1, "hovered", nothing, 5), List.of(3, "clicked", nothing, 6)))));
        assertEquals(List.of(), item.clicks(call("ContextMenu", 10, 20)));
    }

    @Test
    void whatIsNotThereIsRefusedWithoutHarm() {
        assertEquals("org.freedesktop.DBus.Error.UnknownMethod", refusal("Fly"));
        assertEquals("org.freedesktop.DBus.Error.UnknownProperty", refusal("Get", ITEM, "Colour"));
        assertEquals("org.freedesktop.DBus.Error.UnknownProperty", refusal("Get", "org.other", "Id"));
        assertEquals("org.freedesktop.DBus.Error.InvalidArgs", refusal("Get"));
        assertEquals("org.freedesktop.DBus.Error.InvalidArgs", refusal("GetLayout", 99, -1, List.of()));
        assertEquals("org.freedesktop.DBus.Error.InvalidArgs", item.answer(DBusMessage.call("", "/Other", "",
                "Introspect", "")).text(Field.ERROR_NAME));
    }

    @Test
    void whatTheIconDeclaresIsWhatItAnswers() throws Exception {
        assertTrue(((String) item.answer(DBusMessage.call("", "/", "", "Introspect", "")).body().getFirst())
                .contains("<node name=\"MenuBar\"/>"));
        for (String path : List.of("/StatusNotifierItem", "/MenuBar")) {
            Element declared = declared(path);
            String name = declared.getAttribute("name");
            Map<?, ?> all = (Map<?, ?>) answer("GetAll", name);
            List<Element> properties = children(declared, "property");
            assertEquals(properties.size(), all.size(), name);
            for (Element property : properties) {
                Variant value = (Variant) all.get(property.getAttribute("name"));
                assertEquals(property.getAttribute("type"), value.signature(), property.getAttribute("name"));
                DBusMessage.call("", "", "", "", "v", value).encode(1);
            }
            for (Element method : children(declared, "method")) {
                assertAnswered(method);
            }
        }
    }

    private void assertAnswered(Element method) {
        StringBuilder out = new StringBuilder();
        List<Object> in = new ArrayList<>();
        for (Element argument : children(method, "arg")) {
            if ("out".equals(argument.getAttribute("direction"))) {
                out.append(argument.getAttribute("type"));
            } else {
                in.add(SAMPLES.get(argument.getAttribute("type")));
            }
        }
        String name = method.getAttribute("name");
        if ("GetProperty".equals(name)) {
            in.set(0, 1);
        }
        DBusMessage answer = item.answer(call(name, in.toArray()));
        assertEquals(Type.REPLY, answer.type(), name + ": " + answer.body());
        assertEquals(out.toString(), answer.text(Field.SIGNATURE), name);
        answer.encode(1);
    }

    private Element declared(String path) throws Exception {
        String xml = (String) item.answer(DBusMessage.call("", path, "", "Introspect", "")).body().getFirst();
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
        return children(factory.newDocumentBuilder().parse(new InputSource(new StringReader(xml)))
                .getDocumentElement(), "interface").getFirst();
    }

    private static List<Element> children(Element parent, String name) {
        NodeList nodes = parent.getElementsByTagName(name);
        return IntStream.range(0, nodes.getLength()).mapToObj(i -> (Element) nodes.item(i)).toList();
    }
}
