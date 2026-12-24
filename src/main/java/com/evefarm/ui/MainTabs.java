package com.evefarm.ui;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.event.PopupMenuEvent;
import javax.swing.event.PopupMenuListener;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Insets;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

final class MainTabs {

    record Tab(String label, Icon icon, TabPanel panel) {
    }

    private static final String CAPTION = "JComponent.titleBarCaption";
    private static final int TAB_HEIGHT = 32;
    private static final int UNDERLINE_HEIGHT = 3;
    private static final int SIDE_PADDING = 8;
    private static final int ICON_TEXT_GAP = 6;
    private static final int ARROW_GAP = 4;

    private final JPanel strip = new JPanel();
    private final CardLayout cards = new CardLayout();
    private final JPanel content = new JPanel(cards);
    private final List<TabButton> buttons = new ArrayList<>();
    private final Consumer<TabPanel> onSelected;
    private final BiConsumer<TabPanel, MouseEvent> onContextMenu;
    private TabPanel selected;
    private SubTabs pagesMenuClosedFor;
    private long pagesMenuClosedAt;
    private int between;

    MainTabs(Consumer<TabPanel> onSelected, BiConsumer<TabPanel, MouseEvent> onContextMenu) {
        this.onSelected = onSelected;
        this.onContextMenu = onContextMenu;
        strip.setOpaque(false);
        strip.setLayout(new StripLayout());
    }

    JComponent strip() {
        return strip;
    }

    JComponent content() {
        return content;
    }

    TabPanel selected() {
        return selected;
    }

    int width(boolean names) {
        return buttons.stream().mapToInt(button -> button.width(names)).sum();
    }

    void showNames(boolean names) {
        buttons.forEach(button -> button.showName(names));
        strip.invalidate();
    }

    int gaps() {
        return Math.max(0, buttons.size() - 1);
    }

    void spread(int pixels) {
        between = pixels;
        strip.invalidate();
    }

    void setTabs(List<Tab> tabs) {
        TabPanel previous = selected;
        strip.removeAll();
        content.removeAll();
        buttons.clear();
        for (Tab tab : tabs) {
            TabButton button = new TabButton(tab);
            buttons.add(button);
            strip.add(button);
            content.add(tab.panel(), key(tab.panel()));
        }
        boolean stillThere = tabs.stream().anyMatch(tab -> tab.panel() == previous);
        TabPanel next = stillThere ? previous : tabs.isEmpty() ? null : tabs.getFirst().panel();
        show(next);
        strip.revalidate();
        strip.repaint();
        content.revalidate();
        content.repaint();
        if (next == null || next == previous) {
            return;
        }
        if (previous == null) {
            next.onOpenedAtStart();
        } else {
            onSelected.accept(next);
        }
    }

    void select(TabPanel panel) {
        if (panel != selected) {
            show(panel);
            onSelected.accept(panel);
        }
    }

    private void show(TabPanel panel) {
        selected = panel;
        if (panel != null) {
            cards.show(content, key(panel));
        }
        buttons.forEach(TabButton::colorNames);
    }

    private static String key(TabPanel panel) {
        return Integer.toHexString(System.identityHashCode(panel));
    }

    private void showPagesMenu(TabButton button, SubTabs subTabs) {
        if (subTabs == pagesMenuClosedFor && System.currentTimeMillis() - pagesMenuClosedAt < 300) {
            return;
        }
        JPopupMenu menu = new JPopupMenu();
        for (SubTabs.Page page : subTabs.visiblePages()) {
            JMenuItem item = new JMenuItem(page.title(), page.icon());
            if (page == subTabs.selectedPage()) {
                Titles.bold(item);
            }
            item.setToolTipText(page.toolTip());
            item.addActionListener(event -> subTabs.select(page));
            menu.add(item);
        }
        menu.addPopupMenuListener(new PopupMenuListener() {
            @Override
            public void popupMenuWillBecomeVisible(PopupMenuEvent event) {
            }

            @Override
            public void popupMenuWillBecomeInvisible(PopupMenuEvent event) {
                pagesMenuClosedFor = subTabs;
                pagesMenuClosedAt = System.currentTimeMillis();
            }

            @Override
            public void popupMenuCanceled(PopupMenuEvent event) {
            }
        });
        menu.show(button, 0, button.getHeight() - (Shapes.cutCorners() ? BarLine.BELOW : 0));
    }

    private final class StripLayout extends BoxLayout {

        StripLayout() {
            super(strip, BoxLayout.X_AXIS);
        }

        @Override
        public Dimension preferredLayoutSize(Container target) {
            return spread(super.preferredLayoutSize(target));
        }

        @Override
        public Dimension maximumLayoutSize(Container target) {
            return spread(super.maximumLayoutSize(target));
        }

        private Dimension spread(Dimension size) {
            return new Dimension(size.width + gaps() * between, size.height);
        }

