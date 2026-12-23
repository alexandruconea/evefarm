package com.evefarm.ui.filter;

import com.evefarm.db.Database;
import com.evefarm.db.MigrationRunner;
import com.evefarm.db.dao.SavedFilterDao;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;
import java.awt.Component;
import java.awt.Container;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FilterBarPanelTest {

    private static final List<String> COLUMNS = List.of("Item", "Category", "Location");
    private static final String SHIPS_OR_DRONES = """
            [{"enabled":true,"logicOp":"AND","column":"Category","operator":"EQUALS","value":"Ship"},
             {"enabled":true,"logicOp":"OR","column":"Category","operator":"EQUALS","value":"Drone"}]""";

    private final DefaultTableModel items = new DefaultTableModel(new Object[][]{
            {"Rifter", "Ship", "Jita"}, {"Warrior II", "Drone", "Jita"}, {"Hobgoblin II", "Drone", "Amarr"},
            {"Tritanium", "Material", "Jita"}}, COLUMNS.toArray());
    private SavedFilterDao saved;

    @BeforeEach
    void setUp() {
        Database database = new Database(":memory:");
        MigrationRunner.run(database);
        saved = new SavedFilterDao(database);
    }

    private FilterBarPanel bar() {
        return new FilterBarPanel("assets", COLUMNS, saved);
    }

    private List<Object> shown(FilterBarPanel bar) {
        TableRowSorter<DefaultTableModel> sorter = new TableRowSorter<>(items);
        sorter.setRowFilter(bar.buildRowFilter());
        List<Object> names = new ArrayList<>();
        for (int row = 0; row < sorter.getViewRowCount(); row++) {
            names.add(items.getValueAt(sorter.convertRowIndexToModel(row), 0));
        }
        return names;
    }

    private static JTextField searchField(Container container) {
        for (Component component : container.getComponents()) {
            if (component instanceof JTextField field) {
                return field;
            }
            if (component instanceof Container inner) {
                JTextField field = searchField(inner);
                if (field != null) {
                    return field;
                }
            }
        }
        return null;
    }

    @Test
    void aSavedFilterShowsTheSameRowsWhenItIsLoaded() throws Exception {
        FilterBarPanel bar = bar();
        bar.load(SHIPS_OR_DRONES);
        searchField(bar).setText("Jita");
        assertEquals(List.of("Rifter", "Warrior II"), shown(bar));

        FilterBarPanel reopened = bar();
        reopened.load(bar.toJson());

        assertEquals(List.of("Rifter", "Warrior II"), shown(reopened));
        assertEquals("Jita", searchField(reopened).getText());
    }

    @Test
    void filtersSavedBeforeTheSearchHadItsOwnPlaceStillLoad() throws Exception {
        FilterBarPanel bar = bar();
        searchField(bar).setText("Amarr");

        bar.load(SHIPS_OR_DRONES);

        assertEquals("", searchField(bar).getText());
        assertEquals(List.of("Rifter", "Warrior II", "Hobgoblin II"), shown(bar));
    }
}
