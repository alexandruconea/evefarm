package com.evefarm.ui;

import com.evefarm.db.Database;
import com.evefarm.db.MigrationRunner;
import com.evefarm.db.dao.SettingsDao;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.swing.Box;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.LookAndFeel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Font;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TopBarLayoutTest {

    private static final int SMALLEST_WINDOW = 1000;
    private static final int WINDOW_BUTTONS = 3 * 44 + 8;
    private static final List<String> TABS = List.of("Values", "Wallet", "LP Store", "NPC Kills", "Abyss", "Map",
            "Industry", "Standings", "Skills");
    private static final List<String> SINGLE_PAGES = List.of("Abyss", "Map", "Skills");

    private final Component glue = Box.createHorizontalGlue();
    private LookAndFeel themeOfTheOtherTests;
    private MainTabs tabs;
    private UpdateNotice notice;
    private JMenuBar bar;

    @BeforeEach
    void setUp() throws Exception {
        Database database = new Database(":memory:");
        MigrationRunner.run(database);
        SettingsDao settings = new SettingsDao(database);
        themeOfTheOtherTests = UIManager.getLookAndFeel();
        UIManager.put("defaultFont", new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        UIManager.setLookAndFeel(new LightLaf());
        SwingUtilities.invokeAndWait(() -> {
            tabs = new MainTabs(TabPanel::onShown, (panel, event) -> {
            });
            notice = new UpdateNotice(() -> {
            });
            bar = new JMenuBar();
            JButton quickUpdate = new JButton();
            quickUpdate.setPreferredSize(new Dimension(34, 30));
            Stream.of(menu("File"), Box.createHorizontalStrut(12), tabs.strip(), Box.createHorizontalStrut(12),
                    menu("Update"), menu("Options"), menu("Help"), glue, notice, quickUpdate).forEach(bar::add);
            bar.setLayout(new TopBarLayout(bar, tabs, notice));
            tabs.setTabs(TABS.stream().map(label -> tab(settings, label)).toList());
        });
    }

    @AfterEach
    void bringTheThemeBack() throws Exception {
        UIManager.put("defaultFont", null);
        UIManager.setLookAndFeel(themeOfTheOtherTests);
    }

    private static final class EmptyPage extends TabPanel {

        @Override
        void onShown() {
        }
    }

    private static JMenu menu(String text) {
        JMenu menu = new JMenu(text);
        menu.setIcon(FontAwesome.bar("gear"));
        return menu;
    }

    private static MainTabs.Tab tab(SettingsDao settings, String label) {
        SubTabs.Page[] pages = IntStream.range(0, SINGLE_PAGES.contains(label) ? 1 : 2)
                .mapToObj(i -> new SubTabs.Page(label + i, label, Icons.CHART, new EmptyPage()))
                .toArray(SubTabs.Page[]::new);
        return new MainTabs.Tab(label, FontAwesome.bar("gear"), new SubTabs(settings, label, pages));
    }

    private void widen(int width) {
        bar.setSize(width, 33);
        layOut(bar);
    }

    private static void layOut(Container parent) {
        parent.doLayout();
        for (Component child : parent.getComponents()) {
            if (child instanceof Container container) {
                layOut(container);
            }
        }
    }

    private List<String> namesShown() {
        return Arrays.stream(tabs.strip().getComponents())
                .map(tab -> ((JLabel) ((Container) tab).getComponent(0)).getText())
                .filter(name -> name != null && !name.isEmpty()).toList();
    }

    private static List<Component> cut(Container parent) {
        return Arrays.stream(parent.getComponents()).filter(Component::isVisible)
                .filter(part -> part.getWidth() < part.getPreferredSize().width
                        || part.getX() + part.getWidth() > parent.getWidth()).toList();
    }

    @Test
    void everythingIsInSightInTheSmallestWindow() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            notice.announce("1.0.52");
            widen(SMALLEST_WINDOW - WINDOW_BUTTONS);

            assertEquals(List.of(), cut(bar));
            assertEquals(List.of(), cut(tabs.strip()));
            assertEquals(List.of(), namesShown());
            assertEquals("1.0.52", notice.getText());
            assertEquals("Update available: 1.0.52", notice.getToolTipText());
        });
    }

    @Test
    void theTabsAreAsHighAsTheyWantToBe() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            widen(SMALLEST_WINDOW);
            bar.setSize(SMALLEST_WINDOW, 50);
            layOut(bar);
            assertEquals(tabs.strip().getComponent(0).getPreferredSize().height, tabs.strip().getHeight());
        });
    }

    @Test
    void theTabsStandSideBySideHoweverWideTheWindowIs() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            widen(1_900);
            Component[] shown = tabs.strip().getComponents();
            IntStream.range(1, shown.length).forEach(i -> assertEquals(
                    shown[i - 1].getX() + shown[i - 1].getWidth(), shown[i].getX()));
        });
    }

    @Test
    void theNamesOfTheTabsAppearAsSoonAsThereIsRoomForThem() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            int smallest = bar.getPreferredSize().width;
            int withNames = smallest - tabs.width(false) + tabs.width(true) + TopBarLayout.ROOM_TO_DRAG;
            for (int width : new int[] {smallest, withNames - 1, withNames, 1_900, withNames, withNames - 1}) {
                widen(width);

                assertEquals(List.of(), cut(bar));
                assertEquals(List.of(), cut(tabs.strip()));
                assertEquals(width < withNames ? List.of() : TABS, namesShown(), width + " of " + withNames);
                assertEquals(smallest, bar.getPreferredSize().width);
            }

            widen(withNames);
            notice.announce("1.0.52");
            widen(withNames);
            assertEquals(List.of(), cut(bar));
            assertEquals(List.of(), namesShown());
        });
    }

    @Test
    void aNewVersionIsWrittenInFullOnlyWhereItFits() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            widen(1_900);
            int roomWithoutIt = glue.getWidth();
            notice.announce("1.0.52");
            int smallest = bar.getPreferredSize().width;
            int whole = smallest - notice.width(false) + notice.width(true) + TopBarLayout.ROOM_TO_DRAG;

            widen(whole - 1);
            assertEquals("1.0.52", notice.getText());
            widen(whole);
            assertEquals("Update available: 1.0.52", notice.getText());
            assertEquals(TopBarLayout.ROOM_TO_DRAG, glue.getWidth(), 1.0);
            assertEquals(List.of(), cut(bar));
            widen(1_900);
            assertEquals("Update available: 1.0.52", notice.getText());
            assertTrue(glue.getWidth() < roomWithoutIt);

            notice.setVisible(false);
            widen(1_900);
            assertEquals(roomWithoutIt, glue.getWidth());
        });
    }
}
