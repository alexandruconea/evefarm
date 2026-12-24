package com.evefarm.ui;

import javax.swing.Box;
import javax.swing.BoxLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Insets;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;

final class TopBarLayout extends BoxLayout {

    static final int ROOM_TO_DRAG = 40;
    static final int WIDEST_GAP = 14;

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
        boolean whole = tabs.width(names) + notice.width(true) <= room;
        notice.showWholeText(whole);
        int between = Shapes.cutCorners() ? between(bar, room - tabs.width(names) - notice.width(whole)) : 0;
        tabs.spread(between);
        invalidateLayout(bar);
        super.layoutContainer(bar);
        if (Shapes.cutCorners()) {
            spread(bar, between);
        }
    }

    private int between(Container bar, int free) {
        int gaps = tabs.gaps() + glueAt(bar) - 1;
        return gaps <= 0 ? 0 : Math.clamp(free / gaps, 0, WIDEST_GAP);
    }

    private static void spread(Container bar, int between) {
        int glue = glueAt(bar);
        for (int i = 0; i < bar.getComponentCount(); i++) {
            Component part = bar.getComponent(i);
            int moved = i <= glue ? Math.min(i, glue - 1) * between : 0;
            part.setBounds(part.getX() + moved, 0, part.getWidth() - (i == glue ? moved : 0), bar.getHeight());
        }
    }

    private static int glueAt(Container bar) {
        List<Component> parts = List.of(bar.getComponents());
        return IntStream.range(0, parts.size()).filter(i -> parts.get(i) instanceof Box.Filler filler
                && filler.getMaximumSize().width > filler.getPreferredSize().width).findFirst().orElse(parts.size());
    }

    private int widthOfTheRest(Container bar) {
        Insets insets = bar.getInsets();
        return insets.left + insets.right + Arrays.stream(bar.getComponents())
                .filter(part -> part.isVisible() && part != tabs.strip() && part != notice)
                .mapToInt(part -> part.getPreferredSize().width).sum();
    }
}
