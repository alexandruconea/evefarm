package com.evefarm.ui;

import com.formdev.flatlaf.FlatClientProperties;
import org.junit.jupiter.api.Test;

import javax.swing.JFormattedTextField;
import javax.swing.JSpinner;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import java.text.ParseException;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InputsTest {

    @Test
    void amountsHaveNoArrowsAndUseThousandsSeparators() {
        JSpinner spinner = new JSpinner(new SpinnerNumberModel(1_234_567.5, 0.0, 1e15, 1_000.0));

        Inputs.amount(spinner, "ISK");

        assertFalse(Arrays.stream(spinner.getComponents()).anyMatch(c -> c.getName() != null
                && c.getName().startsWith("Spinner.") && c.getName().endsWith("Button")));
        assertEquals("1,234,567.5", field(spinner).getText());
        assertEquals(1_000_000.0, typed(spinner, "1.000.000"));
        assertEquals(1_500_000_000.0, typed(spinner, "1.5b"));
    }

    @Test
    void aCountWithoutArrowsOnlyTakesWholeNumbers() {
        onEverySystem(tag -> {
            JSpinner spinner = new JSpinner(new SpinnerNumberModel(250L, 0, Long.MAX_VALUE, 1));

            Inputs.count(spinner);

            assertFalse(Arrays.stream(spinner.getComponents()).anyMatch(c -> c.getName() != null
                    && c.getName().startsWith("Spinner.") && c.getName().endsWith("Button")), tag);
            assertEquals("250", field(spinner).getText(), tag);
            assertEquals(10_000.0, typed(spinner, "10.000"), tag);
            assertEquals(2_500.0, typed(spinner, "2,500"), tag);
            assertNull(typed(spinner, "2.5"), tag);
        });
    }

    private static JFormattedTextField field(JSpinner spinner) {
        return ((JSpinner.DefaultEditor) spinner.getEditor()).getTextField();
    }

    private static Object typed(JSpinner spinner, String text) {
        field(spinner).setText(text);
        try {
            spinner.commitEdit();
            return spinner.getValue();
        } catch (ParseException e) {
            return null;
        }
    }

    private static void onEverySystem(Consumer<String> check) {
        Locale system = Locale.getDefault(Locale.Category.FORMAT);
        try {
            for (String tag : List.of("en-US", "ro-RO", "de-DE", "fr-FR")) {
                Locale.setDefault(Locale.Category.FORMAT, Locale.forLanguageTag(tag));
                check.accept(tag);
            }
        } finally {
            Locale.setDefault(Locale.Category.FORMAT, system);
        }
    }

    @Test
    void aPercentMayBeTypedWithAPointOrACommaOnEverySystem() {
        onEverySystem(system -> {
            JSpinner spinner = Inputs.decimal(new SpinnerNumberModel(4.5, 0.0, 100.0, 0.1));

            assertEquals("4.5", field(spinner).getText(), system);
            assertEquals(1.5, typed(spinner, "1.5"), system);
            assertEquals(2.375, typed(spinner, "2,375"), system);
            assertNull(typed(spinner, "101"), system);
            assertNull(typed(spinner, "abc"), system);
            assertEquals(2.375, spinner.getValue(), system + ": a wrong number changes nothing");
        });
    }

    @Test
    void aCountMayBeTypedWithAnyThousandsSeparatorOnEverySystem() {
        onEverySystem(system -> {
            JSpinner spinner = Inputs.whole(new SpinnerNumberModel(2_500, 1, 1_000_000, 1));

            assertEquals("2,500", field(spinner).getText(), system);
            assertEquals(10_000, typed(spinner, "10,000"), system);
            assertEquals(20_000, typed(spinner, "20.000"), system);
            assertEquals(30_000, typed(spinner, "30000"), system);
            assertNull(typed(spinner, "1.5"), system);
            assertEquals(30_000, spinner.getValue(), system + ": a wrong number changes nothing");
        });
    }

    private static boolean isMarked(JTextField field) {
        return FlatClientProperties.OUTLINE_ERROR.equals(field.getClientProperty(FlatClientProperties.OUTLINE));
    }

    @Test
    void aWrongValueIsMarkedWhileTypingAndClearedWhenFixed() {
        JTextField field = new JTextField();
        Inputs.check(field, text -> text.matches("\\d+"));

        field.setText("12a");
        assertTrue(isMarked(field));

        field.setText("12");
        assertFalse(isMarked(field));

        field.setText("");
        assertFalse(isMarked(field), "an empty field isn't wrong");
    }

    @Test
    void aRejectedValueStaysMarkedUntilItIsEdited() {
        JTextField field = new JTextField("secret");

        Inputs.reject(field, "Too short");
        assertTrue(isMarked(field));

        field.setText("a longer secret");
        assertFalse(isMarked(field));
    }
}
