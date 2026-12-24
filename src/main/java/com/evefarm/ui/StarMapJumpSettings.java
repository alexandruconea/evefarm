package com.evefarm.ui;

import com.evefarm.db.dao.SettingsDao;
import com.evefarm.model.Economizers;
import com.evefarm.model.JumpDrive;
import com.evefarm.model.JumpPilot;
import com.evefarm.model.JumpShip;
import com.evefarm.model.JumpSkills;
import com.evefarm.service.ItemIconService;
import com.evefarm.service.ItemIconService.EveImage;
import com.evefarm.service.JumpPlanner.Stops;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.DefaultComboBoxModel;
import javax.swing.DefaultListCellRenderer;
import javax.swing.Icon;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

final class StarMapJumpSettings extends JPanel {

    private static final int GAP = 6;
    private static final int GLYPH = 15;
    private static final int FEW = 3;
    private static final int MOST_FATIGUE = 300;
    private static final String ABOUT_ECONOMIZERS = "Jump Drive Economizers are modules for the low slots that save "
            + "isotopes. Only jump freighters and the Rorqual can fit them.";
    private static final String BY_HAND = "by_hand";

    private final ItemIconService icons;
    private final SettingsDao settingsDao;
    private final Runnable changed;
    private final JComboBox<Object> shipCombo = new JComboBox<>();
    private final FoldCard skillsCard;
    private final JPanel skillsDetails = FoldCard.column();
    private final JPanel pilotRows = FoldCard.column();
    private final LevelPicker calibration = skill(JumpSkills.CALIBRATION);
    private final LevelPicker conservation = skill(JumpSkills.CONSERVATION);
    private final LevelPicker freighters = skill(JumpSkills.FREIGHTERS);
    private final JComponent freightersRow;
    private final FoldCard optionsCard;
    private final JPanel optionsDetails = FoldCard.plain(new GridBagLayout());
    private final JComboBox<Stops> stopsCombo = new JComboBox<>(Stops.values());
    private final LevelPicker economizerPicker = new LevelPicker(0, this::fitted);
    private final JComboBox<Object> kindCombo = new JComboBox<>(Economizers.Kind.values());
    private final JPanel economizerRow = FoldCard.plain(new BorderLayout(GAP, 0));
    private final JLabel economizerLabel = new JLabel("Economizers:");
    private final JSpinner fatigueSpinner = Inputs.whole(new SpinnerNumberModel(0, 0, MOST_FATIGUE, 10));
    private List<JumpPilot> pilots = List.of();
    private Long pilot;
    private boolean chosenBefore;
    private JumpSkills byHand;
    private JLabel reachByHand = new JLabel();
    private boolean everyone;
    private boolean filling;

    StarMapJumpSettings(ItemIconService icons, SettingsDao settingsDao, Runnable changed) {
        this.icons = icons;
        this.settingsDao = settingsDao;
        this.changed = changed;
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        shipCombo.setRenderer(new ShipRenderer());
        shipCombo.setMaximumRowCount(16);
        ComboFilter.install(shipCombo);
        skillsCard = new FoldCard(new TileLine(null, " ", " "), this::toggleSkills);
        optionsCard = new FoldCard(new TileLine(glyph("gear"), "Options", " "), this::toggleOptions);
        StarMapSystemPane.add(this, skillsCard, 0);
        StarMapSystemPane.add(this, optionsCard, TileLine.PADDING);

        StarMapSystemPane.add(skillsDetails, pilotRows, 0);
        StarMapSystemPane.add(skillsDetails, skillRow("Jump Drive Calibration", calibration,
                "Every level adds 20% to the range"), GAP);
        StarMapSystemPane.add(skillsDetails, skillRow("Jump Fuel Conservation", conservation,
                "Every level saves 10% of the fuel"), 0);
        freightersRow = skillRow("Jump Freighters", freighters, "Every level saves 10% of the fuel");
        StarMapSystemPane.add(skillsDetails, freightersRow, 0);
        skillsDetails.setBorder(BorderFactory.createEmptyBorder(0, 0, GAP, 0));

        economizerRow.setBorder(BorderFactory.createEmptyBorder());
        economizerRow.add(kindCombo, BorderLayout.CENTER);
        economizerRow.add(economizerPicker, BorderLayout.EAST);
        kindCombo.setRenderer(new KindRenderer());
        kindCombo.setPrototypeDisplayValue(line(Economizers.Kind.PROTOTYPE));
        kindCombo.setToolTipText(ABOUT_ECONOMIZERS);
        economizerLabel.setToolTipText(ABOUT_ECONOMIZERS);
        economizerPicker.setToolTipText("How many of them are fitted");
        JPanel fatigue = FoldCard.plain(new BorderLayout(GAP, 0));
        fatigue.setBorder(BorderFactory.createEmptyBorder());
        fatigue.add(fatigueSpinner, BorderLayout.CENTER);
        fatigue.add(new JLabel("min"), BorderLayout.EAST);
        fatigueSpinner.setToolTipText("The jump fatigue you start with, as EVE shows it next to your ship");
        addOption(0, new JLabel("Stop in:"), stopsCombo);
        addOption(1, economizerLabel, economizerRow);
        addOption(2, new JLabel("Fatigue now:"), fatigue);

        restore();
        shipCombo.addActionListener(e -> {
            if (!filling && ship() != null) {
                settingsDao.set(SettingsDao.JUMP_SHIP, String.valueOf(ship().typeId()));
                showPilots();
                changed.run();
            }
        });
        stopsCombo.addActionListener(e -> optionChanged());
        kindCombo.addActionListener(e -> optionChanged());
        fatigueSpinner.addChangeListener(e -> optionChanged());
        if (!"false".equals(settingsDao.getOrDefault(SettingsDao.JUMP_SKILLS_OPEN, ""))) {
            toggle(skillsCard, skillsDetails);
        }
    }

