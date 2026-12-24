package com.evefarm.ui;

import com.evefarm.model.JumpTrip;
import com.evefarm.model.StarMap;
import com.evefarm.model.StarSystem;
import com.evefarm.model.SystemKills;
import com.evefarm.service.JumpPlanner.Choice;
import com.evefarm.service.JumpPlanner.Way;
import com.evefarm.service.StarMapLiveService.Live;
import com.evefarm.ui.StarMapFacts.Fact;
import com.evefarm.ui.StarMapList.Entry;
import com.evefarm.util.Text;
import com.formdev.flatlaf.ui.FlatUIUtils;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.Point;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntFunction;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

final class StarMapJumpSteps extends JPanel {

    interface Actions {

        void toggle(int stop);

        void change(Runnable change);

        void avoid(int system);

        void choose(int system);
    }

    private record Stop(StarSystem system, String detail, int losses, boolean pinned) {
    }

    private record Shown(StarMap map, Way way, JumpTrip trip, List<Stop> stops, List<Integer> gateLosses,
                         int opened, List<Fact> facts, List<Choice> choices) {

        private static final Shown NOTHING = new Shown(null, Way.NONE, JumpTrip.NONE, List.of(), List.of(), -1,
                List.of(), List.of());

        private StarSystem openedSystem() {
            return opened < 0 ? null : stops.get(opened).system();
        }
    }

    static final int OFFERED = 10;
    private static final int MARK = 14;
    private static final int INDENT = MARK + TileLine.GAP + TileLine.PADDING;

    private final IntFunction<List<Fact>> facts;
    private final IntFunction<List<String>> pilotsIn;
    private final Actions actions;
    private final List<JComponent> marked = new ArrayList<>();
    private Shown shown = Shown.NOTHING;
    private StarMapJumps jumps;
    private StarMapColors colors;

    StarMapJumpSteps(IntFunction<List<Fact>> facts, IntFunction<List<String>> pilotsIn, Actions actions) {
        this.facts = facts;
        this.pilotsIn = pilotsIn;
        this.actions = actions;
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
    }

    void show(StarMapJumps newJumps, Live live, StarMapColors newColors) {
        jumps = newJumps;
        int opened = jumps.opened();
        colors = newColors;
        Way way = jumps.way();
        List<Integer> stops = way.stops();
        Shown before = shown;
        shown = new Shown(jumps.map(), way, jumps.trip(),
                IntStream.range(0, stops.size()).mapToObj(stop -> stop(stop, stops.get(stop), live)).toList(),
                way.gates().stream().map(gate -> losses(jumps.map().system(gate), live)).toList(), opened,
                opened < 0 ? List.of() : facts.apply(stops.get(opened)), jumps.choices());
        if (!shown.equals(before)) {
            rebuild();
            if (opened >= 0 && !shown.openedSystem().equals(before.openedSystem())) {
                ((FoldCard) marked.get(opened).getParent()).bringIntoView();
            }
        }
    }

    private Stop stop(int stop, int system, Live live) {
        List<JumpTrip.Jump> trip = jumps.trip().jumps();
        List<String> here = pilotsIn.apply(system);
        String wait = stop == 0 || stop >= trip.size() ? ""
                : "Wait " + JumpText.minutes(trip.get(stop - 1).rest().cooldown());
        String detail = Stream.of(jumps.isJammed(system) && stop > 0 ? "Jammed by an incursion" : "", wait,
                        stations(system), String.join(", ", here))
                .filter(part -> !part.isEmpty()).collect(Collectors.joining("  ·  "));
        StarSystem place = jumps.map().system(system);
        return new Stop(place, detail, losses(place, live), jumps.chosen().contains(place));
    }

    static int losses(StarSystem system, Live live) {
        return live.kills().getOrDefault(system.id(), SystemKills.NONE).ships();
    }

    private String stations(int system) {
        int count = jumps.map().stationsIn(jumps.map().system(system).id()).size();
        return count == 0 ? "No NPC station" : count == 1 ? "1 station" : count + " stations";
    }

    private void rebuild() {
        marked.clear();
        removeAll();
        for (int stop = 0; stop < shown.stops().size(); stop++) {
            if (stop > 0) {
                StarMapSystemPane.add(this, jumpLine(shown.trip().jumps().get(stop - 1)), 0);
            }
            StarMapSystemPane.add(this, card(stop), 0);
        }
        if (shown.way().endsThroughGates()) {
            addGates(shown.way().gates());
        }
        revalidate();
        repaint();
    }

    private void addGates(List<Integer> gates) {
        JLabel title = UiColors.mutedLabel("Then through " + gates(gates.size() - 1) + ":");
        title.setBorder(BorderFactory.createEmptyBorder(TileLine.PADDING, FoldCard.EDGE + INDENT, TileLine.PADDING,
                0));
        StarMapSystemPane.add(this, title, 0);
        StarMapList list = new StarMapList(systems -> actions.choose(systems[0]));
        list.show(IntStream.range(1, gates.size()).mapToObj(i -> {
            StarSystem gate = shown.map().system(gates.get(i));
            int losses = shown.gateLosses().get(i);
            return new Entry(colors.security(gate.security()), gate.name(), "", value(gate, losses), losses > 0,
                    gates.get(i));
        }).toList());
        list.setOpaque(false);
        StarMapSystemPane.add(this, list, 0);
    }

    static String gates(int count) {
        return count == 1 ? "1 stargate" : count + " stargates";
    }

    private static String value(StarSystem system, int losses) {
        return losses == 0 ? system.securityText() : lost(losses);
    }

    static String lost(int ships) {
        return ships == 1 ? "1 ship lost" : Text.count(ships) + " ships lost";
    }

