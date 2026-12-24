package com.evefarm.ui;

import com.evefarm.model.Shortcuts;
import com.evefarm.model.StarMap;
import com.evefarm.model.StarSystem;
import com.evefarm.ui.StarMapFacts.Fact;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.ScrollPaneConstants;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Component;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

final class StarMapSystemPane extends JPanel {

    interface Actions {

        void setDestination(JComponent button, int system);

        void addWaypoint(JComponent button, int system);

        void routeFrom(int system);

        void routeTo(int system);

        void jumpFrom(int system);

        void jumpTo(int system);

        void avoid(int system);

        void zkillboard(int system);

        void dotlan(int system);

        void choose(int[] systems);

        void jumpRangeChanged();
    }

    private static final String HINT = "hint";
    private static final String DETAILS = "details";
    private static final int GAP = 10;

    private final CardLayout cards = new CardLayout();
    private final JLabel nameLabel = new JLabel(" ");
    private final JLabel securityLabel = new JLabel(" ");
    private final JLabel placeLabel = UiColors.mutedLabel(" ");
    private final JButton avoidButton;
    private final JComboBox<JumpRange> rangeCombo = new JComboBox<>(JumpRange.values());
    private final JLabel rangeLabel = UiColors.mutedLabel(" ");
    private final FactRows factRows = new FactRows();
    private final JLabel stationsTitle = Titles.section("Stations");
    private final StarMapList gates;
    private final StarMapList wormholes;
    private final JPanel wormholesPanel = new JPanel(new BorderLayout(0, 4));
    private final JScrollPane scroll;
    private int system = -1;

