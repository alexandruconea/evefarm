package com.evefarm.ui;

import com.formdev.flatlaf.FlatClientProperties;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.plot.XYPlot;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLayeredPane;
import javax.swing.JList;
import javax.swing.JMenuBar;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JRootPane;
import javax.swing.JSlider;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JToggleButton;
import javax.swing.JViewport;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.plaf.basic.BasicRootPaneUI;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.KeyboardFocusManager;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.function.Predicate;
import java.util.stream.IntStream;

import static com.evefarm.ui.NewEdenLook.BEHIND;
import static com.evefarm.ui.NewEdenLook.greenIn;
import static com.evefarm.ui.NewEdenLook.isPainted;
import static com.evefarm.ui.NewEdenLook.light;
import static com.evefarm.ui.NewEdenLook.picture;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

@ExtendWith(NewEdenLook.class)
class NewEdenPartsTest {

    private static final int ACCENT = 0xFF58A7BF;

    private static long colors(BufferedImage picture, Rectangle area) {
        return IntStream.of(picture.getRGB(area.x, area.y, area.width, area.height, null, 0, area.width))
                .distinct().count();
    }

    private static BufferedImage pictureInUse(JComponent component, int width, int height) {
        assumeTrue(KeyboardFocusManager.getCurrentKeyboardFocusManager().getActiveWindow() == null);
        component.putClientProperty(FlatClientProperties.COMPONENT_FOCUS_OWNER, (Predicate<JComponent>) any -> true);
        return picture(component, width, height);
    }

    @Test
    void aButtonHasOneCornerCutOffAndLightsUpUnderTheMouse() {
        JButton button = new JButton();
        BufferedImage resting = picture(button, 120, 30);
        button.getModel().setRollover(true);
        BufferedImage pointed = picture(button, 120, 30);

        assertFalse(isPainted(resting, 118, 28));
        assertTrue(isPainted(resting, 1, 28));
        assertTrue(isPainted(resting, 118, 1));
        assertEquals(UIManager.getColor("Button.background").getRGB(), resting.getRGB(60, 15));
        assertTrue(light(pointed, 60, 15) > light(resting, 60, 15));
        assertTrue(light(pointed, 60, 2) > light(pointed, 60, 15), "brightest along the edge");
        button.getModel().setRollover(false);
        assertEquals(resting.getRGB(60, 15), picture(button, 120, 30).getRGB(60, 15));
    }

    @Test
    void aButtonOfAPageKeepsItsColorUnderTheMouse() {
        JButton button = new JButton("Delete");
        button.setForeground(Color.RED);
        button.getModel().setRollover(true);

        assertEquals(Color.RED, button.getForeground());
    }

    @Test
    void aButtonThatCannotBePressedStaysDark() {
        JButton button = new JButton();
        button.getModel().setRollover(true);
        button.setEnabled(false);

        assertEquals(UIManager.getColor("Button.disabledBackground").getRGB(),
                picture(button, 120, 30).getRGB(60, 15), "also when it is turned off under the mouse");
    }

    @Test
    void aButtonWithoutAFrameIsNotFilled() {
        JButton button = new JButton();
        button.setContentAreaFilled(false);
        button.setBorderPainted(false);
        button.getModel().setRollover(true);

        assertFalse(isPainted(picture(button, 120, 30), 60, 15));
    }

    @Test
    void aButtonOfAToolbarIsLitFromBelowUnderTheMouseAndMoreWhilePressed() {
        for (AbstractButton button : new AbstractButton[]{new JButton(), new JToggleButton()}) {
            button.putClientProperty(FlatClientProperties.BUTTON_TYPE,
                    FlatClientProperties.BUTTON_TYPE_TOOLBAR_BUTTON);
            Rectangle whole = new Rectangle(0, 0, 120, 30);
            BufferedImage resting = picture(button, 120, 30);
            button.getModel().setRollover(true);
            BufferedImage pointed = picture(button, 120, 30);
            button.getModel().setArmed(true);
            button.getModel().setPressed(true);
            BufferedImage pressed = picture(button, 120, 30);

            assertEquals(0, greenIn(resting, whole), "nothing is drawn around a button that is left alone");
            assertTrue(isPainted(pointed, 60, 28));
            assertFalse(isPainted(pointed, 3, 3), "and no box under the mouse");
            assertTrue(greenIn(pressed, whole) > 1.3 * greenIn(pointed, whole));
        }
    }