    private LevelPicker skill(int skillId) {
        return new LevelPicker(JumpSkills.MOST, level -> trained(skillId, level));
    }

    private static Icon glyph(String name) {
        return FontAwesome.icon(name, FontAwesome::neutral, GLYPH, ItemIconService.RENDER_SIZE,
                ItemIconService.RENDER_SIZE);
    }

    private static JComponent skillRow(String name, LevelPicker levels, String toolTip) {
        JPanel row = FoldCard.plain(new BorderLayout(GAP, 0));
        row.setBorder(BorderFactory.createEmptyBorder(1, TileLine.PADDING, 1, TileLine.PADDING));
        row.add(new JLabel(name), BorderLayout.CENTER);
        row.add(levels, BorderLayout.EAST);
        levels.setToolTipText(toolTip);
        return row;
    }

    private void addOption(int y, JLabel label, JComponent input) {
        GridBagConstraints c = new GridBagConstraints();
        c.gridy = y;
        c.anchor = GridBagConstraints.WEST;
        c.insets = new Insets(y == 0 ? 0 : GAP, 0, 0, 8);
        optionsDetails.add(label, c);
        c.gridx = 1;
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.insets = new Insets(y == 0 ? 0 : GAP, 0, 0, 0);
        optionsDetails.add(input, c);
    }

    private void restore() {
        String chosen = settingsDao.getOrDefault(SettingsDao.JUMP_PILOT, "");
        chosenBefore = !chosen.isEmpty();
        pilot = chosen.matches("\\d{1,18}") ? Long.valueOf(chosen) : null;
        String levels = settingsDao.getOrDefault(SettingsDao.JUMP_SKILLS, "");
        byHand = levels.matches("[0-5],[0-5],[0-5]") ? new JumpSkills(levels.charAt(0) - '0',
                levels.charAt(2) - '0', levels.charAt(4) - '0') : JumpSkills.ALL_AT_FIVE;
        settingsDao.getEnum(SettingsDao.JUMP_STOPS, Stops.class)
                .ifPresentOrElse(stopsCombo::setSelectedItem, () -> stopsCombo.setSelectedItem(Stops.PREFER_STATIONS));
        String[] economizers = settingsDao.getOrDefault(SettingsDao.JUMP_ECONOMIZERS, "").split(",");
        Economizers saved = Stream.of(Economizers.Kind.values())
                .filter(kind -> economizers.length == 2 && economizers[1].equals(kind.name())
                        && economizers[0].matches("[1-9]")).findFirst()
                .map(kind -> new Economizers(Integer.parseInt(economizers[0]), kind)).orElse(Economizers.NONE);
        kindCombo.setSelectedItem(saved.kind());
        economizerPicker.show(Math.max(1, saved.count()), Math.max(1, saved.count()));
    }

    JComboBox<?> shipCombo() {
        return shipCombo;
    }

    void show(List<JumpShip> ships, List<JumpPilot> newPilots) {
        pilots = newPilots;
        if (!chosenBefore || pilot != null && pilot().isEmpty()) {
            pilot = pilots.stream().filter(JumpPilot::hasSkills).map(JumpPilot::characterId).findFirst().orElse(null);
        }
        fill(ships);
        showPilots();
    }

