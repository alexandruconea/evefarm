package com.evefarm.ui;

import com.evefarm.model.SkillInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SkillListTest {

    private static final SkillInfo DRONES = skill(3436, "Drones", "Drones");
    private static final SkillInfo FIGHTERS = skill(23069, "Fighters", "Drones");
    private static final SkillInfo HULL_UPGRADES = skill(3394, "Hull Upgrades", "Armor");
    private static final Map<Integer, Integer> TRAINED = Map.of(3436, 5, 3394, 3);
    private static final Map<Integer, Integer> PLANNED = Map.of(3394, 5);

    private final List<SkillInfo> chosen = new ArrayList<>();
    private SkillList list;

    private static SkillInfo skill(int id, String name, String group) {
        return new SkillInfo(id, name, group, "", 1, "Memory", "Perception", List.of());
    }

    @BeforeEach
    void setUp() throws Exception {
        onScreen(() -> {
            list = new SkillList(List.of(FIGHTERS, DRONES, HULL_UPGRADES),
                    skill -> TRAINED.getOrDefault(skill.skillId(), 0),
                    skill -> PLANNED.getOrDefault(skill.skillId(), 0), chosen::add);
            list.setSize(300, 400);
        });
    }

    private static void onScreen(Runnable action) throws Exception {
        SwingUtilities.invokeAndWait(action);
    }

    private List<String> lines() {
        return IntStream.range(0, list.getModel().getSize())
                .mapToObj(row -> list.getModel().getElementAt(row).toString()).toList();
    }

    private void click(int row) {
        Mouse.click(list, list.getCellBounds(row, row), 1);
    }

    private List<String> texts(int row) {
        Component shown = list.getCellRenderer().getListCellRendererComponent(list, list.getModel().getElementAt(row),
                row, false, false);
        List<String> texts = new ArrayList<>();
        collect((Container) shown, texts);
        return texts;
    }

    private static void collect(Container container, List<String> texts) {
        for (Component child : container.getComponents()) {
            if (child instanceof JLabel label && label.isVisible() && !label.getText().isEmpty()) {
                texts.add(label.getText());
            } else if (child instanceof Container inner) {
                collect(inner, texts);
            }
        }
    }

    @Test
    void aClickOnAGroupOpensItAndAnotherOneClosesIt() throws Exception {
        onScreen(() -> {
            assertEquals(List.of("Armor", "Drones"), lines());

            click(1);
            assertEquals(List.of("Armor", "Drones", "Drones", "Fighters"), lines());

            click(1);
            assertEquals(List.of("Armor", "Drones"), lines());
        });
    }

    @Test
    void aDoubleClickLeavesTheGroupOpen() throws Exception {
        onScreen(() -> {
            click(1);
            Mouse.click(list, list.getCellBounds(1, 1), 2);

            assertEquals(List.of("Armor", "Drones", "Drones", "Fighters"), lines());
        });
    }

    @Test
    void aGroupCountsWhatIsTrainedAndASkillShowsItsLevels() throws Exception {
        onScreen(() -> {
            click(0);

            assertEquals(List.of("Armor", "1 of 1"), texts(0));
            assertEquals(List.of("Hull Upgrades", "III", "→ V"), texts(1));
            assertEquals(List.of("Drones", "1 of 2"), texts(2));
        });
    }

    @Test
    void theChosenSkillIsToldOnceAndForgottenWhenItsGroupCloses() throws Exception {
        onScreen(() -> {
            click(1);
            list.setSelectedIndex(3);
            list.setSelectedIndex(3);
            assertEquals(List.of(FIGHTERS), chosen);

            click(1);
            assertEquals(Arrays.asList(FIGHTERS, null), chosen);
            assertEquals("Drones", list.getSelectedValue().toString());
        });
    }

    @Test
    void aSearchOpensTheGroupsWithMatchesAndKeepsTheChosenSkill() throws Exception {
        onScreen(() -> {
            click(1);
            list.setSelectedIndex(3);

            list.search("fight");
            assertEquals(List.of("Drones", "Fighters"), lines());
            assertEquals(FIGHTERS, list.getSelectedValue().skill());

            list.search("hull");
            assertEquals(List.of("Armor", "Hull Upgrades"), lines());

            list.search("");
            assertEquals(List.of("Armor", "Drones", "Drones", "Fighters"), lines(), "Drones was open before");
            assertEquals(Arrays.asList(FIGHTERS, null), chosen, "told once that it can't be seen any more");
        });
    }
}