    @Test
    void aButtonOfAToolbarStaysLitWhileItIsTurnedOn() {
        JToggleButton filters = new JToggleButton();
        filters.putClientProperty(FlatClientProperties.BUTTON_TYPE, FlatClientProperties.BUTTON_TYPE_TOOLBAR_BUTTON);
        filters.setSelected(true);
        assertTrue(isPainted(picture(filters, 120, 30), 60, 28));
        filters.setSelected(false);
        assertFalse(isPainted(picture(filters, 120, 30), 60, 28));
    }

    @Test
    void theSmallButtonInsideAFieldIsNotLit() {
        JButton clear = new JButton();
        clear.putClientProperty(FlatClientProperties.BUTTON_TYPE, FlatClientProperties.BUTTON_TYPE_TOOLBAR_BUTTON);
        clear.putClientProperty(FlatClientProperties.STYLE, "toolbar.hoverBackground: null");
        clear.getModel().setRollover(true);

        assertFalse(isPainted(picture(clear, 20, 20), 10, 18));
    }

    @Test
    void aButtonOrDropDownInUseHasALightAroundItsFrame() {
        for (JComponent component : new JComponent[]{new JButton(), new JComboBox<>()}) {
            BufferedImage resting = picture(component, 120, 30);
            BufferedImage inUse = pictureInUse(component, 120, 30);

            assertTrue(light(inUse, 60, 1) > light(resting, 60, 1));
            assertTrue(light(inUse, 111, 25) > light(resting, 111, 25), "also along the cut corner");
            assertEquals(resting.getRGB(60, 15), inUse.getRGB(60, 15));
        }
    }

    @Test
    void aDropDownIsABlackFieldWithOneCornerCutOff() {
        BufferedImage dropDown = picture(new JComboBox<>(), 150, 30);

        assertFalse(isPainted(dropDown, 148, 28));
        assertTrue(isPainted(dropDown, 1, 28));
        assertEquals(UIManager.getColor("ComboBox.background").getRGB(), dropDown.getRGB(30, 15));
    }

