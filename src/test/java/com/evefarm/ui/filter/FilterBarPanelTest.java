package com.evefarm.ui.filter;

import com.evefarm.db.Database;
import com.evefarm.db.MigrationRunner;
import com.evefarm.db.dao.SavedFilterDao;
import com.evefarm.ui.Keys;
import com.evefarm.ui.filter.FilterCondition.Operator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.swing.JComboBox;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.RowFilter;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;
import java.awt.Component;
import java.awt.Container;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;

class FilterBarPanelTest {

    private static final List<String> COLUMNS = List.of("Item", "Category", "Location");
    private static final String SHIPS_OR_DRONES = """
            [{"enabled":true,"logicOp":"AND","column":"Category","operator":"EQUALS","value":"Ship"},
             {"enabled":true,"logicOp":"OR","column":"Category","operator":"EQUALS","value":"Drone"}]""";

    private final DefaultTableModel items = new DefaultTableModel(new Object[][]{
            {"Rifter", "Ship", "Jita"}, {"Warrior II", "Drone", "Jita"}, {"Hobgoblin II", "Drone", "Amarr"},
            {"Tritanium", "Material", "Jita"}}, COLUMNS.toArray());
    private final JTable table = new JTable(items);
    private final TableRowSorter<DefaultTableModel> sorter = new TableRowSorter<>(items);
    private SavedFilterDao saved;

    @BeforeEach
    void setUp() {
        Database database = new Database(":memory:");
        MigrationRunner.run(database);
        saved = new SavedFilterDao(database);
    }

    private FilterBarPanel bar() {
        return new FilterBarPanel("assets", COLUMNS, table, sorter, saved);
    }

    private List<Object> shown(FilterBarPanel bar) {
        sorter.setRowFilter(bar.buildRowFilter());
        List<Object> names = new ArrayList<>();
        for (int row = 0; row < sorter.getViewRowCount(); row++) {
            names.add(items.getValueAt(sorter.convertRowIndexToModel(row), 0));
        }
        return names;
    }

    private static <T extends Component> List<T> all(Container container, Class<T> type) {
        List<T> found = new ArrayList<>();
        for (Component component : container.getComponents()) {
            if (type.isInstance(component)) {
                found.add(type.cast(component));
            } else if (component instanceof Container inner) {
                found.addAll(all(inner, type));
            }
        }
        return found;
    }

    private static JTextField searchField(Container container) {
        return all(container, JTextField.class).getFirst();
    }

    private static String completed(JTextField field, String typed) throws Exception {
        SwingUtilities.invokeAndWait(() -> field.setText(""));
        Keys.type(field, typed);
        Keys.press(field, KeyEvent.VK_TAB);
        return field.getText();
    }

    private static String completedFilter(FilterBarPanel bar, String column, Operator operator, String typed)
            throws Exception {
        JComboBox<?> columns = all(bar, JComboBox.class).get(1);
        JComboBox<?> operators = all(bar, JComboBox.class).get(2);
        SwingUtilities.invokeAndWait(() -> {
            columns.setSelectedItem(column);
            operators.setSelectedItem(operator);
        });
        return completed(all(bar, JTextField.class).getLast(), typed);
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
    void theSearchCompletesWhatIsWrittenInTheTable() throws Exception {
        JTextField search = searchField(bar());

        assertEquals("Rifter", completed(search, "R"));
        assertEquals("rifter", completed(search, "ri"));
        assertEquals("jita", completed(search, "ji"));
        assertEquals("hobgoblin II", completed(search, "hob"));
        assertEquals("nothing like it", completed(search, "nothing like it"));
    }

    @Test
    void theSearchPrefersTheNameFoundInMostRows() throws Exception {
        items.addRow(new Object[]{"Draugur", "Ship", "Amarr"});
        items.addRow(new Object[]{"Dread Guristas Launcher", "Module", "Amarr"});
        items.addRow(new Object[]{"Dread Guristas Launcher", "Module", "Jita"});
        items.addRow(new Object[]{"Dread Guristas Launcher", "Module", "Jita"});

        assertEquals("Dread Guristas Launcher", completed(searchField(bar()), "Dr"));
        assertEquals("Launcher", completed(searchField(bar()), "Laun"));
    }

    @Test
    void aTextTooLongToReadInTheFieldIsNotOffered() throws Exception {
        items.addRow(new Object[]{"Quafe " + "and Quafe ".repeat(10), "Notes", "Jita"});

        assertEquals("Quaf", completed(searchField(bar()), "Quaf"));
    }

    @Test
    void amountsAndDatesAreNotCompleted() throws Exception {
        items.addRow(new Object[]{"1,250,000", "2026-12-23 18:24", "14:32"});
        items.addRow(new Object[]{"1MN Afterburner II", "Module", "Jita"});

        assertEquals("1,", completed(searchField(bar()), "1,"));
        assertEquals("2026", completed(searchField(bar()), "2026"));
        assertEquals("14", completed(searchField(bar()), "14"));
        assertEquals("1MN Afterburner II", completed(searchField(bar()), "1M"));
    }

    @Test
    void onlyTheColumnsAndRowsInSightAreCompleted() throws Exception {
        table.removeColumn(table.getColumn("Location"));
        sorter.setRowFilter(RowFilter.notFilter(RowFilter.regexFilter("Rifter")));

        assertEquals("ji", completed(searchField(bar()), "ji"));
        assertEquals("ri", completed(searchField(bar()), "ri"));
        assertEquals("tritanium", completed(searchField(bar()), "tri"));
    }

    @Test
    void aFilterCompletesTheValuesOfItsColumn() throws Exception {
        FilterBarPanel bar = bar();

        assertEquals("drone", completedFilter(bar, "Category", Operator.EQUALS, "dr"));
        assertEquals("tr", completedFilter(bar, "Category", Operator.EQUALS, "tr"));
        assertEquals("tritanium", completedFilter(bar, FilterCondition.ALL_COLUMNS, Operator.CONTAINS, "tr"));
        assertEquals("tritanium", completedFilter(bar, "Item", Operator.NOT_EQUALS, "tr"));
    }

    @Test
    void aFilterCompletesOnlyWhatItCanFind() throws Exception {
        FilterBarPanel bar = bar();
        items.addRow(new Object[]{"Caracal Navy Issue", "Ship", "Jita"});

        assertEquals("navy Issue", completedFilter(bar, "Item", Operator.CONTAINS, "navy"));
        assertEquals("navy", completedFilter(bar, "Item", Operator.STARTS_WITH, "navy"));
        assertEquals("caracal Navy Issue", completedFilter(bar, "Item", Operator.STARTS_WITH, "car"));
        assertEquals("car", completedFilter(bar, "Item", Operator.ENDS_WITH, "car"));
        assertEquals("car", completedFilter(bar, "Item", Operator.GREATER_THAN, "car"));
    }

    @Test
    void aFilterThatIsLoadedIsLeftAsItWasSaved() throws Exception {
        FilterBarPanel bar = bar();
        SwingUtilities.invokeAndWait(() -> assertDoesNotThrow(() -> bar.load("""
                {"search":"Rif","conditions":[]}""")));

        Keys.press(searchField(bar), KeyEvent.VK_TAB);

        assertEquals("Rif", searchField(bar).getText());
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