    private void fill(List<JumpShip> ships) {
        int wanted = ship() == null ? settingsDao.getInt(SettingsDao.JUMP_SHIP, 0) : ship().typeId();
        filling = true;
        try {
            shipCombo.setPrototypeDisplayValue(ships.stream().map(StarMapJumpSettings::line)
                    .max(Comparator.comparingInt(String::length)).orElse(""));
            shipCombo.setModel(new DefaultComboBoxModel<>(ships.toArray()));
            ships.stream().filter(ship -> ship.typeId() == wanted).findFirst()
                    .or(() -> ships.stream().filter(ship -> pilot().filter(flyer -> flyer.canFly(ship)).isPresent())
                            .findFirst())
                    .ifPresent(shipCombo::setSelectedItem);
        } finally {
            filling = false;
        }
    }

    private static String line(JumpShip ship) {
        return ship.name() + "  ·  " + ship.group();
    }

    private static String line(Economizers.Kind kind) {
        return kind == Economizers.Kind.NONE ? kind.toString() : kind + "  ·  " + saving(new Economizers(1, kind));
    }

    private static String saving(Economizers fitted) {
        return "−" + Math.round(100 * (1 - fitted.fuelShare())) + "% fuel";
    }

    private Optional<JumpPilot> pilot() {
        return pilots.stream().filter(known -> pilot != null && known.characterId() == pilot).findFirst();
    }

    JumpShip ship() {
        return (JumpShip) shipCombo.getSelectedItem();
    }

    JumpSkills skills() {
        return pilot().map(JumpPilot::skills).orElse(byHand);
    }

    JumpDrive drive() {
        return ship() == null ? null : new JumpDrive(ship(), skills(), economizers());
    }

    Economizers economizers() {
        return new Economizers(economizerPicker.level(), (Economizers.Kind) kindCombo.getSelectedItem());
    }

    private void fitted(int count) {
        if (count == 0) {
            economizerPicker.show(1, ship().economizerSlots());
            kindCombo.requestFocusInWindow();
            kindCombo.setSelectedItem(Economizers.Kind.NONE);
        } else {
            optionChanged();
        }
    }

    Stops stops() {
        return (Stops) stopsCombo.getSelectedItem();
    }

    int fatigue() {
        return ((Number) fatigueSpinner.getValue()).intValue();
    }

    private void toggleSkills() {
        toggle(skillsCard, skillsDetails);
        settingsDao.set(SettingsDao.JUMP_SKILLS_OPEN, String.valueOf(skillsCard.isOpen()));
    }

    private void toggleOptions() {
        toggle(optionsCard, optionsDetails);
    }

    private static void toggle(FoldCard card, JComponent details) {
        if (card.isOpen()) {
            card.close();
        } else {
            card.open(details);
        }
    }

    private void optionChanged() {
        settingsDao.set(SettingsDao.JUMP_STOPS, stops().name());
        settingsDao.set(SettingsDao.JUMP_ECONOMIZERS, economizers().count() + "," + economizers().kind().name());
        describe();
        changed.run();
    }

    private void choose(Long newPilot) {
        pilot = newPilot;
        chosenBefore = true;
        settingsDao.set(SettingsDao.JUMP_PILOT, pilot == null ? BY_HAND : String.valueOf(pilot));
        describe();
        changed.run();
    }

    private void trained(int skillId, int level) {
        JumpSkills now = skills();
        byHand = new JumpSkills(skillId == JumpSkills.CALIBRATION ? level : now.calibration(),
                skillId == JumpSkills.CONSERVATION ? level : now.conservation(),
                skillId == JumpSkills.FREIGHTERS ? level : now.freighters());
        settingsDao.set(SettingsDao.JUMP_SKILLS, byHand.calibration() + "," + byHand.conservation() + ","
                + byHand.freighters());
        choose(null);
        showPilots();
    }

    private void showPilots() {
        pilotRows.removeAll();
        ButtonGroup group = new ButtonGroup();
        JumpShip ship = ship();
        List<JumpPilot> others = ship == null ? List.of() : pilots.stream()
                .filter(known -> !known.canFly(ship) && (pilot == null || known.characterId() != pilot)).toList();
        boolean shorter = !everyone && others.size() > FEW;
        for (JumpPilot known : pilots) {
            if (!shorter || !others.contains(known)) {
                StarMapSystemPane.add(pilotRows, row(group, icons.liveImage(EveImage.portrait(known.characterId()),
                        ItemIconService.RENDER_SIZE), known.name(), new JLabel(reach(known)), known.characterId()), 0);
            }
        }
        if (shorter) {
            StarMapSystemPane.add(pilotRows, moreRow(others.size() + " more can't fly it"), 0);
        }
        reachByHand = new JLabel();
        StarMapSystemPane.add(pilotRows, row(group, glyph("pen"), "Set by hand", reachByHand, null), 0);
        describe();
        pilotRows.revalidate();
        pilotRows.repaint();
    }

