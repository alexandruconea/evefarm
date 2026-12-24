package com.evefarm.ui;

import com.evefarm.db.Database;
import com.evefarm.db.MigrationRunner;
import com.evefarm.db.dao.SettingsDao;
import com.evefarm.model.Economizers;
import com.evefarm.model.Economizers.Kind;
import com.evefarm.model.JumpPilot;
import com.evefarm.model.JumpSkills;
import com.evefarm.service.ItemIconService;
import com.evefarm.service.JumpPlanner.Stops;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JRadioButton;
import javax.swing.JSpinner;
import javax.swing.SwingUtilities;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import static com.evefarm.model.JumpShipFixture.ARCHON;
import static com.evefarm.model.JumpShipFixture.PANTHER;
import static com.evefarm.model.JumpShipFixture.RHEA;
import static com.evefarm.model.JumpShipFixture.RORQUAL;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class StarMapJumpSettingsTest {

    private static final JumpPilot MINER = new JumpPilot(1, "Miner", Map.of(3_386, 5));
    private static final JumpPilot HAULER = new JumpPilot(2, "Hauler", Map.of(20_526, 4,
            JumpSkills.CALIBRATION, 4, JumpSkills.CONSERVATION, 3, JumpSkills.FREIGHTERS, 2));
    private static final JumpPilot HUNTER = new JumpPilot(3, "Hunter", Map.of(3_337, 5, 28_656, 1,
            JumpSkills.CALIBRATION, 5));
    private static final JumpPilot NEWCOMER = new JumpPilot(4, "Newcomer", Map.of());

    private final ItemIconService icons = mock(ItemIconService.class);
    private final List<String> changes = new ArrayList<>();
    private SettingsDao saved;

    @BeforeEach
    void setUp() {
        Database database = new Database(":memory:");
        MigrationRunner.run(database);
        saved = new SettingsDao(database);
        when(icons.liveImage(any(), anyInt())).thenReturn(Swatch.dot(Color.RED));
    }

    private StarMapJumpSettings settings(JumpPilot... pilots) {
        StarMapJumpSettings settings = new StarMapJumpSettings(icons, saved, () -> changes.add("changed"));
        settings.show(List.of(RHEA, RORQUAL, PANTHER, ARCHON), List.of(pilots));
        return settings;
    }

    private static <T extends Component> List<T> all(Container parent, Class<T> type) {
        List<T> found = new ArrayList<>();
        for (Component child : parent.getComponents()) {
            if (child.isVisible()) {
                if (type.isInstance(child)) {
                    found.add(type.cast(child));
                }
                if (child instanceof Container container) {
                    found.addAll(all(container, type));
                }
            }
        }
        return found;
    }

    private static List<String> texts(Container parent) {
        return all(parent, JLabel.class).stream().map(JLabel::getText).filter(text -> text != null
                && !text.isBlank()).toList();
    }

    private static List<String> pilots(StarMapJumpSettings settings) {
        return all(settings, JRadioButton.class).stream().map(radio -> (radio.isSelected() ? "* " : "")
                + String.join(" ", texts(radio.getParent()))).toList();
    }

    private static void click(StarMapJumpSettings settings, String text) {
        JLabel label = all(settings, JLabel.class).stream().filter(found -> text.equals(found.getText()))
                .reduce((first, last) -> last).orElseThrow();
        Tile row = (Tile) SwingUtilities.getAncestorOfClass(Tile.class, label);
        row.setSize(300, 30);
        Mouse.click(row, Mouse.at(20, 10), 1);
    }

    private static List<LevelPicker> levels(StarMapJumpSettings settings) {
        return all(settings, LevelPicker.class);
    }

    @Test
    void theMainCharacterWithSkillsIsChosenAtFirst() {
        StarMapJumpSettings settings = settings(NEWCOMER, HAULER, MINER);

        assertEquals(List.of("Newcomer no skills yet", "* Hauler 9 ly", "Miner can't fly it", "Set by hand 10 ly"),
                pilots(settings));
        assertEquals(new JumpSkills(4, 3, 2), settings.skills());
        assertEquals(List.of(4, 3, 2), levels(settings).stream().map(LevelPicker::level).toList());
        assertTrue(texts(settings).contains("Jumps 9 ly with the Rhea"));
        assertEquals(List.of(), changes);
    }

    @Test
    void theCharacterYouClickLendsItsSkillsAndIsRemembered() {
        StarMapJumpSettings settings = settings(HAULER, MINER);

        click(settings, "Miner");

        assertEquals(new JumpSkills(0, 0, 0), settings.skills());
        assertEquals(List.of("changed"), changes);
        assertTrue(texts(settings).contains("Can't fly the Rhea yet  ·  5 ly"));
        assertEquals(List.of("Hauler 9 ly", "* Miner can't fly it", "Set by hand 10 ly"),
                pilots(settings(HAULER, MINER)));
        assertEquals(List.of("* Hauler 9 ly", "Set by hand 10 ly"), pilots(settings(HAULER)));
    }

    @Test
    void anotherLevelGoesOnByHand() {
        StarMapJumpSettings settings = settings(HAULER);

        levels(settings).getFirst().getActionMap().get("RIGHT").actionPerformed(null);

        assertEquals(new JumpSkills(5, 3, 2), settings.skills());
        assertEquals(List.of("Hauler 9 ly", "* Set by hand 10 ly"), pilots(settings));
        assertEquals(List.of("changed"), changes);
        assertTrue(texts(settings).contains("Skills set by hand"));
        assertEquals(new JumpSkills(5, 3, 2), settings(HAULER).skills());
    }

    @Test
    void aLongListOfCharactersThatCantFlyTheShipIsFoldedAway() {
        JumpPilot[] many = IntStream.range(10, 15).mapToObj(i -> new JumpPilot(i, "Pilot " + i, Map.of(3_386, 1)))
                .toArray(JumpPilot[]::new);
        StarMapJumpSettings settings = settings(many);
        assertEquals(List.of("* Pilot 10 can't fly it", "Set by hand 10 ly"), pilots(settings));

        click(settings, "4 more can't fly it");

        assertEquals(6, pilots(settings).size());
        assertFalse(texts(settings).contains("4 more can't fly it"));
    }

    @Test
    void theFirstShipYourCharacterCanFlyIsChosenAndThenTheOneYouChose() {
        StarMapJumpSettings settings = settings(HUNTER);
        assertEquals(PANTHER, settings.ship());

        settings.shipCombo().setSelectedItem(ARCHON);

        assertEquals(List.of("changed"), changes);
        assertTrue(texts(settings).contains("Can't fly the Archon yet  ·  7 ly"));
        assertEquals(ARCHON, settings(HUNTER).ship());
    }

    @Test
    void onlyJumpFreightersAskForTheirSkillAndForEconomizers() {
        StarMapJumpSettings settings = settings(HAULER);
        click(settings, "Options");
        assertTrue(texts(settings).containsAll(List.of("Jump Freighters", "Economizers:")));
        assertEquals(3, levels(settings).size());
        assertEquals(2, all(settings, JComboBox.class).size());

        settings.shipCombo().setSelectedItem(RORQUAL);
        assertFalse(texts(settings).contains("Jump Freighters"));
        assertTrue(texts(settings).contains("Economizers:"));
        assertEquals(2, levels(settings).size());

        kinds(settings).setSelectedItem(Kind.LIMITED);
        assertEquals(3, levels(settings).size());
        settings.shipCombo().setSelectedItem(ARCHON);
        assertFalse(texts(settings).contains("Economizers:"));
        assertEquals(2, levels(settings).size());
        assertEquals(1, all(settings, JComboBox.class).size());
        assertTrue(texts(settings).contains("Stations if possible"));
    }

    private static JComboBox<?> kinds(StarMapJumpSettings settings) {
        return all(settings, JComboBox.class).get(1);
    }

    private static void press(LevelPicker squares, String key) {
        squares.getActionMap().get(key).actionPerformed(null);
    }

    @Test
    void thereAreNoEconomizersUntilYouChooseWhichOnes() {
        StarMapJumpSettings settings = settings(HAULER);
        click(settings, "Options");
        assertEquals(Kind.NONE, kinds(settings).getSelectedItem());
        assertEquals(Economizers.NONE, settings.economizers());
        assertTrue(texts(settings).contains("Stations if possible"));

        kinds(settings).setSelectedItem(Kind.EXPERIMENTAL);
        assertEquals(new Economizers(1, Kind.EXPERIMENTAL), settings.economizers());
        assertTrue(texts(settings).contains("Stations if possible  ·  −7% fuel"));
        press(levels(settings).getLast(), "RIGHT");
        assertEquals(new Economizers(2, Kind.EXPERIMENTAL), settings.economizers());
        assertTrue(texts(settings).contains("Stations if possible  ·  −13% fuel"));

        kinds(settings).setSelectedItem(Kind.NONE);
        assertEquals(Economizers.NONE, settings.economizers());
        assertEquals(3, levels(settings).size());
        assertEquals(3, changes.size());
    }

    @Test
    void takingTheLastEconomizerOffMeansNone() {
        StarMapJumpSettings settings = settings(HAULER);
        click(settings, "Options");
        kinds(settings).setSelectedItem(Kind.LIMITED);
        press(levels(settings).getLast(), "LEFT");

        assertEquals(Kind.NONE, kinds(settings).getSelectedItem());
        assertEquals(Economizers.NONE, settings.economizers());
        assertEquals(3, levels(settings).size());
        assertEquals(Economizers.NONE, settings(HAULER).economizers());

        kinds(settings).setSelectedItem(Kind.PROTOTYPE);
        assertEquals(new Economizers(1, Kind.PROTOTYPE), settings.economizers());
    }

    @Test
    void theListOfEconomizersSaysWhatEachOfThemSaves() {
        StarMapJumpSettings settings = settings(HAULER);
        click(settings, "Options");
        kinds(settings).setSelectedItem(Kind.LIMITED);

        assertEquals(List.of("None", "Limited  ·  −4% fuel", "Experimental  ·  −7% fuel",
                "Prototype  ·  −10% fuel"), IntStream.range(0, 4).mapToObj(i -> shown(kinds(settings), i)).toList());
        assertEquals("Limited", shown(kinds(settings), -1));
        assertTrue(kinds(settings).getToolTipText().contains("Only jump freighters and the Rorqual can fit them."));
    }

    private static <T> String shown(JComboBox<T> combo, int row) {
        T value = row < 0 ? combo.getItemAt(combo.getSelectedIndex()) : combo.getItemAt(row);
        return ((JLabel) combo.getRenderer().getListCellRendererComponent(new JList<>(combo.getModel()), value, row,
                false, false)).getText();
    }

    @Test
    void theEconomizersSavedByTheFirstVersionAreStillThere() {
        saved.set(SettingsDao.JUMP_ECONOMIZERS, "2,LIMITED");
        assertEquals(new Economizers(2, Kind.LIMITED), settings(HAULER).economizers());

        saved.set(SettingsDao.JUMP_ECONOMIZERS, "0,PROTOTYPE");
        StarMapJumpSettings settings = settings(HAULER);
        click(settings, "Options");
        assertEquals(Economizers.NONE, settings.economizers());
        assertEquals(Kind.NONE, kinds(settings).getSelectedItem());
    }

    @Test
    void theOptionsAreSummedUpAndRememberedExceptTheFatigue() {
        StarMapJumpSettings settings = settings(HAULER);
        click(settings, "Options");
        all(settings, JComboBox.class).getFirst().setSelectedItem(Stops.ONLY_STATIONS);
        kinds(settings).setSelectedItem(Kind.PROTOTYPE);
        press(levels(settings).getLast(), "RIGHT");
        all(settings, JSpinner.class).getFirst().setValue(90);

        assertTrue(texts(settings).contains("Only stations  ·  −18% fuel  ·  1 h 30 min of fatigue"));
        assertEquals(90, settings.fatigue());
        StarMapJumpSettings later = settings(HAULER);
        assertEquals(Stops.ONLY_STATIONS, later.stops());
        assertEquals(new Economizers(2, Kind.PROTOTYPE), later.economizers());
        assertEquals(0, later.fatigue());
    }

    @Test
    void theSkillsStayClosedOnceYouCloseThem() {
        StarMapJumpSettings settings = settings(HAULER);
        assertEquals(2, pilots(settings).size());

        click(settings, "Jumps 9 ly with the Rhea");

        assertEquals(List.of(), pilots(settings));
        StarMapJumpSettings later = settings(HAULER);
        assertEquals(List.of(), pilots(later));
        click(later, "Hauler");
        assertEquals(2, pilots(later).size());
        assertEquals(2, pilots(settings(HAULER)).size());
    }

    @Test
    void brokenSettingsAreLeftOut() {
        saved.set(SettingsDao.JUMP_PILOT, "someone");
        saved.set(SettingsDao.JUMP_SKILLS, "7,9");
        saved.set(SettingsDao.JUMP_STOPS, "NOWHERE");
        saved.set(SettingsDao.JUMP_ECONOMIZERS, "two,GOLD");
        saved.set(SettingsDao.JUMP_SHIP, "Rhea");

        StarMapJumpSettings settings = settings(HAULER);

        assertEquals(JumpSkills.ALL_AT_FIVE, settings.skills());
        assertEquals(Stops.PREFER_STATIONS, settings.stops());
        assertEquals(Economizers.NONE, settings.economizers());
        assertEquals(RHEA, settings.ship());
    }
}
