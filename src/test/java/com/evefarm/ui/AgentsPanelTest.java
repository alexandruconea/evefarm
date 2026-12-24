package com.evefarm.ui;

import com.evefarm.AppContext;
import com.evefarm.db.Database;
import com.evefarm.db.MigrationRunner;
import com.evefarm.esi.EsiHttpClient;
import com.evefarm.esi.LoyaltyApi;
import com.evefarm.model.AgentRow;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedConstruction;

import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.stream.LongStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mockConstruction;

class AgentsPanelTest {

    private static final long LAST = 3_000_199L;

    private AppContext context;
    private AgentsPanel page;
    private JTable table;

    private static AgentRow agent(long id) {
        return new AgentRow(id, "Agent " + id, 1_000_035L, "Caldari Navy", 500_001L, "Caldari State", "Security",
                "BasicAgent", 4, false, 60_003_760L, "Jita IV - Moon 4", "Jita", 0.9, "Kimotoro", "The Forge",
                30_000_142L, 20_000_020L, 10_000_002L);
    }

    @BeforeEach
    void setUp() throws Exception {
        Database database = new Database(":memory:");
        MigrationRunner.run(database);
        try (MockedConstruction<EsiHttpClient> ignoredClient = mockConstruction(EsiHttpClient.class);
             MockedConstruction<LoyaltyApi> ignoredApi = mockConstruction(LoyaltyApi.class)) {
            context = new AppContext(database);
        }
        context.agentDao.replaceAll(LongStream.rangeClosed(3_000_000L, LAST).mapToObj(AgentsPanelTest::agent)
                .toList());
        SwingUtilities.invokeAndWait(() -> {
            page = new AgentsPanel(context, agent -> {
            });
            table = all(page, JTable.class).getFirst();
        });
        until(() -> table.getRowCount() == 200);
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

    private static void until(BooleanSupplier condition) throws Exception {
        Instant deadline = Instant.now().plusSeconds(10);
        boolean[] met = new boolean[1];
        while (!met[0] && Instant.now().isBefore(deadline)) {
            Thread.sleep(2);
            SwingUtilities.invokeAndWait(() -> met[0] = condition.getAsBoolean());
        }
        assertTrue(met[0]);
    }

    private String selected() {
        return Arrays.stream(table.getSelectedRows()).mapToObj(row -> table.getValueAt(row, 0).toString()).toList()
                .toString();
    }

    @Test
    void theAgentAskedForIsSelectedOnceTheListIsRead() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            page.onShown();
            page.reveal(LAST);
        });

        until(() -> table.getSelectedRowCount() > 0);

        assertEquals("[Agent 3000199]", selected());
        assertEquals(table.getColumnCount(), table.getSelectedColumnCount());
    }

    @Test
    void aSearchThatHidesTheAgentIsCleared() throws Exception {
        JTextField search = all(page, JTextField.class).getFirst();
        SwingUtilities.invokeAndWait(() -> search.setText("Agent 3000007"));
        assertEquals(1, table.getRowCount());

        SwingUtilities.invokeAndWait(() -> {
            page.onShown();
            page.reveal(LAST);
        });

        until(() -> table.getSelectedRowCount() > 0);
        assertEquals("[Agent 3000199]", selected());
        assertEquals("", search.getText());
    }

    @Test
    void aSearchThatShowsTheAgentIsKept() throws Exception {
        JTextField search = all(page, JTextField.class).getFirst();
        SwingUtilities.invokeAndWait(() -> {
            search.setText("30001");
            page.onShown();
            page.reveal(LAST);
        });

        until(() -> table.getSelectedRowCount() > 0);

        assertEquals("[Agent 3000199]", selected());
        assertEquals("30001", search.getText());
        assertEquals(100, table.getRowCount());
    }
}