    private String reach(JumpPilot known) {
        return ship() == null ? "" : !known.hasSkills() ? "no skills yet" : known.canFly(ship())
                ? range(known.skills()) : "can't fly it";
    }

    private String range(JumpSkills skills) {
        return ship() == null ? "" : JumpText.range(new JumpDrive(ship(), skills, Economizers.NONE).range());
    }

    private JComponent row(ButtonGroup group, Icon picture, String name, JLabel reach, Long character) {
        JLabel label = new JLabel(name, picture, JLabel.LEADING);
        label.setIconTextGap(TileLine.GAP);
        label.putClientProperty("html.disable", Boolean.TRUE);
        reach.setForeground(UiColors.muted());
        JPanel content = new JPanel(new BorderLayout(GAP, 0));
        content.setOpaque(false);
        content.add(label, BorderLayout.CENTER);
        content.add(reach, BorderLayout.EAST);
        RadioTile row = new RadioTile(group, name, content, () -> choose(character));
        if (character == null ? pilot().isEmpty() : character.equals(pilot)) {
            row.choose();
        }
        return row;
    }

    private JComponent moreRow(String text) {
        Tile row = new Tile(new BorderLayout());
        row.setBorder(BorderFactory.createEmptyBorder(3, TileLine.PADDING, 3, 2 * TileLine.PADDING));
        row.add(UiColors.mutedLabel(text), BorderLayout.CENTER);
        row.add(new JLabel(Icons.EXPAND), BorderLayout.EAST);
        row.fill(null, Tile.pointedInOpened(this), row);
        row.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        Clicks.each(row, point -> row.contains(point) ? row : null, clicked -> {
            everyone = true;
            showPilots();
        });
        return row;
    }

    private void describe() {
        JumpSkills skills = skills();
        JumpShip ship = ship();
        calibration.show(skills.calibration(), JumpSkills.MOST);
        conservation.show(skills.conservation(), JumpSkills.MOST);
        freighters.show(skills.freighters(), JumpSkills.MOST);
        freightersRow.setVisible(ship != null && ship.fuelSaving() > 0);
        reachByHand.setText(range(byHand));
        Optional<JumpPilot> chosen = pilot();
        boolean grounded = ship != null && chosen.filter(flyer -> !flyer.canFly(ship)).isPresent();
        skillsCard.header().show(chosen.map(flyer -> icons.liveImage(EveImage.portrait(flyer.characterId()),
                        ItemIconService.RENDER_SIZE)).orElse(glyph("pen")),
                chosen.map(JumpPilot::name).orElse("Skills set by hand"), ship == null ? ""
                        : grounded ? "Can't fly the " + ship.name() + " yet  ·  " + range(skills)
                        : "Jumps " + range(skills) + " with the " + ship.name());
        int slots = ship == null ? 0 : ship.economizerSlots();
        economizerLabel.setVisible(slots > 0);
        economizerRow.setVisible(slots > 0);
        economizerPicker.setVisible(economizers().count() > 0);
        if (slots > 0) {
            economizerPicker.show(economizerPicker.level(), slots);
        }
        List<String> options = new ArrayList<>(List.of(stops().toString()));
        if (slots > 0 && economizers().count() > 0) {
            options.add(saving(economizers()));
        }
        if (fatigue() > 0) {
            options.add(JumpText.minutes(fatigue()) + " of fatigue");
        }
        optionsCard.header().show(glyph("gear"), "Options", String.join("  ·  ", options));
    }

    private static final class KindRenderer extends DefaultListCellRenderer {

        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean selected,
                                                      boolean focused) {
            return super.getListCellRendererComponent(list, index >= 0 && value instanceof Economizers.Kind kind
                    ? line(kind) : value, index, selected, focused);
        }
    }

    private final class ShipRenderer extends DefaultListCellRenderer {

        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean selected,
                                                      boolean focused) {
            super.getListCellRendererComponent(list, value, index, selected, focused);
            setIconTextGap(TileLine.GAP);
            if (value instanceof JumpShip ship) {
                setText(index < 0 ? ship.name() : line(ship));
                setIcon(icons.liveImage(EveImage.item(ship.typeId()), ItemIconService.RENDER_SIZE));
            } else if (value != null) {
                setIcon(glyph("gear"));
            }
            return this;
        }
    }
}
