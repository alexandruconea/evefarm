package com.evefarm.ui;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LevelPickerTest {

    private final List<Integer> picked = new ArrayList<>();
    private final LevelPicker picker = new LevelPicker(5, picked::add);

    private void clickOnSquare(int square) {
        picker.setSize(picker.getPreferredSize());
        Mouse.click(picker, Mouse.at((2 * square - 1) * picker.getWidth() / 10, picker.getHeight() / 2), 1);
    }

    private void press(String key) {
        picker.getActionMap().get(key).actionPerformed(null);
    }

    @Test
    void aClickSetsTheLevelAndAClickOnTheLastSquareTakesOneOff() {
        clickOnSquare(3);
        clickOnSquare(5);
        clickOnSquare(5);
        clickOnSquare(1);
        clickOnSquare(1);

        assertEquals(List.of(3, 5, 4, 1, 0), picked);
        assertEquals(0, picker.level());
    }

    @Test
    void theArrowKeysMoveOneLevelAndStopAtTheEnds() {
        press("LEFT");
        press("RIGHT");
        press("RIGHT");
        press("LEFT");
        assertEquals(List.of(1, 2, 1), picked);

        picker.show(5, 5);
        press("RIGHT");
        assertEquals(List.of(1, 2, 1), picked);
    }

    @Test
    void aLevelIsNeverHigherThanTheMost() {
        picker.show(5, 3);

        assertEquals(3, picker.level());
        assertEquals(List.of(), picked);
    }
}
