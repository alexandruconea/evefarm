package com.evefarm.ui;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.awt.Shape;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShapesTest {

    private static boolean holds(Shape shape, double x, double y) {
        return shape.contains(x - 0.01, y - 0.01, 0.02, 0.02);
    }

    @Test
    void theOtherThemesHaveRoundCorners() {
        for (Shape shape : new Shape[]{Shapes.box(0, 0, 100, 50, 10), Shapes.cell(0, 0, 100, 50, 10)}) {
            assertFalse(holds(shape, 1, 1));
            assertFalse(holds(shape, 99, 1));
            assertFalse(holds(shape, 1, 49));
            assertFalse(holds(shape, 99, 49));
            assertTrue(holds(shape, 5, 5));
            assertTrue(holds(shape, 95, 45));
        }
        assertFalse(WindowGround.isShown());
    }

    @Nested
    @ExtendWith(NewEdenLook.class)
    class InNewEden {

        @Test
        void aBoxHasOneCornerCutOffAsInTheGame() {
            Shape box = Shapes.box(0, 0, 100, 50, 10);

            assertTrue(holds(box, 1, 1));
            assertTrue(holds(box, 99, 1));
            assertTrue(holds(box, 1, 49));
            assertFalse(holds(box, 96, 46));
            assertTrue(holds(box, 94, 44));
            assertTrue(WindowGround.isShown());
        }

        @Test
        void aSmallCellHasSharpCorners() {
            Shape cell = Shapes.cell(0, 0, 12, 12, 3);

            assertTrue(holds(cell, 0.1, 0.1));
            assertTrue(holds(cell, 11.9, 11.9));
        }

        @Test
        void theCutIsNeverLargerThanHalfOfTheBox() {
            Shape flat = Shapes.box(0, 0, 100, 6, 10);

            assertTrue(holds(flat, 96, 1));
            assertTrue(holds(flat, 99, 2.9));
            assertFalse(holds(flat, 99, 5));
        }
    }
}
