package com.evefarm.ui;

import com.evefarm.db.dao.SettingsDao;
import com.evefarm.model.JumpPilot;
import com.evefarm.model.JumpShip;
import com.evefarm.model.JumpTrip;
import com.evefarm.model.StarMap;
import com.evefarm.model.StarSystem;
import com.evefarm.service.ItemIconService;
import com.evefarm.service.JumpPlanner.Way;
import com.evefarm.service.JumpService;
import com.evefarm.service.StarMapLiveService.Live;
import com.evefarm.ui.StarMapFacts.Fact;
import com.evefarm.ui.StarMapList.Entry;
import com.evefarm.util.Text;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ScrollPaneConstants;
import java.awt.BorderLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.IntFunction;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

final class StarMapJumpPane extends JPanel {

    interface Actions {

        List<StarMap.Place> suggest(String text);

        Optional<StarSystem> find(String name);

        void travel(Runnable change);

        void change(Runnable change);

        void arrived(Runnable change);

        void avoid(int system);

        void choose(int system);

        void point(Way way);
    }

    private record Fleet(List<JumpShip> ships, List<JumpPilot> pilots) {
    }

    private static final int GAP = 10;

    private final JumpService service;
    private final Actions actions;
    private final StarMapJumps jumps = new StarMapJumps();
    private final StarMapJumpSettings settings;
    private final JTextField fromField = new JTextField();
    private final JTextField toField = new JTextField();
    private final JTextField throughField = new JTextField();
    private final StarMapList chosen;
    private final JButton copyButton = new JButton("Copy", Icons.CLIPBOARD);
    private final JLabel headline = Titles.headline(new JLabel(" "));
    private final StarMapJumpWays ways;
    private final FactRows factRows = new FactRows();
    private final JTextArea message = new JTextArea();
    private final StarMapJumpSteps steps;
    private final AtomicInteger reading = new AtomicInteger();
    private final AtomicInteger pricing = new AtomicInteger();
    private Fleet fleet;
    private Map<Integer, Double> prices = Map.of();
    private String waitingFor = "Reading the ships with a jump drive...";
    private Live live = Live.NONE;
    private StarMapColors colors = StarMapColors.ofTheme();
    private StarSystem shownFrom;
    private StarSystem shownTo;

    StarMapJumpPane(JumpService service, ItemIconService icons, SettingsDao settingsDao,
                    IntFunction<List<Fact>> facts, IntFunction<List<String>> pilotsIn, Actions actions) {
        super(new BorderLayout());
        this.service = service;
        this.actions = actions;
        settings = new StarMapJumpSettings(icons, settingsDao, () -> actions.change(this::useSettings));
        ways = new StarMapJumpWays(this::take, actions::point);
        steps = new StarMapJumpSteps(facts, pilotsIn, new StepActions());
        chosen = new StarMapList(systems -> actions.choose(systems[0]), systems -> actions.change(
                () -> jumps.leaveOut(jumps.map().system(systems[0]))));
        useSettings();
        listen();
        buildUi();
    }

    private void listen() {
        for (JTextField field : List.of(fromField, toField, throughField)) {
            SuggestionPopup.install(field, InlineCompletion.Use.KNOWN_NAME, actions::suggest, StarMap.Place::name,
                    StarMap.Place::detail);
        }
        fromField.addActionListener(e -> typed());
        toField.addActionListener(e -> typed());
        throughField.addActionListener(e -> stopTyped());
        copyButton.addActionListener(e -> Toolkit.getDefaultToolkit().getSystemClipboard()
                .setContents(new StringSelection(asText()), null));
    }

