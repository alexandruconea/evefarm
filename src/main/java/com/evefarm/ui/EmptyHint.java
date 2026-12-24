package com.evefarm.ui;

import com.evefarm.util.Text;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.plaf.basic.BasicHTML;
import javax.swing.text.View;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.LayoutManager;
import java.util.function.BooleanSupplier;

final class EmptyHint extends JLabel {

    private static final int EDGE = 12;

    private EmptyHint() {
        super("", SwingConstants.CENTER);
        setForeground(UiColors.muted());
    }

    static EmptyHint in(JTable table) {
        return over(table, () -> table.getRowCount() == 0);
    }

    static EmptyHint in(JList<?> list) {
        return over(list, () -> list.getModel().getSize() == 0);
    }

    static EmptyHint in(JTable table, String text) {
        EmptyHint hint = in(table);
        hint.say(text);
        return hint;
    }

    static EmptyHint in(JList<?> list, String text) {
        EmptyHint hint = in(list);
        hint.say(text);
        return hint;
    }

    private static EmptyHint over(JComponent component, BooleanSupplier empty) {
        EmptyHint hint = new EmptyHint();
        component.setLayout(new OnlyWhenEmpty(hint, empty));
        component.add(hint);
        return hint;
    }

    void say(String text) {
        setText("<html><center>" + Text.escapeHtml(text).replace("\n", "<br>") + "</center></html>");
    }

    private Dimension sizeIn(int width) {
        Dimension size = getPreferredSize();
        if (size.width <= width || !(getClientProperty(BasicHTML.propertyKey) instanceof View wrapped)) {
            return size;
        }
        wrapped.setSize(width, 0);
        return new Dimension(width, (int) Math.ceil(wrapped.getPreferredSpan(View.Y_AXIS)));
    }

    private record OnlyWhenEmpty(EmptyHint hint, BooleanSupplier empty) implements LayoutManager {

        @Override
        public void layoutContainer(Container parent) {
            Dimension size = empty.getAsBoolean() ? hint.sizeIn(parent.getWidth() - 2 * EDGE) : new Dimension();
            hint.setBounds((parent.getWidth() - size.width) / 2, Math.max(0, (parent.getHeight() - size.height) / 2),
                    size.width, size.height);
        }

        @Override
        public void addLayoutComponent(String name, Component component) {
        }

        @Override
        public void removeLayoutComponent(Component component) {
        }

        @Override
        public Dimension preferredLayoutSize(Container parent) {
            return parent.getSize();
        }

        @Override
        public Dimension minimumLayoutSize(Container parent) {
            return new Dimension();
        }
    }
}
