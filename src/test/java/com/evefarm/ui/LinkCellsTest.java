package com.evefarm.ui;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import java.awt.Cursor;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class LinkCellsTest {

    private static final int ON_ICON = 8;
    private static final int ON_NAME = 60;
    private static final long AGENT = 3_008_416L;

    private final List<String> opened = new ArrayList<>();
    private JTable table;

    @BeforeEach
    void setUp() {
        table = table(new Object[][] {
                {new MapLink("Jita IV - Moon 4", AGENT), ZkillboardLink.system("Jita", 30_000_142L)},
                {new MapLink("Amarr VIII (Oris)", null), ZkillboardLink.system("Amarr", null)}});
        LinkCells.install(table, ZkillboardLink.class, Icons.ON_MAP, link -> opened.add(link.url()));
        MapLink.install(table, agent -> opened.add("agent " + agent));
    }

    private static JTable table(Object[][] cells) {
        JTable table = new JTable(new DefaultTableModel(cells, new Object[] {"Station", "System"}));
        table.setSize(400, 100);
        table.doLayout();
        return table;
    }

    private Rectangle place(int row, int column, int x) {
        Rectangle cell = table.getCellRect(row, column, false);
        return Mouse.at(cell.x + x, cell.y + 5);
    }

    private void click(int row, int column, int x) {
        Mouse.click(table, place(row, column, x), 1);
    }

    private void doubleClick(int row, int column, int x) {
        click(row, column, x);
        Mouse.click(table, place(row, column, x), 2);
    }

    @Test
    void onlyAClickOnTheIconOpensTheLink() {
        click(0, 1, ON_NAME);
        assertEquals(List.of(), opened);

        click(0, 1, ON_ICON);
        assertEquals(List.of("https://zkillboard.com/system/30000142/"), opened);
    }

    @Test
    void eachKindOfLinkInARowDoesItsOwnThing() {
        click(0, 0, ON_ICON);
        click(0, 1, ON_ICON);

        assertEquals(List.of("agent " + AGENT, "https://zkillboard.com/system/30000142/"), opened);
    }

    @Test
    void aCellWithoutAnIdLeadsNowhere() {
        click(1, 0, ON_ICON);
        click(1, 1, ON_ICON);
        doubleClick(1, 0, ON_NAME);

        assertEquals(List.of(), opened);
    }

    @Test
    void theIconSaysWhatItOpens() {
        Mouse.move(table, place(0, 0, ON_ICON));
        assertEquals("Show Jita IV - Moon 4 on the map", table.getToolTipText());
        assertEquals(Cursor.HAND_CURSOR, table.getCursor().getType());

        Mouse.move(table, place(0, 0, ON_NAME));
        assertNull(table.getToolTipText());
        assertEquals(Cursor.DEFAULT_CURSOR, table.getCursor().getType());
    }

    @Test
    void aDoubleClickAnywhereOnTheRowShowsTheAgentOnce() {
        doubleClick(0, 1, ON_NAME);
        assertEquals(List.of("agent " + AGENT), opened);

        doubleClick(0, 0, ON_ICON);
        assertEquals(List.of("agent " + AGENT, "agent " + AGENT), opened);
    }

    @Test
    void theAgentOfARowIsKnownAlsoWhenItsColumnIsHiddenAndTheRowsAreSorted() {
        table.setAutoCreateRowSorter(true);
        table.getRowSorter().toggleSortOrder(1);
        table.removeColumn(table.getColumnModel().getColumn(0));

        assertEquals("Amarr", table.getValueAt(0, 0).toString());
        assertEquals(AGENT, MapLink.ofRow(table, 1).orElseThrow().agentId());
        assertEquals(true, MapLink.ofRow(table, 0).isEmpty() && MapLink.ofRow(table, -1).isEmpty());
    }
}
