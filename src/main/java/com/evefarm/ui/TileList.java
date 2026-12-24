package com.evefarm.ui;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.ListModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.util.function.Consumer;
import java.util.function.Function;

final class TileList<T> extends JList<T> {

    record Look(Icon icon, String text, String detail) {

        Look(Icon icon, String text) {
            this(icon, text, "");
        }
    }

    record Check(String text, boolean checked, int indent, String toolTip) {
    }

    private static final int PADDING = 4;
    private static final int SIDE_PADDING = 8;
    private static final int GAP = 8;
    private static final String TOGGLE = "tickOrUntick";

    private TileList(ListModel<T> model) {
        super(model);
        PointedRow.install(this);
    }

    static <T> TileList<T> of(ListModel<T> model, Function<T, Look> look) {
        TileList<T> list = new TileList<>(model);
        JLabel name = new JLabel();
        JLabel detail = UiColors.mutedLabel("");
        name.setIconTextGap(GAP);
        name.putClientProperty("html.disable", Boolean.TRUE);
        detail.putClientProperty("html.disable", Boolean.TRUE);
        Row row = new Row(name);
        row.add(detail, BorderLayout.EAST);
        list.render(row, value -> {
            Look shown = look.apply(value);
            name.setIcon(shown.icon());
            name.setText(shown.text());
            name.setForeground(list.isEnabled() ? list.getForeground() : UiColors.muted());
            detail.setText(shown.detail());
        });
        return list;
    }

    static <T> TileList<T> ofChecks(ListModel<T> model, Function<T, Check> check, Consumer<T> toggle) {
        TileList<T> list = new TileList<>(model);
        JCheckBox box = new JCheckBox();
        box.setOpaque(false);
        box.putClientProperty("html.disable", Boolean.TRUE);
        Row row = new Row(box);
        list.render(row, value -> {
            Check shown = check.apply(value);
            box.setText(shown.text());
            box.setSelected(shown.checked());
            row.setBorder(BorderFactory.createEmptyBorder(1, SIDE_PADDING + shown.indent(), 1, SIDE_PADDING));
            row.setToolTipText(shown.toolTip());
        });
        list.toggleWith(toggle);
        return list;
    }

    private void toggleWith(Consumer<T> toggle) {
        Clicks.each(this, point -> PointedRow.thingAt(this, point), item -> toggle(item, toggle));
        getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_SPACE, 0), TOGGLE);
        getActionMap().put(TOGGLE, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (getSelectedValue() != null) {
                    toggle(getSelectedValue(), toggle);
                }
            }
        });
    }

    private void toggle(T item, Consumer<T> toggle) {
        toggle.accept(item);
        repaint();
    }

    private void render(Row row, Consumer<T> show) {
        setCellRenderer((list, value, index, selected, focused) -> {
            show.accept(value);
            row.tile = !isEnabled() ? null : selected ? Tile.chosen(this)
                    : index == PointedRow.of(this) ? Tile.pointed(this) : null;
            return row;
        });
    }

    @Override
    public boolean getScrollableTracksViewportWidth() {
        return true;
    }

    private static final class Row extends JPanel {

        private Color tile;

        private Row(JComponent main) {
            super(new BorderLayout(GAP, 0));
            setOpaque(false);
            setBorder(BorderFactory.createEmptyBorder(PADDING, SIDE_PADDING, PADDING, SIDE_PADDING));
            add(main, BorderLayout.CENTER);
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            if (tile != null) {
                Tile.paint(graphics, tile, 0, 1, getWidth(), getHeight() - 2);
            }
        }
    }
}
