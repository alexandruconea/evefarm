package com.evefarm.ui;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.ListCellRenderer;
import javax.swing.ListSelectionModel;
import javax.swing.ScrollPaneConstants;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Point;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;
import java.util.function.Consumer;

final class StarMapList extends JList<StarMapList.Entry> {

    record Entry(Color color, String name, String detail, String value, boolean alarming, int... systems) {

        Entry(Color color, String name, String detail, String value, int... systems) {
            this(color, name, detail, value, false, systems);
        }
    }

    private static final int ROW_PADDING = 4;
    private static final int WIDTH = 220;
    private static final int REMOVE_WIDTH = 30;

    private final Consumer<int[]> onRemoved;
    private int underPointer = -1;
    private boolean removing;

    StarMapList(Consumer<int[]> onChosen) {
        this(onChosen, null);
    }

    StarMapList(Consumer<int[]> onChosen, Consumer<int[]> onRemoved) {
        this.onRemoved = onRemoved;
        setCellRenderer(new Row());
        setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        setFocusable(false);
        Clicks.each(this, point -> isOnRemove(point) ? null : PointedRow.thingAt(this, point),
                entry -> onChosen.accept(entry.systems()));
        Clicks.each(this, point -> isOnRemove(point) ? PointedRow.thingAt(this, point) : null,
                entry -> onRemoved.accept(entry.systems()));
        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                pointAt(PointedRow.at(StarMapList.this, e.getPoint()), isOnRemove(e.getPoint()));
            }

            @Override
            public void mouseExited(MouseEvent e) {
                pointAt(-1, false);
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
        setFixedCellHeight(getFontMetrics(getFont()).getHeight() + 2 * ROW_PADDING);
    }

    private boolean isOnRemove(Point point) {
        return onRemoved != null && point.x >= getWidth() - REMOVE_WIDTH;
    }

    private void pointAt(int row, boolean onRemove) {
        if (row != underPointer || onRemove != removing) {
            underPointer = row;
            removing = onRemove;
            setCursor(row < 0 ? null : Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            repaint();
        }
    }

    @Override
    public String getToolTipText(MouseEvent e) {
        Entry entry = isOnRemove(e.getPoint()) ? PointedRow.thingAt(this, e.getPoint()) : null;
        return entry == null ? null : "Remove " + entry.name();
    }

    void show(List<Entry> entries) {
        setListData(entries.toArray(Entry[]::new));
    }

    @Override
    public Dimension getMaximumSize() {
        return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
    }

    @Override
    public boolean getScrollableTracksViewportWidth() {
        return true;
    }

    JScrollPane scrolling() {
        JScrollPane scroll = new JScrollPane(this, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setPreferredSize(new Dimension(WIDTH, 100));
        return scroll;
    }

    private final class Row extends JPanel implements ListCellRenderer<Entry> {

        private final JLabel name = new JLabel();
        private final JLabel detail = new JLabel();
        private final JLabel value = new JLabel();
        private final JLabel remove = new JLabel(FontAwesome.icon("xmark", this::removeColor, 13));
        private boolean pointed;

        private Row() {
            super(new BorderLayout(8, 0));
            setOpaque(false);
            setBorder(BorderFactory.createEmptyBorder(ROW_PADDING, 8, ROW_PADDING, 10));
            name.setIconTextGap(8);
            for (JLabel label : List.of(name, detail, value)) {
                label.putClientProperty("html.disable", Boolean.TRUE);
            }
            JPanel right = new JPanel(new BorderLayout(12, 0));
            right.setOpaque(false);
            right.add(value, BorderLayout.CENTER);
            if (onRemoved != null) {
                right.add(remove, BorderLayout.EAST);
            }
            add(name, BorderLayout.WEST);
            add(detail, BorderLayout.CENTER);
            add(right, BorderLayout.EAST);
        }

        private Color removeColor() {
            return pointed && removing ? UiColors.danger() : pointed ? name.getForeground() : UiColors.muted();
        }

        @Override
        public Component getListCellRendererComponent(JList<? extends Entry> list, Entry entry, int index,
                                                      boolean selected, boolean focused) {
            name.setIcon(Swatch.dot(entry.color()));
            name.setText(entry.name());
            detail.setText(entry.detail());
            value.setText(entry.value());
            for (JLabel label : List.of(name, detail, value)) {
                label.setFont(list.getFont());
            }
            pointed = index == underPointer;
            name.setForeground(list.getForeground());
            detail.setForeground(UiColors.muted());
            value.setForeground(entry.alarming() ? UiColors.danger() : name.getForeground());
            return this;
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            if (pointed) {
                Tile.paint(graphics, Tile.pointedInOpened(StarMapList.this), 0, 0, getWidth(), getHeight());
            }
        }
    }
}
