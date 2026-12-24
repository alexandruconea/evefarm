package com.evefarm.ui;

import com.evefarm.AppContext;
import com.evefarm.db.Database;
import com.evefarm.db.MigrationRunner;
import com.evefarm.esi.EsiHttpClient;
import com.evefarm.esi.LoyaltyApi;
import com.evefarm.ui.column.ColumnDef;
import com.evefarm.ui.column.ColumnTableModel;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedConstruction;

import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.JViewport;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.Rectangle;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mockConstruction;

class FilteredTableTest {

    private static final String NO_CONTRACTS = "No contracts yet. Update downloads them.";

    private final JTable table = new JTable();
    private final JPanel filters = new JPanel();
    private FilteredTable<String> filtered;

    @BeforeEach
    void setUp() throws Exception {
        AppContext context = context();
        SwingUtilities.invokeAndWait(() -> filtered = new FilteredTable<>(context, "test", new ColumnTableModel<>(
                List.of(new ColumnDef<>("name", "Name", String.class, name -> name, "The name"))), table, filters));
    }

    private static AppContext context() throws Exception {
        Database database = new Database(":memory:");
        MigrationRunner.run(database);
        try (MockedConstruction<EsiHttpClient> ignoredClient = mockConstruction(EsiHttpClient.class);
             MockedConstruction<LoyaltyApi> ignoredApi = mockConstruction(LoyaltyApi.class)) {
            return new AppContext(database);
        }
    }

    private static Stream<Component> all(Component component) {
        return component instanceof Container container ? Stream.concat(Stream.of(component),
                Arrays.stream(container.getComponents()).flatMap(FilteredTableTest::all)) : Stream.of(component);
    }

    private void search(String text) {
        all(filters).filter(JTextField.class::isInstance).map(JTextField.class::cast).findFirst().orElseThrow()
                .setText(text);
    }

    private String hint() {
        table.setSize(800, 400);
        table.doLayout();
        JLabel hint = Arrays.stream(table.getComponents()).filter(EmptyHint.class::isInstance).map(JLabel.class::cast)
                .findFirst().orElseThrow();
        return hint.getWidth() == 0 ? "" : hint.getText().replaceAll("<[^>]+>", "");
    }

    @Test
    void anEmptyTableSaysWhetherItHasNothingOrTheSearchHidesEverything() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            filtered.setEmptyText(NO_CONTRACTS);

            filtered.showRows(List.of());
            assertEquals(NO_CONTRACTS, hint());

            filtered.showRows(List.of("Courier to Jita", "Rifter"));
            assertEquals("", hint());

            search("Amarr");
            assertEquals(FilteredTable.NOTHING_MATCHES, hint());

            search("jita");
            assertEquals("", hint());
            assertEquals(List.of("Courier to Jita"), filtered.visibleRows());
            assertTrue(all(filters).anyMatch(part -> part instanceof JLabel label
                    && "Showing 1 of 2".equals(label.getText())));
        });
    }

    @Test
    void aSearchShowsWhatItFoundFromTheTopAndNewRowsLeaveTheListWhereItWas() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JViewport view = scrolled(200);
            int position = view.getViewPosition().y;
            assertTrue(position > 0);

            filtered.showRows(manyShips());
            assertEquals(position, view.getViewPosition().y);

            search("rifter");
            assertEquals(0, view.getViewPosition().y);
        });
    }

    @Test
    void aRowPointedOutSitsInTheMiddle() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JViewport view = scrolled(200);

            assertTrue(filtered.reveal("Rifter 100"::equals));

            assertEquals(100, table.getSelectedRow());
            assertEquals(table.getCellRect(100, 0, true).getCenterY(), view.getViewRect().getCenterY(), 1);
            assertFalse(filtered.reveal("Punisher"::equals));
        });
    }

    private JViewport scrolled(int height) {
        filtered.showRows(manyShips());
        JViewport view = new JViewport();
        view.setView(table);
        view.setSize(300, height);
        table.setSize(300, table.getPreferredSize().height);
        table.scrollRectToVisible(new Rectangle(0, 2_000, 1, 1));
        return view;
    }

    private static List<String> manyShips() {
        return IntStream.range(0, 200).mapToObj(i -> "Rifter " + i).toList();
    }

    @Test
    void theColumnsStayAsWideAsAllTheRowsNeedDuringASearch() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            filtered.showRows(List.of("Rifter", "Republic Fleet Firetail with a very long name"));
            int width = table.getColumnModel().getColumn(0).getPreferredWidth();

            search("rifter");
            filtered.showRows(List.of("Rifter", "Republic Fleet Firetail with a very long name"));

            assertEquals(width, table.getColumnModel().getColumn(0).getPreferredWidth());
        });
    }
}
