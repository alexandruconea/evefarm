package com.evefarm.ui;

import org.junit.jupiter.api.Test;

import javax.swing.ButtonGroup;
import javax.swing.JLabel;
import javax.swing.JRadioButton;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RadioTileTest {

    private final ButtonGroup group = new ButtonGroup();
    private final List<String> chosen = new ArrayList<>();
    private final RadioTile first = tile("First");
    private final RadioTile second = tile("Second");

    private RadioTile tile(String name) {
        RadioTile tile = new RadioTile(group, name, new JLabel(name), () -> chosen.add(name));
        tile.setSize(200, 24);
        return tile;
    }

    private static JRadioButton radio(RadioTile tile) {
        return Arrays.stream(tile.getComponents()).filter(JRadioButton.class::isInstance)
                .map(JRadioButton.class::cast).findFirst().orElseThrow();
    }

    private List<Boolean> selected() {
        return Stream.of(first, second).map(tile -> radio(tile).isSelected()).toList();
    }

    @Test
    void aClickAnywhereOnTheTileChoosesIt() {
        Mouse.click(second, Mouse.at(180, 12), 1);
        assertEquals(List.of(false, true), selected());
        Mouse.click(first, Mouse.at(4, 12), 1);
        assertEquals(List.of(true, false), selected());

        assertEquals(List.of("Second", "First"), chosen);
    }

    @Test
    void whatIsShownAsChosenIsNotAnsweredTo() {
        second.choose();

        assertEquals(List.of(false, true), selected());
        assertEquals(List.of(), chosen);
    }

    @Test
    void theKeyboardAndAScreenReaderFindTheRadioButton() {
        assertEquals("Second", radio(second).getAccessibleContext().getAccessibleName());
        radio(second).doClick();
        assertEquals(List.of("Second"), chosen);
    }
}
