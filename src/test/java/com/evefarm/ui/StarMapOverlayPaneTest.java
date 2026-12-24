package com.evefarm.ui;

import com.evefarm.ui.StarMapOverlaySettings.Action;
import com.evefarm.ui.StarMapOverlaySettings.Amount;
import com.evefarm.ui.StarMapOverlaySettings.Dial;
import com.evefarm.ui.StarMapOverlaySettings.Names;
import com.evefarm.ui.StarMapOverlaySettings.Notes;
import com.evefarm.ui.StarMapOverlaySettings.Part;
import com.evefarm.ui.StarMapOverlaySettings.Piece;
import com.evefarm.ui.StarMapOverlaySettings.Place;
import com.evefarm.ui.StarMapOverlaySettings.Size;
import com.evefarm.ui.StarMapOverlaySettings.When;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.swing.AbstractButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JSlider;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.Point;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import static com.evefarm.ui.StarMapOverlayFixture.settings;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StarMapOverlayPaneTest {

    private static final KeyStroke F9 = KeyStroke.getKeyStroke("pressed F9");
    private static final String MAP = "Map";
    private static final String TEXT = "Text";

    private final StarMapOverlaySettings settings = settings();
    private final List<String> asked = new ArrayList<>();
    private KeyStroke refused;
    private boolean onTheWay;
    private StarMapOverlayPane pane;

    @BeforeEach
    void setUp() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            pane = new StarMapOverlayPane(settings, new StarMapOverlayPane.Actions() {
                @Override
                public void turn(boolean on) {
                    asked.add("turn " + on);
                }

                @Override
                public void move() {
                    asked.add("move");
                }

                @Override
                public Point spot(Piece piece) {
                    return settings.place(settings.size(), piece) == Place.OWN
                            ? settings.spot(settings.size(), piece)
                            : piece == Piece.MAP ? new Point(500, 510) : new Point(400, 362);
                }

                @Override
                public void typing(boolean on) {
                    asked.add("typing " + on);
                }

                @Override
                public boolean isRefused(KeyStroke keys) {
                    return keys.equals(refused);
                }

                @Override
                public boolean hasWay() {
                    return onTheWay;
                }

                @Override
                public void clearWay() {
                    asked.add("clear");
                }
            });
            settings.onChange(pane::refresh);
        });
    }

    private static <T extends Component> List<T> all(Container parent, Class<T> type) {
        List<T> found = new ArrayList<>();
        for (Component child : parent.getComponents()) {
            if (type.isInstance(child)) {
                found.add(type.cast(child));
            }
            if (child instanceof Container container) {
                found.addAll(all(container, type));
            }
        }
        return found;
    }

    private static void onScreen(Runnable action) throws Exception {
        SwingUtilities.invokeAndWait(action);
    }

    private AbstractButton button(String text) {
        return all(pane, AbstractButton.class).stream().filter(found -> text.equals(found.getText())).findFirst()
                .orElseThrow();
    }

    private <T extends Component> T besides(String label, Class<T> type) {
        return besides(MAP, label, type);
    }

    private <T extends Component> T besides(String section, String label, Class<T> type) {
        JLabel name = all(pane, JLabel.class).stream()
                .dropWhile(found -> section.equals(TEXT) && !TEXT.equals(found.getText()))
                .filter(found -> label.equals(found.getText())).findFirst().orElseThrow();
        List<Component> row = Arrays.asList(name.getParent().getComponents());
        Component input = row.get(row.indexOf(name) + 1);
        return type.isInstance(input) ? type.cast(input) : all((Container) input, type).getFirst();
    }

    private String value(String label) {
        return value(MAP, label);
    }

    private String value(String section, String label) {
        return besides(section, label, JSlider.class).getParent().getComponent(1) instanceof JLabel shown
                ? shown.getText() : "";
    }

    @Test
    void everySliderChangesItsOwnValue() throws Exception {
        onScreen(() -> {
            besides("Width:", JSlider.class).setValue(700);
            besides("Height:", JSlider.class).setValue(500);
            besides("Zoom:", JSlider.class).setValue(150);
            besides("Opacity:", JSlider.class).setValue(60);
            besides("Dark ground:", JSlider.class).setValue(80);
            besides("Systems up to:", JSlider.class).setValue(5);
            besides("Starting from:", JSlider.class).setValue(3);
            besides(TEXT, "Size:", JSlider.class).setValue(140);
            besides("Size of names:", JSlider.class).setValue(120);
            besides("Size of systems:", JSlider.class).setValue(90);
        });

        assertEquals(List.of(700, 500, 150, 60, 80, 140), Stream.of(Dial.WIDTH, Dial.HEIGHT, Dial.ZOOM,
                Dial.OPACITY, Dial.DARKNESS, Dial.TEXT).map(dial -> settings.get(Size.LARGE, dial)).toList());
        assertEquals(List.of(5, 3, 120, 90), Stream.of(Amount.JUMPS, Amount.DANGER, Amount.LETTERS,
                Amount.DOTS).map(settings::get).toList());
        assertEquals("70%", value("Width:"));
        assertEquals("5 jumps", value("Systems up to:"));
        assertEquals("3 ships", value("Starting from:"));
        assertEquals("120%", value("Size of names:"));
        assertEquals("140%", value(TEXT, "Size:"));
    }

    @Test
    void theSlidersShowTheSizeInUse() throws Exception {
        onScreen(() -> {
            button("Small").doClick();
            assertEquals("24%", value("Width:"));
            besides("Zoom:", JSlider.class).setValue(90);
            button("Large").doClick();
            assertEquals("100%", value("Zoom:"));
        });

        assertEquals(Size.LARGE, settings.size());
        assertEquals(90, settings.get(Size.SMALL, Dial.ZOOM));
    }

    @Test
    void aPlaceIsPickedOrFoundByHand() throws Exception {
        onScreen(() -> {
            JComboBox<?> place = besides("Place:", JComboBox.class);
            assertEquals("Middle", String.valueOf(place.getSelectedItem()));
            place.setSelectedIndex(2);
            assertEquals("Top right", String.valueOf(place.getSelectedItem()));

            settings.place(Size.LARGE, Piece.MAP, new Point(333, 10));
            assertEquals("Your own", String.valueOf(place.getSelectedItem()));
            assertEquals(List.of(), asked);
            place.setSelectedIndex(0);
            place.setSelectedIndex(9);
            button("Move by Hand").doClick();
        });

        assertEquals(List.of("move", "move"), asked);
        assertEquals(Place.TOP_LEFT, settings.place(Size.LARGE, Piece.MAP));
    }

    @Test
    void theTextHasItsOwnPlace() throws Exception {
        onScreen(() -> {
            JComboBox<?> place = besides(TEXT, "Place:", JComboBox.class);
            assertEquals("With the map", String.valueOf(place.getSelectedItem()));
            assertEquals(besides("Place:", JComboBox.class).getItemCount() + 1, place.getItemCount());
            place.setSelectedIndex(1);
        });

        assertEquals(Place.TOP_LEFT, settings.place(Size.LARGE, Piece.TEXT));
        assertEquals(Place.MIDDLE, settings.place(Size.LARGE, Piece.MAP));
        assertEquals(Place.WITH_MAP, settings.place(Size.SMALL, Piece.TEXT));
    }

    @Test
    void theirNumbersMoveThemFromWhereTheyAre() throws Exception {
        onScreen(() -> {
            assertEquals(List.of("50%", "51%", "40%", "36.2%"), List.of(value("X:"), value("Y:"), value(TEXT, "X:"),
                    value(TEXT, "Y:")));
            assertEquals(Place.MIDDLE, settings.place(Size.LARGE, Piece.MAP), "looking changes nothing");

            besides("X:", JSlider.class).setValue(123);
            assertEquals(new Point(123, 510), settings.spot(Size.LARGE, Piece.MAP));
            assertEquals("Your own", String.valueOf(besides("Place:", JComboBox.class).getSelectedItem()));
            besides("Y:", JSlider.class).setValue(1_000);
            assertEquals(new Point(123, 1_000), settings.spot(Size.LARGE, Piece.MAP));
            assertEquals("12.3%", value("X:"));
            assertEquals("100%", value("Y:"));
            assertEquals(Place.WITH_MAP, settings.place(Size.LARGE, Piece.TEXT));

            besides(TEXT, "Y:", JSlider.class).setValue(300);
            besides(TEXT, "X:", JSlider.class).setValue(0);
            assertEquals(new Point(0, 300), settings.spot(Size.LARGE, Piece.TEXT));
            assertEquals("0%", value(TEXT, "X:"));
            assertEquals(new Point(123, 1_000), settings.spot(Size.LARGE, Piece.MAP));
        });

        assertEquals(List.of(), asked);
    }

    @Test
    void everyBoxTurnsItsOwnPartOnAndOff() throws Exception {
        List<JCheckBox> boxes = all(pane, JCheckBox.class);
        assertEquals(Part.values().length + 1, boxes.size());
        List<Part> changed = new ArrayList<>();
        onScreen(() -> {
            for (JCheckBox box : boxes) {
                List<Boolean> before = Arrays.stream(Part.values()).map(settings::shows).toList();
                box.doClick();
                Arrays.stream(Part.values()).filter(part -> settings.shows(part) != before.get(part.ordinal()))
                        .forEach(changed::add);
            }
        });

        assertEquals(List.of(Part.values()), changed.stream().sorted().toList());
        assertEquals(List.of("turn true"), asked);
    }

    @Test
    void theListsAreForWhatTheySay() throws Exception {
        onScreen(() -> {
            besides("Show it:", JComboBox.class).setSelectedItem(When.OVER_EVE);
            besides("Names:", JComboBox.class).setSelectedItem(Names.NEAR);
            besides("Under the names:", JComboBox.class).setSelectedItem(Notes.JUMPS);
            besides("Color by:", JComboBox.class).setSelectedItem(StarMapLayer.JUMPS);
        });
        assertEquals(When.OVER_EVE, settings.when());
        assertEquals(Names.NEAR, settings.names());
        assertEquals(Notes.JUMPS, settings.notes());
        assertEquals(Optional.of(StarMapLayer.JUMPS), settings.color());

        onScreen(() -> besides("Color by:", JComboBox.class).setSelectedIndex(0));
        assertEquals(Optional.empty(), settings.color());
    }

    @Test
    void theShortcutsAreShownAndTheOnesInUseElsewhereMarked() throws Exception {
        onScreen(() -> {
            assertEquals("Alt+M", besides("Show or hide:", ShortcutField.class).getText());
            assertEquals("Alt+Shift+M", besides("Small or large:", ShortcutField.class).getText());
            assertEquals("", besides("Zoom in:", ShortcutField.class).getText());
            assertFalse(isMarked("Show or hide:"));

            refused = F9;
            settings.keys(Action.SHOW, F9);
            assertEquals("F9", besides("Show or hide:", ShortcutField.class).getText());
            assertTrue(isMarked("Show or hide:"));
            assertFalse(isMarked("Zoom in:"));
        });
    }

    private boolean isMarked(String label) {
        return besides(label, ShortcutField.class).getParent().getComponent(1).isVisible();
    }

    @Test
    void theWayCanBeClearedOnlyWhenThereIsOne() throws Exception {
        onScreen(() -> {
            assertFalse(button("Clear").isEnabled());
            onTheWay = true;
            pane.refresh();
            assertTrue(button("Clear").isEnabled());
            button("Clear").doClick();
        });

        assertEquals(List.of("clear"), asked);
    }

    @Test
    void theDefaultsAreShownAtOnce() throws Exception {
        onScreen(() -> {
            besides("Zoom:", JSlider.class).setValue(150);
            besides("Names:", JComboBox.class).setSelectedItem(Names.NONE);

            settings.reset();

            assertEquals(100, besides("Zoom:", JSlider.class).getValue());
            assertEquals(Names.ALL, besides("Names:", JComboBox.class).getSelectedItem());
        });
    }
}
