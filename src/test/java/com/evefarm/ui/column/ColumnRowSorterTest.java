package com.evefarm.ui.column;

import org.junit.jupiter.api.Test;

import javax.swing.Icon;
import javax.swing.RowFilter;
import javax.swing.RowSorter.SortKey;
import javax.swing.SortOrder;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ColumnRowSorterTest {

    private record Ore(String name, String volume, long quantity) {
    }

    private static final Ore VELDSPAR = new Ore("Veldspar", "1,200.00 m3", 12_000);
    private static final Ore SCORDITE = new Ore("scordite", "90.00 m3", 600);
    private static final Ore ARKONOR = new Ore("Arkonor", "", 7_500);

    private final AtomicInteger volumesRead = new AtomicInteger();
    private final ColumnTableModel<Ore> ores = new ColumnTableModel<>(List.of(
            new ColumnDef<>("name", "Name", String.class, Ore::name, "The ore"),
            new ColumnDef<>("volume", "Volume", String.class, ore -> {
                volumesRead.incrementAndGet();
                return ore.volume();
            }, "All of it"),
            new ColumnDef<>("quantity", "Quantity", Count.class, ore -> new Count(ore.quantity()), "How many"),
            new ColumnDef<>("picture", "Picture", Icon.class, ore -> null, "How it looks")));
    private final ColumnRowSorter<ColumnTableModel<Ore>> sorter = new ColumnRowSorter<>(ores);

    private List<String> shown() {
        return IntStream.range(0, sorter.getViewRowCount()).map(sorter::convertRowIndexToModel)
                .mapToObj(row -> ores.rowAt(row).name()).toList();
    }

    private void show(Ore... rows) {
        ores.setRows(List.of(rows));
        sorter.allRowsChanged();
    }

    @Test
    void everyColumnSortsByWhatItsCellsMean() {
        show(VELDSPAR, SCORDITE, ARKONOR);

        sorter.toggleSortOrder(0);
        assertEquals(List.of("Arkonor", "scordite", "Veldspar"), shown());
        sorter.toggleSortOrder(1);
        assertEquals(List.of("Arkonor", "scordite", "Veldspar"), shown(), "no volume first, then the smallest");
        sorter.toggleSortOrder(1);
        assertEquals(List.of("Veldspar", "scordite", "Arkonor"), shown());
        sorter.toggleSortOrder(2);
        assertEquals(List.of("scordite", "Arkonor", "Veldspar"), shown());
        assertFalse(sorter.isSortable(3), "a picture has no order");
    }

    @Test
    void aSortReadsEveryCellOnce() {
        Ore[] many = IntStream.range(0, 500).mapToObj(i -> new Ore("Ore " + i, (i * 37 % 500) + ".00 m3", i))
                .toArray(Ore[]::new);
        show(many);

        sorter.toggleSortOrder(1);
        assertEquals(500, volumesRead.getAndSet(0));
        sorter.toggleSortOrder(1);
        assertEquals(500, volumesRead.getAndSet(0), "the other way round");
        sorter.toggleSortOrder(0);
        assertEquals("Ore 0", shown().getFirst());
        assertTrue(volumesRead.get() <= 500, "only for ores of the same name");
    }

    @Test
    void newRowsAndFiltersSeeTheCellsAsTheyAreNow() {
        show(VELDSPAR, SCORDITE);
        sorter.setSortKeys(List.of(new SortKey(1, SortOrder.ASCENDING)));
        assertEquals(List.of("scordite", "Veldspar"), shown());

        show(new Ore("Veldspar", "3.00 m3", 1), SCORDITE, ARKONOR);
        assertEquals(List.of("Arkonor", "Veldspar", "scordite"), shown());

        sorter.setRowFilter(RowFilter.regexFilter("m3$", 1));
        assertEquals(List.of("Veldspar", "scordite"), shown());
        sorter.setSortKeys(null);
        assertEquals(List.of("Veldspar", "scordite"), shown());
    }

    @Test
    void aCountIsWrittenWithSeparators() {
        assertEquals("1,234,567", new Count(1_234_567).toString());
        assertEquals(1_234_567, CellNumber.of(new Count(1_234_567)).value());
    }
}