        @Override
        public void layoutContainer(Container target) {
            super.layoutContainer(target);
            int moved = 0;
            for (Component button : target.getComponents()) {
                button.setLocation(button.getX() + moved, button.getY());
                moved += between;
            }
        }
    }

    private final class TabButton extends JPanel {

        private final Tab tab;
        private final JLabel title;
        private final JLabel arrow = new JLabel(Icons.TAB_DROPDOWN);
        private final Glow glow = new Glow(this, this::colorNames);
        private boolean hover;
        private boolean named = true;

        TabButton(Tab tab) {
            super(new BorderLayout(ARROW_GAP, 0));
            this.tab = tab;
            title = new JLabel(tab.label(), tab.icon(), SwingConstants.LEADING);
            title.setIconTextGap(ICON_TEXT_GAP);
            Font font = UIManager.getFont("Menu.font");
            if (font != null) {
                title.setFont(font);
            }
            title.setForeground(UiColors.themed("Menu.foreground", title.getForeground()));
            setOpaque(false);
            setBorder(BorderFactory.createEmptyBorder(0, SIDE_PADDING, Shapes.cutCorners() ? BarLine.ROOM : 0,
                    SIDE_PADDING));
            add(title, BorderLayout.CENTER);
            arrow.setVisible(hasPages());
            add(arrow, BorderLayout.EAST);
            putClientProperty(CAPTION, false);
            putClientProperty(UiSounds.SOUND_TARGET, true);
            title.putClientProperty(CAPTION, false);
            arrow.putClientProperty(CAPTION, false);
            MouseAdapter mouse = new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    point(true);
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    point(false);
                }

                @Override
                public void mousePressed(MouseEvent e) {
                    if (e.isPopupTrigger()) {
                        onContextMenu.accept(tab.panel(), e);
                    } else if (SwingUtilities.isLeftMouseButton(e)) {
                        select(tab.panel());
                        if (hasPages() && tab.panel() instanceof SubTabs subTabs) {
                            showPagesMenu(TabButton.this, subTabs);
                        }
                    }
                }

                @Override
                public void mouseReleased(MouseEvent e) {
                    if (e.isPopupTrigger()) {
                        onContextMenu.accept(tab.panel(), e);
                    }
                }
            };
            addMouseListener(mouse);
        }

        private void point(boolean pointed) {
            hover = pointed;
            glow.light(pointed && Shapes.cutCorners());
            repaint();
        }

        private void colorNames() {
            if (Shapes.cutCorners()) {
                Color color = BarLine.nameAt(tab.panel() == selected ? 1 : glow.level());
                title.setForeground(color);
                arrow.setForeground(color);
            }
            repaint();
        }

        boolean hasPages() {
            return tab.panel() instanceof SubTabs subTabs && subTabs.visiblePages().size() > 1;
        }

        void showName(boolean shown) {
            if (named != shown) {
                named = shown;
                title.setText(shown ? tab.label() : null);
                setToolTipText(shown ? null : tab.label());
            }
        }

        int width(boolean withName) {
            Insets insets = getInsets();
            int width = insets.left + insets.right + tab.icon().getIconWidth();
            if (withName) {
                width += ICON_TEXT_GAP + title.getFontMetrics(title.getFont()).stringWidth(tab.label());
            }
            if (hasPages()) {
                width += ARROW_GAP + Icons.TAB_DROPDOWN.getIconWidth();
            }
            return width;
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(width(named),
                    Shapes.cutCorners() ? BarLine.ABOVE + BarLine.ROOM : TAB_HEIGHT);
        }

        @Override
        public Dimension getMinimumSize() {
            return getPreferredSize();
        }

        @Override
        public Dimension getMaximumSize() {
            Dimension size = getPreferredSize();
            return Shapes.cutCorners() ? new Dimension(size.width, Short.MAX_VALUE) : size;
        }

        @Override
        protected void paintComponent(Graphics g) {
            boolean isSelected = tab.panel() == selected;
            if (Shapes.cutCorners()) {
                BarLine.lightUnder(this, g, glow.level());
                if (isSelected) {
                    BarLine.markUnder(this, g);
                }
                return;
            }
            Color accent = UiColors.themed("TabbedPane.underlineColor", Icons.accent());
            Color fill = null;
            if (isSelected) {
                fill = UiColors.themed("TabbedPane.selectedBackground",
                        new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), 22));
            } else if (hover) {
                fill = UiColors.themed("TabbedPane.hoverColor", new Color(0, 0, 0, 14));
            }
            if (fill != null) {
                g.setColor(fill);
                g.fillRect(0, 0, getWidth(), getHeight());
            }
            if (isSelected) {
                g.setColor(accent);
                g.fillRect(2, getHeight() - UNDERLINE_HEIGHT, getWidth() - 4, UNDERLINE_HEIGHT);
            }
        }
    }
}
