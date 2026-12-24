package com.evefarm.ui;

import com.evefarm.ui.InlineCompletion.Use;
import com.evefarm.util.Completions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.swing.JButton;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InlineCompletionTest {

    private static final List<String> SYSTEMS = List.of("Jita", "Perimeter", "Amarr");
    private static final int WIDTH = 200;

    private static final class Field extends JTextField {

        private int timesLeft;

        @Override
        public void transferFocus() {
            timesLeft++;
        }
    }

    private final Field field = new Field();
    private final List<String> searched = new ArrayList<>();

    @BeforeEach
    void setUp() {
        field.setSize(WIDTH, 26);
    }

    private void completeFor(Use use) throws Exception {
        SwingUtilities.invokeAndWait(() -> InlineCompletion.install(field, use,
                typed -> Completions.ofName(typed, SYSTEMS)));
    }

    private int firstGrayPixel() throws Exception {
        int[] found = {-1};
        SwingUtilities.invokeAndWait(() -> {
            BufferedImage image = new BufferedImage(field.getWidth(), field.getHeight(), BufferedImage.TYPE_INT_RGB);
            Graphics2D g = image.createGraphics();
            field.setBackground(Color.WHITE);
            field.setForeground(Color.WHITE);
            field.setCaretColor(Color.WHITE);
            field.setBorder(null);
            field.paint(g);
            g.dispose();
            for (int x = field.getWidth() - 1; x >= 0; x--) {
                for (int y = 0; y < field.getHeight(); y++) {
                    if ((image.getRGB(x, y) & 0xFFFFFF) != 0xFFFFFF) {
                        found[0] = x;
                    }
                }
            }
        });
        return found[0];
    }

    private boolean offers() throws Exception {
        return firstGrayPixel() >= 0;
    }

    @Test
    void theRestOfTheNameIsShownInGrayAfterWhatYouType() throws Exception {
        completeFor(Use.SEARCH);
        assertFalse(offers());

        Keys.type(field, "peri");

        int[] end = new int[1];
        SwingUtilities.invokeAndWait(() -> end[0] = field.getFontMetrics(field.getFont()).stringWidth("peri"));
        assertTrue(firstGrayPixel() >= end[0] - 1, () -> "the gray text covers what is typed");
        assertEquals("peri", field.getText());

        Keys.type(field, "x");
        assertFalse(offers());
        Keys.press(field, KeyEvent.VK_BACK_SPACE);
        assertTrue(offers());
    }

    @Test
    void tabWritesTheRestAndStaysInASearch() throws Exception {
        completeFor(Use.SEARCH);
        Keys.type(field, "peri");

        Keys.press(field, KeyEvent.VK_TAB);

        assertEquals("perimeter", field.getText());
        assertEquals(0, field.timesLeft);
        assertFalse(offers());

        Keys.press(field, KeyEvent.VK_TAB);
        assertEquals(1, field.timesLeft);
    }

    @Test
    void tabWritesTheRestAndGoesOnFromAFieldThatKeepsAName() throws Exception {
        completeFor(Use.FREE_TEXT);
        Keys.type(field, "peri");

        Keys.press(field, KeyEvent.VK_TAB);

        assertEquals("Perimeter", field.getText());
        assertEquals(1, field.timesLeft);
    }

    @Test
    void theArrowAndEndWriteTheRestToo() throws Exception {
        completeFor(Use.SEARCH);
        for (int key : List.of(KeyEvent.VK_RIGHT, KeyEvent.VK_END)) {
            SwingUtilities.invokeAndWait(() -> field.setText(""));
            Keys.type(field, "am");
            Keys.press(field, key);
            assertEquals("amarr", field.getText());
        }
    }

    @Test
    void enterSearchesForTheWholeName() throws Exception {
        completeFor(Use.SEARCH);
        field.addActionListener(e -> searched.add(field.getText()));
        Keys.type(field, "ji");

        Keys.press(field, KeyEvent.VK_ENTER);

        assertEquals(List.of("jita"), searched);
        assertFalse(offers());
    }

    @Test
    void whatYouTypedStaysWhenYouRefuseTheRest() throws Exception {
        completeFor(Use.KNOWN_NAME);
        Keys.type(field, "peri");

        Keys.press(field, KeyEvent.VK_ESCAPE);
        assertFalse(offers());
        Keys.leave(field, false);

        assertEquals("peri", field.getText());
    }

    @Test
    void nothingIsOfferedWhileTheCursorIsInsideTheText() throws Exception {
        completeFor(Use.SEARCH);
        Keys.type(field, "peri");
        assertTrue(offers());
        Keys.press(field, KeyEvent.VK_LEFT);
        assertFalse(offers());

        Keys.press(field, KeyEvent.VK_TAB);
        assertEquals("peri", field.getText());
        assertEquals(1, field.timesLeft);

        Keys.press(field, KeyEvent.VK_RIGHT);
        assertEquals("peri", field.getText());
        assertTrue(offers());
    }

    @Test
    void leavingAFieldForAKnownNameWritesTheWholeName() throws Exception {
        completeFor(Use.KNOWN_NAME);
        Keys.type(field, "peri");

        Keys.leave(field, true);
        assertEquals("peri", field.getText());
        Keys.leave(field, false);
        assertEquals("Perimeter", field.getText());

        SwingUtilities.invokeAndWait(() -> field.setText(""));
        Keys.type(field, "JITA");
        Keys.leave(field, false);
        assertEquals("Jita", field.getText());
    }

    @Test
    void leavingAnyOtherFieldKeepsWhatYouTyped() throws Exception {
        for (Use use : List.of(Use.SEARCH, Use.FREE_TEXT)) {
            Field other = new Field();
            other.setSize(WIDTH, 26);
            SwingUtilities.invokeAndWait(() -> InlineCompletion.install(other, use,
                    typed -> Completions.ofName(typed, SYSTEMS)));
            Keys.type(other, "peri");

            Keys.leave(other, false);
            assertEquals("peri", other.getText());

            Keys.press(other, KeyEvent.VK_END);
            assertEquals("peri", other.getText());
        }
    }

    @Test
    void aTextTheAppWritesIsNotCompleted() throws Exception {
        completeFor(Use.SEARCH);
        Keys.type(field, "j");

        SwingUtilities.invokeAndWait(() -> field.setText("peri"));
        SwingUtilities.invokeAndWait(() -> {
        });

        assertFalse(offers());
        Keys.press(field, KeyEvent.VK_TAB);
        assertEquals("peri", field.getText());
    }

    @Test
    void theGrayTextStopsBeforeTheButtonInsideTheField() throws Exception {
        completeFor(Use.SEARCH);
        Keys.type(field, "peri");
        int wide = lastGrayPixel();

        SwingUtilities.invokeAndWait(() -> {
            JButton clear = new JButton();
            clear.setContentAreaFilled(false);
            clear.setBorder(null);
            clear.setBounds(wide - 8, 0, 20, 26);
            field.add(clear);
            field.setSize((wide - 8) * 2 - 10, 26);
        });

        assertTrue(offers());
        assertTrue(lastGrayPixel() < wide - 8);
    }

    private int lastGrayPixel() throws Exception {
        int[] found = {-1};
        SwingUtilities.invokeAndWait(() -> {
            BufferedImage image = new BufferedImage(field.getWidth(), field.getHeight(), BufferedImage.TYPE_INT_RGB);
            Graphics2D g = image.createGraphics();
            field.setBackground(Color.WHITE);
            field.setForeground(Color.WHITE);
            field.setCaretColor(Color.WHITE);
            field.setBorder(null);
            field.paint(g);
            g.dispose();
            for (int x = 0; x < field.getWidth(); x++) {
                for (int y = 0; y < field.getHeight(); y++) {
                    if ((image.getRGB(x, y) & 0xFFFFFF) != 0xFFFFFF) {
                        found[0] = x;
                    }
                }
            }
        });
        return found[0];
    }

    @Test
    void aNameThereIsNoRoomForIsNotWrittenUnseen() throws Exception {
        completeFor(Use.SEARCH);
        SwingUtilities.invokeAndWait(() -> field.setSize(
                field.getFontMetrics(field.getFont()).stringWidth("peri") + field.getInsets().left
                        + field.getInsets().right + 4, 26));
        Keys.type(field, "peri");
        assertFalse(offers());

        Keys.press(field, KeyEvent.VK_TAB);

        assertEquals("peri", field.getText());
    }
}
