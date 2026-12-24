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

import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JSlider;
import javax.swing.KeyStroke;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GraphicsDevice;
import java.awt.GraphicsEnvironment;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Point;
import java.awt.Rectangle;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

import static com.evefarm.ui.StarMapOverlaySettings.WHOLE;

final class StarMapOverlayPane extends ScrolledPanel {

    interface Actions {

        void turn(boolean on);

        void move();

        Point spot(Piece piece);

        void typing(boolean on);

        boolean isRefused(KeyStroke keys);

        boolean hasWay();

        void clearWay();
    }

    private static final int GAP = 6;
    private static final int COLUMN_GAP = 28;
    private static final int SLIDER_WIDTH = 160;
    private static final String WIDEST_VALUE = "00 jumps";
    private static final String AS_ON_THE_MAP = "As on the map";

    private final StarMapOverlaySettings settings;
    private final Actions actions;
    private final List<Runnable> shown = new ArrayList<>();
    private boolean filling;

    StarMapOverlayPane(StarMapOverlaySettings settings, Actions actions) {
        super(new GridBagLayout());
        this.settings = settings;
        this.actions = actions;
        GridBagConstraints c = new GridBagConstraints();
        c.anchor = GridBagConstraints.NORTHWEST;
        add(placeColumn(), c);
        c.insets = new Insets(0, COLUMN_GAP, 0, 0);
        add(looksColumn(), c);
        refresh();
    }

    void refresh() {
        filling = true;
        try {
            shown.forEach(Runnable::run);
        } finally {
            filling = false;
        }
    }

    private JComponent placeColumn() {
        Column column = new Column();
        column.title("Overlay");
        column.wide(check("Show the map above every other window", settings::isOn, actions::turn));
        column.row("Show it:", combo(When.values(), settings::when, settings::choose));
        column.wide(check("Open it again when Isolated Tech starts", Part.AT_START));
        column.row("Size:", sizes());
        column.wide(UiColors.mutedLabel("Each size keeps its own map and text settings below."));

        column.title("Map");
        column.row("Place:", places(Piece.MAP));
        column.row("X:", across(Piece.MAP));
        column.row("Y:", down(Piece.MAP));
        JComponent screens = screens();
        if (screens != null) {
            column.row("Screen:", screens);
        }
        column.row("Width:", dial(Dial.WIDTH, StarMapOverlayPane::perMille));
        column.row("Height:", dial(Dial.HEIGHT, StarMapOverlayPane::perMille));
        column.row("Zoom:", dial(Dial.ZOOM, StarMapOverlayPane::percent));
        column.row("Opacity:", dial(Dial.OPACITY, StarMapOverlayPane::percent));
        column.row("Dark ground:", dial(Dial.DARKNESS, StarMapOverlayPane::percent));

        column.title("Text");
        column.wide(UiColors.mutedLabel("The system, its region, your way and the warnings."));
        column.row("Place:", places(Piece.TEXT));
        column.row("X:", across(Piece.TEXT));
        column.row("Y:", down(Piece.TEXT));
        column.row("Size:", dial(Dial.TEXT, StarMapOverlayPane::percent));

        column.title("Look");
        column.row("Size of names:", amount(Amount.LETTERS, StarMapOverlayPane::percent));
        column.row("Size of systems:", amount(Amount.DOTS, StarMapOverlayPane::percent));
        column.wide(check("Fades out at the edges", Part.SOFT_EDGES));
        column.wide(check("A thin frame", Part.FRAME));
        return column;
    }

    private JComponent looksColumn() {
        Column column = new Column();
        column.title("What it shows");
        column.row("Systems up to:", amount(Amount.JUMPS, StarMapOverlayScene::jumps));
        column.row("Color by:", colors());
        column.row("Names:", combo(Names.values(), settings::names, settings::choose));
        column.row("Under the names:", combo(Notes.values(), settings::notes, settings::choose));
        column.wide(check("The system you are in and its security", Part.SYSTEM));
        column.wide(check("Its constellation and region", Part.REGION));
        column.wide(way());
        column.wide(check("Your other characters", Part.OTHERS));
        column.wide(check("The names of the next regions", Part.NEXT_REGIONS));
        column.wide(check("The systems your routes avoid", Part.AVOIDED));
        column.wide(check("Systems with NPC stations as squares", Part.STATIONS));

        column.title("Danger");
        column.wide(check("Ships lost in the last hour, in red", Part.LOSSES));
        column.wide(check("A warning when ships were lost on your way", Part.DANGER_AHEAD));
        column.row("Starting from:", amount(Amount.DANGER, count -> count == 1 ? "1 ship" : count + " ships"));

        column.title("Shortcuts");
        for (Action action : Action.values()) {
            column.row(action.label + ":", shortcut(action));
        }
        column.wide(UiColors.mutedLabel("They work in the game too, while the overlay is on."));
        return column;
    }

