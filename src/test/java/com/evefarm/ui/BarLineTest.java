package com.evefarm.ui;

import com.evefarm.db.Database;
import com.evefarm.db.MigrationRunner;
import com.evefarm.db.dao.SettingsDao;
import com.formdev.flatlaf.FlatClientProperties;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import javax.swing.Box;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JRootPane;
import javax.swing.JWindow;
import javax.swing.MenuSelectionManager;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static com.evefarm.ui.NewEdenLook.greenIn;
import static com.evefarm.ui.NewEdenLook.isPainted;
import static com.evefarm.ui.NewEdenLook.light;
import static com.evefarm.ui.NewEdenLook.picture;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class BarLineTest {

    private static final int HEIGHT = 44;
    private static final int LINE = HEIGHT - BarLine.ROOM;

    private static final class EmptyPage extends TabPanel {

        @Override
        void onShown() {
        }
    }

    private static JMenuBar bar(Component... parts) {
        JMenuBar bar = new JMenuBar();
        for (Component part : parts) {
            bar.add(part);
        }
        return bar;
    }

    private static MainTabs tabs(TabPanel... pages) {
        MainTabs tabs = new MainTabs(panel -> {
        }, (panel, event) -> {
        });
        tabs.setTabs(IntStream.range(0, pages.length)
                .mapToObj(i -> new MainTabs.Tab("Tab " + i, FontAwesome.bar("map"), pages[i])).toList());
        return tabs;
    }

    @Test
    void theOtherThemesHaveNoLineAndTheirTabsStayAsLowAsTheyWere() {
        MainTabs tabs = tabs(new EmptyPage());
        JMenu menu = new JMenu("File");
        bar(menu, tabs.strip());

        assertEquals(0, greenIn(picture(new BarGap(), 12, HEIGHT), new Rectangle(0, 0, 12, HEIGHT)));
        assertFalse(BarLine.carries(menu));
        JComponent tab = (JComponent) tabs.strip().getComponent(0);
        assertEquals(32, tab.getPreferredSize().height);
        assertEquals(32, tab.getMaximumSize().height);
        assertEquals(tab.getInsets().top, tab.getInsets().bottom);
    }

    @Nested
    @ExtendWith(NewEdenLook.class)
    class InNewEden {

        private static Color gray() {
            return UIManager.getColor("TabbedPane.foreground");
        }

        private static Color white() {
            return UIManager.getColor("TabbedPane.selectedForeground");
        }

        private static Color line() {
            return UIManager.getColor("MenuBar.borderColor");
        }

        private static void send(Component to, int event) {
            to.dispatchEvent(new MouseEvent(to, event, 0, 0, 5, 5, 1, false, MouseEvent.BUTTON1));
        }

        private static int brightest(BufferedImage picture, Rectangle area) {
            return IntStream.range(area.x, area.x + area.width).flatMap(x -> IntStream
                    .range(area.y, Math.min(area.y + area.height, LINE)).map(y -> light(picture, x, y))).max()
                    .orElseThrow();
        }

        private static int[] pixels(BufferedImage picture) {
            return picture.getRGB(0, 0, picture.getWidth(), picture.getHeight(), null, 0, picture.getWidth());
        }

        @Test
        void everythingOnTheBarStandsOnOneFineLineAndTheChosenTabGlowsOnIt() {
            MainTabs tabs = tabs(new EmptyPage(), new EmptyPage());
            BufferedImage picture = picture(bar(new JMenu("File"), new BarGap(), tabs.strip(), new BarGap(),
                    new JMenu("Help")), 400, HEIGHT);
            Component chosen = tabs.strip().getComponent(0);
            int left = tabs.strip().getX();
            int right = left + chosen.getWidth();
            int middle = (left + right) / 2;

            IntStream.range(0, 400).filter(x -> x < left || x >= right)
                    .forEach(x -> assertEquals(line().getRGB(), picture.getRGB(x, LINE), "at " + x));
            assertTrue(light(picture, middle, LINE) > 2 * light(line()));
            assertTrue(light(picture, middle, LINE) > light(picture, middle, LINE + 4), "with a halo");
            assertTrue(light(picture, middle, LINE + 4) > light(picture, 390, LINE + 4));
        }

        @Test
        void aMenuIsLitFromTheLineUnderTheMouseAndWhileItIsOpen() {
            JMenu menu = new JMenu("File");
            menu.setIcon(FontAwesome.bar("folder-open"));
            JMenuBar bar = bar(menu);
            BufferedImage resting = picture(bar, 200, HEIGHT);
            menu.getModel().setRollover(true);
            BufferedImage pointed = picture(bar, 200, HEIGHT);
            int middle = menu.getWidth() / 2;

            assertEquals(gray(), UIManager.getColor("Menu.foreground"));
            assertTrue(brightest(resting, menu.getBounds()) <= light(gray()));
            assertTrue(brightest(pointed, menu.getBounds()) > light(gray()));
            assertTrue(light(pointed, middle, LINE) > 2 * light(resting, middle, LINE));
            assertTrue(light(pointed, middle, LINE - 2) > light(resting, middle, LINE - 2));
            assertEquals(resting.getRGB(6, 2), pointed.getRGB(6, 2), "without a box around it");
            assertEquals(resting.getRGB(4, LINE), pointed.getRGB(4, LINE), "only as wide as the name");

            menu.getModel().setRollover(false);
            assertArrayEquals(pixels(resting), pixels(picture(bar)));
            menu.getModel().setSelected(true);
            assertArrayEquals(pixels(pointed), pixels(picture(bar)));
        }

        @Test
        void aMenuInsideAnotherOneLooksLikeTheEntriesBesideIt() {
            JMenu inside = new JMenu("More");
            new JPopupMenu().add(inside);
            inside.getModel().setSelected(true);

            assertEquals(UIManager.getColor("Menu.selectionBackground").getRGB(),
                    picture(inside, 200, 24).getRGB(150, 3));
        }

        @Test
        void theNameAndTheArrowOfATabTurnWhiteUnderTheMouseAndWhenItIsChosen() {
            TabPanel second = new EmptyPage();
            MainTabs tabs = tabs(new EmptyPage(), second);
            JMenuBar bar = bar(tabs.strip());
            BufferedImage resting = picture(bar, 300, HEIGHT);
            JPanel tab = (JPanel) tabs.strip().getComponent(1);
            assertEquals(List.of(gray(), gray()), colorsOf(tab));

            send(tab, MouseEvent.MOUSE_ENTERED);
            BufferedImage pointed = picture(bar);
            assertEquals(List.of(white(), white()), colorsOf(tab));
            assertTrue(greenIn(pointed, tab.getBounds()) > 1.3 * greenIn(resting, tab.getBounds()));
            assertEquals(resting.getRGB(tab.getX() + 2, 2), pointed.getRGB(tab.getX() + 2, 2), "without a box");

            send(tab, MouseEvent.MOUSE_EXITED);
            assertEquals(List.of(gray(), gray()), colorsOf(tab));
            assertArrayEquals(pixels(resting), pixels(picture(bar)));

            tabs.select(second);
            assertEquals(List.of(white(), white()), colorsOf(tab));
            assertEquals(List.of(gray(), gray()), colorsOf((JPanel) tabs.strip().getComponent(0)));
        }

        private static List<Color> colorsOf(JPanel tab) {
            return List.of(tab.getComponent(0).getForeground(), tab.getComponent(1).getForeground());
        }

        @Test
        void theIconsOnTheBarHaveTheColorOfTheNames() {
            JLabel name = new JLabel(FontAwesome.bar("map"));
            name.setForeground(Color.GREEN);
            BufferedImage green = picture(name, 18, 18);
            name.setForeground(new Color(0, 50, 0));
            BufferedImage dark = picture(name, 18, 18);
            Rectangle whole = new Rectangle(0, 0, 18, 18);

            assertTrue(greenIn(green, whole) > 4 * greenIn(dark, whole));
            name.setIcon(FontAwesome.menu("map"));
            assertTrue(greenIn(picture(name, 18, 18), whole) > 3 * greenIn(dark, whole), "others keep theirs");
        }

        @Test
        void aThinLineStandsBetweenTheGroupsOfTheBar() {
            BufferedImage gap = picture(new BarGap(), 12, HEIGHT);
            int[] rows = IntStream.range(0, HEIGHT).filter(y -> isPainted(gap, 6, y)).toArray();

            assertEquals(16, rows.length);
            assertTrue(rows[0] >= 8 && rows[15] < LINE - 6, "clear of the edge and of the line");
            assertFalse(isPainted(gap, 5, 20) || isPainted(gap, 7, 20));
        }

        @Test
        void theBarIsALittleHigherThanInTheOtherThemes() {
            JMenuBar bar = bar(new JMenu("File"), tabs(new EmptyPage()).strip());

            assertEquals(HEIGHT, bar.getPreferredSize().height);
        }

        @Test
        void theBarSpreadsWhereThereIsRoomAndLeavesRoomToDrag() {
            MainTabs tabs = tabs(new EmptyPage(), new EmptyPage(), new EmptyPage());
            UpdateNotice notice = new UpdateNotice(() -> {
            });
            Component glue = Box.createHorizontalGlue();
            JMenuBar bar = new JMenuBar();
            Stream.of(new JMenu("File"), new BarGap(), tabs.strip(), new BarGap(), new JMenu("Help"), glue, notice)
                    .forEach(bar::add);
            bar.setLayout(new TopBarLayout(bar, tabs, notice));
            int narrowest = bar.getPreferredSize().width - tabs.width(false) + tabs.width(true)
                    + TopBarLayout.ROOM_TO_DRAG;
            int gaps = 6;

            for (int between : new int[]{0, 1, TopBarLayout.WIDEST_GAP, 0}) {
                picture(bar, narrowest + gaps * between, HEIGHT);
                assertEquals(TopBarLayout.ROOM_TO_DRAG, glue.getWidth());
                assertEquals(gaps(5, between), gapsOf(bar, 5));
                assertEquals(gaps(3, between), gapsOf(tabs.strip(), 3));
            }
            picture(bar, 3_000, HEIGHT);
            assertEquals(gaps(5, TopBarLayout.WIDEST_GAP), gapsOf(bar, 5));
            assertEquals(3_000, glue.getX() + glue.getWidth());
            assertEquals(narrowest - tabs.width(true) + tabs.width(false) - TopBarLayout.ROOM_TO_DRAG,
                    bar.getPreferredSize().width);
        }

        private List<Integer> gaps(int parts, int between) {
            return IntStream.range(1, parts).mapToObj(i -> between).toList();
        }

        private List<Integer> gapsOf(Container parent, int parts) {
            return IntStream.range(1, parts).mapToObj(i -> parent.getComponent(i).getX()
                    - parent.getComponent(i - 1).getX() - parent.getComponent(i - 1).getWidth()).toList();
        }

        @Test
        void everyPartOfTheBarReachesItsLineAndHasItsContentsAboveIt() {
            int tall = HEIGHT + 6;
            MainTabs tabs = tabs(new EmptyPage());
            UpdateNotice notice = new UpdateNotice(() -> {
            });
            notice.announce("9.9.9");
            JButton refresh = new JButton();
            refresh.setMaximumSize(new Dimension(34, 30));
            JMenuBar bar = bar(new JMenu("File"), new BarGap(), tabs.strip(), Box.createHorizontalGlue(), notice,
                    refresh);
            bar.setLayout(new TopBarLayout(bar, tabs, notice));
            picture(bar, 500, tall);

            for (Component part : bar.getComponents()) {
                assertEquals(new Rectangle(part.getX(), 0, part.getWidth(), tall), part.getBounds());
            }
            JComponent tab = (JComponent) tabs.strip().getComponent(0);
            assertEquals(tall, tab.getHeight());
            for (JComponent part : new JComponent[]{tab, notice, refresh}) {
                assertEquals(BarLine.ROOM, part.getInsets().bottom - part.getInsets().top);
            }
        }

        @Test
        void aNewVersionIsAnnouncedInTheAccentColorAndTurnsWhiteUnderTheMouse() {
            Color accent = UIManager.getColor("Component.accentColor");
            UpdateNotice notice = new UpdateNotice(() -> {
            });
            JMenuBar bar = bar(notice);
            notice.announce("9.9.9");
            BufferedImage resting = picture(bar, 200, HEIGHT);
            assertEquals(accent.getRGB(), notice.getForeground().getRGB());
            assertTrue(brightest(resting, notice.getBounds()) <= light(accent));

            notice.getModel().setRollover(true);
            assertEquals(white(), notice.getForeground());
            Rectangle icon = new Rectangle(notice.getX(), 0, 28, HEIGHT);
            assertTrue(brightest(picture(bar), icon) > light(accent), "the icon as well as the text");

            notice.getModel().setRollover(false);
            assertEquals(accent.getRGB(), notice.getForeground().getRGB());
            assertArrayEquals(pixels(resting), pixels(picture(bar)));
        }

        @Test
        void theLightUnderANarrowPartIsAsWideAsThePart() {
            JButton narrow = new JButton();
            narrow.putClientProperty(FlatClientProperties.BUTTON_TYPE,
                    FlatClientProperties.BUTTON_TYPE_TOOLBAR_BUTTON);
            narrow.setPreferredSize(new Dimension(34, HEIGHT));
            narrow.setMaximumSize(new Dimension(34, HEIGHT));
            JMenuBar bar = bar(narrow);
            BufferedImage resting = picture(bar, 34, HEIGHT);
            narrow.getModel().setRollover(true);
            BufferedImage pointed = picture(bar, 34, HEIGHT);

            assertTrue(light(pointed, 5, LINE) > light(resting, 5, LINE));
            assertTrue(light(pointed, 28, LINE) > light(resting, 28, LINE));
            assertEquals(resting.getRGB(17, LINE - 24), pointed.getRGB(17, LINE - 24), "and not taller than wide");
        }

        @Test
        void theRoundButtonIsAsGrayAsTheMenusUntilTheMouseIsOnIt() {
            assumeFalse(GraphicsEnvironment.isHeadless());
            DataUpdater updater = mock(DataUpdater.class);
            when(updater.readyKeys(any())).thenReturn(List.of("assets"));
            when(updater.status(any())).thenReturn("Update everything");
            UpdateButton refresh = new UpdateButton(updater);
            bar(refresh);

            assertEquals(gray(), refresh.getForeground());
            refresh.getModel().setRollover(true);
            assertEquals(white(), refresh.getForeground());
            refresh.getModel().setRollover(false);
            assertEquals(gray(), refresh.getForeground());
        }

        @Test
        void theButtonsOfTheWindowTurnWhiteWithoutABox() {
            for (String name : List.of("iconify", "maximize", "restore", "close")) {
                JButton button = new JButton();
                button.getModel().setRollover(true);
                Icon icon = UIManager.getIcon("TitlePane." + name + "Icon");
                button.setSize(icon.getIconWidth(), icon.getIconHeight());
                BufferedImage picture = new BufferedImage(icon.getIconWidth(), icon.getIconHeight(),
                        BufferedImage.TYPE_INT_RGB);
                Graphics2D g = picture.createGraphics();
                icon.paintIcon(button, g, 0, 0);
                g.dispose();

                assertEquals(0, light(picture, 4, 4), name);
                assertTrue(brightest(picture, new Rectangle(0, 0, picture.getWidth(), picture.getHeight()))
                        > light(gray()), name);
            }
        }

        @Test
        void theLineGoesOnUnderTheNameOfTheWindowOnlyWhereThereIsAMenuBar() {
            JRootPane window = new JRootPane();
            window.setWindowDecorationStyle(JRootPane.FRAME);
            JComponent title = ((NewEdenRootPaneUI) window.getUI()).createTitlePane();

            assertNotEquals(line().getRGB(), picture(title, 300, HEIGHT).getRGB(150, LINE));
            window.setJMenuBar(new JMenuBar());
            assertEquals(line().getRGB(), picture(title, 300, HEIGHT).getRGB(150, LINE));
        }

        @Test
        void theMenusOpenOnTheLine() throws Exception {
            assumeFalse(GraphicsEnvironment.isHeadless());
            Database database = new Database(":memory:");
            MigrationRunner.run(database);
            SettingsDao settings = new SettingsDao(database);
            SwingUtilities.invokeAndWait(() -> {
                MainTabs tabs = tabs(new SubTabs(settings, "map",
                        new SubTabs.Page("one", "One", Icons.CHART, new EmptyPage()),
                        new SubTabs.Page("two", "Two", Icons.CHART, new EmptyPage())));
                JMenu file = new JMenu("File");
                file.add(new JMenuItem("Exit"));
                JWindow window = new JWindow();
                window.getRootPane().setJMenuBar(bar(file, tabs.strip()));
                window.setSize(500, 300);
                window.setVisible(true);
                try {
                    Component tab = tabs.strip().getComponent(0);
                    file.doClick(0);
                    assertEquals(file.getLocationOnScreen().y + file.getHeight() - BarLine.BELOW,
                            file.getPopupMenu().getLocationOnScreen().y);
                    MenuSelectionManager.defaultManager().clearSelectedPath();
                    send(tab, MouseEvent.MOUSE_PRESSED);
                    assertEquals(tab.getLocationOnScreen().y + tab.getHeight() - BarLine.BELOW,
                            MenuSelectionManager.defaultManager().getSelectedPath()[0].getComponent()
                                    .getLocationOnScreen().y);
                } finally {
                    MenuSelectionManager.defaultManager().clearSelectedPath();
                    window.dispose();
                }
            });
        }
    }
}
