package com.evefarm.desktop;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledIfEnvironmentVariable;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import javax.swing.JPanel;
import javax.swing.KeyStroke;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.util.List;
import java.util.Set;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GlobalKeysTest {

    private static KeyStroke keys(String keys) {
        return KeyStroke.getKeyStroke(keys);
    }

    @ParameterizedTest
    @CsvSource({"alt pressed M, Alt+M", "ctrl alt shift pressed F9, Ctrl+Alt+Shift+F9", "pressed F1, F1",
            "ctrl pressed 7, Ctrl+7", "ctrl pressed NUMPAD7, Ctrl+Num 7", "alt pressed PAGE_UP, Alt+Page Up",
            "ctrl pressed BUTTON1, ''"})
    void keysAreWrittenAsOnTheKeyboard(String keys, String text) {
        assertEquals(text, GlobalKeys.text(keys(keys)));
    }

    @Test
    void noKeysAreWrittenAsNothing() {
        assertEquals("", GlobalKeys.text(null));
        assertFalse(GlobalKeys.isKey(null));
        assertEquals("Ctrl+Shift+", GlobalKeys.modifiersText(
                InputEvent.CTRL_DOWN_MASK | InputEvent.SHIFT_DOWN_MASK));
    }

    @ParameterizedTest
    @ValueSource(strings = {"alt pressed M", "ctrl pressed 1", "ctrl shift pressed HOME", "pressed F9", "pressed F13",
            "shift pressed F2", "pressed PAUSE"})
    void keysThatTypeNothingCanBeUsed(String keys) {
        assertTrue(GlobalKeys.canUse(keys(keys)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"pressed M", "shift pressed M", "pressed SPACE", "pressed 1", "alt pressed ALT",
            "ctrl pressed CONTROL"})
    void keysNeededForTypingCanNot(String keys) {
        assertFalse(GlobalKeys.canUse(keys(keys)));
    }

    @Test
    void onlyTheKeyAndItsModifiersAreTakenFromWhatYouPress() {
        KeyEvent pressed = new KeyEvent(new JPanel(), KeyEvent.KEY_PRESSED, 0, InputEvent.ALT_DOWN_MASK
                | InputEvent.META_DOWN_MASK | InputEvent.BUTTON1_DOWN_MASK, KeyEvent.VK_M, 'm');

        assertEquals(keys("alt pressed M"), GlobalKeys.of(pressed));
    }

    @Test
    void theSystemsGetTheirOwnCodes() {
        assertEquals(new KeyCodes.Codes("M", 'm', 'M'), KeyCodes.of(KeyEvent.VK_M));
        assertEquals(new KeyCodes.Codes("F9", 0xFFC6, 0x78), KeyCodes.of(KeyEvent.VK_F9));
        assertEquals(new KeyCodes.Codes("F13", 0xFFCA, 0x7C), KeyCodes.of(KeyEvent.VK_F13));
        assertNull(KeyCodes.of(KeyEvent.VK_ALT));

        assertEquals(8, X11Keys.modifiers(keys("alt pressed M")));
        assertEquals(1 | 4, X11Keys.modifiers(keys("ctrl shift pressed M")));
        assertEquals(0x4000 | 1, WindowsKeys.modifiers(keys("alt pressed M")));
        assertEquals(0x4000 | 2 | 4, WindowsKeys.modifiers(keys("ctrl shift pressed M")));
    }

    @Test
    void aKeyIsFoundWhereverTheKeyboardHasIt() {
        int[] symbols = {'q', 'Q', 'm', 'M', 'w', 'W', 'z', 'm'};

        assertEquals(Set.of(9, 11), X11Keys.buttons(symbols, 2, 'm'));
        assertEquals(Set.of(), X11Keys.buttons(symbols, 2, 'x'));
    }

    @Test
    void clicksPassOnlyThroughAWindowThatIsTold() {
        long usual = 0x100L;

        assertEquals(usual | 0x80000 | 0x08000000 | 0x20, ClickThrough.style(usual, true));
        assertEquals(usual | 0x80000 | 0x08000000, ClickThrough.style(ClickThrough.style(usual, true), false));
    }

    @Test
    @EnabledOnOs(OS.LINUX)
    @DisabledIfEnvironmentVariable(named = "DISPLAY", matches = ".+")
    void withoutAScreenEveryKeyIsRefusedAndNoWindowIsInFront() throws Exception {
        BlockingQueue<KeyStroke> refused = new LinkedBlockingQueue<>();

        try (GlobalKeys keys = GlobalKeys.listen(List.of(keys("alt pressed M"), keys("pressed F9")), key -> {
        }, refused::add)) {
            assertEquals(keys("alt pressed M"), refused.poll(10, TimeUnit.SECONDS));
            assertEquals(keys("pressed F9"), refused.poll(10, TimeUnit.SECONDS));
        }
        FrontWindow front = new FrontWindow();
        assertEquals("", front.title());
        assertEquals("", front.title());
    }
}