    private void buildUi() {
        Inputs.hint(fromField, "Start system");
        Inputs.hint(toField, "Destination");
        Inputs.hint(throughField, "Add a stop");
        JButton swapButton = new JButton(Icons.SWAP);
        swapButton.setToolTipText("Swap the start and the destination");
        swapButton.addActionListener(e -> actions.change(jumps::swap));
        JButton clearButton = new JButton("Clear", Icons.CLEAR);
        clearButton.addActionListener(e -> {
            List.of(fromField, toField, throughField).forEach(field -> field.setText(""));
            actions.change(jumps::clear);
        });
        copyButton.setToolTipText("Copy the stops of this way");

        JPanel form = new JPanel(new GridBagLayout());
        addRow(form, 0, "From:", fromField);
        addRow(form, 1, "To:", toField);
        addRow(form, 2, "Through:", throughField);
        addRow(form, 3, "", chosen);
        addRow(form, 4, "Ship:", settings.shipCombo());
        TextAreaStyler.informational(message);

        JPanel content = new ScrolledPanel(null);
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        content.setBorder(BorderFactory.createEmptyBorder(GAP, GAP, GAP, GAP));
        StarMapSystemPane.add(content, form, 0);
        StarMapSystemPane.add(content, ButtonSizing.row(6, swapButton, clearButton, copyButton), GAP);
        StarMapSystemPane.add(content, settings, GAP);
        StarMapSystemPane.add(content, headline, GAP);
        StarMapSystemPane.add(content, ways, 2);
        StarMapSystemPane.add(content, factRows, 6);
        StarMapSystemPane.add(content, message, 6);
        StarMapSystemPane.add(content, steps, GAP);

        JScrollPane scroll = new JScrollPane(content, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        add(scroll);
    }

    private static void addRow(JPanel form, int y, String label, JComponent input) {
        GridBagConstraints c = new GridBagConstraints();
        c.gridy = y;
        c.anchor = GridBagConstraints.WEST;
        c.insets = new Insets(y == 0 ? 0 : 6, 0, 0, 8);
        if (!label.isEmpty()) {
            form.add(new JLabel(label), c);
        }
        c.gridx = 1;
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.insets = new Insets(y == 0 ? 0 : 6, 0, 0, 0);
        form.add(input, c);
    }

    StarMapJumps jumps() {
        return jumps;
    }

    void load() {
        BackgroundLoader.load(reading, () -> new Fleet(service.savedShips(), service.pilots()), saved -> {
            use(saved);
            BackgroundLoader.load(reading, () -> service.refreshIfStale().map(ships -> new Fleet(ships,
                    saved.pilots())), fresh -> {
                fresh.ifPresent(this::use);
                loadPrices();
            }, "the ships with a jump drive", failure -> {
                waitingFor = "The list of ships couldn't be downloaded. Check your internet connection - trying "
                        + "again in a minute.";
                show(live, colors);
            });
        }, "the saved ships with a jump drive");
    }

    private void loadPrices() {
        BackgroundLoader.load(pricing, service::fuelPrices, found -> {
            prices = found;
            show(live, colors);
        }, "the prices of the isotopes");
    }

    private void use(Fleet found) {
        if (!found.equals(fleet)) {
            fleet = found;
            actions.arrived(() -> {
                settings.show(fleet.ships(), fleet.pilots());
                useSettings();
            });
        }
    }

    private void useSettings() {
        jumps.fly(settings.drive(), settings.stops(), settings.fatigue());
    }

    private void typed() {
        for (JTextField field : List.of(fromField, toField)) {
            if (!field.getText().isBlank() && actions.find(field.getText()).isEmpty()) {
                Inputs.reject(field, "There is no system with this name");
                return;
            }
        }
        StarSystem from = actions.find(fromField.getText()).orElse(null);
        StarSystem to = actions.find(toField.getText()).orElse(null);
        actions.travel(() -> jumps.travel(from, to));
    }

    private void stopTyped() {
        Optional<StarSystem> stop = actions.find(throughField.getText());
        if (throughField.getText().isBlank()) {
            return;
        }
        if (stop.isEmpty()) {
            Inputs.reject(throughField, "There is no system with this name");
        } else if (!jumps.canGoThrough(stop.get())) {
            Inputs.reject(throughField, jumps.whyNotThrough(stop.get()));
        } else {
            throughField.setText("");
            actions.change(() -> jumps.goThrough(stop.get()));
        }
    }

    void show(Live newLive, StarMapColors newColors) {
        live = newLive;
        colors = newColors;
        Way way = jumps.way();
        if (!Objects.equals(jumps.from(), shownFrom)) {
            shownFrom = jumps.from();
            fromField.setText(name(shownFrom));
        }
        if (!Objects.equals(jumps.to(), shownTo)) {
            shownTo = jumps.to();
            toField.setText(name(shownTo));
        }
        chosen.show(jumps.chosen().stream().map(system -> new Entry(colors.security(system.security()),
                system.name(), "", system.securityText(), jumps.map().indexOf(system.id()))).toList());
        chosen.setVisible(!jumps.chosen().isEmpty());
        copyButton.setEnabled(!way.isEmpty());
        headline.setText(way.isEmpty() ? " " : jumps.ways().size() > 1 ? jumps.ways().size() + " ways" : headline(way));
        headline.setVisible(!way.isEmpty());
        ways.show(jumps, this::price, live);
        factRows.show(way.isEmpty() ? List.of() : facts(jumps.trip()));
        factRows.setVisible(!way.isEmpty());
        String text = message();
        message.setText(text);
        message.setVisible(!text.isEmpty());
        message.setForeground(jumps.problem() == null ? UiColors.muted() : UiColors.danger());
        steps.show(jumps, live, colors);
        revalidate();
        repaint();
    }

    private static String name(StarSystem system) {
        return system == null ? "" : system.name();
    }

    private String message() {
        if (jumps.ship() == null) {
            return waitingFor;
        }
        if (jumps.problem() != null) {
            return jumps.problem();
        }
        if (jumps.inRange() != null) {
            int near = jumps.inRange().cardinality();
            return near == 0 ? "No system is in range of " + jumps.from().name() + "."
                    : (near == 1 ? "1 system is" : Text.count(near) + " systems are")
                    + " in range. Click a ring on the map, or type the destination.";
        }
        return !jumps.way().isEmpty() ? "" : jumps.to() == null
                ? "Choose the start and the destination, or right-click a system on the map."
                : "Choose the start, or right-click it on the map.";
    }

    static String headline(Way way) {
        int jumps = way.stops().size() - 1;
        int gates = way.gates().size() - 1;
        return Stream.of(jumps == 0 ? "" : jumps == 1 ? "1 jump" : jumps + " jumps", gates == 0 ? ""
                : StarMapJumpSteps.gates(gates)).filter(part -> !part.isEmpty()).collect(Collectors.joining(", "));
    }

    private List<Fact> facts(JumpTrip trip) {
        if (trip.jumps().isEmpty()) {
            return List.of();
        }
        JumpShip.Fuel fuel = jumps.ship().fuel();
        String price = price(trip);
        List<Fact> facts = new ArrayList<>();
        facts.add(new Fact("Distance", JumpText.distance(trip.lightYears())));
        facts.add(new Fact("Fuel", Text.count(trip.fuel()) + " " + fuel.name()));
        facts.add(new Fact("", Text.count(Math.round(trip.fuel() * fuel.volume())) + " m³"
                + (price.isEmpty() ? "" : "  ·  " + price)));
        if (trip.jumps().size() > 1) {
            facts.add(new Fact("Waiting", JumpText.minutes(trip.waiting()) + " between the jumps"));
        }
        facts.add(new Fact("Fatigue", JumpText.minutes(trip.fatigue()) + " at the end"));
        return facts;
    }

    private String price(JumpTrip trip) {
        Double price = prices.get(jumps.ship().fuel().typeId());
        return price == null ? "" : StarMapLook.isk(trip.fuel() * price);
    }

    StarMapCard card(Way way) {
        return new StarMapCard(headline(way), "", colors.foreground(), StarMapJumpWays.through(jumps, way),
                facts(jumps.trip(way)));
    }

    String asText() {
        List<Integer> stops = jumps.way().stops();
        List<JumpTrip.Jump> trip = jumps.trip().jumps();
        return IntStream.range(0, stops.size()).mapToObj(i -> jumps.map().system(stops.get(i)).name()
                + (i == 0 ? "" : " (" + JumpText.distance(trip.get(i - 1).lightYears()) + ")"))
                .collect(Collectors.joining(" > "))
                + jumps.way().gates().stream().skip(1).map(gate -> " > " + jumps.map().system(gate).name())
                .collect(Collectors.joining());
    }

    boolean clicked(int system) {
        int stop = jumps.way().stops().indexOf(system);
        BitSet rings = jumps.rings();
        if (stop >= 0) {
            actions.change(() -> jumps.toggle(stop));
        } else if (rings != null && rings.get(system)) {
            if (jumps.opened() < 0) {
                actions.travel(() -> jumps.travel(jumps.from(), jumps.map().system(system)));
            } else {
                actions.change(() -> jumps.use(system));
            }
        } else {
            Optional<Way> other = jumps.others().stream().filter(way -> way.stops().contains(system)).findFirst();
            other.ifPresent(this::take);
            return other.isPresent();
        }
        return true;
    }

    void take(Way way) {
        actions.change(() -> jumps.take(way));
    }

    private final class StepActions implements StarMapJumpSteps.Actions {

        @Override
        public void toggle(int stop) {
            actions.change(() -> jumps.toggle(stop));
        }

        @Override
        public void change(Runnable change) {
            actions.change(() -> jumps.keepOpen(change));
        }

        @Override
        public void avoid(int system) {
            change(() -> actions.avoid(system));
        }

        @Override
        public void choose(int system) {
            actions.choose(system);
        }
    }
}
