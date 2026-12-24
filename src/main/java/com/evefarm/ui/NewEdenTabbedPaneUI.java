package com.evefarm.ui;

import com.formdev.flatlaf.ui.FlatTabbedPaneUI;
import com.formdev.flatlaf.ui.FlatUIUtils;

import javax.swing.JComponent;
import javax.swing.LookAndFeel;
import javax.swing.plaf.ComponentUI;
import java.awt.Color;
import java.awt.Graphics;
import java.util.HashMap;
import java.util.Map;

public final class NewEdenTabbedPaneUI extends FlatTabbedPaneUI {

    private static final int SIDE = 12;

    private final Map<Integer, Glow> glows = new HashMap<>();

    public static ComponentUI createUI(JComponent tabs) {
        return new NewEdenTabbedPaneUI();
    }

    @Override
    protected void installDefaults() {
        super.installDefaults();
        LookAndFeel.installProperty(tabPane, "opaque", false);
    }

    @Override
    protected void setRolloverTab(int index) {
        super.setRolloverTab(index);
        int pointed = getRolloverTab();
        if (pointed >= 0) {
            glows.computeIfAbsent(pointed, tab -> new Glow(tabPane,
                    () -> tabPane.repaint(0, 0, tabPane.getWidth(), bottomOfTheTabs())));
        }
        glows.forEach((tab, glow) -> glow.light(tab == pointed));
    }

    private float level(int tab) {
        return glows.containsKey(tab) ? glows.get(tab).level() : 0;
    }

    private int bottomOfTheTabs() {
        return tabPane.getInsets().top + calculateTabAreaHeight(TOP, runCount, maxTabHeight);
    }

    @Override
    protected Color getTabForeground(int tabPlacement, int tab, boolean isSelected) {
        return tabPane.isEnabledAt(tab) ? BarLine.nameAt(isSelected ? 1 : level(tab))
                : super.getTabForeground(tabPlacement, tab, isSelected);
    }

    @Override
    protected void paintContentBorder(Graphics g, int tabPlacement, int selectedIndex) {
        BarLine.paint(g, bottomOfTheTabs() - BarLine.ROOM, tabPane.getWidth());
    }

    @Override
    protected void paintTabBorder(Graphics g, int tabPlacement, int tab, int x, int y, int width, int height,
                                  boolean isSelected) {
        boolean inUse = isSelected && FlatUIUtils.isPermanentFocusOwner(tabPane);
        BarLine.light(g, x + SIDE, y + height - BarLine.ROOM, width - 2 * SIDE, inUse ? 1 : level(tab));
    }

    @Override
    protected void paintTabSelection(Graphics g, int tabPlacement, int tab, int x, int y, int width, int height) {
        BarLine.mark(g, x + SIDE, y + height - BarLine.ROOM, width - 2 * SIDE);
    }
}
