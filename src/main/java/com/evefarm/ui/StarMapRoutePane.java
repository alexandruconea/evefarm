package com.evefarm.ui;

import com.evefarm.model.StarMap;
import com.evefarm.model.StarSystem;
import com.evefarm.model.SystemKills;
import com.evefarm.service.RoutePlanner.Preference;
import com.evefarm.service.StarMapLiveService.Live;
import com.evefarm.ui.StarMapList.Entry;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

final class StarMapRoutePane extends JPanel {

    interface Actions {

        List<StarMap.Place> suggest(String text);

        boolean isSystem(String name);

        void routeTyped(String from, String to);

        void preferred(Preference preference);

        void swap();

        void clear();

        void setInGame(JComponent button);

        void stopAvoidingAll();

        void choose(int[] systems);
    }

    private static final int GAP = 10;

    private final JTextField fromField = new JTextField();
    private final JTextField toField = new JTextField();
    private final JComboBox<Preference> preferenceCombo = new JComboBox<>(Preference.values());
    private final JLabel summaryLabel = new JLabel(" ");
    private final JLabel avoidedLabel = UiColors.mutedLabel(" ");
    private final JButton avoidNothingButton = new JButton("Avoid Nothing");
    private final JPanel avoidedPanel = new JPanel(new BorderLayout(6, 0));
    private final JPanel inGamePanel = new JPanel(new BorderLayout());
    private final StarMapList steps;
    private boolean showing;

    StarMapRoutePane(Actions actions) {
        super(new BorderLayout(0, GAP));
        setBorder(BorderFactory.createEmptyBorder(GAP, GAP, GAP, GAP));
        steps = new StarMapList(actions::choose);
        for (JTextField field : List.of(fromField, toField)) {
            SuggestionPopup.install(field, InlineCompletion.Use.KNOWN_NAME, actions::suggest, StarMap.Place::name,
                    StarMap.Place::detail);
            field.addActionListener(e -> typed(actions));
        }
        Inputs.hint(fromField, "Start system");
        Inputs.hint(toField, "Destination");
        preferenceCombo.addActionListener(e -> {
            Preference chosen = preference();
            preferenceCombo.setToolTipText(chosen.description());
            if (!showing) {
                actions.preferred(chosen);
            }
        });
        JButton swapButton = new JButton(Icons.SWAP);
        swapButton.setToolTipText("Swap the start and the destination");
        swapButton.addActionListener(e -> actions.swap());
        JButton clearButton = new JButton("Clear", Icons.CLEAR);
        clearButton.addActionListener(e -> actions.clear());
        avoidNothingButton.addActionListener(e -> actions.stopAvoidingAll());
        Titles.bold(summaryLabel);

        JPanel form = new JPanel(new GridBagLayout());
        addRow(form, 0, "From:", fromField);
        addRow(form, 1, "To:", toField);
        addRow(form, 2, "Route:", preferenceCombo);
        addRow(form, 3, "", ButtonSizing.row(6, swapButton, clearButton));

        JButton inGameButton = StarMapSystemPane.button("Set in Game", "bullseye", actions::setInGame);
        inGameButton.setToolTipText("Send this route to EVE system by system, for the character you choose, so the "
                + "autopilot flies exactly this way");
        inGamePanel.add(inGameButton, BorderLayout.WEST);
        JPanel result = new JPanel(new BorderLayout(0, 6));
        result.add(summaryLabel, BorderLayout.NORTH);
        result.add(inGamePanel, BorderLayout.CENTER);

        avoidedPanel.add(avoidedLabel, BorderLayout.CENTER);
        avoidedPanel.add(avoidNothingButton, BorderLayout.EAST);
        JPanel top = new JPanel(new BorderLayout(0, GAP));
        top.add(form, BorderLayout.NORTH);
        top.add(avoidedPanel, BorderLayout.CENTER);
        top.add(result, BorderLayout.SOUTH);
        add(top, BorderLayout.NORTH);
        add(steps.scrolling(), BorderLayout.CENTER);
    }

    private void typed(Actions actions) {
        for (JTextField field : List.of(fromField, toField)) {
            if (!field.getText().isBlank() && !actions.isSystem(field.getText())) {
                Inputs.reject(field, "There is no system with this name");
                return;
            }
        }
        actions.routeTyped(fromField.getText(), toField.getText());
    }

    private static void addRow(JPanel form, int y, String label, JComponent input) {
        GridBagConstraints c = new GridBagConstraints();
        c.gridy = y;
        c.anchor = GridBagConstraints.WEST;
        c.insets = new Insets(y == 0 ? 0 : 6, 0, 0, 8);
        form.add(new JLabel(label), c);
        c.gridx = 1;
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.insets = new Insets(y == 0 ? 0 : 6, 0, 0, 0);
        form.add(input, c);
    }

    private Preference preference() {
        return (Preference) preferenceCombo.getSelectedItem();
    }

    void show(StarMap map, StarMapRoute route, Live live, StarMapColors colors) {
        showing = true;
        try {
            fromField.setText(name(route.from()));
            toField.setText(name(route.to()));
            preferenceCombo.setSelectedItem(route.preference());
            preferenceCombo.setToolTipText(route.preference().description());
        } finally {
            showing = false;
        }
        String avoided = route.avoided().stream().flatMap(id -> map.find(id).stream()).map(StarSystem::name)
                .collect(Collectors.joining(", "));
        avoidedPanel.setVisible(!avoided.isEmpty());
        avoidedLabel.setText("Avoiding " + avoided);
        avoidedLabel.setToolTipText("Avoiding " + avoided);
        summaryLabel.setText(route.summary(map));
        inGamePanel.setVisible(route.systems().size() > 1);
        showSteps(map, route.systems(), live, colors);
        revalidate();
        repaint();
    }

    void showSteps(StarMap map, List<Integer> systems, Live live, StarMapColors colors) {
        steps.show(IntStream.range(0, systems.size()).mapToObj(i -> {
            StarSystem system = map.system(systems.get(i));
            boolean newRegion = i == 0 || map.system(systems.get(i - 1)).regionId() != system.regionId();
            SystemKills kills = live.kills().getOrDefault(system.id(), SystemKills.NONE);
            return new Entry(colors.security(system.security()), system.name(), newRegion ? system.region() : "",
                    kills.ships() > 0 ? lost(kills.ships()) : system.securityText(), kills.ships() > 0,
                    systems.get(i));
        }).toList());
    }

    private static String name(StarSystem system) {
        return system == null ? "" : system.name();
    }

    private static String lost(int ships) {
        return ships == 1 ? "1 ship lost" : ships + " ships lost";
    }
}
