package com.evefarm.ui;

import com.evefarm.model.AssetRow;
import com.evefarm.model.AssetRow.Place;
import org.junit.jupiter.api.Test;

import javax.swing.RowFilter;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AssetCardsTest {

    private static final Place JITA = new Place(60003760L, "Jita IV - Moon 4", 1531L);
    private static final Place HOME = new Place(1_035_466_617_946L, "Home Fortizar", 35833L);
    private static final Place SPACE = new Place(30000142L, "Jita", null);
    private static final AssetRow RIFTER = asset(1, "Rifter", 2, HOME, 27_289, 500_000);
    private static final AssetRow TRITANIUM = asset(2, "Tritanium", 1_000, JITA, 0.01, 5);
    private static final AssetRow PLEX = asset(3, "PLEX", 1, JITA, 0.01, 5_000_000);
    private static final AssetRow BOX = asset(4, "Station Container", 1, SPACE, 10_000, 100_000);

    private final AssetsTableModel assets = new AssetsTableModel();
    private final AssetCards cards = new AssetCards(assets);

    private static AssetRow asset(long itemId, String name, long quantity, Place place, double volume, double price) {
        return new AssetRow(itemId, 90_000_001L, "Hauler", (int) itemId, name, "Group", "Category", quantity, place,
                null, "Hangar", false, volume, price, price * quantity, false);
    }

    private int column(String key) {
        return assets.columns().stream().map(column -> column.key()).toList().indexOf(key);
    }

    private Object cell(int row, String key) {
        return cards.getValueAt(row, column(key));
    }

    private List<String> rows() {
        return cards.rows().stream().map(line -> line.asset() == null
                ? line.station().place().name() + " " + line.station().assets().size()
                : "- " + line.asset().typeName()).toList();
    }

    private void search(String text) {
        cards.assets().setRowFilter(text.isEmpty() ? null : RowFilter.regexFilter(text, column("item")));
    }

    private void showAll() {
        assets.setRows(List.of(RIFTER, TRITANIUM, PLEX, BOX));
    }

    @Test
    void theAssetsOfAStationSitUnderItAndTheMostValuableStationComesFirst() {
        showAll();

        assertEquals(List.of("Jita IV - Moon 4 2", "Home Fortizar 1", "Jita 1"), rows());

        cards.toggle(0);

        assertEquals(List.of("Jita IV - Moon 4 2", "- Tritanium", "- PLEX", "Home Fortizar 1", "Jita 1"), rows());
        assertEquals("Tritanium", cell(1, "item").toString());
        assertEquals("1,000", cell(1, "qty").toString());
        assertEquals("10.00 m3", cell(1, "totalVolume"));

        cards.toggle(0);

        assertEquals(3, cards.getRowCount());
    }

    @Test
    void aStationAddsUpOnlyWhatCanBeAddedUp() {
        showAll();

        assertEquals("5,005,000.00", cell(0, "totalValue").toString());
        assertEquals("10.01 m3", cell(0, "totalVolume"));
        assertEquals("54,578.00 m3", cell(1, "totalVolume"));
        assertEquals("", cell(0, "qty"));
        assertEquals("", cell(0, "unitPrice"));
        assertEquals("", cell(0, "item"));
    }

    @Test
    void aSearchOpensTheStationsItFindsSomethingInAndCountsOnlyThat() {
        showAll();

        search("i");

        assertEquals(List.of("Home Fortizar 1", "- Rifter", "Jita 1", "- Station Container", "Jita IV - Moon 4 1",
                "- Tritanium"), rows());
        assertEquals("5,000.00", cell(4, "totalValue").toString(), "without the PLEX");
        assertTrue(cards.isSearching());

        search("");

        assertEquals(List.of("Jita IV - Moon 4 2", "Home Fortizar 1", "Jita 1"), rows(), "closed as they were");
        assertFalse(cards.isSearching());
    }

    @Test
    void aStationClosedDuringASearchStaysClosedUntilTheSearchIsOver() {
        showAll();
        cards.toggle(1);
        search("i");

        cards.toggle(0);
        assertEquals(List.of("Home Fortizar 1", "Jita 1", "- Station Container", "Jita IV - Moon 4 1", "- Tritanium"),
                rows());
        search("ta");
        assertEquals(List.of("Jita 1", "- Station Container", "Jita IV - Moon 4 1", "- Tritanium"), rows());
        search("i");
        assertFalse(cards.isOpen(0));

        search("");
        assertEquals(List.of("Jita IV - Moon 4 2", "Home Fortizar 1", "- Rifter", "Jita 1"), rows());
        search("i");
        assertTrue(cards.isOpen(0), "a new search opens it again");
    }

    @Test
    void theHeaderSortsWhatIsInTheStationsAndTheStationsByTheirSums() {
        showAll();
        cards.toggle(0);

        cards.headerSorter().toggleSortOrder(column("item"));
        assertEquals(List.of("Jita IV - Moon 4 2", "- PLEX", "- Tritanium", "Home Fortizar 1", "Jita 1"), rows(),
                "the stations keep their order");

        cards.headerSorter().toggleSortOrder(column("totalVolume"));
        assertEquals(List.of("Jita IV - Moon 4 2", "- PLEX", "- Tritanium", "Jita 1", "Home Fortizar 1"), rows());

        cards.headerSorter().toggleSortOrder(column("totalVolume"));
        assertEquals(List.of("Home Fortizar 1", "Jita 1", "Jita IV - Moon 4 2", "- Tritanium", "- PLEX"), rows());

        cards.headerSorter().toggleSortOrder(column("totalValue"));
        assertEquals(List.of("Jita 1", "Home Fortizar 1", "Jita IV - Moon 4 2", "- Tritanium", "- PLEX"), rows());

        cards.headerSorter().toggleSortOrder(column("location"));
        assertEquals(List.of("Home Fortizar 1", "Jita 1", "Jita IV - Moon 4 2", "- Tritanium", "- PLEX"), rows());
    }

    @Test
    void openStationsStayOpenWhenTheAssetsAreReadAgain() {
        showAll();
        cards.toggle(1);
        cards.headerSorter().toggleSortOrder(column("item"));

        assets.setRows(List.of(TRITANIUM, RIFTER));

        assertEquals(List.of("Home Fortizar 1", "- Rifter", "Jita IV - Moon 4 1"), rows());
        assertEquals(2, cards.stations().size());
    }

    @Test
    void theOnlyStationIsOpenFromTheStart() {
        assets.setRows(List.of(TRITANIUM, PLEX));
        assertEquals(List.of("Jita IV - Moon 4 2", "- Tritanium", "- PLEX"), rows());

        cards.toggle(0);
        assets.setRows(List.of(TRITANIUM));

        assertEquals(List.of("Jita IV - Moon 4 1"), rows(), "closed by hand");
    }

    @Test
    void allTheStationsOpenAndCloseAtOnce() {
        showAll();

        cards.setAllOpen(true);
        assertEquals(7, cards.getRowCount());
        cards.setAllOpen(false);
        assertEquals(3, cards.getRowCount());
        assertEquals(3, cards.stations().size());
    }

    @Test
    void noAssetsMeansNoStations() {
        showAll();

        assets.setRows(List.of());

        assertEquals(0, cards.getRowCount());
        assertEquals(List.of(), cards.stations());
    }
}
