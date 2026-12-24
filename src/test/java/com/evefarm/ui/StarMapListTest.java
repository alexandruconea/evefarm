package com.evefarm.ui;

import com.evefarm.ui.StarMapList.Entry;
import org.junit.jupiter.api.Test;

import java.awt.Color;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class StarMapListTest {

    private static final int WIDTH = 260;
    private static final int ON_NAME = 40;
    private static final int ON_CROSS = WIDTH - 12;

    private final List<String> heard = new ArrayList<>();

    private static StarMapList show(StarMapList list) {
        list.show(List.of(new Entry(Color.RED, "Uedama", "The Citadel", "0.5", 7),
                new Entry(Color.GREEN, "Tama", "The Citadel", "0.3", 9)));
        list.setSize(WIDTH, 200);
        return list;
    }

    private static void click(StarMapList list, int row, int x) {
        Mouse.click(list, Mouse.at(x, list.getCellBounds(row, row).y + 5), 1);
    }

    private static String toolTip(StarMapList list, int x) {
        return list.getToolTipText(new MouseEvent(list, MouseEvent.MOUSE_MOVED, 0, 0, x, 5, 0, false));
    }

    @Test
    void aClickOnTheCrossRemovesTheRowAndOneElsewhereOpensIt() {
        StarMapList list = show(new StarMapList(systems -> heard.add("open " + systems[0]),
                systems -> heard.add("remove " + systems[0])));

        click(list, 1, ON_NAME);
        click(list, 0, ON_CROSS);

        assertEquals(List.of("open 9", "remove 7"), heard);
        assertEquals("Remove Uedama", toolTip(list, ON_CROSS));
        assertNull(toolTip(list, ON_NAME));
    }

    @Test
    void aListWithoutCrossesOnlyOpens() {
        StarMapList list = show(new StarMapList(systems -> heard.add("open " + systems[0])));

        click(list, 0, ON_CROSS);

        assertEquals(List.of("open 7"), heard);
        assertNull(toolTip(list, ON_CROSS));
    }

    @Test
    void movingFromTheNameToTheCrossWhileClickingDoesNothing() {
        StarMapList list = show(new StarMapList(systems -> heard.add("open " + systems[0]),
                systems -> heard.add("remove " + systems[0])));

        Mouse.press(list, Mouse.at(ON_NAME, 5), 1);
        Mouse.release(list, Mouse.at(ON_CROSS, 5), 1);
        Mouse.press(list, Mouse.at(ON_CROSS, 5), 1);
        Mouse.release(list, Mouse.at(ON_NAME, 5), 1);

        assertEquals(List.of(), heard);
    }
}
