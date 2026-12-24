package com.evefarm.ui;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JRootPane;
import javax.swing.JScrollPane;
import javax.swing.JSlider;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JToggleButton;
import javax.swing.JViewport;
import javax.swing.UIManager;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Insets;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(NewEdenLook.class)
class NewEdenLafTest {

    private static double brightness(Color color) {
        double sum = 0;
        double[] weights = {0.2126, 0.7152, 0.0722};
        float[] parts = color.getRGBColorComponents(null);
        for (int i = 0; i < parts.length; i++) {
            sum += weights[i] * (parts[i] <= 0.04045 ? parts[i] / 12.92 : Math.pow((parts[i] + 0.055) / 1.055, 2.4));
        }
        return sum;
    }

    private static double contrast(String text, String ground) {
        double one = brightness(UIManager.getColor(text));
        double other = brightness(UIManager.getColor(ground));
        return (Math.max(one, other) + 0.05) / (Math.min(one, other) + 0.05);
    }

    @Test
    void theThemeHasALetterOfItsOwnWithDigitsOfOneWidth() {
        Font font = new JLabel().getFont();
        assertEquals(NewEdenLaf.FONT, font.getFamily());

        for (int style : new int[]{Font.PLAIN, Font.BOLD}) {
            JLabel label = new JLabel();
            FontMetrics metrics = label.getFontMetrics(font.deriveFont(style));
            assertEquals(1, "0123456789".chars().map(metrics::charWidth).distinct().count(),
                    "columns of amounts line up only when every digit is as wide as the others");
        }
        assertEquals(NewEdenLaf.FONT + " Bold", font.deriveFont(Font.BOLD).getFontName(),
                "bold has a letter of its own");
    }

    @Test
    void everyPartOfAWindowHasItsLookFromTheTheme() {
        Map<JComponent, Class<?>> looks = Map.ofEntries(
                Map.entry(new JButton(), NewEdenButtonUI.class),
                Map.entry(new JComboBox<>(), NewEdenComboBoxUI.class),
                Map.entry(new JList<>(), NewEdenListUI.class),
                Map.entry(new JMenu(), NewEdenMenuUI.class),
                Map.entry(new JMenuBar(), NewEdenMenuBarUI.class),
                Map.entry(new JPanel(), NewEdenPanelUI.class),
                Map.entry(new JRootPane(), NewEdenRootPaneUI.class),
                Map.entry(new JSlider(), NewEdenSliderUI.class),
                Map.entry(new JSplitPane(), NewEdenSplitPaneUI.class),
                Map.entry(new JTabbedPane(), NewEdenTabbedPaneUI.class),
                Map.entry(new JTable(), NewEdenTableUI.class),
                Map.entry(new JToggleButton(), NewEdenButtonUI.class),
                Map.entry(new JViewport(), NewEdenViewportUI.class));
        looks.forEach((component, look) -> assertInstanceOf(look, component.getUI()));
        assertInstanceOf(NewEdenButtonBorder.class, new JButton().getBorder());
        assertInstanceOf(NewEdenComboBorder.class, new JComboBox<>().getBorder());
        assertInstanceOf(NewEdenMenuBorder.class, new JPopupMenu().getBorder());
        assertInstanceOf(NewEdenScrollPaneBorder.class, new JScrollPane().getBorder());
        assertInstanceOf(NewEdenScrollPaneBorder.class, UIManager.getBorder("Table.scrollPaneBorder"));
        assertInstanceOf(NewEdenCardBorder.class, new CardPanel(new JPanel().getLayout()).getBorder());
    }

    @Test
    void theGroundShowsThroughEverythingThatOnlyHoldsOtherParts() {
        assertFalse(new JPanel().isOpaque());
        assertFalse(new JScrollPane().isOpaque());
        assertFalse(new JSplitPane().isOpaque());
        assertFalse(new JTabbedPane().isOpaque());

        JPanel ownGround = new JPanel();
        ownGround.setOpaque(true);
        ownGround.updateUI();
        assertTrue(ownGround.isOpaque(), "a panel that wants its own color keeps it");
    }

    @Test
    void nothingTheAppShowsHasRoundCorners() {
        Set<String> neverShown = Set.of("TabbedPane.cardTabArc", "TabbedPane.closeArc",
                "ToolBar.hoverButtonGroupArc");
        Set<String> corners = UIManager.getLookAndFeelDefaults().keySet().stream().map(Object::toString)
                .filter(key -> key.endsWith(".arc") || key.endsWith("Arc") || key.endsWith("CornerRadius"))
                .collect(Collectors.toCollection(TreeSet::new));
        corners.removeAll(neverShown);
        corners.removeIf(key -> UIManager.getInt(key) == 0);

        assertEquals(Set.of(), corners);
    }

    @Test
    void everythingOnTheBarStaysAboveItsLine() {
        for (String key : List.of("MenuBar.itemMargins", "TabbedPane.tabInsets", "TitlePane.iconMargins",
                "TitlePane.titleMargins", "TitlePane.buttonsMargins")) {
            Insets margins = UIManager.getInsets(key);
            assertEquals(BarLine.ROOM, margins.bottom - margins.top, key);
        }
        assertEquals(new Insets(0, 0, 0, 0), new JMenuBar().getInsets());
        assertEquals(-BarLine.BELOW, UIManager.getInt("Menu.menuPopupOffsetY"), "a menu opens on the line");
    }

    @Test
    void theMapIsDarkerThanTheWindow() {
        Color map = StarMapColors.ofTheme().background();

        assertEquals(UIManager.getColor("Map.background"), map);
        assertTrue(brightness(map) < brightness(UIManager.getColor("Panel.background")));
    }

    @Test
    void everyTextStandsOutFromItsGround() {
        Map<String, String> texts = Map.ofEntries(
                Map.entry("Label.foreground", "Panel.background"),
                Map.entry("Label.disabledForeground", "Panel.background"),
                Map.entry("Table.foreground", "Table.background"),
                Map.entry("Table.selectionForeground", "Table.selectionBackground"),
                Map.entry("Table.selectionInactiveForeground", "Table.selectionInactiveBackground"),
                Map.entry("TableHeader.foreground", "TableHeader.background"),
                Map.entry("Button.foreground", "Button.background"),
                Map.entry("Button.default.foreground", "Button.default.background"),
                Map.entry("Button.pressedForeground", "Button.pressedBackground"),
                Map.entry("TextField.foreground", "TextField.background"),
                Map.entry("ComboBox.foreground", "ComboBox.background"),
                Map.entry("ComboBox.selectionForeground", "ComboBox.selectionBackground"),
                Map.entry("List.selectionForeground", "List.selectionBackground"),
                Map.entry("Menu.foreground", "MenuBar.background"),
                Map.entry("MenuItem.foreground", "PopupMenu.background"),
                Map.entry("MenuItem.selectionForeground", "MenuItem.selectionBackground"),
                Map.entry("TabbedPane.foreground", "Panel.background"),
                Map.entry("ToolTip.foreground", "ToolTip.background"),
                Map.entry("Hyperlink.linkColor", "Panel.background"),
                Map.entry("Actions.Red", "Panel.background"),
                Map.entry("Actions.Green", "Panel.background"),
                Map.entry("Actions.Yellow", "Panel.background"));
        List<String> hardToRead = texts.entrySet().stream()
                .filter(text -> contrast(text.getKey(), text.getValue()) < 4.5)
                .map(text -> text.getKey() + " on " + text.getValue()).sorted().collect(Collectors.toList());
        assertEquals(List.of(), hardToRead);
    }
}