    private static String percent(int value) {
        return value + "%";
    }

    private static String perMille(int value) {
        return BigDecimal.valueOf(value, 1).stripTrailingZeros().toPlainString() + "%";
    }

    private void changed(Runnable change) {
        if (!filling) {
            change.run();
        }
    }

    private JCheckBox check(String text, Part part) {
        return check(text, () -> settings.shows(part), on -> settings.show(part, on));
    }

    private JCheckBox check(String text, Supplier<Boolean> value, Consumer<Boolean> change) {
        JCheckBox box = new JCheckBox(text);
        box.addActionListener(e -> change.accept(box.isSelected()));
        shown.add(() -> box.setSelected(value.get()));
        return box;
    }

    private <E> JComboBox<E> combo(E[] values, Supplier<E> value, Consumer<E> change) {
        JComboBox<E> combo = new JComboBox<>(values);
        combo.setMaximumRowCount(values.length);
        shown.add(() -> combo.setSelectedItem(value.get()));
        combo.addActionListener(e -> changed(() -> change.accept(combo.getItemAt(combo.getSelectedIndex()))));
        return combo;
    }

    private JComponent colors() {
        List<Object> values = new ArrayList<>(List.of(AS_ON_THE_MAP));
        values.addAll(List.of(StarMapLayer.values()));
        return combo(values.toArray(), () -> settings.color().<Object>map(layer -> layer).orElse(AS_ON_THE_MAP),
                chosen -> settings.color(chosen instanceof StarMapLayer layer ? layer : null));
    }

    private JComponent way() {
        JButton clear = new JButton("Clear", Icons.CLEAR);
        clear.setToolTipText("Forget where you are going, until you choose a destination again. The route in the game "
                + "stays as it is");
        clear.addActionListener(e -> actions.clearWay());
        shown.add(() -> clear.setEnabled(actions.hasWay()));
        JPanel both = new JPanel(new BorderLayout(2 * GAP, 0));
        both.add(check("The way to your destination", Part.WAY), BorderLayout.CENTER);
        both.add(clear, BorderLayout.EAST);
        return both;
    }

    private JComponent sizes() {
        JPanel both = new JPanel(new BorderLayout(GAP, 0));
        ButtonGroup group = new ButtonGroup();
        for (Size size : Size.values()) {
            JRadioButton radio = new JRadioButton(size.toString());
            radio.addActionListener(e -> settings.choose(size));
            shown.add(() -> radio.setSelected(settings.size() == size));
            group.add(radio);
            both.add(radio, size == Size.SMALL ? BorderLayout.WEST : BorderLayout.CENTER);
        }
        return both;
    }

    private JComponent places(Piece piece) {
        Place[] places = Arrays.stream(Place.values())
                .filter(place -> piece == Piece.TEXT || place != Place.WITH_MAP).toArray(Place[]::new);
        JComboBox<Place> combo = combo(places, () -> settings.place(settings.size(), piece), place -> {
            if (place == Place.OWN) {
                actions.move();
            } else {
                settings.place(settings.size(), piece, place);
            }
        });
        JButton move = new JButton("Move by Hand");
        move.setToolTipText("Drag the map and the text with the mouse, or an edge of the map to resize it");
        move.addActionListener(e -> actions.move());
        JPanel both = new JPanel(new BorderLayout(GAP, 0));
        both.add(combo, BorderLayout.CENTER);
        both.add(move, BorderLayout.EAST);
        return both;
    }

    private JComponent across(Piece piece) {
        return position(() -> actions.spot(piece).x,
                x -> settings.place(settings.size(), piece, new Point(x, actions.spot(piece).y)),
                "From the left edge of the screen to the right one. The arrow keys move it by 0.1%");
    }

