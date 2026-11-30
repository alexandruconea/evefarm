package com.evefarm.ui;

import com.evefarm.model.TradeHub;
import com.evefarm.service.TradeHubService;
import com.evefarm.service.TradeHubService.Row;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TradeHubTableModelTest {

    @Test
    void theAdviceNamesTheBestHubAndWhatItAddsOverJita() {
        List<Row> rows = List.of(row(TradeHub.JITA, 300_000.0, 100_000.0, 18.0, null),
                row(TradeHub.AMARR, 400_000.0, null, 6.0, null));

        assertEquals("Best: Amarr, with a sell order: 400,000.00 ISK profit, 100,000.00 ISK more than in Jita. "
                + "About 6 sell there a day.", advice(rows, 2));
    }

    @Test
    void aMarketThatSellsFewerADayThanYouBuildIsPointedOut() {
        List<Row> rows = List.of(row(TradeHub.RENS, 400_000.0, null, 0.4, null));

        assertEquals("Best: Rens, with a sell order: 400,000.00 ISK profit. About 0.4 sell there a day, fewer than "
                + "the 2 you build.", advice(rows, 2));
    }

    @Test
    void sellingToBuyOrdersSaysNothingAboutHowManySellADay() {
        List<Row> rows = List.of(row(TradeHub.JITA, 100_000.0, 150_000.0, 0.4, null));

        assertEquals("Best: Jita, selling to buy orders: 150,000.00 ISK profit.", advice(rows, 2));
    }

    @Test
    void aLossEverywhereAndTheHubsThatCouldntBeReadAreSaid() {
        List<Row> rows = List.of(row(TradeHub.JITA, -50_000.0, null, 20.0, null),
                row(TradeHub.HEK, null, null, null, "timed out"),
                row(TradeHub.RENS, null, null, null, "timed out"));

        assertEquals("Best: Jita, with a sell order: -50,000.00 ISK profit. About 20 sell there a day. It loses ISK "
                + "in every hub. Couldn't read Hek, Rens - see the log.", advice(rows, 2));
    }

    @Test
    void withoutAnyPriceOrAnyMarketTheAdviceSaysSo() {
        assertEquals("None of the trade hubs has a price for Hecate.",
                advice(List.of(row(TradeHub.JITA, null, null, null, null)), 2));
        assertEquals("Couldn't read the markets of the trade hubs - see the log.",
                advice(List.of(row(TradeHub.JITA, null, null, null, "timed out")), 2));
    }

    @Test
    void howManySellADayIsShortWhenSmallAndRoundWhenLarge() {
        assertEquals("", TradeHubTableModel.perDay(null));
        assertEquals("0.4", TradeHubTableModel.perDay(0.42));
        assertEquals("6", TradeHubTableModel.perDay(6.0));
        assertEquals("1,250", TradeHubTableModel.perDay(1_249.6));
    }

    private static String advice(List<Row> rows, long units) {
        return TradeHubTableModel.advice(rows, TradeHubService.best(rows), units, "Hecate");
    }

    private static Row row(TradeHub hub, Double sellOrderProfit, Double buyOrderProfit, Double soldPerDay,
                           String failure) {
        return new Row(hub, null, null, 0, null, 0, soldPerDay, sellOrderProfit, buyOrderProfit, failure);
    }
}
