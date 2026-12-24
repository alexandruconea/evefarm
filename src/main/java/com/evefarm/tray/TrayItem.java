package com.evefarm.tray;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

final class TrayItem {

    static final String PATH = "/StatusNotifierItem";
    private static final String INTERFACE = "org.kde.StatusNotifierItem";
    private static final String MENU_PATH = "/MenuBar";
    private static final String MENU_INTERFACE = "com.canonical.dbusmenu";
    private static final String ID = "isolated-tech";
    private static final String ICON = "IconPixmap";
    private static final String PIXMAPS = "a(iiay)";

    private static final int MENU_ROOT = 0;
    private static final int MENU_OPEN = 1;
    private static final int MENU_SEPARATOR = 2;
    private static final int MENU_EXIT = 3;
    private static final Map<Integer, Map<String, Variant>> MENU = new TreeMap<>(Map.of(
            MENU_ROOT, Map.of("children-display", Variant.of("submenu")),
            MENU_OPEN, Map.of("label", Variant.of("Open")),
            MENU_SEPARATOR, Map.of("type", Variant.of("separator")),
            MENU_EXIT, Map.of("label", Variant.of("Exit"))));
    private static final Map<String, Variant> MENU_PROPERTIES = Map.of(
            "Version", new Variant("u", 3),
            "TextDirection", Variant.of("ltr"),
            "Status", Variant.of("normal"),
            "IconThemePath", Variant.empty("as"));

    private final Map<String, Variant> properties;

    TrayItem(String title, String tooltip, List<BufferedImage> icons) {
        properties = Map.ofEntries(
                Map.entry("Category", Variant.of("ApplicationStatus")),
                Map.entry("Id", Variant.of(ID)),
                Map.entry("Title", Variant.of(title)),
                Map.entry("Status", Variant.of("Active")),
                Map.entry("WindowId", Variant.of(0)),
                Map.entry("IconThemePath", Variant.of("")),
                Map.entry("IconName", Variant.of("")),
                Map.entry(ICON, new Variant(PIXMAPS, icons.stream().map(TrayItem::pixmap).toList())),
                Map.entry("OverlayIconName", Variant.of("")),
                Map.entry("OverlayIconPixmap", Variant.empty(PIXMAPS)),
                Map.entry("AttentionIconName", Variant.of("")),
                Map.entry("AttentionIconPixmap", Variant.empty(PIXMAPS)),
                Map.entry("AttentionMovieName", Variant.of("")),
                Map.entry("ToolTip", new Variant("(s" + PIXMAPS + "ss)", List.of("", List.of(), tooltip, ""))),
                Map.entry("ItemIsMenu", Variant.of(false)),
                Map.entry("Menu", new Variant("o", MENU_PATH)));
    }

    private static List<Object> pixmap(BufferedImage image) {
        int width = image.getWidth();
        int height = image.getHeight();
        ByteBuffer argb = ByteBuffer.allocate(width * height * Integer.BYTES);
        argb.asIntBuffer().put(image.getRGB(0, 0, width, height, null, 0, width));
        return List.of(width, height, argb.array());
    }

    DBusMessage answer(DBusMessage call) {
        try {
            return switch (call.text(DBusMessage.Field.MEMBER)) {
                case "Get" -> property(call, properties(call), call.body().get(1));
                case "GetAll" -> call.reply("a{sv}", properties(call));
                case "GetLayout" -> menuLayout(call);
                case "GetGroupProperties" -> menuEntries(call);
                case "GetProperty" -> property(call, MENU.get((int) call.body().get(0)), call.body().get(1));
                case "AboutToShow" -> call.reply("b", false);
                case "AboutToShowGroup" -> call.reply("aiai", List.of(), List.of());
                case "EventGroup" -> call.reply("ai", List.of());
                case "Event", "Activate", "SecondaryActivate", "ContextMenu", "Scroll", "ProvideXdgActivationToken",
                     "Ping" -> call.reply("");
                case "Introspect" -> call.reply("s", description(call.text(DBusMessage.Field.PATH)));
                default -> refusal(call, "UnknownMethod", "There is no such method");
            };
        } catch (RuntimeException e) {
            return refusal(call, "InvalidArgs", String.valueOf(e.getMessage()));
        }
    }

    boolean isShownBy(DBusMessage call) {
        return switch (call.text(DBusMessage.Field.MEMBER)) {
            case "GetAll" -> call.body().equals(List.of(INTERFACE));
            case "Get" -> call.body().equals(List.of(INTERFACE, ICON));
            default -> false;
        };
    }

    List<LinuxTray.Event> clicks(DBusMessage call) {
        return switch (call.text(DBusMessage.Field.MEMBER)) {
            case "Activate" -> List.of(LinuxTray.Event.OPEN);
            case "Event" -> menuClicks(List.of(call.body()));
            case "EventGroup" -> menuClicks((List<?>) call.body().getFirst());
            default -> List.of();
        };
    }

    private static List<LinuxTray.Event> menuClicks(List<?> events) {
        return events.stream().map(event -> (List<?>) event)
                .filter(event -> "clicked".equals(event.get(1)))
                .map(List::getFirst)
                .filter(entry -> entry.equals(MENU_OPEN) || entry.equals(MENU_EXIT))
                .map(entry -> entry.equals(MENU_OPEN) ? LinuxTray.Event.OPEN : LinuxTray.Event.EXIT).toList();
    }

    private Map<String, Variant> properties(DBusMessage call) {
        return switch ((String) call.body().getFirst()) {
            case INTERFACE -> properties;
            case MENU_INTERFACE -> MENU_PROPERTIES;
            default -> Map.of();
        };
    }

    private static DBusMessage property(DBusMessage call, Map<String, Variant> values, Object name) {
        Variant value = values.get((String) name);
        return value == null ? refusal(call, "UnknownProperty", "There is no property " + name)
                : call.reply("v", value);
    }

    private static DBusMessage menuLayout(DBusMessage call) {
        int parent = (int) call.body().get(0);
        boolean withEntries = parent == MENU_ROOT && (int) call.body().get(1) != 0;
        List<?> names = (List<?>) call.body().get(2);
        List<Variant> entries = MENU.keySet().stream().filter(id -> withEntries && id != MENU_ROOT)
                .map(id -> new Variant("(ia{sv}av)", List.of(id, chosen(id, names), List.of()))).toList();
        return call.reply("u(ia{sv}av)", 1, List.of(parent, chosen(parent, names), entries));
    }

    private static DBusMessage menuEntries(DBusMessage call) {
        List<?> ids = (List<?>) call.body().get(0);
        List<?> names = (List<?>) call.body().get(1);
        return call.reply("a(ia{sv})", MENU.keySet().stream().filter(id -> ids.isEmpty() || ids.contains(id))
                .map(id -> List.of(id, chosen(id, names))).toList());
    }

    private static Map<String, Variant> chosen(int id, List<?> names) {
        return MENU.get(id).entrySet().stream()
                .filter(property -> names.isEmpty() || names.contains(property.getKey()))
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    private static DBusMessage refusal(DBusMessage call, String error, String text) {
        return call.error("org.freedesktop.DBus.Error." + error, text);
    }

    private static String description(String path) {
        if ("/".equals(path)) {
            return "<node><node name=\"" + PATH.substring(1) + "\"/><node name=\"" + MENU_PATH.substring(1)
                    + "\"/></node>";
        }
        if (!PATH.equals(path) && !MENU_PATH.equals(path)) {
            throw new IllegalArgumentException("There is no object " + path);
        }
        try (InputStream in = TrayItem.class.getResourceAsStream("/dbus" + path + ".xml")) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
