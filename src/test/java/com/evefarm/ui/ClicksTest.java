package com.evefarm.ui;

import org.junit.jupiter.api.Test;

import javax.swing.JPanel;
import java.awt.Cursor;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

class ClicksTest {

    private static final Rectangle JITA = Mouse.at(10, 10);
    private static final Rectangle STILL_JITA = Mouse.at(40, 18);
    private static final Rectangle AMARR = Mouse.at(10, 30);
    private static final Rectangle NOTHING = Mouse.at(10, 90);

    private final JPanel list = new JPanel();
    private final List<String> heard = new ArrayList<>();

    private static String thingAt(Point point) {
        return point.y < 20 ? "Jita" : point.y < 40 ? "Amarr" : null;
    }

    private void drag(Rectangle from, Rectangle to, int clicks) {
        Mouse.press(list, from, clicks);
        Mouse.release(list, to, 0);
    }

    @Test
    void aClickCountsWhileThePointerStaysOnTheSameThing() {
        Clicks.each(list, ClicksTest::thingAt, heard::add);

        drag(JITA, STILL_JITA, 1);
        drag(JITA, AMARR, 1);
        drag(JITA, NOTHING, 1);
        drag(NOTHING, JITA, 1);
        drag(NOTHING, NOTHING, 1);
        assertEquals(List.of("Jita"), heard);

        drag(AMARR, AMARR, 1);
        drag(AMARR, AMARR, 2);
        drag(AMARR, AMARR, 3);
        assertEquals(List.of("Jita", "Amarr", "Amarr", "Amarr"), heard);
    }

    @Test
    void onlyTheLeftButtonClicks() {
        Clicks.each(list, ClicksTest::thingAt, heard::add);

        for (int event : List.of(MouseEvent.MOUSE_PRESSED, MouseEvent.MOUSE_RELEASED)) {
            list.dispatchEvent(new MouseEvent(list, event, 0, 0, 10, 10, 1, false, MouseEvent.BUTTON3));
        }

        assertEquals(List.of(), heard);
    }

    @Test
    void aDoubleClickLeavesACardAsTheFirstClickMadeIt() {
        Clicks.onCards(list, ClicksTest::thingAt, heard::add);

        drag(JITA, STILL_JITA, 1);
        drag(JITA, JITA, 2);
        assertEquals(List.of("Jita"), heard);

        drag(JITA, JITA, 3);
        drag(JITA, AMARR, 1);
        assertEquals(List.of("Jita", "Jita"), heard);
    }

    @Test
    void aDoubleClickIsTwoClicksOnTheSameThing() {
        Clicks.twice(list, ClicksTest::thingAt, heard::add);

        drag(JITA, JITA, 1);
        assertEquals(List.of(), heard);
        drag(JITA, STILL_JITA, 2);
        assertEquals(List.of("Jita"), heard);

        drag(JITA, JITA, 3);
        drag(AMARR, AMARR, 1);
        drag(JITA, JITA, 2);
        drag(JITA, JITA, 1);
        drag(JITA, AMARR, 2);
        assertEquals(List.of("Jita"), heard);
    }

    @Test
    void theSecondClickOfOneThatOpenedThePageDoesNothing() {
        Clicks.twice(list, ClicksTest::thingAt, heard::add);

        drag(JITA, JITA, 2);

        assertEquals(List.of(), heard);
    }

    @Test
    void aLinkOpensOnceForADoubleClickAndSaysWhatItIs() {
        Clicks.onLinks(list, ClicksTest::thingAt, link -> "Open " + link, heard::add);

        drag(JITA, STILL_JITA, 1);
        drag(JITA, JITA, 2);
        assertEquals(List.of("Jita"), heard);

        Mouse.move(list, AMARR);
        assertEquals("Open Amarr", list.getToolTipText());
        assertEquals(Cursor.HAND_CURSOR, list.getCursor().getType());
        Mouse.move(list, NOTHING);
        assertNull(list.getToolTipText());
        assertFalse(list.isCursorSet());
    }
}
