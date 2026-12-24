package com.evefarm.ui;

import com.evefarm.ui.InlineCompletion.Use;
import com.evefarm.util.Completions;
import org.junit.jupiter.api.Test;

import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SuggestionPopupTest {

    private static final List<String> SYSTEMS = List.of("Tama", "Tamo", "Otamainen", "Perimeter");

    private final List<String> asked = new ArrayList<>();

    private JTextField field(Use use) throws Exception {
        JTextField field = new JTextField();
        SwingUtilities.invokeAndWait(() -> SuggestionPopup.install(field, use, typed -> {
            asked.add(typed);
            return Completions.matching(typed, SYSTEMS, 10);
        }, system -> system, system -> ""));
        return field;
    }

    @Test
    void theFirstSuggestionIsCompletedInTheField() throws Exception {
        JTextField field = field(Use.KNOWN_NAME);
        Keys.type(field, "per");

        Keys.press(field, KeyEvent.VK_TAB);

        assertEquals("Perimeter", field.getText());
    }

    @Test
    void aNameThatOnlyContainsTheTextIsNotWrittenForYou() throws Exception {
        JTextField field = field(Use.KNOWN_NAME);
        Keys.type(field, "ain");

        Keys.leave(field, false);

        assertEquals("ain", field.getText());
    }

    @Test
    void nothingIsSuggestedForATextTheAppWrites() throws Exception {
        JTextField field = field(Use.KNOWN_NAME);
        field.addActionListener(e -> field.setText("Tama"));
        Keys.type(field, "tama");
        assertEquals(List.of("t", "ta", "tam", "tama"), asked);

        Keys.press(field, KeyEvent.VK_ENTER);

        assertEquals("Tama", field.getText());
        assertEquals(4, asked.size());
    }
}
