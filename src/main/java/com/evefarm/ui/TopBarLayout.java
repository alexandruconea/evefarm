package com.evefarm.ui;

import javax.swing.BoxLayout;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Insets;
import java.util.Arrays;

final class TopBarLayout extends BoxLayout {

    static final int ROOM_TO_DRAG = 40;

    private final MainTabs tabs;
    private final UpdateNotice notice;

    TopBarLayout(Container bar, MainTabs tabs, UpdateNotice notice) {
        super(bar, BoxLayout.X_AXIS);
        this.tabs = tabs;
        this.notice = notice;
    }

    @Override
    public Dimension preferredLayoutSize(Container bar) {
        int height = super.preferredLayoutSize(bar).height;
        return new Dimension(widthOfTheRest(bar) + tabs.width(false) + notice.width(false), height);
    }

    @Override
    public void layoutContainer(Container bar) {
        int room = bar.getWidth() - ROOM_TO_DRAG - widthOfTheRest(bar);
        boolean names = tabs.width(true) + notice.width(false) <= room;
        tabs.showNames(names);
        notice.showWholeText(tabs.width(names) + notice.width(true) <= room);
        invalidateLayout(bar);
        super.layoutContainer(bar);
    }

    private int widthOfTheRest(Container bar) {
        Insets insets = bar.getInsets();
        return insets.left + insets.right + Arrays.stream(bar.getComponents())
                .filter(part -> part.isVisible() && part != tabs.strip() && part != notice)
                .mapToInt(part -> part.getPreferredSize().width).sum();
    }
}