    private static JComponent jumpLine(JumpTrip.Jump jump) {
        JLabel line = UiColors.mutedLabel((jump.refuelFirst() ? "Refuel first  ·  " : "")
                + JumpText.distance(jump.lightYears()) + "  ·  " + Text.count(jump.fuel()) + " isotopes");
        line.setBorder(BorderFactory.createEmptyBorder(1, FoldCard.EDGE + INDENT, 1, 0));
        return line;
    }

    private JComponent card(int number) {
        Stop stop = shown.stops().get(number);
        TileLine line = new TileLine(new Mark(colors.security(stop.system().security()), colors.accent()),
                stop.system().name(), stop.detail());
        if (stop.pinned()) {
            line.name().setIcon(FontAwesome.icon("thumbtack", Icons::accent, 11));
            line.name().setHorizontalTextPosition(JLabel.LEADING);
        }
        FoldCard card = new FoldCard(line, () -> actions.toggle(number));
        JLabel value = new JLabel(value(stop.system(), stop.losses()));
        value.setForeground(stop.losses() > 0 ? UiColors.danger() : getForeground());
        card.addAside(value);
        if (number == shown.opened()) {
            card.open(details(number, stop));
        }
        marked.add(line);
        return card;
    }

    private JComponent details(int number, Stop stop) {
        int system = shown.way().stops().get(number);
        JPanel details = FoldCard.column();
        details.setBorder(BorderFactory.createEmptyBorder(TileLine.PADDING, INDENT, TileLine.PADDING,
                TileLine.PADDING));
        FactRows rows = new FactRows();
        rows.show(Stream.concat(Stream.of(new Fact("Region", stop.system().region())), shown.facts().stream())
                .toList());
        StarMapSystemPane.add(details, rows, 0);
        List<JButton> buttons = new ArrayList<>(List.of(button("Show", "See everything about this system",
                () -> actions.choose(system))));
        if (jumps.canChange(number)) {
            buttons.add(stop.pinned()
                    ? button("Unpin", "Let another ship or other options change this stop",
                            () -> actions.change(() -> jumps.leaveOut(stop.system())))
                    : button("Pin", "Stop here with every ship and all options",
                            () -> actions.change(jumps::pin)));
            buttons.add(button("Avoid", "Never stop here, and leave it out of your routes too",
                    () -> actions.avoid(system)));
        }
        StarMapSystemPane.add(details, ButtonSizing.row(6, buttons.toArray(JButton[]::new)), TileLine.GAP);
        if (jumps.canChange(number)) {
            addOthers(details, system);
        }
        return details;
    }

    private static JButton button(String text, String toolTip, Runnable action) {
        JButton button = new JButton(text);
        button.setToolTipText(toolTip);
        button.setMargin(new Insets(2, 4, 2, 4));
        button.setFocusable(false);
        button.addActionListener(e -> action.run());
        return button;
    }

    private void addOthers(JPanel details, int system) {
        Choice now = shown.choices().stream().filter(choice -> choice.system() == system).findFirst().orElse(null);
        List<Choice> others = shown.choices().stream().filter(choice -> choice != now).toList();
        StarMapSystemPane.add(details, Titles.section(others.isEmpty() ? "No other place to stop"
                : "Stop somewhere else"), TileLine.GAP);
        StarMapList list = new StarMapList(chosen -> actions.change(() -> jumps.use(chosen[0])));
        list.setOpaque(false);
        list.show(others.stream().limit(OFFERED).map(choice -> entry(choice, now)).toList());
        StarMapSystemPane.add(details, list, TileLine.PADDING);
        if (others.size() > OFFERED) {
            StarMapSystemPane.add(details, UiColors.mutedLabel("Click a ring on the map for "
                    + (others.size() - OFFERED) + " more"), TileLine.PADDING);
        }
    }

    private Entry entry(Choice choice, Choice now) {
        StarSystem other = shown.map().system(choice.system());
        String value = choice.gates() > 0 ? gates(choice.gates()) : now == null
                ? JumpText.distance(choice.lightYears())
                : (choice.lightYears() < now.lightYears() ? "−" : "+")
                        + JumpText.distance(Math.abs(choice.lightYears() - now.lightYears()));
        return new Entry(colors.security(other.security()), other.name(), stations(choice.system()), value,
                choice.system());
    }

    @Override
    protected void paintChildren(Graphics graphics) {
        super.paintChildren(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        FlatUIUtils.setRenderingHints(g);
        g.setColor(UiColors.blend(Icons.accent(), getBackground(), 0.6));
        g.setStroke(new BasicStroke(2));
        for (int i = 1; i < marked.size(); i++) {
            Point from = markOf(marked.get(i - 1));
            Point to = markOf(marked.get(i));
            g.draw(new Line2D.Double(from.x, from.y + MARK / 2.0 + 1, to.x, to.y - MARK / 2.0 - 1));
        }
        g.dispose();
    }

    private Point markOf(JComponent line) {
        return SwingUtilities.convertPoint(line, TileLine.PADDING + MARK / 2, line.getHeight() / 2, this);
    }

    record Mark(Color dot, Color ring) implements Icon {

        @Override
        public void paintIcon(Component component, Graphics graphics, int x, int y) {
            Graphics2D g = (Graphics2D) graphics.create();
            FlatUIUtils.setRenderingHints(g);
            g.setColor(dot);
            g.fill(new Ellipse2D.Double(x + 3.0, y + 3.0, MARK - 6.0, MARK - 6.0));
            g.setColor(ring);
            g.setStroke(new BasicStroke(2));
            g.draw(new Ellipse2D.Double(x + 1.0, y + 1.0, MARK - 2.0, MARK - 2.0));
            g.dispose();
        }

        @Override
        public int getIconWidth() {
            return MARK;
        }

        @Override
        public int getIconHeight() {
            return MARK;
        }
    }
}