    @Test
    void aMenuHasOneCornerCutOffAndTheGroundOfTheWindowBeyondIt() {
        BufferedImage menu = new BufferedImage(100, 80, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = menu.createGraphics();
        g.setColor(BEHIND);
        g.fillRect(0, 0, 100, 80);
        NewEdenMenuBorder border = new NewEdenMenuBorder();
        border.paintBorder(new JPopupMenu(), g, 0, 0, 100, 80);
        g.dispose();

        assertEquals(UIManager.getColor("Panel.background").getRGB(), menu.getRGB(99, 79));
        assertEquals(UIManager.getColor("PopupMenu.borderColor").getRGB(), menu.getRGB(50, 0));
        assertFalse(isPainted(menu, 50, 40));
        Insets insets = border.getBorderInsets(new JPopupMenu());
        assertTrue(insets.bottom >= 8, "the last entry stays clear of the cut corner");
    }

    @Test
    void theChosenRowsOfATableAreMarkedAtTheirLeftEdge() {
        JTable table = new JTable(10, 2);
        table.setRowHeight(20);
        table.setShowGrid(false);
        table.setRowSelectionInterval(2, 3);
        BufferedImage picture = picture(table, 200, 260);

        assertNotEquals(ACCENT, picture.getRGB(0, 30));
        assertEquals(ACCENT, picture.getRGB(0, 50));
        assertEquals(ACCENT, picture.getRGB(1, 70));
        assertNotEquals(ACCENT, picture.getRGB(2, 70));
        assertNotEquals(ACCENT, picture.getRGB(0, 90));
        assertTrue(colors(picture, new Rectangle(0, 205, 200, 50)) > 3, "below the rows is the ground of the window");
        assertTrue(colors(picture, new Rectangle(10, 105, 80, 10)) > 1, "and it goes on under the rows");
    }

    @Test
    void onlyThePartOfATableThatIsDrawnAgainGetsItsMarks() {
        JTable table = new JTable(10, 2);
        table.setRowHeight(20);
        table.selectAll();
        table.setSize(200, 260);
        BufferedImage picture = new BufferedImage(200, 260, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = picture.createGraphics();
        g.setClip(0, 45, 200, 30);
        table.paint(g);
        g.dispose();

        assertEquals(ACCENT, picture.getRGB(0, 60));
        assertEquals(Color.BLACK.getRGB(), picture.getRGB(0, 30));
        assertEquals(Color.BLACK.getRGB(), picture.getRGB(0, 90));
    }

    @Test
    void aTableOrListWithAColorOfItsOwnKeepsIt() {
        JTable table = new JTable(1, 2);
        JList<String> list = new JList<>();
        for (JComponent component : new JComponent[]{table, list}) {
            assertTrue(colors(picture(component, 200, 100), new Rectangle(0, 50, 200, 50)) > 3);
            component.setBackground(Color.BLUE);
            assertEquals(1, colors(picture(component, 200, 100), new Rectangle(0, 50, 200, 50)));
        }
    }

    @Test
    void theGroundShowsBehindAPartThatHasNoneOfItsOwn() {
        JViewport viewport = new JViewport();
        viewport.setView(new JPanel());
        assertTrue(colors(picture(viewport, 100, 100), new Rectangle(0, 0, 100, 100)) > 3);

        JPanel view = new JPanel();
        view.setOpaque(true);
        view.setBackground(Color.BLUE);
        viewport.setView(view);
        assertEquals(1, colors(picture(viewport, 100, 100), new Rectangle(0, 0, 100, 100)));
    }

    @Test
    void theContentOfAWindowPaintsItsGroundAndAPanelInsideDoesNot() {
        JRootPane window = new JRootPane();
        JPanel inside = new JPanel();
        window.getContentPane().add(inside);
        JPanel above = new JPanel();
        window.getLayeredPane().add(above);
        JPanel inLayersWithoutAWindow = new JPanel();
        new JLayeredPane().add(inLayersWithoutAWindow);

        assertTrue(isPainted(picture((JComponent) window.getContentPane(), 60, 60), 30, 30));
        for (JPanel panel : new JPanel[]{inside, above, inLayersWithoutAWindow}) {
            assertFalse(isPainted(picture(panel, 60, 60), 30, 30));
        }
    }

    @Test
    void theMenuBarStandsOnTheGroundOfTheWindow() {
        JRootPane window = new JRootPane();
        JMenuBar menuBar = new JMenuBar();
        window.setJMenuBar(menuBar);

        assertTrue(colors(picture(menuBar, 200, 30), new Rectangle(0, 0, 200, 20)) > 3);
    }

    @Test
    void theHandleOfASliderIsBrightAndTheWayToItIsFilled() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JSlider slider = new JSlider(0, 100, 50);
            slider.setSize(200, 24);
            slider.updateUI();
            BufferedImage picture = picture(slider, 200, 24);

            assertEquals(ACCENT, picture.getRGB(100, 10));
            assertEquals(UIManager.getColor("Slider.trackValueColor").getRGB(), picture.getRGB(50, 10));
            assertEquals(UIManager.getColor("TextField.background").getRGB(), picture.getRGB(150, 10));
            assertFalse(isPainted(picture, 50, 3));
        });
    }

    private static JTabbedPane twoTabs() {
        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Ranking", new JPanel());
        tabs.addTab("Route", new JPanel());
        return tabs;
    }

    private static Color name(JTabbedPane tabs, int tab) {
        return ((NewEdenTabbedPaneUI) tabs.getUI()).getTabForeground(JTabbedPane.TOP, tab,
                tab == tabs.getSelectedIndex());
    }

    @Test
    void theChosenTabGlowsOnTheFineLineThatAllTheTabsStandOn() {
        JTabbedPane tabs = twoTabs();
        BufferedImage picture = picture(tabs, 300, 100);
        Rectangle first = tabs.getBoundsAt(0);
        Rectangle second = tabs.getBoundsAt(1);
        int line = first.y + first.height - BarLine.ROOM;
        int middle = (int) first.getCenterX();

        for (int x : new int[]{first.x, second.x, (int) second.getCenterX(), 299}) {
            assertEquals(UIManager.getColor("MenuBar.borderColor").getRGB(), picture.getRGB(x, line));
        }
        assertTrue(light(picture, middle, line) > light(picture, middle, line - 4));
        assertTrue(isPainted(picture, middle, line - 4) && isPainted(picture, middle, line + 4), "with a halo");
        assertFalse(isPainted(picture, first.x + 1, line - 1), "only as wide as the name");
        assertFalse(isPainted(picture, second.x + 1, 1), "the names stand on the ground of the window");
        assertFalse(isPainted(picture, 150, 60), "and so does the page below");
        assertEquals(first.y + first.height, tabs.getComponentAt(0).getY());
        assertEquals(UIManager.getColor("TabbedPane.selectedForeground"), name(tabs, 0));
        assertEquals(UIManager.getColor("TabbedPane.foreground"), name(tabs, 1));
    }

    @Test
    void lightRisesBehindTheNameOfTheTabUnderTheMouse() {
        JTabbedPane tabs = twoTabs();
        BufferedImage resting = picture(tabs, 300, 100);
        Rectangle first = tabs.getBoundsAt(0);
        Rectangle second = tabs.getBoundsAt(1);
        for (int event : new int[]{MouseEvent.MOUSE_ENTERED, MouseEvent.MOUSE_MOVED}) {
            tabs.dispatchEvent(new MouseEvent(tabs, event, 0, 0, (int) second.getCenterX(), 5, 0, false));
        }
        BufferedImage pointed = picture(tabs);

        assertTrue(greenIn(pointed, second) > 1.5 * greenIn(resting, second));
        assertEquals(greenIn(resting, first), greenIn(pointed, first));
        assertEquals(UIManager.getColor("TabbedPane.selectedForeground"), name(tabs, 1));
        tabs.dispatchEvent(new MouseEvent(tabs, MouseEvent.MOUSE_EXITED, 0, 0, 150, 200, 0, false));
        assertEquals(greenIn(resting, second), greenIn(picture(tabs), second));
        assertEquals(UIManager.getColor("TabbedPane.foreground"), name(tabs, 1));
    }

    @Test
    void lightRisesBehindTheNameOfTheChosenTabWhileTheKeyboardIsOnTheTabs() {
        JTabbedPane tabs = twoTabs();
        BufferedImage resting = picture(tabs, 300, 100);
        BufferedImage inUse = pictureInUse(tabs, 300, 100);

        assertTrue(greenIn(inUse, tabs.getBoundsAt(0)) > 1.1 * greenIn(resting, tabs.getBoundsAt(0)));
        assertEquals(greenIn(resting, tabs.getBoundsAt(1)), greenIn(inUse, tabs.getBoundsAt(1)));
    }

    @Test
    void theNameOfATabThatCannotBeOpenedStaysDark() {
        JTabbedPane tabs = twoTabs();
        tabs.setEnabledAt(1, false);

        assertTrue(name(tabs, 1).getGreen() < UIManager.getColor("TabbedPane.foreground").getGreen());
    }

    @Test
    void theBarOfAShareGlowsUpToItsTip() {
        ShareBar bar = new ShareBar(0.5);
        bar.setForeground(Color.WHITE);
        BufferedImage picture = picture(bar, 100, 20);

        assertTrue(light(picture, 48, 10) > light(picture, 5, 10));
        assertTrue(light(picture, 49, 10) > new Color(ACCENT).getGreen() * 3, "the tip is lighter than the color");
    }

    @Test
    void aCardIsAThinSheetOverTheGroundWithOneCornerCutOff() {
        BufferedImage card = picture(new CardPanel(new BorderLayout()), 200, 100);

        assertFalse(isPainted(card, 198, 98));
        assertTrue(isPainted(card, 100, 50));
        assertTrue(light(card, 5, 0) > 2 * light(card, 190, 0), "light comes in from the left along its upper edge");
        Color sheet = new Color(card.getRGB(100, 50));
        assertTrue(sheet.getGreen() > 0 && sheet.getGreen() < 20, "what is behind it still shows");
    }

    @Test
    void aChartStandsOnItsCardWithoutASeam() {
        JRootPane window = new JRootPane();
        JPanel content = (JPanel) window.getContentPane();
        CardPanel card = new CardPanel(new BorderLayout());
        JFreeChart nothing = new JFreeChart(null, null, new XYPlot(), false);
        nothing.setBackgroundPaint(null);
        nothing.getPlot().setBackgroundPaint(null);
        nothing.getPlot().setOutlinePaint(null);
        ChartView chart = new ChartView(nothing, new Dimension(200, 100));
        window.setSize(300, 200);
        window.getLayeredPane().setSize(300, 200);
        content.setSize(300, 200);
        content.setLayout(null);
        content.add(card);
        card.setBounds(20, 10, 250, 150);
        BufferedImage withoutChart = picture(content, 300, 200);
        card.add(chart);
        card.doLayout();

        assertTrue(chart.getWidth() > 200 && chart.getHeight() > 100);
        assertSame(withoutChart, picture(content, 300, 200));

        card.setLocation(29, 21);
        card.remove(chart);
        BufferedImage elsewhere = picture(content, 300, 200);
        card.add(chart);
        assertSame(elsewhere, picture(content, 300, 200));

        BufferedImage covered = new BufferedImage(chart.getWidth(), chart.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = covered.createGraphics();
        chart.cover(g, new Rectangle(20, 0, chart.getWidth() - 20, chart.getHeight()));
        g.dispose();
        assertEquals(Color.BLACK.getRGB(), covered.getRGB(19, 50));
        assertEquals(elsewhere.getRGB(29 + chart.getX() + 20, 21 + chart.getY() + 50), covered.getRGB(20, 50));
        assertTrue(colors(covered, new Rectangle(20, 0, 100, 100)) > 3);
    }

    private static void assertSame(BufferedImage expected, BufferedImage actual) {
        for (int y = 0; y < expected.getHeight(); y++) {
            for (int x = 0; x < expected.getWidth(); x++) {
                assertEquals(expected.getRGB(x, y), actual.getRGB(x, y), "at " + x + ", " + y);
            }
        }
    }

    @Test
    void theFrameOfAListInUseIsQuieterThanThatOfAField() {
        Color ofAList = (Color) new NewEdenScrollPaneBorder().getStyleableValue("focusedBorderColor");
        Color ofAField = UIManager.getColor("Component.focusedBorderColor");

        assertTrue(ofAList.getGreen() < ofAField.getGreen() * 0.6);
        assertTrue(ofAList.getGreen() > UIManager.getColor("Component.borderColor").getGreen());
    }

    @Test
    void theLineOnTopOfAWindowStandsBelowTheFrameOfTheWindow() {
        JRootPane window = new JRootPane();
        window.setBorder(BorderFactory.createEmptyBorder(3, 1, 1, 1));

        assertEquals(3, NewEdenRootPaneUI.topOf(window));
        window.setUI(new BasicRootPaneUI());
        assertEquals(3, NewEdenRootPaneUI.topOf(window));
    }
}
