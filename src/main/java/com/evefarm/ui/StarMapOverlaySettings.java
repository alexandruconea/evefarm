package com.evefarm.ui;

import com.evefarm.db.dao.SettingsDao;

import javax.swing.KeyStroke;
import javax.swing.Timer;
import java.awt.Point;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

final class StarMapOverlaySettings {

    enum Size {
        SMALL("Small"), LARGE("Large");

        private final String label;

        Size(String label) {
            this.label = label;
        }

        Size other() {
            return this == SMALL ? LARGE : SMALL;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    enum Piece {
        MAP, TEXT
    }

    enum Place {
        WITH_MAP("With the map", 500, 20), TOP_LEFT("Top left", 20, 20), TOP("Top", 500, 20),
        TOP_RIGHT("Top right", 980, 20), LEFT("Left", 20, 500), MIDDLE("Middle", 500, 500),
        RIGHT("Right", 980, 500), BOTTOM_LEFT("Bottom left", 20, 980), BOTTOM("Bottom", 500, 980),
        BOTTOM_RIGHT("Bottom right", 980, 980), OWN("Your own", 500, 500);

        private final String label;
        private final int across;
        private final int down;

        Place(String label, int across, int down) {
            this.label = label;
            this.across = across;
            this.down = down;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    enum Dial {
        WIDTH(120, 1000, 240, 640),
        HEIGHT(150, 1000, 400, 800),
        ZOOM(40, 250, 70, 100),
        OPACITY(20, 100, 95, 85),
        DARKNESS(0, 100, 60, 35),
        TEXT(70, 250, 100, 100);

        final int least;
        final int most;
        private final int small;
        private final int large;

        Dial(int least, int most, int small, int large) {
            this.least = least;
            this.most = most;
            this.small = small;
            this.large = large;
        }

        int usual(Size size) {
            return size == Size.SMALL ? small : large;
        }
    }

    enum Amount {
        JUMPS(1, 30, 10), DANGER(1, 50, 1), LETTERS(70, 200, 100), DOTS(50, 250, 100), SCREEN(0, 15, 0);

        final int least;
        final int most;
        final int usual;

        Amount(int least, int most, int usual) {
            this.least = least;
            this.most = most;
            this.usual = usual;
        }
    }

    enum Part {
        SYSTEM(true), REGION(true), WAY(true), LOSSES(true), DANGER_AHEAD(true), OTHERS(true), NEXT_REGIONS(true),
        STATIONS(false), AVOIDED(true), SOFT_EDGES(true), FRAME(false), AT_START(true);

        final boolean usual;

        Part(boolean usual) {
            this.usual = usual;
        }
    }

    enum Names {
        ALL("All systems"), NEAR("On the way and next door"), NONE("None");

        private final String label;

        Names(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    enum Notes {
        NOTHING("Nothing"), NUMBERS("Numbers of the color"), JUMPS("Jumps from you");

        private final String label;

        Notes(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    enum When {
        ALWAYS("Always"), OVER_EVE("Only while EVE is in front");

        private final String label;

        When(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    enum Action {
        SHOW("Show or hide", "alt pressed M"),
        SIZE("Small or large", "shift alt pressed M"),
        ZOOM_IN("Zoom in", null),
        ZOOM_OUT("Zoom out", null);

        final String label;
        final KeyStroke usual;

        Action(String label, String usual) {
            this.label = label;
            this.usual = usual == null ? null : KeyStroke.getKeyStroke(usual);
        }
    }

    static final int WHOLE = 1000;
    private static final int SAVE_MILLIS = 400;
    private static final String ON = "ON";
    private static final String COLOR = "COLOR";
    private static final String KEYS = "KEYS.";
    private static final String NO_KEYS = "none";
    private static final Pattern SPOT = Pattern.compile("(\\d{1,4}),(\\d{1,4})");

    private final SettingsDao settingsDao;
    private final Map<String, String> changed = new TreeMap<>();
    private final List<Runnable> listeners = new ArrayList<>();
    private final Timer saving = new Timer(SAVE_MILLIS, e -> save());

    StarMapOverlaySettings(SettingsDao settingsDao) {
        this.settingsDao = settingsDao;
        saving.setRepeats(false);
        settingsDao.getOrDefault(SettingsDao.STAR_MAP_OVERLAY, "").lines().map(line -> line.split("=", 2))
                .filter(pair -> pair.length == 2).forEach(pair -> changed.put(pair[0], pair[1]));
    }

    void onChange(Runnable listener) {
        listeners.add(listener);
    }

    void save() {
        saving.stop();
        settingsDao.set(SettingsDao.STAR_MAP_OVERLAY, changed.entrySet().stream()
                .map(entry -> entry.getKey() + "=" + entry.getValue()).collect(Collectors.joining("\n")));
    }

    void reset() {
        changed.keySet().removeIf(name -> !name.equals(ON) && !name.equals(Size.class.getSimpleName()));
        changed();
    }

    private void put(String name, String value, String usual) {
        String before = value.equals(usual) ? changed.remove(name) : changed.put(name, value);
        if (!value.equals(before == null ? usual : before)) {
            changed();
        }
    }

    private void changed() {
        saving.restart();
        List.copyOf(listeners).forEach(Runnable::run);
    }

    private int number(String name, int least, int most, int usual) {
        String saved = changed.get(name);
        return saved != null && saved.matches("\\d{1,4}") ? Math.clamp(Integer.parseInt(saved), least, most) : usual;
    }

    int get(Size size, Dial dial) {
        return number(size.name() + "." + dial.name(), dial.least, dial.most, dial.usual(size));
    }

    void set(Size size, Dial dial, int value) {
        put(size.name() + "." + dial.name(), String.valueOf(Math.clamp(value, dial.least, dial.most)),
                String.valueOf(dial.usual(size)));
    }

    private static Place usual(Size size, Piece piece) {
        return piece == Piece.TEXT ? Place.WITH_MAP : size == Size.SMALL ? Place.LEFT : Place.MIDDLE;
    }

    private static String name(Size size, Piece piece) {
        return size.name() + "." + piece.name() + "_PLACE";
    }

    Place place(Size size, Piece piece) {
        String chosen = changed.getOrDefault(name(size, piece), "");
        return SPOT.matcher(chosen).matches() ? Place.OWN
                : saved(Place.class, chosen).orElse(usual(size, piece));
    }

    void place(Size size, Piece piece, Place place) {
        put(name(size, piece), place.name(), usual(size, piece).name());
    }

    Point spot(Size size, Piece piece) {
        Matcher own = SPOT.matcher(changed.getOrDefault(name(size, piece), ""));
        if (own.matches()) {
            return new Point(Math.min(WHOLE, Integer.parseInt(own.group(1))),
                    Math.min(WHOLE, Integer.parseInt(own.group(2))));
        }
        Place place = place(size, piece);
        return new Point(place.across, place.down);
    }

    void place(Size size, Piece piece, Point spot) {
        put(name(size, piece), Math.clamp(spot.x, 0, WHOLE) + "," + Math.clamp(spot.y, 0, WHOLE), "");
    }

    int get(Amount amount) {
        return number(amount.name(), amount.least, amount.most, amount.usual);
    }

    void set(Amount amount, int value) {
        put(amount.name(), String.valueOf(Math.clamp(value, amount.least, amount.most)),
                String.valueOf(amount.usual));
    }

    boolean shows(Part part) {
        return Boolean.parseBoolean(changed.getOrDefault(part.name(), String.valueOf(part.usual)));
    }

    void show(Part part, boolean shown) {
        put(part.name(), String.valueOf(shown), String.valueOf(part.usual));
    }

    boolean isOn() {
        return Boolean.parseBoolean(changed.get(ON));
    }

    void turn(boolean on) {
        put(ON, String.valueOf(on), "false");
    }

    Size size() {
        return choice(Size.LARGE);
    }

    <E extends Enum<E>> E choice(E usual) {
        return saved(usual.getDeclaringClass(), changed.get(usual.getDeclaringClass().getSimpleName())).orElse(usual);
    }

    <E extends Enum<E>> void choose(E value, E usual) {
        put(value.getDeclaringClass().getSimpleName(), value.name(), usual.name());
    }

    void choose(Size size) {
        choose(size, Size.LARGE);
    }

    Names names() {
        return choice(Names.ALL);
    }

    void choose(Names names) {
        choose(names, Names.ALL);
    }

    Notes notes() {
        return choice(Notes.NOTHING);
    }

    void choose(Notes notes) {
        choose(notes, Notes.NOTHING);
    }

    When when() {
        return choice(When.ALWAYS);
    }

    void choose(When when) {
        choose(when, When.ALWAYS);
    }

    Optional<StarMapLayer> color() {
        return saved(StarMapLayer.class, changed.get(COLOR));
    }

    void color(StarMapLayer layer) {
        put(COLOR, layer == null ? "" : layer.name(), "");
    }

    KeyStroke keys(Action action) {
        String saved = changed.get(KEYS + action.name());
        return saved == null ? action.usual : KeyStroke.getKeyStroke(saved);
    }

    void keys(Action action, KeyStroke keys) {
        for (Action other : Action.values()) {
            if (other != action && keys != null && keys.equals(keys(other))) {
                put(KEYS + other.name(), NO_KEYS, text(other.usual));
            }
        }
        put(KEYS + action.name(), text(keys), text(action.usual));
    }

    private static String text(KeyStroke keys) {
        return keys == null ? NO_KEYS : keys.toString();
    }

    private static <E extends Enum<E>> Optional<E> saved(Class<E> type, String name) {
        return Arrays.stream(type.getEnumConstants()).filter(value -> value.name().equals(name)).findFirst();
    }
}
