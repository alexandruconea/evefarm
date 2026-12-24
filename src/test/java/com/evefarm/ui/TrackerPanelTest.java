package com.evefarm.ui;

import com.evefarm.AppContext;
import com.evefarm.db.Database;
import com.evefarm.db.MigrationRunner;
import com.evefarm.esi.EsiHttpClient;
import com.evefarm.esi.LoyaltyApi;
import org.jfree.chart.axis.DateAxis;
import org.jfree.chart.axis.TickUnits;
import org.junit.jupiter.api.Test;
import org.mockito.MockedConstruction;

import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mockConstruction;

class TrackerPanelTest {

    private static final long OCTOBER = Instant.parse("2026-10-15T12:00:00Z").toEpochMilli();

    private static ChartView chartIn(Container parent) {
        for (Component child : parent.getComponents()) {
            ChartView found = child instanceof ChartView chart ? chart
                    : child instanceof Container container ? chartIn(container) : null;
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    @Test
    void theMonthsAreInEnglishOnEverySystem() throws Exception {
        Database database = new Database(":memory:");
        MigrationRunner.run(database);
        List<String> dates = new ArrayList<>();
        Locale system = Locale.getDefault();
        try (MockedConstruction<EsiHttpClient> ignoredClient = mockConstruction(EsiHttpClient.class);
             MockedConstruction<LoyaltyApi> ignoredApi = mockConstruction(LoyaltyApi.class)) {
            AppContext context = new AppContext(database);
            Locale.setDefault(Locale.GERMANY);
            SwingUtilities.invokeAndWait(() -> {
                DateAxis axis = (DateAxis) chartIn(new TrackerPanel(context)).getChart().getXYPlot().getDomainAxis();
                TickUnits units = (TickUnits) axis.getStandardTickUnits();
                IntStream.range(0, units.size()).mapToObj(units::get)
                        .map(unit -> unit.valueToString(OCTOBER)).distinct().forEach(dates::add);
            });
        } finally {
            Locale.setDefault(system);
        }
        assertEquals(List.of("15-Oct", "Oct-2026"), dates.stream().filter(date -> date.matches("[\\w-]*[A-Z][\\w-]*"))
                .toList());
    }
}
