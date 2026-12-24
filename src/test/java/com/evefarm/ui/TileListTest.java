package com.evefarm.ui;

import org.junit.jupiter.api.Test;

import javax.swing.DefaultListModel;
import javax.swing.JLabel;
import javax.swing.JScrollPane;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TileListTest {

    private static DefaultListModel<String> names(String... names) {
        DefaultListModel<String> model = new DefaultListModel<>();
        List.of(names).forEach(model::addElement);
        return model;
    }

    private static Container row(TileList<String> list, int index) {
        return (Container) list.getCellRenderer().getListCellRendererComponent(list,
                list.getModel().getElementAt(index), index, list.isSelectedIndex(index), false);
    }

    private static Color middleOf(TileList<String> list, int index) {
        Component row = row(list, index);
        row.setSize(200, 24);
        BufferedImage image = new BufferedImage(200, 24, BufferedImage.TYPE_INT_ARGB);
        row.paint(image.createGraphics());
        return new Color(image.getRGB(150, 12), true);
    }

    private static void sized(TileList<String> list) {
        list.setSize(200, 300);
        list.doLayout();
    }

    @Test
    void theChosenRowAndTheOneUnderThePointerAreTiles() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            TileList<String> list = TileList.of(names("Ana", "Boris", "Chen"), name -> new TileList.Look(null, name));
            sized(list);
            list.setSelectedIndex(0);
            Mouse.move(list, list.getCellBounds(1, 1));

            assertEquals(Tile.chosen(list), middleOf(list, 0));
            assertEquals(Tile.pointed(list), middleOf(list, 1));
            assertEquals(0, middleOf(list, 2).getAlpha());

            list.setEnabled(false);
            assertEquals(0, middleOf(list, 0).getAlpha());
        });
    }

    @Test
    void theNameIsAtTheLeftAndTheDetailAtTheRight() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            TileList<String> list = TileList.of(names("<html>Ana"), name -> new TileList.Look(null, name, "3 runs"));
            Container row = row(list, 0);
            row.setSize(200, 24);
            row.doLayout();

            JLabel name = (JLabel) row.getComponent(0);
            JLabel detail = (JLabel) row.getComponent(1);
            assertEquals(List.of("<html>Ana", "3 runs"), List.of(name.getText(), detail.getText()));
            assertTrue(name.getX() < detail.getX());
            assertEquals(Boolean.TRUE, name.getClientProperty("html.disable"), "a name is never read as a page");
        });
    }

    @Test
    void aLongNameNeverMakesTheListWiderThanItsPlace() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            TileList<String> list = TileList.of(names("A".repeat(200)), name -> new TileList.Look(null, name));
            JScrollPane scroll = new JScrollPane(list);
            scroll.setSize(200, 100);
            scroll.doLayout();
            scroll.getViewport().doLayout();

            assertEquals(scroll.getViewport().getWidth(), list.getWidth());
        });
    }

    @Test
    void aClickOrSpaceTicksTheRow() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            List<String> toggled = new ArrayList<>();
            TileList<String> list = TileList.ofChecks(names("Assets", "Journal"),
                    name -> new TileList.Check(name, toggled.contains(name), 0, null), toggled::add);
            sized(list);

            Mouse.click(list, list.getCellBounds(1, 1), 1);
            Mouse.click(list, new Rectangle(10, 280, 10, 10), 1);
            assertEquals(List.of("Journal"), toggled);

            press(list, "SPACE");
            assertEquals(List.of("Journal"), toggled, "no row is chosen yet");
            list.setSelectedIndex(0);
            press(list, "SPACE");
            assertEquals(List.of("Journal", "Assets"), toggled);
        });
    }

    private static void press(TileList<String> list, String key) {
        Object action = list.getInputMap().get(KeyStroke.getKeyStroke(key));
        list.getActionMap().get(action).actionPerformed(new ActionEvent(list, ActionEvent.ACTION_PERFORMED, key));
    }
}
