package com.evefarm.ui;

import org.junit.jupiter.api.Test;

import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SidebarTest {

    @Test
    void theFieldsAreUnderEachOtherAndTheListTakesTheRoomLeft() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            Sidebar sidebar = new Sidebar();
            JTextField from = new JTextField();
            JComboBox<String> quick = new JComboBox<>(new String[]{"1 Month", "1 Year"});
            sidebar.section("Dates");
            sidebar.field("From", from);
            sidebar.field("Quick date", quick);
            sidebar.section("Characters");
            JScrollPane list = sidebar.list(new JList<>(new String[]{"Ana"}), 1);
            sidebar.setSize(sidebar.getPreferredSize().width, 600);
            sidebar.doLayout();

            assertEquals(from.getX(), quick.getX());
            assertEquals(from.getWidth(), quick.getWidth());
            assertTrue(from.getY() < quick.getY() && quick.getY() < list.getY());
            assertTrue(list.getHeight() > 300);
            assertEquals("From", Arrays.stream(sidebar.getComponents()).filter(JLabel.class::isInstance)
                    .map(JLabel.class::cast).filter(label -> label.getLabelFor() == from).map(JLabel::getText)
                    .findFirst().orElseThrow());
            Component last = sidebar.getComponent(sidebar.getComponentCount() - 1);
            assertEquals(sidebar.getInsets().left, last.getX());
        });
    }
}