    private JComponent down(Piece piece) {
        return position(() -> actions.spot(piece).y,
                y -> settings.place(settings.size(), piece, new Point(actions.spot(piece).x, y)),
                "From the top of the screen to the bottom. The arrow keys move it by 0.1%");
    }

    private JComponent position(IntSupplier value, IntConsumer change, String help) {
        JComponent row = slider(0, WHOLE, value, change, StarMapOverlayPane::perMille);
        ((JComponent) row.getComponent(0)).setToolTipText(help);
        return row;
    }

    private JComponent screens() {
        if (GraphicsEnvironment.isHeadless()) {
            return null;
        }
        GraphicsDevice[] screens = GraphicsEnvironment.getLocalGraphicsEnvironment().getScreenDevices();
        if (screens.length < 2) {
            return null;
        }
        String[] names = new String[screens.length + 1];
        names[0] = "The main one";
        for (int i = 0; i < screens.length; i++) {
            Rectangle area = screens[i].getDefaultConfiguration().getBounds();
            names[i + 1] = i + 1 + "  ·  " + area.width + " × " + area.height;
        }
        return combo(names, () -> names[Math.min(settings.get(Amount.SCREEN), screens.length)],
                name -> settings.set(Amount.SCREEN, Arrays.asList(names).indexOf(name)));
    }

    private JComponent dial(Dial dial, IntFunction<String> text) {
        return slider(dial.least, dial.most, () -> settings.get(settings.size(), dial),
                value -> settings.set(settings.size(), dial, value), text);
    }

    private JComponent amount(Amount amount, IntFunction<String> text) {
        return slider(amount.least, amount.most, () -> settings.get(amount), value -> settings.set(amount, value),
                text);
    }

    private JComponent slider(int least, int most, IntSupplier value, IntConsumer change, IntFunction<String> text) {
        JSlider slider = new JSlider(least, most);
        slider.setPreferredSize(new Dimension(SLIDER_WIDTH, slider.getPreferredSize().height));
        JLabel label = new JLabel(WIDEST_VALUE);
        label.setPreferredSize(label.getPreferredSize());
        label.setHorizontalAlignment(JLabel.TRAILING);
        slider.addChangeListener(e -> changed(() -> change.accept(slider.getValue())));
        shown.add(() -> {
            slider.setValue(value.getAsInt());
            label.setText(text.apply(value.getAsInt()));
        });
        JPanel both = new JPanel(new BorderLayout(GAP, 0));
        both.add(slider, BorderLayout.CENTER);
        both.add(label, BorderLayout.EAST);
        return both;
    }

    private JComponent shortcut(Action action) {
        ShortcutField field = new ShortcutField(keys -> settings.keys(action, keys), actions::typing);
        JLabel taken = new JLabel(Icons.WARNING);
        taken.setToolTipText("Another program already uses these keys. Choose others");
        shown.add(() -> {
            field.show(settings.keys(action));
            taken.setVisible(settings.keys(action) != null && actions.isRefused(settings.keys(action)));
        });
        JPanel both = new JPanel(new BorderLayout(GAP, 0));
        both.add(field, BorderLayout.CENTER);
        both.add(taken, BorderLayout.EAST);
        return both;
    }

    private static final class Column extends JPanel {

        private int row;

        Column() {
            super(new GridBagLayout());
        }

        void title(String text) {
            add(Titles.section(text), at(0, 2, row == 0 ? 0 : 3 * GAP));
            row++;
        }

        void row(String label, JComponent input) {
            add(new JLabel(label), at(0, 1, GAP));
            GridBagConstraints c = at(1, 1, GAP);
            c.weightx = 1;
            c.fill = GridBagConstraints.HORIZONTAL;
            c.insets.left = 2 * GAP;
            add(input, c);
            row++;
        }

        void wide(JComponent input) {
            add(input, at(0, 2, GAP));
            row++;
        }

        private GridBagConstraints at(int column, int width, int above) {
            GridBagConstraints c = new GridBagConstraints();
            c.gridx = column;
            c.gridy = row;
            c.gridwidth = width;
            c.anchor = GridBagConstraints.WEST;
            c.insets = new Insets(above, 0, 0, 0);
            return c;
        }
    }
}
