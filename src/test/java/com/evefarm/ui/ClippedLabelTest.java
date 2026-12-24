package com.evefarm.ui;

import org.junit.jupiter.api.Test;

import javax.swing.SwingUtilities;
import java.awt.event.MouseEvent;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ClippedLabelTest {

    @Test
    void theToolTipHasTheWholeTextOnlyWhenItIsCut() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            ClippedLabel label = new ClippedLabel();
            label.setText("Cargo copied 12 times, 3 items were not found");
            MouseEvent over = new MouseEvent(label, MouseEvent.MOUSE_MOVED, 0, 0, 5, 5, 0, false);

            label.setSize(label.getPreferredSize());
            assertNull(label.getToolTipText(over));

            label.setSize(60, label.getHeight());
            assertEquals("Cargo copied 12 times, 3 items were not found", label.getToolTipText(over));

            label.setSize(1000, label.getHeight());
            label.setToolTipText("What the last copy did");
            assertEquals("What the last copy did", label.getToolTipText(over));
        });
    }
}
