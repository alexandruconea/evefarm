package com.evefarm.ui;

import com.formdev.flatlaf.FlatClientProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import java.awt.event.FocusEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShortcutFieldTest {

    private static final KeyStroke ALT_M = KeyStroke.getKeyStroke("alt pressed M");

    private final List<String> chosen = new ArrayList<>();
    private final List<Boolean> listening = new ArrayList<>();
    private ShortcutField field;

    @BeforeEach
    void setUp() throws Exception {
        onScreen(() -> {
            field = new ShortcutField(keys -> chosen.add(String.valueOf(keys)), listening::add);
            field.show(ALT_M);
        });
    }

    private static void onScreen(Runnable action) throws Exception {
        SwingUtilities.invokeAndWait(action);
    }

    private KeyEvent key(int kind, int modifiers, int code) {
        KeyEvent event = new KeyEvent(field, kind, 0, modifiers, code, KeyEvent.CHAR_UNDEFINED);
        for (var listener : field.getKeyListeners()) {
            if (kind == KeyEvent.KEY_PRESSED) {
                listener.keyPressed(event);
            } else {
                listener.keyReleased(event);
            }
        }
        return event;
    }

    private void focus(int kind) {
        for (var listener : field.getFocusListeners()) {
            FocusEvent event = new FocusEvent(field, kind);
            if (kind == FocusEvent.FOCUS_GAINED) {
                listener.focusGained(event);
            } else {
                listener.focusLost(event);
            }
        }
    }

    private Object outline() {
        return field.getClientProperty(FlatClientProperties.OUTLINE);
    }

    @Test
    void theKeysYouPressAreChosen() throws Exception {
        onScreen(() -> {
            key(KeyEvent.KEY_PRESSED, InputEvent.CTRL_DOWN_MASK, KeyEvent.VK_CONTROL);
            assertEquals("Ctrl+", field.getText());
            assertTrue(key(KeyEvent.KEY_PRESSED, InputEvent.CTRL_DOWN_MASK, KeyEvent.VK_K).isConsumed());
            assertEquals("Ctrl+K", field.getText());
            key(KeyEvent.KEY_RELEASED, 0, KeyEvent.VK_K);
            assertEquals("Ctrl+K", field.getText());
        });

        assertEquals(List.of("ctrl pressed K"), chosen);
    }

    @Test
    void whoChangesTheirMindKeepsTheKeysTheyHad() throws Exception {
        onScreen(() -> {
            key(KeyEvent.KEY_PRESSED, InputEvent.SHIFT_DOWN_MASK, KeyEvent.VK_SHIFT);
            assertEquals("Shift+", field.getText());
            key(KeyEvent.KEY_RELEASED, 0, KeyEvent.VK_SHIFT);
            assertEquals("Alt+M", field.getText());
        });

        assertEquals(List.of(), chosen);
    }

    @Test
    void aLetterAloneIsRefusedAndTheReasonStaysWhenTheKeyIsLetGo() throws Exception {
        onScreen(() -> {
            key(KeyEvent.KEY_PRESSED, 0, KeyEvent.VK_K);
            key(KeyEvent.KEY_RELEASED, 0, KeyEvent.VK_K);
            assertEquals(FlatClientProperties.OUTLINE_ERROR, outline());
            assertEquals("Alt+M", field.getText());

            key(KeyEvent.KEY_PRESSED, 0, KeyEvent.VK_F9);
            assertNull(outline());
        });

        assertEquals(List.of("pressed F9"), chosen);
    }

    @Test
    void backspaceLeavesItWithoutKeys() throws Exception {
        onScreen(() -> {
            key(KeyEvent.KEY_PRESSED, 0, KeyEvent.VK_BACK_SPACE);
            assertEquals("", field.getText());
            field.show(ALT_M);
            key(KeyEvent.KEY_PRESSED, 0, KeyEvent.VK_DELETE);
        });

        assertEquals(List.of("null", "null"), chosen);
    }

    @Test
    void itTellsWhileItWaitsForKeys() throws Exception {
        onScreen(() -> {
            focus(FocusEvent.FOCUS_GAINED);
            assertEquals("Press the keys", field.getClientProperty(FlatClientProperties.PLACEHOLDER_TEXT));
            key(KeyEvent.KEY_PRESSED, InputEvent.ALT_DOWN_MASK, KeyEvent.VK_ALT);
            focus(FocusEvent.FOCUS_LOST);
            assertEquals("Not set", field.getClientProperty(FlatClientProperties.PLACEHOLDER_TEXT));
            assertEquals("Alt+M", field.getText());
        });

        assertEquals(List.of(true, false), listening);
    }
}
