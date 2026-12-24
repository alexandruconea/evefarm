package com.evefarm.ui;

import com.evefarm.ui.ChainTableModel.Input;
import com.evefarm.ui.ChainTableModel.Job;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.swing.Action;
import javax.swing.JComponent;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.time.Duration;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ChainTableTest {

    private static final Job FUEL = new Job("Step 2 · 14m", 4312, "Oxygen Fuel Block", "Manufacturing", 2, 80, 70, 0,
            10, Duration.ofMinutes(14), List.of(new Input(44, "Enriched Uranium", 8, "Bought"),
            new Input(3683, "Oxygen", 40, "Bought")));
    private static final Job CHROMIDE = new Job("Step 3 · 9h 36m", 16654, "Titanium Chromide", "Reaction", 4, 800,
            700, 0, 100, Duration.ofHours(9), List.of(new Input(4312, "Oxygen Fuel Block", 20, "Step 2")));

    private final ChainTableModel chain = new ChainTableModel();
    private ChainTable table;

    @BeforeEach
    void setUp() throws Exception {
        onScreen(() -> {
            table = new ChainTable(chain);
            TableStyler.style(table);
            table.showAsCards();
            chain.setJobs(List.of(FUEL, CHROMIDE));
            table.setSize(900, 400);
            table.doLayout();
        });
    }

    private static void onScreen(Runnable action) throws Exception {
        SwingUtilities.invokeAndWait(action);
    }

    private Rectangle cell(int row) {
        return table.getCellRect(row, 1, true);
    }

    private List<String> items() {
        return IntStream.range(0, table.getRowCount()).mapToObj(row -> table.getValueAt(row, 1).toString()).toList();
    }

    @Test
    void aClickOnAJobOpensItAndAnotherOneClosesIt() throws Exception {
        onScreen(() -> {
            Mouse.click(table, cell(0), 1);
            assertEquals(List.of("Oxygen Fuel Block", "Enriched Uranium", "Oxygen", "Titanium Chromide"), items());
            assertEquals(-1, table.getSelectedRow(), "nothing is left highlighted");
            assertEquals(0, table.getSelectionModel().getLeadSelectionIndex(), "the keyboard goes on from here");

            Mouse.click(table, cell(0), 1);
            assertEquals(List.of("Oxygen Fuel Block", "Titanium Chromide"), items());
        });
    }

    @Test
    void aDoubleClickLeavesTheJobOpen() throws Exception {
        onScreen(() -> {
            Mouse.click(table, cell(1), 1);
            Mouse.click(table, cell(1), 2);

            assertEquals(3, table.getRowCount());
        });
    }

    @Test
    void aClickThatSlipsIntoTheNextColumnIsStillAClick() throws Exception {
        onScreen(() -> {
            Mouse.press(table, cell(0), 1);
            Mouse.release(table, table.getCellRect(0, 2, true), 0);

            assertEquals(4, table.getRowCount());
        });
    }

    @Test
    void whatAJobUsesAndADragOverSeveralRowsOnlySelect() throws Exception {
        onScreen(() -> {
            Mouse.click(table, cell(0), 1);

            Mouse.click(table, cell(1), 1);
            Mouse.press(table, cell(3), 1);
            Mouse.release(table, cell(0), 1);

            assertEquals(4, table.getRowCount());
        });
    }

    @Test
    void theSpaceKeyOpensAndClosesTheJobTheKeyboardIsOn() throws Exception {
        onScreen(() -> {
            table.changeSelection(1, 1, false, false);
            Object name = table.getInputMap(JComponent.WHEN_FOCUSED).get(KeyStroke.getKeyStroke(KeyEvent.VK_SPACE, 0));
            Action space = table.getActionMap().get(name);

            space.actionPerformed(new ActionEvent(table, 0, null));
            assertEquals(List.of("Oxygen Fuel Block", "Titanium Chromide", "Oxygen Fuel Block"), items());

            table.changeSelection(2, 1, false, false);
            space.actionPerformed(new ActionEvent(table, 0, null));
            assertEquals(List.of("Oxygen Fuel Block", "Titanium Chromide"), items());
            assertEquals(1, table.getSelectionModel().getLeadSelectionIndex());
        });
    }

    @Test
    void anOpenJobSitsOnOneCardWithWhatItUses() throws Exception {
        onScreen(() -> {
            Mouse.click(table, cell(0), 1);

            BufferedImage picture = new BufferedImage(900, 400, BufferedImage.TYPE_INT_RGB);
            Graphics2D g2 = picture.createGraphics();
            g2.setClip(0, 0, 900, 400);
            table.paint(g2);
            g2.dispose();

            for (int row = 0; row < 3; row++) {
                assertEquals(Tile.opened(table).getRGB(), picture.getRGB(6, middle(row)), "row " + row);
            }
            assertEquals(table.getBackground().getRGB(), picture.getRGB(6, middle(3)), "a closed job has no card");
        });
    }

    private int middle(int row) {
        return (int) cell(row).getCenterY();
    }
}
