package com.evefarm.ui;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import java.awt.Dimension;
import java.awt.GraphicsEnvironment;
import java.awt.event.ActionEvent;
import java.awt.event.WindowEvent;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

class DialogsTest {

    private final List<String> pressed = new ArrayList<>();

    @BeforeEach
    void setUp() {
        assumeFalse(GraphicsEnvironment.isHeadless());
    }

    private JButton button(String text) {
        JButton button = new JButton(text);
        button.addActionListener(e -> pressed.add(text));
        return button;
    }

    private static void escape(JDialog dialog) {
        dialog.getRootPane().getActionForKeyStroke(KeyStroke.getKeyStroke("ESCAPE"))
                .actionPerformed(new ActionEvent(dialog, ActionEvent.ACTION_PERFORMED, ""));
    }

    @Test
    void enterPressesTheMainButtonAndEscapeTheLastOne() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JDialog dialog = new JDialog();
            JButton save = button("Save");
            Dialogs.fill(dialog, new JLabel("Name"), Dialogs.confirming(dialog, save, button("Reset"),
                    button("Cancel")));

            assertSame(save, dialog.getRootPane().getDefaultButton());
            escape(dialog);
            assertEquals(List.of("Cancel"), pressed);
            dialog.dispose();
        });
    }

    @Test
    void escapeClosesAWindowThatOnlyShowsSomethingAndEnterDoesNothing() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JDialog dialog = new JDialog();
            Dialogs.fill(dialog, new JLabel("Contents"), Dialogs.closing(dialog, Dialogs.close(dialog)));
            dialog.pack();
            assertTrue(dialog.isDisplayable());
            assertNull(dialog.getRootPane().getDefaultButton());

            escape(dialog);
            assertFalse(dialog.isDisplayable());
        });
    }

    @Test
    void theCrossOfAWindowClosesItForGood() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JDialog dialog = new JDialog();
            Dialogs.fill(dialog, new JLabel("Contents"), Dialogs.closing(dialog, Dialogs.close(dialog)));
            dialog.pack();

            dialog.dispatchEvent(new WindowEvent(dialog, WindowEvent.WINDOW_CLOSING));
            assertFalse(dialog.isDisplayable());
        });
    }

    @Test
    void theButtonsAreInTheLowerRightCornerAndTheNoteBesideThem() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JDialog dialog = new JDialog();
            JLabel note = new JLabel("12 snapshots");
            JButton close = button("Close");
            JPanel buttons = Dialogs.closing(dialog, close);
            Dialogs.fill(dialog, new JLabel("Snapshots"), note, buttons);
            dialog.getContentPane().setPreferredSize(new Dimension(500, 300));
            dialog.pack();

            int right = SwingUtilities.convertPoint(close, close.getWidth(), close.getHeight(),
                    dialog.getContentPane()).x;
            assertEquals(dialog.getContentPane().getWidth() - Dialogs.MARGIN, right);
            assertEquals(Dialogs.MARGIN, SwingUtilities.convertPoint(note, 0, 0, dialog.getContentPane()).x);
            dialog.dispose();
        });
    }
}