    StarMapSystemPane(Actions actions, StarMapStations stations) {
        setLayout(cards);
        gates = new StarMapList(actions::choose);
        wormholes = new StarMapList(actions::choose);
        JButton destination = button("Set Destination", "bullseye",
                pressed -> actions.setDestination(pressed, system));
        JButton waypoint = button("Add Waypoint", "plus", pressed -> actions.addWaypoint(pressed, system));
        JButton from = button("Route From", "location-dot", () -> actions.routeFrom(system));
        JButton to = button("Route To", "route", () -> actions.routeTo(system));
        JButton jumpFrom = button("Jump From", null, () -> actions.jumpFrom(system));
        JButton jumpTo = button("Jump To", null, () -> actions.jumpTo(system));
        JButton killboard = button("zKillboard", null, () -> actions.zkillboard(system));
        JButton dotlan = button("Dotlan", null, () -> actions.dotlan(system));
        avoidButton = button("Avoid on Routes", null, () -> actions.avoid(system));
        destination.setToolTipText("Make this system the destination in EVE of the character you choose");
        waypoint.setToolTipText("Add this system after the waypoints the character you choose already has in EVE");
        killboard.setToolTipText("Open the latest fights in this system on zkillboard.com");
        dotlan.setToolTipText("Open this system on evemaps.dotlan.net");
        Titles.headline(nameLabel);
        securityLabel.setFont(nameLabel.getFont());
        for (JLabel label : List.of(nameLabel, placeLabel)) {
            label.putClientProperty("html.disable", Boolean.TRUE);
        }
        rangeCombo.setToolTipText("Show the systems a ship can jump to from here, with Jump Drive Calibration V");
        rangeCombo.setPrototypeDisplayValue(JumpRange.OFF);
        rangeCombo.addActionListener(e -> actions.jumpRangeChanged());

        JPanel content = new ScrolledPanel(null);
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        content.setBorder(BorderFactory.createEmptyBorder(GAP, GAP, GAP, GAP));
        JPanel header = new JPanel(new BorderLayout(8, 0));
        header.add(nameLabel, BorderLayout.CENTER);
        header.add(securityLabel, BorderLayout.EAST);
        add(content, header, 0);
        add(content, placeLabel, 2);
        add(content, ButtonSizing.row(6, destination, waypoint), GAP);
        add(content, ButtonSizing.row(6, from, to), 6);
        add(content, ButtonSizing.row(6, jumpFrom, jumpTo), 6);
        add(content, ButtonSizing.row(6, killboard, dotlan), 6);
        add(content, ButtonSizing.row(0, avoidButton), 6);
        add(content, factRows, GAP);
        add(content, Titles.section("Jump range"), GAP);
        add(content, rangeCombo, 4);
        add(content, rangeLabel, 4);
        wormholesPanel.setBorder(BorderFactory.createEmptyBorder(GAP, 0, 0, 0));
        wormholesPanel.add(Titles.section("Wormholes"), BorderLayout.NORTH);
        wormholesPanel.add(wormholes, BorderLayout.CENTER);
        add(content, wormholesPanel, 0);
        add(content, Titles.section("Stargates"), GAP);
        add(content, gates, 4);
        add(content, stationsTitle, GAP);
        add(content, stations, 4);

        scroll = new JScrollPane(content, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        JPanel hint = new JPanel(new GridBagLayout());
        hint.add(UiColors.mutedLabel("<html><center>Click a system on the map to see<br>who holds it, what is "
                + "happening there,<br>and what you own in it.</center></html>"));
        add(hint, HINT);
        add(scroll, DETAILS);
        cards.show(this, HINT);
    }

    static JButton button(String text, String icon, Runnable action) {
        return button(text, icon, button -> action.run());
    }

    static JButton button(String text, String icon, Consumer<JButton> action) {
        JButton button = new JButton(text);
        button.setMargin(new Insets(3, 6, 3, 6));
        if (icon != null) {
            button.setIcon(FontAwesome.icon(icon, FontAwesome::neutral, 13));
        }
        button.setFocusable(false);
        button.addActionListener(e -> action.accept(button));
        return button;
    }

    static void add(JPanel column, JComponent component, int gap) {
        if (gap > 0) {
            column.add(Box.createVerticalStrut(gap));
        }
        component.setAlignmentX(Component.LEFT_ALIGNMENT);
        column.add(component);
    }

    JumpRange jumpRange() {
        return (JumpRange) rangeCombo.getSelectedItem();
    }

    void turnJumpRangeOff() {
        rangeCombo.setSelectedItem(JumpRange.OFF);
    }

    void show(StarMap map, int newSystem, StarMapColors colors, List<Fact> facts, boolean avoided, int inRange,
              Shortcuts shortcuts) {
        if (newSystem < 0) {
            system = -1;
            cards.show(this, HINT);
            return;
        }
        StarSystem shown = map.system(newSystem);
        nameLabel.setText(shown.name());
        securityLabel.setText(shown.securityText());
        securityLabel.setForeground(colors.security(shown.security()));
        placeLabel.setText(shown.constellation() + "  ·  " + shown.region());
        avoidButton.setText(avoided ? "Stop Avoiding" : "Avoid on Routes");
        rangeLabel.setText(jumpRange() == JumpRange.OFF ? "See where capital ships can jump from here"
                : StarMapLook.systems(inRange) + " in range");
        factRows.show(facts);
        List<Shortcuts.Leg> legs = shortcuts.from(newSystem);
        wormholesPanel.setVisible(!legs.isEmpty());
        wormholes.show(legs.stream().map(leg -> {
            StarSystem other = map.system(leg.to());
            return new StarMapList.Entry(colors.security(other.security()), other.name(),
                    leg.isThroughHub() ? "through " + leg.hub() : other.region(), other.securityText(), leg.to());
        }).toList());
        gates.show(Arrays.stream(map.neighbors(newSystem)).mapToObj(neighbor -> {
            StarSystem other = map.system(neighbor);
            return new StarMapList.Entry(colors.security(other.security()), other.name(),
                    other.regionId() == shown.regionId() ? "" : other.region(), other.securityText(), neighbor);
        }).toList());
        int stations = map.stationsIn(shown.id()).size();
        stationsTitle.setText(stations == 0 ? "No NPC stations"
                : stations == 1 ? "1 NPC station" : stations + " NPC stations");
        cards.show(this, DETAILS);
        if (system != newSystem) {
            system = newSystem;
            scroll.getVerticalScrollBar().setValue(0);
        }
        revalidate();
        repaint();
    }
}
